package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

val MENU_CATEGORIES: List<String> = listOf(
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
)

enum class OrderType(val label: String) {
    DELIVERY("Home Delivery"),
    PICKUP("Cafe Pickup");

    companion object {
        fun fromRaw(raw: String): OrderType =
            entries.firstOrNull { it.name == raw } ?: DELIVERY
    }
}

enum class OrderStatus(val label: String, val hindiLabel: String) {
    RECEIVED("Received", "प्राप्त हुआ"),
    ACCEPTED("Accepted", "स्वीकृत"),
    PREPARING("Preparing", "बन रहा है"),
    READY("Ready", "तैयार है"),
    OUT_FOR_DELIVERY("Out for Delivery", "डिलीवरी पर"),
    DELIVERED("Delivered", "डिलीवर हुआ"),
    CANCELLED("Cancelled", "रद्द");

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: RECEIVED
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI Payment"),
    GPAY("Google Pay"),
    PHONEPE("PhonePe"),
    PAYTM("Paytm"),
    RAZORPAY("Razorpay Gateway"),
    COD("Cash on Delivery"),
    COUNTER("Cash at Counter");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    PAID("Paid"),
    FAILED("Failed"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentVerificationSource(val label: String) {
    NONE("Awaiting Gateway/Cash"),
    RAZORPAY_WEBHOOK("Razorpay Webhook Verified"),
    COUNTER_CASH("Counter Cash Verified"),
    COD_CASH("COD Cash Collected");

    companion object {
        fun fromRaw(raw: String): PaymentVerificationSource =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WhatsAppEventType(val label: String) {
    WELCOME("Welcome Message"),
    MENU_CARD("Digital Menu Card"),
    ORDER_RECEIVED("Order Received"),
    PAYMENT_PENDING("Payment Pending"),
    PAYMENT_SUCCESS("Payment Successful"),
    ORDER_ACCEPTED("Order Accepted"),
    PREPARING("Food Preparation Started"),
    ORDER_READY("Order Ready"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    ORDER_DELIVERED("Order Delivered"),
    ORDER_CANCELLED("Order Cancelled");

    companion object {
        fun fromRaw(raw: String): WhatsAppEventType =
            entries.firstOrNull { it.name == raw } ?: ORDER_RECEIVED
    }
}

enum class CafeLanguage(val label: String) {
    BILINGUAL("Hindi + English"),
    ENGLISH("English"),
    HINDI("Hindi")
}

@Keep
@IgnoreExtraProperties
data class CafeSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cafeName: String = "THE MOMOS ADDA",
    val phoneNumber: String = "+919876543210",
    val upiId: String = "themomosadda@okaxis",
    val deliveryChargeInr: Long = 30L,
    val freeDeliveryAboveInr: Long = 299L,
    val packagingChargeInr: Long = 10L,
    val acceptingOrders: Boolean = true,
    val primaryLanguage: String = CafeLanguage.BILINGUAL.name,
    val backendBaseUrl: String = "",
    val whatsappPhoneNumberId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val nameHindi: String = "",
    val category: String = "Steam Momos",
    val description: String = "",
    val priceInr: Long = 0L,
    val veg: Boolean = true,
    val available: Boolean = true,
    val photoKey: String = "momos",
    val customPhotoUri: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val itemId: String = "",
    val name: String = "",
    val quantity: Long = 1L,
    val unitPriceInr: Long = 0L,
    val lineTotalInr: Long = 0L,
    val veg: Boolean = true
) {
    fun toMap(): Map<String, Any> = mapOf(
        "itemId" to itemId,
        "name" to name,
        "quantity" to quantity,
        "unitPriceInr" to unitPriceInr,
        "lineTotalInr" to lineTotalInr,
        "veg" to veg
    )
}

@Keep
@IgnoreExtraProperties
data class CafeOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val orderType: String = OrderType.DELIVERY.name,
    val deliveryAddress: String = "",
    val specialInstructions: String = "",
    val itemsSummary: String = "",
    val items: List<OrderLineItem> = emptyList(),
    val subtotalInr: Long = 0L,
    val deliveryChargeInr: Long = 0L,
    val packagingChargeInr: Long = 0L,
    val grandTotalInr: Long = 0L,
    val paymentMethod: String = PaymentMethod.RAZORPAY.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val paymentVerificationSource: String = PaymentVerificationSource.NONE.name,
    val razorpayPaymentLinkId: String = "",
    val razorpayPaymentLinkUrl: String = "",
    val orderStatus: String = OrderStatus.RECEIVED.name,
    val sourceChannel: String = "WHATSAPP",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhatsAppMessageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val recipientPhone: String = "",
    val eventType: String = WhatsAppEventType.WELCOME.name,
    val messageBody: String = "",
    val deliveryState: String = "SIMULATED_LOCAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CartItem(
    val menuItem: MenuItem,
    val quantity: Int
) {
    val lineTotalInr: Long get() = menuItem.priceInr * quantity
}

data class DailySalesSummary(
    val totalOrders: Int = 0,
    val activeOrders: Int = 0,
    val paidRevenueInr: Long = 0L,
    val pendingCollectionInr: Long = 0L,
    val onlineVerifiedCount: Int = 0,
    val cashCollectedCount: Int = 0
)

fun defaultSeedMenuCatalog(userId: String): List<MenuItem> = listOf(
    MenuItem(userId = userId, name = "Veg Steam Momos (8 pcs)", nameHindi = "वेज स्टीम मोमोज", category = "Steam Momos", description = "Juicy cabbage, carrot & ginger steamed dumplings with fiery red chutney.", priceInr = 70, veg = true, available = true, photoKey = "momos"),
    MenuItem(userId = userId, name = "Paneer Steam Momos (8 pcs)", nameHindi = "पनीर स्टीम मोमोज", category = "Steam Momos", description = "Soft cottage cheese & herb filling steamed fresh in bamboo baskets.", priceInr = 90, veg = true, available = true, photoKey = "momos"),
    MenuItem(userId = userId, name = "Chicken Steam Momos (8 pcs)", nameHindi = "चिकन स्टीम मोमोज", category = "Steam Momos", description = "Tender minced chicken with garlic & spring onion.", priceInr = 100, veg = false, available = true, photoKey = "momos"),

    MenuItem(userId = userId, name = "Veg Fried Momos (8 pcs)", nameHindi = "वेज फ्राइड मोमोज", category = "Fried Momos", description = "Golden crisp deep-fried veg momos served with mayo & chili dip.", priceInr = 85, veg = true, available = true, photoKey = "momos"),
    MenuItem(userId = userId, name = "Chicken Fried Momos (8 pcs)", nameHindi = "चिकन फ्राइड मोमोज", category = "Fried Momos", description = "Crunchy fried chicken momos tossed with chaat masala.", priceInr = 115, veg = false, available = true, photoKey = "momos"),

    MenuItem(userId = userId, name = "Veg Kurkure Momos (8 pcs)", nameHindi = "वेज कुरकुरे मोमोज", category = "Kurkure Momos", description = "Extra-crunchy cornflake crusted momos with creamy peri-peri dip.", priceInr = 110, veg = true, available = true, photoKey = "momos"),
    MenuItem(userId = userId, name = "Paneer Kurkure Momos (8 pcs)", nameHindi = "पनीर कुरकुरे मोमोज", category = "Kurkure Momos", description = "Signature crispy kurkure shell stuffed with spiced malai paneer.", priceInr = 130, veg = true, available = true, photoKey = "momos"),
    MenuItem(userId = userId, name = "Chicken Kurkure Momos (8 pcs)", nameHindi = "चिकन कुरकुरे मोमोज", category = "Kurkure Momos", description = "Bestseller crunchy chicken momos with Schezwan chutney.", priceInr = 140, veg = false, available = true, photoKey = "momos"),

    MenuItem(userId = userId, name = "Veg Tandoori Momos (8 pcs)", nameHindi = "वेज तंदूरी मोमोज", category = "Tandoori Momos", description = "Smoky charcoal-grilled momos coated in rich tandoori marinade & butter.", priceInr = 120, veg = true, available = true, photoKey = "momos"),
    MenuItem(userId = userId, name = "Chicken Tandoori Momos (8 pcs)", nameHindi = "चिकन तंदूरी मोमोज", category = "Tandoori Momos", description = "Char-roasted chicken momos topped with mint chutney & onion rings.", priceInr = 150, veg = false, available = true, photoKey = "momos"),

    MenuItem(userId = userId, name = "Margherita Cheese Burst Pizza", nameHindi = "मार्गेरीटा चीज़ पिज़्ज़ा", category = "Pizza", description = "8-inch hand-tossed pizza loaded with mozzarella & basil sauce.", priceInr = 160, veg = true, available = true, photoKey = "pizza_burger"),
    MenuItem(userId = userId, name = "Peppy Paneer Tikka Pizza", nameHindi = "पनीर टिक्का पिज़्ज़ा", category = "Pizza", description = "Smoky paneer cubes, capsicum, red paprika & melted cheese.", priceInr = 210, veg = true, available = true, photoKey = "pizza_burger"),
    MenuItem(userId = userId, name = "BBQ Chicken Feast Pizza", nameHindi = "बीबीक्यू चिकन पिज़्ज़ा", category = "Pizza", description = "Juicy grilled chicken chunks with smoky BBQ drizzle.", priceInr = 240, veg = false, available = true, photoKey = "pizza_burger"),

    MenuItem(userId = userId, name = "Crispy Aloo Tikki Burger", nameHindi = "आलू टिक्की बर्गर", category = "Burgers", description = "Double crunch herb aloo patty, cheese slice & tangy burger sauce.", priceInr = 75, veg = true, available = true, photoKey = "pizza_burger"),
    MenuItem(userId = userId, name = "Makhani Paneer Supreme Burger", nameHindi = "पनीर सुप्रीम बर्गर", category = "Burgers", description = "Thick crispy paneer fillet with makhani mayo & lettuce.", priceInr = 125, veg = true, available = true, photoKey = "pizza_burger"),
    MenuItem(userId = userId, name = "Spicy Chicken Zinger Burger", nameHindi = "चिकन ज़िंगर बर्गर", category = "Burgers", description = "Fiery fried chicken breast patty with jalapenos.", priceInr = 145, veg = false, available = true, photoKey = "pizza_burger"),

    MenuItem(userId = userId, name = "Double Masala Tadka Maggi", nameHindi = "मसाला तड़का मैगी", category = "Maggi", description = "Steaming street-style vegetable masala Maggi with butter.", priceInr = 60, veg = true, available = true, photoKey = "drinks_maggi"),
    MenuItem(userId = userId, name = "Cheese Corn Maggi", nameHindi = "चीज़ कॉर्न मैगी", category = "Maggi", description = "Creamy melted cheddar & sweet corn masala Maggi.", priceInr = 90, veg = true, available = true, photoKey = "drinks_maggi"),

    MenuItem(userId = userId, name = "Creamy White Sauce Pasta", nameHindi = "व्हाइट सॉस पास्ता", category = "Pasta", description = "Penne tossed in velvety Alfredo garlic cream sauce & olives.", priceInr = 140, veg = true, available = true, photoKey = "pizza_burger"),
    MenuItem(userId = userId, name = "Desi Arrabbiata Pink Pasta", nameHindi = "पिंक सॉस पास्ता", category = "Pasta", description = "Tangy tomato-cream fusion pasta with chili flakes & veggies.", priceInr = 155, veg = true, available = true, photoKey = "pizza_burger"),

    MenuItem(userId = userId, name = "Classic Salted French Fries", nameHindi = "क्लासिक फ्रेंच फ्राइज़", category = "French Fries", description = "Crisp golden potato fries with ketchup dip.", priceInr = 80, veg = true, available = true, photoKey = "pizza_burger"),
    MenuItem(userId = userId, name = "Loaded Peri-Peri Cheese Fries", nameHindi = "पेरी-पेरी चीज़ फ्राइज़", category = "French Fries", description = "Peri-peri dusted fries drizzled with warm liquid cheese.", priceInr = 120, veg = true, available = true, photoKey = "pizza_burger"),

    MenuItem(userId = userId, name = "Classic Thick Cold Coffee", nameHindi = "क्लासिक कोल्ड कॉफी", category = "Cold Coffee", description = "Rich whipped espresso cold coffee topped with cocoa.", priceInr = 95, veg = true, available = true, photoKey = "drinks_maggi"),
    MenuItem(userId = userId, name = "Brownie Fudge Cold Coffee", nameHindi = "ब्राउनी कोल्ड कॉफी", category = "Cold Coffee", description = "Chilled coffee blended with chocolate brownie chunks.", priceInr = 130, veg = true, available = true, photoKey = "drinks_maggi"),

    MenuItem(userId = userId, name = "Oreo Crumble Thick Shake", nameHindi = "ओरियो थिक शेक", category = "Shakes", description = "Creamy vanilla ice cream blended with Oreo cookies.", priceInr = 120, veg = true, available = true, photoKey = "drinks_maggi"),
    MenuItem(userId = userId, name = "KitKat Choco Crunch Shake", nameHindi = "किटकैट चॉकलेट शेक", category = "Shakes", description = "Belgian chocolate shake topped with KitKat wafer.", priceInr = 135, veg = true, available = true, photoKey = "drinks_maggi"),

    MenuItem(userId = userId, name = "Mint Virgin Mojito", nameHindi = "मिंट मोजिटो", category = "Beverages", description = "Refreshing chilled lemon, fresh mint & soda cooler.", priceInr = 75, veg = true, available = true, photoKey = "drinks_maggi"),
    MenuItem(userId = userId, name = "Masala Nimbu Soda", nameHindi = "मसाला नींबू सोडा", category = "Beverages", description = "Zesty chatpata street-style lemon sparkler.", priceInr = 55, veg = true, available = true, photoKey = "drinks_maggi")
)
