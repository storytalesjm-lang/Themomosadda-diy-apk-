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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CafeOrder
import com.example.data.CafeSettings
import com.example.data.DailySalesSummary
import com.example.data.OrderStatus
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PaymentVerificationSource
import com.example.data.UiState
import com.example.ui.components.OrderStatusChip
import com.example.ui.components.PaymentStatusChip
import com.example.ui.components.StatusPill
import com.example.ui.components.UpiPaymentQrDialog
import com.example.ui.theme.SaffronSoft
import com.example.ui.theme.WhatsAppDark
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal
import com.example.utils.BillPrinter

private enum class OrderFilterTab(val label: String) {
    ALL("All Orders"),
    NEW("New"),
    KITCHEN("Preparing / Ready"),
    DELIVERY("Out / Done"),
    CANCELLED("Cancelled")
}

@Composable
fun OrdersScreen(
    ordersState: UiState<List<CafeOrder>>,
    settings: CafeSettings,
    salesSummary: DailySalesSummary,
    onUpdateOrderStatus: (CafeOrder, OrderStatus) -> Unit,
    onSettleCashPayment: (CafeOrder, PaymentVerificationSource) -> Unit,
    onGoToPlaceOrder: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(OrderFilterTab.ALL) }
    var qrOrder by remember { mutableStateOf<CafeOrder?>(null) }

    qrOrder?.let { target ->
        UpiPaymentQrDialog(
            order = target,
            settings = settings,
            onDismiss = { qrOrder = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Daily quick pulse strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PulseMetricCard(
                label = "Paid Sales",
                value = "₹${salesSummary.paidRevenueInr}",
                container = WhatsAppSoft,
                accent = WhatsAppDark,
                modifier = Modifier.weight(1f)
            )
            PulseMetricCard(
                label = "Active Orders",
                value = "${salesSummary.activeOrders}",
                container = MaterialTheme.colorScheme.primaryContainer,
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            PulseMetricCard(
                label = "Pending ₹",
                value = "₹${salesSummary.pendingCollectionInr}",
                container = SaffronSoft,
                accent = Color(0xFF92400E),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderFilterTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("orders_filter_${tab.name.lowercase()}")
                )
            }
        }

        when (ordersState) {
            UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(ordersState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = ordersState.data.filter { order ->
                    when (selectedTab) {
                        OrderFilterTab.ALL -> true
                        OrderFilterTab.NEW -> order.orderStatus == OrderStatus.RECEIVED.name
                        OrderFilterTab.KITCHEN -> order.orderStatus in listOf(
                            OrderStatus.ACCEPTED.name,
                            OrderStatus.PREPARING.name,
                            OrderStatus.READY.name
                        )
                        OrderFilterTab.DELIVERY -> order.orderStatus in listOf(
                            OrderStatus.OUT_FOR_DELIVERY.name,
                            OrderStatus.DELIVERED.name
                        )
                        OrderFilterTab.CANCELLED -> order.orderStatus == OrderStatus.CANCELLED.name
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyOrdersView(onGoToPlaceOrder = onGoToPlaceOrder)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { order ->
                            AdminOrderCard(
                                order = order,
                                onAccept = { onUpdateOrderStatus(order, OrderStatus.ACCEPTED) },
                                onReject = { onUpdateOrderStatus(order, OrderStatus.CANCELLED) },
                                onAdvanceStatus = { next -> onUpdateOrderStatus(order, next) },
                                onShowQr = { qrOrder = order },
                                onCollectCash = {
                                    val src = if (order.paymentMethod == PaymentMethod.COD.name) {
                                        PaymentVerificationSource.COD_CASH
                                    } else {
                                        PaymentVerificationSource.COUNTER_CASH
                                    }
                                    onSettleCashPayment(order, src)
                                },
                                onPrintBill = { BillPrinter.printCustomerBill(context, order, settings) },
                                onCallCustomer = {
                                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))
                                    runCatching { context.startActivity(dial) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseMetricCard(
    label: String,
    value: String,
    container: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun EmptyOrdersView(onGoToPlaceOrder: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ShoppingBag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "No Orders Yet",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Incoming WhatsApp Cloud API orders and walk-in orders will appear here in real time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onGoToPlaceOrder,
                modifier = Modifier.testTag("empty_orders_place_order_btn")
            ) {
                Text("Simulate / Take Customer Order")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrderCard(
    order: CafeOrder,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onAdvanceStatus: (OrderStatus) -> Unit,
    onShowQr: () -> Unit,
    onCollectCash: () -> Unit,
    onPrintBill: () -> Unit,
    onCallCustomer: () -> Unit
) {
    val status = OrderStatus.fromRaw(order.orderStatus)
    val payStatus = PaymentStatus.fromRaw(order.paymentStatus)
    val payMethod = PaymentMethod.fromRaw(order.paymentMethod)
    val paySource = PaymentVerificationSource.fromRaw(order.paymentVerificationSource)
    val orderType = OrderType.fromRaw(order.orderType)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = order.orderNumber,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = order.sourceChannel,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "₹${order.grandTotalInr}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OrderStatusChip(status = status)
                PaymentStatusChip(status = payStatus, source = paySource)
                StatusPill(
                    text = payMethod.label,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.customerName} • ${order.customerPhone}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (orderType == OrderType.DELIVERY) Icons.Filled.LocalShipping else Icons.Filled.Storefront,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${orderType.label}: ${order.deliveryAddress}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onCallCustomer,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Call customer", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Call")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    order.items.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${line.quantity}x ${line.name}", style = MaterialTheme.typography.bodyMedium)
                            Text("₹${line.lineTotalInr}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Subtotal ₹${order.subtotalInr}  •  Delivery ₹${order.deliveryChargeInr}  •  Pack ₹${order.packagingChargeInr}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (order.specialInstructions.isNotBlank()) {
                        Text(
                            text = "Note: ${order.specialInstructions}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Admin Actions
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status == OrderStatus.RECEIVED) {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppTeal),
                        modifier = Modifier.testTag("accept_order_${order.orderNumber}")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Accept")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                } else {
                    val nextStatus = when (status) {
                        OrderStatus.ACCEPTED -> OrderStatus.PREPARING
                        OrderStatus.PREPARING -> OrderStatus.READY
                        OrderStatus.READY -> if (orderType == OrderType.DELIVERY) OrderStatus.OUT_FOR_DELIVERY else OrderStatus.DELIVERED
                        OrderStatus.OUT_FOR_DELIVERY -> OrderStatus.DELIVERED
                        else -> null
                    }
                    if (nextStatus != null) {
                        Button(
                            onClick = { onAdvanceStatus(nextStatus) },
                            modifier = Modifier.testTag("advance_order_${order.orderNumber}")
                        ) {
                            Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark ${nextStatus.label}")
                        }
                    }
                }

                if (payStatus == PaymentStatus.PENDING) {
                    if (payMethod == PaymentMethod.COD || payMethod == PaymentMethod.COUNTER) {
                        OutlinedButton(onClick = onCollectCash) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cash Collected")
                        }
                    } else {
                        OutlinedButton(onClick = onShowQr) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pay QR / Link")
                        }
                    }
                }

                OutlinedButton(onClick = onPrintBill) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print Bill")
                }
            }
        }
    }
}
