package com.vidiohatak.ui.viewmodel

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidiohatak.ai.AiStreamEvent
import com.vidiohatak.ai.VidiohatakAiService
import com.vidiohatak.automation.AutomationManager
import com.vidiohatak.backup.BackupManager
import com.vidiohatak.core.AppLogger
import com.vidiohatak.core.AppResult
import com.vidiohatak.core.Formatters
import com.vidiohatak.domain.AppNotificationRecord
import com.vidiohatak.domain.AutomationRepository
import com.vidiohatak.domain.AutomationRule
import com.vidiohatak.domain.BackupRecord
import com.vidiohatak.domain.BackupRepository
import com.vidiohatak.domain.BatchDownloadReport
import com.vidiohatak.domain.BatchLinkEntry
import com.vidiohatak.domain.ClipboardMode
import com.vidiohatak.domain.DownloadErrorLogEntry
import com.vidiohatak.domain.DownloadPriority
import com.vidiohatak.domain.DownloadRepository
import com.vidiohatak.domain.DownloadSchedulerConfig
import com.vidiohatak.domain.DownloadStatus
import com.vidiohatak.domain.DownloadTask
import com.vidiohatak.domain.InboxAnalysisStatus
import com.vidiohatak.domain.LinkAnalysisResult
import com.vidiohatak.domain.LinkHistoryRepository
import com.vidiohatak.domain.LinkInspectionReport
import com.vidiohatak.domain.LinkPlatform
import com.vidiohatak.domain.LinkSource
import com.vidiohatak.domain.MediaAudioOption
import com.vidiohatak.domain.MediaInspectionReport
import com.vidiohatak.domain.MediaItem
import com.vidiohatak.domain.MediaQualityOption
import com.vidiohatak.domain.NotificationRepository
import com.vidiohatak.domain.PlatformCapability
import com.vidiohatak.domain.PreferencesRepository
import com.vidiohatak.domain.ProjectType
import com.vidiohatak.domain.QualityPreset
import com.vidiohatak.domain.RecentLink
import com.vidiohatak.domain.SmartInboxItem
import com.vidiohatak.domain.SmartLinkInboxRepository
import com.vidiohatak.domain.SmartMediaAnalysis
import com.vidiohatak.domain.StorageSummary
import com.vidiohatak.domain.StudioProject
import com.vidiohatak.domain.SubtitleCue
import com.vidiohatak.domain.UserPreferences
import com.vidiohatak.downloader.BatchDownloadPlanner
import com.vidiohatak.downloader.DownloadController
import com.vidiohatak.downloader.EnqueueOutcome
import com.vidiohatak.downloader.SmartMediaAnalyzer
import com.vidiohatak.downloader.UltimateQualitySelector
import com.vidiohatak.linkresolver.PlatformCapabilityRegistry
import com.vidiohatak.linkresolver.RealLinkResolver
import com.vidiohatak.linkresolver.SmartLinkImportParser
import com.vidiohatak.media.MediaInspector
import com.vidiohatak.network.NetworkMonitor
import com.vidiohatak.notifications.AppNotificationManager
import com.vidiohatak.platform.ClipboardHelper
import com.vidiohatak.platform.ClipboardState
import com.vidiohatak.platform.MediaStoreScanner
import com.vidiohatak.platform.SharedLinkPayload
import com.vidiohatak.domain.CatalogAssetRepository
import com.vidiohatak.domain.MediaType
import com.vidiohatak.domain.OperationLogType
import com.vidiohatak.domain.OperationResultStatus
import com.vidiohatak.domain.SubtitleRecord
import com.vidiohatak.platform.MediaStorePublisher
import com.vidiohatak.projects.OperationLogManager
import com.vidiohatak.projects.ProjectManager
import com.vidiohatak.security.KeystoreCryptoManager
import com.vidiohatak.storage.OrganizedOutputItem
import com.vidiohatak.storage.OutputCategory
import com.vidiohatak.storage.StorageWorkspaceManager
import com.vidiohatak.subtitle.SubtitleProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String, val usedDeepThinking: Boolean) : AiUiState
    data class Error(val message: String) : AiUiState
}

class MainAppViewModel(
    private val linkResolver: RealLinkResolver,
    private val linkHistoryRepository: LinkHistoryRepository,
    private val smartLinkInboxRepository: SmartLinkInboxRepository,
    private val smartLinkImportParser: SmartLinkImportParser,
    private val smartMediaAnalyzer: SmartMediaAnalyzer,
    private val batchDownloadPlanner: BatchDownloadPlanner,
    private val preferencesRepository: PreferencesRepository,
    private val downloadRepository: DownloadRepository,
    private val downloadController: DownloadController,
    private val clipboardHelper: ClipboardHelper,
    private val mediaStoreScanner: MediaStoreScanner,
    private val storageManager: StorageWorkspaceManager,
    private val networkMonitor: NetworkMonitor,
    private val mediaInspector: MediaInspector,
    private val subtitleProcessor: SubtitleProcessor,
    private val aiService: VidiohatakAiService,
    private val projectManager: ProjectManager,
    private val backupManager: BackupManager,
    private val automationManager: AutomationManager,
    private val automationRepository: AutomationRepository,
    private val notificationRepository: NotificationRepository,
    private val backupRepository: BackupRepository,
    private val notificationManager: AppNotificationManager,
    private val cryptoManager: KeystoreCryptoManager,
    private val operationLogManager: OperationLogManager? = null,
    private val catalogAssetRepository: CatalogAssetRepository? = null,
    private val mediaStorePublisher: MediaStorePublisher? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), true
    )

    val recentLinks: StateFlow<List<RecentLink>> = linkHistoryRepository.recentLinks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val inboxItems: StateFlow<List<SmartInboxItem>> = smartLinkInboxRepository.inboxItems.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val downloads: StateFlow<List<DownloadTask>> = downloadRepository.downloads.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val errorLogs: StateFlow<List<DownloadErrorLogEntry>> = downloadRepository.errorLogs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val projects: StateFlow<List<StudioProject>> = projectManager.projects.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val automationRules: StateFlow<List<AutomationRule>> = automationRepository.rules.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val notifications: StateFlow<List<AppNotificationRecord>> = notificationRepository.notifications.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val backups: StateFlow<List<BackupRecord>> = backupRepository.backups.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences()
    )

    private val _linkInput = MutableStateFlow("")
    val linkInput: StateFlow<String> = _linkInput.asStateFlow()

    private val _clipboardState = MutableStateFlow(ClipboardState(false, "", null, emptyList()))
    val clipboardState: StateFlow<ClipboardState> = _clipboardState.asStateFlow()

    private val _isAnalyzingLink = MutableStateFlow(false)
    val isAnalyzingLink: StateFlow<Boolean> = _isAnalyzingLink.asStateFlow()

    private val _analysisResult = MutableStateFlow<LinkAnalysisResult?>(null)
    val analysisResult: StateFlow<LinkAnalysisResult?> = _analysisResult.asStateFlow()

    private val _activeInspectionReport = MutableStateFlow<LinkInspectionReport?>(null)
    val activeInspectionReport: StateFlow<LinkInspectionReport?> = _activeInspectionReport.asStateFlow()

    private val _showInspectorSheet = MutableStateFlow(false)
    val showInspectorSheet: StateFlow<Boolean> = _showInspectorSheet.asStateFlow()

    private val _activeMediaAnalysis = MutableStateFlow<SmartMediaAnalysis?>(null)
    val activeMediaAnalysis: StateFlow<SmartMediaAnalysis?> = _activeMediaAnalysis.asStateFlow()

    private val _showMediaAnalyzerSheet = MutableStateFlow(false)
    val showMediaAnalyzerSheet: StateFlow<Boolean> = _showMediaAnalyzerSheet.asStateFlow()

    private val _isAnalyzingMedia = MutableStateFlow(false)
    val isAnalyzingMedia: StateFlow<Boolean> = _isAnalyzingMedia.asStateFlow()

    private val _pendingCellularConfirmation = MutableStateFlow<String?>(null)
    val pendingCellularConfirmation: StateFlow<String?> = _pendingCellularConfirmation.asStateFlow()

    private val _batchEntries = MutableStateFlow<List<BatchLinkEntry>>(emptyList())
    val batchEntries: StateFlow<List<BatchLinkEntry>> = _batchEntries.asStateFlow()

    private val _batchReport = MutableStateFlow<BatchDownloadReport?>(null)
    val batchReport: StateFlow<BatchDownloadReport?> = _batchReport.asStateFlow()

    private val _isBatchBusy = MutableStateFlow(false)
    val isBatchBusy: StateFlow<Boolean> = _isBatchBusy.asStateFlow()

    private val _isProcessingQueue = MutableStateFlow(false)
    val isProcessingQueue: StateFlow<Boolean> = _isProcessingQueue.asStateFlow()

    private val _libraryMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    val libraryMedia: StateFlow<List<MediaItem>> = _libraryMedia.asStateFlow()

    private val _storageSummary = MutableStateFlow<StorageSummary?>(null)
    val storageSummary: StateFlow<StorageSummary?> = _storageSummary.asStateFlow()

    private val _recentOutputs = MutableStateFlow<List<OrganizedOutputItem>>(emptyList())
    val recentOutputs: StateFlow<List<OrganizedOutputItem>> = _recentOutputs.asStateFlow()

    private val _selectedInspection = MutableStateFlow<Pair<String, MediaInspectionReport>?>(null)
    val selectedInspection: StateFlow<Pair<String, MediaInspectionReport>?> = _selectedInspection.asStateFlow()

    private val _subtitleCues = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val subtitleCues: StateFlow<List<SubtitleCue>> = _subtitleCues.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var aiJob: Job? = null
    private var lastClipboardSignature: String? = null
    private var deferredCellularAction: (suspend () -> Unit)? = null

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        AppLogger.e("MainAppViewModel", "Unhandled coroutine failure", throwable)
        _isAnalyzingLink.value = false
        _isAnalyzingMedia.value = false
        _isBatchBusy.value = false
        _isProcessingQueue.value = false
        emitMessage(throwable.localizedMessage ?: "تعذر تنفيذ المهمة بسبب خطأ غير متوقع.")
    }

    private fun launchSafely(
        context: CoroutineContext = EmptyCoroutineContext,
        block: suspend () -> Unit
    ): Job = viewModelScope.launch(exceptionHandler + context) {
        try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppLogger.e("MainAppViewModel", "Task failed safely", t)
            emitMessage(t.localizedMessage ?: "تعذر إكمال المهمة الحالية.")
        }
    }

    init {
        refreshEnvironment(autoCheckClipboard = false)
        launchSafely {
            automationManager.ensureDefaultRules()
        }
    }

    fun onAppForegroundResume() {
        refreshEnvironment(autoCheckClipboard = true)
    }

    private fun refreshEnvironment(autoCheckClipboard: Boolean = false) {
        launchSafely(Dispatchers.IO) {
            runCatching {
                _storageSummary.value = storageManager.getStorageSummary()
            }
            runCatching {
                _recentOutputs.value = storageManager.getRecentOutputs(40)
            }
            runCatching {
                _libraryMedia.value = mediaStoreScanner.scanWorkspaceAndMediaStore(storageManager.allWorkspaceMediaDirs())
            }

            val prefs = runCatching { preferencesRepository.preferences.first() }.getOrDefault(UserPreferences())
            if (!autoCheckClipboard || prefs.clipboardMode != ClipboardMode.MANUAL) {
                val clip = runCatching { clipboardHelper.readClipboard() }.getOrNull()
                if (clip != null) {
                    _clipboardState.value = clip
                    if (autoCheckClipboard && clip.detectedUrls.isNotEmpty()) {
                        handleForegroundClipboardDetection(clip.detectedUrls, prefs)
                    }
                }
            }
        }
    }

    private suspend fun handleForegroundClipboardDetection(
        urls: List<String>,
        prefs: UserPreferences
    ) {
        val signature = urls.joinToString("|")
        if (signature == lastClipboardSignature) return
        lastClipboardSignature = signature

        val inboxPrepared = smartLinkImportParser.parseTextOrJson(
            content = urls.joinToString("\n"),
            source = LinkSource.CLIPBOARD
        )
        val newlyAdded = smartLinkInboxRepository.upsertAll(inboxPrepared)
        if (newlyAdded > 0) {
            notificationManager.postNotification(
                title = if (urls.size > 1) "تم رصد ${urls.size} روابط في الحافظة" else "تم رصد رابط في الحافظة",
                message = urls.first(),
                channelId = AppNotificationManager.CHANNEL_STUDIO,
                category = "الحافظة الذكية"
            )
        }

        when (prefs.clipboardMode) {
            ClipboardMode.DETECT_WITH_CONFIRM -> {
                if (newlyAdded > 0) {
                    emitMessage("تم رصد ${urls.size} رابط في الحافظة وإضافته إلى صندوق الروابط.")
                }
            }
            ClipboardMode.AUTO_ANALYZE -> {
                _linkInput.value = urls.first()
                inspectAndRecord(urls.first(), source = LinkSource.CLIPBOARD, autoDownloadIfPermitted = false)
            }
            ClipboardMode.AUTO_DOWNLOAD -> {
                _linkInput.value = urls.first()
                if (prefs.autoDownloadConsentGranted) {
                    inspectAndRecord(urls.first(), source = LinkSource.CLIPBOARD, autoDownloadIfPermitted = true)
                } else {
                    inspectAndRecord(urls.first(), source = LinkSource.CLIPBOARD, autoDownloadIfPermitted = false)
                    emitMessage("التنزيل التلقائي معطّل لعدم تفعيل الموافقة المسبقة في الإعدادات.")
                }
            }
            ClipboardMode.MANUAL -> Unit
        }
    }

    fun checkClipboardExplicitly(analyzeImmediately: Boolean = false, downloadIfDirect: Boolean = false) {
        launchSafely {
            val clip = withContext(Dispatchers.IO) { clipboardHelper.readClipboard() }
            _clipboardState.value = clip
            if (clip.detectedUrls.isEmpty()) {
                emitMessage(if (clip.hasText) "النص في الحافظة لا يحتوي على روابط صالحة." else "الحافظة فارغة حالياً.")
                return@launchSafely
            }
            val prepared = smartLinkImportParser.parseTextOrJson(clip.detectedUrls.joinToString("\n"), LinkSource.CLIPBOARD)
            smartLinkInboxRepository.upsertAll(prepared)
            val primary = clip.detectedUrls.first()
            _linkInput.value = primary
            if (analyzeImmediately || downloadIfDirect) {
                inspectAndRecord(primary, source = LinkSource.CLIPBOARD, autoDownloadIfPermitted = downloadIfDirect)
            } else {
                emitMessage("تم رصد ${clip.detectedUrls.size} رابط من الحافظة.")
            }
        }
    }

    fun updateLinkInput(value: String) {
        _linkInput.value = value
    }

    fun pasteFromClipboardAndFill(analyzeImmediately: Boolean = false) {
        checkClipboardExplicitly(analyzeImmediately = analyzeImmediately, downloadIfDirect = false)
    }

    fun applyIncomingSharedPayload(payload: SharedLinkPayload) {
        launchSafely {
            val suggested = payload.suggestedTitle
            val prepared = smartLinkImportParser.parseTextOrJson(
                content = payload.allUrls.joinToString("\n"),
                source = LinkSource.SHARE_INTENT
            ).mapIndexed { index, item ->
                if (index == 0 && !suggested.isNullOrBlank()) {
                    item.copy(title = suggested)
                } else item
            }
            smartLinkInboxRepository.upsertAll(prepared)
            _linkInput.value = payload.primaryUrl
            inspectAndRecord(payload.primaryUrl, source = LinkSource.SHARE_INTENT, autoDownloadIfPermitted = false)
            if (payload.allUrls.size > 1) {
                emitMessage("تم استلام ${payload.allUrls.size} روابط عبر المشاركة وإضافتها إلى صندوق الروابط.")
            }
        }
    }

    fun analyzeCurrentLink(openInspector: Boolean = false) {
        val extracted = Formatters.extractAllUrls(_linkInput.value)
        val url = extracted.firstOrNull() ?: _linkInput.value.trim()
        if (url.isBlank()) {
            emitMessage("أدخل أو الصق رابطاً أولاً.")
            return
        }
        if (_isAnalyzingLink.value) return
        _linkInput.value = url
        launchSafely {
            if (extracted.size > 1) {
                val batch = smartLinkImportParser.parseTextOrJson(extracted.joinToString("\n"), LinkSource.MANUAL)
                smartLinkInboxRepository.upsertAll(batch)
                emitMessage("تم رصد ${extracted.size} روابط وإضافتها جميعاً لصندوق الروابط.")
            }
            inspectAndRecord(url, source = LinkSource.MANUAL, autoDownloadIfPermitted = false, showInspector = openInspector)
        }
    }

    fun openInspectorForUrl(url: String) {
        val quick = linkResolver.quickClassify(url)
        _activeInspectionReport.value = quick
        _showInspectorSheet.value = true
        launchSafely {
            inspectAndRecord(url, source = LinkSource.MANUAL, autoDownloadIfPermitted = false, showInspector = true)
        }
    }

    fun dismissInspectorSheet() {
        _showInspectorSheet.value = false
    }

    private suspend fun inspectAndRecord(
        rawUrl: String,
        source: LinkSource,
        autoDownloadIfPermitted: Boolean,
        showInspector: Boolean = false
    ) {
        _isAnalyzingLink.value = true
        try {
            val report = linkResolver.inspectUrl(rawUrl)
            _activeInspectionReport.value = report
            if (showInspector) _showInspectorSheet.value = true

            val analysis = report.toLinkAnalysisResult()
            if (report.isValidSyntax && report.isSecuritySafe) {
                _analysisResult.value = analysis
                linkHistoryRepository.saveLink(
                    RecentLink(
                        id = UUID.randomUUID().toString(),
                        url = report.finalUrl,
                        title = report.title,
                        mimeType = report.mimeType,
                        mediaType = report.mediaType,
                        contentLengthBytes = report.contentLengthBytes,
                        isDirectDownloadable = report.isDirectDownloadable
                    )
                )
                operationLogManager?.recordOperation(
                    operationType = OperationLogType.LINK_ANALYSIS,
                    fileName = report.title,
                    settingsSummary = "${report.platform.labelAr} • ${report.contentType.labelAr}",
                    resultStatus = OperationResultStatus.SUCCESS
                )
            } else {
                val errMsg = report.securityNote ?: report.errors.firstOrNull() ?: "تعذر فحص الرابط."
                operationLogManager?.recordOperation(
                    operationType = OperationLogType.LINK_ANALYSIS,
                    fileName = report.title.ifBlank { "رابط" },
                    settingsSummary = report.platform.labelAr,
                    resultStatus = OperationResultStatus.FAILED,
                    errorMessage = errMsg
                )
                emitMessage(errMsg)
            }

            val canonical = Formatters.cleanUrl(report.normalizedUrl).ifBlank { rawUrl }
            val status = when {
                !report.isValidSyntax || !report.isSecuritySafe -> InboxAnalysisStatus.RESTRICTED
                report.isDirectDownloadable -> InboxAnalysisStatus.DOWNLOAD_ALLOWED
                report.platform != LinkPlatform.WEB_GENERIC && report.capability.canPlayOfficially ->
                    InboxAnalysisStatus.OFFICIAL_PLAYBACK_ONLY
                report.errors.isNotEmpty() -> InboxAnalysisStatus.ERROR
                else -> InboxAnalysisStatus.ANALYZED
            }

            val existing = smartLinkInboxRepository.getByCanonicalUrl(canonical)
            val inboxItem = SmartInboxItem(
                id = existing?.id ?: UUID.randomUUID().toString(),
                url = report.originalUrl,
                canonicalUrl = canonical,
                title = report.title,
                platform = report.platform,
                contentType = report.contentType,
                source = existing?.source ?: source,
                analysisStatus = status,
                downloadStatus = existing?.downloadStatus,
                isQueued = existing?.isQueued ?: false,
                isDirectDownloadable = report.isDirectDownloadable,
                mimeType = report.mimeType,
                thumbnailUrl = report.thumbnailUrl,
                restrictionReason = report.restrictions.firstOrNull() ?: report.securityNote,
                receivedAtMs = existing?.receivedAtMs ?: System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
            smartLinkInboxRepository.upsertItem(inboxItem)

            if (autoDownloadIfPermitted) {
                if (report.isSecuritySafe && report.isDirectDownloadable) {
                    when (val outcome = downloadController.enqueueDownloadOutcome(analysis)) {
                        is EnqueueOutcome.Enqueued -> {
                            smartLinkInboxRepository.updateDownloadStatus(canonical, DownloadStatus.QUEUED)
                            emitMessage("بدأ تنزيل الملف المباشر: ${report.title}")
                        }
                        is EnqueueOutcome.DuplicateSkipped -> {
                            emitMessage("الملف موجود بالفعل في التنزيلات (${outcome.existingTask.status.name}).")
                        }
                        is EnqueueOutcome.Rejected -> {
                            emitMessage(outcome.reason)
                        }
                    }
                } else {
                    emitMessage("تم تحليل الرابط (${report.platform.labelAr}): لا يسمح بالتنزيل المباشر — افتح بطاقة الفحص للتشغيل الرسمي.")
                }
            }
        } finally {
            _isAnalyzingLink.value = false
        }
    }

    fun addManualLinksToInbox(rawText: String) {
        val parsed = smartLinkImportParser.parseTextOrJson(rawText, LinkSource.MANUAL)
        if (parsed.isEmpty()) {
            emitMessage("لم يتم العثور على روابط صالحة وآمنة للإضافة.")
            return
        }
        launchSafely {
            val added = smartLinkInboxRepository.upsertAll(parsed)
            emitMessage("تمت إضافة $added رابط جديد إلى صندوق الروابط.")
        }
    }

    fun addQrResultToInbox(qrText: String) {
        val parsed = smartLinkImportParser.parseTextOrJson(qrText, LinkSource.QR_CODE)
        if (parsed.isEmpty()) {
            emitMessage("رمز QR لا يحتوي على رابط HTTP/HTTPS آمن.")
            return
        }
        launchSafely {
            smartLinkInboxRepository.upsertAll(parsed)
            val first = parsed.first()
            _linkInput.value = first.url
            inspectAndRecord(first.url, source = LinkSource.QR_CODE, autoDownloadIfPermitted = false, showInspector = true)
        }
    }

    fun importLinksFromSafUri(uri: Uri, source: LinkSource, displayName: String, contentResolver: ContentResolver) {
        launchSafely(Dispatchers.IO) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val content = runCatching {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (content.isNullOrBlank()) {
                emitMessage("تعذر قراءة الملف المختار أو أنه فارغ.")
                return@launchSafely
            }
            val parsed = smartLinkImportParser.parseTextOrJson(content, source, displayName)
            if (parsed.isEmpty()) {
                emitMessage("لم يتم العثور على روابط مدعومة داخل الملف.")
                return@launchSafely
            }
            val added = smartLinkInboxRepository.upsertAll(parsed)
            emitMessage("تم استيراد ${parsed.size} رابط (${added} جديد) من $displayName.")
        }
    }

    fun exportInboxToSafUri(uri: Uri, asJson: Boolean, items: List<SmartInboxItem>, contentResolver: ContentResolver) {
        launchSafely(Dispatchers.IO) {
            val payload = if (asJson) smartLinkImportParser.exportAsJson(items) else smartLinkImportParser.exportAsTxt(items)
            val ok = runCatching {
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(payload)
                } != null
            }.getOrDefault(false)
            emitMessage(if (ok) "تم تصدير ${items.size} رابط بنجاح." else "تعذر كتابة ملف التصدير.")
        }
    }

    fun toggleInboxQueue(item: SmartInboxItem) {
        launchSafely {
            smartLinkInboxRepository.setQueued(item.id, !item.isQueued)
        }
    }

    fun processQueuedInboxItems() {
        if (_isProcessingQueue.value) return
        launchSafely {
            val queued = inboxItems.value.filter { it.isQueued }
            if (queued.isEmpty()) {
                emitMessage("لا توجد روابط مضافة إلى الطابور حالياً.")
                return@launchSafely
            }
            _isProcessingQueue.value = true
            try {
                var downloaded = 0
                var inspectedOnly = 0
                for (item in queued) {
                    val report = linkResolver.inspectUrl(item.url)
                    val status = when {
                        !report.isSecuritySafe -> InboxAnalysisStatus.RESTRICTED
                        report.isDirectDownloadable -> InboxAnalysisStatus.DOWNLOAD_ALLOWED
                        report.capability.canPlayOfficially -> InboxAnalysisStatus.OFFICIAL_PLAYBACK_ONLY
                        else -> InboxAnalysisStatus.ANALYZED
                    }
                    var itemDownloadStatus = item.downloadStatus
                    if (report.isSecuritySafe && report.isDirectDownloadable) {
                        when (downloadController.enqueueDownloadOutcome(report.toLinkAnalysisResult())) {
                            is EnqueueOutcome.Enqueued -> {
                                itemDownloadStatus = DownloadStatus.QUEUED
                                downloaded++
                            }
                            is EnqueueOutcome.DuplicateSkipped -> {
                                inspectedOnly++
                            }
                            is EnqueueOutcome.Rejected -> {
                                inspectedOnly++
                            }
                        }
                    } else {
                        inspectedOnly++
                    }
                    smartLinkInboxRepository.upsertItem(
                        item.copy(
                            title = report.title,
                            platform = report.platform,
                            contentType = report.contentType,
                            analysisStatus = status,
                            downloadStatus = itemDownloadStatus,
                            isQueued = false,
                            isDirectDownloadable = report.isDirectDownloadable,
                            mimeType = report.mimeType,
                            thumbnailUrl = report.thumbnailUrl,
                            restrictionReason = report.restrictions.firstOrNull() ?: report.securityNote,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
                emitMessage("اكتملت معالجة الطابور: $downloaded بدأ تنزيله • $inspectedOnly فُحص مع حفظ القيود.")
            } finally {
                _isProcessingQueue.value = false
            }
        }
    }

    fun deduplicateInbox() {
        launchSafely {
            val removed = smartLinkInboxRepository.deduplicate()
            emitMessage(if (removed > 0) "تمت إزالة $removed رابط مكرر." else "لا توجد روابط مكررة في الصندوق.")
        }
    }

    fun deleteInboxItem(id: String) { launchSafely { smartLinkInboxRepository.deleteItem(id) } }
    fun clearInbox() { launchSafely { smartLinkInboxRepository.clearAll() } }

    fun getAllPlatformCapabilities(): List<PlatformCapability> = PlatformCapabilityRegistry.allCapabilities()

    fun openSmartMediaAnalyzer(url: String) {
        if (url.isBlank()) {
            emitMessage("أدخل رابطاً أولاً.")
            return
        }
        launchSafely {
            _isAnalyzingMedia.value = true
            _showMediaAnalyzerSheet.value = true
            try {
                val mediaAnalysis = smartMediaAnalyzer.analyze(url)
                _activeMediaAnalysis.value = mediaAnalysis
            } finally {
                _isAnalyzingMedia.value = false
            }
        }
    }

    fun openSmartMediaAnalyzerFromReport(report: LinkInspectionReport) {
        launchSafely {
            _isAnalyzingMedia.value = true
            _showMediaAnalyzerSheet.value = true
            try {
                val mediaAnalysis = smartMediaAnalyzer.analyzeFromInspection(report)
                _activeMediaAnalysis.value = mediaAnalysis
            } finally {
                _isAnalyzingMedia.value = false
            }
        }
    }

    fun dismissMediaAnalyzerSheet() {
        _showMediaAnalyzerSheet.value = false
    }

    fun startSmartDownload(
        analysis: SmartMediaAnalysis,
        selectedQuality: MediaQualityOption,
        selectedAudio: MediaAudioOption?,
        priority: DownloadPriority
    ) {
        val boundQuality = UltimateQualitySelector.attachAudioOption(selectedQuality, selectedAudio)
        runWithCellularConsent(description = "بدء تنزيل «${analysis.title}» (${boundQuality.label})") {
            when (val outcome = downloadController.enqueueSmartDownload(analysis, boundQuality, priority)) {
                is EnqueueOutcome.Enqueued -> {
                    smartLinkInboxRepository.updateDownloadStatus(analysis.resolvedUrl, DownloadStatus.QUEUED)
                    _showMediaAnalyzerSheet.value = false
                    emitMessage("تمت إضافة «${analysis.title}» بجودة ${boundQuality.label} إلى مركز التنزيلات.")
                }
                is EnqueueOutcome.DuplicateSkipped -> {
                    emitMessage("هذه المهمة موجودة بالفعل في قائمة التنزيلات (${outcome.existingTask.status.name}).")
                }
                is EnqueueOutcome.Rejected -> {
                    emitMessage(outcome.reason)
                }
            }
        }
    }

    fun confirmCellularDownload(proceedNowOnCellular: Boolean) {
        val action = deferredCellularAction
        deferredCellularAction = null
        _pendingCellularConfirmation.value = null
        launchSafely {
            if (!proceedNowOnCellular) {
                val cfg = preferencesRepository.preferences.first().schedulerConfig
                preferencesRepository.setDownloadSchedulerConfig(cfg.copy(wifiOnly = true))
                emitMessage("تم ضبط الجدولة على Wi-Fi فقط — ستبدأ المهام تلقائياً عند توفر Wi-Fi.")
                action?.invoke()
            } else {
                action?.invoke()
            }
        }
    }

    fun dismissCellularPrompt() {
        deferredCellularAction = null
        _pendingCellularConfirmation.value = null
    }

    private fun runWithCellularConsent(description: String, action: suspend () -> Unit) {
        launchSafely {
            val cfg = preferencesRepository.preferences.first().schedulerConfig
            val isMetered = networkMonitor.isCurrentlyConnected() && networkMonitor.isMeteredConnection()
            if (isMetered && cfg.allowCellular && !cfg.wifiOnly && cfg.askBeforeCellular) {
                deferredCellularAction = action
                _pendingCellularConfirmation.value = description
            } else {
                action()
            }
        }
    }

    fun pauseDownload(id: String) { launchSafely { downloadController.pauseDownload(id) } }
    fun pauseAllDownloads() {
        launchSafely {
            downloadController.pauseAllActive()
            emitMessage("تم إيقاف جميع التنزيلات الجارية مؤقتاً.")
        }
    }

    fun resumeDownload(id: String) = runWithCellularConsent("استئناف مهمة التنزيل") {
        downloadController.resumeOrRetry(id)
    }

    fun resumeAllDownloads() = runWithCellularConsent("استئناف جميع التنزيلات المتوقفة والفاشلة") {
        downloadController.resumeAllPausedAndFailed()
        emitMessage("تمت جدولة استئناف جميع المهام المتوقفة والفاشلة.")
    }

    fun cancelDownloadTask(id: String) {
        launchSafely {
            downloadController.cancelTask(id)
            emitMessage("تم إلغاء التنزيل وحذف الملف المؤقت.")
        }
    }

    fun cancelSelectedDownloads(ids: Set<String>) {
        launchSafely {
            if (ids.isEmpty()) return@launchSafely
            downloadController.cancelSelected(ids)
            emitMessage("تم إلغاء ${ids.size} مهمة تنزيل.")
        }
    }

    fun deleteDownload(id: String) {
        launchSafely {
            downloadController.cancelAndDelete(id)
            refreshEnvironment(autoCheckClipboard = false)
        }
    }

    fun changeDownloadPriority(id: String, priority: DownloadPriority) {
        launchSafely { downloadController.updatePriority(id, priority) }
    }

    fun moveDownloadInQueue(id: String, moveUp: Boolean) {
        launchSafely { downloadController.moveTaskInQueue(id, moveUp) }
    }

    fun clearDownloadHistory() {
        launchSafely {
            downloadController.clearHistory()
            emitMessage("تم مسح سجل التنزيلات المكتملة والملغاة.")
        }
    }

    fun clearDownloadErrorLogs() {
        launchSafely {
            downloadController.clearErrorLogs()
            emitMessage("تم مسح سجل أخطاء التنزيل.")
        }
    }

    fun updateSchedulerConfig(config: DownloadSchedulerConfig) {
        launchSafely {
            preferencesRepository.setDownloadSchedulerConfig(config)
            downloadController.dispatchNextQueuedTasks()
            emitMessage("تم حفظ إعدادات مجدول التنزيلات.")
        }
    }

    // Batch Download Pro
    fun importBatchText(rawText: String, source: LinkSource = LinkSource.MANUAL, fileName: String = "batch") {
        val extracted = batchDownloadPlanner.extractEntries(rawText, source, fileName)
        if (extracted.isEmpty()) {
            emitMessage("لم يتم العثور على روابط صالحة للاستيراد.")
            return
        }
        val merged = (_batchEntries.value + extracted).distinctBy { it.canonicalUrl }
        _batchEntries.value = merged
        _batchReport.value = null
        emitMessage("تمت إضافة ${extracted.size} رابط فريد إلى قائمة التنزيل الجماعي.")
    }

    fun importBatchFromSafUri(uri: Uri, source: LinkSource, fileName: String, contentResolver: ContentResolver) {
        launchSafely(Dispatchers.IO) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val content = runCatching {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (content.isNullOrBlank()) {
                emitMessage("تعذر قراءة الملف أو أنه فارغ.")
                return@launchSafely
            }
            val extracted = batchDownloadPlanner.extractEntries(content, source, fileName)
            if (extracted.isEmpty()) {
                emitMessage("لم يتم العثور على روابط مدعومة داخل $fileName.")
                return@launchSafely
            }
            val merged = (_batchEntries.value + extracted).distinctBy { it.canonicalUrl }
            _batchEntries.value = merged
            _batchReport.value = null
            emitMessage("تم استيراد ${extracted.size} رابط من $fileName.")
        }
    }

    fun toggleBatchEntrySelection(id: String) {
        _batchEntries.value = _batchEntries.value.map {
            if (it.id == id) it.copy(isSelected = !it.isSelected) else it
        }
    }

    fun setAllBatchSelection(selected: Boolean) {
        _batchEntries.value = _batchEntries.value.map { it.copy(isSelected = selected) }
    }

    fun deduplicateBatchEntries() {
        val before = _batchEntries.value.size
        val deduped = _batchEntries.value.distinctBy { it.canonicalUrl }
        _batchEntries.value = deduped
        val removed = before - deduped.size
        emitMessage(if (removed > 0) "تمت إزالة $removed رابط مكرر." else "لا توجد روابط مكررة في القائمة.")
    }

    fun removeBatchEntry(id: String) {
        _batchEntries.value = _batchEntries.value.filterNot { it.id == id }
    }

    fun clearBatchEntries() {
        _batchEntries.value = emptyList()
        _batchReport.value = null
    }

    fun analyzeBatchEntries(preset: QualityPreset) {
        if (_isBatchBusy.value || _batchEntries.value.isEmpty()) return
        launchSafely {
            _isBatchBusy.value = true
            try {
                _batchEntries.value = batchDownloadPlanner.analyzeBatch(_batchEntries.value, preset)
                val ready = _batchEntries.value.count { it.canDownload }
                emitMessage("اكتمل فحص القائمة: $ready رابط جاهز للتنزيل المباشر.")
            } finally {
                _isBatchBusy.value = false
            }
        }
    }

    fun executeBatchEntries(preset: QualityPreset, priority: DownloadPriority) {
        if (_isBatchBusy.value || _batchEntries.value.none { it.isSelected }) {
            emitMessage("اختر رابطاً واحداً على الأقل للتنزيل الجماعي.")
            return
        }
        runWithCellularConsent("بدء التنزيل الجماعي للملفات المحددة") {
            _isBatchBusy.value = true
            try {
                val analyzed = batchDownloadPlanner.analyzeBatch(_batchEntries.value, preset)
                _batchEntries.value = analyzed
                val report = batchDownloadPlanner.executeBatch(analyzed, preset, priority, downloadController)
                _batchReport.value = report
                emitMessage("اكتمل التنزيل الجماعي: بدأ تنزيل ${report.enqueuedCount} من أصل ${report.totalRequested}.")
            } finally {
                _isBatchBusy.value = false
            }
        }
    }

    fun exportCompletedDownloadToSaf(task: DownloadTask, targetUri: Uri) {
        val path = task.destinationPath ?: return
        val file = File(path)
        if (!file.exists()) {
            emitMessage("الملف غير موجود على الجهاز.")
            return
        }
        launchSafely(Dispatchers.IO) {
            val ok = storageManager.copyFileToSafUri(file, targetUri)
            emitMessage(if (ok) "تم تصدير الملف إلى المجلد المختار بنجاح." else "تعذر تصدير الملف.")
        }
    }

    fun deleteRecentLink(id: String) { launchSafely { linkHistoryRepository.deleteLink(id) } }
    fun clearRecentLinks() { launchSafely { linkHistoryRepository.clearLinks() } }

    fun inspectMedia(title: String, uri: Uri) {
        launchSafely(Dispatchers.IO) {
            when (val res = mediaInspector.inspectMedia(uri)) {
                is AppResult.Success -> _selectedInspection.value = title to res.data
                is AppResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun clearInspection() {
        _selectedInspection.value = null
    }

    fun loadSubtitleText(rawText: String) {
        val cues = subtitleProcessor.parse(rawText)
        _subtitleCues.value = cues
        emitMessage(if (cues.isEmpty()) "لم يتم التعرف على صيغة SRT/VTT." else "تم تحميل ${cues.size} سطر ترجمة.")
    }

    fun shiftSubtitles(offsetMs: Long) {
        _subtitleCues.value = subtitleProcessor.shiftTiming(_subtitleCues.value, offsetMs)
    }

    fun updateSubtitleCue(index: Int, newText: String) {
        _subtitleCues.value = _subtitleCues.value.map {
            if (it.index == index) it.copy(text = newText) else it
        }
    }

    fun exportSubtitles(asVtt: Boolean) {
        launchSafely {
            when (val res = subtitleProcessor.exportSubtitleFile(_subtitleCues.value, asVtt = asVtt)) {
                is AppResult.Success -> {
                    val outUri = Uri.fromFile(res.data).toString()
                    projectManager.createProject(
                        name = res.data.name,
                        type = ProjectType.SUBTITLE,
                        outputUri = outUri,
                        notes = "${_subtitleCues.value.size} سطر ترجمة"
                    )
                    catalogAssetRepository?.upsertSubtitle(
                        SubtitleRecord(
                            id = UUID.randomUUID().toString(),
                            videoId = res.data.name,
                            language = "ar",
                            fileUri = outUri,
                            format = if (asVtt) "VTT" else "SRT"
                        )
                    )
                    operationLogManager?.recordOperation(
                        operationType = OperationLogType.SUBTITLE_TASK,
                        fileName = res.data.name,
                        settingsSummary = "تصدير ${if (asVtt) "VTT" else "SRT"} (${_subtitleCues.value.size} سطر)",
                        resultStatus = OperationResultStatus.SUCCESS
                    )
                    refreshEnvironment(autoCheckClipboard = false)
                    emitMessage("تم حفظ ملف الترجمة: ${res.data.name}")
                }
                is AppResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun runAiQuery(prompt: String, deepThinking: Boolean) {
        aiJob?.cancel()
        aiJob = launchSafely {
            aiService.streamPrompt(prompt, deepThinking).collect { event ->
                _aiState.value = when (event) {
                    AiStreamEvent.Loading -> AiUiState.Loading
                    is AiStreamEvent.Streaming -> AiUiState.Streaming(event.text)
                    is AiStreamEvent.Completed -> AiUiState.Success(event.text, event.usedDeepThinking)
                    is AiStreamEvent.Error -> AiUiState.Error(event.message)
                }
            }
        }
    }

    fun saveAiResultAsProject(title: String, content: String) {
        launchSafely {
            projectManager.createProject(
                name = title.ifBlank { "خطة ذكية من فيديوهاتك" },
                type = ProjectType.AI_PLAN,
                notes = content
            )
            emitMessage("تم حفظ المخرجات في المشروعات.")
        }
    }

    fun deleteProject(id: String) { launchSafely { projectManager.deleteProject(id) } }

    fun clearTempCache() {
        launchSafely(Dispatchers.IO) {
            val freed = storageManager.clearTempCache()
            operationLogManager?.recordOperation(
                operationType = OperationLogType.STORAGE_CLEANUP,
                fileName = "مجلد المؤقتات",
                settingsSummary = "تنظيف الكاش المؤقت",
                resultStatus = OperationResultStatus.SUCCESS,
                bytesSaved = freed
            )
            refreshEnvironment(autoCheckClipboard = false)
            emitMessage("تم تنظيف الملفات المؤقتة (${Formatters.formatBytes(freed)}).")
        }
    }

    fun deleteOrganizedOutput(file: File) {
        launchSafely(Dispatchers.IO) {
            val canonicalTarget = runCatching { file.canonicalFile }.getOrNull()
            val allowedRoots = storageManager.allWorkspaceMediaDirs().mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
            val isInsideWorkspace = canonicalTarget != null &&
                allowedRoots.any { root -> canonicalTarget.path.startsWith(root + File.separator) }
            if (isInsideWorkspace && canonicalTarget != null && canonicalTarget.exists() && canonicalTarget.delete()) {
                refreshEnvironment(autoCheckClipboard = false)
                emitMessage("تم حذف الملف: ${file.name}")
            } else {
                emitMessage("تعذر حذف الملف المحدد.")
            }
        }
    }

    fun publishOutputToGallery(file: File, category: OutputCategory) {
        val publisher = mediaStorePublisher ?: return
        if (!file.exists() || file.length() <= 0L) {
            emitMessage("الملف غير متوفر للحفظ في المعرض.")
            return
        }
        val (mediaType, mime) = when (category) {
            OutputCategory.VIDEO -> MediaType.VIDEO to "video/mp4"
            OutputCategory.AUDIO -> MediaType.AUDIO to when (file.extension.lowercase()) {
                "m4a", "aac" -> "audio/mp4"
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                "flac" -> "audio/flac"
                else -> "audio/mpeg"
            }
            OutputCategory.IMAGE -> MediaType.IMAGE to when (file.extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            OutputCategory.DOCUMENT -> {
                emitMessage("يمكن مشاركة الملفات النصية مباشرة عبر زر المشاركة.")
                return
            }
        }
        launchSafely(Dispatchers.IO) {
            val res = publisher.publishFile(file, mediaType, mime)
            if (res.publishedToMediaStore) {
                val logType = when (mediaType) {
                    MediaType.AUDIO -> OperationLogType.AUDIO_EDIT
                    MediaType.IMAGE -> OperationLogType.PHOTO_EDIT
                    else -> OperationLogType.VIDEO_EDIT
                }
                operationLogManager?.recordOperation(
                    operationType = logType,
                    fileName = file.name,
                    settingsSummary = "نشر إلى المعرض (${res.displayPath})",
                    resultStatus = OperationResultStatus.SUCCESS
                )
                emitMessage("تم الحفظ في الجهاز: ${res.displayPath}")
            } else {
                emitMessage("تعذر حفظ الملف في مجلد الوسائط العام.")
            }
        }
    }

    fun createBackup(targetUri: Uri?, encrypted: Boolean) {
        launchSafely(Dispatchers.IO) {
            when (val res = backupManager.createBackupToUri(targetUri, encrypted)) {
                is AppResult.Success -> {
                    operationLogManager?.recordOperation(
                        operationType = OperationLogType.BACKUP_RESTORE,
                        fileName = res.data.fileName,
                        settingsSummary = if (encrypted) "نسخ احتياطي مشفر AES-GCM" else "نسخ احتياطي JSON",
                        resultStatus = OperationResultStatus.SUCCESS
                    )
                    emitMessage("تم إنشاء النسخة الاحتياطية: ${res.data.fileName}")
                }
                is AppResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun restoreBackup(sourceUri: Uri) {
        launchSafely(Dispatchers.IO) {
            when (val res = backupManager.restoreFromUri(sourceUri)) {
                is AppResult.Success -> {
                    operationLogManager?.recordOperation(
                        operationType = OperationLogType.BACKUP_RESTORE,
                        fileName = "ملف استعادة",
                        settingsSummary = "استعادة ${res.data} عنصر",
                        resultStatus = OperationResultStatus.SUCCESS
                    )
                    emitMessage("تمت استعادة ${res.data} عنصر بنجاح.")
                }
                is AppResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun isKeystoreReady(): Boolean = cryptoManager.hasActiveKey()

    fun toggleAutomationRule(id: String, enabled: Boolean) {
        launchSafely { automationManager.setRuleEnabled(id, enabled) }
    }

    fun runAutomationRuleNow(id: String) {
        launchSafely(Dispatchers.IO) {
            val freed = automationManager.runRuleNow(id)
            refreshEnvironment(autoCheckClipboard = false)
            emitMessage(
                if (freed > 0L) "تم تنفيذ القاعدة وتحرير ${Formatters.formatBytes(freed)}"
                else "تم تنفيذ القاعدة بنجاح."
            )
        }
    }

    fun markAllNotificationsRead() { launchSafely { notificationRepository.markAllRead() } }
    fun clearNotifications() { launchSafely { notificationRepository.clearAll() } }

    private fun emitMessage(msg: String) {
        if (!_events.tryEmit(msg)) {
            viewModelScope.launch { runCatching { _events.emit(msg) } }
        }
    }
}
