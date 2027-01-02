import { useEffect, useMemo, useState } from "react";
import { onAuthStateChanged, signInWithEmailAndPassword, signOut, type User } from "firebase/auth";
import { collection, limit, onSnapshot, orderBy, query, type DocumentData } from "firebase/firestore";
import { httpsCallable } from "firebase/functions";
import { MapContainer, TileLayer, CircleMarker, Popup } from "react-leaflet";
import { Activity, BadgeCheck, Banknote, Bell, BriefcaseBusiness, ChartNoAxesCombined, CircleHelp, ClipboardList, LogOut, MapPinned, Megaphone, MessageSquare, Search, Settings, ShieldCheck, Users, Wrench } from "lucide-react";
import { auth, db, functions } from "./firebase";

type Ticket = DocumentData & { id: string };
type Section = "overview" | "sos" | "people" | "approvals" | "orders" | "wallets" | "marketing" | "settings";
const nav: { id: Section; label: string; icon: typeof Activity }[] = [
  { id: "overview", label: "نظرة عامة", icon: ChartNoAxesCombined },
  { id: "sos", label: "غرفة عمليات النجدة", icon: MapPinned },
  { id: "people", label: "العملاء والفنيون والتجار", icon: Users },
  { id: "approvals", label: "المراجعة والموافقات", icon: BadgeCheck },
  { id: "orders", label: "الطلبات والمحادثات", icon: MessageSquare },
  { id: "wallets", label: "المحافظ والمدفوعات", icon: Banknote },
  { id: "marketing", label: "التسويق والحملات", icon: Megaphone },
  { id: "settings", label: "إعدادات النظام", icon: Settings }
];

type LoginProps = Readonly<{ onLogin: (email: string, password: string) => void; error: string; busy: boolean }>;
function Login({ onLogin, error, busy }: Readonly<LoginProps>) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  return <main className="login-shell"><form className="login-card" onSubmit={(e) => { e.preventDefault(); onLogin(email, password); }}>
    <div className="brand-mark">N</div><p className="eyebrow">NAGDA EGYPT</p><h1>بوابة الإدارة</h1><p className="muted">دخول آمن للموظفين والمسؤولين المعتمدين</p>
    <label>البريد الإلكتروني<input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} required /></label>
    <label>كلمة المرور<input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required /></label>
    {error && <p className="error">{error}</p>}<button type="submit" className="primary full" disabled={busy}>{busy ? "جارٍ التحقق…" : "تسجيل الدخول"}</button>
    <small>لا يوجد تسجيل ذاتي من هذه البوابة. تُمنح صلاحيات الإدارة من جهة موثوقة فقط.</small>
  </form></main>;
}

function fmtDate(value: unknown) {
  if (!value) return "—";
  const date = typeof (value as { toDate?: () => Date })?.toDate === "function" ? (value as {toDate: () => Date}).toDate() : new Date(value as string | number);
  return Number.isNaN(date.getTime()) ? "—" : date.toLocaleString("ar-EG");
}
function coords(t: Ticket): [number, number] | null {
  const lat = Number(t.latitude ?? t.location?.latitude ?? t.location?.lat);
  const lng = Number(t.longitude ?? t.location?.longitude ?? t.location?.lng);
  return Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180 ? [lat, lng] : null;
}

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [isAdmin, setIsAdmin] = useState(false);
  const [loginError, setLoginError] = useState("");
  const [busy, setBusy] = useState(false);
  const [section, setSection] = useState<Section>("overview");
  const [tickets, setTickets] = useState<Ticket[]>([]);
  const [people, setPeople] = useState<DocumentData[]>([]);
  const [dataError, setDataError] = useState("");
  const [search, setSearch] = useState("");
  const [campaign, setCampaign] = useState({ platform: "META", topic: "", targetSegment: "CAIRO" });
  const [actionMessage, setActionMessage] = useState("");

  useEffect(() => onAuthStateChanged(auth, async (next) => {
    setUser(next);
    if (!next) { setIsAdmin(false); setAuthReady(true); return; }
    try {
      const token = await next.getIdTokenResult(true);
      setIsAdmin(token.claims.admin === true || token.claims.role === "ADMIN");
    } catch { setIsAdmin(false); }
    setAuthReady(true);
  }), []);

  useEffect(() => {
    if (!user || !isAdmin) return;
    const stopTickets = onSnapshot(query(collection(db, "sos_tickets"), orderBy("createdAt", "desc"), limit(150)),
      (snap) => { setTickets(snap.docs.map((d) => ({ id: d.id, ...d.data() }))); setDataError(""); },
      (error) => setDataError("تعذر تحميل بلاغات النجدة: " + error.message));
    const stopPeople = onSnapshot(query(collection(db, "users"), limit(200)),
      (snap) => setPeople(snap.docs.map((d) => ({ id: d.id, ...d.data() }))),
      (error) => setDataError((old) => old || "تعذر تحميل المستخدمين: " + error.message));
    return () => { stopTickets(); stopPeople(); };
  }, [user, isAdmin]);

  const activeTickets = useMemo(() => tickets.filter((t) => !["COMPLETED", "CANCELLED"].includes(String(t.status || "").toUpperCase())), [tickets]);
  const pendingPeople = useMemo(() => people.filter((p) => ["PENDING", "UNDER_REVIEW"].includes(String(p.kycStatus || "").toUpperCase())), [people]);
  const filteredPeople = people.filter((p) => [p.displayName, p.phone, p.district, p.preferredRole].some((v) => String(v || "").toLowerCase().includes(search.toLowerCase())));

  async function login(email: string, password: string) {
    setBusy(true); setLoginError("");
    try {
      const credential = await signInWithEmailAndPassword(auth, email, password);
      const token = await credential.user.getIdTokenResult(true);
      if (!(token.claims.admin === true || token.claims.role === "ADMIN")) {
        await signOut(auth);
        setLoginError("هذا الحساب لا يحمل صلاحية ADMIN المعتمدة.");
      }
    } catch (e) { setLoginError(e instanceof Error ? e.message : "تعذر تسجيل الدخول."); }
    finally { setBusy(false); }
  }
  async function runCampaign() {
    setActionMessage("جارٍ إرسال الطلب…");
    try {
      const call = httpsCallable(functions, "dispatchMarketingCampaign");
      const result = await call(campaign);
      setActionMessage(JSON.stringify(result.data));
    } catch (e) { setActionMessage(e instanceof Error ? e.message : "فشل تنفيذ الطلب"); }
  }

  if (!authReady) return <div className="loading">جارٍ تهيئة بوابة الإدارة…</div>;
  if (!user || !isAdmin) return <Login onLogin={login} error={loginError || (user ? "الحساب غير مخوّل للوصول إلى لوحة الإدارة." : "")} busy={busy} />;

  return <div className="app-shell">
    <aside className="sidebar"><div className="sidebar-brand"><div className="brand-mark small">N</div><div><b>NAGDA EGYPT</b><span>ADMIN CONSOLE</span></div></div>
      <div className="side-caption">مساحة العمل</div>{nav.map((item) => { const Icon = item.icon; return <button type="button" key={item.id} className={"nav-item " + (section === item.id ? "selected" : "")} onClick={() => setSection(item.id)}><Icon size={18}/><span>{item.label}</span></button>; })}
      <div className="sidebar-bottom"><div className="admin-chip"><ShieldCheck size={18}/><span><b>مسؤول معتمد</b><small>{user.email}</small></span></div><button type="button" className="nav-item logout" onClick={() => signOut(auth)}><LogOut size={18}/> تسجيل الخروج</button></div>
    </aside>
    <main className="main-area"><header className="topbar"><div><p className="eyebrow">مركز التحكم التشغيلي</p><h1>{nav.find((n) => n.id === section)?.label}</h1></div><div className="top-actions"><span className="live-pill"><i/> اتصال مباشر</span><button type="button" className="icon-button" title="التنبيهات"><Bell size={18}/></button><div className="avatar">A</div></div></header>
      {dataError && <div className="notice warning">{dataError}</div>}
      {section === "overview" && <><section className="stats-grid">
        <Stat icon={Activity} label="بلاغات نشطة" value={activeTickets.length} tone="orange"/>
        <Stat icon={ClipboardList} label="إجمالي البلاغات المحمّلة" value={tickets.length} tone="blue"/>
        <Stat icon={Users} label="حسابات محمّلة" value={people.length} tone="purple"/>
        <Stat icon={BadgeCheck} label="طلبات مراجعة" value={pendingPeople.length} tone="green"/>
      </section><div className="content-grid"><section className="panel"><PanelTitle title="غرفة العمليات" sub="آخر البلاغات الواردة من قاعدة البيانات" action="عرض الكل" onAction={() => setSection("sos")}/><TicketList tickets={tickets.slice(0, 6)}/></section><section className="panel"><PanelTitle title="حالة المنظومة" sub="اتصال Firebase وبيانات التشغيل"/><div className="system-row"><span className="status-dot"/> Firebase Authentication <b>متصل</b></div><div className="system-row"><span className="status-dot"/> Firestore <b>متصل</b></div><div className="system-row"><span className="status-dot"/> Cloud Functions <b>جاهز للاستدعاء</b></div><p className="hint">الحالة تعكس اتصال الواجهة بالخدمات، ولا تعني أن بوابات الدفع أو مزودي الإعلانات مفعّلون.</p></section></div></>}
      {section === "sos" && <section className="panel"><PanelTitle title="خريطة بلاغات النجدة" sub="المواقع التي تحتوي على إحداثيات صالحة فقط"/><div className="map-wrap"><MapContainer center={[30.0444,31.2357]} zoom={10} scrollWheelZoom><TileLayer attribution='&copy; OpenStreetMap' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"/>{activeTickets.filter(coords).map((t) => <CircleMarker key={t.id} center={coords(t)!} radius={9} pathOptions={{color:"#f97316",fillOpacity:.8}}><Popup><b>بلاغ #{t.id.slice(-6)}</b><br/>{String(t.status || "—")}<br/>{String(t.district || "—")}<br/>{fmtDate(t.createdAt)}</Popup></CircleMarker>)}</MapContainer></div><p className="hint">عدد البلاغات النشطة ذات الإحداثيات: {activeTickets.filter(coords).length}. لا تُعرض مواقع تقديرية أو غير متاحة.</p><TicketList tickets={activeTickets.slice(0, 12)}/></section>}
      {section === "people" && <section className="panel"><PanelTitle title="إدارة الحسابات" sub="بيانات المستخدمين المتاحة وفق قواعد Firestore"/><div className="search-box"><Search size={17}/><input placeholder="بحث بالاسم أو الهاتف أو المنطقة أو الدور" value={search} onChange={(e) => setSearch(e.target.value)}/></div><div className="table-wrap"><table><thead><tr><th>الاسم</th><th>الهاتف</th><th>المنطقة</th><th>الدور</th><th>حالة التحقق</th></tr></thead><tbody>{filteredPeople.map((p) => <tr key={p.id}><td>{String(p.displayName || "—")}</td><td>{String(p.phone || "—")}</td><td>{String(p.district || "—")}</td><td>{String(p.preferredRole || "CUSTOMER")}</td><td><span className="tag">{String(p.kycStatus || "PENDING")}</span></td></tr>)}</tbody></table></div></section>}
      {section === "approvals" && <section className="panel"><PanelTitle title="المراجعة والموافقات" sub="الحسابات التي تتطلب مراجعة KYC"/><div className="notice">هذه النسخة تعرض الحالات المسجلة في users. اعتماد الهوية أو تغيير الدور لن يُفعّل قبل ربط مستندات التحقق ومسار موافقة خادمي موثق.</div><div className="table-wrap"><table><thead><tr><th>الاسم</th><th>الدور المطلوب</th><th>الحالة</th><th>UID</th></tr></thead><tbody>{pendingPeople.map((p) => <tr key={p.id}><td>{String(p.displayName || "—")}</td><td>{String(p.preferredRole || "—")}</td><td><span className="tag pending">{String(p.kycStatus)}</span></td><td className="mono">{String(p.id)}</td></tr>)}</tbody></table></div></section>}
      {section === "orders" && <section className="panel"><PanelTitle title="الطلبات والمحادثات" sub="ملخص الطلبات المرتبطة ببلاغات النجدة"/><TicketList tickets={tickets}/><div className="notice">لم يتم ربط صندوق المحادثات بعد؛ نحتاج تثبيت مسار مجموعة الرسائل الفعلي في Firestore قبل عرض أو تعديل المحادثات.</div></section>}
      {section === "wallets" && <section className="panel"><PanelTitle title="المحافظ والمدفوعات" sub="عرض آمن دون تعديل أرصدة من المتصفح"/><div className="notice warning">العمليات المالية لا تُنفّذ من الواجهة مباشرة. المتاح حاليًا في Cloud Functions يتضمن طلب السحب والتحقق من الوصول وتحرير العربون وفق شروط الخادم. لا يوجد في هذه الشاشة اعتماد صرف يدوي أو تعديل رصيد.</div><p className="hint">سيتم توصيل سجل الحركات بعد تأكيد بنية walletTransactions ومخطط الطلبات المالية الفعلي.</p></section>}
      {section === "marketing" && <section className="panel form-panel"><PanelTitle title="إرسال حملة تسويقية" sub="استدعاء dispatchMarketingCampaign مع التحقق من صلاحية المسؤول"/><label>المنصة<select value={campaign.platform} onChange={(e) => setCampaign({...campaign, platform:e.target.value})}><option value="META">Meta</option><option value="GOOGLE">Google</option><option value="TIKTOK">TikTok</option></select></label><label>موضوع الحملة<input value={campaign.topic} onChange={(e) => setCampaign({...campaign, topic:e.target.value})} placeholder="مثال: فحص السيارة قبل السفر"/></label><label>الشريحة المستهدفة<input value={campaign.targetSegment} onChange={(e) => setCampaign({...campaign, targetSegment:e.target.value})}/></label><button type="button" className="primary" disabled={!campaign.topic.trim()} onClick={runCampaign}>إرسال إلى Cloud Function</button>{actionMessage && <p className="hint">{actionMessage}</p>}<p className="hint">الإرسال الفعلي يعتمد على إعداد مفاتيح مزود الإعلانات داخل بيئة Functions.</p></section>}
      {section === "settings" && <section className="panel"><PanelTitle title="إعدادات النظام" sub="إعدادات مركز الإدارة"/><div className="notice warning">إعدادات Android الحالية مثل مهلة الاستجابة وطرق الدفع محفوظة محليًا عبر SharedPreferences؛ لذلك لا تتزامن تلقائيًا مع المتصفح. يلزم نقل الإعدادات المعتمدة إلى system_settings عبر Cloud Functions قبل إتاحة تعديلها هنا.</div><div className="system-row"><Settings size={18}/> قاعدة البيانات <b>Firestore</b></div><div className="system-row"><Wrench size={18}/> الخادم <b>Cloud Functions</b></div><div className="system-row"><BriefcaseBusiness size={18}/> المشروع <b>ai-studio-android</b></div></section>}
      <footer> Nagda Egypt Admin · واجهة تشغيلية مستقلة · {new Date().getFullYear()}</footer>
    </main>
  </div>;
}

type StatProps = Readonly<{ icon: typeof Activity; label: string; value: number; tone: string }>;
function Stat({icon: Icon,label,value,tone}: Readonly<StatProps>) { return <div className="stat-card"><div className={"stat-icon "+tone}><Icon size={20}/></div><div><span>{label}</span><strong>{value.toLocaleString("ar-EG")}</strong></div></div>; }
type PanelTitleProps = Readonly<{ title: string; sub: string; action?: string; onAction?: () => void }>;
function PanelTitle({title,sub,action,onAction}: Readonly<PanelTitleProps>) { return <div className="panel-title"><div><h2>{title}</h2><p>{sub}</p></div>{action && <button type="button" className="text-button" onClick={onAction}>{action}</button>}</div>; }
type TicketListProps = Readonly<{ tickets: Ticket[] }>;
function TicketList({tickets}: Readonly<TicketListProps>) { return <div className="ticket-list">{tickets.length ? tickets.map((t) => <div className="ticket-row" key={t.id}><div className="ticket-icon"><CircleHelp size={18}/></div><div className="ticket-info"><b>بلاغ #{t.id.slice(-6)} · {String(t.district || t.location?.district || "منطقة غير محددة")}</b><small>{String(t.faultCategory || t.description || "طلب نجدة")} · {fmtDate(t.createdAt)}</small></div><span className={"tag "+(String(t.status).includes("SEARCH")?"pending":"")}>{String(t.status || "—")}</span></div>) : <div className="empty-state">لا توجد بلاغات في البيانات المحمّلة حاليًا.</div>}</div>; }
