package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

object WhatsAppTemplates {

    fun welcomeMessage(): String = """
🙏 Welcome to THE MOMOS ADDA!
Delicious Momos, Pizza, Burgers & More! 😋

Welcome! Please choose an option:

1. 🍽️ View Menu
2. 🛒 Place Order
3. 💰 Payment
4. 📦 Track My Order
5. 📞 Contact Us
    """.trimIndent()

    fun menuCardMessage(items: List<MenuItem>): String {
        val sb = StringBuilder()
        sb.appendLine("🍽️ *THE MOMOS ADDA — DIGITAL MENU CARD*")
        sb.appendLine("🟢 Veg | 🔴 Non-Veg")
        sb.appendLine()
        for (cat in MENU_CATEGORIES) {
            val catItems = items.filter { it.category == cat }
            if (catItems.isEmpty()) continue
            sb.appendLine("*$cat*")
            for (item in catItems) {
                val vegDot = if (item.veg) "🟢" else "🔴"
                val avail = if (item.available) "" else " _(Out of Stock)_"
                sb.appendLine("• $vegDot ${item.name} — ₹${item.priceInr}$avail")
            }
            sb.appendLine()
        }
        sb.append("Tap *Order Now* or reply *2* to select items & quantity! 🛒")
        return sb.toString()
    }

    fun orderReceivedMessage(order: CafeOrder): String {
        val payStatus = PaymentStatus.fromRaw(order.paymentStatus).label
        val ordStatus = OrderStatus.fromRaw(order.orderStatus).label
        return """
🎉 Your order has been successfully received!

🏪 THE MOMOS ADDA
🧾 Order Number: ${order.orderNumber}
🍽️ Order Details: ${order.itemsSummary}
💰 Total Amount: ₹${order.grandTotalInr}
💳 Payment Status: $payStatus
⏳ Order Status: $ordStatus

Thank you for ordering with us ❤️
        """.trimIndent()
    }

    fun replyForEvent(
        eventType: WhatsAppEventType,
        order: CafeOrder,
        paymentLink: String = order.razorpayPaymentLinkUrl
    ): String = when (eventType) {
        WhatsAppEventType.WELCOME -> welcomeMessage()
        WhatsAppEventType.MENU_CARD -> "🍽️ Digital Menu Card sent with live food photos, Veg/Non-Veg tags, and INR prices."
        WhatsAppEventType.ORDER_RECEIVED -> orderReceivedMessage(order)
        WhatsAppEventType.PAYMENT_PENDING -> buildString {
            appendLine("💳 *Payment Pending for ${order.orderNumber}*")
            appendLine("Amount Due: ₹${order.grandTotalInr}")
            if (paymentLink.isNotBlank()) {
                appendLine("Pay via UPI / GPay / PhonePe / Paytm / Razorpay: $paymentLink")
            } else {
                appendLine("Pay via UPI / GPay / PhonePe / Paytm or Cash on Delivery / Counter.")
            }
            append("⚠️ Note: Online payments are verified automatically by Razorpay webhook only (never via screenshots).")
        }
        WhatsAppEventType.PAYMENT_SUCCESS ->
            "✅ *Payment Successful!* Order ${order.orderNumber} (₹${order.grandTotalInr}) verified via ${PaymentVerificationSource.fromRaw(order.paymentVerificationSource).label}. धन्यवाद! ❤️"
        WhatsAppEventType.ORDER_ACCEPTED ->
            "👍 *Order Accepted!* THE MOMOS ADDA has accepted your order ${order.orderNumber}. आपका ऑर्डर स्वीकार हो गया है।"
        WhatsAppEventType.PREPARING ->
            "🔥 *Food Preparation Started!* Our chef is freshly preparing order ${order.orderNumber}. आपका खाना ताज़ा बन रहा है।"
        WhatsAppEventType.ORDER_READY ->
            if (order.orderType == OrderType.PICKUP.name) {
                "🛎️ *Order Ready!* Order ${order.orderNumber} is ready at THE MOMOS ADDA pickup counter. 🙏"
            } else {
                "🛎️ *Order Ready!* Order ${order.orderNumber} is packed and awaiting delivery rider. 🛵"
            }
        WhatsAppEventType.OUT_FOR_DELIVERY ->
            "🛵 *Out for Delivery!* Order ${order.orderNumber} is on the way to ${order.deliveryAddress}. आपका ऑर्डर रास्ते में है!"
        WhatsAppEventType.ORDER_DELIVERED ->
            "🎊 *Order Delivered!* Enjoy your meal from THE MOMOS ADDA! ❤️ ऑर्डर करने के लिए धन्यवाद!"
        WhatsAppEventType.ORDER_CANCELLED ->
            "❌ *Order Cancelled* — Order ${order.orderNumber} has been cancelled. Contact us if you need any assistance."
    }

    fun buildUpiPaymentUri(
        upiId: String,
        cafeName: String,
        orderNumber: String,
        amountInr: Long
    ): String {
        val cleanUpi = upiId.ifBlank { "themomosadda@okaxis" }
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", cleanUpi)
            .appendQueryParameter("pn", cafeName.ifBlank { "THE MOMOS ADDA" })
            .appendQueryParameter("tr", orderNumber.replace("#", ""))
            .appendQueryParameter("tn", "THE MOMOS ADDA $orderNumber")
            .appendQueryParameter("am", "$amountInr.00")
            .appendQueryParameter("cu", "INR")
            .build()
            .toString()
    }

    fun generateQrBitmap(content: String, sizePx: Int = 420): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }
}
