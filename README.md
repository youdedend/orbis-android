# Orbis for Android

تطبيق أندرويد للهواتف والأجهزة اللوحية (Tablets) لفحص واستخراج ملفات **PlayStation 4 PKG / FPKG**، وتثبيت التحديثات، وتصدير الألعاب المدمجة — مبني مباشرة على مكتبات **Rust** الأصلية من مشروع [Antti/orbis](https://github.com/Antti/orbis) مع واجهة **Jetpack Compose Material 3**.

---

## المميزات (Features)

- **واجهة متكيفة للهاتف والجهاز اللوحي (Phone & Tablet Adaptive UI):**
  - على الهاتف: شريط تنقل سفلي أنيق وتصميم عمودي سلس.
  - على الجهاز اللوحي والوضع الأفقي: `NavigationRail` جانبي وعرض من عمودين (Two-pane) لسهولة العمل.
- **دعم كامل للغة العربية والإنجليزية (RTL & LTR):** مع إمكانية التبديل داخل التطبيق، ودعم الوضع الداكن والفاتح.
- **فحص حزم PKG و FPKG:**
  - عرض غلاف اللعبة (`icon0.png`) وبيانات `PARAM.SFO` (الاسم، `Title ID`، `Content ID`، الإصدار، المنطقة، النظام المطلوب، الحجم).
  - دعم فك التشفير برمز Passcode (32 حرفاً).
- **استخراج كامل أو انتقائي:**
  - استخراج كامل مع دعم **الاستئناف (Resume)** عند التوقف.
  - **تصفح المحتويات (Browse Contents)** للبحث وتحديد ملفات أو مجلدات معينة فقط.
- **فحص السلامة (Integrity Verification):**
  - التحقق الكامل من بصمات PKG و PFS MACs أو التحقق السريع من البيانات فقط.
- **إدارة مجلدات الألعاب والتحديثات (Game Folder & Updates):**
  - فحص مجلد لعبة مستخرجة وتثبيت تحديثات كاملة (`Separate -UPDATE` أو `Merge into Base`).
  - التراجع عن التحديثات (`Rollback`) واستعادة النسخة الأصلية أو إصلاح دمج متوقف.
  - تصدير نسخة مدمجة واحدة والتحقق منها عبر `SHA-256`.
- **أداء عالٍ وعمل موثوق في الخلفية:**
  - محرك Rust أصلي (`arm64-v8a` و `x86_64`) مع تسريع عتادي لـ **ARMv8 AES & SHA-256**.
  - خدمة أمامية (`Foreground Service`) مع إشعار تقدم وزر إلغاء حتى لا يوقف أندرويد استخراج الملفات الضخمة.
  - متصفح ملفات ومجلدات مدمج داخل التطبيق.

---

## التحميل (Download)

يمكنك تحميل ملف التثبيت **APK** الجاهز مباشرة من صفحة **[Releases](https://github.com/youdedend/orbis-android/releases)** أو من تبويب **Actions** في هذا المستودع.

> **ملاحظة:** يتطلب التطبيق Android 8.0+ (معمارية 64-bit: `arm64-v8a` أو `x86_64`) ومنح صلاحية **الوصول لجميع الملفات (All Files Access)** ليتمكن من قراءة ملفات PKG الضخمة (> 4 GB) عبر `mmap`.

---

## البناء من المصدر (Build from Source)

### المتطلبات
- Rust toolchain (`aarch64-linux-android`, `x86_64-linux-android`) + [`cargo-ndk`](https://github.com/bbqsrc/cargo-ndk)
- Android SDK (API 35) & Android NDK r27c
- JDK 17+ (أو JDK 21)

### الخطوات

```bash
# 1. بناء مكتبة Rust JNI (liborbis_android.so)
cargo ndk -t arm64-v8a -t x86_64 -o android/app/src/main/jniLibs build -p orbis-android-jni --release

# 2. بناء ملف Android APK
cd android
./gradlew assembleRelease
```

سيتم إنشاء الـ APK في:
`android/app/build/outputs/apk/release/app-release.apk`

---

## الحقوق والترخيص (Credits & License)

- المكتبات الأساسية (`orbis-pkg`، `orbis-pfs`، `orbis-integrity`، `orbis-cli`) مأخوذة ومعدلة لدعم أندرويد من مشروع **[Antti/orbis](https://github.com/Antti/orbis)** (بواسطة Andrii Dmytrenko، والأصل من [videobitva/orbis](https://github.com/videobitva/orbis)).
- المرخّص بموجب **[MIT](LICENSE-MIT)** أو **[Apache 2.0](LICENSE-APACHE)**.
