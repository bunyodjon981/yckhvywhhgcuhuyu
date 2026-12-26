package com.example.data

import android.content.Context
import com.example.R
import com.example.ai.AlderModelOption
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String = auth.currentUser?.uid
        ?: throw IllegalStateException("Foydalanuvchi tizimga kirmagan.")

    private fun safeId(): String = UUID.randomUUID().toString().replace("-", "").take(20)

    private fun <T> Flow<T>.handleListenError(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Profile Bootstrap & Observation ---
    suspend fun ensureUserProfile(): Result<UserProfileDoc> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Tizimga kirmagan"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val email = user.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: "user@alder.app"
            val isOwnerAdmin = user.isEmailVerified && OWNER_ADMIN_EMAILS.contains(email)

            if (snap.exists()) {
                val existing = snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    if (isOwnerAdmin && (existing.role != "admin" || existing.unlockedModels.size < AlderModelOption.entries.size)) {
                        val allModelIds = AlderModelOption.entries.map { it.id }
                        docRef.update(
                            mapOf(
                                "role" to "admin",
                                "planLabel" to "enterprise",
                                "unlockedModels" to allModelIds,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        return Result.success(
                            existing.copy(
                                role = "admin",
                                planLabel = "enterprise",
                                unlockedModels = allModelIds
                            )
                        )
                    }
                    return Result.success(existing)
                }
            }

            val signupName = pendingSignupDisplayName?.trim()?.takeIf { it.length >= 2 }
            val signupUser = pendingSignupUsername?.trim()
                ?.removePrefix("@")
                ?.replace(Regex("[^a-zA-Z0-9._-]"), "")
                ?.take(40)
                ?.takeIf { it.length >= 2 }
            pendingSignupDisplayName = null
            pendingSignupUsername = null

            val rawName = signupName ?: user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
            val displayName = rawName.take(60)
            val usernameSeed = signupUser ?: email.substringBefore("@")
                .replace(Regex("[^a-zA-Z0-9._-]"), "")
                .take(40)
                .ifBlank { "alder_user" }
            val username = if (usernameSeed.length < 2) "alder_$usernameSeed" else usernameSeed

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "username" to username,
                "displayName" to displayName,
                "email" to email,
                "photoUrl" to user.photoUrl?.toString()?.take(500),
                "planLabel" to if (isOwnerAdmin) "enterprise" else "free",
                "unlockedModels" to if (isOwnerAdmin) {
                    AlderModelOption.entries.map { it.id }
                } else {
                    listOf(AlderModelOption.DEFAULT_FREE_ID)
                },
                "modelExpiries" to emptyMap<String, Long>(),
                "role" to if (isOwnerAdmin) "admin" else "user",
                "responseStyle" to "NORMAL",
                "extendedThinking" to false,
                "notificationsEnabled" to true,
                "customInstructions" to "",
                "totalMessages" to 0L,
                "accountActive" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            // Create welcome notification
            val welcomeId = "welcome_${safeId()}"
            docRef.collection("notifications").document(welcomeId).set(
                mapOf(
                    "title" to "Alder agentga xush kelibsiz!",
                    "body" to "Alder Spark modeli siz uchun bepul va doim ochiq. Qo'shimcha 4 ta maxsus modelni Modellar bo'limidan so'rashingiz mumkin.",
                    "kind" to "welcome",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val createdSnap = docRef.get().await()
            val created = createdSnap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfileDoc(
                    id = uid,
                    userId = uid,
                    username = username,
                    displayName = displayName,
                    email = email,
                    role = if (isOwnerAdmin) "admin" else "user",
                    planLabel = if (isOwnerAdmin) "enterprise" else "free",
                    unlockedModels = if (isOwnerAdmin) AlderModelOption.entries.map { it.id } else listOf("alder-spark")
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<UserProfileDoc?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(uid, OperationType.GET, path)
        )
    }

    suspend fun updateMyPreferences(
        displayName: String? = null,
        username: String? = null,
        responseStyle: String? = null,
        extendedThinking: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        customInstructions: String? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            displayName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it }
            username?.trim()?.take(40)?.takeIf { it.length >= 2 }?.let { updates["username"] = it }
            responseStyle?.let { updates["responseStyle"] = it }
            extendedThinking?.let { updates["extendedThinking"] = it }
            notificationsEnabled?.let { updates["notificationsEnabled"] = it }
            customInstructions?.take(2000)?.let { updates["customInstructions"] = it }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementMyMessageCount(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "totalMessages" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Projects ---
    fun observeProjects(uid: String): Flow<List<ProjectDoc>> = flow {
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ProjectDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    suspend fun createProject(
        name: String,
        description: String,
        instructions: String,
        colorIndex: Int
    ): Result<Unit> {
        var path = "users/unknown/projects"
        return try {
            val uid = requireUserId()
            val id = safeId()
            val ref = db.collection("users").document(uid).collection("projects").document(id)
            path = ref.path
            ref.set(
                mapOf(
                    "name" to name.trim().take(80),
                    "description" to description.trim().take(300),
                    "instructions" to instructions.trim().take(3000),
                    "colorIndex" to colorIndex.coerceIn(0, 10),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/unknown/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("projects").document(projectId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---
    fun observeConversations(uid: String): Flow<List<ConversationDoc>> = flow {
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ConversationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<MessageDoc>> = flow {
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(MessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    suspend fun getMessagesOnce(conversationId: String): List<MessageDoc> {
        return try {
            val uid = requireUserId()
            val snap = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()
            snap.toObjects(MessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "conversations/$conversationId/messages")
            emptyList()
        }
    }

    suspend fun createConversation(
        conversationId: String,
        title: String,
        modelId: String,
        projectId: String?
    ): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(conversationId)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "title" to title.trim().ifBlank { "Yangi suhbat" }.take(120),
                "modelId" to modelId.take(40),
                "projectId" to projectId,
                "pinned" to false,
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversation(
        conversationId: String,
        title: String? = null,
        modelId: String? = null,
        pinned: Boolean? = null,
        incrementMessages: Boolean = false
    ): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(conversationId)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.trim()?.take(120)?.takeIf { it.isNotEmpty() }?.let { updates["title"] = it }
            modelId?.let { updates["modelId"] = it.take(40) }
            pinned?.let { updates["pinned"] = it }
            if (incrementMessages) updates["messageCount"] = FieldValue.increment(1)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(conversationId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMessage(
        conversationId: String,
        messageId: String,
        role: String,
        content: String,
        modelName: String,
        imagePath: String? = null,
        errorFlag: Boolean = false
    ): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "role" to role,
                "content" to content.take(99_000),
                "modelName" to modelName.take(60),
                "imagePath" to imagePath?.take(300),
                "feedback" to 0L,
                "errorFlag" to errorFlag,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageFeedback(conversationId: String, messageId: String, feedback: Int): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = ref.path
            ref.update("feedback", feedback.coerceIn(-1, 1).toLong()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notifications & Announcements ---
    fun observeMyNotifications(uid: String): Flow<List<NotificationDoc>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(NotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.update("readFlag", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAnnouncements(uid: String): Flow<List<AnnouncementDoc>> = flow {
        val path = "announcements"
        emitAll(
            db.collection("announcements")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(AnnouncementDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    // --- Premium Model Unlock Requests (User) ---
    fun observeMyModelRequests(uid: String): Flow<List<ModelRequestDoc>> = flow {
        val path = "modelRequests"
        emitAll(
            db.collection("modelRequests")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModelRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    // --- Global Model Pricing (Live from Firestore) ---
    fun observeModelPricing(uid: String): Flow<Map<String, ModelPricingDoc>> = flow {
        val path = "modelPricing"
        emitAll(
            db.collection("modelPricing")
                .snapshots()
                .map { snap ->
                    val merged = ModelPricingDoc.DEFAULTS.toMutableMap()
                    snap.toObjects(ModelPricingDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .forEach { doc ->
                            val key = doc.modelId.ifBlank { doc.id }
                            if (key.isNotBlank()) merged[key] = doc.copy(modelId = key)
                        }
                    merged.toMap()
                }
                .handleListenError(uid, OperationType.LIST, path)
        )
    }

    suspend fun adminSaveModelPricing(
        modelId: String,
        price30Days: Long,
        price60Days: Long,
        price90Days: Long,
        telegramHandle: String
    ): Result<Unit> {
        var path = "modelPricing/$modelId"
        return try {
            requireUserId()
            val cleanHandle = telegramHandle.trim().trimStart('@').ifBlank { ModelPricingDoc.DEFAULT_TELEGRAM_HANDLE }.take(60)
            val ref = db.collection("modelPricing").document(modelId)
            path = ref.path
            ref.set(
                mapOf(
                    "modelId" to modelId,
                    "price30Days" to price30Days.coerceIn(0L, 50_000_000L),
                    "price60Days" to price60Days.coerceIn(0L, 100_000_000L),
                    "price90Days" to price90Days.coerceIn(0L, 150_000_000L),
                    "telegramHandle" to cleanHandle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitModelRequest(
        userEmail: String,
        userDisplayName: String,
        model: AlderModelOption,
        note: String,
        durationDays: Int = 30
    ): Result<Unit> {
        var path = "modelRequests"
        return try {
            val uid = requireUserId()
            val id = safeId()
            val ref = db.collection("modelRequests").document(id)
            path = ref.path
            val safeDuration = if (durationDays in listOf(0, 30, 60, 90)) durationDays else 30
            ref.set(
                mapOf(
                    "userId" to uid,
                    "userEmail" to userEmail.take(120),
                    "userDisplayName" to userDisplayName.take(80).ifBlank { "Foydalanuvchi" },
                    "modelId" to model.id,
                    "modelName" to model.displayName,
                    "note" to note.trim().take(500).ifBlank { "${model.displayName} ($safeDuration kun) so'rovi." },
                    "durationDays" to safeDuration.toLong(),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Operations ---
    fun observeAllUsers(adminUid: String): Flow<List<UserProfileDoc>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .handleListenError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllModelRequests(adminUid: String): Flow<List<ModelRequestDoc>> = flow {
        val path = "modelRequests"
        emitAll(
            db.collection("modelRequests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModelRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleListenError(adminUid, OperationType.LIST, path)
        )
    }

    suspend fun adminSetUserModels(
        targetUserId: String,
        unlockedModels: List<String>,
        modelExpiries: Map<String, Long>? = null,
        planLabel: String,
        accountActive: Boolean,
        notifyTitle: String? = null,
        notifyBody: String? = null
    ): Result<Unit> {
        var path = "users/$targetUserId"
        return try {
            requireUserId()
            val cleanModels = (unlockedModels + AlderModelOption.DEFAULT_FREE_ID).distinct().take(6)
            val updates = mutableMapOf<String, Any>(
                "unlockedModels" to cleanModels,
                "planLabel" to planLabel,
                "accountActive" to accountActive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (modelExpiries != null) {
                updates["modelExpiries"] = modelExpiries
            }
            db.collection("users").document(targetUserId).update(updates).await()

            if (!notifyTitle.isNullOrBlank() && !notifyBody.isNullOrBlank()) {
                val nId = "grant_${safeId()}"
                db.collection("users").document(targetUserId)
                    .collection("notifications").document(nId)
                    .set(
                        mapOf(
                            "title" to notifyTitle.take(120),
                            "body" to notifyBody.take(1000),
                            "kind" to "model_granted",
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementDailyImageCount(cycleKey: String, newCount: Long): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyImageCount" to newCount.coerceIn(0L, 100_000L),
                    "dailyImageResetKey" to cycleKey.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResetDailyImages(targetUserId: String, cycleKey: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "dailyImageCount" to 0L,
                    "dailyImageResetKey" to cycleKey.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveModelRequest(
        request: ModelRequestDoc,
        approve: Boolean,
        adminReply: String,
        durationDays: Int = request.durationDays.toInt().let { if (it in listOf(0, 30, 60, 90)) it else 30 }
    ): Result<Unit> {
        var path = "modelRequests/${request.id}"
        return try {
            requireUserId()
            val safeDuration = if (durationDays in listOf(0, 30, 60, 90)) durationDays else 30
            val durationText = if (safeDuration == 0) "cheksiz muddatga" else "$safeDuration kunga"
            val reply = adminReply.trim().take(500).ifBlank {
                if (approve) "${request.modelName} modeli $durationText faollashtirildi!" else "So'rov rad etildi."
            }
            db.collection("modelRequests").document(request.id).update(
                mapOf(
                    "status" to if (approve) "approved" else "rejected",
                    "durationDays" to safeDuration.toLong(),
                    "adminReply" to reply,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (approve) {
                val userRef = db.collection("users").document(request.userId)
                val userSnap = userRef.get().await()
                val existing = userSnap.toObject(UserProfileDoc::class.java)
                val mergedModels = ((existing?.unlockedModels ?: emptyList()) +
                    AlderModelOption.DEFAULT_FREE_ID + request.modelId).distinct().take(6)
                val mergedExpiries = (existing?.modelExpiries ?: emptyMap()).toMutableMap()
                if (safeDuration > 0) {
                    val nowMs = System.currentTimeMillis()
                    val baseMs = maxOf(nowMs, mergedExpiries[request.modelId] ?: 0L)
                    mergedExpiries[request.modelId] = baseMs + safeDuration.toLong() * 24L * 60L * 60L * 1000L
                } else {
                    mergedExpiries[request.modelId] = 0L
                }
                val nextPlan = when {
                    mergedModels.contains("alder-ultra") -> "ultra"
                    mergedModels.contains("alder-prime") -> "enterprise"
                    else -> "pro"
                }
                userRef.update(
                    mapOf(
                        "unlockedModels" to mergedModels,
                        "modelExpiries" to mergedExpiries,
                        "planLabel" to nextPlan,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val nId = "req_${safeId()}"
            db.collection("users").document(request.userId)
                .collection("notifications").document(nId)
                .set(
                    mapOf(
                        "title" to if (approve) "${request.modelName} ochildi" else "${request.modelName} so'rovi",
                        "body" to reply,
                        "kind" to if (approve) "model_granted" else "request_update",
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminPublishAnnouncement(
        title: String,
        body: String,
        kind: String
    ): Result<Unit> {
        var path = "announcements"
        return try {
            requireUserId()
            val email = auth.currentUser?.email ?: OWNER_ADMIN_EMAIL
            val id = safeId()
            val ref = db.collection("announcements").document(id)
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(1000),
                    "kind" to kind,
                    "authorEmail" to email.take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteAnnouncement(id: String): Result<Unit> {
        var path = "announcements/$id"
        return try {
            requireUserId()
            db.collection("announcements").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_ADMIN_EMAIL = "bunyodjonumaraliyev7@gmail.com"
        val OWNER_ADMIN_EMAILS: Set<String> = setOf(
            "bunyodjonumaraliyev7@gmail.com",
            "bunyodjon888umaraliyev@gmail.com"
        )

        @Volatile
        var pendingSignupDisplayName: String? = null

        @Volatile
        var pendingSignupUsername: String? = null
    }
}
