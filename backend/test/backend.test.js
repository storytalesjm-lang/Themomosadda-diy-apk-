const { test } = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");

const {
  formatWelcomeMessage,
  formatOrderReceivedMessage,
  formatStatusReply
} = require("../src/templates");
const {
  generateUpiUri,
  verifyRazorpayWebhookSignature
} = require("../src/razorpayService");
const { calculateOrderTotals } = require("../src/conversationEngine");

test("Welcome message matches exact required options", () => {
  const msg = formatWelcomeMessage();
  assert.ok(msg.includes("🙏 Welcome to THE MOMOS ADDA!"));
  assert.ok(msg.includes("1. 🍽️ View Menu"));
  assert.ok(msg.includes("2. 🛒 Place Order"));
  assert.ok(msg.includes("3. 💰 Payment"));
  assert.ok(msg.includes("4. 📦 Track My Order"));
  assert.ok(msg.includes("5. 📞 Contact Us"));
});

test("Order confirmation message matches required format", () => {
  const msg = formatOrderReceivedMessage({
    orderNumber: "#TMA1001",
    itemsSummary: "2x Veg Steam Momos, 1x Cold Coffee",
    grandTotalInr: 240,
    paymentStatus: "PENDING",
    orderStatus: "RECEIVED"
  });
  assert.ok(msg.includes("🎉 Your order has been successfully received!"));
  assert.ok(msg.includes("🧾 Order Number: #TMA1001"));
  assert.ok(msg.includes("💰 Total Amount: ₹240"));
  assert.ok(msg.includes("💳 Payment Status: Pending"));
  assert.ok(msg.includes("⏳ Order Status: Received"));
});

test("Razorpay webhook HMAC verification accepts valid signature and rejects tampered payload", () => {
  const secret = "test_razorpay_webhook_secret";
  const body = Buffer.from(JSON.stringify({ event: "payment_link.paid", payload: {} }));
  const validSig = crypto.createHmac("sha256", secret).update(body).digest("hex");

  assert.equal(verifyRazorpayWebhookSignature(body, validSig, secret), true);
  assert.equal(verifyRazorpayWebhookSignature(body, "invalid_signature", secret), false);

  const tamperedBody = Buffer.from(JSON.stringify({ event: "payment_link.paid", amount: 1 }));
  assert.equal(verifyRazorpayWebhookSignature(tamperedBody, validSig, secret), false);
});

test("Order totals apply free delivery threshold and packaging charge", () => {
  const settings = { deliveryChargeInr: 30, freeDeliveryAboveInr: 299, packagingChargeInr: 10 };
  const smallCart = [{ unitPriceInr: 120, quantity: 1 }];
  assert.deepEqual(calculateOrderTotals(smallCart, "DELIVERY", settings), {
    subtotalInr: 120,
    deliveryChargeInr: 30,
    packagingChargeInr: 10,
    grandTotalInr: 160
  });
  assert.deepEqual(calculateOrderTotals(smallCart, "PICKUP", settings), {
    subtotalInr: 120,
    deliveryChargeInr: 0,
    packagingChargeInr: 10,
    grandTotalInr: 130
  });
});

test("Dynamic UPI URI formats exact INR amount and merchant", () => {
  const uri = generateUpiUri({
    upiId: "themomosadda@okaxis",
    cafeName: "THE MOMOS ADDA",
    orderNumber: "#TMA1001",
    amountInr: 240
  });
  assert.ok(uri.startsWith("upi://pay?"));
  assert.ok(uri.includes("am=240.00"));
  assert.ok(uri.includes("cu=INR"));
});

test("Payment pending warning explicitly prohibits screenshot verification", () => {
  const msg = formatStatusReply("PAYMENT_PENDING", { orderNumber: "#TMA1001", grandTotalInr: 240 });
  assert.ok(msg.includes("do not send payment screenshots"));
});
