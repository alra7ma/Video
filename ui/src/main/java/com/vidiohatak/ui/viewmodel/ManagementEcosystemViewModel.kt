package com.vidiohatak.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidiohatak.ai.AiStreamEvent
import com.vidiohatak.ai.AssistantCommandRouter
import com.vidiohatak.ai.VidiohatakAiService
import com.vidiohatak.audioeditor.AudioCapabilityInspector
import com.vidiohatak.audioeditor.AudioFormatExporter
import com.vidiohatak.audioeditor.AudioProcessor
import com.vidiohatak.audioeditor.OnnxModelManager
import com.vidiohatak.automation.WorkflowRecipeEngine
import com.vidiohatak.backup.BackupManager
import com.vidiohatak.core.AppResult
import com.vidiohatak.core.Formatters
import com.vidiohatak.domain.AppReleaseNotes
import com.vidiohatak.domain.AppStatisticsSnapshot
import com.vidiohatak.domain.AudioMetadataConfig
import com.vidiohatak.domain.AudioOutputFormat
import com.vidiohatak.domain.CapabilityItemReport
import com.vidiohatak.domain.CatalogAssetRepository
import com.vidiohatak.domain.DeviceHardwareCapabilities
import com.vidiohatak.domain.DownloadRepository
import com.vidiohatak.domain.EnrichedMediaItem
import com.vidiohatak.domain.ExtensionPackSpec
import com.vidiohatak.domain.MediaLibraryRepository
import com.vidiohatak.domain.MediaType
import com.vidiohatak.domain.OperationLogRecord
import com.vidiohatak.domain.OperationLogType
import com.vidiohatak.domain.OperationResultStatus
import com.vidiohatak.domain.ParsedAssistantCommand
import com.vidiohatak.domain.PreferencesRepository
import com.vidiohatak.domain.ProjectLifecycleStatus
import com.vidiohatak.domain.ProjectRepository
import com.vidiohatak.domain.ProjectVersionSnapshot
import com.vidiohatak.domain.RecipeBatchRunResult
import com.vidiohatak.domain.RecipeStepType
import com.vidiohatak.domain.RecoveryScanReport
import com.vidiohatak.domain.SmartStorageAudit
import com.vidiohatak.domain.StatsPeriodFilter
import com.vidiohatak.domain.StorageFileCategory
import com.vidiohatak.domain.StorageSummary
import com.vidiohatak.domain.StudioProject
import com.vidiohatak.domain.SuggestionStatus
import com.vidiohatak.domain.UpdateCheckResult
import com.vidiohatak.domain.VersionDiffSummary
import com.vidiohatak.domain.WorkflowRecipe
import com.vidiohatak.media.DeviceCapabilityCenter
import com.vidiohatak.network.AppUpdateChecker
import com.vidiohatak.network.LanTransferServerManager
import com.vidiohatak.network.NetworkMonitor
import com.vidiohatak.notifications.AppNotificationManager
import com.vidiohatak.photostudio.VisionOnnxModelManager
import com.vidiohatak.platform.MediaStorePublisher
import com.vidiohatak.platform.QrMatrixEncoder
import com.vidiohatak.platform.ShareAndCastHelper
import com.vidiohatak.platform.UsbImportedItem
import com.vidiohatak.projects.AppStatisticsCalculator
import com.vidiohatak.projects.OperationLogManager
import com.vidiohatak.projects.PackagedProjectOutcome
import com.vidiohatak.projects.ProjectWorkspaceCoordinator
import com.vidiohatak.security.PrivateVaultManager
import com.vidiohatak.security.VaultUnlockOutcome
import com.vidiohatak.storage.MediaRecoveryManager
import com.vidiohatak.storage.SmartStorageAnalyzer
import com.vidiohatak.storage.StorageWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ManagementEcosystemViewModel(
    private val appContext: Context,
    private val storageManager: StorageWorkspaceManager,
    private val smartStorageAnalyzer: SmartStorageAnalyzer,
    private val mediaRecoveryManager: MediaRecoveryManager,
    private val vaultManager: PrivateVaultManager,
    private val projectRepository: ProjectRepository,
    private val projectCoordinator: ProjectWorkspaceCoordinator,
    private val downloadRepository: DownloadRepository,
    private val preferencesRepository: PreferencesRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val workflowRecipeEngine: WorkflowRecipeEngine,
    private val assistantCommandRouter: AssistantCommandRouter,
    private val aiService: VidiohatakAiService,
    private val lanServerManager: LanTransferServerManager,
    private val shareAndCastHelper: ShareAndCastHelper,
    private val capabilityCenter: DeviceCapabilityCenter,
    private val onnxModelManager: OnnxModelManager,
    private val visionOnnxModelManager: VisionOnnxModelManager,
    private val audioFormatExporter: AudioFormatExporter,
    private val audioProcessor: AudioProcessor,
    private val backupManager: BackupManager,
    private val notificationManager: AppNotificationManager,
    private val networkMonitor: NetworkMonitor,
    private val operationLogManager: OperationLogManager? = null,
    private val catalogAssetRepository: CatalogAssetRepository? = null,
    private val appUpdateChecker: AppUpdateChecker? = null,
    val appVersionCode: Int = 1,
    val appVersionName: String = "1.0.1",
    val appIdLabel: String = "com.aistudio.vidiohatak.vkmxra",
    private val mediaStorePublisher: MediaStorePublisher? = null
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events = _events.asSharedFlow()

    // 1. Smart Storage
    private val _storageAudit = MutableStateFlow<SmartStorageAudit?>(null)
    val storageAudit: StateFlow<SmartStorageAudit?> = _storageAudit.asStateFlow()

    private val _isScanningStorage = MutableStateFlow(false)
    val isScanningStorage: StateFlow<Boolean> = _isScanningStorage.asStateFlow()

    // 2. Private Vault
    val vaultStatus = vaultManager.status
    val vaultEntries = vaultManager.entries

    // 3. Recovery Center
    private val _recoveryReport = MutableStateFlow<RecoveryScanReport?>(null)
    val recoveryReport: StateFlow<RecoveryScanReport?> = _recoveryReport.asStateFlow()

    // 4. Projects, Versioning & Collaboration
    val projects = projectRepository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val playlists = mediaLibraryRepository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val projectExtendedMeta = projectCoordinator.extendedMeta
    val versionsByProject = projectCoordinator.versionsByProject
    val commentsByProject = projectCoordinator.commentsByProject
    val suggestionsByProject = projectCoordinator.suggestionsByProject

    private val _lastPackagedBundle = MutableStateFlow<PackagedProjectOutcome?>(null)
    val lastPackagedBundle: StateFlow<PackagedProjectOutcome?> = _lastPackagedBundle.asStateFlow()

    private val _lastVersionDiff = MutableStateFlow<VersionDiffSummary?>(null)
    val lastVersionDiff: StateFlow<VersionDiffSummary?> = _lastVersionDiff.asStateFlow()

    // 5. Workflow Recipes & Voice Assistant
    val recipes = workflowRecipeEngine.recipes
    private val _lastRecipeResult = MutableStateFlow<RecipeBatchRunResult?>(null)
    val lastRecipeResult: StateFlow<RecipeBatchRunResult?> = _lastRecipeResult.asStateFlow()

    private val _isRunningRecipe = MutableStateFlow(false)
    val isRunningRecipe: StateFlow<Boolean> = _isRunningRecipe.asStateFlow()

    private val _assistantInputText = MutableStateFlow("")
    val assistantInputText: StateFlow<String> = _assistantInputText.asStateFlow()

    private val _pendingCommand = MutableStateFlow<ParsedAssistantCommand?>(null)
    val pendingCommand: StateFlow<ParsedAssistantCommand?> = _pendingCommand.asStateFlow()

    private val _assistantReply = MutableStateFlow<String?>(null)
    val assistantReply: StateFlow<String?> = _assistantReply.asStateFlow()

    // 6. LAN Sharing & USB SAF
    val lanState = lanServerManager.sessionState
    private val _lanQrBitmap = MutableStateFlow<Bitmap?>(null)
    val lanQrBitmap: StateFlow<Bitmap?> = _lanQrBitmap.asStateFlow()

    private val _isStartingLan = MutableStateFlow(false)
    val isStartingLan: StateFlow<Boolean> = _isStartingLan.asStateFlow()

    private val _usbScannedItems = MutableStateFlow<List<UsbImportedItem>>(emptyList())
    val usbScannedItems: StateFlow<List<UsbImportedItem>> = _usbScannedItems.asStateFlow()

    // 7. Capability Center & Hardware Detection
    private val _hardwareCapabilities = MutableStateFlow<DeviceHardwareCapabilities?>(null)
    val hardwareCapabilities: StateFlow<DeviceHardwareCapabilities?> = _hardwareCapabilities.asStateFlow()

    private val _capabilityMatrix = MutableStateFlow<List<CapabilityItemReport>>(emptyList())
    val capabilityMatrix: StateFlow<List<CapabilityItemReport>> = _capabilityMatrix.asStateFlow()

    private val _extensionPacks = MutableStateFlow<List<ExtensionPackSpec>>(emptyList())
    val extensionPacks: StateFlow<List<ExtensionPackSpec>> = _extensionPacks.asStateFlow()

    // 8. Real Statistics, Operation Log & App Updates
    private val _storageSummary = MutableStateFlow<StorageSummary?>(null)
    val storageSummary: StateFlow<StorageSummary?> = _storageSummary.asStateFlow()

    private val _statsPeriod = MutableStateFlow(StatsPeriodFilter.ALL)
    val statsPeriod: StateFlow<StatsPeriodFilter> = _statsPeriod.asStateFlow()

    private val _enrichedMediaSnapshot = MutableStateFlow<List<EnrichedMediaItem>>(emptyList())

    val operationLogs: StateFlow<List<OperationLogRecord>> = (operationLogManager?.logs ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val subtitlesFlow = catalogAssetRepository?.subtitles ?: flowOf(emptyList())

    val statisticsSnapshot: StateFlow<AppStatisticsSnapshot> = combine(
        combine(_statsPeriod, _enrichedMediaSnapshot, downloadRepository.downloads) { period, media, downloads ->
            Triple(period, media, downloads)
        },
        combine(projects, subtitlesFlow, _storageSummary, operationLogs) { proj, subs, storage, logs ->
            listOf(proj, subs, storage, logs)
        }
    ) { (period, media, downloads), extra ->
        @Suppress("UNCHECKED_CAST")
        val projList = extra[0] as List<StudioProject>
        @Suppress("UNCHECKED_CAST")
        val subsList = extra[1] as List<com.vidiohatak.domain.SubtitleRecord>
        val storage = extra[2] as StorageSummary?
        @Suppress("UNCHECKED_CAST")
        val logsList = extra[3] as List<OperationLogRecord>
        AppStatisticsCalculator.compute(
            period = period,
            media = media,
            downloads = downloads,
            projects = projList,
            subtitlesCount = subsList.size,
            storageSummary = storage,
            operationLogs = logsList
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppStatisticsSnapshot(
            period = StatsPeriodFilter.ALL,
            videosCount = 0,
            audiosCount = 0,
            imagesCount = 0,
            totalDeviceBytes = 0L,
            usedDeviceBytes = 0L,
            freeDeviceBytes = 0L,
            appWorkspaceBytes = 0L,
            successfulDownloads = 0,
            failedDownloads = 0,
            averageDownloadSpeedBytesPerSec = 0L,
            topPlatforms = emptyList(),
            projectsCount = 0,
            processedVideosCount = 0,
            totalWatchDurationMs = 0L,
            subtitlesCount = 0,
            spaceSavedByCompressionBytes = 0L
        )
    )

    val currentReleaseNotes: AppReleaseNotes = AppUpdateChecker.currentReleaseNotes(
        versionCode = appVersionCode,
        versionName = appVersionName
    )

    private val _updateFeedUrl = MutableStateFlow(AppUpdateChecker.DEFAULT_GITHUB_RELEASES_API)
    val updateFeedUrl: StateFlow<String> = _updateFeedUrl.asStateFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

    init {
        viewModelScope.launch {
            projectRepository.projects.collect { list ->
                projectCoordinator.syncWithProjects(list)
            }
        }
        refreshStorageAudit()
        refreshCapabilities()
    }

    // ==================== 1. Smart Storage ====================

    fun refreshStorageAudit(duplicateCount: Int = 0, duplicateSavingsBytes: Long = 0L) {
        viewModelScope.launch {
            _isScanningStorage.value = true
            runCatching {
                _storageSummary.value = storageManager.getStorageSummary()
                val prefs = preferencesRepository.preferences.first()
                smartStorageAnalyzer.analyze(
                    minFreeThresholdMb = prefs.schedulerConfig.minFreeStorageMb,
                    duplicateFilesCount = duplicateCount,
                    duplicatePotentialSavingsBytes = duplicateSavingsBytes
                )
            }.onSuccess { audit ->
                _storageAudit.value = audit
            }.onFailure { err ->
                _events.tryEmit("تعذر تحليل التخزين: ${err.localizedMessage}")
            }
            _isScanningStorage.value = false
        }
    }

    fun notifyMessage(message: String) {
        if (message.isNotBlank()) _events.tryEmit(message)
    }

    fun cleanTempFilesNow() {
        viewModelScope.launch {
            runCatching { smartStorageAnalyzer.cleanTempOnly() }
                .onSuccess { freed ->
                    operationLogManager?.recordOperation(
                        operationType = OperationLogType.STORAGE_CLEANUP,
                        fileName = "مجلد المؤقتات",
                        settingsSummary = "تنظيف المؤقتات من مدير التخزين",
                        resultStatus = OperationResultStatus.SUCCESS,
                        bytesSaved = freed
                    )
                    _events.tryEmit("تم تنظيف الملفات المؤقتة وتحرير ${Formatters.formatBytes(freed)}")
                    refreshStorageAudit()
                }
                .onFailure { err ->
                    _events.tryEmit("تعذر تنظيف الملفات المؤقتة: ${err.localizedMessage ?: "خطأ"}")
                }
        }
    }

    fun deleteStorageEntry(path: String) {
        viewModelScope.launch {
            val target = File(path)
            val freed = withContext(Dispatchers.IO) {
                runCatching {
                    val canonicalTarget = target.canonicalPath
                    val allowedRoots = listOf(
                        storageManager.downloadsDir,
                        storageManager.exportsDir,
                        storageManager.subtitlesDir,
                        storageManager.backupsDir,
                        storageManager.tempDir,
                        appContext.cacheDir
                    ).map { it.canonicalPath }
                    val isInsideWorkspace = allowedRoots.any { root ->
                        canonicalTarget.startsWith(root + File.separator)
                    }
                    val isVaultProtected = canonicalTarget.contains("${File.separator}private_vault${File.separator}")
                    if (!isInsideWorkspace || isVaultProtected || !target.isFile) {
                        -1L
                    } else {
                        val size = target.length()
                        if (target.delete()) size else -2L
                    }
                }.getOrDefault(-2L)
            }
            when {
                freed >= 0L -> {
                    operationLogManager?.recordOperation(
                        operationType = OperationLogType.STORAGE_CLEANUP,
                        fileName = target.name,
                        settingsSummary = "حذف يدوي من مدير التخزين الذكي",
                        resultStatus = OperationResultStatus.SUCCESS,
                        bytesSaved = freed
                    )
                    _events.tryEmit("تم حذف «${target.name}» وتحرير ${Formatters.formatBytes(freed)}")
                    refreshStorageAudit()
                }
                freed == -1L -> _events.tryEmit("لا يمكن حذف ملف خارج مجلدات التطبيق الآمنة")
                else -> _events.tryEmit("تعذر حذف الملف المحدد")
            }
        }
    }

    fun publishStorageEntryToGallery(path: String, category: StorageFileCategory) {
        val publisher = mediaStorePublisher ?: return
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) {
            _events.tryEmit("الملف غير متاح للحفظ في المعرض")
            return
        }
        val (mediaType, mime) = when (category) {
            StorageFileCategory.VIDEO -> MediaType.VIDEO to "video/mp4"
            StorageFileCategory.AUDIO -> MediaType.AUDIO to when (file.extension.lowercase()) {
                "m4a", "aac" -> "audio/mp4"
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                "flac" -> "audio/flac"
                else -> "audio/mpeg"
            }
            StorageFileCategory.IMAGE -> MediaType.IMAGE to when (file.extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            else -> {
                _events.tryEmit("هذا النوع يُشارك مباشرة ولا يندرج ضمن ألبوم الوسائط")
                return
            }
        }
        viewModelScope.launch {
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
                    settingsSummary = "حفظ إلى المعرض (${res.displayPath})",
                    resultStatus = OperationResultStatus.SUCCESS
                )
                _events.tryEmit("تم الحفظ في الجهاز: ${res.displayPath}")
            } else {
                _events.tryEmit("تعذر حفظ الملف في مجلد الوسائط العام")
            }
        }
    }

    fun updateMinFreeThresholdMb(mb: Int) {
        viewModelScope.launch {
            val coerced = mb.coerceIn(50, 4096)
            runCatching {
                val current = preferencesRepository.preferences.first().schedulerConfig
                preferencesRepository.setDownloadSchedulerConfig(current.copy(minFreeStorageMb = coerced))
            }.onSuccess {
                _events.tryEmit("تم ضبط الحد الأدنى للمساحة إلى $coerced MB")
                refreshStorageAudit()
            }.onFailure { err ->
                _events.tryEmit("تعذر حفظ الحد الأدنى للمساحة: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    // ==================== 2. Private Vault ====================

    fun setupVaultPin(pin: String) {
        viewModelScope.launch {
            when (val res = vaultManager.setPin(pin)) {
                is AppResult.Success -> _events.tryEmit("تم تعيين رمز PIN وحماية الخزنة بنجاح")
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun unlockVaultWithPin(pin: String) {
        viewModelScope.launch {
            when (val res = vaultManager.verifyAndUnlockDetailed(pin)) {
                is VaultUnlockOutcome.Unlocked -> _events.tryEmit("تم فتح الخزنة الخاصة")
                is VaultUnlockOutcome.LockedOut ->
                    _events.tryEmit("تم إيقاف المحاولات مؤقتاً للحماية. أعد المحاولة بعد ${res.remainingSeconds} ثانية.")
                is VaultUnlockOutcome.InvalidPin -> {
                    val hint = if (res.attemptsRemainingBeforeLockout > 0) {
                        " (المتبقي قبل الحظر المؤقت: ${res.attemptsRemainingBeforeLockout})"
                    } else ""
                    _events.tryEmit("رمز PIN غير صحيح$hint")
                }
                is VaultUnlockOutcome.Corrupted -> _events.tryEmit(res.reason)
            }
        }
    }

    fun unlockVaultWithBiometric(activity: FragmentActivity) {
        vaultManager.authenticateWithBiometric(activity) { success, errMsg ->
            if (success) {
                _events.tryEmit("تم فتح الخزنة عبر المصادقة الحيوية")
            } else if (!errMsg.isNullOrBlank()) {
                _events.tryEmit(errMsg)
            }
        }
    }

    fun lockVaultNow() {
        vaultManager.lockNow()
        _events.tryEmit("تم قفل الخزنة الخاصة")
    }

    fun onAppPaused() = vaultManager.onAppPaused()
    fun onAppResumed() = vaultManager.onAppResumed()
    fun suppressNextVaultAutoLock() = vaultManager.suppressNextAutoLockForPicker()

    fun toggleVaultBiometric(enabled: Boolean) {
        viewModelScope.launch { vaultManager.setBiometricEnabled(enabled) }
    }

    fun setVaultAutoLockMinutes(minutes: Int) {
        viewModelScope.launch { vaultManager.setAutoLockMinutes(minutes) }
    }

    fun toggleHideNotificationDetails(hide: Boolean) {
        viewModelScope.launch { vaultManager.setHideDetailsInNotifications(hide) }
    }

    fun importUriIntoVault(uri: Uri) {
        viewModelScope.launch {
            when (val res = vaultManager.importUriToVault(uri)) {
                is AppResult.Success -> {
                    _events.tryEmit("تم تشفير وإضافة «${res.data.originalName}» للخزنة (AES-256-GCM)")
                    notificationManager.postNotification(
                        title = "إضافة للخزنة",
                        message = res.data.originalName,
                        containsSensitiveMediaInfo = true
                    )
                }
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun exportVaultEntryOut(entryId: String, originalName: String) {
        viewModelScope.launch {
            val dest = File(storageManager.exportsDir, "vault_export_$originalName")
            when (val res = vaultManager.exportEntryToFile(entryId, dest)) {
                is AppResult.Success -> _events.tryEmit("تم فك التشفير والتصدير إلى: ${res.data.name}")
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun deleteVaultEntry(entryId: String) {
        viewModelScope.launch {
            when (val res = vaultManager.deleteVaultEntry(entryId)) {
                is AppResult.Success -> _events.tryEmit("تم حذف العنصر المشفر من الخزنة")
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    // ==================== 3. Recovery Center ====================

    fun scanRecoveryIssues() {
        viewModelScope.launch {
            runCatching {
                val projList = projectRepository.projects.first()
                val dlList = downloadRepository.getAllDownloadsOnce()
                mediaRecoveryManager.scanForRecoverableIssues(projList, dlList)
            }.onSuccess { report ->
                _recoveryReport.value = report
            }.onFailure { err ->
                _events.tryEmit("تعذر فحص ملفات الاسترداد: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    fun attemptRepairMedia(path: String) {
        viewModelScope.launch {
            when (val res = mediaRecoveryManager.attemptSafeVideoRemuxRepair(path)) {
                is AppResult.Success -> {
                    _events.tryEmit("تم توليد نسخة مُعاد تغليفها في: ${res.data.name}")
                    scanRecoveryIssues()
                }
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun deleteTempRecoveryArtifact(path: String) {
        viewModelScope.launch {
            val removed = mediaRecoveryManager.removeTempArtifact(path)
            if (removed) {
                _events.tryEmit("تم مسح المخلفات المؤقتة بنجاح")
                scanRecoveryIssues()
                refreshStorageAudit()
            } else {
                _events.tryEmit("لا يمكن حذف مسار خارج مجلد المؤقتات")
            }
        }
    }

    fun relinkProjectFile(project: StudioProject, newUri: Uri) {
        viewModelScope.launch {
            projectCoordinator.relinkProjectSource(project, newUri.toString())
            _events.tryEmit("تمت إعادة ربط ملف المشروع «${project.name}» بنجاح")
            scanRecoveryIssues()
        }
    }

    // ==================== 4. Projects, Versioning & Collaboration ====================

    fun setProjectStatus(projectId: String, status: ProjectLifecycleStatus) {
        viewModelScope.launch { projectCoordinator.setProjectStatus(projectId, status) }
    }

    fun setProjectCategory(projectId: String, category: String) {
        viewModelScope.launch { projectCoordinator.setProjectCategory(projectId, category) }
    }

    fun renameProject(project: StudioProject, newName: String) {
        viewModelScope.launch {
            when (val res = projectCoordinator.renameProject(project, newName)) {
                is AppResult.Success -> _events.tryEmit("تم تغيير اسم المشروع إلى «${res.data.name}»")
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun duplicateProject(project: StudioProject) {
        viewModelScope.launch {
            when (val res = projectCoordinator.duplicateProject(project)) {
                is AppResult.Success -> _events.tryEmit("تم نسخ المشروع إلى «${res.data.name}»")
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun deleteProjectKeepOriginalMedia(projectId: String) {
        viewModelScope.launch {
            projectCoordinator.deleteProjectOnly(projectId)
            _events.tryEmit("تم حذف سجل المشروع فقط مع بقاء ملفات الوسائط الأصلية كما هي")
        }
    }

    fun packageProject(project: StudioProject) {
        viewModelScope.launch {
            when (val res = projectCoordinator.packageProjectBundle(project)) {
                is AppResult.Success -> {
                    _lastPackagedBundle.value = res.data
                    val warnText = if (res.data.warnings.isNotEmpty()) " (مع تحذيرات نقص بعض الملفات)" else ""
                    _events.tryEmit("تم تجميع الحزمة: ${res.data.zipFile.name}$warnText")
                }
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun exportProjectBundleToSafUri(project: StudioProject, targetUri: Uri) {
        viewModelScope.launch {
            when (val res = projectCoordinator.packageProjectBundle(project)) {
                is AppResult.Success -> {
                    val copied = storageManager.copyFileToSafUri(res.data.zipFile, targetUri)
                    if (copied) {
                        _events.tryEmit("تم نقل/تصدير حزمة المشروع بنجاح إلى الوجهة المختارة")
                    } else {
                        _events.tryEmit("تعذر حفظ الحزمة في المسار المختار")
                    }
                }
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun exportAndShareProjectPreview(project: StudioProject) {
        viewModelScope.launch {
            val comments = commentsByProject.value[project.id].orEmpty()
            val suggestions = suggestionsByProject.value[project.id].orEmpty()
            val outFile = project.outputUri?.let { uriStr ->
                runCatching {
                    val u = Uri.parse(uriStr)
                    if (u.scheme.isNullOrBlank() || u.scheme == "file") File(u.path ?: uriStr) else null
                }.getOrNull()
            }?.takeIf { it.exists() && it.length() > 0L }

            val reportFile = withContext(Dispatchers.IO) {
                storageManager.createExportFile("preview_${project.name}", "txt").apply {
                    writeText(
                        buildString {
                            appendLine("معاينة مراجعة المشروع: ${project.name}")
                            appendLine("النوع: ${project.type.labelAr}")
                            if (project.notes.isNotBlank()) appendLine("ملاحظات: ${project.notes}")
                            appendLine("\nالتعليقات المرتبطة بالتوقيت (${comments.size}):")
                            comments.forEach { appendLine("- [${Formatters.formatDuration(it.timestampMs)}] ${it.author}: ${it.text}") }
                            appendLine("\nالتعديلات المقترحة (${suggestions.size}):")
                            suggestions.forEach { appendLine("- [${it.status.labelAr}] ${it.author}: ${it.proposal}") }
                        },
                        Charsets.UTF_8
                    )
                }
            }
            val files = listOfNotNull(outFile, reportFile)
            val intent = if (files.size > 1) {
                shareAndCastHelper.buildShareMultipleIntent(files, "معاينة مشروع: ${project.name}")
            } else {
                shareAndCastHelper.buildShareFileIntent(reportFile, "text/plain", "معاينة مشروع: ${project.name}")
            }
            runCatching { appContext.startActivity(intent) }
                .onSuccess { _events.tryEmit("تم تجهيز معاينة المشروع للمراجعة والمشاركة") }
                .onFailure { _events.tryEmit("تم حفظ تقرير المعاينة في: ${reportFile.name}") }
        }
    }

    fun saveProjectVersion(project: StudioProject, tag: String, notes: String) {
        viewModelScope.launch {
            runCatching { projectCoordinator.saveVersionSnapshot(project, tag, notes) }
                .onSuccess { snap -> _events.tryEmit("تم حفظ الإصدار «${snap.versionTag}» للمشروع") }
                .onFailure { _events.tryEmit("تعذر حفظ الإصدار") }
        }
    }

    fun compareProjectVersions(older: ProjectVersionSnapshot, newer: ProjectVersionSnapshot) {
        _lastVersionDiff.value = projectCoordinator.compareVersions(older, newer)
    }

    fun restoreVersionSafeCopy(
        project: StudioProject,
        snapshot: ProjectVersionSnapshot,
        createNewCopy: Boolean = true
    ) {
        viewModelScope.launch {
            when (val res = projectCoordinator.restoreVersionNonDestructive(project, snapshot, createNewCopy = createNewCopy)) {
                is AppResult.Success -> {
                    val msg = if (createNewCopy) {
                        "تمت استعادة الإصدار في نسخة مستقلة: «${res.data.name}»"
                    } else {
                        "تم تحديث المشروع الحالي إلى الإصدار «${snapshot.versionTag}» بموافقتك"
                    }
                    _events.tryEmit(msg)
                }
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun addCollaborationComment(projectId: String, author: String, timestampSec: Long, text: String) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            _events.tryEmit("يرجى كتابة نص التعليق أولاً.")
            return
        }
        viewModelScope.launch {
            runCatching {
                projectCoordinator.addComment(projectId, author.ifBlank { "مراجع" }, timestampSec.coerceAtLeast(0L) * 1000L, cleanText)
            }.onSuccess {
                _events.tryEmit("تمت إضافة تعليق المراجعة")
            }.onFailure { err ->
                _events.tryEmit("تعذر حفظ التعليق: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    fun deleteCollaborationComment(commentId: String) {
        viewModelScope.launch {
            runCatching { projectCoordinator.deleteComment(commentId) }
                .onFailure { _events.tryEmit("تعذر حذف التعليق") }
        }
    }

    fun addCollaborationSuggestion(projectId: String, author: String, timestampSec: Long, proposal: String) {
        val cleanProposal = proposal.trim()
        if (cleanProposal.isBlank()) {
            _events.tryEmit("يرجى كتابة نص المقترح أولاً.")
            return
        }
        viewModelScope.launch {
            runCatching {
                projectCoordinator.addSuggestion(projectId, author.ifBlank { "مراجع" }, timestampSec.coerceAtLeast(0L) * 1000L, cleanProposal)
            }.onSuccess {
                _events.tryEmit("تمت إضافة مقترح التعديل")
            }.onFailure { err ->
                _events.tryEmit("تعذر حفظ المقترح: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    fun updateSuggestionStatus(id: String, status: SuggestionStatus) {
        viewModelScope.launch {
            runCatching { projectCoordinator.setSuggestionStatus(id, status) }
                .onFailure { _events.tryEmit("تعذر تحديث حالة المقترح") }
        }
    }

    // ==================== 5. Voice/AI Assistant & Workflow Recipes ====================

    fun updateAssistantInput(text: String) {
        _assistantInputText.value = text
    }

    fun submitVoiceOrTextCommand(rawText: String) {
        val clean = rawText.trim()
        if (clean.isBlank()) {
            _events.tryEmit("يرجى إدخال أمر أو نطقه عبر زر الميكروفون")
            return
        }
        _assistantInputText.value = clean
        val parsed = assistantCommandRouter.parseCommand(clean)
        _pendingCommand.value = parsed
        _assistantReply.value = null
    }

    fun clearPendingCommand() {
        _pendingCommand.value = null
    }

    fun askAiGeneralFallback(query: String) {
        viewModelScope.launch {
            aiService.streamPrompt(query, deepThinking = false).collect { event ->
                when (event) {
                    is AiStreamEvent.Loading -> _assistantReply.value = "جاري استشارة المساعد الذكي..."
                    is AiStreamEvent.Streaming -> _assistantReply.value = event.text
                    is AiStreamEvent.Completed -> _assistantReply.value = event.text
                    is AiStreamEvent.Error -> _assistantReply.value = event.message
                }
            }
        }
    }

    fun saveCustomRecipe(name: String, desc: String, steps: List<RecipeStepType>, format: String) {
        viewModelScope.launch {
            when (val res = workflowRecipeEngine.saveCustomRecipe(name, desc, steps, format)) {
                is AppResult.Success -> _events.tryEmit("تم حفظ الوصفة: ${res.data.name}")
                is AppResult.Error -> _events.tryEmit(res.message)
            }
        }
    }

    fun deleteCustomRecipe(id: String) {
        viewModelScope.launch { workflowRecipeEngine.deleteRecipe(id) }
    }

    fun runBatchRecipe(recipe: WorkflowRecipe, uris: List<Uri>, confirmedByUser: Boolean) {
        if (_isRunningRecipe.value) {
            _events.tryEmit("يوجد تشغيل حالي لوصفة؛ انتظر اكتماله.")
            return
        }
        viewModelScope.launch {
            _isRunningRecipe.value = true
            runCatching {
                workflowRecipeEngine.executeBatch(recipe, uris, confirmedByUser) { rec, uri, idx ->
                    executeSingleRecipeStepPipeline(rec, uri, idx)
                }
            }.onSuccess { result ->
                _lastRecipeResult.value = result
                _events.tryEmit("انتهت الوصفة: نجح ${result.processedCount} وتعذر ${result.failedCount}")
            }.onFailure { err ->
                _events.tryEmit("تعذر إتمام الوصفة: ${err.localizedMessage ?: "خطأ"}")
            }
            _isRunningRecipe.value = false
        }
    }

    private suspend fun executeSingleRecipeStepPipeline(
        recipe: WorkflowRecipe,
        uri: Uri,
        idx: Int
    ): AppResult<File> = withContext(Dispatchers.IO) {
        return@withContext when {
            recipe.steps.contains(RecipeStepType.EXTRACT_AUDIO) -> {
                val decoded = runCatching {
                    AudioCapabilityInspector.decodeToStereoPcm(appContext, uri, 0L, null, 44_100)
                }.getOrElse { err ->
                    return@withContext AppResult.Error("تعذر فك مسار الصوت: ${err.localizedMessage}")
                }
                val pcm = if (recipe.steps.contains(RecipeStepType.NORMALIZE_AUDIO)) {
                    normalizeStereoPcm(decoded.samplesStereo)
                } else {
                    decoded.samplesStereo
                }
                val fmt = if (recipe.targetOutputFormat.equals("mp3", true)) {
                    val mp3Supported = AudioCapabilityInspector.inspectSupportedFormats()
                        .firstOrNull { it.format == AudioOutputFormat.MP3 }?.supported == true
                    if (mp3Supported) AudioOutputFormat.MP3 else AudioOutputFormat.M4A
                } else {
                    AudioOutputFormat.M4A
                }
                audioFormatExporter.exportStereoPcm(
                    stereoPcm = pcm,
                    sampleRate = decoded.sampleRate,
                    format = fmt,
                    bitrateKbps = 192,
                    outputPrefix = "recipe_${idx + 1}",
                    metadata = AudioMetadataConfig(title = "وصفة ${recipe.name}")
                )
            }
            recipe.steps.contains(RecipeStepType.ENHANCE_VOICE) || recipe.steps.contains(RecipeStepType.BOOST_SPEECH) -> {
                val decoded = runCatching {
                    AudioCapabilityInspector.decodeToStereoPcm(appContext, uri, 0L, null, 44_100)
                }.getOrElse { err ->
                    return@withContext AppResult.Error("تعذر قراءة الملف الصوتي: ${err.localizedMessage}")
                }
                val enhanced = normalizeStereoPcm(decoded.samplesStereo)
                audioFormatExporter.exportStereoPcm(
                    stereoPcm = enhanced,
                    sampleRate = decoded.sampleRate,
                    format = AudioOutputFormat.M4A,
                    bitrateKbps = 192,
                    outputPrefix = "voice_clean_${idx + 1}"
                )
            }
            else -> {
                audioProcessor.extractOrTrimAudio(
                    sourceUri = uri,
                    outputPrefix = "recipe_item_${idx + 1}"
                )
            }
        }
    }

    private fun normalizeStereoPcm(pcm: ShortArray): ShortArray {
        var peak = 1
        for (s in pcm) {
            val a = kotlin.math.abs(s.toInt())
            if (a > peak) peak = a
        }
        val gain = (29000f / peak.toFloat()).coerceIn(0.5f, 3.5f)
        return ShortArray(pcm.size) { i ->
            (pcm[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    // ==================== 6. Sharing, LAN Transfer, Cast & USB ====================

    fun startLanSession() {
        if (_isStartingLan.value) return
        _isStartingLan.value = true
        viewModelScope.launch {
            try {
                val started = withContext(Dispatchers.IO) { lanServerManager.startSession() }
                val url = lanServerManager.sessionState.value.serverUrl
                _lanQrBitmap.value = if (started && url != null) {
                    withContext(Dispatchers.Default) { QrMatrixEncoder.encodeToBitmap(url, 520) }
                } else {
                    null
                }
                if (started) {
                    _events.tryEmit("بدأت جلسة النقل المحلي: $url")
                } else {
                    _events.tryEmit("تعذر تشغيل جلسة الشبكة المحلية")
                }
            } finally {
                _isStartingLan.value = false
            }
        }
    }

    fun stopLanSession() {
        lanServerManager.stopSession()
        _lanQrBitmap.value = null
        _isStartingLan.value = false
        _events.tryEmit("تم إغلاق جلسة الشبكة المحلية")
    }

    fun addLocalFileToLan(uri: Uri) {
        viewModelScope.launch {
            val file = storageManager.copyUriToTempFile(uri)
            if (file != null) {
                val mime = appContext.contentResolver.getType(uri) ?: "application/octet-stream"
                lanServerManager.addSharedFile(file, mime)
                _events.tryEmit("تمت إضافة ${file.name} لقائمة المشاركة المحلية")
            } else {
                _events.tryEmit("تعذر قراءة الملف المختار")
            }
        }
    }

    fun removeLanSharedFile(id: String) = lanServerManager.removeSharedFile(id)
    fun approveLanClient(ip: String) = lanServerManager.approveClient(ip)
    fun rejectLanClient(ip: String) = lanServerManager.rejectClient(ip)

    fun shareFileViaSystem(file: File, mimeType: String = "*/*") {
        runCatching { appContext.startActivity(shareAndCastHelper.buildShareFileIntent(file, mimeType)) }
            .onFailure { _events.tryEmit("تعذر فتح قائمة المشاركة") }
    }

    fun shareMultipleUrisViaSystem(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri -> storageManager.copyUriToTempFile(uri, "media") }
            }
            if (files.isEmpty()) {
                _events.tryEmit("تعذر تجهيز الملفات المختارة للمشاركة")
                return@launch
            }
            runCatching { appContext.startActivity(shareAndCastHelper.buildShareMultipleIntent(files)) }
                .onFailure { _events.tryEmit("تعذر فتح قائمة المشاركة") }
        }
    }

    fun sharePlaylistViaSystem(playlist: com.vidiohatak.domain.LocalPlaylist) {
        viewModelScope.launch {
            val intent = withContext(Dispatchers.IO) {
                shareAndCastHelper.buildSharePlaylistIntent(playlist, storageManager.exportsDir)
            }
            runCatching { appContext.startActivity(intent) }
                .onFailure { _events.tryEmit("تعذر مشاركة قائمة التشغيل") }
        }
    }

    fun shareTextViaSystem(subject: String, text: String) {
        runCatching { appContext.startActivity(shareAndCastHelper.buildShareTextIntent(subject, text)) }
            .onFailure { _events.tryEmit("تعذر فتح قائمة المشاركة") }
    }

    fun openCastSettings() {
        if (!shareAndCastHelper.openSystemCastSettings()) {
            _events.tryEmit("تعذر فتح إعدادات البث على هذا الجهاز")
        }
    }

    fun scanUsbTree(treeUri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { shareAndCastHelper.scanExternalSafTreeForMedia(treeUri) }
            }.onSuccess { found ->
                _usbScannedItems.value = found
                _events.tryEmit("تم فحص المجلد الخارجي: تم العثور على ${found.size} ملفاً")
            }.onFailure { err ->
                _events.tryEmit("تعذر الوصول إلى المجلد الخارجي: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    fun importUsbItemToWorkspace(item: UsbImportedItem) {
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(item.uriString)
                    val dest = storageManager.createDownloadFile(item.name)
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                        true
                    } ?: false
                }.getOrDefault(false)
            }
            if (copied) {
                _events.tryEmit("تم استيراد ${item.name} بأمان دون تعديل ملفات وحدة USB")
            } else {
                _events.tryEmit("تعذر استيراد ${item.name}")
            }
        }
    }

    // ==================== 7. Backup SAF Sync & Capability Center ====================

    fun backupToSafFolder(treeUri: Uri, encrypt: Boolean) {
        viewModelScope.launch {
            runCatching {
                backupManager.createBackupToUri(null, encrypt, targetSafFolderTreeUri = treeUri)
            }.onSuccess { res ->
                when (res) {
                    is AppResult.Success -> _events.tryEmit("تمت المزامنة إلى المجلد المختار: ${res.data.fileName}")
                    is AppResult.Error -> _events.tryEmit(res.message)
                }
            }.onFailure { err ->
                _events.tryEmit("تعذر إجراء النسخ الاحتياطي: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            runCatching {
                val hw = capabilityCenter.detectHardwareCapabilities(vaultManager.isBiometricAvailable())
                val audioReady = withContext(Dispatchers.IO) { onnxModelManager.scanInstalledModels().isNotEmpty() }
                val visionReady = withContext(Dispatchers.IO) { visionOnnxModelManager.scanInstalledModels().isNotEmpty() }
                val hasNet = networkMonitor.isCurrentlyConnected()
                val matrix = capabilityCenter.inspectCapabilityMatrix(
                    hw = hw,
                    audioModelInstalled = audioReady,
                    visionModelInstalled = visionReady,
                    hasInternet = hasNet,
                    hasCameraPermission = true,
                    hasMicPermission = true
                )
                val packs = capabilityCenter.getExtensionPacksCatalog(hw, audioReady, visionReady)
                Triple(hw, matrix, packs)
            }.onSuccess { (hw, matrix, packs) ->
                _hardwareCapabilities.value = hw
                _capabilityMatrix.value = matrix
                _extensionPacks.value = packs
            }.onFailure { err ->
                _events.tryEmit("تعذر تحديث إمكانات الجهاز: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    fun installExtensionPack(pack: ExtensionPackSpec) {
        viewModelScope.launch {
            val hw = _hardwareCapabilities.value ?: return@launch
            if (hw.freeStorageMb < pack.requiredFreeMb) {
                _events.tryEmit("المساحة المتاحة (${hw.freeStorageMb} MB) أقل من المطلوب (${pack.requiredFreeMb} MB)")
                return@launch
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    capabilityCenter.installPackManifest(pack)
                }
            }.onSuccess {
                _events.tryEmit("تم تفعيل وتجهيز «${pack.titleAr}»")
                refreshCapabilities()
            }.onFailure { err ->
                _events.tryEmit("تعذر تفعيل الحزمة: ${err.localizedMessage ?: "خطأ"}")
            }
        }
    }

    // ==================== 8. Statistics, Technical Report & App Updates ====================

    fun setStatsPeriod(period: StatsPeriodFilter) {
        _statsPeriod.value = period
    }

    fun updateEnrichedMediaSnapshot(items: List<EnrichedMediaItem>) {
        _enrichedMediaSnapshot.value = items
    }

    fun clearOperationLogs() {
        viewModelScope.launch {
            operationLogManager?.clearLogs()
            _events.tryEmit("تم مسح سجل العمليات")
        }
    }

    private fun buildCurrentSanitizedReportText(): String {
        val manager = operationLogManager ?: return "سجل العمليات غير متاح."
        val deviceLabel = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (Android ${android.os.Build.VERSION.RELEASE})"
        return manager.buildSanitizedTechnicalReport(
            logs = operationLogs.value,
            stats = statisticsSnapshot.value,
            appVersionLabel = "$appVersionName ($appVersionCode) • $appIdLabel",
            deviceLabel = deviceLabel
        )
    }

    fun exportTechnicalReportToSaf(targetUri: Uri) {
        viewModelScope.launch {
            val content = buildCurrentSanitizedReportText()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        true
                    } ?: false
                }.getOrDefault(false)
            }
            if (ok) {
                _events.tryEmit("تم حفظ التقرير التقني المنقّى بنجاح")
            } else {
                _events.tryEmit("تعذر حفظ التقرير في المسار المحدد")
            }
        }
    }

    fun shareTechnicalReportViaSystem() {
        viewModelScope.launch {
            val content = buildCurrentSanitizedReportText()
            val reportFile = withContext(Dispatchers.IO) {
                storageManager.createExportFile("vidiohatak_tech_report", "txt").apply {
                    writeText(content, Charsets.UTF_8)
                }
            }
            runCatching {
                appContext.startActivity(
                    shareAndCastHelper.buildShareFileIntent(
                        reportFile,
                        "text/plain",
                        "تقرير فيديوهاتك التقني المنقّى"
                    )
                )
            }.onSuccess {
                _events.tryEmit("تم تجهيز التقرير التقني للمشاركة")
            }.onFailure {
                _events.tryEmit("تعذر فتح قائمة المشاركة")
            }
        }
    }

    fun setUpdateFeedUrl(url: String) {
        _updateFeedUrl.value = url
    }

    fun checkForUpdatesNow() {
        val checker = appUpdateChecker ?: return
        if (_isCheckingUpdates.value) return
        viewModelScope.launch {
            _isCheckingUpdates.value = true
            when (val res = checker.checkForUpdates(_updateFeedUrl.value, appVersionName)) {
                is AppResult.Success -> {
                    _updateCheckResult.value = res.data
                    _events.tryEmit(res.data.statusMessageAr)
                }
                is AppResult.Error -> {
                    _events.tryEmit(res.message)
                }
            }
            _isCheckingUpdates.value = false
        }
    }

    fun openUpdateUrlInBrowser(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) {
            _events.tryEmit("رابط غير آمن؛ يُفتح فقط رابط HTTPS رسمي.")
            return
        }
        runCatching {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }.onFailure {
            _events.tryEmit("تعذر فتح المتصفح على هذا الجهاز")
        }
    }

    override fun onCleared() {
        super.onCleared()
        lanServerManager.stopSession()
    }
}
