# سجل التغييرات

- **CI/CD & Signing**:
  - تهيئة `.github/workflows/build-apk.yml` بترتيب حتمي لاسترجاع/توليد `debug.keystore` وتخزينه في `.ci-cache/debug.keystore` بمفتاح `vidiohatak-debug-keystore-v1` باستخدام `actions/cache/restore@v5` و`actions/cache/save@v5`.
  - إضافة الجدولة `0 3 */5 * *` ومهمة `keep-keystore-cache` المستقلة لتجديد صلاحية كاش مفاتيح التوقيع، مع حراسة مهمة البناء بـ `if: github.event_name != 'schedule'`.
  - فصل فحص `keytool -list` الصارم عن طباعة `SHA256`.
  - إزالة جميع استخدامات `continue-on-error` من سير العمل.
  - التحقق من توافق JDK 21 وGradle Wrapper 9.3.1 وAGP 9.1.1 وKotlin 2.4.21 وKSP 2.3.14 دون تكرار تعريف KSP.
- 2026-12-24: إنشاء `AGENTS.md` و`CHANGELOG.md`، وتقليص `README.md`، واستخراج `HashUtils` المشترك لحساب `SHA-256`، وتأمين `onForegroundReady` في `ScreenRecordForegroundService`، وتقسيم `Models.kt` و`EntitiesAndDaos.kt` و`RoomRepositories.kt` إلى ملفات أصغر من `500` سطر دون تغيير السلوك.
