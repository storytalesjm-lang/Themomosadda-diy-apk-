const {
  formatWelcomeMessage,
  formatMenuCardText,
  formatOrderReceivedMessage,
  formatStatusReply
} = require("./templates");
const {
  sendWhatsAppText,
  sendInteractiveButtons,
  sendInteractiveList
} = require("./whatsappService");
const { createRazorpayPaymentLink } = require("./razorpayService");
const { getCafeFirestore, getOwnerUid, serverTimestamp, logWhatsAppMessage } = require("./firestoreAdmin");

function calculateOrderTotals(cartItems, orderType, settings) {
  const subtotalInr = cartItems.reduce((sum, item) => sum + item.unitPriceInr * item.quantity, 0);
  const packagingChargeInr = Number(settings?.packagingChargeInr ?? 10);
  let deliveryChargeInr = 0;
  if (orderType === "DELIVERY") {
    const freeAbove = Number(settings?.freeDeliveryAboveInr ?? 299);
    deliveryChargeInr = subtotalInr >= freeAbove && freeAbove > 0 ? 0 : Number(settings?.deliveryChargeInr ?? 30);
  }
  const grandTotalInr = subtotalInr + deliveryChargeInr + packagingChargeInr;
  return { subtotalInr, deliveryChargeInr, packagingChargeInr, grandTotalInr };
}

async function handleIncomingWhatsAppMessage(message, contactProfile) {
  const fromPhone = message.from;
  const ownerUid = getOwnerUid();
  const db = getCafeFirestore();

  // Security Policy: Never mark an order paid based on a payment screenshot!
  if (message.type === "image" || message.type === "document") {
    const reply =
      "⚠️ *Payment Verification Notice*\n" +
      "Thank you! For security, we do *not* confirm payments via screenshots.\n" +
      "Online payments are verified automatically within seconds by our Razorpay / UPI gateway webhook.\n\n" +
      "Reply *3* to get your official payment link or *4* to track your order.";
    await sendWhatsAppText(fromPhone, reply);
    await logWhatsAppMessage({
      ownerUid,
      orderNumber: "",
      recipientPhone: fromPhone,
      eventType: "PAYMENT_PENDING",
      messageBody: reply,
      deliveryState: "SENT_VIA_CLOUD_API"
    });
    return { action: "SCREENSHOT_REJECTED" };
  }

  const rawText = (
    message.text?.body ||
    message.interactive?.button_reply?.id ||
    message.interactive?.list_reply?.id ||
    ""
  ).trim();
  const normalized = rawText.toLowerCase();

  const sessionRef = db.collection("users").doc(ownerUid).collection("wa_sessions").doc(fromPhone);
  const sessionSnap = await sessionRef.get();
  const session = sessionSnap.exists
    ? sessionSnap.data()
    : { step: "IDLE", cart: [], customerName: contactProfile?.name || "Customer" };

  // Greeting or Menu reset
  if (["hi", "hello", "hey", "namaste", "start", "menu", "0"].includes(normalized)) {
    const welcomeText = formatWelcomeMessage();
    await sendWhatsAppText(fromPhone, welcomeText);
    await sendInteractiveButtons(fromPhone, "Quick Actions — THE MOMOS ADDA:", [
      { id: "1", title: "🍽️ View Menu" },
      { id: "2", title: "🛒 Place Order" },
      { id: "4", title: "📦 Track Order" }
    ]);
    await sessionRef.set({ ...session, step: "MAIN_MENU", updatedAt: FieldValue.serverTimestamp() });
    await logWhatsAppMessage({
      ownerUid,
      orderNumber: "",
      recipientPhone: fromPhone,
      eventType: "WELCOME",
      messageBody: welcomeText,
      deliveryState: "SENT_VIA_CLOUD_API"
    });
    return { action: "WELCOME_SENT" };
  }

  // Option 1: View Menu
  if (normalized === "1" || normalized === "view menu") {
    const menuSnap = await db.collection("users").doc(ownerUid).collection("menu_items").get();
    const menuItems = menuSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    const menuText = formatMenuCardText(menuItems);
    await sendWhatsAppText(fromPhone, menuText);

    const availableItems = menuItems.filter((m) => m.available).slice(0, 10);
    if (availableItems.length > 0) {
      await sendInteractiveList(
        fromPhone,
        "THE MOMOS ADDA Menu",
        "Tap below to add any item to your cart, or reply with item names:",
        "Order Now",
        [
          {
            title: "Popular Items",
            rows: availableItems.map((m) => ({
              id: `add_${m.id}`,
              title: m.name,
              description: `${m.veg ? "Veg" : "Non-Veg"} • ₹${m.priceInr} • ${m.category}`
            }))
          }
        ]
      );
    }

    await logWhatsAppMessage({
      ownerUid,
      orderNumber: "",
      recipientPhone: fromPhone,
      eventType: "MENU_CARD",
      messageBody: menuText,
      deliveryState: "SENT_VIA_CLOUD_API"
    });
    return { action: "MENU_SENT" };
  }

  // Interactive item add
  if (normalized.startsWith("add_")) {
    const itemId = rawText.slice(4);
    const itemSnap = await db.collection("users").doc(ownerUid).collection("menu_items").doc(itemId).get();
    if (!itemSnap.exists || !itemSnap.data().available) {
      await sendWhatsAppText(fromPhone, "Sorry, that item is currently unavailable. Reply *1* to view menu.");
      return { action: "ITEM_UNAVAILABLE" };
    }
    const item = itemSnap.data();
    const cart = Array.isArray(session.cart) ? [...session.cart] : [];
    const existing = cart.find((c) => c.itemId === itemId);
    if (existing) {
      existing.quantity += 1;
      existing.lineTotalInr = existing.quantity * existing.unitPriceInr;
    } else {
      cart.push({
        itemId,
        name: item.name,
        quantity: 1,
        unitPriceInr: Number(item.priceInr),
        lineTotalInr: Number(item.priceInr),
        veg: Boolean(item.veg)
      });
    }
    await sessionRef.set({ ...session, cart, step: "CART_ACTIVE", updatedAt: FieldValue.serverTimestamp() });
    const summary = cart.map((c) => `${c.quantity}x ${c.name} (₹${c.lineTotalInr})`).join("\n");
    await sendInteractiveButtons(
      fromPhone,
      `🛒 *Added ${item.name}!*\n\nYour Cart:\n${summary}\n\nReady to checkout?`,
      [
        { id: "1", title: "➕ Add More" },
        { id: "checkout_delivery", title: "🛵 Delivery" },
        { id: "checkout_pickup", title: "🏪 Pickup" }
      ]
    );
    return { action: "CART_UPDATED" };
  }

  // Option 2: Place Order / Checkout
  if (normalized === "2" || normalized === "place order") {
    await sendInteractiveButtons(
      fromPhone,
      "🛒 Choose your order type to begin:\n1) Home Delivery\n2) Cafe Pickup\n\n(Reply *1* first if you want to browse the menu)",
      [
        { id: "checkout_delivery", title: "🛵 Home Delivery" },
        { id: "checkout_pickup", title: "🏪 Cafe Pickup" },
        { id: "1", title: "🍽️ View Menu" }
      ]
    );
    return { action: "CHECKOUT_PROMPTED" };
  }

  if (normalized === "checkout_delivery" || normalized === "checkout_pickup") {
    const cart = Array.isArray(session.cart) ? session.cart : [];
    if (cart.length === 0) {
      await sendWhatsAppText(fromPhone, "Your cart is empty! Reply *1* to view menu and add items.");
      return { action: "EMPTY_CART" };
    }
    const orderType = normalized === "checkout_delivery" ? "DELIVERY" : "PICKUP";
    if (orderType === "DELIVERY") {
      await sessionRef.set({ ...session, orderType, step: "AWAITING_ADDRESS", updatedAt: FieldValue.serverTimestamp() });
      await sendWhatsAppText(fromPhone, "📍 Please reply with your *Full Delivery Address* (and any special instructions):");
      return { action: "AWAITING_ADDRESS" };
    }
    return finalizeWhatsAppOrder({ db, ownerUid, fromPhone, session, orderType, deliveryAddress: "Cafe Pickup Counter", sessionRef });
  }

  if (session.step === "AWAITING_ADDRESS" && rawText.length >= 5) {
    return finalizeWhatsAppOrder({
      db,
      ownerUid,
      fromPhone,
      session,
      orderType: "DELIVERY",
      deliveryAddress: rawText.slice(0, 300),
      sessionRef
    });
  }

  // Option 3: Payment
  if (normalized === "3" || normalized === "payment") {
    const ordersSnap = await db
      .collection("users")
      .doc(ownerUid)
      .collection("orders")
      .where("customerPhone", "==", fromPhone)
      .get();
    const latest = ordersSnap.docs.map((d) => ({ id: d.id, ...d.data() })).pop();
    if (!latest) {
      await sendWhatsAppText(fromPhone, "No active order found. Reply *1* to view menu & place an order.");
      return { action: "NO_ORDER_FOR_PAYMENT" };
    }
    const payMsg = formatStatusReply("PAYMENT_PENDING", latest, latest.razorpayPaymentLinkUrl);
    await sendWhatsAppText(fromPhone, payMsg);
    return { action: "PAYMENT_LINK_SENT" };
  }

  // Option 4: Track My Order
  if (normalized === "4" || normalized === "track my order") {
    const ordersSnap = await db
      .collection("users")
      .doc(ownerUid)
      .collection("orders")
      .where("customerPhone", "==", fromPhone)
      .get();
    const latest = ordersSnap.docs.map((d) => ({ id: d.id, ...d.data() })).pop();
    if (!latest) {
      await sendWhatsAppText(fromPhone, "No recent orders found for this number. Reply *1* to browse our menu!");
      return { action: "NO_ORDER_TO_TRACK" };
    }
    await sendWhatsAppText(fromPhone, formatOrderReceivedMessage(latest));
    return { action: "ORDER_TRACKED" };
  }

  // Option 5: Contact Us
  if (normalized === "5" || normalized === "contact us") {
    const contactMsg =
      "📞 *Contact THE MOMOS ADDA*\n" +
      `📍 Address: ${process.env.CAFE_ADDRESS || "Shop 12, Food Hub Market, India"}\n` +
      `☎️ Phone: ${process.env.CAFE_CONTACT_PHONE || "+919876543210"}\n` +
      "🕒 Hours: 11:00 AM – 11:00 PM (Daily)";
    await sendWhatsAppText(fromPhone, contactMsg);
    return { action: "CONTACT_SENT" };
  }

  await sendWhatsAppText(fromPhone, formatWelcomeMessage());
  return { action: "FALLBACK_WELCOME" };
}

async function finalizeWhatsAppOrder({ db, ownerUid, fromPhone, session, orderType, deliveryAddress, sessionRef }) {
  const settingsSnap = await db.collection("users").doc(ownerUid).collection("settings").doc("cafe_config").get();
  const settings = settingsSnap.exists ? settingsSnap.data() : {};
  const totals = calculateOrderTotals(session.cart, orderType, settings);
  const orderNumber = `#TMA${Math.floor(1000 + Math.random() * 9000)}`;
  const itemsSummary = session.cart.map((c) => `${c.quantity}x ${c.name}`).join(", ");
  const orderRef = db.collection("users").doc(ownerUid).collection("orders").doc();

  const paymentLink = await createRazorpayPaymentLink({
    orderId: orderRef.id,
    orderNumber,
    amountInr: totals.grandTotalInr,
    customerName: session.customerName || "WhatsApp Customer",
    customerPhone: fromPhone
  });

  const orderDoc = {
    userId: ownerUid,
    orderNumber,
    customerName: session.customerName || "WhatsApp Customer",
    customerPhone: fromPhone,
    orderType,
    deliveryAddress,
    specialInstructions: "",
    itemsSummary,
    items: session.cart,
    subtotalInr: totals.subtotalInr,
    deliveryChargeInr: totals.deliveryChargeInr,
    packagingChargeInr: totals.packagingChargeInr,
    grandTotalInr: totals.grandTotalInr,
    paymentMethod: "RAZORPAY",
    paymentStatus: "PENDING",
    paymentVerificationSource: "NONE",
    razorpayPaymentLinkId: paymentLink.paymentLinkId,
    razorpayPaymentLinkUrl: paymentLink.shortUrl,
    orderStatus: "RECEIVED",
    sourceChannel: "WHATSAPP",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  };

  await orderRef.set(orderDoc);
  await sessionRef.set({ ...session, cart: [], step: "IDLE", updatedAt: FieldValue.serverTimestamp() });

  const confirmText = formatOrderReceivedMessage(orderDoc);
  const payText = formatStatusReply("PAYMENT_PENDING", orderDoc, paymentLink.shortUrl);
  await sendWhatsAppText(fromPhone, confirmText);
  await sendWhatsAppText(fromPhone, payText);

  await logWhatsAppMessage({
    ownerUid,
    orderNumber,
    recipientPhone: fromPhone,
    eventType: "ORDER_RECEIVED",
    messageBody: confirmText,
    deliveryState: "SENT_VIA_CLOUD_API"
  });
  await logWhatsAppMessage({
    ownerUid,
    orderNumber,
    recipientPhone: fromPhone,
    eventType: "PAYMENT_PENDING",
    messageBody: payText,
    deliveryState: "SENT_VIA_CLOUD_API"
  });

  return { action: "ORDER_CREATED", orderId: orderRef.id, orderNumber };
}

module.exports = {
  calculateOrderTotals,
  handleIncomingWhatsAppMessage
};
