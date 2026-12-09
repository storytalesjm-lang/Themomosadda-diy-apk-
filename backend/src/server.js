require("dotenv").config();
const express = require("express");
const {
  verifyWhatsAppWebhookSignature,
  sendWhatsAppText
} = require("./whatsappService");
const {
  createRazorpayPaymentLink,
  verifyRazorpayWebhookSignature
} = require("./razorpayService");
const { formatStatusReply } = require("./templates");
const { handleIncomingWhatsAppMessage } = require("./conversationEngine");
const { getCafeFirestore, getOwnerUid, serverTimestamp, logWhatsAppMessage } = require("./firestoreAdmin");

const app = express();

// Capture raw body for HMAC webhook verification (WhatsApp X-Hub-Signature-256 & Razorpay x-razorpay-signature)
app.use(
  express.json({
    verify: (req, _res, buf) => {
      req.rawBody = buf;
    }
  })
);

function requireAdminApiKey(req, res, next) {
  const configured = process.env.ADMIN_API_KEY;
  if (!configured) return next();
  if (req.headers["x-admin-api-key"] !== configured) {
    return res.status(401).json({ error: "Unauthorized admin API key" });
  }
  return next();
}

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "THE MOMOS ADDA Backend" });
});

// 1. WhatsApp Cloud API Webhook Verification (Meta Setup)
app.get("/webhook/whatsapp", (req, res) => {
  const mode = req.query["hub.mode"];
  const token = req.query["hub.verify_token"];
  const challenge = req.query["hub.challenge"];

  if (mode === "subscribe" && token === process.env.WHATSAPP_VERIFY_TOKEN) {
    return res.status(200).send(challenge);
  }
  return res.sendStatus(403);
});

// 2. WhatsApp Cloud API Incoming Messages Webhook
app.post("/webhook/whatsapp", async (req, res) => {
  const sig = req.headers["x-hub-signature-256"];
  if (!verifyWhatsAppWebhookSignature(req.rawBody, sig)) {
    return res.status(401).json({ error: "Invalid WhatsApp webhook signature" });
  }

  try {
    const entries = req.body?.entry || [];
    for (const entry of entries) {
      for (const change of entry.changes || []) {
        const value = change.value || {};
        const contacts = value.contacts || [];
        for (const msg of value.messages || []) {
          const contact = contacts.find((c) => c.wa_id === msg.from)?.profile;
          await handleIncomingWhatsAppMessage(msg, contact);
        }
      }
    }
    return res.sendStatus(200);
  } catch (err) {
    console.error("WhatsApp webhook error:", err);
    return res.sendStatus(500);
  }
});

// 3. Razorpay Webhook (ONLY verified webhooks can mark an online order as PAID!)
app.post("/webhook/razorpay", async (req, res) => {
  const signature = req.headers["x-razorpay-signature"];
  const secret = process.env.RAZORPAY_WEBHOOK_SECRET;

  if (!verifyRazorpayWebhookSignature(req.rawBody, signature, secret)) {
    return res.status(401).json({ error: "Invalid Razorpay webhook signature" });
  }

  const event = req.body?.event;
  if (event !== "payment_link.paid" && event !== "payment.captured") {
    return res.status(200).json({ ignored: true, event });
  }

  try {
    const payloadEntity =
      req.body?.payload?.payment_link?.entity || req.body?.payload?.payment?.entity || {};
    const notes = payloadEntity.notes || {};
    const orderId = notes.orderId;
    if (!orderId) {
      return res.status(400).json({ error: "Missing orderId in Razorpay payment notes" });
    }

    const db = getCafeFirestore();
    const ownerUid = getOwnerUid();
    const orderRef = db.collection("users").doc(ownerUid).collection("orders").doc(orderId);
    const snap = await orderRef.get();
    if (!snap.exists) {
      return res.status(404).json({ error: "Order not found" });
    }

    const order = snap.data();
    await orderRef.update({
      paymentStatus: "PAID",
      paymentVerificationSource: "RAZORPAY_WEBHOOK",
      updatedAt: FieldValue.serverTimestamp()
    });

    const msgBody = formatStatusReply("PAYMENT_SUCCESS", order);
    await sendWhatsAppText(order.customerPhone, msgBody);
    await logWhatsAppMessage({
      ownerUid,
      orderNumber: order.orderNumber,
      recipientPhone: order.customerPhone,
      eventType: "PAYMENT_SUCCESS",
      messageBody: msgBody,
      deliveryState: "SENT_VIA_CLOUD_API"
    });

    return res.status(200).json({ verified: true, orderId });
  } catch (err) {
    console.error("Razorpay webhook error:", err);
    return res.status(500).json({ error: "Internal server error" });
  }
});

// 4. Android Admin App -> Trigger WhatsApp Cloud API Status Notification
app.post("/api/orders/:orderId/notify", requireAdminApiKey, async (req, res) => {
  try {
    const { orderId } = req.params;
    const { eventType, ownerUid } = req.body;
    const uid = ownerUid || getOwnerUid();
    const db = getCafeFirestore();
    const snap = await db.collection("users").doc(uid).collection("orders").doc(orderId).get();
    if (!snap.exists) {
      return res.status(404).json({ error: "Order not found" });
    }
    const order = snap.data();
    const msg = formatStatusReply(eventType, order, order.razorpayPaymentLinkUrl);
    const apiRes = await sendWhatsAppText(order.customerPhone, msg);
    await logWhatsAppMessage({
      ownerUid: uid,
      orderNumber: order.orderNumber,
      recipientPhone: order.customerPhone,
      eventType,
      messageBody: msg,
      deliveryState: apiRes.simulated ? "SIMULATED_LOCAL" : "SENT_VIA_CLOUD_API"
    });
    return res.json({ ok: true, simulated: apiRes.simulated });
  } catch (err) {
    console.error("Notify error:", err);
    return res.status(500).json({ error: err.message });
  }
});

// 5. Generate Dynamic Razorpay Payment Link for Android/Kiosk Orders
app.post("/api/orders/:orderId/payment-link", requireAdminApiKey, async (req, res) => {
  try {
    const { orderId } = req.params;
    const { ownerUid } = req.body;
    const uid = ownerUid || getOwnerUid();
    const db = getCafeFirestore();
    const orderRef = db.collection("users").doc(uid).collection("orders").doc(orderId);
    const snap = await orderRef.get();
    if (!snap.exists) {
      return res.status(404).json({ error: "Order not found" });
    }
    const order = snap.data();
    const link = await createRazorpayPaymentLink({
      orderId,
      orderNumber: order.orderNumber,
      amountInr: order.grandTotalInr,
      customerName: order.customerName,
      customerPhone: order.customerPhone
    });
    await orderRef.update({
      razorpayPaymentLinkId: link.paymentLinkId,
      razorpayPaymentLinkUrl: link.shortUrl,
      updatedAt: FieldValue.serverTimestamp()
    });
    return res.json(link);
  } catch (err) {
    console.error("Payment link error:", err);
    return res.status(500).json({ error: err.message });
  }
});

if (require.main === module) {
  const port = Number(process.env.PORT || 3000);
  app.listen(port, () => {
    console.log(`THE MOMOS ADDA Backend listening on port ${port}`);
  });
}

module.exports = { app };
