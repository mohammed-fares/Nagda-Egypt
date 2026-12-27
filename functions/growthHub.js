const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const {
  SOCIAL_CONNECTORS,
  DEFAULT_SERVICES_CATALOG,
  DEFAULT_DISTRICTS_CATALOG,
  DEFAULT_SEED_ARTICLES,
  getConnectorById,
  evaluateConnectorReadiness,
  encryptToken,
  verifyHmacSignature,
  verifyTelegramSecretHeader,
  executeSmartSearch,
  generateSlug,
  buildContentAssistantSuggestions,
  generateSitemapXml,
  generateRobotsTxt,
  auditSeoArticles,
  rankRecommendations,
  sanitizeUtm,
} = require("./growthEngine");
const { buildCorrelationId } = require("./platformEngine");

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function createGrowthHubHandlers({ db, getCallerRole, isCallerAdmin, writeAuditLog }) {
  function assertSignedIn(request) {
    if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
    return request.auth;
  }

  function assertGrowthStaff(auth) {
    const role = getCallerRole(auth);
    if (
      !isCallerAdmin(auth) &&
      !["CONTENT_MANAGER", "EXECUTIVE_MANAGER", "DEPARTMENT_MANAGER", "OPERATIONS", "SUPPORT", "AUDITOR"].includes(role)
    ) {
      throw new HttpsError("permission-denied", "Growth, Content, or Admin privileges required.");
    }
    return role;
  }

  function assertCanPublishOrApprove(auth) {
    const role = getCallerRole(auth);
    if (!isCallerAdmin(auth) && !["CONTENT_MANAGER", "EXECUTIVE_MANAGER"].includes(role)) {
      throw new HttpsError("permission-denied", "Only OWNER, ADMIN, EXECUTIVE_MANAGER, or CONTENT_MANAGER may publish/approve.");
    }
    return role;
  }

  /**
   * 36. Honest status of all 10 social connectors + linked accounts metadata (zero tokens returned).
   */
  const getSocialConnectorsStatus = onCall(async (request) => {
    const auth = assertSignedIn(request);
    assertGrowthStaff(auth);
    const correlationId = buildCorrelationId("soc_stat");

    const connectors = SOCIAL_CONNECTORS.map((c) => evaluateConnectorReadiness(c, process.env));
    const accountsSnap = await db().collection("social_accounts").limit(50).get();
    const accounts = [];
    accountsSnap.forEach((doc) => {
      const d = doc.data();
      accounts.push({
        accountId: doc.id,
        platformId: d.platformId,
        displayName: d.displayName,
        handle: d.handle || "",
        status: d.status || "CONFIGURATION_REQUIRED",
        scopesGranted: d.scopesGranted || [],
        tokenExpiresAtIso: d.tokenExpiresAtIso || null,
        connectedBy: d.connectedBy || null,
        hasEncryptedToken: Boolean(d.hasEncryptedToken),
      });
    });

    return { ok: true, correlationId, connectors, accounts };
  });

  /**
   * 37. Register/update an OAuth social account metadata (never accepts passwords; encrypts tokens into server-only social_tokens).
   */
  const connectSocialAccount = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertCanPublishOrApprove(auth);
    const correlationId = buildCorrelationId("soc_conn");
    const {
      platformId,
      displayName = "",
      handle = "",
      externalAccountId = "",
      scopesGranted = [],
      oauthAccessToken = "",
      tokenExpiresAtIso = null,
    } = request.data || {};

    const connector = getConnectorById(platformId);
    if (!connector) {
      throw new HttpsError("invalid-argument", "Unsupported social platform connector.");
    }

    const readiness = evaluateConnectorReadiness(connector, process.env);
    const accountId = `${connector.platformId}_${String(externalAccountId || "primary").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48)}`;
    const hasToken = typeof oauthAccessToken === "string" && oauthAccessToken.trim().length >= 16;
    const encKey = process.env.SOCIAL_TOKEN_ENCRYPTION_KEY || "";

    let storedEncrypted = false;
    if (hasToken) {
      if (encKey.length < 16) {
        throw new HttpsError(
          "failed-precondition",
          "SOCIAL_TOKEN_ENCRYPTION_KEY secret is not configured on the server; refusing to store plaintext OAuth tokens."
        );
      }
      const cipherText = encryptToken(oauthAccessToken.trim(), encKey);
      await db().collection("social_tokens").doc(accountId).set({
        accountId,
        platformId: connector.platformId,
        encryptedAccessToken: cipherText,
        tokenExpiresAtIso: tokenExpiresAtIso || null,
        updatedBy: auth.uid,
        correlationId,
        updatedAt: FieldValue.serverTimestamp(),
      });
      storedEncrypted = true;
    }

    const status = storedEncrypted && readiness.configured ? "PENDING_VERIFICATION" : "CONFIGURATION_REQUIRED";
    await db().collection("social_accounts").doc(accountId).set(
      {
        accountId,
        platformId: connector.platformId,
        displayName: String(displayName || connector.displayName).trim().slice(0, 100),
        handle: String(handle || "").trim().slice(0, 80),
        externalAccountId: String(externalAccountId || "").trim().slice(0, 100),
        scopesGranted: Array.isArray(scopesGranted) ? scopesGranted.slice(0, 20).map((s) => String(s).slice(0, 60)) : [],
        hasEncryptedToken: storedEncrypted,
        tokenExpiresAtIso: tokenExpiresAtIso || null,
        status,
        connectedBy: auth.uid,
        correlationId,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "CONNECT_SOCIAL_ACCOUNT",
      targetPath: `social_accounts/${accountId}`,
      metadata: { platformId: connector.platformId, status, hasEncryptedToken: storedEncrypted, correlationId },
    });

    return { ok: true, correlationId, accountId, status, missingEnvKeys: readiness.missingEnvKeys };
  });

  /**
   * 38. Disconnect a social account and permanently revoke/delete its encrypted token.
   */
  const disconnectSocialAccount = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertCanPublishOrApprove(auth);
    const correlationId = buildCorrelationId("soc_disc");
    const { accountId } = request.data || {};
    if (!isValidId(accountId)) throw new HttpsError("invalid-argument", "Invalid accountId.");

    const batch = db().batch();
    batch.delete(db().collection("social_tokens").doc(accountId));
    batch.set(
      db().collection("social_accounts").doc(accountId),
      {
        status: "DISCONNECTED",
        hasEncryptedToken: false,
        disconnectedBy: auth.uid,
        correlationId,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    await batch.commit();

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "DISCONNECT_SOCIAL_ACCOUNT",
      targetPath: `social_accounts/${accountId}`,
      metadata: { correlationId },
    });

    return { ok: true, correlationId, accountId, status: "DISCONNECTED" };
  });

  /**
   * 39. Create unified multi-platform social post draft/scheduled entry with mandatory approval gate.
   */
  const createSocialPost = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertGrowthStaff(auth);
    const correlationId = buildCorrelationId("soc_post");
    const {
      title = "",
      baseText = "",
      platforms = [],
      platformOverrides = {},
      mediaRefs = [],
      linkedArticleId = null,
      linkedServiceId = null,
      scheduledForIso = null,
      utm = null,
    } = request.data || {};

    const cleanText = String(baseText || "").trim().slice(0, 5000);
    if (cleanText.length < 5) {
      throw new HttpsError("invalid-argument", "Post content must be at least 5 characters.");
    }
    const targetPlatforms = (Array.isArray(platforms) ? platforms : [])
      .map((p) => String(p).toLowerCase())
      .filter((p) => Boolean(getConnectorById(p)));
    if (targetPlatforms.length === 0) {
      throw new HttpsError("invalid-argument", "Select at least one supported social platform.");
    }

    const postRef = db().collection("social_posts").doc();
    const safeUtm = sanitizeUtm(utm || { source: "social", medium: "organic", campaign: postRef.id });
    const batch = db().batch();

    batch.set(postRef, {
      postId: postRef.id,
      title: String(title || cleanText.slice(0, 60)).trim().slice(0, 120),
      baseText: cleanText,
      platforms: targetPlatforms,
      platformOverrides: typeof platformOverrides === "object" && platformOverrides ? platformOverrides : {},
      mediaRefs: Array.isArray(mediaRefs) ? mediaRefs.slice(0, 10).map((m) => String(m).slice(0, 400)) : [],
      linkedArticleId: linkedArticleId ? String(linkedArticleId).slice(0, 128) : null,
      linkedServiceId: linkedServiceId ? String(linkedServiceId).slice(0, 128) : null,
      scheduledForIso: scheduledForIso ? String(scheduledForIso).slice(0, 40) : null,
      utm: safeUtm,
      status: "PENDING_APPROVAL", // Mandatory human review before public publishing
      createdBy: auth.uid,
      createdByRole: callerRole,
      correlationId,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    for (const pId of targetPlatforms) {
      const targetRef = db().collection("social_post_targets").doc(`${postRef.id}_${pId}`);
      batch.set(targetRef, {
        postId: postRef.id,
        platformId: pId,
        caption: String(platformOverrides?.[pId] || cleanText).slice(0, getConnectorById(pId).maxCaptionLength),
        status: "PENDING_APPROVAL",
        attempts: 0,
        lastError: null,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    await batch.commit();
    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "CREATE_SOCIAL_POST",
      targetPath: `social_posts/${postRef.id}`,
      metadata: { platforms: targetPlatforms, correlationId },
    });

    return { ok: true, correlationId, postId: postRef.id, status: "PENDING_APPROVAL", targets: targetPlatforms };
  });

  /**
   * 40. Approve, queue, or retry social post publishing honestly without faking live publication.
   */
  const approveOrPublishSocialPost = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertCanPublishOrApprove(auth);
    const correlationId = buildCorrelationId("soc_pub");
    const { postId, action = "APPROVE" } = request.data || {};
    if (!isValidId(postId)) throw new HttpsError("invalid-argument", "Invalid postId.");

    const postRef = db().collection("social_posts").doc(postId);
    const postSnap = await postRef.get();
    if (!postSnap.exists) throw new HttpsError("not-found", "Social post not found.");
    const post = postSnap.data();

    const safeAction = String(action).toUpperCase();
    if (safeAction === "REJECT") {
      await postRef.update({ status: "REJECTED", reviewedBy: auth.uid, updatedAt: FieldValue.serverTimestamp() });
      return { ok: true, correlationId, postId, status: "REJECTED" };
    }

    const platformResults = [];
    const batch = db().batch();
    let anyConfigured = false;
    for (const pId of post.platforms || []) {
      const conn = getConnectorById(pId);
      const readiness = conn ? evaluateConnectorReadiness(conn, process.env) : { configured: false, missingEnvKeys: ["UNKNOWN"] };
      if (readiness.configured) anyConfigured = true;
      const targetStatus = readiness.configured ? "QUEUED_FOR_API" : "CONFIGURATION_REQUIRED";
      platformResults.push({ platformId: pId, status: targetStatus, missingEnvKeys: readiness.missingEnvKeys });

      batch.set(
        db().collection("publishing_queue").doc(`${postId}_${pId}`),
        {
          postId,
          platformId: pId,
          status: targetStatus,
          missingEnvKeys: readiness.missingEnvKeys,
          scheduledForIso: post.scheduledForIso || null,
          attempts: FieldValue.increment(1),
          approvedBy: auth.uid,
          correlationId,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
      batch.set(
        db().collection("social_post_targets").doc(`${postId}_${pId}`),
        { status: targetStatus, correlationId, updatedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
    }

    const finalStatus = anyConfigured ? "APPROVED_QUEUED" : "APPROVED_AWAITING_CREDENTIALS";
    batch.update(postRef, {
      status: finalStatus,
      approvedBy: auth.uid,
      approvedAt: FieldValue.serverTimestamp(),
      correlationId,
      updatedAt: FieldValue.serverTimestamp(),
    });
    await batch.commit();

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "APPROVE_SOCIAL_POST",
      targetPath: `social_posts/${postId}`,
      metadata: { finalStatus, platformResults, correlationId },
    });

    return { ok: true, correlationId, postId, status: finalStatus, platformResults };
  });

  /**
   * 41. Secured Webhook ingestion for Meta (WhatsApp/Facebook/Instagram) & Telegram.
   * Verifies HMAC-SHA256 signature / secret token header before recording anything.
   */
  const socialWebhookHandler = onRequest(async (req, res) => {
    const correlationId = buildCorrelationId("wh");
    const provider = String(req.query?.provider || "meta").toLowerCase();

    // Meta / WhatsApp webhook verification handshake (GET)
    if (req.method === "GET") {
      const mode = req.query["hub.mode"];
      const token = req.query["hub.verify_token"];
      const challenge = req.query["hub.challenge"];
      const expected = process.env.WHATSAPP_VERIFY_TOKEN || "";
      if (mode === "subscribe" && expected && token === expected && challenge) {
        res.status(200).send(String(challenge));
        return;
      }
      res.status(403).json({ ok: false, error: "Webhook verification failed." });
      return;
    }

    if (req.method !== "POST") {
      res.status(405).json({ ok: false, error: "Method not allowed." });
      return;
    }

    try {
      if (provider === "telegram") {
        const secretHeader = req.get("X-Telegram-Bot-Api-Secret-Token") || "";
        if (!verifyTelegramSecretHeader(secretHeader, process.env.TELEGRAM_WEBHOOK_SECRET || "")) {
          res.status(401).json({ ok: false, error: "Invalid Telegram webhook secret." });
          return;
        }
      } else {
        const sig = req.get("X-Hub-Signature-256") || "";
        const raw = req.rawBody ? req.rawBody.toString("utf8") : JSON.stringify(req.body || {});
        if (!verifyHmacSignature(raw, sig, process.env.META_APP_SECRET || "")) {
          res.status(401).json({ ok: false, error: "Invalid Meta HMAC webhook signature." });
          return;
        }
      }

      const ref = await db().collection("social_webhooks").add({
        provider,
        correlationId,
        payloadSummary: {
          hasEntry: Boolean(req.body?.entry),
          hasMessage: Boolean(req.body?.message),
          keys: Object.keys(req.body || {}).slice(0, 20),
        },
        processed: false,
        createdAt: FieldValue.serverTimestamp(),
      });
      res.status(200).json({ ok: true, eventId: ref.id, correlationId });
    } catch (_) {
      res.status(500).json({ ok: false, error: "Webhook processing error." });
    }
  });

  /**
   * 42. Nagda CMS — Create/Update/Approve/Archive AR/EN articles linked to services & districts.
   */
  const upsertContentArticle = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertGrowthStaff(auth);
    const correlationId = buildCorrelationId("cms");
    const data = request.data || {};
    const {
      articleId = "",
      titleAr = "",
      titleEn = "",
      bodyAr = "",
      bodyEn = "",
      metaDescriptionAr = "",
      metaDescriptionEn = "",
      category = "دليل الأعطال",
      tags = [],
      keywords = [],
      linkedServiceIds = [],
      linkedDistricts = [],
      mediaUrls = [],
      status = "DRAFT",
      scheduledForIso = null,
    } = data;

    const cleanTitle = String(titleAr || titleEn).trim();
    if (cleanTitle.length < 5) {
      throw new HttpsError("invalid-argument", "Article title must be at least 5 characters.");
    }

    const allowedStatuses = new Set(["DRAFT", "IN_REVIEW", "APPROVED", "SCHEDULED", "PUBLISHED", "ARCHIVED"]);
    const desiredStatus = allowedStatuses.has(String(status).toUpperCase()) ? String(status).toUpperCase() : "DRAFT";
    if (["APPROVED", "SCHEDULED", "PUBLISHED"].includes(desiredStatus)) {
      assertCanPublishOrApprove(auth);
    }

    const ref = isValidId(articleId)
      ? db().collection("content_articles").doc(articleId)
      : db().collection("content_articles").doc();
    const slug = data.slug ? generateSlug(data.slug) : generateSlug(titleEn || titleAr);

    await ref.set(
      {
        articleId: ref.id,
        slug,
        titleAr: String(titleAr || "").trim().slice(0, 180),
        titleEn: String(titleEn || "").trim().slice(0, 180),
        bodyAr: String(bodyAr || "").trim().slice(0, 20000),
        bodyEn: String(bodyEn || "").trim().slice(0, 20000),
        metaDescriptionAr: String(metaDescriptionAr || "").trim().slice(0, 320),
        metaDescriptionEn: String(metaDescriptionEn || "").trim().slice(0, 320),
        category: String(category || "دليل الأعطال").trim().slice(0, 80),
        tags: Array.isArray(tags) ? tags.slice(0, 20).map((t) => String(t).slice(0, 50)) : [],
        keywords: Array.isArray(keywords) ? keywords.slice(0, 25).map((k) => String(k).slice(0, 60)) : [],
        linkedServiceIds: Array.isArray(linkedServiceIds) ? linkedServiceIds.slice(0, 10).map((s) => String(s).slice(0, 60)) : [],
        linkedDistricts: Array.isArray(linkedDistricts) ? linkedDistricts.slice(0, 20).map((d) => String(d).slice(0, 60)) : [],
        mediaUrls: Array.isArray(mediaUrls)
          ? mediaUrls.filter((u) => typeof u === "string" && u.startsWith("https://")).slice(0, 10)
          : [],
        status: desiredStatus,
        requiresHumanReview: true,
        scheduledForIso: scheduledForIso ? String(scheduledForIso).slice(0, 40) : null,
        updatedBy: auth.uid,
        correlationId,
        updatedAt: FieldValue.serverTimestamp(),
        ...(isValidId(articleId) ? {} : { createdAt: FieldValue.serverTimestamp(), createdBy: auth.uid }),
      },
      { merge: true }
    );

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "UPSERT_CONTENT_ARTICLE",
      targetPath: `content_articles/${ref.id}`,
      metadata: { slug, status: desiredStatus, correlationId },
    });

    return { ok: true, correlationId, articleId: ref.id, slug, status: desiredStatus };
  });

  /**
   * 43. AI Content & SEO Assistant (never auto-publishes; returns draft hints, keywords & duplicates).
   */
  const suggestContentAndSeo = onCall(async (request) => {
    const auth = assertSignedIn(request);
    assertGrowthStaff(auth);
    const { title = "", body = "", category = "" } = request.data || {};
    if (String(title).trim().length < 3) {
      throw new HttpsError("invalid-argument", "Provide a topic or article title.");
    }
    const existingSnap = await db().collection("content_articles").limit(40).get();
    const existing = [];
    existingSnap.forEach((doc) => existing.push({ id: doc.id, ...doc.data() }));
    const suggestions = buildContentAssistantSuggestions({ title, body, category, existingArticles: existing });
    return {
      ok: true,
      mode: process.env.GEMINI_API_KEY ? "SERVER_AI_READY" : "RULE_BASED_DRAFT_ASSISTANT",
      suggestions,
    };
  });

  /**
   * 44 & 45. Dynamic sitemap.xml & robots.txt HTTP endpoints.
   */
  const getDynamicSitemapXml = onRequest(async (req, res) => {
    try {
      const baseUrl = req.query?.baseUrl || "https://nagda-egypt.com";
      const snap = await db().collection("content_articles").where("status", "==", "PUBLISHED").limit(200).get();
      const articles = [];
      snap.forEach((doc) => articles.push({ id: doc.id, ...doc.data() }));
      const xml = generateSitemapXml({
        baseUrl,
        services: DEFAULT_SERVICES_CATALOG,
        districts: DEFAULT_DISTRICTS_CATALOG,
        articles: articles.length > 0 ? articles : DEFAULT_SEED_ARTICLES,
      });
      res.set("Content-Type", "application/xml; charset=utf-8").status(200).send(xml);
    } catch (_) {
      res.status(500).send("Unable to generate sitemap.");
    }
  });

  const getRobotsTxt = onRequest(async (req, res) => {
    const baseUrl = req.query?.baseUrl || "https://nagda-egypt.com";
    res.set("Content-Type", "text/plain; charset=utf-8").status(200).send(generateRobotsTxt(baseUrl));
  });

  /**
   * 46. Honest SEO Intelligence Audit (never fabricates Google Search Console metrics).
   */
  const runSeoAudit = onCall(async (request) => {
    const auth = assertSignedIn(request);
    assertGrowthStaff(auth);
    const correlationId = buildCorrelationId("seo");
    const snap = await db().collection("content_articles").limit(200).get();
    const articles = [];
    snap.forEach((doc) => articles.push({ id: doc.id, ...doc.data() }));

    const audit = auditSeoArticles(articles);
    const gscConfigured = Boolean(process.env.GSC_SERVICE_ACCOUNT_JSON && process.env.GSC_SITE_URL);
    const report = {
      source: "LIVE_FIRESTORE_CONTENT_AUDIT",
      correlationId,
      gscStatus: gscConfigured ? "CONNECTED" : "SEARCH_CONSOLE_NOT_CONFIGURED",
      gscMetrics: gscConfigured ? null : { impressions: null, clicks: null, ctr: null, avgPosition: null },
      ...audit,
      generatedAtIso: new Date().toISOString(),
    };
    await db().collection("seo_reports").add({ ...report, createdBy: auth.uid, createdAt: FieldValue.serverTimestamp() });
    return { ok: true, report };
  });

  /**
   * 47. Unified Arabic/English Smart Search & Intent Engine (public HTTP-callable or signed-in).
   */
  const smartSearch = onCall(async (request) => {
    const correlationId = buildCorrelationId("srch");
    const { query = "", district = "", utm = null } = request.data || {};
    if (String(query).trim().length < 2) {
      throw new HttpsError("invalid-argument", "Search query must be at least 2 characters.");
    }

    let articles = DEFAULT_SEED_ARTICLES;
    try {
      const snap = await db().collection("content_articles").where("status", "==", "PUBLISHED").limit(50).get();
      if (!snap.empty) {
        articles = [];
        snap.forEach((doc) => articles.push({ id: doc.id, ...doc.data() }));
      }
    } catch (_) {
      // Fallback safely to bundled seed knowledge articles
    }

    const result = executeSmartSearch({ query, district, articles });
    await db().collection("search_analytics").add({
      normalizedQuery: result.normalizedQuery,
      intent: result.intent,
      recommendedServiceId: result.recommendedServiceId,
      resultCount: result.services.length + result.articles.length,
      utm: sanitizeUtm(utm),
      signedIn: Boolean(request.auth),
      correlationId,
      createdAt: FieldValue.serverTimestamp(),
    });
    return { ok: true, correlationId, ...result };
  });

  /**
   * 48 & 49. Privacy-respecting User Interests & Recommendations (supports explicit opt-out & reset).
   */
  const updateUserInterests = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const { personalizationOptIn = false, followedServices = [], preferredCategories = [], clearAll = false } =
      request.data || {};
    const ref = db().collection("user_interests").doc(auth.uid);

    if (clearAll === true) {
      await ref.set({
        uid: auth.uid,
        personalizationOptIn: false,
        followedServices: [],
        preferredCategories: [],
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { ok: true, cleared: true, personalizationOptIn: false };
    }

    const doc = {
      uid: auth.uid,
      personalizationOptIn: Boolean(personalizationOptIn),
      followedServices: Array.isArray(followedServices) ? followedServices.slice(0, 15).map((s) => String(s).slice(0, 60)) : [],
      preferredCategories: Array.isArray(preferredCategories) ? preferredCategories.slice(0, 15).map((c) => String(c).slice(0, 60)) : [],
      updatedAt: FieldValue.serverTimestamp(),
    };
    await ref.set(doc, { merge: true });
    return { ok: true, ...doc };
  });

  const getRecommendations = onCall(async (request) => {
    const auth = request.auth || null;
    let interests = null;
    if (auth) {
      const snap = await db().collection("user_interests").doc(auth.uid).get();
      if (snap.exists) interests = snap.data();
    }
    let articles = DEFAULT_SEED_ARTICLES;
    const artSnap = await db().collection("content_articles").where("status", "==", "PUBLISHED").limit(30).get();
    if (!artSnap.empty) {
      articles = [];
      artSnap.forEach((doc) => articles.push({ id: doc.id, ...doc.data() }));
    }
    return { ok: true, ...rankRecommendations({ userInterests: interests, articles }) };
  });

  return {
    getSocialConnectorsStatus,
    connectSocialAccount,
    disconnectSocialAccount,
    createSocialPost,
    approveOrPublishSocialPost,
    socialWebhookHandler,
    upsertContentArticle,
    suggestContentAndSeo,
    getDynamicSitemapXml,
    getRobotsTxt,
    runSeoAudit,
    smartSearch,
    updateUserInterests,
    getRecommendations,
  };
}

module.exports = { createGrowthHubHandlers };
