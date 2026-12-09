package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CafeOrder
import com.example.data.CafeSettings
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PaymentVerificationSource
import com.example.data.WhatsAppTemplates
import com.example.ui.theme.NonVegRed
import com.example.ui.theme.SaffronDark
import com.example.ui.theme.SaffronSoft
import com.example.ui.theme.VegGreen
import com.example.ui.theme.WhatsAppDark
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal

@Composable
fun FoodImageThumb(
    photoKey: String,
    customPhotoUri: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val fallbackRes = when (photoKey) {
        "pizza_burger" -> R.drawable.img_food_pizza_burger_1796335717975
        "drinks_maggi" -> R.drawable.img_food_drinks_maggi_1796335719168
        else -> R.drawable.img_food_momos_1796335717313
    }

    if (customPhotoUri.isNotBlank()) {
        AsyncImage(
            model = customPhotoUri,
            contentDescription = contentDescription,
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop,
            error = painterResource(id = fallbackRes),
            placeholder = painterResource(id = fallbackRes)
        )
    } else {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun VegNonVegMark(
    veg: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (veg) VegGreen else NonVegRed
    Box(
        modifier = modifier
            .size(16.dp)
            .border(1.5.dp, tint, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(tint, CircleShape)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun OrderStatusChip(status: OrderStatus) {
    val (bg, fg) = when (status) {
        OrderStatus.RECEIVED -> SaffronSoft to SaffronDark
        OrderStatus.ACCEPTED -> Color(0xFFE0F2FE) to Color(0xFF075985)
        OrderStatus.PREPARING -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        OrderStatus.READY -> Color(0xFFEDE9FE) to Color(0xFF5B21B6)
        OrderStatus.OUT_FOR_DELIVERY -> Color(0xFFCCFBF1) to Color(0xFF115E59)
        OrderStatus.DELIVERED -> WhatsAppSoft to WhatsAppDark
        OrderStatus.CANCELLED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg)
}

@Composable
fun PaymentStatusChip(
    status: PaymentStatus,
    source: PaymentVerificationSource
) {
    val (bg, fg) = when (status) {
        PaymentStatus.PAID -> WhatsAppSoft to WhatsAppDark
        PaymentStatus.PENDING -> SaffronSoft to SaffronDark
        PaymentStatus.FAILED, PaymentStatus.REFUNDED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
    }
    val label = if (status == PaymentStatus.PAID) {
        "Paid (${source.label})"
    } else {
        "Payment ${status.label}"
    }
    StatusPill(text = label, containerColor = bg, contentColor = fg)
}

@Composable
fun UpiPaymentQrDialog(
    order: CafeOrder,
    settings: CafeSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val upiUri = remember(order.orderNumber, order.grandTotalInr, settings.upiId) {
        order.razorpayPaymentLinkUrl.ifBlank {
            WhatsAppTemplates.buildUpiPaymentUri(
                upiId = settings.upiId,
                cafeName = settings.cafeName,
                orderNumber = order.orderNumber,
                amountInr = order.grandTotalInr
            )
        }
    }
    val qrBitmap = remember(upiUri) { WhatsAppTemplates.generateQrBitmap(upiUri, 420) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Pay ${order.orderNumber}", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close payment dialog")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "₹${order.grandTotalInr}",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Accepted: UPI • Google Pay • PhonePe • Paytm • Razorpay",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = Color.White,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Dynamic UPI QR code for ₹${order.grandTotalInr}",
                            modifier = Modifier
                                .size(200.dp)
                                .padding(12.dp)
                        )
                    }
                }

                Text(
                    text = "UPI ID: ${settings.upiId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = SaffronSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = SaffronDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Webhook Security Policy: Online payments are confirmed ONLY via Razorpay gateway webhooks—never by customer screenshots.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SaffronDark
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
                    runCatching { context.startActivity(intent) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppTeal),
                modifier = Modifier.testTag("launch_upi_app_button")
            ) {
                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pay via UPI / GPay / PhonePe")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
