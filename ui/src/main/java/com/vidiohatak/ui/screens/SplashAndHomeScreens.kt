package com.vidiohatak.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.vidiohatak.ui.icons.AppIcons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vidiohatak.core.Formatters
import com.vidiohatak.domain.DownloadStatus
import com.vidiohatak.domain.HomeCardId
import com.vidiohatak.domain.MediaType
import com.vidiohatak.domain.UserPreferences
import com.vidiohatak.storage.OutputCategory
import com.vidiohatak.ui.R
import com.vidiohatak.ui.components.EmptyStatePanel
import com.vidiohatak.ui.components.SectionCard
import com.vidiohatak.ui.components.StatusTagChip
import com.vidiohatak.ui.components.VidiohatakLogoMark
import com.vidiohatak.ui.viewmodel.MainAppViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.86f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1.0f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        alpha.animateTo(1f, animationSpec = tween(160))
        delay(120L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.24f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale.value)
                .alpha(alpha.value)
                .padding(24.dp)
        ) {
            VidiohatakLogoMark(size = 96.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "فيديوهاتك",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = Formatters.wrapLtr("Vidiohatak ULTRA MAX – INFINITY"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: MainAppViewModel,
    preferences: UserPreferences,
    onOpenDownloads: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPlayer: (uri: String, title: String, isAudio: Boolean) -> Unit,
    onOpenTool: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val linkInput by viewModel.linkInput.collectAsStateWithLifecycle()
    val clipboard by viewModel.clipboardState.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingLink.collectAsStateWithLifecycle()
    val analysisResult by viewModel.analysisResult.collectAsStateWithLifecycle()
    val activeInspectionReport by viewModel.activeInspectionReport.collectAsStateWithLifecycle()
    val inboxItems by viewModel.inboxItems.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val recentLinks by viewModel.recentLinks.collectAsStateWithLifecycle()
    val libraryMedia by viewModel.libraryMedia.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val storage by viewModel.storageSummary.collectAsStateWithLifecycle()
    val recentOutputs by viewModel.recentOutputs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    var selectedOutputCategory by remember { mutableStateOf<OutputCategory?>(null) }
    var showAllOutputs by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                val extracted = Formatters.extractFirstUrl(spoken)
                if (extracted != null) {
                    viewModel.updateLinkInput(extracted)
                    viewModel.analyzeCurrentLink()
                } else {
                    viewModel.updateLinkInput(spoken)
                    onShowMessage("تم التقاط الأمر الصوتي: $spoken")
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isOnline) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا يوجد اتصال بالإنترنت حالياً — الأدوات المحلية والمكتبة تعمل بشكل كامل.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item(key = "quick_command_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        icon = AppIcons.Mic,
                        label = "الأوامر الصوتية",
                        tag = "home_quick_voice",
                        onClick = { onOpenTool("voiceassistant") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = AppIcons.FolderCopy,
                        label = "المشاريع",
                        tag = "home_quick_projects",
                        onClick = { onOpenTool("projects") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = AppIcons.Download,
                        label = "تنزيل جماعي",
                        tag = "home_quick_batch",
                        onClick = { onOpenTool("batch") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = AppIcons.AutoAwesome,
                        label = "المساعد AI",
                        tag = "home_quick_ai",
                        onClick = { onOpenTool("ai") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val orderedVisible = preferences.homeCardOrder.filter { it in preferences.visibleHomeCards }
            orderedVisible.forEach { cardId ->
                when (cardId) {
                    HomeCardId.LINK_BAR -> item(key = cardId.name) {
                        SectionCard(
                            title = "Smart Link Intelligence",
                            subtitle = "تحليل المنصات، فحص الأمان، والتنزيل المصرح به",
                            icon = AppIcons.Link,
                            headerAction = {
                                TextButton(
                                    onClick = { onOpenTool("inbox") },
                                    modifier = Modifier.testTag("home_open_inbox_button")
                                ) {
                                    Icon(AppIcons.Inbox, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("الصندوق (${inboxItems.size})")
                                }
                            }
                        ) {
                            OutlinedTextField(
                                value = linkInput,
                                onValueChange = viewModel::updateLinkInput,
                                placeholder = { Text("https://youtube.com/... أو رابط فيديو مباشر") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                trailingIcon = {
                                    if (linkInput.isNotBlank()) {
                                        IconButton(onClick = { viewModel.updateLinkInput("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "مسح الرابط")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_link_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.analyzeCurrentLink(openInspector = false) },
                                    enabled = !isAnalyzing && linkInput.isNotBlank(),
                                    modifier = Modifier.testTag("analyze_link_button")
                                ) {
                                    if (isAnalyzing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(AppIcons.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("تحليل")
                                }

                                FilledTonalButton(
                                    onClick = { viewModel.analyzeCurrentLink(openInspector = true) },
                                    enabled = !isAnalyzing && linkInput.isNotBlank(),
                                    modifier = Modifier.testTag("inspect_link_button")
                                ) {
                                    Icon(AppIcons.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("فحص مفصل")
                                }

                                FilledTonalButton(
                                    onClick = { viewModel.pasteFromClipboardAndFill(analyzeImmediately = false) },
                                    modifier = Modifier.testTag("paste_link_button")
                                ) {
                                    Icon(AppIcons.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("لصق")
                                }

                                OutlinedButton(
                                    onClick = {
                                        val target = linkInput.trim()
                                        if (target.isBlank()) {
                                            onShowMessage("لا يوجد رابط لمشاركته.")
                                        } else {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, target)
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة الرابط"))
                                            }.onFailure {
                                                onShowMessage("لا يوجد تطبيق متاح لمشاركة الرابط حالياً.")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("share_link_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("مشاركة")
                                }

                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن لإدخال رابط أو أمر")
                                        }
                                        runCatching { voiceLauncher.launch(intent) }.onFailure {
                                            onShowMessage("خدمة الإدخال الصوتي غير متوفرة على هذا الجهاز.")
                                        }
                                    },
                                    modifier = Modifier.testTag("voice_command_button")
                                ) {
                                    Icon(AppIcons.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("أمر صوتي")
                                }
                            }

                            AnimatedVisibility(visible = analysisResult != null || activeInspectionReport != null) {
                                val rep = activeInspectionReport
                                val res = analysisResult
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (rep != null) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                StatusTagChip(text = rep.platform.labelAr)
                                                StatusTagChip(text = rep.contentType.labelAr)
                                                if (rep.isShortLink) {
                                                    StatusTagChip(text = stringResource(R.string.chip_converted_link))
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        Text(
                                            text = rep?.title ?: res?.title.orEmpty(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        val detailLine = if (res != null) {
                                            "${Formatters.wrapLtr(res.mimeType)} • ${if (res.contentLengthBytes > 0) Formatters.formatBytes(res.contentLengthBytes) else "حجم غير محدد"} • ${if (res.isDirectDownloadable) "تنزيل مباشر متاح" else "معاينة / تشغيل رسمي"}"
                                        } else {
                                            rep?.restrictions?.firstOrNull().orEmpty()
                                        }
                                        Text(
                                            text = detailLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (res != null && res.isDirectDownloadable) {
                                                Button(
                                                    onClick = {
                                                        if (rep != null) {
                                                            viewModel.openSmartMediaAnalyzerFromReport(rep)
                                                        } else {
                                                            viewModel.openSmartMediaAnalyzer(res.resolvedUrl)
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("start_download_button")
                                                ) {
                                                    Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("اختيار الجودة والتنزيل")
                                                }
                                            }
                                            if (res != null && res.isDirectDownloadable &&
                                                (res.mediaType == MediaType.VIDEO || res.mediaType == MediaType.AUDIO)
                                            ) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        onOpenPlayer(res.resolvedUrl, res.title, res.mediaType == MediaType.AUDIO)
                                                    },
                                                    modifier = Modifier.testTag("stream_resolved_button")
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("تشغيل")
                                                }
                                            }
                                            if (rep != null && (!rep.isDirectDownloadable) && (rep.officialPlaybackUrl ?: rep.finalUrl).startsWith("http")) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rep.officialPlaybackUrl ?: rep.finalUrl)))
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("open_official_home_button")
                                                ) {
                                                    Icon(AppIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("فتح رسمياً")
                                                }
                                            }
                                            if (rep != null) {
                                                OutlinedButton(
                                                    onClick = { viewModel.openInspectorForUrl(rep.originalUrl) },
                                                    modifier = Modifier.testTag("open_full_inspector_button")
                                                ) {
                                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("تقرير الفحص")
                                                }
                                            }
                                            if (res != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.runAiQuery(
                                                            "حلل تفاصيل هذا الرابط واقترح أفضل أسلوب معالجة واستفادة منه:\nالعنوان: ${res.title}\nالرابط: ${res.resolvedUrl}\nالنوع: ${res.mimeType}",
                                                            deepThinking = true
                                                        )
                                                        onOpenTool("ai")
                                                    }
                                                ) {
                                                    Icon(AppIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("تحليل ذكي")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeCardId.CLIPBOARD_STATUS -> item(key = cardId.name) {
                        SectionCard(
                            title = "ذكاء الحافظة",
                            subtitle = "الوضع الحالي: ${preferences.clipboardMode.labelAr}",
                            icon = AppIcons.ContentPaste,
                            headerAction = {
                                IconButton(
                                    onClick = { viewModel.checkClipboardExplicitly(analyzeImmediately = false) },
                                    modifier = Modifier.testTag("refresh_clipboard_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "فحص الحافظة الآن")
                                }
                            }
                        ) {
                            if (clipboard.detectedUrls.isNotEmpty()) {
                                val count = clipboard.detectedUrls.size
                                Text(
                                    text = if (count > 1) "تم رصد $count روابط جاهزة في الحافظة:" else "تم رصد رابط جاهز في الحافظة:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                clipboard.detectedUrls.take(2).forEach { detected ->
                                    Text(
                                        text = Formatters.wrapLtr(detected),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { viewModel.pasteFromClipboardAndFill(analyzeImmediately = true) },
                                        modifier = Modifier.testTag("clipboard_quick_analyze_button")
                                    ) {
                                        Text("تأكيد وتحليل")
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenTool("inbox") },
                                        modifier = Modifier.testTag("clipboard_open_inbox_button")
                                    ) {
                                        Text("فتح الصندوق")
                                    }
                                }
                            } else {
                                Text(
                                    text = if (clipboard.hasText) "يوجد نص في الحافظة لكنه لا يحتوي على رابط HTTP/HTTPS."
                                    else "الحافظة لا تحتوي على روابط حالياً.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HomeCardId.QUICK_STATS -> item(key = cardId.name) {
                        val completedCount = downloads.count { it.status == DownloadStatus.COMPLETED }
                        val activeCount = downloads.count {
                            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                        }
                        SectionCard(
                            title = "إحصاءات مختصرة",
                            icon = AppIcons.Analytics,
                            headerAction = {
                                TextButton(onClick = { onOpenTool("stats") }) {
                                    Text("التفاصيل")
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatPill("مكتملة", completedCount.toString(), Modifier.weight(1f), onClick = onOpenDownloads)
                                StatPill("جارية", activeCount.toString(), Modifier.weight(1f), onClick = onOpenDownloads)
                                StatPill("مكتبتي", libraryMedia.size.toString(), Modifier.weight(1f), onClick = onOpenLibrary)
                                StatPill("مشروعات", projects.size.toString(), Modifier.weight(1f), onClick = { onOpenTool("projects") })
                            }
                        }
                    }

                    HomeCardId.STORAGE_SUMMARY -> item(key = cardId.name) {
                        SectionCard(
                            title = "مساحة التخزين",
                            icon = AppIcons.Storage,
                            headerAction = {
                                TextButton(
                                    onClick = { onOpenTool("smartstorage") },
                                    modifier = Modifier.testTag("home_open_smart_storage_button")
                                ) {
                                    Text("إدارة التخزين")
                                }
                            }
                        ) {
                            val summary = storage
                            if (summary == null) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            } else {
                                LinearProgressIndicator(
                                    progress = { summary.usedFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "المتاح على الجهاز: ${Formatters.formatBytes(summary.freeDeviceBytes)} من أصل ${Formatters.formatBytes(summary.totalDeviceBytes)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatPill(
                                        label = "التنزيلات",
                                        value = Formatters.formatBytes(summary.appDownloadsBytes),
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenDownloads
                                    )
                                    StatPill(
                                        label = "المخرجات",
                                        value = Formatters.formatBytes(summary.appExportsBytes),
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenTool("smartstorage") }
                                    )
                                    StatPill(
                                        label = "المؤقت",
                                        value = Formatters.formatBytes(summary.appCacheBytes),
                                        modifier = Modifier.weight(1f),
                                        onClick = viewModel::clearTempCache
                                    )
                                }
                                if (summary.appCacheBytes > 0L) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = viewModel::clearTempCache,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("clear_temp_cache_button")
                                    ) {
                                        Icon(AppIcons.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تنظيف المؤقت (${Formatters.formatBytes(summary.appCacheBytes)})")
                                    }
                                }
                            }
                        }
                    }

                    HomeCardId.ACTIVE_DOWNLOADS -> item(key = cardId.name) {
                        val activeList = downloads.filter {
                            it.status == DownloadStatus.DOWNLOADING ||
                                it.status == DownloadStatus.QUEUED ||
                                it.status == DownloadStatus.PAUSED
                        }
                        SectionCard(
                            title = "التنزيلات الجارية",
                            icon = AppIcons.Download,
                            headerAction = {
                                TextButton(onClick = onOpenDownloads) { Text("عرض الكل") }
                            }
                        ) {
                            if (activeList.isEmpty()) {
                                EmptyStatePanel(
                                    icon = AppIcons.Download,
                                    title = "لا توجد تنزيلات جارية",
                                    message = "حلّل رابطاً مباشراً لبدء التنزيل في الخلفية."
                                )
                            } else {
                                activeList.take(3).forEach { task ->
                                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (task.status == DownloadStatus.DOWNLOADING) Formatters.formatSpeed(task.speedBytesPerSec) else "متوقف/في الانتظار",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        if (task.totalBytes > 0L) {
                                            LinearProgressIndicator(
                                                progress = { task.progressFraction },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeCardId.RECENT_LINKS -> item(key = cardId.name) {
                        SectionCard(
                            title = "الروابط الحديثة",
                            icon = AppIcons.History,
                            headerAction = {
                                if (recentLinks.isNotEmpty()) {
                                    TextButton(onClick = viewModel::clearRecentLinks) { Text("مسح") }
                                }
                            }
                        ) {
                            if (recentLinks.isEmpty()) {
                                Text(
                                    text = "لم يتم تحليل روابط بعد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                recentLinks.take(4).forEach { link ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.updateLinkInput(link.url)
                                                viewModel.analyzeCurrentLink()
                                            }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(link.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "${Formatters.wrapLtr(link.url)} • ${Formatters.formatRelativeArabic(link.createdAtMs)}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteRecentLink(link.id) }) {
                                            Icon(AppIcons.DeleteOutline, contentDescription = "حذف الرابط")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeCardId.RECENT_VIDEOS -> item(key = cardId.name) {
                        val videos = libraryMedia.filter { it.mediaType == MediaType.VIDEO }.take(4)
                        val categoryFilteredOutputs = remember(recentOutputs, selectedOutputCategory) {
                            if (selectedOutputCategory == null) {
                                recentOutputs
                            } else {
                                recentOutputs.filter { it.category == selectedOutputCategory }
                            }
                        }
                        val filteredOutputs = remember(categoryFilteredOutputs, showAllOutputs) {
                            if (showAllOutputs) categoryFilteredOutputs else categoryFilteredOutputs.take(6)
                        }
                        SectionCard(
                            title = if (recentOutputs.isNotEmpty()) "المخرجات والملفات المنظمة" else "آخر الفيديوهات",
                            subtitle = if (recentOutputs.isNotEmpty()) "مرتبة تلقائياً حسب النوع والمجلد" else null,
                            icon = AppIcons.FolderCopy,
                            headerAction = {
                                TextButton(onClick = onOpenLibrary) { Text("المكتبة") }
                            }
                        ) {
                            if (recentOutputs.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedOutputCategory == null,
                                            onClick = { selectedOutputCategory = null },
                                            label = { Text("الكل (${recentOutputs.size})") }
                                        )
                                        OutputCategory.entries.forEach { cat ->
                                            val count = recentOutputs.count { it.category == cat }
                                            if (count > 0) {
                                                FilterChip(
                                                    selected = selectedOutputCategory == cat,
                                                    onClick = { selectedOutputCategory = cat },
                                                    label = { Text("${cat.labelAr} ($count)") }
                                                )
                                            }
                                        }
                                    }
                                    if (filteredOutputs.isEmpty()) {
                                        EmptyStatePanel(
                                            icon = AppIcons.FolderCopy,
                                            title = "لا توجد ملفات في هذا التصنيف",
                                            message = "اختر تصنيف «الكل» لعرض جميع المخرجات."
                                        )
                                    } else {
                                        filteredOutputs.forEach { out ->
                                            val isAudio = out.category == OutputCategory.AUDIO
                                            val isPlayable = out.category == OutputCategory.VIDEO || out.category == OutputCategory.AUDIO
                                            val itemIcon = when (out.category) {
                                                OutputCategory.VIDEO -> AppIcons.PlayCircle
                                                OutputCategory.AUDIO -> AppIcons.MusicNote
                                                OutputCategory.IMAGE -> AppIcons.Image
                                                OutputCategory.DOCUMENT -> AppIcons.Description
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        if (isPlayable) {
                                                            onOpenPlayer(Uri.fromFile(out.file).toString(), out.name, isAudio)
                                                        } else if (out.category == OutputCategory.IMAGE) {
                                                            onOpenTool("photo")
                                                        } else {
                                                            onOpenTool("subtitle")
                                                        }
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = itemIcon,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = out.name,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                        Text(
                                                            text = "${out.folderName} • ${out.category.labelAr} • ${Formatters.formatBytes(out.sizeBytes)} • ${Formatters.formatRelativeArabic(out.lastModifiedMs)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (out.category != OutputCategory.DOCUMENT) {
                                                        IconButton(
                                                            onClick = { viewModel.publishOutputToGallery(out.file, out.category) }
                                                        ) {
                                                            Icon(
                                                                imageVector = AppIcons.SaveAlt,
                                                                contentDescription = "حفظ في المعرض",
                                                                tint = MaterialTheme.colorScheme.secondary,
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            runCatching {
                                                                val contentUri = FileProvider.getUriForFile(
                                                                    context,
                                                                    "${context.packageName}.fileprovider",
                                                                    out.file
                                                                )
                                                                val mime = when (out.category) {
                                                                    OutputCategory.VIDEO -> "video/*"
                                                                    OutputCategory.AUDIO -> "audio/*"
                                                                    OutputCategory.IMAGE -> "image/*"
                                                                    OutputCategory.DOCUMENT -> "text/*"
                                                                }
                                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                    type = mime
                                                                    putExtra(Intent.EXTRA_STREAM, contentUri)
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                }
                                                                context.startActivity(Intent.createChooser(shareIntent, "مشاركة ${out.name}"))
                                                            }.onFailure {
                                                                onShowMessage("تعذر مشاركة هذا الملف حالياً.")
                                                            }
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Share,
                                                            contentDescription = "مشاركة",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { viewModel.deleteOrganizedOutput(out.file) }
                                                    ) {
                                                        Icon(
                                                            imageVector = AppIcons.DeleteOutline,
                                                            contentDescription = "حذف",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (categoryFilteredOutputs.size > 6) {
                                            TextButton(
                                                onClick = { showAllOutputs = !showAllOutputs },
                                                modifier = Modifier.align(Alignment.CenterHorizontally)
                                            ) {
                                                Text(
                                                    if (showAllOutputs) "عرض أحدث 6 فقط"
                                                    else "عرض الكل (${categoryFilteredOutputs.size})"
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (videos.isEmpty()) {
                                EmptyStatePanel(
                                    icon = AppIcons.FolderCopy,
                                    title = "مساحة المخرجات جاهزة",
                                    message = "ستظهر هنا الملفات المصدرة والمحملة مرتبة تلقائياً."
                                )
                            } else {
                                videos.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPlayer(item.uriString, item.title, false) }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(AppIcons.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "${Formatters.formatBytes(item.sizeBytes)} ${if (item.durationMs > 0) "• ${Formatters.formatDurationMs(item.durationMs)}" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeCardId.TOOL_SHORTCUTS -> item(key = cardId.name) {
                        SectionCard(
                            title = "اختصارات الأدوات",
                            icon = AppIcons.AutoAwesome
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssistChip(
                                    onClick = { onOpenTool("inbox") },
                                    label = { Text("صندوق الروابط الذكي") },
                                    leadingIcon = { Icon(AppIcons.Inbox, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("batch") },
                                    label = { Text("التنزيل الجماعي") },
                                    leadingIcon = { Icon(AppIcons.Download, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("video") },
                                    label = { Text("قص الفيديو") },
                                    leadingIcon = { Icon(AppIcons.ContentCut, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("audio") },
                                    label = { Text("استوديو الصوت") },
                                    leadingIcon = { Icon(AppIcons.GraphicEq, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("photo") },
                                    label = { Text("استوديو الصور") },
                                    leadingIcon = { Icon(AppIcons.PhotoFilter, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("subtitle") },
                                    label = { Text("الترجمات") },
                                    leadingIcon = { Icon(AppIcons.Subtitles, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("ai") },
                                    label = { Text("التفكير العميق AI") },
                                    leadingIcon = { Icon(AppIcons.AutoAwesome, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { onOpenTool("projects") },
                                    label = { Text("المشروعات") },
                                    leadingIcon = { Icon(AppIcons.FolderCopy, contentDescription = null) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = Formatters.wrapLtr(value),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(16.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
