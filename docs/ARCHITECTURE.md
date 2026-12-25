# بنية المشروع ودليل الصيانة والتحديث

تُقسَّم منظومة فيديوهاتك إلى `24` وحدة Gradle بحيث تبقى كل طبقة مستقلة وسهلة التعديل والاختبار:

## خريطة الوحدات

| الطبقة | الوحدات | المسؤولية |
| --- | --- | --- |
| الأساس | `:core`, `:domain` | الأدوات المشتركة (`AppResult`, `AppLogger`, `Formatters`, `HashUtils`)، والنماذج وواجهات المستودعات. |
| البيانات والأمان | `:data`, `:storage`, `:security`, `:backup`, `:platform` | Room (`Entities`/`Daos`/`Repositories`)، `DataStore`، مساحة التخزين، التشفير والخزينة الخاصة، النسخ الاحتياطي، وتكامل Android. |
| الشبكة والتنزيل | `:network`, `:linkresolver`, `:downloader`, `:notifications`, `:automation` | عميل `OkHttp`، خادم LAN، تحليل الروابط، محرك التنزيل و`DownloadWorker`، الإشعارات، والأتمتة. |
| الوسائط والاستوديوهات | `:media`, `:player`, `:videoeditor`, `:audioeditor`, `:photostudio`, `:subtitle`, `:camera`, `:ai` | الفهرسة والبحث، المشغلات (ExoPlayer/Media3)، تحرير الفيديو والصوت والصور، الترجمات، الكاميرا وتسجيل الشاشة، وFirebase AI Logic. |
| الإدارة والتنسيق | `:projects`, `:settings` | إدارة المشاريع والإصدارات وسجل العمليات، وإعدادات التطبيق. |
| الواجهة والتطبيق | `:ui`, `:app` | شاشات Jetpack Compose وViewModels، ونقطة الدخول والتجميع (`AppContainer`). |

## دليل التحديث الآمن

1. **إصدارات المكتبات**: تُدار مركزياً في `gradle/libs.versions.toml` فقط.
2. **المصفوفة المترابطة (`AGP` / `Kotlin` / `KSP` / `Gradle`)**:
   - تُحدَّث معاً كمجموعة متوافقة فقط، ويتولى `.github/dependabot.yml` تجاهلها تلقائياً لمنع التعارضات.
   - الإجراءات في `.github/workflows/build-apk.yml` تُحدَّث أسبوعياً عبر Dependabot مع الحفاظ على `Node.js 24`.
3. **إضافة ميزة أو تقسيم ملف**:
   - اتبع سقف `500` سطر والهدف `400` سطر الموثّقين في `AGENTS.md`.
   - استخرج أي منطق يتكرر أكثر من مرتين إلى `:core` أو طبقة مشتركة.
   - قسّم الملفات الكبيرة ضمن نفس الحزمة أو خلف واجهة موحّدة (Facade) دون تغيير `testTag` أو معرّفات الموارد أو الواجهات العامة.
4. **التحقق قبل الدمج**:
   - شغّل `./gradlew :app:testDebugUnitTest :app:assembleDebug` مع إبقاء الكاش التزايدي لـ Gradle (تجنب `clean` إلا للضرورة).
   - سجّل سطراً مؤرّخاً موجزاً في `CHANGELOG.md`.
