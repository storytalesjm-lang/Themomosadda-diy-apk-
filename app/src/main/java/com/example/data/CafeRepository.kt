package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CafeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeSettings(userId: String): Flow<CafeSettings> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/settings/cafe_config"
        emitAll(
            userDoc(userId).collection("settings").document("cafe_config")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        CafeSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: CafeSettings(id = "cafe_config", userId = userId)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMenuItems(userId: String): Flow<List<MenuItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/menu_items"
        emitAll(
            userDoc(userId).collection("menu_items")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ MENU_CATEGORIES.indexOf(it.category).let { idx -> if (idx == -1) 99 else idx } }, { it.name }))
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrders(userId: String): Flow<List<CafeOrder>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/orders"
        emitAll(
            userDoc(userId).collection("orders")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CafeOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWhatsAppLogs(userId: String): Flow<List<WhatsAppMessageLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/whatsapp_logs"
        emitAll(
            userDoc(userId).collection("whatsapp_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WhatsAppMessageLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureInitialCafeData(userId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }

        val settingsRef = userDoc(uid).collection("settings").document("cafe_config")
        val settingsSnap = settingsRef.get().await()
        if (!settingsSnap.exists()) {
            settingsRef.set(
                mapOf(
                    "userId" to uid,
                    "cafeName" to "THE MOMOS ADDA",
                    "phoneNumber" to "+919876543210",
                    "upiId" to "themomosadda@okaxis",
                    "deliveryChargeInr" to 30L,
                    "freeDeliveryAboveInr" to 299L,
                    "packagingChargeInr" to 10L,
                    "acceptingOrders" to true,
                    "primaryLanguage" to CafeLanguage.BILINGUAL.name,
                    "backendBaseUrl" to "",
                    "whatsappPhoneNumberId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val menuSnap = userDoc(uid).collection("menu_items").limit(1).get().await()
        if (menuSnap.isEmpty) {
            val batch = db.batch()
            val items = defaultSeedMenuCatalog(uid)
            for (item in items) {
                val docRef = userDoc(uid).collection("menu_items").document()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "name" to item.name,
                        "nameHindi" to item.nameHindi,
                        "category" to item.category,
                        "description" to item.description,
                        "priceInr" to item.priceInr,
                        "veg" to item.veg,
                        "available" to item.available,
                        "photoKey" to item.photoKey,
                        "customPhotoUri" to item.customPhotoUri,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId")
        Result.failure(e)
    }

    suspend fun saveSettings(settings: CafeSettings): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/settings/cafe_config"
        return try {
            val cleanCafeName = settings.cafeName.trim().take(80).ifBlank { "THE MOMOS ADDA" }
            val cleanPhone = settings.phoneNumber.trim().take(20).ifBlank { "+919876543210" }
            val cleanUpi = settings.upiId.trim().take(80).ifBlank { "themomosadda@okaxis" }
            val delivery = settings.deliveryChargeInr.coerceIn(0L, 500L)
            val freeAbove = settings.freeDeliveryAboveInr.coerceIn(0L, 5000L)
            val packaging = settings.packagingChargeInr.coerceIn(0L, 200L)

            val docRef = userDoc(uid).collection("settings").document("cafe_config")
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "cafeName" to cleanCafeName,
                        "phoneNumber" to cleanPhone,
                        "upiId" to cleanUpi,
                        "deliveryChargeInr" to delivery,
                        "freeDeliveryAboveInr" to freeAbove,
                        "packagingChargeInr" to packaging,
                        "acceptingOrders" to settings.acceptingOrders,
                        "primaryLanguage" to settings.primaryLanguage,
                        "backendBaseUrl" to settings.backendBaseUrl.trim().take(300),
                        "whatsappPhoneNumberId" to settings.whatsappPhoneNumberId.trim().take(60),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "cafeName" to cleanCafeName,
                        "phoneNumber" to cleanPhone,
                        "upiId" to cleanUpi,
                        "deliveryChargeInr" to delivery,
                        "freeDeliveryAboveInr" to freeAbove,
                        "packagingChargeInr" to packaging,
                        "acceptingOrders" to settings.acceptingOrders,
                        "primaryLanguage" to settings.primaryLanguage,
                        "backendBaseUrl" to settings.backendBaseUrl.trim().take(300),
                        "whatsappPhoneNumberId" to settings.whatsappPhoneNumberId.trim().take(60),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMenuItem(item: MenuItem): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = item.name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Item name cannot be empty" }
        val cleanPrice = item.priceInr.coerceIn(1L, 10000L)
        val cleanCategory = if (item.category in MENU_CATEGORIES) item.category else MENU_CATEGORIES.first()

        val colRef = userDoc(uid).collection("menu_items")
        val docRef = if (item.id.isNotBlank()) colRef.document(item.id) else colRef.document()
        return try {
            if (item.id.isNotBlank()) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "nameHindi" to item.nameHindi.trim().take(80),
                        "category" to cleanCategory,
                        "description" to item.description.trim().take(250),
                        "priceInr" to cleanPrice,
                        "veg" to item.veg,
                        "available" to item.available,
                        "photoKey" to item.photoKey.ifBlank { "momos" }.take(40),
                        "customPhotoUri" to item.customPhotoUri.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "nameHindi" to item.nameHindi.trim().take(80),
                        "category" to cleanCategory,
                        "description" to item.description.trim().take(250),
                        "priceInr" to cleanPrice,
                        "veg" to item.veg,
                        "available" to item.available,
                        "photoKey" to item.photoKey.ifBlank { "momos" }.take(40),
                        "customPhotoUri" to item.customPhotoUri.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMenuItemAvailability(item: MenuItem): Result<Unit> =
        upsertMenuItem(item.copy(available = !item.available))

    suspend fun deleteMenuItem(itemId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/menu_items/$itemId"
        return try {
            require(itemId.isNotBlank()) { "Menu item ID cannot be blank" }
            userDoc(uid).collection("menu_items").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        order: CafeOrder,
        settings: CafeSettings
    ): Result<CafeOrder> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val colRef = userDoc(uid).collection("orders")
        val docRef = colRef.document()
        return try {
            require(order.items.isNotEmpty() && order.items.size <= 30) { "Order must have 1-30 items" }
            val cleanCustomerName = order.customerName.trim().take(80).ifBlank { "Walk-in Customer" }
            val cleanPhone = order.customerPhone.trim().take(20).ifBlank { "+919999999999" }
            val upiUri = WhatsAppTemplates.buildUpiPaymentUri(
                upiId = settings.upiId,
                cafeName = settings.cafeName,
                orderNumber = order.orderNumber,
                amountInr = order.grandTotalInr
            )

            val payload = mapOf(
                "userId" to uid,
                "orderNumber" to order.orderNumber.take(24),
                "customerName" to cleanCustomerName,
                "customerPhone" to cleanPhone,
                "orderType" to order.orderType,
                "deliveryAddress" to order.deliveryAddress.trim().take(300),
                "specialInstructions" to order.specialInstructions.trim().take(250),
                "itemsSummary" to order.itemsSummary.take(1000),
                "items" to order.items.map { it.toMap() },
                "subtotalInr" to order.subtotalInr,
                "deliveryChargeInr" to order.deliveryChargeInr,
                "packagingChargeInr" to order.packagingChargeInr,
                "grandTotalInr" to order.grandTotalInr,
                "paymentMethod" to order.paymentMethod,
                "paymentStatus" to PaymentStatus.PENDING.name,
                "paymentVerificationSource" to PaymentVerificationSource.NONE.name,
                "razorpayPaymentLinkId" to "",
                "razorpayPaymentLinkUrl" to upiUri,
                "orderStatus" to OrderStatus.RECEIVED.name,
                "sourceChannel" to order.sourceChannel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val createdOrder = order.copy(
                id = docRef.id,
                userId = uid,
                customerName = cleanCustomerName,
                customerPhone = cleanPhone,
                razorpayPaymentLinkUrl = upiUri
            )

            // Log automated WhatsApp Order Confirmation & Payment Pending messages
            logAndOptionallyDispatchWhatsApp(
                uid = uid,
                order = createdOrder,
                eventType = WhatsAppEventType.ORDER_RECEIVED,
                settings = settings
            )
            if (order.paymentMethod != PaymentMethod.COD.name &&
                order.paymentMethod != PaymentMethod.COUNTER.name
            ) {
                logAndOptionallyDispatchWhatsApp(
                    uid = uid,
                    order = createdOrder,
                    eventType = WhatsAppEventType.PAYMENT_PENDING,
                    settings = settings
                )
            }

            Result.success(createdOrder)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(
        order: CafeOrder,
        newStatus: OrderStatus,
        settings: CafeSettings
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/orders/${order.id}"
        return try {
            require(order.id.isNotBlank()) { "Order ID cannot be blank" }
            userDoc(uid).collection("orders").document(order.id).update(
                mapOf(
                    "orderStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val event = when (newStatus) {
                OrderStatus.RECEIVED -> WhatsAppEventType.ORDER_RECEIVED
                OrderStatus.ACCEPTED -> WhatsAppEventType.ORDER_ACCEPTED
                OrderStatus.PREPARING -> WhatsAppEventType.PREPARING
                OrderStatus.READY -> WhatsAppEventType.ORDER_READY
                OrderStatus.OUT_FOR_DELIVERY -> WhatsAppEventType.OUT_FOR_DELIVERY
                OrderStatus.DELIVERED -> WhatsAppEventType.ORDER_DELIVERED
                OrderStatus.CANCELLED -> WhatsAppEventType.ORDER_CANCELLED
            }
            logAndOptionallyDispatchWhatsApp(
                uid = uid,
                order = order.copy(orderStatus = newStatus.name),
                eventType = event,
                settings = settings
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Cash at Counter / COD cash settlement by Cafe Owner.
     * Note: Online UPI / Razorpay orders are NEVER marked paid via screenshots;
     * online orders are verified via Razorpay webhook or backend sync.
     */
    suspend fun settleCashPayment(
        order: CafeOrder,
        source: PaymentVerificationSource,
        settings: CafeSettings
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/orders/${order.id}"
        return try {
            require(source == PaymentVerificationSource.COUNTER_CASH || source == PaymentVerificationSource.COD_CASH) {
                "Manual settlement is only permitted for Cash at Counter or COD."
            }
            userDoc(uid).collection("orders").document(order.id).update(
                mapOf(
                    "paymentStatus" to PaymentStatus.PAID.name,
                    "paymentVerificationSource" to source.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logAndOptionallyDispatchWhatsApp(
                uid = uid,
                order = order.copy(
                    paymentStatus = PaymentStatus.PAID.name,
                    paymentVerificationSource = source.name
                ),
                eventType = WhatsAppEventType.PAYMENT_SUCCESS,
                settings = settings
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logCustomWhatsAppEvent(
        recipientPhone: String,
        orderNumber: String,
        eventType: WhatsAppEventType,
        messageBody: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = userDoc(uid).collection("whatsapp_logs").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "orderNumber" to orderNumber.take(24),
                    "recipientPhone" to recipientPhone.ifBlank { "+919876543210" }.take(20),
                    "eventType" to eventType.name,
                    "messageBody" to messageBody.take(2500),
                    "deliveryState" to "SIMULATED_LOCAL",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun logAndOptionallyDispatchWhatsApp(
        uid: String,
        order: CafeOrder,
        eventType: WhatsAppEventType,
        settings: CafeSettings
    ) {
        val messageBody = WhatsAppTemplates.replyForEvent(eventType, order)
        val baseUrl = settings.backendBaseUrl.trim().trimEnd('/')
        var deliveryState = "SIMULATED_LOCAL"

        if (baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            val dispatched = withContext(Dispatchers.IO) {
                try {
                    val json = JSONObject().apply {
                        put("eventType", eventType.name)
                        put("ownerUid", uid)
                    }.toString()
                    val req = Request.Builder()
                        .url("$baseUrl/api/orders/${order.id}/notify")
                        .post(json.toRequestBody("application/json".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().use { resp -> resp.isSuccessful }
                } catch (_: Exception) {
                    false
                }
            }
            if (dispatched) {
                deliveryState = "SENT_VIA_CLOUD_API"
                return
            }
        }

        val logRef = userDoc(uid).collection("whatsapp_logs").document()
        logRef.set(
            mapOf(
                "userId" to uid,
                "orderNumber" to order.orderNumber.take(24),
                "recipientPhone" to order.customerPhone.take(20),
                "eventType" to eventType.name,
                "messageBody" to messageBody.take(2500),
                "deliveryState" to deliveryState,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}
