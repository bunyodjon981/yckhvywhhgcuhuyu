package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AlderModelOption
import com.example.ai.ArtifactItem
import com.example.ai.ClaudeAiService
import com.example.ai.ImageAspectRatio
import com.example.ai.ImageGenService
import com.example.ai.ImageStyleOption
import com.example.ai.QuickImageEditAction
import com.example.ai.ResponseStyleOption
import com.example.ui.screens.GalleryImageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.example.data.AnnouncementDoc
import com.example.data.AppPreferences
import com.example.data.AttachedFileData
import com.example.data.ConversationDoc
import com.example.data.FileDownloadHelper
import com.example.data.FirestoreRepository
import com.example.data.ImageAttachmentHelper
import com.example.data.MessageDoc
import com.example.data.ModelPricingDoc
import com.example.data.ModelRequestDoc
import com.example.data.NotificationDoc
import com.example.data.PreferencesManager
import com.example.data.ProjectDoc
import com.example.data.UserProfileDoc
import com.example.data.ZipHelper
import com.example.notifications.AlderNotificationHelper
import com.example.ui.components.KlaudDestination
import com.example.ui.markdown.MarkdownParser
import com.example.ui.theme.AppThemeMode
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "AlderViewModel"

class KlaudViewModel(
    private val uid: String,
    private val repository: FirestoreRepository,
    private val prefsManager: PreferencesManager,
    private val appContext: Context
) : ViewModel() {

    private val aiService = ClaudeAiService()
    private val imageGenService = ImageGenService()

    val preferences: StateFlow<AppPreferences> = prefsManager.preferences

    private val _noticeMessage = MutableStateFlow<String?>(null)
    val noticeMessage: StateFlow<String?> = _noticeMessage.asStateFlow()

    private val _currentTimeMs = MutableStateFlow(System.currentTimeMillis())
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private fun <T> Flow<T>.safeCollect(fallback: T): Flow<T> = catch { error ->
        if (error is CancellationException && error.cause == null) throw error
        Log.e(TAG, "Stream error suppressed to keep UI responsive", error)
        _noticeMessage.value = "Ma'lumotlarni yangilashda xatolik yuz berdi."
        emit(fallback)
    }

    val profile: StateFlow<UserProfileDoc?> = repository.observeMyProfile(uid)
        .safeCollect(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isAdmin: StateFlow<Boolean> = profile
        .map { it?.hasAdminAccess() == true }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val modelPricing: StateFlow<Map<String, ModelPricingDoc>> = repository.observeModelPricing(uid)
        .safeCollect(ModelPricingDoc.DEFAULTS)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ModelPricingDoc.DEFAULTS)

    val projects: StateFlow<List<ProjectDoc>> = repository.observeProjects(uid)
        .safeCollect(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationDoc>> = repository.observeConversations(uid)
        .safeCollect(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationDoc>> = repository.observeMyNotifications(uid)
        .safeCollect(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val announcements: StateFlow<List<AnnouncementDoc>> = repository.observeAnnouncements(uid)
        .safeCollect(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myModelRequests: StateFlow<List<ModelRequestDoc>> = repository.observeMyModelRequests(uid)
        .safeCollect(emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val allUsers: StateFlow<List<UserProfileDoc>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllUsers(uid).safeCollect(emptyList()) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val allModelRequests: StateFlow<List<ModelRequestDoc>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllModelRequests(uid).safeCollect(emptyList()) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.readFlag } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _currentDestination = MutableStateFlow(KlaudDestination.CHAT)
    val currentDestination: StateFlow<KlaudDestination> = _currentDestination.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProject: StateFlow<ProjectDoc?> = combine(
        _activeProjectId,
        projects
    ) { projId, list ->
        list.find { it.id == projId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Local optimistic message cache keyed by "conversationId:messageId".
     * Guarantees messages NEVER disappear or revert during/after typewriter streaming
     * while Firestore server timestamps and snapshots catch up.
     */
    private val _optimisticMessages = MutableStateFlow<Map<String, MessageDoc>>(emptyMap())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val cloudMessages: Flow<List<MessageDoc>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(uid, id).safeCollect(emptyList())
        }

    val activeMessages: StateFlow<List<MessageDoc>> = combine(
        cloudMessages,
        _optimisticMessages,
        _activeConversationId
    ) { remote, optimisticMap, activeConvoId ->
        if (activeConvoId == null) return@combine emptyList()
        val prefix = "$activeConvoId:"
        val relevantOptimistic = optimisticMap
            .filterKeys { it.startsWith(prefix) }
            .mapKeys { it.key.removePrefix(prefix) }

        val merged = mutableListOf<MessageDoc>()
        val seenIds = mutableSetOf<String>()

        remote.forEach { remoteMsg ->
            seenIds.add(remoteMsg.id)
            val localOpt = relevantOptimistic[remoteMsg.id]
            if (localOpt != null && (
                    remoteMsg.content.length < localOpt.content.length ||
                        (remoteMsg.content.isBlank() && localOpt.content.isNotBlank()) ||
                        (remoteMsg.imagePath == null && localOpt.imagePath != null)
                    )
            ) {
                merged.add(localOpt.copy(feedback = remoteMsg.feedback))
            } else {
                merged.add(remoteMsg)
            }
        }

        // Append any optimistic messages not yet echoed back by Firestore
        relevantOptimistic.forEach { (msgId, localOpt) ->
            if (msgId !in seenIds) {
                merged.add(localOpt)
            }
        }

        merged.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artifacts: StateFlow<List<ArtifactItem>> = combine(
        activeMessages,
        conversations,
        activeConversationId
    ) { msgs, convos, activeId ->
        val convoTitle = convos.find { it.id == activeId }?.title ?: "Suhbat"
        msgs.filter { it.role == "model" && !it.errorFlag && MarkdownParser.containsArtifactCandidate(it.content) }
            .flatMap { msg ->
                MarkdownParser.extractArtifacts(
                    messageId = msg.id,
                    content = msg.content,
                    conversationId = activeId.orEmpty(),
                    conversationTitle = convoTitle,
                    createdAt = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap.asStateFlow()
    private var attachedImagePath: String? = null

    private val _attachedFile = MutableStateFlow<AttachedFileData?>(null)
    val attachedFile: StateFlow<AttachedFileData?> = _attachedFile.asStateFlow()

    private val _streamingMessageId = MutableStateFlow<String?>(null)
    val streamingMessageId: StateFlow<String?> = _streamingMessageId.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _isAwaitingFirstToken = MutableStateFlow(false)
    val isAwaitingFirstToken: StateFlow<Boolean> = _isAwaitingFirstToken.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _imageModeEnabled = MutableStateFlow(false)
    val imageModeEnabled: StateFlow<Boolean> = _imageModeEnabled.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(ImageAspectRatio.SQUARE)
    val selectedAspectRatio: StateFlow<ImageAspectRatio> = _selectedAspectRatio.asStateFlow()

    private val _selectedImageStyle = MutableStateFlow(ImageStyleOption.AUTO)
    val selectedImageStyle: StateFlow<ImageStyleOption> = _selectedImageStyle.asStateFlow()

    private val _galleryImages = MutableStateFlow<List<GalleryImageItem>>(emptyList())
    val galleryImages: StateFlow<List<GalleryImageItem>> = _galleryImages.asStateFlow()

    private val _generatingImageMessageId = MutableStateFlow<String?>(null)
    val generatingImageMessageId: StateFlow<String?> = _generatingImageMessageId.asStateFlow()

    private val _generatingImageModelName = MutableStateFlow("")
    val generatingImageModelName: StateFlow<String> = _generatingImageModelName.asStateFlow()

    private val _generatingImageQualityLabel = MutableStateFlow("")
    val generatingImageQualityLabel: StateFlow<String> = _generatingImageQualityLabel.asStateFlow()

    private val _generatingImagePrompt = MutableStateFlow("")
    val generatingImagePrompt: StateFlow<String> = _generatingImagePrompt.asStateFlow()

    private val _generatingImageIsEditing = MutableStateFlow(false)
    val generatingImageIsEditing: StateFlow<Boolean> = _generatingImageIsEditing.asStateFlow()

    private val _generatingImageStartedAtMs = MutableStateFlow(0L)
    val generatingImageStartedAtMs: StateFlow<Long> = _generatingImageStartedAtMs.asStateFlow()

    private val _generatingImageConversationId = MutableStateFlow<String?>(null)
    val generatingImageConversationId: StateFlow<String?> = _generatingImageConversationId.asStateFlow()

    private var streamingJob: Job? = null
    private var imageGenJob: Job? = null
    private var lastKnownNotificationIds: Set<String> = emptySet()
    private var notificationsBootstrapped = false

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile()
            result.getOrNull()?.let { doc ->
                syncLocalPrefsFromProfile(doc)
            }
        }
        refreshGalleryImages()

        // Tick clock every 60 seconds so model expiration disconnects automatically
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                val now = System.currentTimeMillis()
                _currentTimeMs.value = now
                profile.value?.let { checkModelExpiryAndFallback(it, now) }
            }
        }

        // Trigger local notification only for newly arriving unread items after initial load
        viewModelScope.launch {
            notifications.collect { list ->
                val currentIds = list.map { it.id }.toSet()
                if (!notificationsBootstrapped) {
                    lastKnownNotificationIds = currentIds
                    notificationsBootstrapped = true
                } else {
                    val freshUnread = list.filter { !it.readFlag && it.id !in lastKnownNotificationIds }
                    lastKnownNotificationIds = currentIds
                    if (preferences.value.notificationsEnabled) {
                        freshUnread.take(2).forEach { notif ->
                            AlderNotificationHelper.showLocalNotification(
                                context = appContext,
                                id = notif.id.hashCode(),
                                title = notif.title,
                                body = notif.body
                            )
                        }
                    }
                }
            }
        }

        // Keep local preferences aligned with cloud profile updates
        viewModelScope.launch {
            profile.collect { doc ->
                if (doc != null) {
                    syncLocalPrefsFromProfile(doc)
                }
            }
        }
    }

    private fun checkModelExpiryAndFallback(doc: UserProfileDoc, nowMs: Long) {
        if (doc.hasAdminAccess()) return
        val currentModel = prefsManager.preferences.value.selectedModel
        if (!currentModel.isFreeModel && !doc.isModelUnlocked(currentModel.id, nowMs)) {
            val wasExpired = doc.isModelExpired(currentModel.id, nowMs)
            prefsManager.setModel(AlderModelOption.SPARK)
            if (wasExpired) {
                _noticeMessage.value = "${currentModel.displayName} muddati tugadi. Alder Spark modeliga o'tildi."
            }
        }
    }

    private fun syncLocalPrefsFromProfile(doc: UserProfileDoc) {
        if (doc.displayName.isNotBlank() && doc.displayName != prefsManager.preferences.value.userName) {
            prefsManager.setUserName(doc.displayName)
        }
        val style = ResponseStyleOption.entries.find { it.name == doc.responseStyle }
        if (style != null && style != prefsManager.preferences.value.responseStyle) {
            prefsManager.setStyle(style)
        }
        if (doc.extendedThinking != prefsManager.preferences.value.extendedThinking) {
            prefsManager.setExtendedThinking(doc.extendedThinking)
        }
        if (doc.notificationsEnabled != prefsManager.preferences.value.notificationsEnabled) {
            prefsManager.setNotificationsEnabled(doc.notificationsEnabled)
        }
        if (doc.customInstructions != prefsManager.preferences.value.customInstructions) {
            prefsManager.setCustomInstructions(doc.customInstructions)
        }
        checkModelExpiryAndFallback(doc, _currentTimeMs.value)
    }

    private fun putOptimistic(conversationId: String, doc: MessageDoc) {
        val key = "$conversationId:${doc.id}"
        _optimisticMessages.value = _optimisticMessages.value + (key to doc)
    }

    private fun removeOptimistic(conversationId: String, messageId: String) {
        val key = "$conversationId:$messageId"
        if (_optimisticMessages.value.containsKey(key)) {
            _optimisticMessages.value = _optimisticMessages.value - key
        }
    }

    fun isModelUnlocked(model: AlderModelOption): Boolean {
        val doc = profile.value
        return doc?.hasAdminAccess() == true || model.isFreeModel || doc?.isModelUnlocked(model.id, _currentTimeMs.value) == true
    }

    fun unlockedModelsCount(): Int {
        val doc = profile.value ?: return 1
        return doc.activeUnlockedModelsCount(_currentTimeMs.value)
    }

    fun planLabelUz(): String {
        val doc = profile.value ?: return "Bepul rejimi"
        if (doc.hasAdminAccess()) return "Admin"
        val activeCount = doc.activeUnlockedModelsCount(_currentTimeMs.value)
        return when {
            doc.isModelUnlocked(AlderModelOption.ULTRA.id, _currentTimeMs.value) -> "Ultra"
            doc.isModelUnlocked(AlderModelOption.PRIME.id, _currentTimeMs.value) -> "Pro Max"
            activeCount > 1 -> "Premium"
            else -> "Bepul rejimi"
        }
    }

    fun dailyImageQuotaLabel(): String {
        val doc = profile.value ?: return "Rasm: 20/20"
        if (doc.hasAdminAccess()) return "Rasm: Cheksiz"
        val now = _currentTimeMs.value
        val limit = doc.effectiveDailyImageLimit(now)
        if (limit < 0) return "Rasm: Cheksiz"
        val cycleKey = UserProfileDoc.currentSixAmCycleKey(now)
        val used = doc.currentCycleImageCount(cycleKey).toInt()
        val remaining = (limit - used).coerceAtLeast(0)
        return "Rasm: $remaining/$limit"
    }

    private fun canGenerateImageToday(): Boolean {
        val doc = profile.value ?: return true
        if (doc.hasAdminAccess()) return true
        val now = System.currentTimeMillis()
        val limit = doc.effectiveDailyImageLimit(now)
        if (limit < 0) return true
        val cycleKey = UserProfileDoc.currentSixAmCycleKey(now)
        val used = doc.currentCycleImageCount(cycleKey)
        if (used >= limit) {
            _noticeMessage.value = "Bugungi rasm limiti tugadi ($used/$limit). Har ertalab 06:00 da yangilanadi yoki Alder Ultra oling."
            return false
        }
        return true
    }

    fun selectAspectRatio(ratio: ImageAspectRatio) {
        _selectedAspectRatio.value = ratio
    }

    fun selectImageStyle(style: ImageStyleOption) {
        _selectedImageStyle.value = style
    }

    fun refreshGalleryImages() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                val dir = File(appContext.filesDir, "generated_images")
                if (!dir.exists()) return@withContext emptyList()
                dir.listFiles()
                    ?.filter { it.isFile && (it.name.endsWith(".png") || it.name.endsWith(".jpg")) }
                    ?.sortedByDescending { it.lastModified() }
                    ?.map { file ->
                        GalleryImageItem(
                            path = file.absolutePath,
                            title = "Alder rasm",
                            timestampMs = file.lastModified()
                        )
                    }
                    ?: emptyList()
            }
            _galleryImages.value = items
        }
    }

    fun openImageForReedit(path: String) {
        viewModelScope.launch {
            val bmp = ImageAttachmentHelper.loadBitmapFromPath(path) ?: return@launch
            attachedImagePath = path
            _attachedBitmap.value = bmp
            _imageModeEnabled.value = true
            _currentDestination.value = KlaudDestination.CHAT
            _noticeMessage.value = "Rasm tahrirlash uchun biriktirildi. Nima o'zgartirilsin?"
        }
    }

    fun quickEditImage(sourceBitmap: Bitmap, action: QuickImageEditAction) {
        if (_generatingImageMessageId.value != null) {
            _noticeMessage.value = "Oldingi rasm tayyor bo'lishini kuting."
            return
        }
        if (!canGenerateImageToday()) return
        val convoId = _activeConversationId.value ?: return
        val requestedModel = preferences.value.selectedModel
        val modelOption = if (isModelUnlocked(requestedModel)) requestedModel else AlderModelOption.SPARK
        imageGenJob = viewModelScope.launch {
            generateImageReply(
                conversationId = convoId,
                modelOption = modelOption,
                userPrompt = action.labelUz,
                inputBitmap = sourceBitmap,
                quickEdit = action
            )
        }
    }

    fun askVoiceAgent(spokenText: String, onReply: (String) -> Unit) {
        val requestedModel = preferences.value.selectedModel
        val modelOption = if (isModelUnlocked(requestedModel)) requestedModel else AlderModelOption.SPARK
        viewModelScope.launch {
            try {
                val reply = aiService.streamReply(
                    modelOption = modelOption,
                    historyMessages = activeMessages.value.takeLast(6),
                    userPrompt = "$spokenText (Qisqa, tabiiy va faqat o'zbek tilida, ovozli o'qishga qulay 1-3 gap bilan javob bering.)",
                    attachedBitmap = null,
                    attachedFileContext = null,
                    style = ResponseStyleOption.CONCISE,
                    extendedThinking = false,
                    customInstructions = preferences.value.customInstructions,
                    projectInstructions = "",
                    onChunk = {}
                )
                onReply(reply.ifBlank { "Kechirasiz, hozircha javob bera olmadim. Qayta urinib ko'ring." })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Voice AI reply failed", e)
                onReply("Kechirasiz, tarmoq bilan muammo yuz berdi. Yana bir bor gapirib ko'ring.")
            }
        }
    }

    fun setDestination(destination: KlaudDestination) {
        if (destination == KlaudDestination.ADMIN && !isAdmin.value) {
            _noticeMessage.value = "Admin paneliga faqat tasdiqlangan administrator kirishi mumkin."
            return
        }
        if (destination == KlaudDestination.GALLERY) {
            refreshGalleryImages()
        }
        _currentDestination.value = destination
    }

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun appendVoiceText(spoken: String) {
        val current = _inputText.value
        _inputText.value = if (current.isBlank()) spoken else "$current $spoken"
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun consumeNotice() {
        _noticeMessage.value = null
    }

    fun startNewChat(projectId: String? = null) {
        // Only cancel text streaming — keep any active image generation finishing cleanly in the background
        streamingJob?.cancel()
        streamingJob = null
        _isAwaitingFirstToken.value = false
        _streamingMessageId.value = null
        _streamingText.value = ""
        _imageModeEnabled.value = false
        _activeConversationId.value = null
        _activeProjectId.value = projectId
        _currentDestination.value = KlaudDestination.CHAT
        _inputText.value = ""
        clearAttachment()
    }

    fun openConversation(conversationId: String) {
        // Only cancel text streaming — keep any active image generation running for its own conversation
        streamingJob?.cancel()
        streamingJob = null
        _isAwaitingFirstToken.value = false
        _streamingMessageId.value = null
        _streamingText.value = ""
        _imageModeEnabled.value = false
        _activeConversationId.value = conversationId
        _currentDestination.value = KlaudDestination.CHAT
        val convo = conversations.value.find { it.id == conversationId }
        _activeProjectId.value = convo?.projectId
        convo?.modelId?.let { id ->
            val target = AlderModelOption.fromId(id)
            if (isModelUnlocked(target)) {
                prefsManager.setModel(target)
            } else {
                prefsManager.setModel(AlderModelOption.SPARK)
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            val result = ImageAttachmentHelper.saveAndDecode(appContext, uri)
            if (result != null) {
                attachedImagePath = result.first
                _attachedBitmap.value = result.second
            } else {
                _noticeMessage.value = "Rasmni yuklab bo'lmadi."
            }
        }
    }

    fun attachFile(uri: Uri) {
        viewModelScope.launch {
            val fileData = ZipHelper.readAttachedUri(appContext, uri)
            if (fileData != null) {
                _attachedFile.value = fileData
                _noticeMessage.value = if (fileData.isZip) {
                    "ZIP biriktirildi: ${fileData.displayName} (${fileData.entryCount} ta fayl)"
                } else {
                    "Fayl biriktirildi: ${fileData.displayName}"
                }
            } else {
                _noticeMessage.value = "Faylni o'qib bo'lmadi."
            }
        }
    }

    fun clearFileAttachment() {
        _attachedFile.value = null
    }

    fun clearAttachment() {
        _attachedBitmap.value = null
        attachedImagePath = null
        _attachedFile.value = null
    }

    fun downloadArtifact(artifact: ArtifactItem) {
        viewModelScope.launch {
            val res = FileDownloadHelper.saveTextFileToDownloads(
                context = appContext,
                fileName = artifact.resolvedFileName,
                content = artifact.code,
                language = artifact.language
            )
            res.onSuccess { savedName ->
                _noticeMessage.value = "Download papkasiga saqlandi: $savedName"
            }.onFailure { err ->
                Log.e(TAG, "Download failed", err)
                _noticeMessage.value = "Yuklab olishda xatolik yuz berdi."
            }
        }
    }

    fun downloadZipBundle(artifacts: List<ArtifactItem>) {
        if (artifacts.isEmpty()) return
        val convoTitle = conversations.value.find { it.id == _activeConversationId.value }?.title
            ?.replace(Regex("[^A-Za-z0-9_-]+"), "_")
            ?.trim('_')
            ?.take(24)
            ?.ifBlank { "alder_loyiha" }
            ?: "alder_loyiha"
        viewModelScope.launch {
            val res = FileDownloadHelper.saveZipBundleToDownloads(
                context = appContext,
                zipName = "$convoTitle.zip",
                files = artifacts
            )
            res.onSuccess { savedName ->
                _noticeMessage.value = "ZIP Download papkasiga saqlandi: $savedName"
            }.onFailure { err ->
                Log.e(TAG, "ZIP download failed", err)
                _noticeMessage.value = "ZIP yaratishda xatolik yuz berdi."
            }
        }
    }

    fun toggleImageMode() {
        _imageModeEnabled.value = !_imageModeEnabled.value
    }

    fun enableImageMode() {
        _imageModeEnabled.value = true
    }

    fun downloadImage(bitmap: Bitmap) {
        viewModelScope.launch {
            val res = FileDownloadHelper.saveBitmapToDownloads(
                context = appContext,
                bitmap = bitmap,
                fileNamePrefix = "alder_rasm"
            )
            res.onSuccess { savedName ->
                _noticeMessage.value = "Rasm Download papkasiga saqlandi: $savedName"
            }.onFailure { err ->
                Log.e(TAG, "Image download failed", err)
                _noticeMessage.value = "Rasmni saqlashda xatolik yuz berdi."
            }
        }
    }

    fun shareImage(bitmap: Bitmap) {
        viewModelScope.launch {
            val res = FileDownloadHelper.saveBitmapToGalleryAndGetUri(
                context = appContext,
                bitmap = bitmap,
                displayName = "alder_share_${System.currentTimeMillis()}"
            )
            res.onSuccess { uri ->
                try {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Rasmni ulashish").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(chooser)
                } catch (e: Exception) {
                    Log.e(TAG, "Image share launch failed", e)
                    _noticeMessage.value = "Rasmni ulashib bo'lmadi."
                }
            }.onFailure { err ->
                Log.e(TAG, "Image share save failed", err)
                _noticeMessage.value = "Rasmni ulashish uchun tayyorlab bo'lmadi."
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefsManager.setThemeMode(mode)
    }

    fun cycleThemeQuick() {
        val next = when (preferences.value.themeMode) {
            AppThemeMode.DARK -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.SYSTEM -> AppThemeMode.DARK
        }
        prefsManager.setThemeMode(next)
    }

    fun setModel(model: AlderModelOption) {
        if (!isModelUnlocked(model)) {
            _currentDestination.value = KlaudDestination.MODELS
            _noticeMessage.value = "${model.displayName} modelini ochish uchun sotib oling yoki muddatini uzaytiring."
            return
        }
        prefsManager.setModel(model)
        val convoId = _activeConversationId.value ?: return
        viewModelScope.launch {
            repository.updateConversation(conversationId = convoId, modelId = model.id)
        }
    }

    fun setStyle(style: ResponseStyleOption) {
        prefsManager.setStyle(style)
        viewModelScope.launch {
            repository.updateMyPreferences(responseStyle = style.name)
        }
    }

    fun toggleExtendedThinking() {
        setExtendedThinking(!preferences.value.extendedThinking)
    }

    fun setExtendedThinking(enabled: Boolean) {
        prefsManager.setExtendedThinking(enabled)
        viewModelScope.launch {
            repository.updateMyPreferences(extendedThinking = enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefsManager.setNotificationsEnabled(enabled)
        viewModelScope.launch {
            repository.updateMyPreferences(notificationsEnabled = enabled)
        }
    }

    fun saveProfile(displayName: String, username: String, customInstructions: String) {
        val cleanName = displayName.trim()
        val cleanUser = username.trim().replace(Regex("[^a-zA-Z0-9._-]"), "")
        prefsManager.setUserName(cleanName)
        prefsManager.setCustomInstructions(customInstructions)
        viewModelScope.launch {
            val res = repository.updateMyPreferences(
                displayName = cleanName.ifBlank { null },
                username = cleanUser.takeIf { it.length >= 2 },
                customInstructions = customInstructions
            )
            _noticeMessage.value = if (res.isSuccess) "Sozlamalar saqlandi" else "Saqlashda xatolik yuz berdi"
        }
    }

    fun sendQuickPrompt(prompt: String) {
        _inputText.value = prompt
        sendMessage()
    }

    fun sendMessage() {
        if (_isGenerating.value) return
        val prompt = _inputText.value.trim()
        val bitmap = _attachedBitmap.value
        val imgPath = attachedImagePath
        val fileData = _attachedFile.value
        if (prompt.isEmpty() && bitmap == null && fileData == null) return

        // Safe admin panel shortcut strictly gated behind verified server-side admin role
        if (bitmap == null && fileData == null && prompt.equals("/admin", ignoreCase = true)) {
            _inputText.value = ""
            if (isAdmin.value) {
                _currentDestination.value = KlaudDestination.ADMIN
                _noticeMessage.value = "Admin panel ochildi"
            } else {
                _noticeMessage.value = "Admin panelga kirish uchun tasdiqlangan administrator Google hisobi bilan kiring."
            }
            return
        }

        val doc = profile.value
        if (doc != null && !doc.accountActive) {
            _noticeMessage.value = "Hisobingiz vaqtincha bloklangan."
            return
        }

        val currentPrefs = preferences.value
        val requestedModel = currentPrefs.selectedModel
        val modelOption = if (isModelUnlocked(requestedModel)) requestedModel else AlderModelOption.SPARK
        if (modelOption != requestedModel) {
            prefsManager.setModel(modelOption)
        }

        val isNewConversation = _activeConversationId.value == null
        val conversationId = _activeConversationId.value ?: UUID.randomUUID().toString()
        val projectId = _activeProjectId.value
        val forceImageMode = _imageModeEnabled.value
        val lastChatImagePath = activeMessages.value.lastOrNull { !it.imagePath.isNullOrBlank() }?.imagePath
        val hasRecentChatImage = lastChatImagePath != null
        val shouldGenImage = (fileData == null || forceImageMode) &&
            ImageGenService.shouldGenerateImage(
                prompt = prompt,
                hasAttachedImage = bitmap != null,
                forceImageMode = forceImageMode,
                hasRecentChatImage = hasRecentChatImage
            )

        if (shouldGenImage && !canGenerateImageToday()) {
            return
        }

        val chosenRatio = _selectedAspectRatio.value
        val chosenStyle = _selectedImageStyle.value

        _inputText.value = ""
        _imageModeEnabled.value = false
        clearAttachment()
        _activeConversationId.value = conversationId
        _currentDestination.value = KlaudDestination.CHAT

        val savedUserText = buildString {
            if (fileData != null) {
                if (fileData.isZip) {
                    append("[Biriktirilgan ZIP: ${fileData.displayName} • ${fileData.entryCount} ta fayl]")
                } else {
                    append("[Biriktirilgan fayl: ${fileData.displayName}]")
                }
                if (prompt.isNotBlank()) append("\n")
            }
            append(prompt)
        }

        // Immediately show user's message optimistically so UI feels instant & never flickers
        val userMsgId = UUID.randomUUID().toString()
        val nowTs = Timestamp(Date())
        putOptimistic(
            conversationId,
            MessageDoc(
                id = userMsgId,
                role = "user",
                content = savedUserText,
                modelName = modelOption.displayName,
                imagePath = imgPath,
                createdAt = nowTs
            )
        )

        // Lock generating state synchronously BEFORE any async Firestore calls to prevent overlapping sends
        _isGenerating.value = true
        val preallocatedImageMsgId = if (shouldGenImage) UUID.randomUUID().toString() else null
        val preallocatedImageCreatedAt = Timestamp(Date(System.currentTimeMillis() + 50L))
        val imageStartedNow = System.currentTimeMillis()
        if (shouldGenImage && preallocatedImageMsgId != null) {
            _isAwaitingFirstToken.value = false
            _streamingMessageId.value = null
            _streamingText.value = ""
            _generatingImageModelName.value = modelOption.displayName
            _generatingImageQualityLabel.value = modelOption.imageQualityLabelUz
            _generatingImagePrompt.value = prompt.ifBlank {
                if (bitmap != null) "Rasm sifatini oshirish va yaxshilash" else "Zamonaviy san'at asari"
            }
            _generatingImageIsEditing.value = bitmap != null
            _generatingImageStartedAtMs.value = imageStartedNow
            _generatingImageConversationId.value = conversationId
            _generatingImageMessageId.value = preallocatedImageMsgId
            putOptimistic(
                conversationId,
                MessageDoc(
                    id = preallocatedImageMsgId,
                    role = "model",
                    content = "",
                    modelName = modelOption.displayName,
                    createdAt = preallocatedImageCreatedAt
                )
            )
        } else {
            _isAwaitingFirstToken.value = true
        }

        val launchedJob = viewModelScope.launch {
            var delegated = false
            try {
                if (isNewConversation) {
                    val initialTitle = prompt.take(36).ifBlank {
                        when {
                            fileData != null -> fileData.displayName.take(36)
                            shouldGenImage && bitmap != null -> "Rasm tahriri"
                            shouldGenImage -> "Rasm yaratish"
                            else -> "Rasm tahlili"
                        }
                    }
                    repository.createConversation(
                        conversationId = conversationId,
                        title = initialTitle,
                        modelId = modelOption.id,
                        projectId = projectId
                    )
                } else {
                    repository.updateConversation(conversationId = conversationId)
                }

                val historyBefore = repository.getMessagesOnce(conversationId)
                repository.saveMessage(
                    conversationId = conversationId,
                    messageId = userMsgId,
                    role = "user",
                    content = savedUserText,
                    modelName = modelOption.displayName,
                    imagePath = imgPath
                )
                repository.updateConversation(conversationId = conversationId, incrementMessages = true)
                repository.incrementMyMessageCount()

                if (isNewConversation && (prompt.isNotBlank() || fileData != null)) {
                    launch {
                        val generatedTitle = aiService.generateTitle(
                            prompt.ifBlank { fileData?.displayName.orEmpty() }
                        )
                        if (!generatedTitle.isNullOrBlank()) {
                            repository.updateConversation(conversationId = conversationId, title = generatedTitle)
                        }
                    }
                }

                val projectInstructions = projectId?.let { id ->
                    projects.value.find { it.id == id }?.instructions
                }.orEmpty()

                if (shouldGenImage) {
                    val resolvedInputBitmap = bitmap ?: if (
                        lastChatImagePath != null &&
                        ImageGenService.looksLikeFollowUpImageEdit(prompt, hasRecentChatImage = true)
                    ) {
                        ImageAttachmentHelper.loadBitmapFromPath(lastChatImagePath)
                    } else {
                        null
                    }
                    delegated = true
                    generateImageReply(
                        conversationId = conversationId,
                        modelOption = modelOption,
                        userPrompt = prompt,
                        inputBitmap = resolvedInputBitmap,
                        aspectRatio = chosenRatio,
                        styleOption = chosenStyle,
                        preallocatedMsgId = preallocatedImageMsgId,
                        preallocatedCreatedAt = preallocatedImageCreatedAt,
                        preallocatedStartedAtMs = imageStartedNow
                    )
                } else {
                    delegated = true
                    streamAssistantReply(
                        conversationId = conversationId,
                        modelOption = modelOption,
                        historyMessages = historyBefore,
                        userPrompt = prompt,
                        attachedBitmap = bitmap,
                        attachedFileContext = fileData?.extractedPromptContext,
                        projectInstructions = projectInstructions
                    )
                }
            } catch (e: CancellationException) {
                if (preallocatedImageMsgId != null && !delegated) {
                    removeOptimistic(conversationId, preallocatedImageMsgId)
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed preparing message send", e)
                if (preallocatedImageMsgId != null && !delegated) {
                    removeOptimistic(conversationId, preallocatedImageMsgId)
                }
                _noticeMessage.value = "Xabarni yuborishda xatolik: ${e.message ?: "Internetni tekshiring"}"
            } finally {
                if (!delegated) {
                    _isGenerating.value = false
                    _isAwaitingFirstToken.value = false
                    if (preallocatedImageMsgId != null) {
                        _generatingImageMessageId.value = null
                        _generatingImageConversationId.value = null
                        _generatingImageStartedAtMs.value = 0L
                    }
                }
            }
        }
        if (shouldGenImage) {
            imageGenJob = launchedJob
        } else {
            streamingJob = launchedJob
        }
    }

    fun regenerateMessage(assistantMessageId: String) {
        if (_isGenerating.value) return
        val conversationId = _activeConversationId.value ?: return
        val requestedModel = preferences.value.selectedModel
        val modelOption = if (isModelUnlocked(requestedModel)) requestedModel else AlderModelOption.SPARK

        _isGenerating.value = true
        streamingJob = viewModelScope.launch {
            var delegated = false
            try {
                val allMessages = repository.getMessagesOnce(conversationId)
                val targetIdx = allMessages.indexOfFirst { it.id == assistantMessageId }
                if (targetIdx <= 0) return@launch
                val previousUser = allMessages.subList(0, targetIdx).lastOrNull { it.role == "user" }
                    ?: return@launch
                val historyBefore = allMessages.subList(0, allMessages.indexOf(previousUser))
                val bitmap = previousUser.imagePath?.let { ImageAttachmentHelper.loadBitmapFromPath(it) }
                val convo = conversations.value.find { it.id == conversationId }
                val projectInstructions = convo?.projectId?.let { id ->
                    projects.value.find { it.id == id }?.instructions
                }.orEmpty()

                val targetMsg = allMessages[targetIdx]
                val shouldRegenImage = targetMsg.imagePath != null ||
                    ImageGenService.shouldGenerateImage(
                        prompt = previousUser.content,
                        hasAttachedImage = bitmap != null,
                        forceImageMode = false
                    )

                allMessages.subList(targetIdx, allMessages.size).forEach { msg ->
                    removeOptimistic(conversationId, msg.id)
                    repository.deleteMessage(conversationId, msg.id)
                }

                delegated = true
                if (shouldRegenImage) {
                    generateImageReply(
                        conversationId = conversationId,
                        modelOption = modelOption,
                        userPrompt = previousUser.content,
                        inputBitmap = bitmap
                    )
                } else {
                    streamAssistantReply(
                        conversationId = conversationId,
                        modelOption = modelOption,
                        historyMessages = historyBefore,
                        userPrompt = previousUser.content,
                        attachedBitmap = bitmap,
                        projectInstructions = projectInstructions
                    )
                }
            } finally {
                if (!delegated) {
                    _isGenerating.value = false
                }
            }
        }
    }

    private suspend fun streamAssistantReply(
        conversationId: String,
        modelOption: AlderModelOption,
        historyMessages: List<MessageDoc>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileContext: String? = null,
        projectInstructions: String
    ) {
        val prefs = preferences.value
        val assistantMsgId = UUID.randomUUID().toString()
        val msgCreatedAt = Timestamp(Date(System.currentTimeMillis() + 50L))

        val targetBuffer = AtomicReference("")
        val streamDone = AtomicBoolean(false)
        var revealedLength = 0
        var startedTypewriter = false

        _isGenerating.value = true
        _isAwaitingFirstToken.value = true
        _streamingMessageId.value = null
        _streamingText.value = ""

        // Smooth keyboard typewriter coroutine revealing characters naturally
        val typewriterJob = viewModelScope.launch {
            while (!streamDone.get() || revealedLength < targetBuffer.get().length) {
                val target = targetBuffer.get()
                if (revealedLength < target.length) {
                    val trimmedTarget = target.trimStart()
                    // Hold back displaying text if AI is emitting an automatic <generate_image> tool tag
                    if (trimmedTarget.startsWith("<generate_image", ignoreCase = true) ||
                        (trimmedTarget.length < 16 && "<generate_image".startsWith(trimmedTarget, ignoreCase = true))
                    ) {
                        delay(20L)
                        continue
                    }
                    if (!startedTypewriter) {
                        startedTypewriter = true
                        _isAwaitingFirstToken.value = false
                        _streamingMessageId.value = assistantMsgId
                    }
                    val remaining = target.length - revealedLength
                    // Natural keyboard speed for normal prose; scales smoothly for huge code files
                    val step = when {
                        remaining > 450 -> (remaining / 10).coerceAtMost(72)
                        remaining > 180 -> 14
                        remaining > 80 -> 6
                        remaining > 25 -> 3
                        else -> 2
                    }
                    revealedLength = (revealedLength + step).coerceAtMost(target.length)
                    val slice = target.substring(0, revealedLength)
                    _streamingText.value = slice
                    putOptimistic(
                        conversationId,
                        MessageDoc(
                            id = assistantMsgId,
                            role = "model",
                            content = slice,
                            modelName = modelOption.displayName,
                            createdAt = msgCreatedAt
                        )
                    )
                    delay(18L)
                } else {
                    delay(20L)
                }
            }
        }

        try {
            val finalReply = aiService.streamReply(
                modelOption = modelOption,
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                attachedBitmap = attachedBitmap,
                attachedFileContext = attachedFileContext,
                style = prefs.responseStyle,
                extendedThinking = prefs.extendedThinking,
                customInstructions = prefs.customInstructions,
                projectInstructions = projectInstructions,
                onChunk = { partial ->
                    targetBuffer.set(partial)
                }
            )

            if (finalReply.isNotBlank()) {
                val autoImagePrompt = ImageGenService.extractGenerateImageTag(finalReply)
                if (autoImagePrompt != null) {
                    streamDone.set(true)
                    typewriterJob.cancel()
                    removeOptimistic(conversationId, assistantMsgId)
                    _streamingMessageId.value = null
                    _streamingText.value = ""
                    _isAwaitingFirstToken.value = false
                    val recentImagePath = historyMessages.lastOrNull { !it.imagePath.isNullOrBlank() }?.imagePath
                    val resolvedInputBitmap = attachedBitmap ?: if (
                        recentImagePath != null &&
                        ImageGenService.looksLikeFollowUpImageEdit(userPrompt, hasRecentChatImage = true)
                    ) {
                        ImageAttachmentHelper.loadBitmapFromPath(recentImagePath)
                    } else {
                        null
                    }
                    generateImageReply(
                        conversationId = conversationId,
                        modelOption = modelOption,
                        userPrompt = autoImagePrompt,
                        inputBitmap = resolvedInputBitmap
                    )
                    return
                }

                targetBuffer.set(finalReply)
                streamDone.set(true)
                // Let the typewriter animation finish revealing every character smoothly
                typewriterJob.join()

                // Lock final message in optimistic cache so it NEVER disappears after typing ends
                val finalDoc = MessageDoc(
                    id = assistantMsgId,
                    role = "model",
                    content = finalReply,
                    modelName = modelOption.displayName,
                    createdAt = msgCreatedAt
                )
                putOptimistic(conversationId, finalDoc)
                _streamingText.value = finalReply

                // Persist to Firestore cleanly in full
                repository.saveMessage(
                    conversationId = conversationId,
                    messageId = assistantMsgId,
                    role = "model",
                    content = finalReply,
                    modelName = modelOption.displayName
                )
                repository.updateConversation(conversationId = conversationId, incrementMessages = true)
            } else {
                streamDone.set(true)
                typewriterJob.cancel()
                val errDoc = MessageDoc(
                    id = assistantMsgId,
                    role = "model",
                    content = "Model bo'sh javob qaytardi. Iltimos, qayta urinib ko'ring.",
                    modelName = modelOption.displayName,
                    errorFlag = true,
                    createdAt = msgCreatedAt
                )
                putOptimistic(conversationId, errDoc)
                repository.saveMessage(
                    conversationId = conversationId,
                    messageId = assistantMsgId,
                    role = "model",
                    content = errDoc.content,
                    modelName = modelOption.displayName,
                    errorFlag = true
                )
            }
        } catch (e: TimeoutCancellationException) {
            streamDone.set(true)
            typewriterJob.cancel()
            Log.e(TAG, "AI generation timed out", e)
            val errText = "So'rov vaqti tugadi. Internet aloqasini tekshirib, qayta urinib ko'ring."
            putOptimistic(
                conversationId,
                MessageDoc(
                    id = assistantMsgId,
                    role = "model",
                    content = errText,
                    modelName = modelOption.displayName,
                    errorFlag = true,
                    createdAt = msgCreatedAt
                )
            )
            repository.saveMessage(
                conversationId = conversationId,
                messageId = assistantMsgId,
                role = "model",
                content = errText,
                modelName = modelOption.displayName,
                errorFlag = true
            )
        } catch (e: CancellationException) {
            streamDone.set(true)
            typewriterJob.cancel()
            val partialSoFar = targetBuffer.get()
            if (partialSoFar.isNotBlank()) {
                putOptimistic(
                    conversationId,
                    MessageDoc(
                        id = assistantMsgId,
                        role = "model",
                        content = partialSoFar,
                        modelName = modelOption.displayName,
                        createdAt = msgCreatedAt
                    )
                )
                viewModelScope.launch {
                    repository.saveMessage(
                        conversationId = conversationId,
                        messageId = assistantMsgId,
                        role = "model",
                        content = partialSoFar,
                        modelName = modelOption.displayName
                    )
                }
            }
            throw e
        } catch (e: Exception) {
            streamDone.set(true)
            typewriterJob.cancel()
            Log.e(TAG, "AI generation failed", e)
            val unwrapped = ImageGenService.unwrapErrorMessage(e)
            val rawLower = "$unwrapped ${e.message.orEmpty()}".lowercase()
            val detail = when {
                "app check" in rawLower || "403" in rawLower || "permission_denied" in rawLower ->
                    "Firebase App Check tekshiruvidan (403) o'tmadi. Firebase Console → Build → App Check bo'limida com.aistudio.klaudai.vqtrmz uchun reCAPTCHA Enterprise sozlang yoki APIs → Firebase AI Logic bo'limini tekshiring.\n(${unwrapped.take(160)})"
                "quota" in rawLower || "429" in rawLower || "resource_exhausted" in rawLower ->
                    "So'rovlar limiti vaqtincha tugadi. Birozdan so'ng qayta urinib ko'ring."
                "billing" in rawLower || "blaze" in rawLower ->
                    "Ushbu model uchun loyihada Blaze tarifi yoqilishi kerak."
                "unable to resolve host" in rawLower || "network" in rawLower || "failed to connect" in rawLower ->
                    "Internet aloqasi mavjud emas. Tarmoqni tekshirib qayta urinib ko'ring."
                unwrapped.isNotBlank() && !unwrapped.equals("Something unexpected happened.", ignoreCase = true) ->
                    "Xatolik: ${unwrapped.take(220)}"
                else ->
                    "So'rovni bajarib bo'lmadi (${e::class.java.simpleName}). Internet va ilova sozlamalarini tekshirib qayta urinib ko'ring."
            }
            putOptimistic(
                conversationId,
                MessageDoc(
                    id = assistantMsgId,
                    role = "model",
                    content = detail,
                    modelName = modelOption.displayName,
                    errorFlag = true,
                    createdAt = msgCreatedAt
                )
            )
            repository.saveMessage(
                conversationId = conversationId,
                messageId = assistantMsgId,
                role = "model",
                content = detail,
                modelName = modelOption.displayName,
                errorFlag = true
            )
        } finally {
            streamDone.set(true)
            _isGenerating.value = false
            _isAwaitingFirstToken.value = false
            _streamingMessageId.value = null
            _streamingText.value = ""
        }
    }

    private suspend fun generateImageReply(
        conversationId: String,
        modelOption: AlderModelOption,
        userPrompt: String,
        inputBitmap: Bitmap?,
        aspectRatio: ImageAspectRatio = _selectedAspectRatio.value,
        styleOption: ImageStyleOption = _selectedImageStyle.value,
        quickEdit: QuickImageEditAction? = null,
        preallocatedMsgId: String? = null,
        preallocatedCreatedAt: Timestamp? = null,
        preallocatedStartedAtMs: Long = 0L
    ) {
        val assistantMsgId = preallocatedMsgId ?: UUID.randomUUID().toString()
        val msgCreatedAt = preallocatedCreatedAt ?: Timestamp(Date(System.currentTimeMillis() + 50L))
        val startedAtMs = if (preallocatedStartedAtMs > 0L) preallocatedStartedAtMs else System.currentTimeMillis()
        val isEditing = inputBitmap != null

        _isGenerating.value = true
        _isAwaitingFirstToken.value = false
        _streamingMessageId.value = null
        _streamingText.value = ""

        _generatingImageModelName.value = modelOption.displayName
        _generatingImageQualityLabel.value = modelOption.imageQualityLabelUz
        _generatingImagePrompt.value = userPrompt.ifBlank {
            if (isEditing) "Rasm sifatini oshirish va yaxshilash" else "Zamonaviy san'at asari"
        }
        _generatingImageIsEditing.value = isEditing
        _generatingImageStartedAtMs.value = startedAtMs
        _generatingImageConversationId.value = conversationId
        _generatingImageMessageId.value = assistantMsgId

        putOptimistic(
            conversationId,
            MessageDoc(
                id = assistantMsgId,
                role = "model",
                content = "",
                modelName = modelOption.displayName,
                createdAt = msgCreatedAt
            )
        )

        try {
            val result = imageGenService.generateOrEditImage(
                modelOption = modelOption,
                userPrompt = userPrompt,
                inputBitmap = inputBitmap,
                aspectRatio = aspectRatio,
                styleOption = styleOption,
                quickEdit = quickEdit
            )

            val watermarkedBitmap = ImageAttachmentHelper.applyAlderWatermark(appContext, result.bitmap)
            // saveGeneratedBitmap caches watermarkedBitmap in LruCache — do NOT recycle it afterwards
            val savedPath = ImageAttachmentHelper.saveGeneratedBitmap(appContext, watermarkedBitmap)
                ?: throw IllegalStateException("Yaratilgan rasmni qurilmaga saqlab bo'lmadi.")
            refreshGalleryImages()

            // Increment daily 06:00 cycle image counter for non-admin accounts
            val currentDoc = profile.value
            if (currentDoc != null && !currentDoc.hasAdminAccess()) {
                val cycleKey = UserProfileDoc.currentSixAmCycleKey(System.currentTimeMillis())
                val nextCount = currentDoc.currentCycleImageCount(cycleKey) + 1L
                viewModelScope.launch {
                    repository.incrementDailyImageCount(cycleKey, nextCount)
                }
            }

            val caption = result.captionText.ifBlank {
                if (isEditing) {
                    "Rasm tahrirlandi (${modelOption.displayName} • ${modelOption.imageQualityLabelUz})."
                } else {
                    "Rasm tayyor (${modelOption.displayName} • ${modelOption.imageQualityLabelUz})."
                }
            }

            // Lock final image message in optimistic cache BEFORE clearing generating indicator
            val finalDoc = MessageDoc(
                id = assistantMsgId,
                role = "model",
                content = caption,
                modelName = modelOption.displayName,
                imagePath = savedPath,
                createdAt = msgCreatedAt
            )
            putOptimistic(conversationId, finalDoc)
            _generatingImageMessageId.value = null
            _generatingImageConversationId.value = null
            _generatingImageStartedAtMs.value = 0L

            repository.saveMessage(
                conversationId = conversationId,
                messageId = assistantMsgId,
                role = "model",
                content = caption,
                modelName = modelOption.displayName,
                imagePath = savedPath
            )
            repository.updateConversation(conversationId = conversationId, incrementMessages = true)
        } catch (e: CancellationException) {
            removeOptimistic(conversationId, assistantMsgId)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            val errText = ImageGenService.friendlyErrorUz(e)
            val errDoc = MessageDoc(
                id = assistantMsgId,
                role = "model",
                content = errText,
                modelName = modelOption.displayName,
                errorFlag = true,
                createdAt = msgCreatedAt
            )
            putOptimistic(conversationId, errDoc)
            _generatingImageMessageId.value = null
            _generatingImageConversationId.value = null
            _generatingImageStartedAtMs.value = 0L
            repository.saveMessage(
                conversationId = conversationId,
                messageId = assistantMsgId,
                role = "model",
                content = errText,
                modelName = modelOption.displayName,
                errorFlag = true
            )
        } finally {
            _generatingImageMessageId.value = null
            _generatingImageConversationId.value = null
            _generatingImageStartedAtMs.value = 0L
            _isGenerating.value = false
            imageGenJob = null
        }
    }

    fun stopGeneration() {
        streamingJob?.cancel()
        streamingJob = null
        imageGenJob?.cancel()
        imageGenJob = null
        _generatingImageMessageId.value = null
        _generatingImageConversationId.value = null
        _generatingImageStartedAtMs.value = 0L
        _isGenerating.value = false
    }

    fun updateFeedback(messageId: String, feedback: Int) {
        val convoId = _activeConversationId.value ?: return
        viewModelScope.launch {
            repository.updateMessageFeedback(convoId, messageId, feedback)
        }
    }

    fun togglePin(conversation: ConversationDoc) {
        viewModelScope.launch {
            repository.updateConversation(conversationId = conversation.id, pinned = !conversation.pinned)
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            repository.updateConversation(conversationId = conversationId, title = newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
        }
    }

    fun createProject(name: String, description: String, instructions: String, colorIndex: Int) {
        viewModelScope.launch {
            val res = repository.createProject(name, description, instructions, colorIndex)
            if (res.isSuccess) {
                _noticeMessage.value = "«$name» loyihasi yaratildi"
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_activeProjectId.value == projectId) {
                _activeProjectId.value = null
            }
        }
    }

    // --- Notifications ---
    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val unread = notifications.value.filter { !it.readFlag }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { repository.markNotificationRead(it.id) }
            _noticeMessage.value = "Barcha bildirishnomalar o'qildi"
        }
    }

    // --- Model Unlock Requests (with duration 30/60/90 days) ---
    fun submitModelRequest(model: AlderModelOption, note: String, durationDays: Int = 30) {
        val doc = profile.value ?: return
        viewModelScope.launch {
            val res = repository.submitModelRequest(
                userEmail = doc.email,
                userDisplayName = doc.displayName.ifBlank { doc.username },
                model = model,
                note = note,
                durationDays = durationDays
            )
            _noticeMessage.value = if (res.isSuccess) {
                "${model.displayName} ($durationDays kun) uchun so'rov saqlandi"
            } else {
                "So'rov yuborishda xatolik yuz berdi"
            }
        }
    }

    // --- Admin Actions ---
    /**
     * Grants or removes a model for a user with an exact duration:
     * durationDays > 0 (e.g. 30, 60, 90) -> active for N days, auto-expires after.
     * durationDays == 0 -> unlimited access.
     * durationDays < 0 -> revoke model access.
     */
    fun adminGrantModelWithDuration(
        targetUser: UserProfileDoc,
        model: AlderModelOption,
        durationDays: Int
    ) {
        if (!isAdmin.value || model.isFreeModel) return
        val currentModels = targetUser.unlockedModels.toMutableList()
        val currentExpiries = targetUser.modelExpiries.toMutableMap()
        val nowMs = System.currentTimeMillis()

        val notifyTitle: String?
        val notifyBody: String?

        if (durationDays < 0) {
            currentModels.remove(model.id)
            currentExpiries.remove(model.id)
            notifyTitle = "${model.displayName} o'chirildi"
            notifyBody = "Administrator ${model.displayName} modeliga ruxsatni to'xtatdi."
        } else {
            if (!currentModels.contains(model.id)) currentModels.add(model.id)
            if (durationDays == 0) {
                currentExpiries[model.id] = 0L
                notifyTitle = "${model.displayName} ochildi!"
                notifyBody = "Administrator sizga ${model.displayName} modelini cheksiz muddatga faollashtirdi."
            } else {
                val existingExpiry = currentExpiries[model.id] ?: 0L
                val baseMs = maxOf(nowMs, existingExpiry)
                currentExpiries[model.id] = baseMs + durationDays.toLong() * 24L * 60L * 60L * 1000L
                notifyTitle = "${model.displayName} ochildi ($durationDays kun)!"
                notifyBody = "Administrator sizga ${model.displayName} modelini $durationDays kunga faollashtirdi. Muddat tugagach u avtomatik yopiladi."
            }
        }

        val cleanModels = (currentModels + AlderModelOption.DEFAULT_FREE_ID).distinct()
        val nextPlan = when {
            cleanModels.contains(AlderModelOption.ULTRA.id) -> "ultra"
            cleanModels.contains(AlderModelOption.PRIME.id) -> "enterprise"
            cleanModels.size > 1 -> "pro"
            else -> "free"
        }

        viewModelScope.launch {
            val res = repository.adminSetUserModels(
                targetUserId = targetUser.userId.ifBlank { targetUser.id },
                unlockedModels = cleanModels,
                modelExpiries = currentExpiries,
                planLabel = nextPlan,
                accountActive = targetUser.accountActive,
                notifyTitle = notifyTitle,
                notifyBody = notifyBody
            )
            if (res.isSuccess) {
                _noticeMessage.value = when {
                    durationDays < 0 -> "${model.displayName} ruxsati olib tashlandi"
                    durationDays == 0 -> "${model.displayName} cheksiz muddatga ochildi"
                    else -> "${model.displayName} $durationDays kunga ochildi (${targetUser.email})"
                }
            } else {
                _noticeMessage.value = "Modelni yangilashda xatolik yuz berdi."
            }
        }
    }

    fun adminGrantModelByEmail(email: String, model: AlderModelOption, durationDays: Int) {
        val cleanEmail = email.trim().lowercase()
        val matched = allUsers.value.firstOrNull { it.email.trim().lowercase() == cleanEmail }
        if (matched == null) {
            _noticeMessage.value = "«$email» emaili bilan foydalanuvchi topilmadi."
            return
        }
        adminGrantModelWithDuration(matched, model, durationDays)
    }

    fun adminToggleUserActive(targetUser: UserProfileDoc) {
        if (!isAdmin.value) return
        val nextActive = !targetUser.accountActive
        viewModelScope.launch {
            val res = repository.adminSetUserModels(
                targetUserId = targetUser.userId.ifBlank { targetUser.id },
                unlockedModels = targetUser.unlockedModels,
                modelExpiries = targetUser.modelExpiries,
                planLabel = targetUser.planLabel,
                accountActive = nextActive
            )
            if (res.isSuccess) {
                _noticeMessage.value = if (nextActive) "Hisob faollashtirildi" else "Hisob bloklandi"
            }
        }
    }

    fun adminResetUserDailyImages(targetUser: UserProfileDoc) {
        if (!isAdmin.value) return
        val cycleKey = UserProfileDoc.currentSixAmCycleKey(System.currentTimeMillis())
        viewModelScope.launch {
            val res = repository.adminResetDailyImages(
                targetUserId = targetUser.userId.ifBlank { targetUser.id },
                cycleKey = cycleKey
            )
            if (res.isSuccess) {
                _noticeMessage.value = "${targetUser.displayName} kunlik rasm limiti tozalandi"
            } else {
                _noticeMessage.value = "Limitni tozalashda xatolik yuz berdi"
            }
        }
    }

    fun adminResolveRequest(
        request: ModelRequestDoc,
        approve: Boolean,
        reply: String,
        durationDays: Int = 30
    ) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            val res = repository.adminResolveModelRequest(request, approve, reply, durationDays)
            if (res.isSuccess) {
                _noticeMessage.value = if (approve) {
                    val label = if (durationDays == 0) "cheksiz" else "$durationDays kun"
                    "So'rov tasdiqlandi ($label)"
                } else {
                    "So'rov rad etildi"
                }
            }
        }
    }

    fun adminSaveModelPricing(
        modelId: String,
        price30Days: Long,
        price60Days: Long,
        price90Days: Long,
        telegramHandle: String
    ) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            val res = repository.adminSaveModelPricing(
                modelId = modelId,
                price30Days = price30Days,
                price60Days = price60Days,
                price90Days = price90Days,
                telegramHandle = telegramHandle
            )
            _noticeMessage.value = if (res.isSuccess) {
                "Narx saqlandi va barcha foydalanuvchilarda yangilandi"
            } else {
                "Narxni saqlashda xatolik yuz berdi"
            }
        }
    }

    fun adminPublishAnnouncement(title: String, body: String, kind: String) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            val res = repository.adminPublishAnnouncement(title, body, kind)
            if (res.isSuccess) {
                _noticeMessage.value = "E'lon barcha foydalanuvchilarga yuborildi"
            }
        }
    }

    fun adminDeleteAnnouncement(id: String) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            val res = repository.adminDeleteAnnouncement(id)
            if (res.isSuccess) {
                _noticeMessage.value = "E'lon o'chirildi"
            }
        }
    }
}
