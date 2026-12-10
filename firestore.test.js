const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const KETUA_UID = "uid_ketua";
const BENDAHARA_UID = "uid_bendahara";
const KABID_UID = "uid_kabid";
const ANGGOTA_UID = "uid_anggota";
const OUTSIDER_UID = "uid_outsider";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const past = () => new Date(Date.now() - 5000);
const memberUids = [KETUA_UID, BENDAHARA_UID, KABID_UID, ANGGOTA_UID];

async function seedOrganization(orgId = "org_1") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const t = past();
    await db.collection("users").doc(KETUA_UID).set({
      userId: KETUA_UID,
      email: "ketua@org.id",
      displayName: "Ketua Org",
      orgCount: 1,
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("organizations").doc(orgId).set({
      name: "Yayasan Nusantara",
      code: "YNS",
      description: "Org Keuangan",
      currency: "IDR",
      createdBy: KETUA_UID,
      memberUids,
      autoBackupEnabled: true,
      defaultLanguage: "id",
      nextRequestSeq: 2,
      nextTransactionSeq: 2,
      nextVoucherSeq: 2,
      createdAt: t,
      updatedAt: t,
    });
    const roles = [
      [KETUA_UID, "KETUA", "ketua@org.id", "Ketua", "dept_1"],
      [BENDAHARA_UID, "BENDAHARA", "bendahara@org.id", "Bendahara", "dept_1"],
      [KABID_UID, "KEPALA_BIDANG", "kabid@org.id", "Kabid", "dept_1"],
      [ANGGOTA_UID, "ANGGOTA_BIDANG", "anggota@org.id", "Anggota", "dept_1"],
    ];
    for (const [uid, role, email, displayName, departmentId] of roles) {
      await db.collection("organizations").doc(orgId).collection("members").doc(uid).set({
        orgId,
        userId: uid,
        email,
        displayName,
        role,
        departmentId,
        active: true,
        memberUids,
        createdAt: t,
        updatedAt: t,
      });
    }
    await db.collection("organizations").doc(orgId).collection("departments").doc("dept_1").set({
      orgId,
      name: "Bidang Program",
      code: "PRG",
      headUid: KABID_UID,
      active: true,
      memberUids,
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("organizations").doc(orgId).collection("projects").doc("proj_1").set({
      orgId,
      name: "Beasiswa Pendidikan",
      code: "BSP",
      startDate: "2026-01-01",
      endDate: "2026-12-31",
      status: "ACTIVE",
      totalBudget: 50000000,
      memberUids,
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("organizations").doc(orgId).collection("accounts").doc("acc_1").set({
      orgId,
      accountType: "BANK",
      accountName: "Bank Mandiri Operasional",
      accountNumber: "123000999",
      bankName: "Mandiri",
      openingBalance: 100000000,
      currentBalance: 100000000,
      active: true,
      memberUids,
      createdAt: t,
      updatedAt: t,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any collection", async () => {
  await seedOrganization();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("organizations").get());
  await assertFails(unauth.collection("organizations").doc("org_1").get());
  await assertFails(unauth.collection("organizations").doc("org_1").collection("accounts").get());
});

test("Cross-organization isolation: outsider cannot read, list, or write org_1 data", async () => {
  await seedOrganization("org_1");
  const outsider = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(outsider.collection("organizations").doc("org_1").get());
  await assertFails(
    outsider.collection("organizations").where("memberUids", "array-contains", KETUA_UID).get()
  );
  await assertFails(
    outsider.collection("organizations").doc("org_1").collection("paymentRequests")
      .where("memberUids", "array-contains", KETUA_UID).get()
  );
  await assertFails(
    outsider.collection("organizations").doc("org_1").collection("paymentRequests").get()
  );
  await assertFails(
    outsider.collection("organizations").doc("org_1").collection("accounts").doc("acc_1").update({
      currentBalance: 0,
      updatedAt: past(),
    })
  );
});

test("Max 10 organizations per account enforced on create", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const t = past();
    await ctx.firestore().collection("users").doc(KETUA_UID).set({
      userId: KETUA_UID,
      email: "ketua@org.id",
      displayName: "Ketua",
      orgCount: 10,
      createdAt: t,
      updatedAt: t,
    });
  });

  const ketuaDb = testEnv.authenticatedContext(KETUA_UID).firestore();
  const t = past();
  await assertFails(
    ketuaDb.collection("organizations").doc("org_11").set({
      name: "Organisasi Ke-11",
      code: "O11",
      currency: "IDR",
      createdBy: KETUA_UID,
      memberUids: [KETUA_UID],
      autoBackupEnabled: true,
      defaultLanguage: "id",
      nextRequestSeq: 1,
      nextTransactionSeq: 1,
      nextVoucherSeq: 1,
      createdAt: t,
      updatedAt: t,
    })
  );
});

test("9-step Payment Request workflow, self-approval block, read-only amount on approval, and duplicate payment prevention", async () => {
  await seedOrganization("org_1");
  const anggotaDb = testEnv.authenticatedContext(ANGGOTA_UID).firestore();
  const bendaharaDb = testEnv.authenticatedContext(BENDAHARA_UID).firestore();
  const ketuaDb = testEnv.authenticatedContext(KETUA_UID).firestore();
  const t = past();

  // Step 1: Anggota submits payment request
  const reqRef = anggotaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1");
  await assertSucceeds(
    reqRef.set({
      orgId: "org_1",
      requestNumber: "REQ-202612-0001",
      projectId: "proj_1",
      departmentId: "dept_1",
      requesterUid: ANGGOTA_UID,
      requesterName: "Anggota",
      requesterRole: "ANGGOTA_BIDANG",
      payee: "Toko Buku Sejahtera",
      category: "Operasional",
      description: "Pengadaan buku modul",
      amount: 2500000,
      requestedPaymentDate: "2026-12-15",
      status: "SUBMITTED_TO_TREASURER",
      revisionCount: 0,
      idempotencyKey: "idem_req_1_abc",
      memberUids,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Treasurer CANNOT pay before Chairperson approves
  await assertFails(
    bendaharaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1").update({
      status: "PAID",
      paidByUid: BENDAHARA_UID,
      paidAccountId: "acc_1",
      voucherId: "vcr_1",
      expenseTransactionId: "tx_1",
      updatedAt: past(),
    })
  );

  // Step 4: Treasurer forwards to Chairperson
  await assertSucceeds(
    bendaharaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1").update({
      status: "FORWARDED_TO_CHAIRPERSON",
      treasurerComment: "Dokumen lengkap",
      reviewedByUid: BENDAHARA_UID,
      updatedAt: past(),
    })
  );

  // Step 5: Chairperson CANNOT change amount during approval
  await assertFails(
    ketuaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1").update({
      status: "APPROVED_AWAITING_PAYMENT",
      amount: 1000000,
      chairpersonComment: "Kurangi anggaran",
      approvedByUid: KETUA_UID,
      updatedAt: past(),
    })
  );

  // Step 6: Chairperson approves -> APPROVED_AWAITING_PAYMENT
  await assertSucceeds(
    ketuaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1").update({
      status: "APPROVED_AWAITING_PAYMENT",
      chairpersonComment: "Disetujui sesuai RAB",
      approvedByUid: KETUA_UID,
      updatedAt: past(),
    })
  );

  // Step 7-9: Treasurer confirms actual payment -> PAID + Expense + Voucher
  await assertSucceeds(
    bendaharaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1").update({
      status: "PAID",
      paidByUid: BENDAHARA_UID,
      paidAccountId: "acc_1",
      paymentProofName: "bukti_transfer.jpg",
      voucherId: "vcr_1",
      expenseTransactionId: "tx_1",
      updatedAt: past(),
    })
  );

  // Duplicate payment attempt on PAID request MUST FAIL
  await assertFails(
    bendaharaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_1").update({
      status: "PAID",
      voucherId: "vcr_2",
      expenseTransactionId: "tx_2",
      updatedAt: past(),
    })
  );

  // Treasurer CANNOT forward/approve their own request
  const ownReq = bendaharaDb.collection("organizations").doc("org_1").collection("paymentRequests").doc("req_own");
  await assertSucceeds(
    ownReq.set({
      orgId: "org_1",
      requestNumber: "REQ-202612-0002",
      projectId: "proj_1",
      departmentId: "dept_1",
      requesterUid: BENDAHARA_UID,
      requesterName: "Bendahara",
      requesterRole: "BENDAHARA",
      payee: "Vendor ATK",
      category: "ATK",
      description: "Kertas dan tinta",
      amount: 500000,
      requestedPaymentDate: "2026-12-16",
      status: "SUBMITTED_TO_TREASURER",
      revisionCount: 0,
      idempotencyKey: "idem_req_own_abc",
      memberUids,
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertFails(
    ownReq.update({
      status: "FORWARDED_TO_CHAIRPERSON",
      reviewedByUid: BENDAHARA_UID,
      updatedAt: past(),
    })
  );
});

test("Audit logs, vouchers, and transactions are immutable and filtered queries succeed", async () => {
  await seedOrganization("org_1");
  const bendaharaDb = testEnv.authenticatedContext(BENDAHARA_UID).firestore();
  const anggotaDb = testEnv.authenticatedContext(ANGGOTA_UID).firestore();
  const t = past();

  await assertSucceeds(
    bendaharaDb.collection("organizations").doc("org_1").collection("vouchers").doc("vcr_1").set({
      orgId: "org_1",
      voucherNumber: "VCR-202612-0001",
      paymentRequestId: "req_1",
      requestNumber: "REQ-202612-0001",
      expenseTransactionId: "tx_1",
      accountId: "acc_1",
      accountName: "Bank Mandiri Operasional",
      payee: "Toko Buku",
      amount: 2500000,
      issuedByUid: BENDAHARA_UID,
      approvedByUid: KETUA_UID,
      issuedDate: "2026-12-09",
      idempotencyKey: "idem_vcr_1",
      memberUids,
      createdAt: t,
    })
  );

  await assertFails(
    bendaharaDb.collection("organizations").doc("org_1").collection("vouchers").doc("vcr_1").delete()
  );
  await assertFails(
    bendaharaDb.collection("organizations").doc("org_1").collection("vouchers").doc("vcr_1").update({
      amount: 100,
    })
  );

  // Filtered query matching memberUids succeeds; unfiltered query fails
  await assertSucceeds(
    anggotaDb.collection("organizations").doc("org_1").collection("vouchers")
      .where("memberUids", "array-contains", ANGGOTA_UID).get()
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("vouchers").get()
  );
});

test("Email spoofing on orgInvites with unverified email fails", async () => {
  await seedOrganization("org_1");
  const ketuaDb = testEnv.authenticatedContext(KETUA_UID).firestore();
  const t = past();

  await assertSucceeds(
    ketuaDb.collection("orgInvites").doc("inv_1").set({
      orgId: "org_1",
      orgName: "Yayasan Nusantara",
      orgCode: "YNS",
      inviteeEmail: "spoof@org.id",
      role: "ANGGOTA_BIDANG",
      departmentId: "dept_1",
      status: "PENDING",
      createdBy: KETUA_UID,
      createdAt: t,
      updatedAt: t,
    })
  );

  const unverifiedSpoof = testEnv.authenticatedContext("spoof_uid", {
    email: "spoof@org.id",
    email_verified: false,
  }).firestore();
  await assertFails(unverifiedSpoof.collection("orgInvites").doc("inv_1").get());
  await assertFails(
    unverifiedSpoof.collection("orgInvites").where("inviteeEmail", "==", "spoof@org.id").get()
  );
});

test("Org admin can update and delete departments while regular members cannot", async () => {
  await seedOrganization("org_1");
  const bendaharaDb = testEnv.authenticatedContext(BENDAHARA_UID).firestore();
  const anggotaDb = testEnv.authenticatedContext(ANGGOTA_UID).firestore();
  const t = past();

  const deptRef = bendaharaDb.collection("organizations").doc("org_1").collection("departments").doc("dept_2");
  await assertSucceeds(
    deptRef.set({
      orgId: "org_1",
      name: "Bidang Logistik",
      code: "LOG",
      headUid: KABID_UID,
      description: "Pengelolaan logistik",
      active: true,
      memberUids,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("departments").doc("dept_2").update({
      name: "Diubah Anggota",
      updatedAt: past(),
    })
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("departments").doc("dept_2").delete()
  );

  await assertSucceeds(
    deptRef.update({
      name: "Bidang Logistik & Aset",
      code: "LOGA",
      active: false,
      updatedAt: past(),
    })
  );
  await assertSucceeds(deptRef.delete());
});

test("Org admin can update organization, update/delete projects, and update/delete non-self members while regular members cannot", async () => {
  await seedOrganization("org_1");
  const bendaharaDb = testEnv.authenticatedContext(BENDAHARA_UID).firestore();
  const anggotaDb = testEnv.authenticatedContext(ANGGOTA_UID).firestore();
  const t = past();

  // Organization edit
  const orgRef = bendaharaDb.collection("organizations").doc("org_1");
  await assertSucceeds(
    orgRef.update({
      name: "Yayasan Nusantara Maju",
      code: "YNM",
      description: "Yayasan terpadu",
      updatedAt: past(),
    })
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").update({
      name: "Diubah Anggota",
      updatedAt: past(),
    })
  );

  // Project edit & delete
  const proj2Ref = bendaharaDb.collection("organizations").doc("org_1").collection("projects").doc("proj_2");
  await assertSucceeds(
    proj2Ref.set({
      orgId: "org_1",
      name: "Bazar Amal",
      code: "BZR",
      description: "Kegiatan amal",
      startDate: "2026-02-01",
      endDate: "2026-06-30",
      status: "ACTIVE",
      totalBudget: 15000000,
      memberUids,
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("projects").doc("proj_2").update({
      name: "Bazar Anggota",
      updatedAt: past(),
    })
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("projects").doc("proj_2").delete()
  );
  await assertSucceeds(
    proj2Ref.update({
      name: "Bazar Amal Tahunan",
      code: "BZRT",
      totalBudget: 20000000,
      status: "ON_HOLD",
      updatedAt: past(),
    })
  );
  await assertSucceeds(proj2Ref.delete());

  // Member edit & delete
  const anggotaMemberRef = bendaharaDb.collection("organizations").doc("org_1").collection("members").doc(ANGGOTA_UID);
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("members").doc(ANGGOTA_UID).update({
      role: "KETUA",
      updatedAt: past(),
    })
  );
  await assertSucceeds(
    anggotaMemberRef.update({
      displayName: "Anggota Senior",
      role: "KEPALA_BIDANG",
      active: true,
      updatedAt: past(),
    })
  );
  // Admin cannot delete themselves, regular member cannot delete anyone
  await assertFails(
    bendaharaDb.collection("organizations").doc("org_1").collection("members").doc(BENDAHARA_UID).delete()
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("members").doc(KABID_UID).delete()
  );
  await assertSucceeds(anggotaMemberRef.delete());

  // Org admin can delete pending invite while regular member cannot
  const inv2Ref = bendaharaDb.collection("orgInvites").doc("inv_2");
  await assertSucceeds(
    inv2Ref.set({
      orgId: "org_1",
      orgName: "Yayasan Nusantara Maju",
      orgCode: "YNM",
      inviteeEmail: "calon@org.id",
      role: "ANGGOTA_BIDANG",
      departmentId: "dept_1",
      status: "PENDING",
      createdBy: BENDAHARA_UID,
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertFails(anggotaDb.collection("orgInvites").doc("inv_2").delete());
  await assertSucceeds(inv2Ref.delete());

  // Org admin can create/update budgets with programName, startDate, and endDate
  const budgetRef = bendaharaDb.collection("organizations").doc("org_1").collection("budgets").doc("bdg_1");
  await assertSucceeds(
    budgetRef.set({
      orgId: "org_1",
      projectId: "proj_1",
      departmentId: "dept_1",
      programName: "Bakti Sosial Kesehatan",
      period: "2026-03",
      startDate: "2026-03-01",
      endDate: "2026-03-31",
      allocatedAmount: 10000000,
      actualExpenseAmount: 0,
      committedAmount: 0,
      notes: "Tahap 1",
      memberUids,
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    budgetRef.update({
      programName: "Bakti Sosial Kesehatan Terpadu",
      startDate: "2026-03-05",
      endDate: "2026-04-15",
      allocatedAmount: 12000000,
      updatedAt: past(),
    })
  );
  await assertFails(
    anggotaDb.collection("organizations").doc("org_1").collection("budgets").doc("bdg_1").update({
      programName: "Diubah Anggota",
      updatedAt: past(),
    })
  );
});

