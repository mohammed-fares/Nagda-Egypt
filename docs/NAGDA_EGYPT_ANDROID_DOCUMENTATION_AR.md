# توثيق تطبيق Android متعدد الأدوار — نجدة مصر
# Nagda Egypt — Android Architecture Documentation

## 1. الحقيقة المعمارية: تطبيق واحد متعدد الأدوار (وليس 3 تطبيقات منفصلة)

بعد فحص `app/build.gradle.kts` و`MainActivity.kt` و`AndroidManifest.xml`:

| المعيار | الحالة الفعلية المؤكدة |
|---|---|
| عدد مشاريع / وحدات Gradle | وحدة واحدة فقط (`:app`) |
| `applicationId` | `com.aistudio.nagdaegypt.kqrzm` |
| `productFlavors` | **لا توجد** |
| عدد APKs / AABs الناتجة | حزمة واحدة فقط تضم جميع الأوضاع |
| آلية الفصل بين الأدوار | Enum `AppEdition` في `Models.kt` + دالة `tabsForEdition()` في `MainActivity.kt:110-131` |
| صلاحية الدور الحقيقية | محكومة بالخادم عبر Firebase Custom Claims (`assignUserRole`) وقواعد `firestore.rules` |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `37` / `37` |
| لغة البرمجة والواجهة | Kotlin `2.4.21` + Jetpack Compose BOM `2026.06.01` + Material 3 |
| AGP | `9.1.1` (JDK 11 source/target compatibility) |
| Firebase BoM | `35.1.0` (`ai`, `firestore`, `auth`, `messaging`, `functions`, `appcheck`) |

### جدول التبويبات حسب الوضع (`tabsForEdition` في `MainActivity.kt`)

| الوضع (`AppEdition`) | التبويب 1 | التبويب 2 | التبويب 3 | الشاشة الرئيسية |
|---|---|---|---|---|
| `CUSTOMER` | الاستغاثة (`sos`) | المحادثات (`chat`) | ملفي وسياراتي (`garage`) | `CustomerSosScreen.kt` (1,643 سطرًا) |
| `TECHNICIAN` | الطلبات (`tech`) | المحادثات (`chat`) | الملف الشخصي (`garage`) | `TechnicianProScreen.kt` (1,162 سطرًا) |
| `MERCHANT` | الطلبات (`merchant`) | المحادثات (`chat`) | ملف المتجر (`garage`) | `MerchantPosScreen.kt` (533 سطرًا) |
| `ADMIN` | العمليات (`ops`) | المحادثات (`chat`) | الملف الشخصي (`garage`) | `ControlPanelScreen.kt` (1,211 سطرًا) |

> **ملاحظة:** التبديل بين الأوضاع داخل التطبيق لا يمنح صلاحيات سحابية؛ يُتحقق من `verifiedIsAdmin` عبر `ID Token Custom Claims` (`ADMIN`/`SUPER_ADMIN`) عند فتح لوحة التحكم، بينما تخضع جميع الكتابات الحساسة لـ `firestore.rules` وCloud Functions.

---

## 2. المصادقة وبدء التشغيل (`app/src/main/java/com/example/auth/`)
- `OnboardingFlow.kt` (75 سطرًا) + `RoleSelectionScreen.kt` (244 سطرًا) + `PermissionsScreen.kt` (328 سطرًا) + `AuthScreen.kt` (399 سطرًا) + `AuthOtpScreen.kt` (1,061 سطرًا) + `AuthHelper.kt` (228 سطرًا).
- **طرق الدخول الحقيقية:**
  - **Google Sign-In:** فعلي عبر Jetpack `CredentialManager` (`GoogleIdTokenCredential`).
  - **Apple / Facebook:** معرّفان كخيارين في `SocialAuthProvider` و`AuthOtpScreen.kt` عبر `AuthHelper.kt`.
  - **WhatsApp / SMS OTP:** تعمل الشاشة بوضع **معاينة محلية فقط** (موضح نصيًا في `AuthOtpScreen.kt:829`: `"وضع المعاينة المحلية (يتطلب تفعيل مزوّد SMS/WhatsApp للإرسال الحقيقي)"`).
  - **وضع الضيف (Guest Mode):** يوجَّه نحو `LocalGuestRepository.kt` (610 أسطر) محليًا.
- **طرق محظورة/غير موجودة (مفحوصة بـ CI):** لا يوجد `signInAnonymously` ولا `signInWithEmailAndPassword`.

---

## 3. الخدمات والأدوات الأساسية (`app/src/main/java/com/example/core/`)
- `AppCheckHelper.kt` — تهيئة App Check (reCAPTCHA / Debug) قبل أي استدعاء Firebase.
- `NagdaMessagingService.kt` (284 سطرًا) — 4 قنوات إشعارات (`nagda_sos_urgent`, `nagda_orders`, `nagda_wallet`, `nagda_chat`)، حجب أرقام OTP عبر `sanitizePushText`، وقائمة بيضاء لـ 4 أوامر أجهزة آمنة فقط (`SYNC_DATA`, `REFRESH_CONFIG`, `SHOW_MAINTENANCE`, `PING_STATUS`).
- `LocationHelper.kt` (126 سطرًا) — يستخدم `android.location.LocationManager` (وليس `play-services-location` المعطَّل في `build.gradle.kts`) وروابط Deep Link لفتح Google Maps خارجيًا.
- `ObdBluetoothHelper.kt` (200 سطر) — اتصال Bluetooth SPP لقارئ أعطال OBD2 (يتطلب `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`).
- `AntiFraudUtils.kt` (157 سطرًا) — إخفاء أرقام الهواتف والروابط الخارجية داخل المحادثات مع الإبقاء على روابط الخرائط الموثوقة.
- `BilingualInput.kt` (94 سطرًا) — دعم الإدخال بالعربية والإنجليزية وتطبيع الأرقام العربية/الفارسية.
- `CarStickerExporter.kt` (318 سطرًا) + `QrCodeUtils.kt` (134 سطرًا) — توليد ومشاركة استيكر الزجاج الأمامي بصيغة PNG/PDF بخط **Cairo Variable** الحقيقي.
- `InvoicePrintHelper.kt` (236 سطرًا) — طباعة فواتير ضريبية/كاشير عبر Android `PrintManager` + `WebView` محلي مضمّن به خط Cairo (`file:///android_asset/fonts/cairo-variable.ttf`).
- `ContactsInviteHelper.kt`, `DiagnosisToolkit.kt`, `FirestoreErrorHandler.kt`, `StickerAlertNotifier.kt`.

---

## 4. طبقة البيانات والذكاء الاصطناعي (`app/src/main/java/com/example/data/`)
- `NagdaDataSource.kt` — واجهة المستودع الموحدة.
- `NagdaRepository.kt` (1,122 سطرًا) — تنفيذ Firestore الفعلي + استدعاءات `NagdaFunctionsClient.kt` (187 سطرًا، يشمل 9 دوال Callable: `createSosTicket`, `transitionSosTicket`, `verifyArrivalAndReleaseDeposit`, `sendTicketMessage`, `submitKycSubmission`, `issueInvoice`, `reservePhoneIdentity`, `updateTechnicianAvailability`, `createMerchantOrderAtomic`).
- `LocalGuestRepository.kt` (610 أسطر) — تنفيذ محلي لوضع الضيف.
- `AiService.kt` (421 سطرًا) — **ذكاء اصطناعي سحابي فعلي** عبر Firebase AI Logic:
  - النموذج الأساسي: **`gemini-4-hydrogen`** (`ThinkingLevel.LOW`)
  - النموذج الاحتياطي عند نفاد الوقت: **`gemini-3.5-flash-lite`** (`ThinkingLevel.MINIMAL`)
  - المهام المدعومة: تشخيص الأعطال، مسودات التسويق، تحسين الحملات، استيراد الكتالوج، والرد الذكي للتاجر.
- مخازن محلية مساعدة: `AiCatalogStore.kt`, `AppConfigStore.kt`, `ExtendedProfileStore.kt`, `VehiclePrivacyStore.kt`.
- **اعتماديات معطّلة (معلّق عليها) في `app/build.gradle.kts`:** `accompanist-permissions`, `androidx-datastore-preferences`, `play-services-location`.

---

## 5. الخطوط والتصميم المتكيف والأيقونة
- **الخط الموحد:** `Cairo[slnt,wght].ttf` (`599,548` بايت، عربي+لاتيني، أوزان `200..900`) في `res/font/cairo.ttf` و`assets/fonts/cairo-variable.ttf` + `res/font-v26/cairo_family.xml` + `Type.kt` (`FontVariation.Settings` لـ API 26+).
- **الأيقونة المتكيفة:** وضع فاتح ← **أيقونة سوداء** (`#0B0C10`) بقوس أبيض وصليب أحمر؛ وضع داكن (`-night`) ← **أيقونة بيضاء** (`#FFFFFF`) بقوس أسود وصليب أحمر؛ طبقة `<monochrome>` شفافة لـ Android 13+.
- **الشعار داخل التطبيق:** `NagdaLogo.kt` مرسوم بـ Compose `Canvas` ويتكيف تلقائيًا مع سطوع خلفية الشاشة.
- **الاستجابة للأحجام الكبيرة:** `MainActivity.kt:459` يحوّل `NavigationBar` إلى `NavigationRail` عند عرض `>= 840.dp`.
- **Deep Link:** يفتح `https://admin.nagda-egypt.com/dashboard` مباشرة في وضع `AppEdition.ADMIN` (`AndroidManifest.xml:78-88`).
- **الأذونات في `AndroidManifest.xml`:** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `CAMERA`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `VIBRATE`, `POST_NOTIFICATIONS`, `READ_CONTACTS`, و`BLUETOOTH`/`BLUETOOTH_ADMIN`/`BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`. *(ملاحظة Play Policy: لا توجد أذونات تخزين واسعة `READ_MEDIA_*`.)*
