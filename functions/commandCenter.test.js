const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  COMMAND_ROLES,
  WORKFLOW_STATUSES,
  DEFAULT_DEPARTMENTS,
  DEFAULT_AI_AGENTS,
  SOCIAL_PLATFORMS,
  analyzeArabicCommand,
  canTransitionWorkflow,
  approvalGateAllowsTransition,
  isSafeDeviceCommand,
  isOwnerRole,
} = require("./commandEngine");

test("Catalog contains 8 departments, 8 AI agents, 7 social platforms, and 7 workflow statuses", () => {
  assert.equal(DEFAULT_DEPARTMENTS.length, 8);
  assert.equal(DEFAULT_AI_AGENTS.length, 8);
  assert.equal(SOCIAL_PLATFORMS.length, 7);
  assert.equal(WORKFLOW_STATUSES.length, 7);
  assert.ok(DEFAULT_AI_AGENTS.some((a) => a.id === "ceo_agent"));
  assert.ok(COMMAND_ROLES.has("OWNER"));
  assert.ok(COMMAND_ROLES.has("AI_AGENT"));
  assert.ok(COMMAND_ROLES.has("AUDITOR"));
});

test("Arabic executive command routes across multiple departments accurately", () => {
  const res = analyzeArabicCommand(
    "حلل أداء الفنيين والعملاء في مدينة نصر واقترح حملة تسويق ومحتوى ريلز"
  );
  const depts = res.delegatedUnits.map((u) => u.departmentId);
  assert.ok(depts.includes("operations"));
  assert.ok(depts.includes("customer_intel"));
  assert.ok(depts.includes("marketing"));
  assert.ok(depts.includes("design_creative"));
  assert.equal(res.requiresApproval, false);
  assert.ok(res.planSteps.length >= 4);
});

test("High-impact Arabic & English commands automatically require OWNER approval", () => {
  const prod = analyzeArabicCommand("نشر تحديث جديد على الإنتاج deploy production");
  assert.equal(prod.requiresApproval, true);
  assert.ok(prod.approvalTypes.includes("DEPLOY_PRODUCTION"));

  const rules = analyzeArabicCommand("تعديل قواعد firestore.rules وصلاحيات rbac");
  assert.equal(rules.requiresApproval, true);
  assert.ok(rules.approvalTypes.includes("CHANGE_FIRESTORE_RULES"));
  assert.ok(rules.approvalTypes.includes("CHANGE_SYSTEM_PERMISSIONS"));

  const ads = analyzeArabicCommand("إطلاق حملة إعلان مدفوعة بميزانية جديدة");
  assert.equal(ads.requiresApproval, true);
  assert.ok(ads.approvalTypes.includes("PAID_ADS_LAUNCH"));

  const del = analyzeArabicCommand("حذف بيانات حساب عميل نهائياً");
  assert.equal(del.requiresApproval, true);
  assert.ok(del.approvalTypes.includes("DELETE_DATA"));

  const fin = analyzeArabicCommand("تنفيذ سحب وتحويل مالي فوري للمحفظة");
  assert.equal(fin.requiresApproval, true);
  assert.ok(fin.approvalTypes.includes("FINANCIAL_EXECUTION"));

  const push = analyzeArabicCommand("إرسال إشعار جماعي لكل العملاء bulk push");
  assert.equal(push.requiresApproval, true);
  assert.ok(push.approvalTypes.includes("BULK_PUSH_CAMPAIGN"));
});

test("Broad/unmatched command falls back safely to executive + operations", () => {
  const res = analyzeArabicCommand("أعد لي ملخص سريع للوضع اليوم");
  assert.equal(res.primaryDepartment, "executive");
  assert.equal(res.delegatedUnits.length, 2);
  assert.equal(res.requiresApproval, false);
});

test("Empty command throws explicit error", () => {
  assert.throws(() => analyzeArabicCommand("   "), /cannot be empty/i);
});

test("Workflow state machine enforces valid transitions and blocks terminal reversals", () => {
  assert.equal(canTransitionWorkflow("NEW", "ASSIGNED"), true);
  assert.equal(canTransitionWorkflow("ASSIGNED", "IN_PROGRESS"), true);
  assert.equal(canTransitionWorkflow("IN_PROGRESS", "WAITING_APPROVAL"), true);
  assert.equal(canTransitionWorkflow("WAITING_APPROVAL", "COMPLETED"), true);
  assert.equal(canTransitionWorkflow("FAILED", "ASSIGNED"), true);

  // Blocked transitions
  assert.equal(canTransitionWorkflow("COMPLETED", "IN_PROGRESS"), false);
  assert.equal(canTransitionWorkflow("CANCELLED", "NEW"), false);
  assert.equal(canTransitionWorkflow("NEW", "COMPLETED"), false);
});

test("Safe device command allowlist strictly blocks covert surveillance commands", () => {
  assert.equal(isSafeDeviceCommand("SYNC_DATA"), true);
  assert.equal(isSafeDeviceCommand("REFRESH_CONFIG"), true);
  assert.equal(isSafeDeviceCommand("SHOW_MAINTENANCE"), true);
  assert.equal(isSafeDeviceCommand("PING_STATUS"), true);

  // Covert / invasive commands must be rejected
  assert.equal(isSafeDeviceCommand("OPEN_CAMERA"), false);
  assert.equal(isSafeDeviceCommand("RECORD_AUDIO"), false);
  assert.equal(isSafeDeviceCommand("READ_FILES"), false);
  assert.equal(isSafeDeviceCommand("SILENT_GPS_TRACK"), false);
  assert.equal(isSafeDeviceCommand("EXFILTRATE_CONTACTS"), false);
});

test("Only OWNER and SUPER_ADMIN satisfy isOwnerRole gate", () => {
  assert.equal(isOwnerRole("OWNER"), true);
  assert.equal(isOwnerRole("SUPER_ADMIN"), true);
  assert.equal(isOwnerRole("EXECUTIVE_MANAGER"), false);
  assert.equal(isOwnerRole("DEPARTMENT_MANAGER"), false);
  assert.equal(isOwnerRole("ADMIN"), false);
  assert.equal(isOwnerRole("AI_AGENT"), false);
  assert.equal(isOwnerRole("EMPLOYEE"), false);
});

test("Waiting-approval tasks cannot advance until every owner approval is approved", () => {
  assert.equal(approvalGateAllowsTransition("WAITING_APPROVAL", "IN_PROGRESS", ["PENDING"]), false);
  assert.equal(approvalGateAllowsTransition("WAITING_APPROVAL", "COMPLETED", ["APPROVED", "REJECTED"]), false);
  assert.equal(approvalGateAllowsTransition("WAITING_APPROVAL", "IN_PROGRESS", ["APPROVED", "APPROVED"]), true);
  assert.equal(approvalGateAllowsTransition("WAITING_APPROVAL", "CANCELLED", ["PENDING"]), true);
  assert.equal(approvalGateAllowsTransition("ASSIGNED", "IN_PROGRESS", []), true);
});
