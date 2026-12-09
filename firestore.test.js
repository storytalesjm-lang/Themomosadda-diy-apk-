const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_momos_123";
const OTHER_UID = "stranger_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort
    }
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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function validSettingsPayload(uid) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    cafeName: "THE MOMOS ADDA",
    phoneNumber: "+919876543210",
    upiId: "themomosadda@okaxis",
    deliveryChargeInr: 30,
    freeDeliveryAboveInr: 299,
    packagingChargeInr: 10,
    acceptingOrders: true,
    primaryLanguage: "BILINGUAL",
    backendBaseUrl: "",
    whatsappPhoneNumberId: "",
    createdAt: ts,
    updatedAt: ts
  };
}

function validMenuItemPayload(uid) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    name: "Veg Steam Momos (8 pcs)",
    nameHindi: "वेज स्टीम मोमोज",
    category: "Steam Momos",
    description: "Steamed dumplings with red chili dip",
    priceInr: 70,
    veg: true,
    available: true,
    photoKey: "momos",
    customPhotoUri: "",
    createdAt: ts,
    updatedAt: ts
  };
}

function validOrderPayload(uid) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    orderNumber: "#TMA1001",
    customerName: "Rahul Sharma",
    customerPhone: "+919811223344",
    orderType: "DELIVERY",
    deliveryAddress: "Sector 15, Noida",
    specialInstructions: "Extra spicy chutney",
    itemsSummary: "2x Veg Steam Momos",
    items: [
      {
        itemId: "item_1",
        name: "Veg Steam Momos",
        quantity: 2,
        unitPriceInr: 70,
        lineTotalInr: 140,
        veg: true
      }
    ],
    subtotalInr: 140,
    deliveryChargeInr: 30,
    packagingChargeInr: 10,
    grandTotalInr: 180,
    paymentMethod: "UPI",
    paymentStatus: "PENDING",
    paymentVerificationSource: "NONE",
    razorpayPaymentLinkId: "",
    razorpayPaymentLinkUrl: "upi://pay?pa=themomosadda@okaxis&am=180.00&cu=INR",
    orderStatus: "RECEIVED",
    sourceChannel: "WHATSAPP",
    createdAt: ts,
    updatedAt: ts
  };
}

test("Unauthenticated users cannot read or write any cafe collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).collection("orders").get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).collection("menu_items").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("settings")
      .doc("cafe_config")
      .set(validSettingsPayload(OWNER_UID))
  );
});

test("Cross-user isolation blocks stranger from reading or modifying owner cafe data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).collection("menu_items").doc("item_1").set(validMenuItemPayload(OWNER_UID));
    await db.collection("users").doc(OWNER_UID).collection("orders").doc("ord_1").set(validOrderPayload(OWNER_UID));
  });

  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  await assertFails(strangerDb.collection("users").doc(OWNER_UID).collection("menu_items").get());
  await assertFails(strangerDb.collection("users").doc(OWNER_UID).collection("orders").doc("ord_1").get());
  await assertFails(
    strangerDb.collection("users").doc(OWNER_UID).collection("orders").doc("ord_1").update({
      orderStatus: "CANCELLED",
      updatedAt: pastDate(1000)
    })
  );
});

test("Owner can create and partially update settings and menu items matching Kotlin payloads", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  const settingsRef = ownerDb.collection("users").doc(OWNER_UID).collection("settings").doc("cafe_config");
  await assertSucceeds(settingsRef.set(validSettingsPayload(OWNER_UID)));
  await assertSucceeds(
    settingsRef.update({
      deliveryChargeInr: 40,
      freeDeliveryAboveInr: 350,
      updatedAt: pastDate(1000)
    })
  );

  const menuRef = ownerDb.collection("users").doc(OWNER_UID).collection("menu_items").doc("m_1");
  await assertSucceeds(menuRef.set(validMenuItemPayload(OWNER_UID)));
  await assertSucceeds(
    menuRef.update({
      available: false,
      priceInr: 80,
      updatedAt: pastDate(1000)
    })
  );

  // Reject ghost field / @DocumentId id field / invalid category
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("menu_items")
      .doc("m_2")
      .set({ ...validMenuItemPayload(OWNER_UID), id: "m_2" })
  );
  await assertFails(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("menu_items")
      .doc("m_3")
      .set({ ...validMenuItemPayload(OWNER_UID), category: "UnknownCategory" })
  );
});

test("Owner order lifecycle enforces terminal lock, cash-only source rules, and no order deletion", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const orderRef = ownerDb.collection("users").doc(OWNER_UID).collection("orders").doc("ord_1");

  await assertSucceeds(orderRef.set(validOrderPayload(OWNER_UID)));

  // Query matching Kotlin CafeRepository.observeOrders
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("orders").orderBy("createdAt", "desc").get()
  );

  // Advance status
  await assertSucceeds(
    orderRef.update({
      orderStatus: "ACCEPTED",
      updatedAt: pastDate(2000)
    })
  );

  // Reject screenshot verification source
  await assertFails(
    orderRef.update({
      paymentStatus: "PAID",
      paymentVerificationSource: "SCREENSHOT",
      updatedAt: pastDate(1500)
    })
  );

  // Allow COD/Counter cash settlement
  await assertSucceeds(
    orderRef.update({
      paymentStatus: "PAID",
      paymentVerificationSource: "COUNTER_CASH",
      updatedAt: pastDate(1200)
    })
  );

  // Reject order deletion
  await assertFails(orderRef.delete());

  // Cancel and verify terminal state lock
  await assertSucceeds(
    orderRef.update({
      orderStatus: "CANCELLED",
      updatedAt: pastDate(800)
    })
  );
  await assertFails(
    orderRef.update({
      orderStatus: "PREPARING",
      updatedAt: pastDate(500)
    })
  );
});

test("Owner can log and list WhatsApp messages", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const logRef = ownerDb.collection("users").doc(OWNER_UID).collection("whatsapp_logs").doc("log_1");
  const ts = pastDate(5000);
  await assertSucceeds(
    logRef.set({
      userId: OWNER_UID,
      orderNumber: "#TMA1001",
      recipientPhone: "+919811223344",
      eventType: "ORDER_RECEIVED",
      messageBody: "🎉 Your order has been successfully received!",
      deliveryState: "SIMULATED_LOCAL",
      createdAt: ts,
      updatedAt: ts
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("whatsapp_logs").orderBy("createdAt", "desc").limit(40).get()
  );
});
