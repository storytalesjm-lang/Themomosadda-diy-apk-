const crypto = require("node:crypto");

function createRazorpayClient() {
  const keyId = process.env.RAZORPAY_KEY_ID;
  const keySecret = process.env.RAZORPAY_KEY_SECRET;
  if (!keyId || !keySecret || keyId.includes("YOUR_")) {
    return null;
  }
  const Razorpay = require("razorpay");
  return new Razorpay({ key_id: keyId, key_secret: keySecret });
}

function generateUpiUri({ upiId, cafeName, orderNumber, amountInr }) {
  const pa = encodeURIComponent(upiId || "themomosadda@okaxis");
  const pn = encodeURIComponent(cafeName || "THE MOMOS ADDA");
  const tn = encodeURIComponent(`Order ${orderNumber}`);
  const am = Number(amountInr).toFixed(2);
  return `upi://pay?pa=${pa}&pn=${pn}&tr=${encodeURIComponent(orderNumber)}&tn=${tn}&am=${am}&cu=INR`;
}

/**
 * Generates an official Razorpay Payment Link for the exact INR amount.
 * Payment status is NEVER updated directly here — only via verified Razorpay webhook!
 */
async function createRazorpayPaymentLink({ orderId, orderNumber, amountInr, customerName, customerPhone }) {
  const client = createRazorpayClient();
  const upiUri = generateUpiUri({
    upiId: process.env.CAFE_UPI_ID || "themomosadda@okaxis",
    cafeName: process.env.CAFE_NAME || "THE MOMOS ADDA",
    orderNumber,
    amountInr
  });

  if (!client) {
    return {
      paymentLinkId: `plink_demo_${orderNumber.replace(/[^a-zA-Z0-9]/g, "")}`,
      shortUrl: `${process.env.PUBLIC_BASE_URL || "https://themomosadda.in"}/pay/${orderNumber}`,
      upiUri,
      gatewayMode: "SANDBOX_FALLBACK"
    };
  }

  const normalizedPhone = customerPhone.replace(/[^0-9]/g, "").slice(-10);
  const link = await client.paymentLink.create({
    amount: Math.round(Number(amountInr) * 100),
    currency: "INR",
    accept_partial: false,
    reference_id: orderNumber,
    description: `THE MOMOS ADDA Order ${orderNumber}`,
    customer: {
      name: customerName || "Valued Customer",
      contact: normalizedPhone.length === 10 ? `+91${normalizedPhone}` : "+919999999999"
    },
    notify: { sms: false, email: false },
    reminder_enable: false,
    notes: {
      orderId,
      orderNumber
    },
    upi_link: true
  });

  return {
    paymentLinkId: link.id,
    shortUrl: link.short_url,
    upiUri,
    gatewayMode: "RAZORPAY_LIVE"
  };
}

/**
 * Verifies Razorpay webhook HMAC-SHA256 signature using timingSafeEqual.
 * Prevents spoofed webhook calls or screenshot-based fraud.
 */
function verifyRazorpayWebhookSignature(rawBodyBuffer, signatureHeader, webhookSecret) {
  if (!webhookSecret || !signatureHeader || !rawBodyBuffer) {
    return false;
  }
  const expected = crypto
    .createHmac("sha256", webhookSecret)
    .update(rawBodyBuffer)
    .digest("hex");

  const actualBuf = Buffer.from(String(signatureHeader), "utf8");
  const expectedBuf = Buffer.from(expected, "utf8");
  if (actualBuf.length !== expectedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

module.exports = {
  generateUpiUri,
  createRazorpayPaymentLink,
  verifyRazorpayWebhookSignature
};
