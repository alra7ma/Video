package com.vidiohatak.domain

enum class MediaType {
    VIDEO, AUDIO, IMAGE, SUBTITLE, UNKNOWN
}

enum class DownloadStatus {
    QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class ColorPaletteId(val displayNameAr: String) {
    OBSIDIAN_CYAN("سماوي ليلي"),
    ROYAL_EMERALD("زمردي فاخر"),
    SUNSET_AMBER("عنبر ذهبي"),
    CRIMSON_ROSE("ياقوتي دافئ"),
    DYNAMIC("ألوان النظام")
}

enum class HomeCardId(val titleAr: String) {
    LINK_BAR("شريط استقبال الروابط"),
    CLIPBOARD_STATUS("حالة الحافظة"),
    QUICK_STATS("الإحصاءات المختصرة"),
    STORAGE_SUMMARY("مساحة التخزين"),
    ACTIVE_DOWNLOADS("التنزيلات الجارية"),
    RECENT_LINKS("الروابط الحديثة"),
    RECENT_VIDEOS("آخر الفيديوهات"),
    TOOL_SHORTCUTS("اختصارات الأدوات")
}

enum class ProjectType(val labelAr: String) {
    VIDEO("مشروع فيديو"),
    AUDIO("مشروع صوتي"),
    PHOTO("مشروع صورة"),
    SUBTITLE("مشروع ترجمة"),
    AI_PLAN("تحليل ذكي")
}

enum class LinkPlatform(val labelAr: String, val brandKey: String) {
    YOUTUBE("YouTube", "youtube"),
    FACEBOOK("Facebook", "facebook"),
    INSTAGRAM("Instagram", "instagram"),
    TIKTOK("TikTok", "tiktok"),
    X_TWITTER("X (Twitter)", "x"),
    DIRECT_MEDIA("ملف وسائط مباشر", "direct"),
    WEB_GENERIC("رابط ويب عام", "web")
}

enum class LinkContentType(val labelAr: String) {
    VIDEO("فيديو"),
    SHORT_VIDEO("فيديو قصير / Shorts"),
    REEL("ريلز (Reel)"),
    LIVE_STREAM("بث مباشر"),
    CHANNEL_OR_PROFILE("قناة / حساب"),
    PLAYLIST("قائمة تشغيل"),
    POST_WITH_MEDIA("منشور وسائط"),
    AUDIO("ملف صوتي"),
    IMAGE("صورة"),
    SHORT_LINK("رابط مختصر"),
    WEBPAGE("صفحة ويب"),
    UNKNOWN("غير محدد")
}

enum class LinkSource(val labelAr: String) {
    MANUAL("إدخال يدوي"),
    CLIPBOARD("الحافظة"),
    SHARE_INTENT("مشاركة خارجية"),
    TXT_IMPORT("ملف TXT"),
    JSON_IMPORT("ملف JSON / Takeout"),
    QR_CODE("ماسح QR")
}

enum class InboxAnalysisStatus(val labelAr: String) {
    PENDING("بانتظار التحليل"),
    ANALYZING("جاري الفحص..."),
    ANALYZED("تم التحليل"),
    DOWNLOAD_ALLOWED("جاهز للتنزيل"),
    OFFICIAL_PLAYBACK_ONLY("تشغيل رسمي فقط"),
    RESTRICTED("مقيّد / غير مسموح"),
    ERROR("تعذر الفحص")
}

enum class ClipboardMode(val labelAr: String, val descriptionAr: String) {
    DETECT_WITH_CONFIRM("كشف مع تأكيد", "يرصد الروابط عند فتح التطبيق ويعرض زر تأكيد قبل التحليل"),
    AUTO_ANALYZE("تحليل تلقائي", "يرصد الرابط عند فتح التطبيق ويحلّله تلقائياً دون بدء تنزيل"),
    AUTO_DOWNLOAD("تنزيل تلقائي", "ينزّل الروابط المباشرة المسموح بها تلقائياً بعد موافقة صريحة"),
    MANUAL("يدوي فقط", "لا يفحص الحافظة تلقائياً؛ اللصق والفحص يتم يدوياً فقط")
}

enum class YouTubeWatchState(val labelAr: String) {
    RECORDED("فيديو مسجل"),
    LIVE("بث مباشر الآن"),
    UPCOMING("عرض قادم / مجدول"),
    PLAYLIST_OR_CHANNEL("قائمة تشغيل أو قناة"),
    UNKNOWN("غير محدد")
}

data class PlatformCapability(
    val platform: LinkPlatform,
    val canRecognizeLink: Boolean,
    val canFetchPublicMetadata: Boolean,
    val canShowThumbnail: Boolean,
    val canPlayOfficially: Boolean,
    val canDirectDownload: Boolean,
    val availableQualitiesDescription: String,
    val knownRestrictions: String
)

data class YouTubeMetadata(
    val videoId: String? = null,
    val channelId: String? = null,
    val playlistId: String? = null,
    val title: String? = null,
    val channelName: String? = null,
    val thumbnailUrl: String? = null,
    val description: String? = null,
    val durationSeconds: Long? = null,
    val publishDate: String? = null,
    val availableQualitiesSummary: String = "الجودات المتاحة تُدار رسمياً داخل تطبيق YouTube أو المتصفح",
    val sourceUrl: String,
    val officialPlaybackUrl: String,
    val watchState: YouTubeWatchState = YouTubeWatchState.UNKNOWN,
    val officialOfflineGuidance: String = "للمشاهدة دون اتصال عبر الميزة الرسمية، افتح الفيديو في تطبيق YouTube واستخدم زر الحفظ الرسمي داخل التطبيق عند توفره لحسابك.",
    val authorizedDirectMediaUrl: String? = null
)

data class LinkInspectionReport(
    val originalUrl: String,
    val normalizedUrl: String,
    val finalUrl: String,
    val isValidSyntax: Boolean,
    val isSecuritySafe: Boolean,
    val securityNote: String? = null,
    val domain: String,
    val platform: LinkPlatform,
    val contentType: LinkContentType,
    val isShortLink: Boolean,
    val isReachable: Boolean,
    val httpStatusCode: Int? = null,
    val isDirectDownloadable: Boolean,
    val capability: PlatformCapability,
    val redirectChain: List<String> = emptyList(),
    val title: String,
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val mimeType: String = "application/octet-stream",
    val mediaType: MediaType = MediaType.UNKNOWN,
    val contentLengthBytes: Long = -1L,
    val supportsRange: Boolean = false,
    val suggestedFileName: String = "",
    val officialPlaybackUrl: String? = null,
    val youtubeMetadata: YouTubeMetadata? = null,
    val errors: List<String> = emptyList(),
    val restrictions: List<String> = emptyList(),
    val inspectedAtMs: Long = System.currentTimeMillis()
) {
    fun toLinkAnalysisResult(): LinkAnalysisResult = LinkAnalysisResult(
        originalUrl = originalUrl,
        resolvedUrl = youtubeMetadata?.authorizedDirectMediaUrl ?: finalUrl,
        title = title,
        suggestedFileName = suggestedFileName.ifBlank { "vidiohatak_media.mp4" },
        mimeType = mimeType,
        mediaType = mediaType,
        contentLengthBytes = contentLengthBytes,
        supportsRange = supportsRange,
        previewImageUrl = thumbnailUrl,
        description = description,
        httpStatusCode = httpStatusCode ?: 0,
        isDirectDownloadable = isDirectDownloadable,
        analyzedAtMs = inspectedAtMs
    )
}

data class SmartInboxItem(
    val id: String,
    val url: String,
    val canonicalUrl: String,
    val title: String,
    val platform: LinkPlatform,
    val contentType: LinkContentType,
    val source: LinkSource,
    val analysisStatus: InboxAnalysisStatus = InboxAnalysisStatus.PENDING,
    val downloadStatus: DownloadStatus? = null,
    val isQueued: Boolean = false,
    val isDirectDownloadable: Boolean = false,
    val mimeType: String = "",
    val thumbnailUrl: String? = null,
    val restrictionReason: String? = null,
    val inspectionJson: String? = null,
    val receivedAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class TakeoutImportItem(
    val url: String,
    val title: String,
    val sourceListName: String,
    val timestampHint: String? = null
)

data class MediaItem(
    val id: String,
    val title: String,
    val uriString: String,
    val filePath: String? = null,
    val mediaType: MediaType,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val dateAddedMs: Long = System.currentTimeMillis(),
    val isAppOwned: Boolean = false
)

data class DownloadTask(
    val id: String,
    val url: String,
    val title: String,
    val fileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val status: DownloadStatus,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val destinationPath: String? = null,
    val supportsRange: Boolean = false,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val platform: LinkPlatform = LinkPlatform.DIRECT_MEDIA,
    val thumbnailUrl: String? = null,
    val qualityLabel: String = "الأصل",
    val formatExt: String = "mp4",
    val priority: DownloadPriority = DownloadPriority.NORMAL,
    val queueOrder: Int = 0,
    val averageSpeedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val tempFilePath: String? = null,
    val audioTrackUrl: String? = null,
    val requiresMuxing: Boolean = false,
    val integrityVerified: Boolean = false,
    val checksumSha256: String? = null,
    val errorCode: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class DownloadPriority(val labelAr: String, val weight: Int) {
    HIGH("عالية", 3),
    NORMAL("عادية", 2),
    LOW("منخفضة", 1)
}

enum class QualityPreset(val labelAr: String, val descriptionAr: String) {
    HIGHEST("أعلى جودة", "اختيار أعلى دقة متاحة فعلياً"),
    SMALLEST("أقل حجم", "اختيار أصغر حجم أو أقل دقة متاحة"),
    BALANCED("جودة متوازنة", "اختيار دقة متوازنة حول 720p"),
    MOBILE_OPTIMIZED("مناسبة للهاتف", "اختيار حتى 1080p مناسب لشاشات الهواتف"),
    DATA_SAVER("توفير البيانات", "اختيار 480p أو أقل لتقليل استهلاك البيانات"),
    BEST_AV("أعلى صوت وصورة", "اختيار أعلى دقة فيديو مع أعلى مسار صوتي"),
    MANUAL("اختيار يدوي", "تحديد الخيار يدوياً من القائمة المتاحة")
}

data class MediaAudioOption(
    val id: String,
    val label: String,
    val language: String? = null,
    val codec: String? = null,
    val bitrateBps: Long? = null,
    val url: String? = null,
    val isDefault: Boolean = false
)

data class MediaQualityOption(
    val id: String,
    val label: String,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Float? = null,
    val expectedSizeBytes: Long? = null,
    val formatExt: String,
    val mimeType: String,
    val videoUrl: String,
    val audioUrl: String? = null,
    val audioInfo: String? = null,
    val hasVideo: Boolean = true,
    val hasAudio: Boolean = true,
    val requiresMuxing: Boolean = false,
    val bitrateBps: Long? = null,
    val isHlsVariant: Boolean = false
)

data class SmartMediaAnalysis(
    val sourceUrl: String,
    val resolvedUrl: String,
    val title: String,
    val platform: LinkPlatform,
    val thumbnailUrl: String? = null,
    val durationMs: Long? = null,
    val authorName: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val resolutionLabel: String? = null,
    val fps: Float? = null,
    val fileFormat: String? = null,
    val mimeType: String,
    val expectedSizeBytes: Long? = null,
    val audioOptions: List<MediaAudioOption> = emptyList(),
    val qualityOptions: List<MediaQualityOption> = emptyList(),
    val supportsRange: Boolean = false,
    val downloadStatusLabel: String = "جاهز للتنزيل",
    val isDownloadable: Boolean = false,
    val isHlsStream: Boolean = false,
    val restrictionNote: String? = null,
    val inspectionReport: LinkInspectionReport
)

data class DownloadSchedulerConfig(
    val wifiOnly: Boolean = false,
    val allowCellular: Boolean = true,
    val askBeforeCellular: Boolean = true,
    val maxConcurrentDownloads: Int = 2,
    val deferOnLowBattery: Boolean = true,
    val minFreeStorageMb: Int = 200,
    val maxRetryCount: Int = 3
)

data class DownloadErrorLogEntry(
    val id: String,
    val taskId: String,
    val taskTitle: String,
    val url: String,
    val errorMessage: String,
    val httpCode: Int? = null,
    val retryAttempt: Int = 0,
    val isPermanent: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class BatchLinkEntry(
    val id: String,
    val rawUrl: String,
    val canonicalUrl: String,
    val title: String,
    val platform: LinkPlatform,
    val isSelected: Boolean = true,
    val analysis: SmartMediaAnalysis? = null,
    val selectedQuality: MediaQualityOption? = null,
    val statusLabel: String = "بانتظار الفحص",
    val canDownload: Boolean = false,
    val restrictionReason: String? = null
)

data class BatchDownloadReport(
    val totalRequested: Int,
    val enqueuedCount: Int,
    val failedAnalysisCount: Int,
    val skippedRestrictedCount: Int,
    val duplicateSkippedCount: Int,
    val details: List<String> = emptyList(),
    val generatedAtMs: Long = System.currentTimeMillis()
)

data class LinkAnalysisResult(
    val originalUrl: String,
    val resolvedUrl: String,
    val title: String,
    val suggestedFileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val contentLengthBytes: Long,
    val supportsRange: Boolean,
    val previewImageUrl: String? = null,
    val description: String? = null,
    val httpStatusCode: Int = 200,
    val isDirectDownloadable: Boolean = false,
    val analyzedAtMs: Long = System.currentTimeMillis()
)

