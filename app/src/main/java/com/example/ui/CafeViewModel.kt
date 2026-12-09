package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CafeOrder
import com.example.data.CafeRepository
import com.example.data.CafeSettings
import com.example.data.CartItem
import com.example.data.DailySalesSummary
import com.example.data.MenuItem
import com.example.data.OrderLineItem
import com.example.data.OrderStatus
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PaymentVerificationSource
import com.example.data.UiState
import com.example.data.WhatsAppEventType
import com.example.data.WhatsAppMessageLog
import com.example.data.WhatsAppTemplates
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CafeViewModel(
    private val repository: CafeRepository,
    val currentUserId: String
) : ViewModel() {

    val settingsState: StateFlow<UiState<CafeSettings>> = repository.observeSettings(currentUserId)
        .map<CafeSettings, UiState<CafeSettings>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load cafe settings")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val menuState: StateFlow<UiState<List<MenuItem>>> = repository.observeMenuItems(currentUserId)
        .map<List<MenuItem>, UiState<List<MenuItem>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load menu items")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val ordersState: StateFlow<UiState<List<CafeOrder>>> = repository.observeOrders(currentUserId)
        .map<List<CafeOrder>, UiState<List<CafeOrder>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load orders")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val whatsappLogsState: StateFlow<UiState<List<WhatsAppMessageLog>>> = repository.observeWhatsAppLogs(currentUserId)
        .map<List<WhatsAppMessageLog>, UiState<List<WhatsAppMessageLog>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load WhatsApp logs")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val salesSummary: StateFlow<DailySalesSummary> = ordersState
        .map { state ->
            if (state !is UiState.Success) {
                DailySalesSummary()
            } else {
                val validOrders = state.data.filter { it.orderStatus != OrderStatus.CANCELLED.name }
                val paidOrders = validOrders.filter { it.paymentStatus == PaymentStatus.PAID.name }
                val pendingOrders = validOrders.filter { it.paymentStatus == PaymentStatus.PENDING.name }
                DailySalesSummary(
                    totalOrders = validOrders.size,
                    activeOrders = validOrders.count {
                        it.orderStatus != OrderStatus.DELIVERED.name
                    },
                    paidRevenueInr = paidOrders.sumOf { it.grandTotalInr },
                    pendingCollectionInr = pendingOrders.sumOf { it.grandTotalInr },
                    onlineVerifiedCount = paidOrders.count {
                        it.paymentVerificationSource == PaymentVerificationSource.RAZORPAY_WEBHOOK.name
                    },
                    cashCollectedCount = paidOrders.count {
                        it.paymentVerificationSource == PaymentVerificationSource.COUNTER_CASH.name ||
                            it.paymentVerificationSource == PaymentVerificationSource.COD_CASH.name
                    }
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DailySalesSummary()
        )

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _lastPlacedOrder = MutableStateFlow<CafeOrder?>(null)
    val lastPlacedOrder: StateFlow<CafeOrder?> = _lastPlacedOrder.asStateFlow()

    private val _snackMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackMessages = _snackMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialCafeData(currentUserId)
                .onFailure { e ->
                    Log.w(TAG, "Initial seed check warning: ${e.message}")
                }
        }
    }

    private fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return rootError.localizedMessage ?: fallback
    }

    fun addToCart(item: MenuItem) {
        if (!item.available) {
            _snackMessages.tryEmit("${item.name} is currently out of stock")
            return
        }
        _cart.update { current ->
            val existing = current.firstOrNull { it.menuItem.id == item.id }
            if (existing != null) {
                current.map {
                    if (it.menuItem.id == item.id) it.copy(quantity = it.quantity + 1) else it
                }
            } else {
                current + CartItem(menuItem = item, quantity = 1)
            }
        }
    }

    fun updateCartQuantity(itemId: String, delta: Int) {
        _cart.update { current ->
            current.mapNotNull { entry ->
                if (entry.menuItem.id != itemId) {
                    entry
                } else {
                    val nextQty = entry.quantity + delta
                    if (nextQty <= 0) null else entry.copy(quantity = nextQty)
                }
            }
        }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun placeCustomerOrder(
        customerName: String,
        customerPhone: String,
        orderType: OrderType,
        deliveryAddress: String,
        specialInstructions: String,
        paymentMethod: PaymentMethod,
        sourceChannel: String,
        settings: CafeSettings
    ) {
        val cartItems = _cart.value
        if (cartItems.isEmpty()) {
            _snackMessages.tryEmit("Please add at least one item to your cart")
            return
        }
        if (customerName.isBlank()) {
            _snackMessages.tryEmit("Please enter customer name")
            return
        }
        if (customerPhone.filter { it.isDigit() }.length < 10) {
            _snackMessages.tryEmit("Please enter a valid 10-digit mobile number")
            return
        }
        if (orderType == OrderType.DELIVERY && deliveryAddress.isBlank()) {
            _snackMessages.tryEmit("Please enter delivery address")
            return
        }

        val subtotal = cartItems.sumOf { it.lineTotalInr }
        val deliveryFee = if (orderType == OrderType.DELIVERY) {
            if (settings.freeDeliveryAboveInr > 0 && subtotal >= settings.freeDeliveryAboveInr) {
                0L
            } else {
                settings.deliveryChargeInr
            }
        } else {
            0L
        }
        val packagingFee = settings.packagingChargeInr
        val grandTotal = subtotal + deliveryFee + packagingFee
        val orderNumber = "#TMA${(1001..9999).random()}"
        val summary = cartItems.joinToString(", ") { "${it.quantity}x ${it.menuItem.name}" }
        val lineItems = cartItems.map {
            OrderLineItem(
                itemId = it.menuItem.id,
                name = it.menuItem.name,
                quantity = it.quantity.toLong(),
                unitPriceInr = it.menuItem.priceInr,
                lineTotalInr = it.lineTotalInr,
                veg = it.menuItem.veg
            )
        }

        val draftOrder = CafeOrder(
            userId = currentUserId,
            orderNumber = orderNumber,
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            orderType = orderType.name,
            deliveryAddress = if (orderType == OrderType.DELIVERY) deliveryAddress.trim() else "Cafe Pickup Counter",
            specialInstructions = specialInstructions.trim(),
            itemsSummary = summary,
            items = lineItems,
            subtotalInr = subtotal,
            deliveryChargeInr = deliveryFee,
            packagingChargeInr = packagingFee,
            grandTotalInr = grandTotal,
            paymentMethod = paymentMethod.name,
            paymentStatus = PaymentStatus.PENDING.name,
            paymentVerificationSource = PaymentVerificationSource.NONE.name,
            orderStatus = OrderStatus.RECEIVED.name,
            sourceChannel = sourceChannel
        )

        viewModelScope.launch {
            repository.placeOrder(draftOrder, settings)
                .onSuccess { created ->
                    _cart.value = emptyList()
                    _lastPlacedOrder.value = created
                    _snackMessages.tryEmit("Order ${created.orderNumber} received & WhatsApp confirmation logged!")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to place order")
                }
        }
    }

    fun dismissLastPlacedOrder() {
        _lastPlacedOrder.value = null
    }

    fun updateOrderStatus(order: CafeOrder, newStatus: OrderStatus, settings: CafeSettings) {
        viewModelScope.launch {
            repository.updateOrderStatus(order, newStatus, settings)
                .onSuccess {
                    _snackMessages.tryEmit("Order ${order.orderNumber} -> ${newStatus.label} (WhatsApp reply sent)")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to update order status")
                }
        }
    }

    fun settleCashPayment(order: CafeOrder, source: PaymentVerificationSource, settings: CafeSettings) {
        viewModelScope.launch {
            repository.settleCashPayment(order, source, settings)
                .onSuccess {
                    _snackMessages.tryEmit("Payment verified for ${order.orderNumber} (${source.label})")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to settle payment")
                }
        }
    }

    fun toggleMenuAvailability(item: MenuItem) {
        viewModelScope.launch {
            repository.toggleMenuItemAvailability(item)
                .onSuccess {
                    val stateLabel = if (!item.available) "Available" else "Out of Stock"
                    _snackMessages.tryEmit("${item.name} marked $stateLabel")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to update item")
                }
        }
    }

    fun saveMenuItem(item: MenuItem) {
        viewModelScope.launch {
            repository.upsertMenuItem(item)
                .onSuccess {
                    _snackMessages.tryEmit("Saved ${item.name} (₹${item.priceInr})")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to save menu item")
                }
        }
    }

    fun deleteMenuItem(item: MenuItem) {
        viewModelScope.launch {
            repository.deleteMenuItem(item.id)
                .onSuccess {
                    _snackMessages.tryEmit("Removed ${item.name}")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to delete menu item")
                }
        }
    }

    fun saveCafeSettings(settings: CafeSettings) {
        viewModelScope.launch {
            repository.saveSettings(settings)
                .onSuccess {
                    _snackMessages.tryEmit("Cafe settings & delivery charges saved")
                }
                .onFailure { e ->
                    _snackMessages.tryEmit(e.localizedMessage ?: "Failed to save settings")
                }
        }
    }

    fun logSimulatedBotReply(
        recipientPhone: String,
        orderNumber: String,
        eventType: WhatsAppEventType,
        messageBody: String
    ) {
        viewModelScope.launch {
            repository.logCustomWhatsAppEvent(recipientPhone, orderNumber, eventType, messageBody)
        }
    }

    private companion object {
        const val TAG = "CafeVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
