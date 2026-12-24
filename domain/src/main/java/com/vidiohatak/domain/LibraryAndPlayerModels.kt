package com.vidiohatak.domain

data class RecentLink(
    val id: String,
    val url: String,
    val title: String,
    val mimeType: String,
    val mediaType: MediaType,
    val contentLengthBytes: Long,
    val isDirectDownloadable: Boolean,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class StudioProject(
    val id: String,
    val name: String,
    val type: ProjectType,
    val sourceUri: String? = null,
    val outputUri: String? = null,
    val notes: String = "",
    val metadataJson: String = "{}",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class AutomationRule(
    val id: String,
    val title: String,
    val description: String,
    val ruleType: String,
    val enabled: Boolean,
    val intervalHours: Int = 24,
    val lastRunMs: Long? = null
)

data class AppNotificationRecord(
    val id: String,
    val title: String,
    val message: String,
    val category: String,
    val isRead: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class BackupRecord(
    val id: String,
    val fileName: String,
    val encrypted: Boolean,
    val sizeBytes: Long,
    val itemCount: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class StorageSummary(
    val totalDeviceBytes: Long,
    val freeDeviceBytes: Long,
    val appDownloadsBytes: Long,
    val appExportsBytes: Long,
    val appCacheBytes: Long
) {
    val usedDeviceBytes: Long get() = (totalDeviceBytes - freeDeviceBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalDeviceBytes > 0L) (usedDeviceBytes.toFloat() / totalDeviceBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class MediaInspectionReport(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val frameRate: Float?,
    val videoMime: String?,
    val audioMime: String?,
    val hardwareVideoDecoders: List<String>,
    val hardwareVideoEncoders: List<String>
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val paletteId: ColorPaletteId = ColorPaletteId.OBSIDIAN_CYAN,
    val fontScale: Float = 1.0f,
    val screenReaderBoost: Boolean = false,
    val visibleHomeCards: List<HomeCardId> = HomeCardId.entries,
    val homeCardOrder: List<HomeCardId> = HomeCardId.entries,
    val clipboardMode: ClipboardMode = ClipboardMode.DETECT_WITH_CONFIRM,
    val autoDownloadConsentGranted: Boolean = false,
    val schedulerConfig: DownloadSchedulerConfig = DownloadSchedulerConfig()
)

// ==================== Request 4: Personal Media Library & Ultimate Player ====================

enum class LibraryScope(val labelAr: String) {
    ALL("الكل"),
    VIDEOS("الفيديوهات"),
    IMAGES("الصور"),
    AUDIOS("الصوتيات"),
    SUBTITLES("الترجمات"),
    EXTRACTED_FRAMES("الصور المستخرجة"),
    PROCESSED_FILES("الملفات المعالجة"),
    PROJECTS("المشروعات")
}

enum class LibrarySectionTab(val labelAr: String) {
    FILES("الملفات"),
    FOLDERS("المجلدات"),
    COLLECTIONS("المجموعات"),
    FAVORITES("المفضلة"),
    WATCH_LATER("المشاهدة لاحقاً"),
    RECENT("آخر الملفات")
}

enum class LibrarySortOption(val labelAr: String) {
    NEWEST("الأحدث أولاً"),
    OLDEST("الأقدم أولاً"),
    NAME_ASC("الاسم (أ-ي)"),
    SIZE_DESC("الأكبر حجماً"),
    DURATION_DESC("الأطول مدة"),
    MOST_PLAYED("الأكثر تشغيلاً")
}

enum class LibraryViewMode(val labelAr: String) {
    LIST("عرض القائمة"),
    GRID("العرض الشبكي")
}

enum class LibraryQualityFilter(val labelAr: String) {
    ANY("كل الجودات"),
    UHD_4K("4K (2160p+)"),
    FHD_1080("FHD (1080p)"),
    HD_720("HD (720p)"),
    SD("أقل من 720p")
}

enum class LibraryDateRangeFilter(val labelAr: String, val maxAgeDays: Long?) {
    ALL("كل التواريخ", null),
    TODAY("اليوم", 1L),
    LAST_7_DAYS("آخر 7 أيام", 7L),
    LAST_30_DAYS("آخر 30 يوماً", 30L)
}

enum class LibraryStatusFilter(val labelAr: String) {
    ALL("كل الحالات"),
    FAVORITE("المفضلة فقط"),
    WATCH_LATER("المشاهدة لاحقاً"),
    RESUMABLE("جاري مشاهدتها/تشغيلها"),
    DOWNLOADED("منزّلة"),
    PROCESSED("معالجة")
}

data class MediaCategory(
    val id: String,
    val nameAr: String,
    val isDefault: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

object DefaultMediaCategories {
    val ALL: List<MediaCategory> = listOf(
        MediaCategory("cat_edu", "تعليم", isDefault = true),
        MediaCategory("cat_ent", "ترفيه", isDefault = true),
        MediaCategory("cat_sports", "رياضة", isDefault = true),
        MediaCategory("cat_news", "أخبار", isDefault = true),
        MediaCategory("cat_religious", "ديني", isDefault = true),
        MediaCategory("cat_family", "عائلي", isDefault = true),
        MediaCategory("cat_travel", "رحلات", isDefault = true),
        MediaCategory("cat_business", "أعمال", isDefault = true),
        MediaCategory("cat_other", "أخرى", isDefault = true)
    )
}

data class MediaMetadataRecord(
    val uriString: String,
    val categoryId: String = "cat_other",
    val isCategoryAutoSuggested: Boolean = false,
    val tags: List<String> = emptyList(),
    val notes: String = "",
    val isFavorite: Boolean = false,
    val watchLater: Boolean = false,
    val collectionName: String? = null,
    val folderName: String = "مساحة التطبيق",
    val lastOpenedAtMs: Long? = null,
    val openCount: Int = 0,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val bitrateBps: Int = 0,
    val platformHint: LinkPlatform? = null,
    val qualityHint: String? = null,
    val fingerprintSha256: String? = null,
    val visualHashHex: String? = null,
    val codecSummary: String? = null,
    val indexedTranscriptText: String = "",
    val indexedScreenText: String = "",
    val subtitleText: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class EnrichedMediaItem(
    val media: MediaItem,
    val metadata: MediaMetadataRecord,
    val categoryName: String,
    val scope: LibraryScope,
    val isDownloaded: Boolean = false,
    val isProcessed: Boolean = false,
    val isExtractedFrame: Boolean = false,
    val linkedProjectId: String? = null,
    val downloadStatus: DownloadStatus? = null,
    val sourcePlatform: LinkPlatform? = null,
    val qualityLabel: String? = null
) {
    val effectiveDurationMs: Long get() = metadata.durationMs.takeIf { it > 0L } ?: media.durationMs
    val effectiveWidth: Int get() = metadata.width.takeIf { it > 0 } ?: media.width
    val effectiveHeight: Int get() = metadata.height.takeIf { it > 0 } ?: media.height
    val resolutionLabel: String?
        get() = when {
            !qualityLabel.isNullOrBlank() -> qualityLabel
            effectiveHeight > 0 -> "${effectiveHeight}p"
            else -> null
        }
}

data class SmartSearchQuery(
    val text: String = "",
    val scope: LibraryScope = LibraryScope.ALL,
    val categoryId: String? = null,
    val platform: LinkPlatform? = null,
    val qualityFilter: LibraryQualityFilter = LibraryQualityFilter.ANY,
    val dateRange: LibraryDateRangeFilter = LibraryDateRangeFilter.ALL,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val minDurationMs: Long? = null,
    val maxDurationMs: Long? = null,
    val folderFilter: String? = null,
    val collectionFilter: String? = null,
    val sortOption: LibrarySortOption = LibrarySortOption.NEWEST
)

enum class DuplicateMatchType(val labelAr: String, val descriptionAr: String) {
    EXACT("متطابقة", "تطابق تام في البصمة الرقمية SHA-256 والحجم"),
    SIMILAR("متشابهة", "تشابه بصري تقريبي في الإطارات والخصائص"),
    DIFFERENT_QUALITY("نسخ مختلفة الجودة", "نفس المحتوى أو الاسم بدقة أو حجم مختلف"),
    POSSIBLE_DUPLICATE("محتملة التكرار", "تشابه في الاسم أو المدة أو بيانات الترميز")
}

data class DuplicateGroup(
    val id: String,
    val matchType: DuplicateMatchType,
    val reasonAr: String,
    val items: List<EnrichedMediaItem>,
    val recommendedKeepUri: String,
    val potentialSavingsBytes: Long
)

data class MediaBookmark(
    val id: String,
    val mediaUri: String,
    val label: String,
    val positionMs: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class LocalPlaylist(
    val id: String,
    val name: String,
    val isAudioOnly: Boolean = false,
    val itemUris: List<String> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class LinkedFolder(
    val treeUri: String,
    val displayName: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

enum class PlayerAspectMode(val labelAr: String) {
    FIT("ملاءمة الشاشة"),
    FILL("ملء الإطار"),
    ZOOM("تكبير وقص"),
    FIXED_WIDTH("عرض كامل"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    RATIO_1_1("1:1")
}

enum class RepeatModeOption(val labelAr: String) {
    OFF("بدون تكرار"),
    ONE("تكرار الملف الحالي"),
    ALL("تكرار القائمة")
}

object PlayerSpeedPresets {
    val ALL: List<Float> = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f, 4.0f)
}

enum class AudioEqPreset(val labelAr: String, val gainsDbRatio: List<Float>) {
    FLAT("قياسي", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)),
    BASS_BOOST("جهير عميق", listOf(0.85f, 0.72f, 0.5f, 0.48f, 0.52f)),
    VOCAL_PODCAST("صوت وبودكاست", listOf(0.35f, 0.48f, 0.78f, 0.82f, 0.6f)),
    CLASSICAL("كلاسيكي", listOf(0.65f, 0.55f, 0.5f, 0.6f, 0.72f)),
    TREBLE_CLEAR("وضوح عالٍ", listOf(0.45f, 0.5f, 0.6f, 0.75f, 0.88f)),
    CUSTOM("مخصص", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f))
}
