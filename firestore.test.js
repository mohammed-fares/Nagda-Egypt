const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore');

const PROJECT_ID = 'demo-no-project';
const DB_ID = 'ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc';

let testEnv;

before(async () => {
  const hostPort = process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085';
  const [host, portStr] = hostPort.split(':');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host,
      port: Number(portStr),
      databaseId: DB_ID,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function neutralProfile(uid, extra = {}) {
  return {
    userId: uid,
    displayName: 'Test User',
    phone: '01012345678',
    district: 'مدينة نصر',
    preferredRole: 'CUSTOMER',
    rating: 0,
    cancellationCount: 0,
    kycStatus: 'PENDING',
    subscriptionTier: 'NONE',
    walletBalanceEgp: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...extra,
  };
}

function validSosTicket(ticketId, ownerUid, extra = {}) {
  return {
    ticketId,
    ownerUid,
    status: 'NEW',
    customer: { uid: ownerUid, name: 'Mohamed', phone: '01012345678' },
    vehicle: { brandModel: 'Toyota Corolla 2022', plateNumber: 'أ ب ج 123' },
    location: { lat: 30.05, lng: 31.34, address: 'مدينة نصر' },
    finance: { depositAmount: 150, depositStatus: 'LOCKED' },
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...extra,
  };
}

test('Unauthenticated users cannot read or write profiles', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(getDoc(doc(unauthDb, 'users/alice')));
  await assertFails(setDoc(doc(unauthDb, 'users/alice'), neutralProfile('alice')));
});

test('Owner can create neutral profile but cannot self-elevate role/KYC/balance', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  await assertFails(setDoc(doc(aliceDb, 'users/alice'), neutralProfile('alice', { preferredRole: 'ADMIN' })));
  await assertFails(setDoc(doc(aliceDb, 'users/alice'), neutralProfile('alice', { walletBalanceEgp: 5000 })));
  await assertSucceeds(setDoc(doc(aliceDb, 'users/alice'), neutralProfile('alice')));

  // Owner can update displayName/district only
  await assertSucceeds(updateDoc(doc(aliceDb, 'users/alice'), { displayName: 'Alice Updated', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(aliceDb, 'users/alice'), { kycStatus: 'VERIFIED', updatedAt: serverTimestamp() }));
});

test('Reviewer can update kycStatus only; cannot alter role or wallet', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(DB_ID), 'users/tech1'), neutralProfile('tech1', { preferredRole: 'TECHNICIAN' }));
  });
  const reviewerDb = testEnv.authenticatedContext('rev1', { role: 'REVIEWER' }).firestore(DB_ID);
  await assertSucceeds(updateDoc(doc(reviewerDb, 'users/tech1'), { kycStatus: 'VERIFIED', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(reviewerDb, 'users/tech1'), { preferredRole: 'ADMIN', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(reviewerDb, 'users/tech1'), { walletBalanceEgp: 999, updatedAt: serverTimestamp() }));
});

test('SUPER_ADMIN can delete user; regular ADMIN cannot', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(DB_ID), 'users/bob'), neutralProfile('bob'));
  });
  const adminDb = testEnv.authenticatedContext('adm1', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  const superDb = testEnv.authenticatedContext('sup1', { role: 'SUPER_ADMIN', admin: true }).firestore(DB_ID);
  await assertFails(deleteDoc(doc(adminDb, 'users/bob')));
  await assertSucceeds(deleteDoc(doc(superDb, 'users/bob')));
});

test('Wallet ledger is strictly server-only for writes', async () => {
  const aliceDb = testEnv.authenticatedContext('alice').firestore(DB_ID);
  const adminDb = testEnv.authenticatedContext('adm1', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  await assertFails(setDoc(doc(aliceDb, 'users/alice/walletTransactions/tx1'), { title: 'Hack', amountEgp: 500, txType: 'TOPUP', referenceId: 'r1', createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(adminDb, 'users/alice/walletTransactions/tx1'), { title: 'Manual', amountEgp: 500, txType: 'TOPUP', referenceId: 'r1', createdAt: serverTimestamp() }));
});

test('SOS ticket blocks plaintext arrivalOtp on main doc and isolates secrets/arrival from technicians', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const techDb = testEnv.authenticatedContext('tech1', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('ops1', { role: 'OPERATIONS' }).firestore(DB_ID);

  // Plaintext OTP inside main sos_tickets document is REJECTED
  await assertFails(setDoc(doc(aliceDb, 'sos_tickets/t_bad'), validSosTicket('t_bad', 'alice', {
    finance: { depositAmount: 150, depositStatus: 'LOCKED', arrivalOtp: '1234' },
  })));

  // Clean ticket + isolated secrets/arrival SUCCEEDS
  await assertSucceeds(setDoc(doc(aliceDb, 'sos_tickets/t_ok'), validSosTicket('t_ok', 'alice')));
  await assertSucceeds(setDoc(doc(aliceDb, 'sos_tickets/t_ok/secrets/arrival'), {
    ownerUid: 'alice',
    arrivalOtp: '4829',
    createdAt: serverTimestamp(),
  }));

  // Owner & Ops can read secret OTP; verified technician CANNOT read secret OTP!
  await assertSucceeds(getDoc(doc(aliceDb, 'sos_tickets/t_ok/secrets/arrival')));
  await assertSucceeds(getDoc(doc(opsDb, 'sos_tickets/t_ok/secrets/arrival')));
  await assertFails(getDoc(doc(techDb, 'sos_tickets/t_ok/secrets/arrival')));

  // Verified tech can still read the public ticket summary
  await assertSucceeds(getDoc(doc(techDb, 'sos_tickets/t_ok')));
});

test('FCM device tokens and notifications inbox enforce owner scoping', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext('bob', { role: 'CUSTOMER' }).firestore(DB_ID);

  await assertSucceeds(setDoc(doc(aliceDb, 'users/alice/devices/dev_1'), {
    token: 'fcm_token_placeholder_1234567890',
    platform: 'ANDROID',
    role: 'CUSTOMER',
    updatedAt: serverTimestamp(),
  }));
  await assertFails(getDoc(doc(bobDb, 'users/alice/devices/dev_1')));

  // Notifications cannot be created by clients
  await assertFails(setDoc(doc(aliceDb, 'users/alice/notifications/n1'), { title: 'Spoof', read: false }));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(DB_ID), 'users/alice/notifications/n1'), { title: 'Update', body: 'Safe', read: false });
  });
  await assertSucceeds(updateDoc(doc(aliceDb, 'users/alice/notifications/n1'), { read: true, readAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(aliceDb, 'users/alice/notifications/n1'), { title: 'Tampered' }));
});

test('Merchant cloud products/orders/invoices enforce merchant ownership and server-only invoices', async () => {
  const merchantDb = testEnv.authenticatedContext('m1', { role: 'MERCHANT', verified: true }).firestore(DB_ID);
  const buyerDb = testEnv.authenticatedContext('b1', { role: 'CUSTOMER' }).firestore(DB_ID);

  await assertSucceeds(setDoc(doc(merchantDb, 'merchants/m1/products/p1'), {
    name: 'Battery 70A',
    category: 'كهرباء',
    priceEgp: 2450,
    stockQty: 10,
    updatedAt: serverTimestamp(),
  }));
  await assertFails(setDoc(doc(buyerDb, 'merchants/m1/products/p2'), {
    name: 'Fake',
    category: 'كهرباء',
    priceEgp: 10,
    stockQty: 1,
    updatedAt: serverTimestamp(),
  }));
  await assertFails(setDoc(doc(merchantDb, 'merchants/m1/invoices/inv1'), {
    buyerUid: 'b1',
    totalEgp: 2450,
  }));
});

test('Audit logs and contact inquiries are strictly server-only for writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'audit_logs/a1'), { actorUid: 'sys', action: 'TEST', targetPath: 'users/c1', createdAt: serverTimestamp() });
    await setDoc(doc(adminFs, 'contact_inquiries/i1'), { name: 'User', email: 'u@e.com', message: 'Hello world', status: 'NEW', createdAt: serverTimestamp() });
  });

  const customerDb = testEnv.authenticatedContext('audit_cust_1', { role: 'CUSTOMER' }).firestore(DB_ID);
  const supportDb = testEnv.authenticatedContext('audit_supp_1', { role: 'SUPPORT' }).firestore(DB_ID);
  const financeDb = testEnv.authenticatedContext('audit_fin_1', { role: 'FINANCE' }).firestore(DB_ID);

  await assertFails(setDoc(doc(customerDb, 'audit_logs/a2'), { action: 'SPOOF' }));
  await assertFails(getDoc(doc(customerDb, 'audit_logs/a1')));
  await assertFails(setDoc(doc(customerDb, 'contact_inquiries/i2'), { name: 'Spam' }));
  await assertSucceeds(getDoc(doc(financeDb, 'audit_logs/a1')));
  await assertSucceeds(getDoc(doc(supportDb, 'contact_inquiries/i1')));
  await assertFails(getDoc(doc(customerDb, 'contact_inquiries/i1')));
});

test('Marketing campaigns remain Admin-only', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const adminDb = testEnv.authenticatedContext('adm1', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  const camp = {
    topic: 'Winter Check',
    platform: 'Meta',
    campaignType: 'ORGANIC',
    targetDistrict: 'مدينة نصر',
    copyText: 'Copy',
    reelScript: 'Script',
    ctaText: 'Book',
    estimatedRoiTag: 'TBD',
    publishSlot: '8 PM',
    status: 'DRAFT',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  await assertFails(setDoc(doc(aliceDb, 'users/alice/marketingCampaigns/c1'), camp));
  await assertSucceeds(setDoc(doc(adminDb, 'users/alice/marketingCampaigns/c1'), camp));
});

test('Command Center collections allow employee/auditor read, deny customer read and all client writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'org_departments/executive'), { id: 'executive', nameAr: 'الإدارة' });
    await setDoc(doc(adminFs, 'ai_agents/ceo_agent'), { id: 'ceo_agent', role: 'AI_AGENT' });
    await setDoc(doc(adminFs, 'command_orders/cmd1'), { rawCommand: 'test', status: 'NEW' });
    await setDoc(doc(adminFs, 'workflow_tasks/t1'), { status: 'NEW', departmentId: 'executive' });
    await setDoc(doc(adminFs, 'content_items/cnt1'), { title: 'Post', status: 'DRAFT' });
    await setDoc(doc(adminFs, 'approval_requests/app1'), { actionType: 'PAID_ADS_LAUNCH', status: 'PENDING' });
    await setDoc(doc(adminFs, 'social_integrations/facebook_pages'), { status: 'CONFIGURATION_REQUIRED' });
    await setDoc(doc(adminFs, 'legal_risk_cases/r1'), { severity: 'HIGH', title: 'Dispute' });
  });

  const custDb = testEnv.authenticatedContext('cc_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const empDb = testEnv.authenticatedContext('cc_emp', { role: 'EMPLOYEE' }).firestore(DB_ID);
  const audDb = testEnv.authenticatedContext('cc_aud', { role: 'AUDITOR' }).firestore(DB_ID);
  const ownerDb = testEnv.authenticatedContext('cc_owner', { role: 'OWNER', admin: true }).firestore(DB_ID);

  // Customer denied everywhere in Command Center
  await assertFails(getDoc(doc(custDb, 'org_departments/executive')));
  await assertFails(getDoc(doc(custDb, 'ai_agents/ceo_agent')));
  await assertFails(getDoc(doc(custDb, 'command_orders/cmd1')));
  await assertFails(getDoc(doc(custDb, 'workflow_tasks/t1')));
  await assertFails(getDoc(doc(custDb, 'approval_requests/app1')));
  await assertFails(getDoc(doc(custDb, 'legal_risk_cases/r1')));

  // Employee reads operational Command Center docs, denied sensitive approvals/legal
  await assertSucceeds(getDoc(doc(empDb, 'org_departments/executive')));
  await assertSucceeds(getDoc(doc(empDb, 'ai_agents/ceo_agent')));
  await assertSucceeds(getDoc(doc(empDb, 'command_orders/cmd1')));
  await assertSucceeds(getDoc(doc(empDb, 'workflow_tasks/t1')));
  await assertSucceeds(getDoc(doc(empDb, 'content_items/cnt1')));
  await assertFails(getDoc(doc(empDb, 'approval_requests/app1')));
  await assertFails(getDoc(doc(empDb, 'social_integrations/facebook_pages')));
  await assertFails(getDoc(doc(empDb, 'legal_risk_cases/r1')));

  // Auditor can read approvals, social integrations & legal risk cases
  await assertSucceeds(getDoc(doc(audDb, 'approval_requests/app1')));
  await assertSucceeds(getDoc(doc(audDb, 'social_integrations/facebook_pages')));
  await assertSucceeds(getDoc(doc(audDb, 'legal_risk_cases/r1')));

  // Even OWNER cannot write directly from client (must go through audited Cloud Functions)
  await assertFails(setDoc(doc(ownerDb, 'org_departments/hack'), { id: 'hack' }));
  await assertFails(setDoc(doc(ownerDb, 'ai_agents/hack_agent'), { id: 'hack_agent' }));
  await assertFails(setDoc(doc(ownerDb, 'approval_requests/app2'), { status: 'APPROVED' }));
  await assertFails(setDoc(doc(ownerDb, 'legal_risk_cases/r2'), { title: 'Spoof' }));
});

test('device_commands allows only target device EXECUTED/FAILED ack and blocks payload tampering', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'device_commands/dc1'), {
      targetUid: 'dev_user_1',
      commandType: 'SYNC_DATA',
      status: 'QUEUED',
    });
  });

  const targetDb = testEnv.authenticatedContext('dev_user_1', { role: 'CUSTOMER' }).firestore(DB_ID);
  const otherDb = testEnv.authenticatedContext('dev_user_2', { role: 'CUSTOMER' }).firestore(DB_ID);

  // Other user cannot read or update
  await assertFails(getDoc(doc(otherDb, 'device_commands/dc1')));
  await assertFails(updateDoc(doc(otherDb, 'device_commands/dc1'), { status: 'EXECUTED' }));

  // Target device cannot create, delete, alter commandType, or set arbitrary status
  await assertFails(setDoc(doc(targetDb, 'device_commands/dc_spoof'), { targetUid: 'dev_user_1', commandType: 'SYNC_DATA' }));
  await assertFails(updateDoc(doc(targetDb, 'device_commands/dc1'), { commandType: 'OPEN_CAMERA', status: 'EXECUTED' }));
  await assertFails(updateDoc(doc(targetDb, 'device_commands/dc1'), { status: 'APPROVED' }));

  // Target device can acknowledge EXECUTED + resultMessage + executedAt
  await assertSucceeds(updateDoc(doc(targetDb, 'device_commands/dc1'), {
    status: 'EXECUTED',
    resultMessage: 'Synced successfully',
    executedAt: serverTimestamp(),
  }));
});

test('app_remote_config/global allows signed-in read and blocks all client writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'app_remote_config/global'), {
      maintenanceMode: false,
      minSupportedVersion: '1.0',
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  const aliceDb = testEnv.authenticatedContext('rc_alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const ownerDb = testEnv.authenticatedContext('rc_owner', { role: 'OWNER', admin: true }).firestore(DB_ID);

  await assertFails(getDoc(doc(unauthDb, 'app_remote_config/global')));
  await assertSucceeds(getDoc(doc(aliceDb, 'app_remote_config/global')));
  await assertFails(updateDoc(doc(aliceDb, 'app_remote_config/global'), { maintenanceMode: true }));
  await assertFails(updateDoc(doc(ownerDb, 'app_remote_config/global'), { maintenanceMode: true }));
});

test('AI_AGENT cannot delete users, read private OTP secrets, or elevate privileges', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'users/vic1'), neutralProfile('vic1'));
    await setDoc(doc(adminFs, 'sos_tickets/t_sec/secrets/arrival'), {
      ownerUid: 'vic1',
      arrivalOtp: '9981',
      createdAt: serverTimestamp(),
    });
  });

  const agentDb = testEnv.authenticatedContext('agent_ceo', { role: 'AI_AGENT' }).firestore(DB_ID);
  await assertFails(deleteDoc(doc(agentDb, 'users/vic1')));
  await assertFails(getDoc(doc(agentDb, 'sos_tickets/t_sec/secrets/arrival')));
  await assertFails(updateDoc(doc(agentDb, 'users/vic1'), { preferredRole: 'OWNER', updatedAt: serverTimestamp() }));
  await assertFails(getDoc(doc(agentDb, 'approval_requests/app1')));
});

test('Shared sos_tickets/{ticketId}/messages isolates chat to owner + assigned verified tech + ops and blocks spoofing', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'sos_tickets/t_chat'), validSosTicket('t_chat', 'chat_cust', {
      status: 'ASSIGNED',
      assignedTechUid: 'chat_tech_ok',
    }));
  });

  const ownerDb = testEnv.authenticatedContext('chat_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const assignedTechDb = testEnv.authenticatedContext('chat_tech_ok', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const otherTechDb = testEnv.authenticatedContext('chat_tech_other', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const otherCustDb = testEnv.authenticatedContext('chat_cust_other', { role: 'CUSTOMER' }).firestore(DB_ID);

  // Owner sends valid message
  await assertSucceeds(setDoc(doc(ownerDb, 'sos_tickets/t_chat/messages/m1'), {
    messageId: 'm1',
    ticketId: 't_chat',
    senderUid: 'chat_cust',
    senderRole: 'CUSTOMER',
    text: 'أنا في انتظارك بجوار البنزينة',
    messageType: 'TEXT',
    flaggedFraud: false,
    createdAt: serverTimestamp(),
  }));

  // Assigned verified tech reads & replies
  await assertSucceeds(getDoc(doc(assignedTechDb, 'sos_tickets/t_chat/messages/m1')));
  await assertSucceeds(setDoc(doc(assignedTechDb, 'sos_tickets/t_chat/messages/m2'), {
    messageId: 'm2',
    ticketId: 't_chat',
    senderUid: 'chat_tech_ok',
    senderRole: 'TECHNICIAN',
    text: 'وصلت إلى الشارع الرئيسي',
    messageType: 'TEXT',
    flaggedFraud: false,
    createdAt: serverTimestamp(),
  }));

  // Unassigned tech & unrelated customer CANNOT read or write chat
  await assertFails(getDoc(doc(otherTechDb, 'sos_tickets/t_chat/messages/m1')));
  await assertFails(getDoc(doc(otherCustDb, 'sos_tickets/t_chat/messages/m1')));
  await assertFails(setDoc(doc(otherTechDb, 'sos_tickets/t_chat/messages/m_bad'), {
    messageId: 'm_bad',
    ticketId: 't_chat',
    senderUid: 'chat_tech_other',
    senderRole: 'TECHNICIAN',
    text: 'Spoof attempt',
    messageType: 'TEXT',
    flaggedFraud: false,
    createdAt: serverTimestamp(),
  }));

  // Owner CANNOT spoof senderRole or senderUid
  await assertFails(setDoc(doc(ownerDb, 'sos_tickets/t_chat/messages/m_spoof'), {
    messageId: 'm_spoof',
    ticketId: 't_chat',
    senderUid: 'chat_cust',
    senderRole: 'ADMIN',
    text: 'I am admin',
    messageType: 'TEXT',
    flaggedFraud: false,
    createdAt: serverTimestamp(),
  }));

  // Messages cannot be deleted
  await assertFails(deleteDoc(doc(ownerDb, 'sos_tickets/t_chat/messages/m1')));
});

test('kyc_submissions enforces UNDER_REVIEW creation only and blocks self-approval', async () => {
  const techDb = testEnv.authenticatedContext('kyc_tech1', { role: 'CUSTOMER' }).firestore(DB_ID);
  const revDb = testEnv.authenticatedContext('kyc_rev1', { role: 'REVIEWER' }).firestore(DB_ID);

  // Cannot self-approve VERIFIED
  await assertFails(setDoc(doc(techDb, 'kyc_submissions/kyc_tech1'), {
    uid: 'kyc_tech1',
    professionalId: 'ID-987654',
    specialties: ['بطارية'],
    districts: ['مدينة نصر'],
    status: 'VERIFIED',
    submittedAt: serverTimestamp(),
  }));

  // Valid UNDER_REVIEW submission succeeds
  await assertSucceeds(setDoc(doc(techDb, 'kyc_submissions/kyc_tech1'), {
    uid: 'kyc_tech1',
    professionalId: 'ID-987654',
    specialties: ['بطارية'],
    districts: ['مدينة نصر'],
    status: 'UNDER_REVIEW',
    submittedAt: serverTimestamp(),
  }));

  // Owner cannot update or delete after submission; reviewer can read
  await assertFails(updateDoc(doc(techDb, 'kyc_submissions/kyc_tech1'), { status: 'VERIFIED' }));
  await assertSucceeds(getDoc(doc(revDb, 'kyc_submissions/kyc_tech1')));
});

test('payments and invoices are strictly server-only writes and scoped to participants', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'invoices/inv_1'), {
      invoiceId: 'inv_1',
      ticketId: 't_inv',
      customerUid: 'inv_cust',
      technicianUid: 'inv_tech',
      totalEgp: 500,
    });
  });

  const custDb = testEnv.authenticatedContext('inv_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const techDb = testEnv.authenticatedContext('inv_tech', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const strangerDb = testEnv.authenticatedContext('inv_other', { role: 'CUSTOMER' }).firestore(DB_ID);

  await assertSucceeds(getDoc(doc(custDb, 'invoices/inv_1')));
  await assertSucceeds(getDoc(doc(techDb, 'invoices/inv_1')));
  await assertFails(getDoc(doc(strangerDb, 'invoices/inv_1')));
  await assertFails(setDoc(doc(custDb, 'payments/pay_1'), { payerUid: 'inv_cust', amountEgp: 500 }));
  await assertFails(setDoc(doc(techDb, 'invoices/inv_2'), { customerUid: 'inv_cust', totalEgp: 999 }));
});

test('phone_identities, active_sos_locks, and sos_waitlist enforce server-only writes and scoped reads', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'phone_identities/p201012345678'), {
      e164: '+201012345678',
      uid: 'p_owner',
      accountRole: 'CUSTOMER',
    });
    await setDoc(doc(adminFs, 'active_sos_locks/p_owner'), {
      ownerUid: 'p_owner',
      activeTicketId: 't_wait1',
      status: 'WAITING',
    });
    await setDoc(doc(adminFs, 'sos_waitlist/t_wait1'), {
      ticketId: 't_wait1',
      ownerUid: 'p_owner',
      status: 'WAITING',
    });
    await setDoc(doc(adminFs, 'sos_tickets/t_wait1'), validSosTicket('t_wait1', 'p_owner', { status: 'WAITING' }));
  });

  const ownerDb = testEnv.authenticatedContext('p_owner', { role: 'CUSTOMER' }).firestore(DB_ID);
  const otherDb = testEnv.authenticatedContext('p_other', { role: 'CUSTOMER' }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('p_ops', { role: 'OPERATIONS' }).firestore(DB_ID);

  await assertSucceeds(getDoc(doc(ownerDb, 'phone_identities/p201012345678')));
  await assertFails(getDoc(doc(otherDb, 'phone_identities/p201012345678')));
  await assertFails(setDoc(doc(ownerDb, 'phone_identities/p201099999999'), { e164: '+201099999999', uid: 'p_owner' }));

  await assertSucceeds(getDoc(doc(ownerDb, 'active_sos_locks/p_owner')));
  await assertFails(getDoc(doc(otherDb, 'active_sos_locks/p_owner')));
  await assertFails(deleteDoc(doc(ownerDb, 'active_sos_locks/p_owner')));

  await assertSucceeds(getDoc(doc(ownerDb, 'sos_waitlist/t_wait1')));
  await assertSucceeds(getDoc(doc(opsDb, 'sos_waitlist/t_wait1')));
  await assertFails(getDoc(doc(otherDb, 'sos_waitlist/t_wait1')));

  // Owner can cancel from WAITING
  await assertSucceeds(updateDoc(doc(ownerDb, 'sos_tickets/t_wait1'), {
    status: 'CANCELLED',
    updatedAt: serverTimestamp(),
  }));
});

test('inventory_ledger and sandbox collections are strictly isolated and server-written', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'inventory_ledger/led_1'), {
      merchantId: 'merch_1',
      productId: 'p1',
      deltaQty: -2,
    });
    await setDoc(doc(adminFs, 'sandbox_accounts/virt_1'), {
      isVirtual: true,
      environment: 'SANDBOX',
      virtualRole: 'TECHNICIAN',
    });
    await setDoc(doc(adminFs, 'sandbox_events/ev_1'), {
      isVirtual: true,
      environment: 'SANDBOX',
      scenario: 'BUSY_TECHNICIAN_WAITLIST',
    });
  });

  const merchDb = testEnv.authenticatedContext('merch_1', { role: 'MERCHANT', verified: true }).firestore(DB_ID);
  const custDb = testEnv.authenticatedContext('cust_1', { role: 'CUSTOMER' }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('ops_1', { role: 'OPERATIONS' }).firestore(DB_ID);
  const audDb = testEnv.authenticatedContext('aud_1', { role: 'AUDITOR' }).firestore(DB_ID);

  await assertSucceeds(getDoc(doc(merchDb, 'inventory_ledger/led_1')));
  await assertFails(getDoc(doc(custDb, 'inventory_ledger/led_1')));
  await assertFails(setDoc(doc(merchDb, 'inventory_ledger/led_2'), { merchantId: 'merch_1', deltaQty: 100 }));

  // Sandbox MUST be invisible to real customers & merchants
  await assertFails(getDoc(doc(custDb, 'sandbox_accounts/virt_1')));
  await assertFails(getDoc(doc(merchDb, 'sandbox_events/ev_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'sandbox_accounts/virt_1')));
  await assertSucceeds(getDoc(doc(audDb, 'sandbox_events/ev_1')));
  await assertFails(setDoc(doc(opsDb, 'sandbox_events/ev_2'), { environment: 'SANDBOX' }));
});

test('system_settings configs readable by signed-in users, config_versions accessible to CONTENT_MANAGER, zero client writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'system_settings/dispatch_config'), { version: 1, maxTotalWaitSec: 900 });
    await setDoc(doc(adminFs, 'system_settings/pricing_config'), { version: 1, baseDispatchFeeEgp: 150 });
    await setDoc(doc(adminFs, 'system_settings/brand_config'), { version: 1, dynamic: { wordmarkAr: 'نجدة مصر' } });
    await setDoc(doc(adminFs, 'config_versions/brand_config_v1'), { settingId: 'brand_config', version: 1 });
  });

  const custDb = testEnv.authenticatedContext('cfg_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const contentDb = testEnv.authenticatedContext('cfg_cm', { role: 'CONTENT_MANAGER' }).firestore(DB_ID);

  await assertSucceeds(getDoc(doc(custDb, 'system_settings/dispatch_config')));
  await assertSucceeds(getDoc(doc(custDb, 'system_settings/pricing_config')));
  await assertSucceeds(getDoc(doc(custDb, 'system_settings/brand_config')));
  await assertFails(setDoc(doc(custDb, 'system_settings/pricing_config'), { baseDispatchFeeEgp: 1 }));

  await assertFails(getDoc(doc(custDb, 'config_versions/brand_config_v1')));
  await assertSucceeds(getDoc(doc(contentDb, 'config_versions/brand_config_v1')));
  await assertFails(setDoc(doc(contentDb, 'system_settings/brand_config'), { version: 2 }));
});

test('Virtual Users, Simulation Scenarios, Demo Orders strictly isolated from real users and server-only writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'virtual_users/vu_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false, simulationRole: 'CUSTOMER' });
    await setDoc(doc(adminFs, 'virtual_user_sessions/vs_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false });
    await setDoc(doc(adminFs, 'simulation_scenarios/scn_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false, scenarioType: 'SOS_REQUEST' });
    await setDoc(doc(adminFs, 'simulation_schedules/sched_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false });
    await setDoc(doc(adminFs, 'simulation_events/sev_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false });
    await setDoc(doc(adminFs, 'simulation_audit_logs/sal_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false });
    await setDoc(doc(adminFs, 'merchant_demo_orders/mdo_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false, demoLabel: 'DEMO' });
    await setDoc(doc(adminFs, 'technician_demo_jobs/tdj_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false, demoLabel: 'DEMO' });
    await setDoc(doc(adminFs, 'customer_demo_requests/cdr_1'), { isSimulation: true, environment: 'SANDBOX', realTransaction: false, demoLabel: 'DEMO' });
  });

  const custDb = testEnv.authenticatedContext('sim_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const techDb = testEnv.authenticatedContext('sim_tech', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const merchDb = testEnv.authenticatedContext('sim_merch', { role: 'MERCHANT', verified: true }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('sim_ops', { role: 'OPERATIONS' }).firestore(DB_ID);
  const audDb = testEnv.authenticatedContext('sim_aud', { role: 'AUDITOR' }).firestore(DB_ID);
  const ownerDb = testEnv.authenticatedContext('sim_owner', { role: 'OWNER', admin: true }).firestore(DB_ID);

  // Real users must NEVER see or mutate sandbox/demo collections
  await assertFails(getDoc(doc(custDb, 'virtual_users/vu_1')));
  await assertFails(getDoc(doc(techDb, 'technician_demo_jobs/tdj_1')));
  await assertFails(getDoc(doc(merchDb, 'merchant_demo_orders/mdo_1')));
  await assertFails(getDoc(doc(custDb, 'customer_demo_requests/cdr_1')));
  await assertFails(getDoc(doc(custDb, 'simulation_scenarios/scn_1')));
  await assertFails(getDoc(doc(custDb, 'simulation_events/sev_1')));

  // Ops & Auditor can inspect simulation collections read-only
  await assertSucceeds(getDoc(doc(opsDb, 'virtual_users/vu_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'simulation_scenarios/scn_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'merchant_demo_orders/mdo_1')));
  await assertSucceeds(getDoc(doc(audDb, 'simulation_audit_logs/sal_1')));
  await assertSucceeds(getDoc(doc(audDb, 'virtual_user_sessions/vs_1')));

  // Even OWNER cannot bypass Cloud Functions with direct client writes
  await assertFails(setDoc(doc(ownerDb, 'virtual_users/vu_hack'), { isSimulation: true }));
  await assertFails(setDoc(doc(ownerDb, 'simulation_scenarios/scn_hack'), { isSimulation: true }));
  await assertFails(setDoc(doc(ownerDb, 'merchant_demo_orders/mdo_hack'), { isSimulation: true }));
  await assertFails(setDoc(doc(ownerDb, 'simulation_audit_logs/sal_hack'), { isSimulation: true }));
});

test('Operations escalations, contact logs, notes, and demand_gaps enforce RBAC reads and server-only writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'service_escalations/esc_1'), { escalationId: 'esc_1', escalationStatus: 'NEW' });
    await setDoc(doc(adminFs, 'operations_assignments/asg_1'), { escalationId: 'esc_1', assignedAgentUid: 'ops_a' });
    await setDoc(doc(adminFs, 'operations_contact_logs/cl_1'), { escalationId: 'esc_1', channel: 'PHONE_CALL' });
    await setDoc(doc(adminFs, 'operations_notes/nt_1'), { escalationId: 'esc_1', noteText: 'Checking area' });
    await setDoc(doc(adminFs, 'demand_gaps/dg_1'), { gapType: 'PRODUCT_OUT_OF_STOCK', itemOrService: 'Alternator' });
  });

  const custDb = testEnv.authenticatedContext('esc_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const supportDb = testEnv.authenticatedContext('esc_sup', { role: 'SUPPORT' }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('esc_ops', { role: 'OPERATIONS' }).firestore(DB_ID);
  const finDb = testEnv.authenticatedContext('esc_fin', { role: 'FINANCE' }).firestore(DB_ID);

  // Customers cannot read or write internal escalation records or demand gaps
  await assertFails(getDoc(doc(custDb, 'service_escalations/esc_1')));
  await assertFails(getDoc(doc(custDb, 'operations_contact_logs/cl_1')));
  await assertFails(getDoc(doc(custDb, 'demand_gaps/dg_1')));
  await assertFails(setDoc(doc(custDb, 'service_escalations/esc_spoof'), { escalationStatus: 'RESOLVED' }));
  await assertFails(setDoc(doc(custDb, 'demand_gaps/dg_spoof'), { itemOrService: 'Fake' }));

  // Support/Ops can read escalations & contact logs; Ops/Finance can read demand_gaps
  await assertSucceeds(getDoc(doc(supportDb, 'service_escalations/esc_1')));
  await assertSucceeds(getDoc(doc(supportDb, 'operations_contact_logs/cl_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'operations_assignments/asg_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'operations_notes/nt_1')));
  await assertSucceeds(getDoc(doc(finDb, 'demand_gaps/dg_1')));

  // Direct client writes blocked even for Ops
  await assertFails(updateDoc(doc(opsDb, 'service_escalations/esc_1'), { escalationStatus: 'CLOSED' }));
  await assertFails(setDoc(doc(opsDb, 'operations_contact_logs/cl_2'), { channel: 'PHONE_CALL' }));
});

test('operational_reports allows Admin/Ops/Auditor read, denies Customer read, and blocks all client writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'operational_reports/rep_1'), {
      reportId: 'rep_1',
      reportType: 'DAILY_SUMMARY',
      createdAt: serverTimestamp(),
    });
  });

  const custDb = testEnv.authenticatedContext('rep_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const adminDb = testEnv.authenticatedContext('rep_admin', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('rep_ops', { role: 'OPERATIONS' }).firestore(DB_ID);
  const audDb = testEnv.authenticatedContext('rep_aud', { role: 'AUDITOR' }).firestore(DB_ID);

  await assertFails(getDoc(doc(custDb, 'operational_reports/rep_1')));
  await assertSucceeds(getDoc(doc(adminDb, 'operational_reports/rep_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'operational_reports/rep_1')));
  await assertSucceeds(getDoc(doc(audDb, 'operational_reports/rep_1')));

  await assertFails(setDoc(doc(adminDb, 'operational_reports/rep_2'), { reportType: 'SPOOF' }));
  await assertFails(updateDoc(doc(opsDb, 'operational_reports/rep_1'), { reportType: 'TAMPERED' }));
  await assertFails(deleteDoc(doc(audDb, 'operational_reports/rep_1')));
});

test('SLA incidents, delay cases, penalties, compensations enforce RBAC scoping and whatsapp_otp_challenges blocks all client access', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'late_arrival_incidents/inc_1'), { ticketId: 't1', technicianUid: 'sla_tech', excuseStatus: 'NONE' });
    await setDoc(doc(adminFs, 'delay_support_cases/delay_1'), { ticketId: 't1', customerUid: 'sla_cust', status: 'OPEN' });
    await setDoc(doc(adminFs, 'technician_penalties/pen_1'), { technicianUid: 'sla_tech', amountEgp: 50 });
    await setDoc(doc(adminFs, 'customer_compensations/comp_1'), { customerUid: 'sla_cust', amountEgp: 100 });
    await setDoc(doc(adminFs, 'whatsapp_otp_challenges/wa_1'), { uid: 'sla_cust', otpHash: 'secret' });
  });

  const custDb = testEnv.authenticatedContext('sla_cust', { role: 'CUSTOMER' }).firestore(DB_ID);
  const techDb = testEnv.authenticatedContext('sla_tech', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const otherDb = testEnv.authenticatedContext('sla_other', { role: 'CUSTOMER' }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('sla_ops', { role: 'OPERATIONS' }).firestore(DB_ID);
  const ownerDb = testEnv.authenticatedContext('sla_owner', { role: 'OWNER', admin: true }).firestore(DB_ID);

  // Scoped participant reads
  await assertSucceeds(getDoc(doc(techDb, 'late_arrival_incidents/inc_1')));
  await assertSucceeds(getDoc(doc(techDb, 'technician_penalties/pen_1')));
  await assertFails(getDoc(doc(otherDb, 'technician_penalties/pen_1')));
  await assertSucceeds(getDoc(doc(custDb, 'delay_support_cases/delay_1')));
  await assertSucceeds(getDoc(doc(custDb, 'customer_compensations/comp_1')));
  await assertFails(getDoc(doc(otherDb, 'customer_compensations/comp_1')));
  await assertSucceeds(getDoc(doc(opsDb, 'late_arrival_incidents/inc_1')));

  // Direct client writes strictly denied even for OWNER
  await assertFails(setDoc(doc(ownerDb, 'technician_penalties/pen_2'), { amountEgp: 100 }));
  await assertFails(setDoc(doc(ownerDb, 'customer_compensations/comp_2'), { amountEgp: 100 }));

  // WhatsApp OTP challenges strictly inaccessible to ALL clients including OWNER
  await assertFails(getDoc(doc(custDb, 'whatsapp_otp_challenges/wa_1')));
  await assertFails(getDoc(doc(ownerDb, 'whatsapp_otp_challenges/wa_1')));
  await assertFails(setDoc(doc(custDb, 'whatsapp_otp_challenges/wa_2'), { otpHash: 'hack' }));
});


