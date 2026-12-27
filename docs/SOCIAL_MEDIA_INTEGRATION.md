# SOCIAL MEDIA INTEGRATION — Nagda Egypt (نجدة مصر)

## 1. الجاهزية الفعلية في المشروع
- **المراجعة السريعة (`functions/commandCenter.js` → `checkSocialOAuthReadiness`):** تفحص جاهزية المنصات السبع وتعيد بصدق `CONFIGURATION_REQUIRED` عند غياب متغيرات البيئة الرسمية.
- **موزّع التسويق (`functions/marketingDispatcher.js`):** يعيد حالة جاهزية صريحة لكل من Meta / Google / TikTok بدون محاكاة نجاح النشر.
- **قواعد الأمان (`firestore.rules`):** `social_integrations/{platformId}` للقراءة الإدارية/التدقيقية فقط وكتابة خادمية فقط؛ لا تُخزّن كلمات مرور أو OAuth Tokens في الواجهة.
- **وحدة النمو غير المصدّرة:** الملفان `functions/growthHub.js` و `functions/growthEngine.js` موجودان على القرص لكنهما غير مصدّرين في `functions/index.js` (`IMPLEMENTED BUT NOT VERIFIED`).

## 2. حالة كل منصة (Section 27)
| المنصة | الحالة | المتطلبات الخارجية المفقودة |
|---|---|---|
| Facebook / Instagram (Meta Graph API) | `BLOCKED BY EXTERNAL CONFIGURATION` | Meta App ID, Secret, Long-lived Page Token, App Review |
| WhatsApp Business Platform | `BLOCKED BY EXTERNAL CONFIGURATION` | WABA ID, Phone Number ID, Permanent Token, Approved Templates |
| TikTok Business API | `BLOCKED BY EXTERNAL CONFIGURATION` | TikTok Client Key/Secret & Advertiser Token |
| Google Ads / YouTube Data API | `BLOCKED BY EXTERNAL CONFIGURATION` | OAuth Client, Developer Token, Channel Permissions |
| Telegram / LinkedIn / X | `NOT IMPLEMENTED` | لم تُبنَ موصّلاتها الرسمية بعد |

## 3. الضوابط
- يمنع تخزين كلمات مرور الحسابات الاجتماعية.
- أي تواصل تسويقي أو عبر WhatsApp Business محكوم بـ `consentStatus` في `operations_contact_logs`.
