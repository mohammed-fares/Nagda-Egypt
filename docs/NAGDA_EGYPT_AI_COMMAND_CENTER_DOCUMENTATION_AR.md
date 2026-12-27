# توثيق مركز القيادة والذكاء الاصطناعي — نجدة مصر
# Nagda Egypt — AI & Command Center Documentation

## 1. التمييز الصريح: الذكاء الاصطناعي الحقيقي مقابل محركات القواعد الثابتة

| المكوّن | الملف | التقنية الفعلية | هل هو نموذج LLM ذكي أم قواعد ثابتة؟ |
|---|---|---|---|
| **تشخيص الأعطال والتسويق واستيراد الكتالوج (Android)** | `app/src/main/java/com/example/data/AiService.kt` | **Firebase AI Logic** (`gemini-4-hydrogen` / fallback `gemini-3.5-flash-lite`) عبر App Check | **ذكاء اصطناعي سحابي حقيقي (LLM + Vision Schema)** |
| **موجّه الأوامر والوكلاء الـ 8 في مركز القيادة** | `functions/commandEngine.js` + `functions/commandCenter.js` | مطابقة كلمات مفتاحية (`ROUTING_RULES`) وآلة حالات للمهام (`WORKFLOW_TRANSITIONS`) | **محرك قواعد ثابتة (Deterministic Rule-Based Engine)** — **ليس** وكيل LLM مستقلاً |
| **مساعد المحتوى والبحث الذكي (المسودة غير المُصدَّرة)** | `functions/growthEngine.js` + `functions/growthHub.js` | تطبيع عربي + مرادفات + Dice bigrams + قوالب | **محرك خوارزمي/قواعد ثابتة** (غير مُصدَّر في `index.js`) |

> **التزام شفافية:** أي إشارة داخل الواجهة إلى «وكلاء ذكاء اصطناعي» (`ceo_agent`, `cto_agent`, `crm_analyst_agent`, `legal_risk_agent`, `marketing_agent`, `design_agent`, `support_agent`, `operations_agent`) تعني فعليًا **وحدات تنظيمية وتوجيه قواعدي محكوم بصلاحيات RBAC وبوابات موافقة المالك**.

## 2. الإدارات الثماني والوكلاء الثمانية (`commandEngine.js:62-82`)
1. `executive` → `ceo_agent` (`EXECUTIVE_MANAGER`)
2. `cto_tech` → `cto_agent` (`DEPARTMENT_MANAGER`)
3. `customer_intel` → `crm_analyst_agent` (`DEPARTMENT_MANAGER`)
4. `legal_risk` → `legal_risk_agent` (`AUDITOR`)
5. `marketing` → `marketing_agent` (`DEPARTMENT_MANAGER`)
6. `design_creative` → `design_agent` (`DEPARTMENT_MANAGER`)
7. `customer_service` → `support_agent` (`SUPPORT`)
8. `operations` → `operations_agent` (`OPERATIONS`)

## 3. بوابات موافقة المالك (`HIGH_IMPACT_ACTION_TYPES`)
توقف التنفيذ تلقائيًا وتنشئ طلب موافقة (`approval_requests`) يُعتمد فقط من `OWNER` أو `SUPER_ADMIN`:
`DEPLOY_PRODUCTION`, `MODIFY_PRODUCTION_CODE`, `CHANGE_FIRESTORE_RULES`, `CHANGE_SYSTEM_PERMISSIONS`, `DELETE_DATA`, `BULK_PUSH_CAMPAIGN`, `PAID_ADS_LAUNCH`, `CHANGE_BUDGET`, `FINANCIAL_EXECUTION`, `CHANGE_FIREBASE_PROD`.

## 4. التحكم الآمن في أجهزة Android
- **الأوامر المسموحة فقط (Allowlist):** `SYNC_DATA`, `REFRESH_CONFIG`, `SHOW_MAINTENANCE`, `PING_STATUS` (مطابقة بين `commandEngine.js`, `firestore.rules`, و`NagdaMessagingService.kt`).
- **الأوامر الممنوعة/المرفوضة:** الكاميرا (`OPEN_CAMERA`)، الميكروفون (`RECORD_AUDIO`)، قراءة الملفات (`READ_FILES`)، والتتبع الصامت (`SILENT_GPS_TRACK`).

## 5. التسويق ومنصات التواصل والمحتوى (الوضع الفعلي لكل منصة)

| المنصة | واجهة في `web-admin` | موصل في `marketingDispatcher` / `commandCenter` | مسودة في `growthEngine.js` (غير مُصدَّرة) | OAuth / مفاتيح مهيأة | النشر الفعلي / Webhooks / التحليلات |
|---|---|---|---|---|---|
| Facebook Pages | نعم (حالة الجاهزية) | `publishToMetaAds` (`NOT_CONFIGURED`) | نعم (`facebook_pages`) | لا | **غير متاح (CONFIGURATION_REQUIRED)** |
| Instagram Pro | نعم (حالة الجاهزية) | فحص جاهزية فقط | نعم (`instagram_pro`) | لا | **غير متاح** |
| WhatsApp Business | نعم (حالة الجاهزية) | فحص جاهزية فقط | نعم (`whatsapp_business`) | لا | **غير متاح** |
| TikTok Business | نعم (حالة الجاهزية) | `publishToTikTokAds` (`NOT_CONFIGURED`) | نعم (`tiktok_business`) | لا | **غير متاح** |
| YouTube Data API | نعم (حالة الجاهزية) | فحص جاهزية فقط | نعم (`youtube`) | لا | **غير متاح** |
| Google Ads | نعم (حالة الجاهزية) | `publishToGoogleAds` (`NOT_CONFIGURED`) | — | لا | **غير متاح** |
| Google Business Profile | نعم (حالة الجاهزية) | فحص جاهزية فقط | — | لا | **غير متاح** |
| Telegram Bot | لا | لا | نعم (`telegram_bot`) | لا | **غير متاح (غير مُصدَّر)** |
| X / LinkedIn / Threads / Pinterest | لا | لا | نعم (هيكل تعريف فقط) | لا | **غير متاح (غير مُصدَّر)** |

- **مصنع المحتوى:** دالة `createContentDraft` تحفظ مسودات في `content_items` بحالة `DRAFT` فقط ولا تنشر تلقائيًا.
- **بيئة المحاكاة وإيقاف الطوارئ:** `sandbox_accounts` و`sandbox_events` معزولة عن المستخدمين الحقيقيين، ويتوفر مفتاح `aiAgentsKillSwitch` في `platformControl.js`.
