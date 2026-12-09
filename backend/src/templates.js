/**
 * Official bilingual (English + Hindi) WhatsApp message templates for THE MOMOS ADDA.
 */

function formatWelcomeMessage() {
  return (
    "🙏 Welcome to THE MOMOS ADDA!\n" +
    "Delicious Momos, Pizza, Burgers & More! 😋\n\n" +
    "Welcome! Please choose an option:\n\n" +
    "1. 🍽️ View Menu\n" +
    "2. 🛒 Place Order\n" +
    "3. 💰 Payment\n" +
    "4. 📦 Track My Order\n" +
    "5. 📞 Contact Us\n\n" +
    "_(Hindi mein help ke liye 'Hindi' likhein)_"
  );
}

function formatOrderReceivedMessage(order) {
  return (
    "🎉 Your order has been successfully received!\n\n" +
    "🏪 THE MOMOS ADDA\n" +
    `🧾 Order Number: ${order.orderNumber}\n` +
    `🍽️ Order Details: ${order.itemsSummary}\n` +
    `💰 Total Amount: ₹${order.grandTotalInr}\n` +
    `💳 Payment Status: ${formatPaymentStatusLabel(order.paymentStatus)}\n` +
    `⏳ Order Status: ${formatOrderStatusLabel(order.orderStatus)}\n\n` +
    "Thank you for ordering with us ❤️"
  );
}

function formatPaymentStatusLabel(status) {
  switch (status) {
    case "PAID":
      return "Paid (Verified ✅)";
    case "FAILED":
      return "Failed ❌";
    case "REFUNDED":
      return "Refunded ↩️";
    default:
      return "Pending";
  }
}

function formatOrderStatusLabel(status) {
  switch (status) {
    case "RECEIVED":
      return "Received";
    case "ACCEPTED":
      return "Accepted";
    case "PREPARING":
      return "Preparing";
    case "READY":
      return "Ready";
    case "OUT_FOR_DELIVERY":
      return "Out for Delivery";
    case "DELIVERED":
      return "Delivered";
    case "CANCELLED":
      return "Cancelled";
    default:
      return status;
  }
}

function formatMenuCardText(menuItems) {
  const categories = [
    "Steam Momos",
    "Fried Momos",
    "Kurkure Momos",
    "Tandoori Momos",
    "Pizza",
    "Burgers",
    "Maggi",
    "Pasta",
    "French Fries",
    "Cold Coffee",
    "Shakes",
    "Beverages"
  ];

  let out = "🍽️ *THE MOMOS ADDA — DIGITAL MENU CARD*\n";
  out += "🟢 Veg | 🔴 Non-Veg\n\n";

  for (const cat of categories) {
    const items = menuItems.filter((item) => item.category === cat);
    if (items.length === 0) continue;
    out += `*${cat}*\n`;
    for (const item of items) {
      const badge = item.veg ? "🟢" : "🔴";
      const avail = item.available ? "" : " _(Out of Stock)_";
      out += `• ${badge} ${item.name} — ₹${item.priceInr}${avail}\n`;
    }
    out += "\n";
  }

  out += "Reply *2* or tap *Order Now* to add items and select quantity! 🛒";
  return out;
}

function formatStatusReply(eventType, order, paymentLinkUrl = "") {
  switch (eventType) {
    case "PAYMENT_PENDING":
      return (
        `💳 *Payment Pending for Order ${order.orderNumber}*\n` +
        `Amount Due: ₹${order.grandTotalInr}\n` +
        (paymentLinkUrl
          ? `Pay securely via UPI / GPay / PhonePe / Paytm / Razorpay:\n${paymentLinkUrl}\n\n`
          : "Pay via UPI / GPay / PhonePe / Paytm or select Cash at Counter / COD.\n\n") +
        "⚠️ _Note: Online payments are confirmed automatically by our Razorpay gateway webhook. Please do not send payment screenshots._"
      );
    case "PAYMENT_SUCCESS":
      return (
        `✅ *Payment Successful!*\n` +
        `🧾 Order: ${order.orderNumber}\n` +
        `💰 Paid: ₹${order.grandTotalInr} (Gateway Verified)\n` +
        `आपका पेमेंट सफलतापूर्वक प्राप्त हो गया है। धन्यवाद! ❤️`
      );
    case "ORDER_ACCEPTED":
      return (
        `👍 *Order Accepted!*\n` +
        `🧾 Order ${order.orderNumber} has been accepted by THE MOMOS ADDA kitchen.\n` +
        `आपका ऑर्डर स्वीकार कर लिया गया है।`
      );
    case "PREPARING":
      return (
        `🔥 *Food Preparation Started!*\n` +
        `👨‍🍳 Our chef is freshly preparing your order ${order.orderNumber}.\n` +
        `आपका खाना ताज़ा तैयार किया जा रहा है।`
      );
    case "ORDER_READY":
      return (
        `🛎️ *Order Ready!*\n` +
        `🧾 Order ${order.orderNumber} is hot & ready!\n` +
        (order.orderType === "PICKUP"
          ? "Please collect your order from THE MOMOS ADDA counter. 🙏"
          : "Our delivery partner is picking it up shortly. 🛵")
      );
    case "OUT_FOR_DELIVERY":
      return (
        `🛵 *Out for Delivery!*\n` +
        `🧾 Order ${order.orderNumber} is on the way to:\n${order.deliveryAddress || "Your delivery address"}\n` +
        `आपका ऑर्डर डिलीवरी के लिए निकल चुका है!`
      );
    case "ORDER_DELIVERED":
      return (
        `🎊 *Order Delivered!*\n` +
        `🧾 Order ${order.orderNumber} has been delivered.\n` +
        `Enjoy your meal from THE MOMOS ADDA! ❤️\n` +
        `ऑर्डर करने के लिए धन्यवाद!`
      );
    case "ORDER_CANCELLED":
      return (
        `❌ *Order Cancelled*\n` +
        `🧾 Order ${order.orderNumber} was cancelled.\n` +
        `If you paid online, refund will be processed within 3–5 business days. Contact us for any help.`
      );
    default:
      return formatOrderReceivedMessage(order);
  }
}

module.exports = {
  formatWelcomeMessage,
  formatOrderReceivedMessage,
  formatMenuCardText,
  formatStatusReply
};
