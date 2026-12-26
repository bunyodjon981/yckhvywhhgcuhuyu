package com.example.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AlderVoiceAssistant
import com.example.ai.ArtifactItem
import com.example.data.ConversationDoc
import com.example.ui.components.AccountSheet
import com.example.ui.components.ArtifactViewerSheet
import com.example.ui.components.AttachmentToolsSheet
import com.example.ui.components.ClaudeComposerBar
import com.example.ui.components.ClaudeDrawerContent
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CreateProjectDialog
import com.example.ui.components.KlaudDestination
import com.example.ui.components.ModelSelectorSheet
import com.example.ui.components.RenameConversationDialog
import com.example.ui.components.ResponseStyleSheet
import com.example.security.AppLockManager
import com.example.ui.components.VoiceLiveOverlay
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AppLockSettingsDialog
import com.example.ui.screens.ArtifactsScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.ModelStoreScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WidgetSettingsDialog
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import com.example.widget.AlderWidgetContract
import kotlinx.coroutines.launch

@Composable
fun KlaudApp(
    viewModel: KlaudViewModel,
    onSignOutConfirmed: () -> Unit,
    lockManager: AppLockManager? = null,
    pendingWidgetAction: String? = null,
    onConsumeWidgetAction: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val modelPricing by viewModel.modelPricing.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.currentTimeMs.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val artifacts by viewModel.artifacts.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val myModelRequests by viewModel.myModelRequests.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val allModelRequests by viewModel.allModelRequests.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val attachedBitmap by viewModel.attachedBitmap.collectAsStateWithLifecycle()
    val attachedFile by viewModel.attachedFile.collectAsStateWithLifecycle()
    val streamingMessageId by viewModel.streamingMessageId.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isAwaitingFirstToken by viewModel.isAwaitingFirstToken.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val imageModeEnabled by viewModel.imageModeEnabled.collectAsStateWithLifecycle()
    val selectedAspectRatio by viewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedImageStyle by viewModel.selectedImageStyle.collectAsStateWithLifecycle()
    val galleryImages by viewModel.galleryImages.collectAsStateWithLifecycle()
    val generatingImageMessageId by viewModel.generatingImageMessageId.collectAsStateWithLifecycle()
    val generatingImageModelName by viewModel.generatingImageModelName.collectAsStateWithLifecycle()
    val generatingImageQualityLabel by viewModel.generatingImageQualityLabel.collectAsStateWithLifecycle()
    val generatingImagePrompt by viewModel.generatingImagePrompt.collectAsStateWithLifecycle()
    val generatingImageIsEditing by viewModel.generatingImageIsEditing.collectAsStateWithLifecycle()
    val generatingImageStartedAtMs by viewModel.generatingImageStartedAtMs.collectAsStateWithLifecycle()
    val generatingImageConversationId by viewModel.generatingImageConversationId.collectAsStateWithLifecycle()
    val noticeMessage by viewModel.noticeMessage.collectAsStateWithLifecycle()

    val voiceAssistant = remember(context) { AlderVoiceAssistant(context.applicationContext) }
    val speakingMessageId by voiceAssistant.speakingMessageId.collectAsStateWithLifecycle()
    DisposableEffect(voiceAssistant) {
        onDispose { voiceAssistant.release() }
    }

    // Sheets & Dialogs state
    var showVoiceLiveOverlay by remember { mutableStateOf(false) }
    var showWidgetSettings by remember { mutableStateOf(false) }
    var showAppLockSettings by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var renamingConversation by remember { mutableStateOf<ConversationDoc?>(null) }
    var deletingConversation by remember { mutableStateOf<ConversationDoc?>(null) }
    var viewingArtifact by remember { mutableStateOf<ArtifactItem?>(null) }
    var viewingArtifactStartInPreview by remember { mutableStateOf(false) }

    val resolvedLockManager = remember(lockManager, context) {
        lockManager ?: AppLockManager(context.applicationContext)
    }
    val lockState by resolvedLockManager.state.collectAsStateWithLifecycle()
    val appLockSummary = remember(lockState) {
        if (!lockState.isLockEnabled) {
            "O'chirilgan"
        } else {
            val extras = buildList {
                if (lockState.faceEnabled) add("Yuz")
                if (lockState.biometricEnabled) add("Barmoq izi")
            }
            if (extras.isEmpty()) lockState.lockType.labelUz
            else "${lockState.lockType.labelUz} (${extras.joinToString(", ")})"
        }
    }

    // Sync live voice status with home screen voice widget
    LaunchedEffect(showVoiceLiveOverlay) {
        AlderWidgetContract.setVoiceActive(context, showVoiceLiveOverlay)
    }

    // Handle 1-tap widget shortcuts
    LaunchedEffect(pendingWidgetAction) {
        when (pendingWidgetAction) {
            AlderWidgetContract.TARGET_NEW_CHAT -> {
                showVoiceLiveOverlay = false
                viewModel.startNewChat()
                onConsumeWidgetAction()
            }

            AlderWidgetContract.TARGET_CHAT_FOCUS -> {
                showVoiceLiveOverlay = false
                viewModel.setDestination(KlaudDestination.CHAT)
                onConsumeWidgetAction()
            }

            AlderWidgetContract.TARGET_IMAGE_MODE -> {
                showVoiceLiveOverlay = false
                viewModel.setDestination(KlaudDestination.CHAT)
                viewModel.enableImageMode()
                onConsumeWidgetAction()
            }

            AlderWidgetContract.TARGET_VOICE_START -> {
                viewModel.setDestination(KlaudDestination.CHAT)
                showVoiceLiveOverlay = true
                onConsumeWidgetAction()
            }

            AlderWidgetContract.TARGET_VOICE_STOP -> {
                showVoiceLiveOverlay = false
                onConsumeWidgetAction()
            }
        }
    }

    val unlockedModelsCount = remember(profile, isAdmin, currentTimeMs) { viewModel.unlockedModelsCount() }
    val planLabelUz = remember(profile, isAdmin, currentTimeMs) { viewModel.planLabelUz() }
    val dailyQuotaLabel = remember(profile, isAdmin, currentTimeMs) { viewModel.dailyImageQuotaLabel() }
    val displayName = profile?.displayName?.ifBlank { preferences.userName } ?: preferences.userName
    val usernameHandle = profile?.username.orEmpty()
    val userEmail = profile?.email.orEmpty()

    // Android zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.attachImage(uri)
    }

    // Android zero-permission Document Picker for .zip and code files
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.attachFile(uri)
    }

    // Android Voice Dictation via RecognizerIntent
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.appendVoiceText(spoken)
            }
        }
    }

    fun launchVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Alder'ga gapiring…")
            }
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            scope.launch {
                snackbarHostState.showSnackbar("Ovozli kiritish ushbu qurilmada mavjud emas")
            }
        }
    }

    fun sharePlainText(text: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Ulashish"))
    }

    LaunchedEffect(noticeMessage) {
        noticeMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeNotice()
        }
    }

    // Back navigation from secondary destinations returns cleanly to Chat
    BackHandler(enabled = currentDestination != KlaudDestination.CHAT) {
        viewModel.setDestination(KlaudDestination.CHAT)
    }

    val activeConversationTitle = remember(activeConversationId, conversations) {
        conversations.find { it.id == activeConversationId }?.title ?: "Yangi suhbat"
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            ClaudeDrawerContent(
                conversations = conversations,
                activeConversationId = activeConversationId,
                currentDestination = currentDestination,
                searchQuery = searchQuery,
                onSearchChange = viewModel::updateSearchQuery,
                userName = displayName,
                usernameHandle = usernameHandle,
                planLabelUz = planLabelUz,
                unlockedModelsCount = unlockedModelsCount,
                unreadNotificationsCount = unreadNotificationsCount,
                isAdmin = isAdmin,
                artifactCount = artifacts.size,
                galleryCount = galleryImages.size,
                projectCount = projects.size,
                onNewChat = {
                    viewModel.startNewChat()
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.openConversation(id)
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onSelectDestination = { dest ->
                    viewModel.setDestination(dest)
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onPinToggle = viewModel::togglePin,
                onRenameRequest = { renamingConversation = it },
                onDeleteRequest = { deletingConversation = it },
                onToggleTheme = viewModel::cycleThemeQuick,
                onOpenAccountSheet = {
                    if (!isExpanded) scope.launch { drawerState.close() }
                    showAccountSheet = true
                }
            )
        }

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                topBar = {
                    ClaudeTopBar(
                        showMenuButton = !isExpanded,
                        currentDestination = currentDestination,
                        selectedModelLabel = preferences.selectedModel.displayName,
                        unreadNotificationsCount = unreadNotificationsCount,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenModelSelector = { showModelSheet = true },
                        onOpenNotifications = { viewModel.setDestination(KlaudDestination.NOTIFICATIONS) },
                        onNewChat = { viewModel.startNewChat() }
                    )
                },
                bottomBar = {
                    if (currentDestination == KlaudDestination.CHAT) {
                        ClaudeComposerBar(
                            inputText = inputText,
                            onInputChange = viewModel::updateInputText,
                            attachedBitmap = attachedBitmap,
                            onClearAttachment = viewModel::clearAttachment,
                            attachedFile = attachedFile,
                            onClearFileAttachment = viewModel::clearFileAttachment,
                            isStreaming = isGenerating,
                            extendedThinking = preferences.extendedThinking,
                            onToggleThinking = viewModel::toggleExtendedThinking,
                            imageModeEnabled = imageModeEnabled,
                            onToggleImageMode = viewModel::toggleImageMode,
                            selectedAspectRatio = selectedAspectRatio,
                            onSelectAspectRatio = viewModel::selectAspectRatio,
                            selectedImageStyle = selectedImageStyle,
                            onSelectImageStyle = viewModel::selectImageStyle,
                            dailyImageQuotaLabel = dailyQuotaLabel,
                            selectedStyle = preferences.responseStyle,
                            onOpenAttachments = { showAttachmentSheet = true },
                            onOpenStyleSheet = { showStyleSheet = true },
                            onVoiceInput = { showVoiceLiveOverlay = true },
                            onSend = viewModel::sendMessage,
                            onStop = viewModel::stopGeneration,
                            showDisclaimer = messages.isEmpty()
                        )
                    }
                }
            ) { innerPadding ->
                Crossfade(
                    targetState = currentDestination,
                    animationSpec = tween(200),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    label = "main_destination_switch"
                ) { dest ->
                    when (dest) {
                        KlaudDestination.CHAT -> {
                            ChatScreen(
                                messages = messages,
                                streamingMessageId = streamingMessageId,
                                streamingText = streamingText,
                                isAwaitingFirstToken = isAwaitingFirstToken,
                                generatingImageMessageId = if (generatingImageConversationId == activeConversationId) generatingImageMessageId else null,
                                generatingImageModelName = generatingImageModelName,
                                generatingImageQualityLabel = generatingImageQualityLabel,
                                generatingImagePrompt = generatingImagePrompt,
                                generatingImageIsEditing = generatingImageIsEditing,
                                generatingImageStartedAtMs = generatingImageStartedAtMs,
                                activeProject = activeProject,
                                userName = displayName,
                                conversationId = activeConversationId.orEmpty(),
                                conversationTitle = activeConversationTitle,
                                onQuickPrompt = viewModel::sendQuickPrompt,
                                onFeedback = viewModel::updateFeedback,
                                onRegenerate = viewModel::regenerateMessage,
                                onShareText = ::sharePlainText,
                                onDownloadImage = viewModel::downloadImage,
                                onShareImage = viewModel::shareImage,
                                onQuickEditImage = viewModel::quickEditImage,
                                speakingMessageId = speakingMessageId,
                                onToggleSpeakMessage = voiceAssistant::toggleReadMessage,
                                onOpenArtifact = { item ->
                                    viewingArtifactStartInPreview = item.isHtml
                                    viewingArtifact = item
                                },
                                onOpenArtifactPreview = { item, startInPreview ->
                                    viewingArtifactStartInPreview = startInPreview
                                    viewingArtifact = item
                                },
                                onDownloadFile = viewModel::downloadArtifact,
                                onDownloadZip = viewModel::downloadZipBundle,
                                onRetryError = viewModel::regenerateMessage
                            )
                        }

                        KlaudDestination.GALLERY -> {
                            GalleryScreen(
                                items = galleryImages,
                                onBack = { viewModel.setDestination(KlaudDestination.CHAT) },
                                onDownloadBitmap = { bmp, _ -> viewModel.downloadImage(bmp) },
                                onShareBitmap = { bmp, _ -> viewModel.shareImage(bmp) },
                                onReeditImage = viewModel::openImageForReedit
                            )
                        }

                        KlaudDestination.PROJECTS -> {
                            ProjectsScreen(
                                projects = projects,
                                conversations = conversations,
                                onCreateProjectClick = { showCreateProjectDialog = true },
                                onStartChatInProject = { project ->
                                    viewModel.startNewChat(projectId = project.id)
                                },
                                onDeleteProject = { project ->
                                    viewModel.deleteProject(project.id)
                                }
                            )
                        }

                        KlaudDestination.ARTIFACTS -> {
                            ArtifactsScreen(
                                artifacts = artifacts,
                                onOpenArtifact = { item, startInPreview ->
                                    viewingArtifactStartInPreview = startInPreview
                                    viewingArtifact = item
                                },
                                onDownloadArtifact = viewModel::downloadArtifact,
                                onDownloadAllZip = viewModel::downloadZipBundle
                            )
                        }

                        KlaudDestination.MODELS -> {
                            ModelStoreScreen(
                                profile = profile,
                                selectedModel = preferences.selectedModel,
                                modelPricing = modelPricing,
                                currentTimeMs = currentTimeMs,
                                myRequests = myModelRequests,
                                isAdmin = isAdmin,
                                onSelectAndUseModel = { model ->
                                    viewModel.setModel(model)
                                    viewModel.setDestination(KlaudDestination.CHAT)
                                },
                                onSubmitUnlockRequest = viewModel::submitModelRequest
                            )
                        }

                        KlaudDestination.NOTIFICATIONS -> {
                            NotificationsScreen(
                                notifications = notifications,
                                announcements = announcements,
                                onMarkRead = viewModel::markNotificationRead,
                                onMarkAllRead = viewModel::markAllNotificationsRead
                            )
                        }

                        KlaudDestination.SETTINGS -> {
                            SettingsScreen(
                                profile = profile,
                                preferences = preferences,
                                isAdmin = isAdmin,
                                unreadNotificationsCount = unreadNotificationsCount,
                                onSetTheme = viewModel::setThemeMode,
                                onSetStyle = viewModel::setStyle,
                                onSetThinking = viewModel::setExtendedThinking,
                                onSetNotifications = viewModel::setNotificationsEnabled,
                                onSaveProfile = viewModel::saveProfile,
                                onOpenModelStore = { viewModel.setDestination(KlaudDestination.MODELS) },
                                onOpenNotifications = { viewModel.setDestination(KlaudDestination.NOTIFICATIONS) },
                                onOpenAdminPanel = { viewModel.setDestination(KlaudDestination.ADMIN) },
                                onOpenAccountSheet = { showAccountSheet = true },
                                onOpenWidgets = { showWidgetSettings = true },
                                onOpenAppLock = { showAppLockSettings = true },
                                appLockSummary = appLockSummary,
                                onSignOutRequest = { showSignOutDialog = true }
                            )
                        }

                        KlaudDestination.ADMIN -> {
                            AdminPanelScreen(
                                allUsers = allUsers,
                                allRequests = allModelRequests,
                                announcements = announcements,
                                modelPricing = modelPricing,
                                currentTimeMs = currentTimeMs,
                                onGrantUserModel = viewModel::adminGrantModelWithDuration,
                                onGrantModelByEmail = viewModel::adminGrantModelByEmail,
                                onToggleUserActive = viewModel::adminToggleUserActive,
                                onResetUserDailyImages = viewModel::adminResetUserDailyImages,
                                onResolveRequest = viewModel::adminResolveRequest,
                                onSaveModelPricing = viewModel::adminSaveModelPricing,
                                onPublishAnnouncement = viewModel::adminPublishAnnouncement,
                                onDeleteAnnouncement = viewModel::adminDeleteAnnouncement
                            )
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = drawerContent,
                content = mainContent
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = drawerContent,
                content = mainContent
            )
        }
    }

    // Full-screen animated Voice Live AI Agent Overlay
    if (showVoiceLiveOverlay) {
        VoiceLiveOverlay(
            voiceAssistant = voiceAssistant,
            modelName = preferences.selectedModel.displayName,
            onAskVoiceAi = viewModel::askVoiceAgent,
            onDismiss = { showVoiceLiveOverlay = false }
        )
    }

    if (showWidgetSettings) {
        WidgetSettingsDialog(
            onDismiss = { showWidgetSettings = false }
        )
    }

    if (showAppLockSettings) {
        AppLockSettingsDialog(
            lockManager = resolvedLockManager,
            onDismiss = { showAppLockSettings = false }
        )
    }

    // Modal Bottom Sheets & Dialogs
    if (showModelSheet) {
        ModelSelectorSheet(
            selectedModel = preferences.selectedModel,
            profile = profile,
            isAdmin = isAdmin,
            modelPricing = modelPricing,
            currentTimeMs = currentTimeMs,
            onSelectModel = viewModel::setModel,
            onOpenModelStore = { viewModel.setDestination(KlaudDestination.MODELS) },
            onDismiss = { showModelSheet = false }
        )
    }

    if (showAccountSheet) {
        AccountSheet(
            displayName = displayName,
            usernameHandle = usernameHandle,
            email = userEmail,
            planLabelUz = planLabelUz,
            unlockedModelsCount = unlockedModelsCount,
            onOpenSettings = { viewModel.setDestination(KlaudDestination.SETTINGS) },
            onOpenModels = { viewModel.setDestination(KlaudDestination.MODELS) },
            onSignOutRequest = { showSignOutDialog = true },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showAttachmentSheet) {
        AttachmentToolsSheet(
            onPickImage = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickFile = {
                filePickerLauncher.launch(
                    arrayOf(
                        "application/zip",
                        "application/x-zip-compressed",
                        "application/octet-stream",
                        "text/*",
                        "application/json",
                        "application/xml",
                        "application/javascript"
                    )
                )
            },
            onInsertPrompt = { template ->
                viewModel.updateInputText(template)
            },
            onStartImageMode = viewModel::enableImageMode,
            onDismiss = { showAttachmentSheet = false }
        )
    }

    if (showStyleSheet) {
        ResponseStyleSheet(
            selectedStyle = preferences.responseStyle,
            onSelectStyle = viewModel::setStyle,
            onDismiss = { showStyleSheet = false }
        )
    }

    viewingArtifact?.let { artifact ->
        ArtifactViewerSheet(
            artifact = artifact,
            startInPreview = viewingArtifactStartInPreview,
            onDownload = viewModel::downloadArtifact,
            onShare = { sharePlainText(it.code) },
            onDismiss = { viewingArtifact = null }
        )
    }

    renamingConversation?.let { convo ->
        RenameConversationDialog(
            currentTitle = convo.title,
            onConfirm = { newTitle ->
                viewModel.renameConversation(convo.id, newTitle)
                renamingConversation = null
            },
            onDismiss = { renamingConversation = null }
        )
    }

    deletingConversation?.let { convo ->
        ConfirmDeleteDialog(
            title = "Suhbatni o'chirish",
            message = "«${convo.title}» suhbatini butunlay o'chirmoqchimisiz?",
            onConfirm = {
                viewModel.deleteConversation(convo.id)
                deletingConversation = null
            },
            onDismiss = { deletingConversation = null }
        )
    }

    if (showCreateProjectDialog) {
        CreateProjectDialog(
            onConfirm = { name, desc, instructions, colorIdx ->
                viewModel.createProject(name, desc, instructions, colorIdx)
                showCreateProjectDialog = false
            },
            onDismiss = { showCreateProjectDialog = false }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = {
                Text(
                    "Hisobdan chiqish",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily)
                )
            },
            text = {
                Text(
                    "Alder agent hisobingizdan chiqmoqchimisiz? Barcha suhbatlaringiz xavfsiz saqlanib qoladi.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOutConfirmed()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Chiqish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Bekor qilish")
                }
            }
        )
    }
}

@Composable
private fun ClaudeTopBar(
    showMenuButton: Boolean,
    currentDestination: KlaudDestination,
    selectedModelLabel: String,
    unreadNotificationsCount: Int,
    onOpenDrawer: () -> Unit,
    onOpenModelSelector: () -> Unit,
    onOpenNotifications: () -> Unit,
    onNewChat: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showMenuButton) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("top_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Yon menyuni ochish",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(23.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }

            // Centered Alder Model Selector Pill or Destination title
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (currentDestination == KlaudDestination.CHAT) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ext.composerBackground.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenModelSelector)
                            .testTag("model_selector_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = selectedModelLabel,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = NewsreaderFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Modelni almashtirish",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = when (currentDestination) {
                            KlaudDestination.GALLERY -> "Mening rasmlarim"
                            KlaudDestination.PROJECTS -> "Loyihalar"
                            KlaudDestination.ARTIFACTS -> "Artefaktlar"
                            KlaudDestination.MODELS -> "Modellar"
                            KlaudDestination.NOTIFICATIONS -> "Bildirishnomalar"
                            KlaudDestination.SETTINGS -> "Sozlamalar"
                            KlaudDestination.ADMIN -> "Admin panel"
                            KlaudDestination.CHAT -> ""
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Notifications bell icon with unread indicator dot
            Box {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("top_notifications_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Bildirishnomalar",
                        tint = if (currentDestination == KlaudDestination.NOTIFICATIONS) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (unreadNotificationsCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-10).dp, y = 10.dp)
                            .size(9.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
            }

            // Right New Chat compose icon
            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("top_new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Yangi suhbat",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}
