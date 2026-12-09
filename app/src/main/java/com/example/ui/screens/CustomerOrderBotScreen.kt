package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CafeOrder
import com.example.data.CafeSettings
import com.example.data.CartItem
import com.example.data.MENU_CATEGORIES
import com.example.data.MenuItem
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.UiState
import com.example.data.WhatsAppEventType
import com.example.data.WhatsAppMessageLog
import com.example.data.WhatsAppTemplates
import com.example.ui.components.FoodImageThumb
import com.example.ui.components.StatusPill
import com.example.ui.components.UpiPaymentQrDialog
import com.example.ui.components.VegNonVegMark
import com.example.ui.theme.WhatsAppDark
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal

@Composable
fun CustomerOrderBotScreen(
    menuState: UiState<List<MenuItem>>,
    cart: List<CartItem>,
    settings: CafeSettings,
    lastPlacedOrder: CafeOrder?,
    whatsappLogsState: UiState<List<WhatsAppMessageLog>>,
    onAddToCart: (MenuItem) -> Unit,
    onUpdateCartQuantity: (String, Int) -> Unit,
    onPlaceOrder: (String, String, OrderType, String, String, PaymentMethod, String) -> Unit,
    onDismissLastOrder: () -> Unit,
    onLogSimulatedReply: (String, String, WhatsAppEventType, String) -> Unit
) {
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Place Order, 1 = WhatsApp Bot & Replies
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var qrOrder by remember { mutableStateOf<CafeOrder?>(null) }

    qrOrder?.let { target ->
        UpiPaymentQrDialog(
            order = target,
            settings = settings,
            onDismiss = { qrOrder = null }
        )
    }

    lastPlacedOrder?.let { placed ->
        OrderConfirmationDialog(
            order = placed,
            onShowQr = { qrOrder = placed },
            onDismiss = onDismissLastOrder
        )
    }

    if (showCheckoutDialog) {
        CheckoutDialog(
            cart = cart,
            settings = settings,
            onUpdateCartQuantity = onUpdateCartQuantity,
            onDismiss = { showCheckoutDialog = false },
            onConfirmOrder = { name, phone, type, address, notes, method ->
                onPlaceOrder(name, phone, type, address, notes, method, "WHATSAPP")
                showCheckoutDialog = false
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = modeIndex == 0,
                onClick = { modeIndex = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("tab_customer_ordering")
            ) {
                Text("Order Now (Menu & Cart)")
            }
            SegmentedButton(
                selected = modeIndex == 1,
                onClick = { modeIndex = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("tab_whatsapp_bot")
            ) {
                Text("WhatsApp Bot & Logs")
            }
        }

        if (modeIndex == 0) {
            CustomerMenuOrderPane(
                menuState = menuState,
                cart = cart,
                onAddToCart = onAddToCart,
                onUpdateCartQuantity = onUpdateCartQuantity,
                onOpenCheckout = { showCheckoutDialog = true }
            )
        } else {
            WhatsAppBotSimulatorPane(
                menuItems = (menuState as? UiState.Success)?.data ?: emptyList(),
                settings = settings,
                logsState = whatsappLogsState,
                onLogSimulatedReply = onLogSimulatedReply
            )
        }
    }
}

@Composable
private fun CustomerMenuOrderPane(
    menuState: UiState<List<MenuItem>>,
    cart: List<CartItem>,
    onAddToCart: (MenuItem) -> Unit,
    onUpdateCartQuantity: (String, Int) -> Unit,
    onOpenCheckout: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var vegOnly by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = vegOnly,
                    onClick = { vegOnly = !vegOnly },
                    label = { Text("Veg Only") }
                )
                FilterChip(
                    selected = selectedCategory == "All",
                    onClick = { selectedCategory = "All" },
                    label = { Text("All Categories") }
                )
                MENU_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            when (menuState) {
                UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(menuState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val items = menuState.data.filter {
                        (selectedCategory == "All" || it.category == selectedCategory) && (!vegOnly || it.veg)
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { it.id }) { item ->
                            val qty = cart.firstOrNull { it.menuItem.id == item.id }?.quantity ?: 0
                            CustomerDishCard(
                                item = item,
                                quantityInCart = qty,
                                onAdd = { onAddToCart(item) },
                                onDec = { onUpdateCartQuantity(item.id, -1) },
                                onInc = { onUpdateCartQuantity(item.id, 1) }
                            )
                        }
                    }
                }
            }
        }

        if (cart.isNotEmpty()) {
            val totalQty = cart.sumOf { it.quantity }
            val subtotal = cart.sumOf { it.lineTotalInr }
            Surface(
                color = WhatsAppTeal,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("$totalQty items in cart", style = MaterialTheme.typography.labelMedium, color = WhatsAppSoft)
                        Text("Subtotal: ₹$subtotal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onOpenCheckout,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = WhatsAppDark),
                        modifier = Modifier.testTag("view_cart_checkout_btn")
                    ) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Order Now")
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerDishCard(
    item: MenuItem,
    quantityInCart: Int,
    onAdd: () -> Unit,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FoodImageThumb(
                photoKey = item.photoKey,
                customPhotoUri = item.customPhotoUri,
                contentDescription = item.name,
                modifier = Modifier.size(86.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VegNonVegMark(veg = item.veg)
                    Text(item.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                Text("₹${item.priceInr}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(8.dp))
            if (!item.available) {
                StatusPill(
                    text = "Unavailable",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            } else if (quantityInCart == 0) {
                Button(
                    onClick = onAdd,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_dish_${item.id}")
                ) {
                    Text("Order Now")
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDec, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                        }
                        Text("$quantityInCart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onInc, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckoutDialog(
    cart: List<CartItem>,
    settings: CafeSettings,
    onUpdateCartQuantity: (String, Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirmOrder: (String, String, OrderType, String, String, PaymentMethod) -> Unit
) {
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var orderType by remember { mutableStateOf(OrderType.DELIVERY) }
    var address by remember { mutableStateOf("") }
    var specialInstructions by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }

    val subtotal = cart.sumOf { it.lineTotalInr }
    val deliveryFee = if (orderType == OrderType.DELIVERY) {
        if (settings.freeDeliveryAboveInr > 0 && subtotal >= settings.freeDeliveryAboveInr) 0L else settings.deliveryChargeInr
    } else 0L
    val packagingFee = settings.packagingChargeInr
    val grandTotal = subtotal + deliveryFee + packagingFee

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cart & Checkout — THE MOMOS ADDA") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                cart.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.menuItem.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("₹${entry.menuItem.priceInr} × ${entry.quantity} = ₹${entry.lineTotalInr}", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onUpdateCartQuantity(entry.menuItem.id, -1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Remove, contentDescription = "Remove one", modifier = Modifier.size(16.dp))
                            }
                            Text("${entry.quantity}")
                            IconButton(onClick = { onUpdateCartQuantity(entry.menuItem.id, 1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Add, contentDescription = "Add one", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("Subtotal: ₹$subtotal  |  Delivery: ₹$deliveryFee  |  Pack: ₹$packagingFee", style = MaterialTheme.typography.labelMedium)
                Text("Grand Total: ₹$grandTotal", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("WhatsApp Mobile (+91...)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrderType.entries.forEach { type ->
                        FilterChip(
                            selected = orderType == type,
                            onClick = { orderType = type },
                            label = { Text(type.label) }
                        )
                    }
                }

                if (orderType == OrderType.DELIVERY) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Delivery Address") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                    )
                }

                OutlinedTextField(
                    value = specialInstructions,
                    onValueChange = { specialInstructions = it },
                    label = { Text("Special Instructions (e.g. Extra red chutney)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmOrder(customerName, customerPhone, orderType, address, specialInstructions, paymentMethod)
                },
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppTeal),
                modifier = Modifier.testTag("confirm_whatsapp_order_btn")
            ) {
                Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Confirm Order (₹$grandTotal)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Back") }
        }
    )
}

@Composable
private fun OrderConfirmationDialog(
    order: CafeOrder,
    onShowQr: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val confirmationText = remember(order) { WhatsAppTemplates.orderReceivedMessage(order) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = WhatsAppTeal)
                Spacer(Modifier.width(8.dp))
                Text("WhatsApp Confirmation Sent")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = WhatsAppSoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = confirmationText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WhatsAppDark,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedButton(
                    onClick = {
                        val waIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://wa.me/?text=${Uri.encode(confirmationText)}")
                        )
                        runCatching { context.startActivity(waIntent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open in WhatsApp")
                }
            }
        },
        confirmButton = {
            Button(onClick = onShowQr) {
                Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("View Payment QR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatsAppBotSimulatorPane(
    menuItems: List<MenuItem>,
    settings: CafeSettings,
    logsState: UiState<List<WhatsAppMessageLog>>,
    onLogSimulatedReply: (String, String, WhatsAppEventType, String) -> Unit
) {
    var customerInput by remember { mutableStateOf("Hi") }
    var previewTitle by remember { mutableStateOf("Welcome Message") }
    var previewBody by remember { mutableStateOf(WhatsAppTemplates.welcomeMessage()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Test Official WhatsApp Auto-Replies", style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customerInput,
                            onValueChange = { customerInput = it },
                            label = { Text("Customer sends (Hi, 1, 2, 3, 4, 5)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val norm = customerInput.trim().lowercase()
                                val (event, title, body) = when (norm) {
                                    "1", "view menu" -> Triple(WhatsAppEventType.MENU_CARD, "Digital Menu Card", WhatsAppTemplates.menuCardMessage(menuItems))
                                    "3", "payment" -> Triple(WhatsAppEventType.PAYMENT_PENDING, "Payment Options", "💳 Pay via UPI (${settings.upiId}), Google Pay, PhonePe, Paytm, Razorpay, Cash on Delivery, or Cash at Counter.")
                                    "5", "contact us" -> Triple(WhatsAppEventType.WELCOME, "Contact THE MOMOS ADDA", "📞 ${settings.cafeName}\n☎️ ${settings.phoneNumber}\n🕒 11:00 AM - 11:00 PM Daily")
                                    else -> Triple(WhatsAppEventType.WELCOME, "Welcome Message", WhatsAppTemplates.welcomeMessage())
                                }
                                previewTitle = title
                                previewBody = body
                                onLogSimulatedReply(settings.phoneNumber, "", event, body)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppTeal)
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = "Simulate reply", modifier = Modifier.size(18.dp))
                        }
                    }

                    Text("All 11 Automated WhatsApp Event Previews", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val sampleOrder = CafeOrder(
                            orderNumber = "#TMA1001",
                            itemsSummary = "2x Veg Steam Momos, 1x Cold Coffee",
                            grandTotalInr = 240,
                            deliveryAddress = "Sector 15, Noida"
                        )
                        WhatsAppEventType.entries.forEach { evt ->
                            FilterChip(
                                selected = previewTitle == evt.label,
                                onClick = {
                                    previewTitle = evt.label
                                    previewBody = if (evt == WhatsAppEventType.MENU_CARD) {
                                        WhatsAppTemplates.menuCardMessage(menuItems)
                                    } else {
                                        WhatsAppTemplates.replyForEvent(evt, sampleOrder)
                                    }
                                },
                                label = { Text(evt.label) }
                            )
                        }
                    }

                    Surface(
                        color = WhatsAppSoft,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(previewTitle, style = MaterialTheme.typography.labelLarge, color = WhatsAppDark)
                            Spacer(Modifier.height(4.dp))
                            Text(previewBody, style = MaterialTheme.typography.bodyMedium, color = WhatsAppDark)
                        }
                    }
                }
            }
        }

        item {
            Text("Recent WhatsApp Message Audit Log", style = MaterialTheme.typography.titleLarge)
        }

        when (logsState) {
            UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(logsState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                if (logsState.data.isEmpty()) {
                    item {
                        Text(
                            "No WhatsApp messages logged yet. Place an order or test a greeting above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(logsState.data, key = { it.id }) { log ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.eventType} ${log.orderNumber}", style = MaterialTheme.typography.labelLarge)
                                    StatusPill(
                                        text = log.deliveryState,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("To: ${log.recipientPhone}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(log.messageBody, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                            }
                        }
                    }
                }
            }
        }
    }
}
