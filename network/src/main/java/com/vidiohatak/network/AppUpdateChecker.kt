package com.vidiohatak.network

import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.AppReleaseNotes
import com.vidiohatak.domain.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class AppUpdateChecker(
    private val okHttpClient: OkHttpClient
) {
    suspend fun checkForUpdates(
        officialFeedUrl: String,
        currentVersionName: String
    ): AppResult<UpdateCheckResult> = withContext(Dispatchers.IO) {
        val cleanUrl = officialFeedUrl.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext AppResult.Error("مصدر فحص التحديثات يجب أن يستخدم اتصالاً آمناً HTTPS فقط.")
        }

        val request = Request.Builder()
            .url(cleanUrl)
            .header("Accept", "application/vnd.github+json, application/json")
            .header("User-Agent", "Vidiohatak-UpdateChecker/1.0")
            .get()
            .build()

        runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error("تعذر الاتصال بمصدر التحديثات (HTTP ${response.code}).")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext AppResult.Error("استجابة فارغة من مصدر التحديثات.")
                }
                val parsed = parseReleaseJson(cleanUrl, body, currentVersionName)
                AppResult.Success(parsed)
            }
        }.getOrElse { err ->
            AppResult.Error("فشل فحص التحديثات: ${err.localizedMessage ?: "خطأ في الشبكة"}", err)
        }
    }

    companion object {
        const val DEFAULT_GITHUB_RELEASES_API =
            "https://api.github.com/repos/alra7ma/Video/releases/latest"

        fun currentReleaseNotes(versionCode: Int, versionName: String): AppReleaseNotes {
            return AppReleaseNotes(
                versionCode = versionCode,
                versionName = versionName,
                releaseDate = "2026-12-12",
                changes = listOf(
                    "تكامل جميع وحدات التحليل والتنزيل والتحرير والذكاء الاصطناعي والإدارة في تطبيق واحد.",
                    "ترقية قاعدة بيانات Room إلى الإصدار 5 مع ترحيلات غير مدمّرة لجداول الترجمات والتفريغ والوسوم وسجل العمليات.",
                    "إضافة التحرير عبر نسخ Proxy الخفيفة للفيديوهات عالية الدقة مع التصدير بالجودة الأصلية."
                ),
                bugFixes = listOf(
                    "منع قفل الخزنة الخاصة أثناء فتح منتقي الملفات أو نافذة البصمة.",
                    "إغلاق تعارضات حدود أشرطة التمرير غير المنتهية ومهلات السوكيت في النقل المحلي.",
                    "حماية عمليات التصدير وإلغاء المهام عند انخفاض المساحة أو الذاكرة."
                ),
                newFeatures = listOf(
                    "لوحة إحصاءات محلية حقيقية بفترات يومية وأسبوعية وشهرية.",
                    "سجل عمليات متكامل مع تصدير تقرير تقني منقّى دون معلومات حساسة.",
                    "شاشة التحقق اليدوي من التحديثات مع عرض التغييرات والمشكلات المعروفة."
                ),
                knownIssues = listOf(
                    "نماذج ONNX الاختيارية لعزل الصوت أو الرؤية تتطلب تنزيلاً إضافياً عند الطلب.",
                    "التنزيل المباشر مقصور على المصادر المصرّح بها تقنياً؛ روابط المنصات المحمية تُفتح رسمياً."
                )
            )
        }

        fun parseReleaseJson(
            sourceUrl: String,
            rawJson: String,
            currentVersionName: String
        ): UpdateCheckResult {
            val json = JSONObject(rawJson)
            val tag = json.optString("tag_name")
                .ifBlank { json.optString("latestTag") }
                .ifBlank { json.optString("versionName") }
                .trim()
            val name = json.optString("name")
                .ifBlank { json.optString("latestName") }
                .ifBlank { tag }
            val notes = json.optString("body")
                .ifBlank { json.optString("releaseNotes") }
                .ifBlank { "لا توجد ملاحظات إضافية." }
            val htmlUrl = json.optString("html_url")
                .ifBlank { json.optString("downloadUrl") }
                .takeIf { it.startsWith("https://", ignoreCase = true) }
                ?: sourceUrl

            val updateAvailable = tag.isNotBlank() && compareVersions(tag, currentVersionName) > 0
            val statusMsg = when {
                tag.isBlank() -> "لم يُعثر على رقم إصدار واضح في الاستجابة."
                updateAvailable -> "يتوفر إصدار أحدث ($tag). يمكنك المراجعة والتثبيت يدوياً (لا يوجد تثبيت صامت)."
                else -> "أنت تستخدم أحدث إصدار متاح ($currentVersionName)."
            }

            return UpdateCheckResult(
                sourceUrl = sourceUrl,
                checkedAtMs = System.currentTimeMillis(),
                latestTag = tag.ifBlank { currentVersionName },
                latestName = name.ifBlank { currentVersionName },
                releaseNotes = notes,
                htmlUrl = htmlUrl,
                isUpdateAvailable = updateAvailable,
                statusMessageAr = statusMsg
            )
        }

        fun compareVersions(candidateTag: String, currentVersion: String): Int {
            val a = candidateTag.trimStart('v', 'V').split('.', '-', '_').mapNotNull { it.toIntOrNull() }
            val b = currentVersion.trimStart('v', 'V').split('.', '-', '_').mapNotNull { it.toIntOrNull() }
            val len = maxOf(a.size, b.size)
            for (i in 0 until len) {
                val va = a.getOrElse(i) { 0 }
                val vb = b.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
