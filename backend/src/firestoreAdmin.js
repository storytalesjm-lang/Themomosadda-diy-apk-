let cachedDb = null;
let cachedFieldValue = null;

function getFirebaseDeps() {
  const admin = require("firebase-admin");
  const { getFirestore, FieldValue } = require("firebase-admin/firestore");
  return { admin, getFirestore, FieldValue };
}

function getCafeFirestore() {
  if (cachedDb) return cachedDb;
  const { admin, getFirestore } = getFirebaseDeps();
  if (admin.apps.length === 0) {
    admin.initializeApp({
      projectId: process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0766704207"
    });
  }
  const databaseId =
    process.env.FIRESTORE_DATABASE_ID ||
    "ai-studio-android-themomos-2693cae1-57ce-4b13-829e-06c1fc6cf461";
  cachedDb = getFirestore(admin.app(), databaseId);
  return cachedDb;
}

function serverTimestamp() {
  if (!cachedFieldValue) {
    cachedFieldValue = getFirebaseDeps().FieldValue;
  }
  return cachedFieldValue.serverTimestamp();
}

function getOwnerUid() {
  return process.env.CAFE_OWNER_UID || "default_cafe_owner";
}

async function logWhatsAppMessage({ ownerUid, orderNumber, recipientPhone, eventType, messageBody, deliveryState }) {
  const db = getCafeFirestore();
  await db.collection("users").doc(ownerUid).collection("whatsapp_logs").add({
    userId: ownerUid,
    orderNumber: orderNumber || "",
    recipientPhone: recipientPhone || "+910000000000",
    eventType,
    messageBody,
    deliveryState,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

module.exports = {
  getCafeFirestore,
  getOwnerUid,
  serverTimestamp,
  logWhatsAppMessage
};
