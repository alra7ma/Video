package com.vidiohatak.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import com.vidiohatak.ui.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vidiohatak.media.MediaInspector
import com.vidiohatak.notifications.AppNotificationManager
import com.vidiohatak.platform.SharedLinkPayload
import com.vidiohatak.platform.ShortcutAction
import com.vidiohatak.settings.SettingsViewModel
import com.vidiohatak.storage.StorageWorkspaceManager
import com.vidiohatak.ui.components.CellularConsentDialog
import com.vidiohatak.ui.components.LinkInspectorModal
import com.vidiohatak.ui.components.SmartMediaAnalyzerSheet
import com.vidiohatak.ui.components.VidiohatakLogoMark
import com.vidiohatak.ui.screens.AiStudioScreen
import com.vidiohatak.ui.screens.AutomationScreen
import com.vidiohatak.ui.screens.BackupAndSecurityScreen
import com.vidiohatak.ui.screens.BatchDownloadProScreen
import com.vidiohatak.ui.screens.DownloadsScreen
import com.vidiohatak.ui.screens.DuplicateIntelligenceScreen
import com.vidiohatak.ui.screens.HomeScreen
import com.vidiohatak.ui.screens.NotificationsScreen
import com.vidiohatak.ui.screens.PersonalMediaLibraryScreen
import com.vidiohatak.ui.screens.SettingsScreen
import com.vidiohatak.ui.screens.SmartLinkInboxScreen
import com.vidiohatak.ui.screens.SplashScreen
import com.vidiohatak.ui.screens.StudioHubScreen
import com.vidiohatak.ui.screens.SubtitleStudioScreen
import com.vidiohatak.ui.screens.UltimatePlayerScreen
import com.vidiohatak.ui.screens.aicreator.AiVideoCreatorScreen
import com.vidiohatak.ui.screens.audiostudio.AudioStudioScreen
import com.vidiohatak.ui.screens.camera.ProCameraStudioScreen
import com.vidiohatak.ui.screens.intelligence.SpeechVideoIntelligenceScreen
import com.vidiohatak.ui.screens.multitrack.MultiTrackStudioScreen
import com.vidiohatak.ui.screens.photostudio.PhotoEditingStudioScreen
import com.vidiohatak.ui.screens.photostudio.PhotoToVideoStudioScreen
import com.vidiohatak.ui.screens.separation.AudioSeparationScreen
import com.vidiohatak.ui.screens.videostudio.VideoStudioScreen
import com.vidiohatak.ui.screens.visuallab.VideoEnhancementLabScreen
import com.vidiohatak.ui.theme.VidiohatakTheme
import com.vidiohatak.domain.AssistantActionType
import com.vidiohatak.domain.DownloadStatus
import com.vidiohatak.domain.MediaType
import com.vidiohatak.ui.screens.management.AppUpdatesScreen
import com.vidiohatak.ui.screens.management.CapabilityCenterScreen
import com.vidiohatak.ui.screens.management.EnhancedProjectsScreen
import com.vidiohatak.ui.screens.management.EnhancedStatsScreen
import com.vidiohatak.ui.screens.management.MediaRecoveryScreen
import com.vidiohatak.ui.screens.management.OperationLogScreen
import com.vidiohatak.ui.screens.management.PrivacyPolicyScreen
import com.vidiohatak.ui.screens.management.PrivateVaultScreen
import com.vidiohatak.ui.screens.management.SmartSharingAndLanScreen
import com.vidiohatak.ui.screens.management.SmartStorageScreen
import com.vidiohatak.ui.screens.management.VoiceCommandAndAiAssistantScreen
import com.vidiohatak.ui.screens.management.WorkflowRecipesScreen
import com.vidiohatak.ui.viewmodel.AiVideoCreatorViewModel
import com.vidiohatak.ui.viewmodel.AudioSeparationViewModel
import com.vidiohatak.ui.viewmodel.AudioStudioViewModel
import com.vidiohatak.ui.viewmodel.LibraryAndPlayerViewModel
import com.vidiohatak.ui.viewmodel.MainAppViewModel
import com.vidiohatak.ui.viewmodel.ManagementEcosystemViewModel
import com.vidiohatak.ui.viewmodel.MultiTrackStudioViewModel
import com.vidiohatak.ui.viewmodel.PhotoStudioViewModel
import com.vidiohatak.ui.viewmodel.ProCameraViewModel
import com.vidiohatak.ui.viewmodel.SpeechVideoIntelligenceViewModel
import com.vidiohatak.ui.viewmodel.VideoStudioViewModel
import com.vidiohatak.ui.viewmodel.VisualLabViewModel
import kotlinx.coroutines.launch

enum class MainTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    DOWNLOADS(R.string.nav_downloads, Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
    LIBRARY(R.string.nav_library, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_library"),
    STUDIO(R.string.nav_studio, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio")
}

sealed interface SubRoute {
    data object None : SubRoute
    data object SmartLinkInbox : SubRoute
    data object BatchDownloadPro : SubRoute
    data object Duplicates : SubRoute
    data class Player(
        val uri: String,
        val title: String,
        val isAudio: Boolean,
        val playlistId: String? = null,
        val initialSeekMs: Long? = null
    ) : SubRoute
    data class VideoEditor(val uri: String? = null) : SubRoute
    data class AudioEditor(val uri: String? = null) : SubRoute
    data class AudioSeparation(val uri: String? = null) : SubRoute
    data class PhotoStudio(val uri: String? = null) : SubRoute
    data class PhotoToVideo(val initialUris: List<String> = emptyList()) : SubRoute
    data class VisualLab(
        val uri: String? = null,
        val isVideo: Boolean = true,
        val initialTabIndex: Int = 0
    ) : SubRoute
    data class MultiTrackStudio(val uri: String? = null) : SubRoute
    data class AiVideoCreator(val uri: String? = null) : SubRoute
    data class SpeechVideoIntelligence(val uri: String? = null) : SubRoute
    data class ProCameraStudio(
        val uri: String? = null,
        val initialTabIndex: Int = 0
    ) : SubRoute
    data object SubtitleStudio : SubRoute
    data object AiStudio : SubRoute
    data object Projects : SubRoute
    data object SmartStorage : SubRoute
    data object PrivateVault : SubRoute
    data object MediaRecovery : SubRoute
    data object VoiceAssistant : SubRoute
    data object WorkflowRecipes : SubRoute
    data object SmartSharingLan : SubRoute
    data object CapabilityCenter : SubRoute
    data object Stats : SubRoute
    data object OperationLog : SubRoute
    data object AppUpdates : SubRoute
    data object PrivacyPolicy : SubRoute
    data object Backup : SubRoute
    data object Automation : SubRoute
    data object Notifications : SubRoute
    data object Settings : SubRoute
}

private fun encodeSubRoute(route: SubRoute): String {
    fun enc(s: String?): String = if (s == null) "~" else "v:" + Uri.encode(s)
    return when (route) {
        SubRoute.None -> "none"
        SubRoute.SmartLinkInbox -> "inbox"
        SubRoute.BatchDownloadPro -> "batch"
        SubRoute.Duplicates -> "duplicates"
        is SubRoute.Player -> listOf(
            "player",
            enc(route.uri),
            enc(route.title),
            route.isAudio.toString(),
            enc(route.playlistId),
            route.initialSeekMs?.toString() ?: "~"
        ).joinToString("|")
        is SubRoute.VideoEditor -> "video|${enc(route.uri)}"
        is SubRoute.AudioEditor -> "audio|${enc(route.uri)}"
        is SubRoute.AudioSeparation -> "audiosep|${enc(route.uri)}"
        is SubRoute.PhotoStudio -> "photo|${enc(route.uri)}"
        is SubRoute.PhotoToVideo -> "p2v|${route.initialUris.joinToString(",") { Uri.encode(it) }}"
        is SubRoute.VisualLab -> "visuallab|${enc(route.uri)}|${route.isVideo}|${route.initialTabIndex}"
        is SubRoute.MultiTrackStudio -> "multitrack|${enc(route.uri)}"
        is SubRoute.AiVideoCreator -> "aicreator|${enc(route.uri)}"
        is SubRoute.SpeechVideoIntelligence -> "speechintel|${enc(route.uri)}"
        is SubRoute.ProCameraStudio -> "procamera|${enc(route.uri)}|${route.initialTabIndex}"
        SubRoute.SubtitleStudio -> "subtitle"
        SubRoute.AiStudio -> "ai"
        SubRoute.Projects -> "projects"
        SubRoute.SmartStorage -> "smartstorage"
        SubRoute.PrivateVault -> "vault"
        SubRoute.MediaRecovery -> "recovery"
        SubRoute.VoiceAssistant -> "voiceassistant"
        SubRoute.WorkflowRecipes -> "recipes"
        SubRoute.SmartSharingLan -> "sharing"
        SubRoute.CapabilityCenter -> "capabilities"
        SubRoute.Stats -> "stats"
        SubRoute.OperationLog -> "operationlog"
        SubRoute.AppUpdates -> "updates"
        SubRoute.PrivacyPolicy -> "privacy"
        SubRoute.Backup -> "backup"
        SubRoute.Automation -> "automation"
        SubRoute.Notifications -> "notifications"
        SubRoute.Settings -> "settings"
    }
}

private fun decodeSubRoute(raw: String): SubRoute {
    fun dec(token: String?): String? =
        if (token == null || token == "~" || !token.startsWith("v:")) null else Uri.decode(token.removePrefix("v:"))
    val parts = raw.split('|')
    return when (parts.firstOrNull()) {
        "inbox" -> SubRoute.SmartLinkInbox
        "batch" -> SubRoute.BatchDownloadPro
        "duplicates" -> SubRoute.Duplicates
        "player" -> SubRoute.Player(
            uri = dec(parts.getOrNull(1)).orEmpty(),
            title = dec(parts.getOrNull(2)).orEmpty(),
            isAudio = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: false,
            playlistId = dec(parts.getOrNull(4)),
            initialSeekMs = parts.getOrNull(5)?.takeIf { it != "~" }?.toLongOrNull()
        )
        "video" -> SubRoute.VideoEditor(dec(parts.getOrNull(1)))
        "audio" -> SubRoute.AudioEditor(dec(parts.getOrNull(1)))
        "audiosep" -> SubRoute.AudioSeparation(dec(parts.getOrNull(1)))
        "photo" -> SubRoute.PhotoStudio(dec(parts.getOrNull(1)))
        "p2v" -> {
            val urisRaw = parts.getOrNull(1).orEmpty()
            val list = if (urisRaw.isBlank()) emptyList() else urisRaw.split(',').map { Uri.decode(it) }
            SubRoute.PhotoToVideo(list)
        }
        "visuallab" -> SubRoute.VisualLab(
            uri = dec(parts.getOrNull(1)),
            isVideo = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: true,
            initialTabIndex = parts.getOrNull(3)?.toIntOrNull() ?: 0
        )
        "multitrack" -> SubRoute.MultiTrackStudio(dec(parts.getOrNull(1)))
        "aicreator" -> SubRoute.AiVideoCreator(dec(parts.getOrNull(1)))
        "speechintel" -> SubRoute.SpeechVideoIntelligence(dec(parts.getOrNull(1)))
        "procamera" -> SubRoute.ProCameraStudio(
            uri = dec(parts.getOrNull(1)),
            initialTabIndex = parts.getOrNull(2)?.toIntOrNull() ?: 0
        )
        "subtitle" -> SubRoute.SubtitleStudio
        "ai" -> SubRoute.AiStudio
        "projects" -> SubRoute.Projects
        "smartstorage" -> SubRoute.SmartStorage
        "vault" -> SubRoute.PrivateVault
        "recovery" -> SubRoute.MediaRecovery
        "voiceassistant" -> SubRoute.VoiceAssistant
        "recipes" -> SubRoute.WorkflowRecipes
        "sharing" -> SubRoute.SmartSharingLan
        "capabilities" -> SubRoute.CapabilityCenter
        "stats" -> SubRoute.Stats
        "operationlog" -> SubRoute.OperationLog
        "updates" -> SubRoute.AppUpdates
        "privacy" -> SubRoute.PrivacyPolicy
        "backup" -> SubRoute.Backup
        "automation" -> SubRoute.Automation
        "notifications" -> SubRoute.Notifications
        "settings" -> SubRoute.Settings
        else -> SubRoute.None
    }
}

private val SubRouteStackSaver = listSaver<List<SubRoute>, String>(
    save = { stack -> stack.map(::encodeSubRoute) },
    restore = { list -> list.map(::decodeSubRoute).filter { it != SubRoute.None } }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VidiohatakAppRoot(
    mainViewModel: MainAppViewModel,
    libraryViewModel: LibraryAndPlayerViewModel,
    videoStudioViewModel: VideoStudioViewModel,
    photoStudioViewModel: PhotoStudioViewModel,
    audioStudioViewModel: AudioStudioViewModel,
    audioSeparationViewModel: AudioSeparationViewModel,
    visualLabViewModel: VisualLabViewModel,
    multiTrackViewModel: MultiTrackStudioViewModel,
    aiVideoCreatorViewModel: AiVideoCreatorViewModel,
    speechIntelligenceViewModel: SpeechVideoIntelligenceViewModel,
    proCameraViewModel: ProCameraViewModel,
    managementViewModel: ManagementEcosystemViewModel,
    settingsViewModel: SettingsViewModel,
    mediaInspector: MediaInspector,
    storageManager: StorageWorkspaceManager,
    notificationManager: AppNotificationManager,
    incomingSharedPayload: SharedLinkPayload? = null,
    incomingShortcutAction: ShortcutAction? = null,
    launchEventSeq: Int = 0
) {
    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val notifications by mainViewModel.notifications.collectAsStateWithLifecycle()
    val inboxItems by mainViewModel.inboxItems.collectAsStateWithLifecycle()
    val downloads by mainViewModel.downloads.collectAsStateWithLifecycle()
    val showInspector by mainViewModel.showInspectorSheet.collectAsStateWithLifecycle()
    val activeReport by mainViewModel.activeInspectionReport.collectAsStateWithLifecycle()
    val isAnalyzingLink by mainViewModel.isAnalyzingLink.collectAsStateWithLifecycle()
    val showMediaAnalyzer by mainViewModel.showMediaAnalyzerSheet.collectAsStateWithLifecycle()
    val activeMediaAnalysis by mainViewModel.activeMediaAnalysis.collectAsStateWithLifecycle()
    val isAnalyzingMedia by mainViewModel.isAnalyzingMedia.collectAsStateWithLifecycle()
    val pendingCellularPrompt by mainViewModel.pendingCellularConfirmation.collectAsStateWithLifecycle()

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val inboxPendingCount = remember(inboxItems) { inboxItems.count { it.isQueued } }
    val activeDownloadsCount = remember(downloads) {
        downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    }

    var showSplash by rememberSaveable { mutableStateOf(incomingSharedPayload == null && incomingShortcutAction == null) }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var subRouteStack by rememberSaveable(stateSaver = SubRouteStackSaver) { mutableStateOf(emptyList()) }
    val subRoute = subRouteStack.lastOrNull() ?: SubRoute.None
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val noVideosInLibMsg = stringResource(R.string.msg_no_videos_in_library)
    val voiceoverInsertedMsg = stringResource(R.string.msg_voiceover_inserted)
    val audioStudioRecordingLabel = stringResource(R.string.label_audio_studio_recording)

    fun pushSubRoute(route: SubRoute) {
        if (route == SubRoute.None) {
            subRouteStack = emptyList()
        } else if (subRouteStack.lastOrNull() != route) {
            subRouteStack = subRouteStack.filterNot { it == route } + route
        }
    }

    fun popSubRoute() {
        subRouteStack = if (subRouteStack.isNotEmpty()) subRouteStack.dropLast(1) else emptyList()
    }

    fun clearSubRoutes() {
        subRouteStack = emptyList()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.onAppForegroundResume()
                libraryViewModel.refreshLibrary()
                managementViewModel.onAppResumed()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                managementViewModel.onAppPaused()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var lastHandledLaunchSeq by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(launchEventSeq) {
        if (launchEventSeq <= 0 || launchEventSeq == lastHandledLaunchSeq) return@LaunchedEffect
        lastHandledLaunchSeq = launchEventSeq
        if (incomingSharedPayload != null) {
            showSplash = false
            mainViewModel.applyIncomingSharedPayload(incomingSharedPayload)
            currentTab = MainTab.HOME
            clearSubRoutes()
        } else if (incomingShortcutAction != null) {
            showSplash = false
            when (incomingShortcutAction) {
                ShortcutAction.PASTE_AND_DOWNLOAD -> {
                    currentTab = MainTab.HOME
                    clearSubRoutes()
                    mainViewModel.checkClipboardExplicitly(analyzeImmediately = true, downloadIfDirect = true)
                }
                ShortcutAction.CHECK_CLIPBOARD -> {
                    currentTab = MainTab.HOME
                    clearSubRoutes()
                    mainViewModel.checkClipboardExplicitly(analyzeImmediately = true, downloadIfDirect = false)
                }
                ShortcutAction.OPEN_DOWNLOADS -> {
                    currentTab = MainTab.DOWNLOADS
                    clearSubRoutes()
                }
                ShortcutAction.OPEN_LIBRARY -> {
                    currentTab = MainTab.LIBRARY
                    clearSubRoutes()
                }
                ShortcutAction.OPEN_STUDIO -> {
                    currentTab = MainTab.STUDIO
                    clearSubRoutes()
                }
            }
        }
    }

    LaunchedEffect(mainViewModel) {
        mainViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(libraryViewModel) {
        libraryViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(managementViewModel) {
        managementViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun openToolByKey(key: String, uri: String? = null) {
        val target = when (key) {
            "inbox" -> SubRoute.SmartLinkInbox
            "batch" -> SubRoute.BatchDownloadPro
            "duplicates" -> SubRoute.Duplicates
            "video" -> SubRoute.VideoEditor(uri)
            "audio" -> SubRoute.AudioEditor(uri)
            "audioseparation" -> SubRoute.AudioSeparation(uri)
            "photo" -> SubRoute.PhotoStudio(uri)
            "phototovideo" -> SubRoute.PhotoToVideo(if (uri != null) listOf(uri) else emptyList())
            "visuallab" -> SubRoute.VisualLab(uri, isVideo = true, initialTabIndex = 0)
            "visualisolation" -> SubRoute.VisualLab(uri, isVideo = true, initialTabIndex = 1)
            "motionprivacy" -> SubRoute.VisualLab(uri, isVideo = true, initialTabIndex = 2)
            "imageai" -> SubRoute.VisualLab(uri, isVideo = false, initialTabIndex = 3)
            "multitrack" -> SubRoute.MultiTrackStudio(uri)
            "aicreator" -> SubRoute.AiVideoCreator(uri)
            "speechintelligence" -> SubRoute.SpeechVideoIntelligence(uri)
            "procamera" -> SubRoute.ProCameraStudio(uri, initialTabIndex = 0)
            "screenrecorder" -> SubRoute.ProCameraStudio(uri, initialTabIndex = 1)
            "teleprompter" -> SubRoute.ProCameraStudio(uri, initialTabIndex = 2)
            "multicamera" -> SubRoute.ProCameraStudio(uri, initialTabIndex = 3)
            "compositing" -> SubRoute.ProCameraStudio(uri, initialTabIndex = 4)
            "privacycleaner" -> SubRoute.ProCameraStudio(uri, initialTabIndex = 5)
            "subtitle" -> SubRoute.SubtitleStudio
            "ai" -> SubRoute.AiStudio
            "projects" -> SubRoute.Projects
            "smartstorage" -> SubRoute.SmartStorage
            "vault" -> SubRoute.PrivateVault
            "recovery" -> SubRoute.MediaRecovery
            "voiceassistant" -> SubRoute.VoiceAssistant
            "recipes" -> SubRoute.WorkflowRecipes
            "sharing" -> SubRoute.SmartSharingLan
            "capabilities" -> SubRoute.CapabilityCenter
            "stats" -> SubRoute.Stats
            "operationlog" -> SubRoute.OperationLog
            "updates" -> SubRoute.AppUpdates
            "privacy" -> SubRoute.PrivacyPolicy
            "backup" -> SubRoute.Backup
            "automation" -> SubRoute.Automation
            "notifications" -> SubRoute.Notifications
            "settings" -> SubRoute.Settings
            else -> SubRoute.None
        }
        pushSubRoute(target)
    }

    VidiohatakTheme(preferences = preferences) {
        if (showSplash) {
            SplashScreen(onFinished = { showSplash = false })
            return@VidiohatakTheme
        }

        pendingCellularPrompt?.let { actionDesc ->
            CellularConsentDialog(
                actionDescription = actionDesc,
                onProceedCellular = { mainViewModel.confirmCellularDownload(proceedNowOnCellular = true) },
                onSwitchToWifiOnly = { mainViewModel.confirmCellularDownload(proceedNowOnCellular = false) },
                onDismiss = mainViewModel::dismissCellularPrompt
            )
        }

        if (showMediaAnalyzer) {
            SmartMediaAnalyzerSheet(
                analysis = activeMediaAnalysis,
                isLoading = isAnalyzingMedia,
                onDismiss = mainViewModel::dismissMediaAnalyzerSheet,
                onStartDownload = { analysis, quality, audio, priority ->
                    mainViewModel.startSmartDownload(analysis, quality, audio, priority)
                    currentTab = MainTab.DOWNLOADS
                    clearSubRoutes()
                }
            )
        }

        if (showInspector) {
            activeReport?.let { currentReport ->
                LinkInspectorModal(
                    report = currentReport,
                    isLoading = isAnalyzingLink,
                onDismiss = mainViewModel::dismissInspectorSheet,
                onDownload = { report ->
                    mainViewModel.dismissInspectorSheet()
                    mainViewModel.openSmartMediaAnalyzerFromReport(report)
                },
                onOpenQualitySelector = { report ->
                    mainViewModel.dismissInspectorSheet()
                    mainViewModel.openSmartMediaAnalyzerFromReport(report)
                },
                onPlayDirect = { uri, title, isAudio ->
                    mainViewModel.dismissInspectorSheet()
                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                },
                onAnalyzeWithAi = { report ->
                    mainViewModel.dismissInspectorSheet()
                    mainViewModel.runAiQuery(
                        "حلل تفاصيل هذا الرابط واقترح أفضل أسلوب تعامل قانوني واحترافي معه:\nالعنوان: ${report.title}\nالمنصة: ${report.platform.labelAr}\nالنوع: ${report.contentType.labelAr}\nالرابط: ${report.finalUrl}",
                        deepThinking = true
                    )
                    pushSubRoute(SubRoute.AiStudio)
                }
            )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (subRoute == SubRoute.None) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TopAppBar(
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        VidiohatakLogoMark(size = 30.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.ui_app_title),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { pushSubRoute(SubRoute.VoiceAssistant) },
                                        modifier = Modifier.testTag("topbar_voice_button")
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = stringResource(R.string.cd_voice_assistant))
                                    }
                                    IconButton(
                                        onClick = { pushSubRoute(SubRoute.SmartLinkInbox) },
                                        modifier = Modifier.testTag("topbar_inbox_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (inboxPendingCount > 0) {
                                                    Badge { Text(inboxPendingCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Inbox, contentDescription = stringResource(R.string.cd_smart_inbox))
                                        }
                                    }
                                    IconButton(
                                        onClick = { pushSubRoute(SubRoute.Projects) },
                                        modifier = Modifier.testTag("topbar_projects_button")
                                    ) {
                                        Icon(Icons.Default.FolderCopy, contentDescription = stringResource(R.string.cd_projects))
                                    }
                                    IconButton(
                                        onClick = { pushSubRoute(SubRoute.Notifications) },
                                        modifier = Modifier.testTag("topbar_notifications_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (unreadCount > 0) {
                                                    Badge { Text(unreadCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Notifications, contentDescription = stringResource(R.string.cd_notifications))
                                        }
                                    }
                                    IconButton(
                                        onClick = { pushSubRoute(SubRoute.Settings) },
                                        modifier = Modifier.testTag("topbar_settings_button")
                                    ) {
                                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.cd_settings))
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                )
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (subRoute == SubRoute.None && !useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val tabLabel = stringResource(tab.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (tab == MainTab.DOWNLOADS && activeDownloadsCount > 0) {
                                                    Badge { Text(activeDownloadsCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (subRoute == SubRoute.None && useNavigationRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val tabLabel = stringResource(tab.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (tab == MainTab.DOWNLOADS && activeDownloadsCount > 0) {
                                                    Badge { Text(activeDownloadsCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = subRoute to currentTab,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(130))
                        },
                        label = "vidiohatak_root_nav",
                        modifier = Modifier.weight(1f).fillMaxSize()
                    ) { (route, activeTab) ->
                        when (route) {
                            SubRoute.None -> when (activeTab) {
                                MainTab.HOME -> HomeScreen(
                                    viewModel = mainViewModel,
                                    preferences = preferences,
                                    onOpenDownloads = { currentTab = MainTab.DOWNLOADS },
                                    onOpenLibrary = { currentTab = MainTab.LIBRARY },
                                    onOpenPlayer = { uri, title, isAudio ->
                                        pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                    },
                                    onOpenTool = { key -> openToolByKey(key) },
                                    onShowMessage = { msg ->
                                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                                MainTab.DOWNLOADS -> DownloadsScreen(
                                    viewModel = mainViewModel,
                                    onPlayFile = { uri, title, isAudio ->
                                        pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                    },
                                    onOpenBatchDownload = { pushSubRoute(SubRoute.BatchDownloadPro) }
                                )
                                MainTab.LIBRARY -> PersonalMediaLibraryScreen(
                                    libraryViewModel = libraryViewModel,
                                    onPlayMedia = { uri, title, isAudio, playlistId ->
                                        pushSubRoute(SubRoute.Player(uri, title, isAudio, playlistId))
                                    },
                                    onEditInStudio = { tool, uri -> openToolByKey(tool, uri) },
                                    onOpenDuplicates = { pushSubRoute(SubRoute.Duplicates) }
                                )
                                MainTab.STUDIO -> StudioHubScreen(
                                    onOpenTool = { key -> openToolByKey(key) }
                                )
                            }
                            SubRoute.SmartLinkInbox -> SmartLinkInboxScreen(
                                viewModel = mainViewModel,
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.BatchDownloadPro -> BatchDownloadProScreen(
                                viewModel = mainViewModel,
                                onOpenDownloads = {
                                    currentTab = MainTab.DOWNLOADS
                                    clearSubRoutes()
                                },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Duplicates -> DuplicateIntelligenceScreen(
                                libraryViewModel = libraryViewModel,
                                onPlayMedia = { uri, title, isAudio ->
                                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.Player -> UltimatePlayerScreen(
                                mediaUri = route.uri,
                                title = route.title,
                                isAudioOnly = route.isAudio,
                                playlistId = route.playlistId,
                                initialSeekMs = route.initialSeekMs,
                                libraryViewModel = libraryViewModel,
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.VideoEditor -> VideoStudioScreen(
                                initialUri = route.uri,
                                viewModel = videoStudioViewModel,
                                onPlayExportedVideo = { uri, title ->
                                    pushSubRoute(SubRoute.Player(uri, title, false))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.AudioEditor -> AudioStudioScreen(
                                initialUri = route.uri,
                                viewModel = audioStudioViewModel,
                                onPlayExportedAudio = { uri, title ->
                                    pushSubRoute(SubRoute.Player(uri, title, true))
                                },
                                onInsertRecordingIntoVideo = { uri ->
                                    videoStudioViewModel.updateAudio { track ->
                                        track.copy(
                                            voiceoverUri = uri,
                                            voiceoverTitle = audioStudioRecordingLabel
                                        )
                                    }
                                    pushSubRoute(SubRoute.VideoEditor())
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(voiceoverInsertedMsg)
                                    }
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.AudioSeparation -> AudioSeparationScreen(
                                initialUri = route.uri,
                                viewModel = audioSeparationViewModel,
                                onPlayMedia = { uri, title, isAudio ->
                                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                },
                                onOpenInAudioStudio = { uri ->
                                    pushSubRoute(SubRoute.AudioEditor(uri))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.PhotoStudio -> PhotoEditingStudioScreen(
                                initialUri = route.uri,
                                viewModel = photoStudioViewModel,
                                onOpenPhotoToVideo = { uris -> pushSubRoute(SubRoute.PhotoToVideo(uris)) },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.PhotoToVideo -> PhotoToVideoStudioScreen(
                                initialUris = route.initialUris,
                                viewModel = photoStudioViewModel,
                                onPlayExportedVideo = { uri, title ->
                                    pushSubRoute(SubRoute.Player(uri, title, false))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.VisualLab -> VideoEnhancementLabScreen(
                                initialUri = route.uri,
                                initialIsVideo = route.isVideo,
                                initialTabIndex = route.initialTabIndex,
                                viewModel = visualLabViewModel,
                                onPlayExportedMedia = { uri, title, isAudio ->
                                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.MultiTrackStudio -> MultiTrackStudioScreen(
                                initialUri = route.uri,
                                viewModel = multiTrackViewModel,
                                onPlayExportedVideo = { uri, title ->
                                    pushSubRoute(SubRoute.Player(uri, title, false))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.AiVideoCreator -> AiVideoCreatorScreen(
                                initialUri = route.uri,
                                viewModel = aiVideoCreatorViewModel,
                                onOpenInMultiTrack = { projectState ->
                                    multiTrackViewModel.loadExternalProject(projectState)
                                    pushSubRoute(SubRoute.MultiTrackStudio())
                                },
                                onPlayExportedMedia = { uri, title, isAudio ->
                                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.SpeechVideoIntelligence -> SpeechVideoIntelligenceScreen(
                                initialUri = route.uri,
                                viewModel = speechIntelligenceViewModel,
                                onJumpToPlayer = { uri, title, isAudio, seekMs ->
                                    pushSubRoute(
                                        SubRoute.Player(
                                            uri = uri,
                                            title = title,
                                            isAudio = isAudio,
                                            initialSeekMs = seekMs
                                        )
                                    )
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            is SubRoute.ProCameraStudio -> ProCameraStudioScreen(
                                initialTabIndex = route.initialTabIndex,
                                initialUri = route.uri,
                                viewModel = proCameraViewModel,
                                onOpenInVideoEditor = { uri -> pushSubRoute(SubRoute.VideoEditor(uri)) },
                                onOpenInPhotoStudio = { uri -> pushSubRoute(SubRoute.PhotoStudio(uri)) },
                                onOpenUriInMultiTrack = { uri -> pushSubRoute(SubRoute.MultiTrackStudio(uri)) },
                                onOpenProjectInMultiTrack = { projectState ->
                                    multiTrackViewModel.loadExternalProject(projectState)
                                    pushSubRoute(SubRoute.MultiTrackStudio())
                                },
                                onPlayMedia = { uri, title, isAudio ->
                                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.SubtitleStudio -> SubtitleStudioScreen(
                                viewModel = mainViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.AiStudio -> AiStudioScreen(
                                viewModel = mainViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Projects -> EnhancedProjectsScreen(
                                viewModel = managementViewModel,
                                onPlayOutput = { uri, title, isAudio ->
                                    pushSubRoute(SubRoute.Player(uri, title, isAudio))
                                },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.SmartStorage -> SmartStorageScreen(
                                viewModel = managementViewModel,
                                onOpenDuplicates = { pushSubRoute(SubRoute.Duplicates) },
                                onOpenVideoCompressor = { pushSubRoute(SubRoute.VideoEditor()) },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.PrivateVault -> PrivateVaultScreen(
                                viewModel = managementViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.MediaRecovery -> MediaRecoveryScreen(
                                viewModel = managementViewModel,
                                onOpenMultiTrackRecovered = { pushSubRoute(SubRoute.MultiTrackStudio()) },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.VoiceAssistant -> VoiceCommandAndAiAssistantScreen(
                                viewModel = managementViewModel,
                                onExecuteParsedCommand = { cmd ->
                                    val latestVideo = mainViewModel.libraryMedia.value
                                        .firstOrNull { it.mediaType == MediaType.VIDEO }
                                    when (cmd.actionType) {
                                        AssistantActionType.OPEN_LIBRARY -> {
                                            currentTab = MainTab.LIBRARY
                                            clearSubRoutes()
                                        }
                                        AssistantActionType.OPEN_PROJECTS -> {
                                            pushSubRoute(SubRoute.Projects)
                                        }
                                        AssistantActionType.CHECK_CLIPBOARD -> {
                                            mainViewModel.checkClipboardExplicitly(analyzeImmediately = true, downloadIfDirect = false)
                                            currentTab = MainTab.HOME
                                            clearSubRoutes()
                                        }
                                        AssistantActionType.ANALYZE_LINK -> {
                                            cmd.parameter?.takeIf { it.isNotBlank() }?.let { linkParam ->
                                                mainViewModel.updateLinkInput(linkParam)
                                            }
                                            mainViewModel.analyzeCurrentLink(openInspector = true)
                                            currentTab = MainTab.HOME
                                            clearSubRoutes()
                                        }
                                        AssistantActionType.OPEN_LAST_VIDEO, AssistantActionType.PLAY_LAST_VIDEO -> {
                                            if (latestVideo != null) {
                                                pushSubRoute(SubRoute.Player(latestVideo.uriString, latestVideo.title, false))
                                            } else {
                                                coroutineScope.launch { snackbarHostState.showSnackbar(noVideosInLibMsg) }
                                            }
                                        }
                                        AssistantActionType.SEARCH_VIDEO -> {
                                            cmd.parameter?.takeIf { it.isNotBlank() }?.let { queryParam ->
                                                libraryViewModel.updateSearchQuery { it.copy(text = queryParam) }
                                            }
                                            currentTab = MainTab.LIBRARY
                                            clearSubRoutes()
                                        }
                                        AssistantActionType.SHOW_LARGE_FILES -> {
                                            pushSubRoute(SubRoute.SmartStorage)
                                        }
                                        AssistantActionType.START_ALLOWED_DOWNLOADS -> {
                                            mainViewModel.resumeAllDownloads()
                                            currentTab = MainTab.DOWNLOADS
                                            clearSubRoutes()
                                        }
                                        AssistantActionType.PAUSE_DOWNLOADS -> {
                                            mainViewModel.pauseAllDownloads()
                                            currentTab = MainTab.DOWNLOADS
                                            clearSubRoutes()
                                        }
                                        AssistantActionType.EXTRACT_AUDIO, AssistantActionType.CLEAN_RECORDING -> {
                                            pushSubRoute(SubRoute.AudioEditor(latestVideo?.uriString))
                                        }
                                        AssistantActionType.CREATE_PHOTO_VIDEO -> {
                                            pushSubRoute(SubRoute.PhotoToVideo())
                                        }
                                        AssistantActionType.SEPARATE_VOCALS -> {
                                            pushSubRoute(SubRoute.AudioSeparation(latestVideo?.uriString))
                                        }
                                        AssistantActionType.CREATE_SUBTITLES -> {
                                            pushSubRoute(SubRoute.SpeechVideoIntelligence(latestVideo?.uriString))
                                        }
                                        AssistantActionType.COMPRESS_VIDEO -> {
                                            pushSubRoute(SubRoute.VideoEditor(latestVideo?.uriString))
                                        }
                                        AssistantActionType.UNKNOWN -> {
                                            pushSubRoute(SubRoute.AiStudio)
                                        }
                                    }
                                },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.WorkflowRecipes -> WorkflowRecipesScreen(
                                viewModel = managementViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.SmartSharingLan -> SmartSharingAndLanScreen(
                                viewModel = managementViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.CapabilityCenter -> CapabilityCenterScreen(
                                viewModel = managementViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Stats -> EnhancedStatsScreen(
                                managementViewModel = managementViewModel,
                                libraryViewModel = libraryViewModel,
                                mediaInspector = mediaInspector,
                                onOpenOperationLog = { pushSubRoute(SubRoute.OperationLog) },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.OperationLog -> OperationLogScreen(
                                viewModel = managementViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.AppUpdates -> AppUpdatesScreen(
                                viewModel = managementViewModel,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.PrivacyPolicy -> PrivacyPolicyScreen(
                                onOpenOperationLog = { pushSubRoute(SubRoute.OperationLog) },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Backup -> BackupAndSecurityScreen(
                                viewModel = mainViewModel,
                                managementViewModel = managementViewModel,
                                onOpenPrivateVault = { pushSubRoute(SubRoute.PrivateVault) },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Automation -> AutomationScreen(
                                viewModel = mainViewModel,
                                onOpenWorkflowRecipes = { pushSubRoute(SubRoute.WorkflowRecipes) },
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Notifications -> NotificationsScreen(
                                viewModel = mainViewModel,
                                notificationManager = notificationManager,
                                onBack = { popSubRoute() }
                            )
                            SubRoute.Settings -> SettingsScreen(
                                settingsViewModel = settingsViewModel,
                                onOpenUpdates = { pushSubRoute(SubRoute.AppUpdates) },
                                onOpenPrivacyPolicy = { pushSubRoute(SubRoute.PrivacyPolicy) },
                                onOpenOperationLog = { pushSubRoute(SubRoute.OperationLog) },
                                onBack = { popSubRoute() }
                            )
                        }
                    }
                }
            }
        }
    }
}
