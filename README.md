# فيديوهاتك (Vidiohatak)

تطبيق Android مبني بـ Kotlin وJetpack Compose ومقسّم إلى وحدات Gradle متخصصة.

- القواعد الدائمة: [AGENTS.md](AGENTS.md)
- خريطة الوحدات ودليل التحديث: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- سجل التغييرات: [CHANGELOG.md](CHANGELOG.md)

## آلية توقيع ملفات APK في GitHub Actions

يتم الحفاظ على مفتاح التوقيع ثابتاً لضمان تثبيت التحديثات فوق الإصدارات السابقة مباشرةً دون حذف أو فقدان للبيانات.

- **الهوية**: `applicationId` هو `com.aistudio.vidiohatak.vkmxra` و`namespace` هو `com.example`، ويزداد `versionCode` تصاعدياً في كل بناء CI.
- **إعداد `debugConfig`**: يشير إلى `${rootDir}/debug.keystore` (`android` / `androiddebugkey`).

### ترتيب تحديد `debug.keystore` في `.github/workflows/build-apk.yml`

1. فك تشفير السر `DEBUG_KEYSTORE_BASE64` (مع `tr -d '[:space:]'`).
2. فك تشفير `debug.keystore.base64` في جذر المستودع إن وُجد.
3. استعادة `.ci-cache/debug.keystore` عبر `actions/cache/restore@v5` بمفتاح `vidiohatak-debug-keystore-v1`.
4. توليد مفتاح `PKCS12` (`RSA 2048`، `10000` يوم، `CN=Android Debug,O=Android,C=US`) مرة واحدة وحفظه عبر `actions/cache/save@v5` عند `save_cache == 'true'`.

### تجديد الكاش والقيود

- تُفحص صلاحية المفتاح عبر `keytool -list >/dev/null` منفصلاً عن طباعة البصمة العامة `SHA256`.
- مهمة `keep-keystore-cache` المجدولة (`0 3 */5 * *`) تجدد الكاش قبل انتهاء 7 أيام، ومهمة البناء محروسة بـ `if: github.event_name != 'schedule'` دون استخدام `continue-on-error`.
- قد يُحذف الكاش إذا توقفت الجدولة بعد 60 يوماً بلا نشاط أو عند امتلاء سعة `10 GB`؛ لذا يبقى تعيين السر `DEBUG_KEYSTORE_BASE64` هو الضمان الدائم.
- عند اختلاف توقيع نسخة قديمة مثبّتة، تُؤخذ نسخة احتياطية وتُحذف النسخة القديمة مرة واحدة قبل تثبيت النسخة الجديدة، ويُفضَّل التحديث ضمن نفس المسار (`Release -> Release` أو `Debug -> Debug`).
