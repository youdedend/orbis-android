# Orbis for Android

[English](#english) · [العربية](#العربية)

---

## English

An Android app for phones and tablets to inspect and extract **PlayStation 4 PKG / FPKG** files, install full-file updates, and export merged games — powered directly by the native **Rust** libraries from [Antti/orbis](https://github.com/Antti/orbis) with an **Apple iOS / iPadOS-inspired Jetpack Compose** interface.

### Features

- **Adaptive Phone & Tablet UI (iOS / iPadOS-inspired):**
  - **Phones:** Clean large-title header, inset-grouped cards, squircle icons, segmented controls, and a crisp bottom tab bar.
  - **Tablets & Landscape:** Full-height iPadOS-style sidebar with two-pane split layouts and balanced max-width containers.
- **Full English & Arabic Support (LTR & RTL):** Built-in language switcher (`Auto`, `English`, `العربية`) and true OLED Dark / Grouped Light themes.
- **Inspect PKG & FPKG Packages:**
  - Displays game artwork (`icon0.png`) and `PARAM.SFO` metadata (Title, `Title ID`, `Content ID`, App Version, Region, Required Firmware, Size).
  - Supports unlocking encrypted metadata with a 32-character ASCII passcode.
- **Full & Selective Extraction:**
  - Full package extraction with **Resume** support for interrupted extractions.
  - **Browse Contents** to search and extract individual files or folders.
- **Integrity Verification:**
  - Full verification of PKG digests and PFS MACs, or quick metadata-only verification.
- **Game Folder & Update Management:**
  - Inspect extracted base game folders and install full-file updates in **Separate (`-UPDATE`)** or **Merge into Base** mode.
  - Roll back updates, restore the original base game, or recover an interrupted merge.
  - Export a single merged game folder and verify it with **SHA-256**.
- **High Performance & Background Reliability:**
  - Native Rust engine (`arm64-v8a` & `x86_64`) with hardware-accelerated **ARMv8 AES & SHA-256**.
  - Runs long operations in a **Foreground Service** with live progress notifications, `WakeLock`, and instant cancellation.
  - Built-in fast local file and folder browser.

### Download

Download the latest ready-to-install **APK** directly from **[Releases](https://github.com/youdedend/orbis-android/releases)** (or from the **Actions** tab).

> **Note:** Requires Android 8.0+ (64-bit: `arm64-v8a` or `x86_64`) and **All Files Access** permission so Orbis can memory-map large PS4 PKG files (> 4 GB).

### Build from Source

#### Prerequisites
- Rust toolchain (`aarch64-linux-android`, `x86_64-linux-android`) + [`cargo-ndk`](https://github.com/bbqsrc/cargo-ndk)
- Android SDK (API 35) & Android NDK r27c
- JDK 17+ (or JDK 21)

#### Steps

```bash
# 1. Build the native Rust JNI library (liborbis_android.so)
cargo ndk -t arm64-v8a -t x86_64 -o android/app/src/main/jniLibs build -p orbis-android-jni --release

# 2. Build the Android Release APK
cd android
./gradlew assembleRelease
```

The generated APK will be located at:
`android/app/build/outputs/apk/release/app-release.apk`

### Credits & License

- Core Rust libraries (`orbis-pkg`, `orbis-pfs`, `orbis-integrity`, `orbis-cli`) are adapted for Android from **[Antti/orbis](https://github.com/Antti/orbis)** (maintained by Andrii Dmytrenko, originally created by [videobitva/orbis](https://github.com/videobitva/orbis)).
- Dual-licensed under **[MIT](LICENSE-MIT)** or **[Apache 2.0](LICENSE-APACHE)**.

---

## العربية

تطبيق أندرويد للهواتف والأجهزة اللوحية (Tablets) لفحص واستخراج ملفات **PlayStation 4 PKG / FPKG**، وتثبيت التحديثات، وتصدير الألعاب المدمجة — مبني مباشرة على مكتبات **Rust** الأصلية من مشروع [Antti/orbis](https://github.com/Antti/orbis) مع واجهة **Jetpack Compose** مستوحاة من تصميم **Apple (iOS / iPadOS)**.

### المميزات

- **واجهة متكيفة للهاتف والجهاز اللوحي (بأسلوب iOS / iPadOS):**
  - **على الهاتف:** عناوين كبيرة، بطاقات مجمّعة، أيقونات Squircle ملونة، عناصر `Segmented Control`، وشريط تنقل سفلي أنيق.
  - **على الجهاز اللوحي والوضع الأفقي:** شريط جانبي كامل الارتفاع بأسلوب iPadOS وعرض من عمودين (Two-Pane) بنِسَب متوازنة.
- **دعم كامل للغة العربية والإنجليزية (RTL & LTR):** مع مبدّل لغة داخل التطبيق (`تلقائي`، `العربية`، `English`) ووضع OLED داكن وفاتح.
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

### التحميل

يمكنك تحميل ملف التثبيت **APK** الجاهز مباشرة من صفحة **[Releases](https://github.com/youdedend/orbis-android/releases)** أو من تبويب **Actions** في هذا المستودع.

> **ملاحظة:** يتطلب التطبيق Android 8.0+ (معمارية 64-bit: `arm64-v8a` أو `x86_64`) ومنح صلاحية **الوصول لجميع الملفات (All Files Access)** ليتمكن من قراءة ملفات PKG الضخمة (> 4 GB) عبر `mmap`.

### البناء من المصدر

#### المتطلبات
- Rust toolchain (`aarch64-linux-android`, `x86_64-linux-android`) + [`cargo-ndk`](https://github.com/bbqsrc/cargo-ndk)
- Android SDK (API 35) & Android NDK r27c
- JDK 17+ (أو JDK 21)

#### الخطوات

```bash
# 1. بناء مكتبة Rust JNI (liborbis_android.so)
cargo ndk -t arm64-v8a -t x86_64 -o android/app/src/main/jniLibs build -p orbis-android-jni --release

# 2. بناء ملف Android APK
cd android
./gradlew assembleRelease
```

سيتم إنشاء الـ APK في:
`android/app/build/outputs/apk/release/app-release.apk`

### الحقوق والترخيص

- المكتبات الأساسية (`orbis-pkg`، `orbis-pfs`، `orbis-integrity`، `orbis-cli`) مأخوذة ومعدلة لدعم أندرويد من مشروع **[Antti/orbis](https://github.com/Antti/orbis)** (بواسطة Andrii Dmytrenko، والأصل من [videobitva/orbis](https://github.com/videobitva/orbis)).
- مرخّص بموجب **[MIT](LICENSE-MIT)** أو **[Apache 2.0](LICENSE-APACHE)**.
