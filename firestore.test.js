const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const ADMIN_UID = "admin_uid_003";
const ADMIN_EMAIL = "alenjohnson172004@gmail.com";

const past = (ms = 5000) => new Date(Date.now() - ms);

function validProfile(uid, email, role = "user", overrides = {}) {
  return {
    userId: uid,
    name: "Test User",
    email,
    role,
    conditions: [],
    allergies: [],
    diets: [],
    avoidIngredients: [],
    createdAt: past(10000),
    updatedAt: past(10000),
    ...overrides,
  };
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

test("Unauthenticated client is denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("admins").doc(ADMIN_UID).get());
  await assertFails(db.collection("ingredients").get());
  await assertFails(db.collection("menuItems").where("available", "==", true).get());
  await assertFails(db.collection("orders").where("userId", "==", ALICE_UID).get());
});

test("User can create own profile as user, but cannot self-assign admin or save health data without consent", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  // Reject self-assigned admin role
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "admin"))
  );

  // Reject health data without consentAt
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "user", { allergies: ["peanut"] }))
  );

  // Reject ghost field (shadow update test)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "user", { isVerified: true }))
  );

  // Reject @DocumentId `uid` key written into payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "user", { uid: ALICE_UID }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "user", { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "user"))
  );

  // Partial update of display name succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({ name: "Alice Menon", updatedAt: past(1000) })
  );

  // Role escalation via update fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({ role: "admin", updatedAt: past(500) })
  );

  // Updating createdAt fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({ createdAt: past(500), updatedAt: past(500) })
  );

  // Saving health data WITH consentAt succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        allergies: ["peanut"],
        consentAt: past(500),
        updatedAt: past(500),
      })
  );

  // Deleting own health data (clearing arrays + null consentAt) succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        conditions: [],
        allergies: [],
        diets: [],
        avoidIngredients: [],
        consentAt: null,
        updatedAt: past(200),
      })
  );
});

test("User profiles are strictly private: neither other users nor admins can read or list them", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfile(ALICE_UID, "alice@example.com", "user", { allergies: ["peanut"], consentAt: past(2000) }));
  });

  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(adminDb.collection("users").doc(ALICE_UID).get());
  await assertFails(adminDb.collection("users").get());
});

test("Admin bootstrap requires verified email; normal users cannot write /admins", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofedAdminDb.collection("admins").doc("spoof_uid").set({
      userId: "spoof_uid",
      email: ADMIN_EMAIL,
      grantedBy: "spoof_uid",
      createdAt: past(1000),
    })
  );

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      grantedBy: ALICE_UID,
      createdAt: past(1000),
    })
  );
  // Own admin lookup is allowed (returns non-existent doc)
  await assertSucceeds(aliceDb.collection("admins").doc(ALICE_UID).get());
  // Listing all admins is denied to normal users
  await assertFails(aliceDb.collection("admins").get());

  // Verified bootstrap admin can grant & list admins
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set(validProfile(ADMIN_UID, ADMIN_EMAIL, "admin"))
  );
  await assertSucceeds(
    adminDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      label: "Kitchen Lead",
      grantedBy: ADMIN_UID,
      createdAt: past(1000),
      updatedAt: past(1000),
    })
  );
  await assertSucceeds(adminDb.collection("admins").get());

  // Promoted Bob can now list admins
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  await assertSucceeds(bobDb.collection("admins").get());
});

test("Menu items available-only for users; ingredients readable including inactive; admin writes", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  const inactiveIngredient = {
    name: "Peanut",
    aliases: ["groundnut"],
    allergens: ["peanut"],
    flags: [],
    active: false,
    createdAt: past(5000),
    updatedAt: past(5000),
  };
  await assertFails(aliceDb.collection("ingredients").doc("ing_peanut").set(inactiveIngredient));
  await assertSucceeds(adminDb.collection("ingredients").doc("ing_peanut").set(inactiveIngredient));
  await assertSucceeds(aliceDb.collection("ingredients").doc("ing_peanut").get());
  await assertSucceeds(aliceDb.collection("ingredients").get());

  const itemPayload = {
    name: "Appam",
    description: "Fermented rice pancake",
    category: "Breakfast",
    priceINR: 80,
    available: true,
    ingredientIds: ["rice"],
    nutrition: { calories: 180, sugarG: 2, carbsG: 36, estimated: true },
    ingredientsComplete: true,
    createdAt: past(5000),
    updatedAt: past(5000),
  };

  await assertFails(aliceDb.collection("menuItems").doc("appam").set(itemPayload));
  // Cleartext http:// image URLs are rejected; https:// is accepted
  await assertFails(
    adminDb.collection("menuItems").doc("appam_http").set({ ...itemPayload, imageUrl: "http://example.com/appam.jpg" })
  );
  await assertSucceeds(
    adminDb.collection("menuItems").doc("appam").set({ ...itemPayload, imageUrl: "https://example.com/appam.jpg" })
  );
  await assertSucceeds(aliceDb.collection("menuItems").where("available", "==", true).get());
  await assertFails(aliceDb.collection("menuItems").get());
  await assertSucceeds(adminDb.collection("menuItems").get());
});

test("Orders: severe warning requires acknowledgement, owner query scoped, forward-only admin transitions", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const baseOrder = {
    userId: ALICE_UID,
    address: "12 MG Road, Kochi, Kerala",
    phone: "9876543210",
    items: [{ menuItemId: "appam", name: "Appam", priceINR: 80, qty: 1, verdict: "SAFE", reasons: [] }],
    totalINR: 80,
    status: "PLACED",
    statusHistory: [{ status: "PLACED", at: past(2000) }],
    warningsAcknowledged: false,
    hasWarnings: false,
    hasBlockedConflict: false,
    paymentMethod: "CASH_ON_DELIVERY",
    createdAt: past(2000),
    updatedAt: past(2000),
  };

  // Severe allergen/celiac order without acknowledgement rejected
  await assertFails(
    aliceDb.collection("orders").doc("ord_blocked").set({ ...baseOrder, hasBlockedConflict: true })
  );
  // Severe allergen/celiac order WITH hasWarnings=false even if warningsAcknowledged=true rejected
  await assertFails(
    aliceDb.collection("orders").doc("ord_blocked_no_flag").set({
      ...baseOrder,
      hasBlockedConflict: true,
      hasWarnings: false,
      warningsAcknowledged: true,
    })
  );
  // Severe allergen/celiac order WITH explicit warning acknowledgement succeeds
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_severe_ack").set({
      ...baseOrder,
      hasBlockedConflict: true,
      hasWarnings: true,
      warningsAcknowledged: true,
    })
  );
  // Unacknowledged warning order rejected
  await assertFails(
    aliceDb.collection("orders").doc("ord_unack").set({ ...baseOrder, hasWarnings: true, warningsAcknowledged: false })
  );
  // Malformed order item (invalid verdict or qty) rejected
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_verdict").set({
      ...baseOrder,
      items: [{ ...baseOrder.items[0], verdict: "SUPER_SAFE" }],
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_qty").set({
      ...baseOrder,
      items: [{ ...baseOrder.items[0], qty: 99 }],
    })
  );
  // Initial statusHistory entry must match PLACED
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_hist").set({
      ...baseOrder,
      statusHistory: [{ status: "CONFIRMED", at: past(2000) }],
    })
  );
  // Valid order succeeds
  await assertSucceeds(aliceDb.collection("orders").doc("ord_1").set(baseOrder));
  // Owner can query own orders, not all orders
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());

  // User cannot update order status
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "CONFIRMED",
      statusHistory: [...baseOrder.statusHistory, { status: "CONFIRMED", at: past(1000) }],
      updatedAt: past(1000),
    })
  );

  // Admin cannot skip PLACED -> DELIVERED
  await assertFails(
    adminDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      statusHistory: [...baseOrder.statusHistory, { status: "DELIVERED", at: past(1000) }],
      updatedAt: past(1000),
    })
  );

  // Admin cannot append a statusHistory entry that disagrees with incoming status
  await assertFails(
    adminDb.collection("orders").doc("ord_1").update({
      status: "CONFIRMED",
      statusHistory: [...baseOrder.statusHistory, { status: "PREPARING", at: past(1000) }],
      updatedAt: past(1000),
    })
  );

  // Admin can advance PLACED -> CONFIRMED
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      status: "CONFIRMED",
      statusHistory: [...baseOrder.statusHistory, { status: "CONFIRMED", at: past(1000) }],
      updatedAt: past(1000),
    })
  );

  // Nobody can delete orders
  await assertFails(adminDb.collection("orders").doc("ord_1").delete());
});
