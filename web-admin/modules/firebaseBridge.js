/**
 * Dynamic Firebase Web SDK v12 bridge.
 * Strictly loads Firebase only when window.NAGDA_FIREBASE_CONFIG provides real apiKey & appId.
 * Never fabricates data or bypasses Auth / RBAC.
 */
window.NAGDA_FIREBASE = (function () {
  let state = {
    configured: false,
    initialized: false,
    auth: null,
    db: null,
    functions: null,
    user: null,
    role: null,
    modAuth: null,
    modFs: null,
    modFn: null,
    config: null,
    initError: null,
  };

  function hasRealConfig() {
    const cfg = window.NAGDA_FIREBASE_CONFIG;
    return Boolean(cfg && cfg.apiKey && cfg.appId && cfg.projectId);
  }

  async function init(onAuthChanged) {
    state.configured = hasRealConfig();
    if (!state.configured) {
      return state;
    }
    try {
      const cfg = window.NAGDA_FIREBASE_CONFIG;
      state.config = cfg;
      const [modApp, modAuth, modFs, modFn] = await Promise.all([
        import("https://www.gstatic.com/firebasejs/12.1.0/firebase-app.js"),
        import("https://www.gstatic.com/firebasejs/12.1.0/firebase-auth.js"),
        import("https://www.gstatic.com/firebasejs/12.1.0/firebase-firestore.js"),
        import("https://www.gstatic.com/firebasejs/12.1.0/firebase-functions.js"),
      ]);
      const app = modApp.getApps().length ? modApp.getApps()[0] : modApp.initializeApp(cfg);
      state.auth = modAuth.getAuth(app);
      state.db = cfg.databaseId ? modFs.getFirestore(app, cfg.databaseId) : modFs.getFirestore(app);
      state.functions = modFn.getFunctions(app, cfg.functionsRegion || "us-central1");
      state.modAuth = modAuth;
      state.modFs = modFs;
      state.modFn = modFn;
      state.initialized = true;

      modAuth.onAuthStateChanged(state.auth, async (user) => {
        state.user = user || null;
        state.role = null;
        if (user) {
          try {
            const tokenRes = await user.getIdTokenResult(true);
            state.role =
              tokenRes.claims?.role ||
              (tokenRes.claims?.admin ? "ADMIN" : "CUSTOMER");
          } catch (_) {
            state.role = "CUSTOMER";
          }
        }
        if (typeof onAuthChanged === "function") onAuthChanged(state);
      });
    } catch (err) {
      state.initError = err?.message || String(err);
    }
    return state;
  }

  async function signInWithGoogle() {
    if (!state.initialized) throw new Error("Firebase is not configured.");
    const provider = new state.modAuth.GoogleAuthProvider();
    return state.modAuth.signInWithPopup(state.auth, provider);
  }

  async function signOut() {
    if (!state.initialized) return;
    return state.modAuth.signOut(state.auth);
  }

  async function callFn(name, payload = {}) {
    if (!state.initialized || !state.user) {
      throw new Error("Sign in with an authorized Firebase account first.");
    }
    const fn = state.modFn.httpsCallable(state.functions, name);
    const res = await fn(payload);
    return res.data;
  }

  async function fetchCollection(collectionName, maxDocs = 50, orderField = "createdAt") {
    if (!state.initialized || !state.user) return [];
    const col = state.modFs.collection(state.db, collectionName);
    let snap;
    try {
      const q = state.modFs.query(col, state.modFs.orderBy(orderField, "desc"), state.modFs.limit(maxDocs));
      snap = await state.modFs.getDocs(q);
    } catch (_) {
      const q = state.modFs.query(col, state.modFs.limit(maxDocs));
      snap = await state.modFs.getDocs(q);
    }
    const rows = [];
    snap.forEach((doc) => rows.push({ id: doc.id, ...doc.data() }));
    return rows;
  }

  async function fetchDoc(path) {
    if (!state.initialized || !state.user) return null;
    const ref = state.modFs.doc(state.db, path);
    const snap = await state.modFs.getDoc(ref);
    return snap.exists() ? { id: snap.id, ...snap.data() } : null;
  }

  function isLive() {
    return Boolean(state.initialized && state.user);
  }

  return { init, signInWithGoogle, signOut, callFn, fetchCollection, fetchDoc, isLive, getState: () => state };
})();
