const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MAIN_ADMIN_UID = "main_admin_uid";
const CASHIER_UID = "cashier_uid";
const PRESIDENT_UID = "president_uid";
const SECRETARY_UID = "secretary_uid";
const STRANGER_UID = "stranger_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 10000);
    await db.collection("admins").doc(CASHIER_UID).set({
      uid: CASHIER_UID,
      email: "cashier@example.com",
      displayName: "Cashier",
      designation: "অর্থ সম্পাদক",
      role: "CASHIER",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("admins").doc(PRESIDENT_UID).set({
      uid: PRESIDENT_UID,
      email: "president@example.com",
      displayName: "President",
      designation: "সভাপতি",
      role: "PRESIDENT",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("admins").doc(SECRETARY_UID).set({
      uid: SECRETARY_UID,
      email: "secretary@example.com",
      displayName: "Secretary",
      designation: "সাধারণ সম্পাদক",
      role: "SECRETARY",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
  });
});

test("Public mosque info is readable without auth but writable only by authorized admins", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const mainAdminDb = testEnv.authenticatedContext(MAIN_ADMIN_UID, {
    email: "tanzilhasan086@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(unauthDb.collection("prayer_times").get());
  await assertSucceeds(unauthDb.collection("notices").get());
  await assertFails(
    unauthDb.collection("prayer_times").doc("FAJR").set({
      prayerKey: "FAJR",
      nameBn: "ফজর",
      azanTime: "05:00",
      jamaatTime: "05:30",
      sortOrder: 1,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    mainAdminDb.collection("prayer_times").doc("FAJR").set({
      prayerKey: "FAJR",
      nameBn: "ফজর",
      azanTime: "05:10",
      jamaatTime: "05:40",
      sortOrder: 1,
      updatedAt: past,
    })
  );
});

test("Private PII and financial collections deny unauthenticated and non-admin users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, {
    email: "stranger@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(unauthDb.collection("donations").get());
  await assertFails(unauthDb.collection("musallis").get());
  await assertFails(strangerDb.collection("donations").get());
  await assertFails(strangerDb.collection("expense_records").get());
  await assertFails(strangerDb.collection("admins").get());
});

test("Email spoofing with unverified main admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "tanzilhasan086@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("admins").get());
  await assertFails(spoofDb.collection("donations").get());
});

test("Cashier can create donation receipt and request cancel, but CANNOT delete or directly approve cancel", async () => {
  const cashierDb = testEnv.authenticatedContext(CASHIER_UID).firestore();
  const mainAdminDb = testEnv.authenticatedContext(MAIN_ADMIN_UID, {
    email: "tanzilhasan086@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    cashierDb.collection("donations").doc("don_1").set({
      receiptNumber: "MPJM-20261220-A1B-0001",
      donorName: "আব্দুল করিম",
      fatherName: "",
      address: "মহেশপুর",
      phone: "01700000000",
      amount: 1000,
      dateText: "২০/১২/২০২৬",
      epochMillis: Date.now() - 1000,
      category: "সাধারণ অনুদান",
      note: "",
      receiverName: "Cashier",
      createdByUid: CASHIER_UID,
      receiptStatus: "ACTIVE",
      cancelReason: "",
      cancelRequestedBy: "",
      cancelApprovedBy: "",
      projectId: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cashier cannot delete receipt
  await assertFails(cashierDb.collection("donations").doc("don_1").delete());

  // Cashier cannot directly cancel receipt
  await assertFails(
    cashierDb.collection("donations").doc("don_1").update({
      receiptStatus: "CANCELLED",
      cancelReason: "ভুল",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cashier can request cancellation
  await assertSucceeds(
    cashierDb.collection("donations").doc("don_1").update({
      receiptStatus: "CANCEL_REQUESTED",
      cancelReason: "ভুল পরিমাণ লেখা হয়েছে",
      cancelRequestedBy: "Cashier",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Main admin can approve cancellation
  await assertSucceeds(
    mainAdminDb.collection("donations").doc("don_1").update({
      receiptStatus: "CANCELLED",
      cancelReason: "ভুল পরিমাণ লেখা হয়েছে",
      cancelRequestedBy: "Cashier",
      cancelApprovedBy: "Tanzil Hasan",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cashier cannot approve own expense; President can approve pending expense", async () => {
  const cashierDb = testEnv.authenticatedContext(CASHIER_UID).firestore();
  const presidentDb = testEnv.authenticatedContext(PRESIDENT_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    cashierDb.collection("expense_records").doc("exp_1").set({
      description: "বিদ্যুৎ বিল",
      amount: 1500,
      dateText: "২০/১২/২০২৬",
      epochMillis: Date.now() - 1000,
      category: "বিদ্যুৎ বিল",
      enteredByName: "Cashier",
      createdByUid: CASHIER_UID,
      approvalStatus: "PENDING",
      approvedByName: "",
      approvedByUid: "",
      rejectionReason: "",
      projectId: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cashier cannot approve expense
  await assertFails(
    cashierDb.collection("expense_records").doc("exp_1").update({
      approvalStatus: "APPROVED",
      approvedByName: "Cashier",
      approvedByUid: CASHIER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // President can approve pending expense
  await assertSucceeds(
    presidentDb.collection("expense_records").doc("exp_1").update({
      approvalStatus: "APPROVED",
      approvedByName: "President",
      approvedByUid: PRESIDENT_UID,
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Secretary can manage musallis while Cashier cannot", async () => {
  const secretaryDb = testEnv.authenticatedContext(SECRETARY_UID).firestore();
  const cashierDb = testEnv.authenticatedContext(CASHIER_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const payload = {
    name: "মোঃ রহিম",
    fatherName: "করিম",
    address: "মহেশপুর",
    phone: "01711111111",
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(secretaryDb.collection("musallis").doc("mus_1").set(payload));
  await assertFails(cashierDb.collection("musallis").doc("mus_2").set(payload));
});
