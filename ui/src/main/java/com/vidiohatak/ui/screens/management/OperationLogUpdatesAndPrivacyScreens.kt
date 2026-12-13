package com.vidiohatak.ui.screens.management

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vidiohatak.core.Formatters
import com.vidiohatak.domain.OperationResultStatus
import com.vidiohatak.domain.StatsPeriodFilter
import com.vidiohatak.media.MediaInspector
import com.vidiohatak.ui.components.EmptyStatePanel
import com.vidiohatak.ui.components.SectionCard
import com.vidiohatak.ui.screens.SubScreenHeader
import com.vidiohatak.ui.viewmodel.LibraryAndPlayerViewModel
import com.vidiohatak.ui.viewmodel.ManagementEcosystemViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhancedStatsScreen(
    managementViewModel: ManagementEcosystemViewModel,
    libraryViewModel: LibraryAndPlayerViewModel,
    mediaInspector: MediaInspector,
    onOpenOperationLog: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val enrichedMedia by libraryViewModel.enrichedMedia.collectAsStateWithLifecycle()
    val period by managementViewModel.statsPeriod.collectAsStateWithLifecycle()
    val stats by managementViewModel.statisticsSnapshot.collectAsStateWithLifecycle()
    val codecs = remember(mediaInspector) { mediaInspector.inspectHardwareCodecs() }

    LaunchedEffect(enrichedMedia) {
        managementViewModel.updateEnrichedMediaSnapshot(enrichedMedia)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SubScreenHeader(title = "لوحة الإحصاءات الفعلية", onBack = onBack) }

        item {
            SectionCard(
                title = "الفترة الزمنية",
                subtitle = "إحصاءات محلية حقيقية من قاعدة بيانات التطبيق وجهازك",
                icon = Icons.Default.Analytics
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatsPeriodFilter.entries.forEach { option ->
                        FilterChip(
                            selected = period == option,
                            onClick = { managementViewModel.setStatsPeriod(option) },
                            label = { Text(option.labelAr) },
                            modifier = Modifier.testTag("stats_period_${option.name}")
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "المكتبة والوسائط (${stats.period.labelAr})", icon = Icons.Default.Analytics) {
                Text("الفيديوهات: ${Formatters.wrapLtr(stats.videosCount.toString())}")
                Text("الملفات الصوتية: ${Formatters.wrapLtr(stats.audiosCount.toString())}")
                Text("الصور: ${Formatters.wrapLtr(stats.imagesCount.toString())}")
                Text("الترجمات المحفوظة: ${Formatters.wrapLtr(stats.subtitlesCount.toString())}")
                Text("إجمالي مدة المشاهدة: ${Formatters.formatDurationMs(stats.totalWatchDurationMs)}")
            }
        }

        item {
            SectionCard(title = "التنزيلات والمنصات", icon = Icons.Default.Analytics) {
                Text("التنزيلات الناجحة: ${Formatters.wrapLtr(stats.successfulDownloads.toString())}")
                Text("التنزيلات الفاشلة: ${Formatters.wrapLtr(stats.failedDownloads.toString())}")
                Text(
                    "متوسط سرعة التنزيل: ${
                        if (stats.averageDownloadSpeedBytesPerSec > 0L) {
                            "${Formatters.formatBytes(stats.averageDownloadSpeedBytesPerSec)}/ث"
                        } else {
                            "غير متاح بعد"
                        }
                    }"
                )
                Spacer(Modifier.height(6.dp))
                Text("أكثر المنصات استخداماً:", fontWeight = FontWeight.SemiBold)
                if (stats.topPlatforms.isEmpty()) {
                    Text(
                        "لم تُسجّل تنزيلات أو منصات مصدر في هذه الفترة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    stats.topPlatforms.forEach { entry ->
                        Text("• ${entry.platform.labelAr}: ${Formatters.wrapLtr(entry.count.toString())}")
                    }
                }
            }
        }

        item {
            SectionCard(title = "المشروعات والمعالجة والضغط", icon = Icons.Default.Analytics) {
                Text("المشروعات: ${Formatters.wrapLtr(stats.projectsCount.toString())}")
                Text("الوسائط المعالجة بنجاح: ${Formatters.wrapLtr(stats.processedVideosCount.toString())}")
                Text("المساحة الموفّرة من الضغط والتنظيف: ${Formatters.formatBytes(stats.spaceSavedByCompressionBytes)}")
            }
        }

        item {
            SectionCard(title = "مساحة الجهاز ومساحة التطبيق", icon = Icons.Default.Analytics) {
                Text("المساحة الإجمالية للجهاز: ${Formatters.formatBytes(stats.totalDeviceBytes)}")
                Text("المساحة المستخدمة: ${Formatters.formatBytes(stats.usedDeviceBytes)}")
                Text("المساحة المتاحة: ${Formatters.formatBytes(stats.freeDeviceBytes)}")
                Text("مساحة عمل فيديوهاتك (تنزيلات/تصدير/مؤقت): ${Formatters.formatBytes(stats.appWorkspaceBytes)}")
            }
        }

        item {
            SectionCard(title = "قدرات ترميز العتاد (MediaCodec)", icon = Icons.Default.Analytics) {
                Text("مفككات الفيديو: ${if (codecs.first.isEmpty()) "قياسية" else Formatters.wrapLtr(codecs.first.joinToString())}")
                Spacer(Modifier.height(4.dp))
                Text("مشغلات ترميز الفيديو: ${if (codecs.second.isEmpty()) "قياسية" else Formatters.wrapLtr(codecs.second.joinToString())}")
            }
        }

        item {
            SectionCard(title = "السجل والتقارير", icon = Icons.Default.History) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenOperationLog,
                        modifier = Modifier.testTag("open_operation_log_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("فتح سجل العمليات")
                    }
                    FilledTonalButton(onClick = managementViewModel::shareTechnicalReportViaSystem) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("مشاركة تقرير منقّى")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperationLogScreen(
    viewModel: ManagementEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val logs by viewModel.operationLogs.collectAsStateWithLifecycle()

    val saveReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportTechnicalReportToSaf(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SubScreenHeader(title = "سجل العمليات والتقرير التقني", onBack = onBack) }

        item {
            SectionCard(
                title = "تصدير تقرير تقني آمن",
                subtitle = "يُنقّى التقرير تلقائياً من المسارات الشخصية والروابط الخاصة وبيانات الخزنة قبل التصدير أو المشاركة",
                icon = Icons.Default.Description
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { saveReportLauncher.launch("vidiohatak_technical_report_${System.currentTimeMillis()}.txt") },
                        modifier = Modifier.testTag("export_tech_report_saf_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ تقرير عبر SAF")
                    }
                    FilledTonalButton(
                        onClick = viewModel::shareTechnicalReportViaSystem,
                        modifier = Modifier.testTag("share_tech_report_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("مشاركة التقرير")
                    }
                    OutlinedButton(
                        onClick = viewModel::clearOperationLogs,
                        enabled = logs.isNotEmpty()
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("مسح السجل")
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.History,
                    title = "لا توجد عمليات مسجلة بعد",
                    message = "كل تحليل رابط أو تحرير فيديو أو إنشاء بروكسي أو نسخ احتياطي يُوثّق هنا تلقائياً."
                )
            }
        } else {
            items(logs, key = { it.id }) { entry ->
                SectionCard(
                    title = "${entry.operationType.labelAr} • ${entry.fileName}",
                    subtitle = "${entry.resultStatus.labelAr} • ${Formatters.formatRelativeArabic(entry.timestampMs)}",
                    icon = if (entry.resultStatus == OperationResultStatus.SUCCESS) Icons.Default.CheckCircle else Icons.Default.BugReport
                ) {
                    if (entry.settingsSummary.isNotBlank()) {
                        Text("الإعدادات: ${entry.settingsSummary}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (entry.bytesSaved > 0L) {
                        Text("المساحة الموفرة: ${Formatters.formatBytes(entry.bytesSaved)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (entry.mediaWatchMs > 0L) {
                        Text("مدة المشاهدة المسجلة: ${Formatters.formatDurationMs(entry.mediaWatchMs)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!entry.errorMessage.isNullOrBlank()) {
                        Text(
                            "الخطأ: ${entry.errorMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdatesScreen(
    viewModel: ManagementEcosystemViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val releaseNotes = viewModel.currentReleaseNotes
    val feedUrl by viewModel.updateFeedUrl.collectAsStateWithLifecycle()
    val isChecking by viewModel.isCheckingUpdates.collectAsStateWithLifecycle()
    val checkResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SubScreenHeader(title = "التحديثات وسجل الإصدارات", onBack = onBack) }

        item {
            SectionCard(
                title = "Vidiohatak ULTRA MAX – INFINITY",
                subtitle = "الإصدار المثبت: ${Formatters.wrapLtr("${releaseNotes.versionName} (${releaseNotes.versionCode})")} • تاريخ البناء: ${Formatters.wrapLtr(releaseNotes.releaseDate)}",
                icon = Icons.Default.SystemUpdate
            ) {
                Text("المعرّف الثابت للحزمة: ${Formatters.wrapLtr(viewModel.appIdLabel)}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "التحديث فوق النسخة السابقة مدعوم مباشرة مع الحفاظ على جميع المشاريع والتنزيلات وقاعدة البيانات.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SectionCard(
                title = "فحص التحديثات اليدوي (HTTPS فقط)",
                subtitle = "يتحقق التطبيق عند طلبك فقط عبر GitHub Releases أو مسار JSON رسمي دون تثبيت صامت",
                icon = Icons.Default.SystemUpdate
            ) {
                OutlinedTextField(
                    value = feedUrl,
                    onValueChange = viewModel::setUpdateFeedUrl,
                    label = { Text("رابط GitHub Releases API أو JSON الرسمي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::checkForUpdatesNow,
                        enabled = !isChecking,
                        modifier = Modifier.testTag("check_updates_now_button")
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (isChecking) "جارٍ الفحص..." else "فحص التحديثات الآن")
                    }
                }
                checkResult?.let { result ->
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(result.statusMessageAr, fontWeight = FontWeight.Bold)
                            Text("أحدث علامة إصدار: ${Formatters.wrapLtr(result.latestTag)}", style = MaterialTheme.typography.bodySmall)
                            Text(result.releaseNotes, style = MaterialTheme.typography.bodySmall)
                            if (result.htmlUrl.startsWith("https://", ignoreCase = true)) {
                                OutlinedButton(onClick = { viewModel.openUpdateUrlInBrowser(result.htmlUrl) }) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("فتح صفحة الإصدار الرسمية")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "ما تغيّر والميزات الجديدة", icon = Icons.Default.CheckCircle) {
                Text("التغييرات الهندسية:", fontWeight = FontWeight.SemiBold)
                releaseNotes.changes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(8.dp))
                Text("الميزات الجديدة:", fontWeight = FontWeight.SemiBold)
                releaseNotes.newFeatures.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }

        item {
            SectionCard(title = "الإصلاحات والمشكلات المعروفة", icon = Icons.Default.BugReport) {
                Text("الإصلاحات:", fontWeight = FontWeight.SemiBold)
                releaseNotes.bugFixes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(8.dp))
                Text("ملاحظات وقيود معروفة:", fontWeight = FontWeight.SemiBold)
                releaseNotes.knownIssues.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(
    onOpenOperationLog: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SubScreenHeader(title = "الخصوصية والأمان وسياسة البيانات", onBack = onBack) }

        item {
            SectionCard(
                title = "1. البيانات التي تبقى محلياً على جهازك",
                icon = Icons.Default.Security
            ) {
                Text("• قاعدة بيانات Room: التنزيلات، سجل الروابط، صندوق الروابط الذكي، المشروعات وإصداراتها، الترجمات والتفريغ، الوسوم، سجل العمليات، والنسخ الاحتياطي.")
                Text("• الخزنة الخاصة (Private Vault): مشفرة محلياً بمفاتيح Android Keystore AES-256-GCM ومحمية برمز PIN وبصمة النظام دون إرسال أي ملفات خارجياً.")
                Text("• تعديلات المونتاج والصور والصوت: تُحفظ في مخرجات مستقلة ولا تُعدّل ملفات المستخدم الأصلية مطلقاً.")
            }
        }

        item {
            SectionCard(
                title = "2. التعامل مع الحافظة (Clipboard)",
                icon = Icons.Default.PrivacyTip
            ) {
                Text("• الوضع الافتراضي هو الكشف مع طلب التأكيد داخل الواجهة فقط عند فتح التطبيق أو العودة إليه، دون أي خدمة مراقبة خفية في الخلفية.")
                Text("• يمكنك تعطيل فحص الحافظة بالكامل من إعدادات التطبيق في أي وقت.")
            }
        }

        item {
            SectionCard(
                title = "3. البيانات التي تغادر الجهاز فقط بموافقتك الصريحة",
                icon = Icons.Default.PrivacyTip
            ) {
                Text("• المساعد الذكي وخدمات Gemini (Firebase AI Logic): لا تُرسل نصوص أو لقطات أو مقاطع صوت إلا عندما تضغط صراحة على زر التشغيل وتوافق على الإرسال السحابي.")
                Text("• روابط التنزيل ومصادر التحديث اليدوي: يتم الاتصال فقط بالعنوان الذي تدخله أو تختاره عبر شبكة النظام.")
                Text("• النقل عبر الشبكة المحلية (LAN): يعمل فقط أثناء فتح الجلسة يدوياً ويتطلب موافقتك على الأجهزة المتصلة.")
            }
        }

        item {
            SectionCard(
                title = "4. الصلاحيات وأسبابها",
                icon = Icons.Default.Security
            ) {
                Text("• لا يطلب التطبيق أي صلاحية وصول شامل للتخزين؛ اختيار الملفات يتم عبر منتقي النظام SAF وAndroid Photo Picker.")
                Text("• الكاميرا (CAMERA) والميكروفون (RECORD_AUDIO): فقط عند استخدام التصوير أو التعليق الصوتي أو مسجل الشاشة.")
                Text("• الإشعارات (POST_NOTIFICATIONS) والخدمة الأمامية: لتقدم التنزيلات وتسجيل الشاشة بشكل مرئي ومصرّح به.")
            }
        }

        item {
            SectionCard(
                title = "5. تقارير منقّاة وعدم التتبع",
                icon = Icons.Default.Description
            ) {
                Text("• لا يحتوي التطبيق على أي حزم إعلانات أو تتبع سلوكي أو تحليلات خارجية.")
                Text("• عند تصدير تقرير تقني من سجل العمليات، تُحجب تلقائياً المسارات المحلية والروابط وأي أسماء ملفات خزنة.")
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onOpenOperationLog) {
                    Text("مراجعة سجل العمليات والتقرير المنقّى")
                }
            }
        }
    }
}
