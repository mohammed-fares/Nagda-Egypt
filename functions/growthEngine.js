/**
 * Pure, zero-dependency Social, CMS, SEO, Smart Search & Interests Engine
 * for Nagda Egypt (نجدة مصر).
 *
 * Security & honesty invariants:
 *  - Never stores or returns plaintext OAuth tokens or passwords.
 *  - Never reports a platform as CONNECTED without real credentials & verified OAuth state.
 *  - Never auto-publishes AI-generated safety/technical/medical/emergency content.
 *  - Never fabricates Search Console rankings, clicks, or impressions.
 *  - Arabic Smart Search offers safe possibilities + request-help CTA, never definitive diagnoses.
 */

const crypto = require("crypto");

/**
 * Extensible Social Connector Registry (add new platforms here without changing core logic).
 */
const SOCIAL_CONNECTORS = [
  {
    platformId: "facebook_pages",
    displayName: "Facebook Pages",
    category: "SOCIAL",
    authType: "OAUTH2_META",
    envKeys: ["META_APP_ID", "META_APP_SECRET", "META_PAGE_ACCESS_TOKEN", "META_PAGE_ID"],
    scopesRequired: ["pages_manage_posts", "pages_read_engagement", "pages_messaging"],
    supportsScheduling: true,
    supportsMessages: true,
    supportsMedia: ["IMAGE", "VIDEO", "LINK"],
    maxCaptionLength: 63206,
    apiBaseUrl: "https://graph.facebook.com/v21.0",
    requiresAppReview: true,
  },
  {
    platformId: "instagram_pro",
    displayName: "Instagram Professional",
    category: "SOCIAL",
    authType: "OAUTH2_META",
    envKeys: ["META_APP_ID", "META_APP_SECRET", "META_PAGE_ACCESS_TOKEN", "IG_BUSINESS_ACCOUNT_ID"],
    scopesRequired: ["instagram_basic", "instagram_content_publish", "instagram_manage_insights"],
    supportsScheduling: true,
    supportsMessages: true,
    supportsMedia: ["IMAGE", "VIDEO", "REEL"],
    maxCaptionLength: 2200,
    apiBaseUrl: "https://graph.facebook.com/v21.0",
    requiresAppReview: true,
  },
  {
    platformId: "whatsapp_business",
    displayName: "WhatsApp Business Cloud API",
    category: "MESSAGING",
    authType: "CLOUD_API_TOKEN",
    envKeys: ["WHATSAPP_BUSINESS_TOKEN", "WHATSAPP_PHONE_NUMBER_ID", "META_APP_SECRET", "WHATSAPP_VERIFY_TOKEN"],
    scopesRequired: ["whatsapp_business_messaging", "whatsapp_business_management"],
    supportsScheduling: false,
    supportsMessages: true,
    supportsMedia: ["IMAGE", "VIDEO", "DOCUMENT", "TEMPLATE"],
    maxCaptionLength: 4096,
    apiBaseUrl: "https://graph.facebook.com/v21.0",
    requiresAppReview: true,
  },
  {
    platformId: "telegram_bot",
    displayName: "Telegram Official Bot",
    category: "MESSAGING",
    authType: "BOT_TOKEN",
    envKeys: ["TELEGRAM_BOT_TOKEN", "TELEGRAM_WEBHOOK_SECRET"],
    scopesRequired: ["bot_send_message", "channel_post"],
    supportsScheduling: true,
    supportsMessages: true,
    supportsMedia: ["IMAGE", "VIDEO", "DOCUMENT", "TEXT"],
    maxCaptionLength: 4096,
    apiBaseUrl: "https://api.telegram.org",
    requiresAppReview: false,
  },
  {
    platformId: "tiktok_business",
    displayName: "TikTok Content Posting API",
    category: "VIDEO",
    authType: "OAUTH2_TIKTOK",
    envKeys: ["TIKTOK_CLIENT_KEY", "TIKTOK_CLIENT_SECRET", "TIKTOK_ACCESS_TOKEN"],
    scopesRequired: ["video.publish", "video.list", "user.info.basic"],
    supportsScheduling: false,
    supportsMessages: false,
    supportsMedia: ["VIDEO"],
    maxCaptionLength: 2200,
    apiBaseUrl: "https://open.tiktokapis.com/v2",
    requiresAppReview: true,
  },
  {
    platformId: "youtube",
    displayName: "YouTube Data API v3",
    category: "VIDEO",
    authType: "OAUTH2_GOOGLE",
    envKeys: ["YOUTUBE_OAUTH_CLIENT_ID", "YOUTUBE_OAUTH_CLIENT_SECRET", "YOUTUBE_CHANNEL_ID"],
    scopesRequired: ["https://www.googleapis.com/auth/youtube.upload", "https://www.googleapis.com/auth/youtube.readonly"],
    supportsScheduling: true,
    supportsMessages: false,
    supportsMedia: ["VIDEO", "SHORT"],
    maxCaptionLength: 5000,
    apiBaseUrl: "https://www.googleapis.com/youtube/v3",
    requiresAppReview: true,
  },
  {
    platformId: "x_twitter",
    displayName: "X (Twitter)",
    category: "SOCIAL",
    authType: "OAUTH2_PKCE",
    envKeys: ["X_CLIENT_ID", "X_CLIENT_SECRET"],
    scopesRequired: ["tweet.read", "tweet.write", "users.read", "offline.access"],
    supportsScheduling: true,
    supportsMessages: false,
    supportsMedia: ["TEXT", "IMAGE", "VIDEO"],
    maxCaptionLength: 280,
    apiBaseUrl: "https://api.x.com/2",
    requiresAppReview: false,
  },
  {
    platformId: "linkedin",
    displayName: "LinkedIn Pages",
    category: "SOCIAL",
    authType: "OAUTH2_LINKEDIN",
    envKeys: ["LINKEDIN_CLIENT_ID", "LINKEDIN_CLIENT_SECRET", "LINKEDIN_ORG_ID"],
    scopesRequired: ["w_organization_social", "r_organization_social"],
    supportsScheduling: true,
    supportsMessages: false,
    supportsMedia: ["TEXT", "IMAGE", "VIDEO", "LINK"],
    maxCaptionLength: 3000,
    apiBaseUrl: "https://api.linkedin.com/v2",
    requiresAppReview: true,
  },
  {
    platformId: "threads",
    displayName: "Threads (Meta)",
    category: "SOCIAL",
    authType: "OAUTH2_META",
    envKeys: ["THREADS_APP_ID", "THREADS_APP_SECRET", "THREADS_ACCESS_TOKEN"],
    scopesRequired: ["threads_basic", "threads_content_publish"],
    supportsScheduling: false,
    supportsMessages: false,
    supportsMedia: ["TEXT", "IMAGE", "VIDEO"],
    maxCaptionLength: 500,
    apiBaseUrl: "https://graph.threads.net/v1.0",
    requiresAppReview: true,
  },
  {
    platformId: "pinterest",
    displayName: "Pinterest Business",
    category: "SOCIAL",
    authType: "OAUTH2_PINTEREST",
    envKeys: ["PINTEREST_APP_ID", "PINTEREST_APP_SECRET"],
    scopesRequired: ["boards:read", "pins:read", "pins:write"],
    supportsScheduling: false,
    supportsMessages: false,
    supportsMedia: ["IMAGE", "VIDEO", "LINK"],
    maxCaptionLength: 500,
    apiBaseUrl: "https://api.pinterest.com/v5",
    requiresAppReview: true,
  },
];

function getConnectorById(platformId) {
  return SOCIAL_CONNECTORS.find((c) => c.platformId === String(platformId || "").toLowerCase()) || null;
}

function evaluateConnectorReadiness(connector, env = process.env) {
  const missingEnvKeys = connector.envKeys.filter((k) => !env || !env[k] || String(env[k]).trim() === "");
  const configured = missingEnvKeys.length === 0;
  return {
    platformId: connector.platformId,
    displayName: connector.displayName,
    category: connector.category,
    authType: connector.authType,
    scopesRequired: connector.scopesRequired,
    supportsScheduling: connector.supportsScheduling,
    supportsMessages: connector.supportsMessages,
    supportsMedia: connector.supportsMedia,
    maxCaptionLength: connector.maxCaptionLength,
    requiresAppReview: connector.requiresAppReview,
    configured,
    missingEnvKeys,
    status: configured ? "READY_FOR_OAUTH" : "CONFIGURATION_REQUIRED",
  };
}

// --- AES-256-GCM Token Encryption (Server-only secret key) ---
function deriveEncryptionKey(secret) {
  return crypto.createHash("sha256").update(String(secret || "")).digest();
}

function encryptToken(plaintext, secret) {
  if (!secret || String(secret).trim().length < 16) {
    throw new Error("SOCIAL_TOKEN_ENCRYPTION_KEY must be at least 16 characters.");
  }
  const key = deriveEncryptionKey(secret);
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
  const enc = Buffer.concat([cipher.update(String(plaintext), "utf8"), cipher.final()]);
  const tag = cipher.getAuthTag();
  return `${iv.toString("base64")}.${tag.toString("base64")}.${enc.toString("base64")}`;
}

function decryptToken(payload, secret) {
  const parts = String(payload || "").split(".");
  if (parts.length !== 3) throw new Error("Invalid encrypted token format.");
  const [ivB64, tagB64, dataB64] = parts;
  const key = deriveEncryptionKey(secret);
  const decipher = crypto.createDecipheriv("aes-256-gcm", key, Buffer.from(ivB64, "base64"));
  decipher.setAuthTag(Buffer.from(tagB64, "base64"));
  return Buffer.concat([decipher.update(Buffer.from(dataB64, "base64")), decipher.final()]).toString("utf8");
}

// --- Webhook Signature Verification ---
function verifyHmacSignature(rawBody, signatureHeader, appSecret, prefix = "sha256=") {
  if (!rawBody || !signatureHeader || !appSecret) return false;
  const expected =
    prefix + crypto.createHmac("sha256", String(appSecret)).update(String(rawBody), "utf8").digest("hex");
  const a = Buffer.from(expected, "utf8");
  const b = Buffer.from(String(signatureHeader), "utf8");
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

function verifyTelegramSecretHeader(headerVal, expectedSecret) {
  if (!headerVal || !expectedSecret) return false;
  const a = Buffer.from(String(headerVal), "utf8");
  const b = Buffer.from(String(expectedSecret), "utf8");
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

// --- Arabic Text Normalization & Smart Search ---
const ARABIC_DIACRITICS = /[\u064B-\u065F\u0670\u0640]/g;

function normalizeArabicText(raw) {
  return String(raw || "")
    .toLowerCase()
    .replace(ARABIC_DIACRITICS, "")
    .replace(/[أإآٱ]/g, "ا")
    .replace(/ة/g, "ه")
    .replace(/[ىئ]/g, "ي")
    .replace(/ؤ/g, "و")
    .replace(/[^\p{L}\p{N}\s]/gu, " ")
    .replace(/\s+/g, " ")
    .trim();
}

const SYNONYM_GROUPS = [
  ["سياره", "عربيه", "مركبه", "car", "vehicle", "auto"],
  ["مش بتدور", "لا تدور", "مش راضيه تدور", "لا تعمل", "موتور واقف", "won t start", "not starting", "dead"],
  ["بطاريه", "شحن", "مارش", "وصله", "battery", "jumpstart", "jump start"],
  ["ضعيفه", "فارغه", "نايمه", "فاصله", "ميته", "weak", "empty", "flat"],
  ["ونش", "سحب", "جر", "قطر", "انقاذ", "tow", "winch", "towing", "rescue"],
  ["كاوتش", "اطار", "عجله", "بنشر", "مثقوب", "tire", "tyre", "flat tire", "puncture"],
  ["سخونه", "حراره", "غليان", "بخار", "ريداتير", "overheat", "overheating", "heat", "coolant"],
  ["كهربا", "كهرباء", "فيوز", "دينامو", "نور", "electrical", "alternator", "fuse"],
  ["فرامل", "تيل", "طنابير", "brake", "brakes"],
  ["زيت", "فلتر", "صيانه", "oil", "filter", "maintenance"],
  ["قطع غيار", "اسبير", "تاجر", "spare parts", "parts", "oem"],
];

const INTENT_RULES = [
  { intent: "BATTERY_ASSIST", keywords: ["بطاريه", "مارش", "وصله", "شحن", "مش بتدور", "لا تدور", "battery", "jumpstart"], serviceId: "srv_battery" },
  { intent: "TOWING", keywords: ["ونش", "سحب", "قطر", "انقاذ", "tow", "winch"], serviceId: "srv_towing" },
  { intent: "TIRE_CHANGE", keywords: ["كاوتش", "اطار", "بنشر", "مثقوب", "tire", "puncture"], serviceId: "srv_tire" },
  { intent: "OVERHEATING", keywords: ["سخونه", "حراره", "بخار", "ريداتير", "غليان", "overheat", "coolant"], serviceId: "srv_cooling" },
  { intent: "ELECTRICAL", keywords: ["كهربا", "دينامو", "فيوز", "انوار", "electrical", "alternator"], serviceId: "srv_electrical" },
  { intent: "PARTS_LOOKUP", keywords: ["قطع غيار", "تيل", "فلتر", "سعر", "تاجر", "oem", "parts"], serviceId: "srv_parts" },
  { intent: "MECHANICAL", keywords: ["ميكانيكا", "فرامل", "زيت", "صيانه", "عطل", "موتور", "engine", "brake", "mechanic"], serviceId: "srv_mechanic" },
];

function expandQueryTokens(rawQuery) {
  const norm = normalizeArabicText(rawQuery);
  const tokens = new Set(norm.split(" ").filter((t) => t.length >= 2));
  for (const group of SYNONYM_GROUPS) {
    const normGroup = group.map(normalizeArabicText);
    if (normGroup.some((term) => norm.includes(term))) {
      for (const term of normGroup) {
        for (const piece of term.split(" ")) {
          if (piece.length >= 2) tokens.add(piece);
        }
      }
    }
  }
  return Array.from(tokens);
}

function classifyUserIntent(rawQuery) {
  const norm = normalizeArabicText(rawQuery);
  let best = { intent: "GENERAL_ASSISTANCE", score: 0, serviceId: "srv_roadside" };
  for (const rule of INTENT_RULES) {
    let score = 0;
    for (const kw of rule.keywords) {
      if (norm.includes(normalizeArabicText(kw))) score += 1;
    }
    if (score > best.score) {
      best = { intent: rule.intent, score, serviceId: rule.serviceId };
    }
  }
  return best;
}

function diceSimilarity(a, b) {
  const s1 = normalizeArabicText(a);
  const s2 = normalizeArabicText(b);
  if (!s1 || !s2) return 0;
  if (s1 === s2) return 1;
  if (s1.length < 2 || s2.length < 2) return 0;
  const bigrams = (s) => {
    const map = new Map();
    for (let i = 0; i < s.length - 1; i++) {
      const bg = s.slice(i, i + 2);
      map.set(bg, (map.get(bg) || 0) + 1);
    }
    return map;
  };
  const m1 = bigrams(s1);
  const m2 = bigrams(s2);
  let overlap = 0;
  for (const [bg, count] of m1.entries()) {
    if (m2.has(bg)) overlap += Math.min(count, m2.get(bg));
  }
  return (2 * overlap) / (s1.length - 1 + (s2.length - 1));
}

const DEFAULT_SERVICES_CATALOG = [
  { id: "srv_roadside", slug: "roadside-assistance", titleAr: "المساعدة الطارئة على الطريق (SOS)", titleEn: "Roadside Assistance (SOS)", descAr: "إنقاذ فوري على الطريق وربط بأقرب فني موثّق.", descEn: "Instant roadside rescue linked to nearest verified technician.", tags: ["انقاذ", "طوارئ", "sos", "سياره", "عطل"] },
  { id: "srv_battery", slug: "battery-check-jumpstart", titleAr: "فحص وشحن واستبدال البطارية", titleEn: "Battery Check & Jumpstart", descAr: "وصلة شحن متنقلة، فحص دينامو وبطارية، واستبدال بالضمان.", descEn: "Mobile jumpstart, alternator/battery check, and replacement.", tags: ["بطاريه", "شحن", "مارش", "مش بتدور", "ضعيفه", "battery"] },
  { id: "srv_towing", slug: "winch-towing", titleAr: "ونش إنقاذ وسحب السيارات", titleEn: "Winch & Vehicle Towing", descAr: "نقل آمن للسيارة إلى أقرب مركز صيانة أو منزلك.", descEn: "Safe flatbed towing to nearest workshop or destination.", tags: ["ونش", "سحب", "قطر", "انقاذ", "towing", "winch"] },
  { id: "srv_tire", slug: "tire-change-repair", titleAr: "تغيير وإصلاح الإطارات (الكاوتش)", titleEn: "Mobile Tire Repair & Change", descAr: "تغيير الاستبن وإصلاح البنشر في موقعك بسرعة وأمان.", descEn: "On-site spare swap and puncture repair.", tags: ["كاوتش", "بنشر", "اطار", "عجله", "tire"] },
  { id: "srv_cooling", slug: "overheating-cooling", titleAr: "معالجة سخونة المحرك والتبريد", titleEn: "Overheating & Cooling Rescue", descAr: "فحص دورة التبريد، الريداتير، ومروحة التبريد دون مخاطرة.", descEn: "Safe cooling circuit, radiator, and fan diagnostics.", tags: ["سخونه", "حراره", "بخار", "ريداتير", "overheating"] },
  { id: "srv_electrical", slug: "auto-electrical", titleAr: "كهرباء السيارات وفحص الكمبيوتر OBD2", titleEn: "Auto Electrical & OBD2 Scan", descAr: "كشف أعطال الكهرباء والفيوزات والدينامو والحساسات.", descEn: "Electrical, fuse, alternator, and OBD2 fault scan.", tags: ["كهربا", "كمبيوتر", "فيوز", "دينامو", "obd2"] },
  { id: "srv_mechanic", slug: "mobile-mechanic", titleAr: "ميكانيكا متنقلة وفرامل", titleEn: "Mobile Mechanic & Brakes", descAr: "إصلاح أعطال المحرك والفرامل والصيانة السريعة.", descEn: "On-site engine, brake, and quick maintenance support.", tags: ["ميكانيكا", "فرامل", "صيانه", "موتور", "mechanic"] },
  { id: "srv_parts", slug: "auto-parts-marketplace", titleAr: "سوق قطع الغيار الأصلية", titleEn: "Verified Auto Parts Marketplace", descAr: "توصيل قطع الغيار الأصلية والبديلة من تجار معتمدين.", descEn: "Genuine spare parts sourced from verified merchants.", tags: ["قطع غيار", "تاجر", "oem", "تيل", "فلتر", "parts"] },
];

const DEFAULT_DISTRICTS_CATALOG = [
  { slug: "nasr-city", nameAr: "مدينة نصر", nameEn: "Nasr City" },
  { slug: "heliopolis", nameAr: "مصر الجديدة", nameEn: "Heliopolis" },
  { slug: "new-cairo", nameAr: "التجمع الخامس", nameEn: "New Cairo" },
  { slug: "maadi", nameAr: "المعادي", nameEn: "Maadi" },
  { slug: "mohandessin", nameAr: "المهندسين", nameEn: "Mohandessin" },
  { slug: "ring-road", nameAr: "الطريق الدائري", nameEn: "Ring Road" },
  { slug: "sheikh-zayed", nameAr: "الشيخ زايد", nameEn: "Sheikh Zayed" },
  { slug: "6th-october", nameAr: "6 أكتوبر", nameEn: "6th of October" },
];

const DEFAULT_SEED_ARTICLES = [
  {
    id: "art_dead_battery",
    slug: "how-to-handle-dead-car-battery",
    titleAr: "كيفية التعامل مع البطارية الفارغة عندما لا تدور السيارة",
    titleEn: "How to Handle a Dead Car Battery When Your Car Won't Start",
    metaDescriptionAr: "خطوات آمنة لتشخيص ضعف البطارية أو المارش وطلب خدمة فحص وشحن البطارية في مصر.",
    metaDescriptionEn: "Safe steps to check a weak battery or starter and request roadside battery service in Egypt.",
    category: "بطارية وكهرباء",
    keywords: ["بطارية", "العربية مش بتدور", "وصلة شحن", "dead battery", "jumpstart"],
    linkedServiceIds: ["srv_battery", "srv_roadside"],
    status: "PUBLISHED",
    requiresHumanReview: true,
    bodyAr: "عند سماع صوت تكة عند إدارة المحرك أو ضعف أنوار التابلوه، قد يكون السبب ضعف البطارية أو توصيلات المارش. تجنب تكرار المحاولات المتتالية واطلب فحصًا فنيًا آمنًا.",
  },
  {
    id: "art_car_breakdown_road",
    slug: "causes-of-car-breakdown-on-road",
    titleAr: "أسباب تعطل السيارة أثناء القيادة ومتى تطلب ونش إنقاذ",
    titleEn: "Common Causes of Roadside Breakdowns and When to Call a Tow Truck",
    metaDescriptionAr: "تعرف على أبرز أسباب توقف السيارة على الطريق وخطوات الأمان الفورية وطلب المساعدة.",
    metaDescriptionEn: "Learn the top causes of car breakdowns, roadside safety steps, and when to request towing.",
    category: "سلامة وطوارئ",
    keywords: ["تعطل السيارة", "ونش إنقاذ", "طوارئ الطريق", "car breakdown", "towing"],
    linkedServiceIds: ["srv_towing", "srv_roadside", "srv_mechanic"],
    status: "PUBLISHED",
    requiresHumanReview: true,
    bodyAr: "تتنوع أسباب التوقف المفاجئ بين سخونة المحرك، البطارية، الإطارات، أو أعطال الوقود والكهرباء. اركن بأمان وشغّل الانتظار وضع مثلث التحذير ثم اطلب الدعم.",
  },
  {
    id: "art_overheating_guide",
    slug: "engine-overheating-safety-guide",
    titleAr: "ارتفاع حرارة المحرك (السخونة): إرشادات السلامة الفورية",
    titleEn: "Engine Overheating: Immediate Roadside Safety Guide",
    metaDescriptionAr: "لا تفتح غطاء الريداتير وهو ساخن. دليل عملي للتعامل مع سخونة المحرك وطلب فني تبريد.",
    metaDescriptionEn: "Never open a hot radiator cap. Practical safety steps for overheating engines.",
    category: "سلامة وطوارئ",
    keywords: ["سخونة المحرك", "ارتفاع الحرارة", "ريداتير", "overheating"],
    linkedServiceIds: ["srv_cooling", "srv_towing"],
    status: "PUBLISHED",
    requiresHumanReview: true,
    bodyAr: "عند اقتراب مؤشر الحرارة من الخط الأحمر أو ظهور بخار من الكبوت، أوقف المحرك فورًا في مكان آمن وانتظر حتى يبرد تمامًا قبل أي فحص.",
  },
];

function executeSmartSearch({
  query,
  district = "",
  services = DEFAULT_SERVICES_CATALOG,
  articles = DEFAULT_SEED_ARTICLES,
  districts = DEFAULT_DISTRICTS_CATALOG,
}) {
  const cleanQuery = String(query || "").trim().slice(0, 200);
  const normQuery = normalizeArabicText(cleanQuery);
  const tokens = expandQueryTokens(cleanQuery);
  const intent = classifyUserIntent(cleanQuery);

  const scoreItem = (textFields, tags = [], preferredId = "") => {
    let score = 0;
    const blob = normalizeArabicText([...textFields, ...tags].join(" "));
    if (normQuery && blob.includes(normQuery)) score += 6;
    for (const tok of tokens) {
      if (blob.includes(tok)) score += 2;
    }
    // Typo tolerance fallback
    const bestFuzzy = Math.max(0, ...textFields.map((f) => diceSimilarity(cleanQuery, f)));
    if (bestFuzzy >= 0.45) score += Math.round(bestFuzzy * 4);
    if (preferredId && preferredId === intent.serviceId) score += 5;
    return score;
  };

  const matchedServices = services
    .map((s) => ({ ...s, score: scoreItem([s.titleAr, s.titleEn, s.descAr], s.tags, s.id) }))
    .filter((s) => s.score > 0 || s.id === intent.serviceId)
    .sort((a, b) => b.score - a.score)
    .slice(0, 5);

  const matchedArticles = articles
    .filter((a) => a.status === "PUBLISHED")
    .map((a) => ({
      id: a.id,
      slug: a.slug,
      titleAr: a.titleAr,
      titleEn: a.titleEn,
      metaDescriptionAr: a.metaDescriptionAr,
      category: a.category,
      linkedServiceIds: a.linkedServiceIds || [],
      score:
        scoreItem([a.titleAr, a.titleEn, a.bodyAr || ""], a.keywords || []) +
        ((a.linkedServiceIds || []).includes(intent.serviceId) ? 3 : 0),
    }))
    .filter((a) => a.score > 0)
    .sort((a, b) => b.score - a.score)
    .slice(0, 5);

  const matchedDistricts = districts
    .filter((d) => {
      if (!district && !normQuery) return false;
      const dn = normalizeArabicText(`${d.nameAr} ${d.nameEn}`);
      return (
        (district && dn.includes(normalizeArabicText(district))) ||
        tokens.some((t) => dn.includes(t))
      );
    })
    .slice(0, 3);

  return {
    query: cleanQuery,
    normalizedQuery: normQuery,
    expandedTokens: tokens.slice(0, 20),
    intent: intent.intent,
    recommendedServiceId: intent.serviceId,
    safetyNoticeAr:
      "النتائج التالية تمثل احتمالات إرشادية وليست تشخيصًا فنيًا قطعيًا. يمكنك طلب فني موثّق للفحص المباشر.",
    safetyNoticeEn:
      "These results are guidance possibilities, not a definitive mechanical diagnosis. Request a verified technician for inspection.",
    services: matchedServices,
    articles: matchedArticles,
    districts: matchedDistricts,
    ctaAction: { type: "REQUEST_SOS", serviceId: intent.serviceId, district: district || null },
  };
}

// --- CMS & SEO Intelligence Helpers ---
function generateSlug(title) {
  const cleaned = String(title || "")
    .trim()
    .toLowerCase()
    .replace(/[^\p{L}\p{N}\s-]/gu, "")
    .replace(/\s+/g, "-")
    .replace(/-+/g, "-")
    .slice(0, 90);
  return cleaned || `article-${Date.now()}`;
}

function detectArticleSimilarity(candidateTitle, existingArticles = []) {
  const matches = [];
  for (const art of existingArticles) {
    const sim = diceSimilarity(candidateTitle, art.titleAr || art.titleEn || "");
    if (sim >= 0.55) {
      matches.push({ id: art.id, slug: art.slug, titleAr: art.titleAr, similarity: Number(sim.toFixed(2)) });
    }
  }
  return matches.sort((a, b) => b.similarity - a.similarity).slice(0, 5);
}

function buildContentAssistantSuggestions({ title, body = "", category = "", existingArticles = [] }) {
  const tokens = expandQueryTokens(`${title} ${category}`);
  const similarArticles = detectArticleSimilarity(title, existingArticles);
  const linkedServices = DEFAULT_SERVICES_CATALOG.filter((s) =>
    s.tags.some((tag) => normalizeArabicText(`${title} ${body} ${category}`).includes(normalizeArabicText(tag)))
  ).map((s) => ({ id: s.id, titleAr: s.titleAr, slug: s.slug }));

  const safeTitle = String(title || "").trim().slice(0, 70);
  const metaDescAr = `${safeTitle} — دليل عملي وإرشادات سلامة من نجدة مصر مع إمكانية طلب فني موثّق فورًا.`.slice(0, 160);
  return {
    suggestedSlug: generateSlug(safeTitle),
    suggestedKeywords: tokens.slice(0, 12),
    suggestedMetaDescriptionAr: metaDescAr,
    linkedServices: linkedServices.length ? linkedServices : [DEFAULT_SERVICES_CATALOG[0]],
    similarArticles,
    requiresHumanReview: true, // Always require human review before publishing safety/technical content
    derivedSocialPosts: {
      facebook_pages: `🚗 ${safeTitle}\n\nاقرأ الدليل الكامل على نجدة مصر واطلب المساعدة الفورية عند الحاجة.`,
      instagram_pro: `${safeTitle} ✨\n#نجدة_مصر #إنقاذ_السيارات #صيانة_سيارات #مصر`,
      x_twitter: `${safeTitle} | دليل نجدة مصر #نجدة_مصر`.slice(0, 280),
      telegram_bot: `📌 ${safeTitle}\n\nنصائح السلامة والخطوات العملية متاحة الآن عبر نجدة مصر.`,
    },
  };
}

function escapeXml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

function generateSitemapXml({
  baseUrl = "https://nagda-egypt.com",
  services = DEFAULT_SERVICES_CATALOG,
  districts = DEFAULT_DISTRICTS_CATALOG,
  articles = DEFAULT_SEED_ARTICLES,
}) {
  const origin = String(baseUrl).replace(/\/$/, "");
  const nowDate = new Date().toISOString().split("T")[0];
  const urls = [
    { loc: `${origin}/`, changefreq: "daily", priority: "1.0" },
    ...services.map((s) => ({ loc: `${origin}/services/${encodeURIComponent(s.slug)}`, changefreq: "weekly", priority: "0.9" })),
    ...districts.map((d) => ({ loc: `${origin}/areas/${encodeURIComponent(d.slug)}`, changefreq: "weekly", priority: "0.8" })),
    ...articles
      .filter((a) => a.status === "PUBLISHED")
      .map((a) => ({ loc: `${origin}/articles/${encodeURIComponent(a.slug)}`, changefreq: "monthly", priority: "0.7" })),
  ];
  const entries = urls
    .map(
      (u) =>
        `  <url>\n    <loc>${escapeXml(u.loc)}</loc>\n    <lastmod>${nowDate}</lastmod>\n    <changefreq>${u.changefreq}</changefreq>\n    <priority>${u.priority}</priority>\n  </url>`
    )
    .join("\n");
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${entries}\n</urlset>`;
}

function generateRobotsTxt(baseUrl = "https://nagda-egypt.com") {
  const origin = String(baseUrl).replace(/\/$/, "");
  return [
    "User-agent: *",
    "Allow: /",
    "Disallow: /admin/",
    "Disallow: /web-admin/",
    "Disallow: /private/",
    "Disallow: /api/",
    `Sitemap: ${origin}/sitemap.xml`,
    "",
  ].join("\n");
}

function auditSeoArticles(articles = []) {
  const issues = [];
  let publishedCount = 0;
  for (const art of articles) {
    if (art.status === "PUBLISHED") publishedCount += 1;
    const itemIssues = [];
    if (!art.titleAr || String(art.titleAr).trim().length < 10) itemIssues.push("MISSING_OR_SHORT_TITLE_AR");
    if (!art.metaDescriptionAr || String(art.metaDescriptionAr).trim().length < 40)
      itemIssues.push("MISSING_OR_SHORT_META_DESCRIPTION");
    if (!art.slug) itemIssues.push("MISSING_CANONICAL_SLUG");
    if (!Array.isArray(art.keywords) || art.keywords.length === 0) itemIssues.push("MISSING_KEYWORDS");
    if (!Array.isArray(art.linkedServiceIds) || art.linkedServiceIds.length === 0)
      itemIssues.push("NO_LINKED_SERVICE");
    if (itemIssues.length > 0) {
      issues.push({ id: art.id, slug: art.slug || null, titleAr: art.titleAr || "", issues: itemIssues });
    }
  }
  return {
    totalArticles: articles.length,
    publishedCount,
    articlesWithIssues: issues.length,
    issues,
  };
}

function buildJsonLdSchema({ baseUrl = "https://nagda-egypt.com", article = null }) {
  const origin = String(baseUrl).replace(/\/$/, "");
  if (article) {
    return {
      "@context": "https://schema.org",
      "@type": "Article",
      headline: article.titleAr,
      description: article.metaDescriptionAr,
      inLanguage: "ar",
      publisher: { "@type": "Organization", name: "Nagda Egypt - نجدة مصر", url: origin },
      mainEntityOfPage: `${origin}/articles/${article.slug}`,
    };
  }
  return {
    "@context": "https://schema.org",
    "@type": "LocalBusiness",
    name: "Nagda Egypt — نجدة مصر",
    url: origin,
    areaServed: "Egypt",
    description: "منصة إنقاذ السيارات على الطريق وربط العملاء بالفنيين المعتمدين وتجار قطع الغيار.",
  };
}

function rankRecommendations({ userInterests = null, services = DEFAULT_SERVICES_CATALOG, articles = DEFAULT_SEED_ARTICLES }) {
  if (!userInterests || userInterests.personalizationOptIn === false) {
    return {
      personalized: false,
      reason: "OPTED_OUT_OR_DEFAULT",
      services: services.slice(0, 4),
      articles: articles.filter((a) => a.status === "PUBLISHED").slice(0, 3),
    };
  }
  const preferred = new Set([...(userInterests.followedServices || []), ...(userInterests.preferredCategories || [])].map(normalizeArabicText));
  const scoreTags = (items, fn) =>
    [...items].sort((a, b) => fn(b) - fn(a));

  return {
    personalized: true,
    reason: "USER_CONSENTED_PREFERENCES",
    services: scoreTags(services, (s) => (preferred.has(normalizeArabicText(s.id)) ? 10 : 0) + s.tags.filter((t) => preferred.has(normalizeArabicText(t))).length).slice(0, 4),
    articles: scoreTags(
      articles.filter((a) => a.status === "PUBLISHED"),
      (a) =>
        (a.linkedServiceIds || []).filter((id) => preferred.has(normalizeArabicText(id))).length * 5 +
        (preferred.has(normalizeArabicText(a.category || "")) ? 4 : 0)
    ).slice(0, 3),
  };
}

function sanitizeUtm(utm) {
  if (!utm || typeof utm !== "object") return null;
  const clean = (v) => String(v || "").trim().replace(/[^\w\-./]/g, "").slice(0, 60);
  const res = {
    source: clean(utm.utm_source || utm.source),
    medium: clean(utm.utm_medium || utm.medium),
    campaign: clean(utm.utm_campaign || utm.campaign),
  };
  return res.source || res.medium || res.campaign ? res : null;
}

module.exports = {
  SOCIAL_CONNECTORS,
  DEFAULT_SERVICES_CATALOG,
  DEFAULT_DISTRICTS_CATALOG,
  DEFAULT_SEED_ARTICLES,
  getConnectorById,
  evaluateConnectorReadiness,
  encryptToken,
  decryptToken,
  verifyHmacSignature,
  verifyTelegramSecretHeader,
  normalizeArabicText,
  expandQueryTokens,
  classifyUserIntent,
  diceSimilarity,
  executeSmartSearch,
  generateSlug,
  detectArticleSimilarity,
  buildContentAssistantSuggestions,
  generateSitemapXml,
  generateRobotsTxt,
  auditSeoArticles,
  buildJsonLdSchema,
  rankRecommendations,
  sanitizeUtm,
};
