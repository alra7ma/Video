package com.vidiohatak.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vidiohatak.ui.R
import com.vidiohatak.ui.components.EmptyStatePanel
import com.vidiohatak.ui.components.SectionCard

private enum class StudioCategory(val label: String) {
    ALL("الكل"),
    AI("الذكاء الاصطناعي"),
    VIDEO("الفيديو والمونتاج"),
    AUDIO("الصوت والترجمة"),
    PHOTO_CAMERA("الصور والكاميرا"),
    MANAGEMENT("الإدارة والأمان")
}

private data class StudioToolSpec(
    val key: String,
    val category: StudioCategory,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val tag: String
)

private val STUDIO_TOOLS = listOf(
    StudioToolSpec(
        key = "ai",
        category = StudioCategory.AI,
        icon = Icons.Default.AutoAwesome,
        title = "المساعد الذكي (وضع التفكير العميق)",
        subtitle = "تحليل عميق وتخطيط مونتاج وكتابة نصوص وترجمات عبر Gemini",
        tag = "tool_ai_card"
    ),
    StudioToolSpec(
        key = "aicreator",
        category = StudioCategory.AI,
        icon = Icons.Default.AutoAwesome,
        title = "صناعة الفيديو الذكي والمونتاج التلقائي (AI Creator)",
        subtitle = "منشئ تلقائي، المخرج الذكي، Beat Sync، فيديوهات قصيرة 9:16، وثائقي وإعلانات",
        tag = "tool_ai_creator_card"
    ),
    StudioToolSpec(
        key = "speechintelligence",
        category = StudioCategory.AI,
        icon = Icons.Default.Translate,
        title = "استوديو التفريغ والترجمة والدبلجة والبحث الذكي",
        subtitle = "تفريغ الكلام، بحث بالكلام وOCR، تلخيص، اسأل عن الفيديو، ترجمة ودبلجة",
        tag = "tool_speech_intelligence_card"
    ),
    StudioToolSpec(
        key = "multitrack",
        category = StudioCategory.VIDEO,
        icon = Icons.Default.Layers,
        title = "المحرر الاحترافي متعدد المسارات (Multi-Track)",
        subtitle = "9 مسارات مستقلة، Keyframes و6 منحنيات، Motion Graphics، Color Master وHDR",
        tag = "tool_multitrack_card"
    ),
    StudioToolSpec(
        key = "video",
        category = StudioCategory.VIDEO,
        icon = Icons.Default.ContentCut,
        title = "استوديو تحرير الفيديو (ULTRA MEDIA STUDIO)",
        subtitle = "قص متعدد، تقسيم، دمج، 10 انتقالات، سرعة ومنحنيات، عكس، مؤثرات وعلامة مائية",
        tag = "tool_video_card"
    ),
    StudioToolSpec(
        key = "visuallab",
        category = StudioCategory.VIDEO,
        icon = Icons.Default.AutoFixHigh,
        title = "مختبر تحسين الفيديو وLUTs (Enhancement Lab)",
        subtitle = "تثبيت الاهتزاز، تقليل التشويش، معالجة الضغط، توازن الأبيض، LUTs .cube ورفع الدقة",
        tag = "tool_visual_lab_card"
    ),
    StudioToolSpec(
        key = "visualisolation",
        category = StudioCategory.VIDEO,
        icon = Icons.Default.Layers,
        title = "العزل البصري وكروما (AI Visual Isolation)",
        subtitle = "إزالة وتغيير وتمويه الخلفية، Green Screen، فرشاة القناع اليدوي، ونماذج ONNX",
        tag = "tool_visual_isolation_card"
    ),
    StudioToolSpec(
        key = "motionprivacy",
        category = StudioCategory.VIDEO,
        icon = Icons.Default.VisibilityOff,
        title = "التتبع الذكي والخصوصية البصرية",
        subtitle = "تتبع الأهداف والشعارات وتصحيح المسار، وطمس الوجوه واللوحات وأرقام الهواتف",
        tag = "tool_motion_privacy_card"
    ),
    StudioToolSpec(
        key = "audio",
        category = StudioCategory.AUDIO,
        icon = Icons.Default.GraphicEq,
        title = "استوديو الصوت الاحترافي (Audio Studio)",
        subtitle = "استخراج من الفيديو، تحويل M4A/MP3/WAV/AAC/FLAC، +26 مؤثراً، مسجل، ماسترنج وTTS",
        tag = "tool_audio_card"
    ),
    StudioToolSpec(
        key = "audioseparation",
        category = StudioCategory.AUDIO,
        icon = Icons.Default.AutoAwesome,
        title = "فصل الغناء والذكاء الصوتي (AI Separation)",
        subtitle = "فصل الغناء والآلات عبر نماذج ONNX، مازج المسارات، وتحليل BPM والصمت والتكرار",
        tag = "tool_audio_separation_card"
    ),
    StudioToolSpec(
        key = "subtitle",
        category = StudioCategory.AUDIO,
        icon = Icons.Default.Subtitles,
        title = "محرر الترجمات (SRT / VTT)",
        subtitle = "استيراد وتعديل النصوص وضبط الإزاحة الزمنية وتصدير ملفات SRT وVTT",
        tag = "tool_subtitle_card"
    ),
    StudioToolSpec(
        key = "procamera",
        category = StudioCategory.PHOTO_CAMERA,
        icon = Icons.Default.CameraAlt,
        title = "الكاميرا الاحترافية، الملقن، وتعدد الكاميرات",
        subtitle = "تصوير فيديو/صور بإعدادات الجهاز الفعلية، Teleprompter، مزامنة وتركيب الكاميرات",
        tag = "tool_pro_camera_card"
    ),
    StudioToolSpec(
        key = "screenrecorder",
        category = StudioCategory.PHOTO_CAMERA,
        icon = Icons.AutoMirrored.Filled.ScreenShare,
        title = "مسجل الشاشة الرسمي (Screen Recorder)",
        subtitle = "تسجيل الشاشة مع الميكروفون أو الصوت الداخلي للنظام (Android 10+) وإرساله للمحرر",
        tag = "tool_screen_recorder_card"
    ),
    StudioToolSpec(
        key = "privacycleaner",
        category = StudioCategory.PHOTO_CAMERA,
        icon = Icons.Default.PrivacyTip,
        title = "منظف الخصوصية الذكي (EXIF + التمويه والتتبع)",
        subtitle = "حذف GPS وEXIF، رصد وتمويه الوجوه واللوحات والأرقام مع معاينة فورية",
        tag = "tool_privacy_cleaner_card"
    ),
    StudioToolSpec(
        key = "photo",
        category = StudioCategory.PHOTO_CAMERA,
        icon = Icons.Default.PhotoFilter,
        title = "استوديو الصور المتقدم",
        subtitle = "قص، تدوير، قلب، تحسين وتلوين، إزالة وتغيير الخلفية، كولاج، أغلفة وذكاء اصطناعي",
        tag = "tool_photo_card"
    ),
    StudioToolSpec(
        key = "phototovideo",
        category = StudioCategory.PHOTO_CAMERA,
        icon = Icons.Default.PlayCircle,
        title = "إنشاء فيديو من الصور (Photo to Video)",
        subtitle = "تحويل الصور إلى فيديو احترافي مع Ken Burns، انتقالات، 9 قوالب وموسيقى حتى 4K",
        tag = "tool_photo_to_video_card"
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioHubScreen(
    onOpenTool: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(StudioCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredTools = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim()
        STUDIO_TOOLS.filter { spec ->
            val catOk = selectedCategory == StudioCategory.ALL || spec.category == selectedCategory
            val qOk = q.isEmpty() || spec.title.contains(q, ignoreCase = true) || spec.subtitle.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    val showManagementSection = selectedCategory == StudioCategory.ALL || selectedCategory == StudioCategory.MANAGEMENT

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero),
                        contentDescription = "استوديو فيديوهاتك",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.82f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "استوديو فيديوهاتك المتكامل",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "أدوات معالجة غير مدمّرة للفيديو والصوت والصور والترجمات والذكاء الاصطناعي",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("ابحث عن أداة مونتاج، صوت، كاميرا، أو ذكاء...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudioCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.label) }
                            )
                        }
                    }
                }
            }

            if (selectedCategory != StudioCategory.MANAGEMENT) {
                item {
                    SectionCard(
                        title = if (selectedCategory == StudioCategory.ALL) "أدوات الإنتاج والمعالجة" else selectedCategory.label,
                        subtitle = "${filteredTools.size} أداة جاهزة للتشغيل",
                        icon = Icons.Default.AutoFixHigh
                    ) {
                        if (filteredTools.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Default.Search,
                                title = "لا توجد أدوات مطابقة",
                                message = "جرّب كلمة بحث أخرى أو اختر تصنيف «الكل»."
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                filteredTools.forEach { spec ->
                                    StudioToolRow(
                                        icon = spec.icon,
                                        title = spec.title,
                                        subtitle = spec.subtitle,
                                        tag = spec.tag,
                                        onClick = { onOpenTool(spec.key) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showManagementSection) {
                item {
                    SectionCard(
                        title = "الإدارة والتخزين والحماية والاتصال",
                        subtitle = "ملفاتك، المشاريع، الخزنة، والنسخ الاحتياطي",
                        icon = Icons.Default.FolderCopy
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(onClick = { onOpenTool("projects") }) {
                                Icon(Icons.Default.FolderCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("مشاريعي والإصدارات")
                            }
                            FilledTonalButton(onClick = { onOpenTool("smartstorage") }) {
                                Icon(Icons.Default.SdStorage, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("التخزين الذكي")
                            }
                            FilledTonalButton(onClick = { onOpenTool("vault") }) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الخزنة الخاصة")
                            }
                            FilledTonalButton(onClick = { onOpenTool("recovery") }) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("استعادة الوسائط")
                            }
                            FilledTonalButton(onClick = { onOpenTool("voiceassistant") }) {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الأوامر الصوتية")
                            }
                            FilledTonalButton(onClick = { onOpenTool("recipes") }) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("وصفات سير العمل")
                            }
                            FilledTonalButton(onClick = { onOpenTool("sharing") }) {
                                Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("النقل المحلي والبث")
                            }
                            FilledTonalButton(onClick = { onOpenTool("capabilities") }) {
                                Icon(Icons.Default.DeveloperBoard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("القدرات والإضافات")
                            }
                            FilledTonalButton(onClick = { onOpenTool("duplicates") }) {
                                Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ذكاء التكرار")
                            }
                            FilledTonalButton(onClick = { onOpenTool("stats") }) {
                                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الإحصاءات")
                            }
                            FilledTonalButton(onClick = { onOpenTool("operationlog") }) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("سجل العمليات")
                            }
                            FilledTonalButton(onClick = { onOpenTool("updates") }) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("التحديثات")
                            }
                            FilledTonalButton(onClick = { onOpenTool("privacy") }) {
                                Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الخصوصية والأمان")
                            }
                            FilledTonalButton(onClick = { onOpenTool("backup") }) {
                                Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("النسخ الاحتياطي")
                            }
                            FilledTonalButton(onClick = { onOpenTool("automation") }) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الأتمتة")
                            }
                            FilledTonalButton(onClick = { onOpenTool("notifications") }) {
                                Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الإشعارات")
                            }
                            OutlinedButton(onClick = { onOpenTool("settings") }) {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("المظهر والإعدادات")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    OutlinedCard(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("subscreen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    }
}
