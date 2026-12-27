# RBAC PERMISSION MATRIX — Nagda Egypt (نجدة مصر)

جميع التحققات تُفرض في **Firestore Security Rules (`firestore.rules`)** وفي **Cloud Functions** — لا يُعتمد أبداً على إخفاء الأزرار في الواجهة.

## الأدوار المدعومة (16 دوراً في `firestore.rules` و `functions/index.js`)
`OWNER`, `SUPER_ADMIN`, `EXECUTIVE_MANAGER`, `ADMIN`, `DEPARTMENT_MANAGER`, `OPERATIONS`, `SUPPORT`, `FINANCE`, `REVIEWER`, `CONTENT_MANAGER`, `EMPLOYEE`, `AUDITOR`, `AI_AGENT`, `TECHNICIAN`, `MERCHANT`, `CUSTOMER`.

| المورد / الإجراء | CUSTOMER | TECHNICIAN (verified) | MERCHANT (verified) | SUPPORT | OPERATIONS | FINANCE | REVIEWER | AUDITOR | ADMIN / OWNER |
|---|---|---|---|---|---|---|---|---|---|
| `users/{uid}` (قراءة الذات) | R/W محدود | R/W محدود | R/W محدود | — | — | — | R + KYC | R | R/W (حذف SUPER_ADMIN فقط) |
| `sos_tickets` (عام) | ملكية | R للمتاحة/المعيّنة | — | R | R/W محدود | R | — | — | R/W |
| `sos_tickets/*/secrets/arrival` (OTP) | ملكية | **ممنوع** | **ممنوع** | **ممنوع** | R | — | — | — | R |
| `merchants/*/products` | R | R | ملكية R/W | — | — | — | — | — | R/W |
| `inventory_ledger` | **ممنوع** | **ممنوع** | ملكية R | — | R | R | — | R | R (كتابة خادم فقط) |
| `service_escalations` & `operations_contact_logs` | **ممنوع** | **ممنوع** | **ممنوع** | R | R + Functions | — | — | R | R + Functions |
| `demand_gaps` | **ممنوع** | **ممنوع** | **ممنوع** | — | R + Functions | R | — | R | R + Functions |
| `virtual_users` / `simulation_*` / `*_demo_*` | **ممنوع** | **ممنوع** | **ممنوع** | **ممنوع** | R + Functions | **ممنوع** | **ممنوع** | R | R + Functions |
| `audit_logs` | **ممنوع** | **ممنوع** | **ممنوع** | R | R | R | R | R | R (كتابة خادم فقط) |
| `approval_requests` (قرار) | **ممنوع** | **ممنوع** | **ممنوع** | — | — | — | — | R | قرار عبر `OWNER`/`SUPER_ADMIN` |
| `AI_AGENT` | ممنوع حذف مستخدمين، قراءة OTP، تعديل الأدوار، أو الوصول للموافقات (`firestore.test.js`). |

## فصل الصلاحيات
مناطق `virtual_users`, `simulation_*`, و `service_escalations` مغلقة تماماً أمام الكتابة المباشرة حتى للـ `OWNER` (`allow write: if false;`). كل تغيير يمر عبر Cloud Functions ويوثق في `audit_logs` / `simulation_audit_logs`.
