package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOut
import com.example.data.CafeLanguage
import com.example.data.CafeSettings
import com.example.data.DailySalesSummary
import com.example.ui.theme.SaffronSoft
import com.example.ui.theme.WhatsAppDark
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SalesAndSettingsScreen(
    currentUserId: String,
    settings: CafeSettings,
    salesSummary: DailySalesSummary,
    onSaveSettings: (CafeSettings) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var cafeName by remember(settings.cafeName) { mutableStateOf(settings.cafeName) }
    var phone by remember(settings.phoneNumber) { mutableStateOf(settings.phoneNumber) }
    var upiId by remember(settings.upiId) { mutableStateOf(settings.upiId) }
    var deliveryCharge by remember(settings.deliveryChargeInr) { mutableStateOf(settings.deliveryChargeInr.toString()) }
    var freeAbove by remember(settings.freeDeliveryAboveInr) { mutableStateOf(settings.freeDeliveryAboveInr.toString()) }
    var packagingCharge by remember(settings.packagingChargeInr) { mutableStateOf(settings.packagingChargeInr.toString()) }
    var acceptingOrders by remember(settings.acceptingOrders) { mutableStateOf(settings.acceptingOrders) }
    var primaryLanguage by remember(settings.primaryLanguage) { mutableStateOf(settings.primaryLanguage) }
    var backendBaseUrl by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }
    var waPhoneId by remember(settings.whatsappPhoneNumberId) { mutableStateOf(settings.whatsappPhoneNumberId) }

    val ownerEmail = Firebase.auth.currentUser?.email ?: "Cafe Owner"

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Daily Sales Overview (₹ INR)", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SalesStatTile("Paid Revenue", "₹${salesSummary.paidRevenueInr}", WhatsAppSoft, WhatsAppDark, Modifier.weight(1f))
                        SalesStatTile("Total Orders", "${salesSummary.totalOrders}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SalesStatTile("Razorpay Verified", "${salesSummary.onlineVerifiedCount} orders", WhatsAppSoft, WhatsAppDark, Modifier.weight(1f))
                        SalesStatTile("Cash / COD Paid", "${salesSummary.cashCollectedCount} orders", SaffronSoft, Color(0xFF92400E), Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cafe, Delivery Charges & UPI Settings", style = MaterialTheme.typography.titleLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Accepting New Orders", style = MaterialTheme.typography.titleMedium)
                        Switch(checked = acceptingOrders, onCheckedChange = { acceptingOrders = it })
                    }

                    OutlinedTextField(
                        value = cafeName,
                        onValueChange = { cafeName = it },
                        label = { Text("Cafe Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Cafe Support Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("Merchant UPI ID (for dynamic QR)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = deliveryCharge,
                            onValueChange = { deliveryCharge = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Delivery ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = freeAbove,
                            onValueChange = { freeAbove = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Free Above ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = packagingCharge,
                            onValueChange = { packagingCharge = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Pack ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Bot Language", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CafeLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = primaryLanguage == lang.name,
                                onClick = { primaryLanguage = lang.name },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = backendBaseUrl,
                        onValueChange = { backendBaseUrl = it },
                        label = { Text("Backend Webhook Server URL (Optional)") },
                        placeholder = { Text("https://your-momos-adda-backend.onrender.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = waPhoneId,
                        onValueChange = { waPhoneId = it },
                        label = { Text("WhatsApp Cloud API Phone Number ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    cafeName = cafeName,
                                    phoneNumber = phone,
                                    upiId = upiId,
                                    deliveryChargeInr = deliveryCharge.toLongOrNull() ?: 30L,
                                    freeDeliveryAboveInr = freeAbove.toLongOrNull() ?: 299L,
                                    packagingChargeInr = packagingCharge.toLongOrNull() ?: 10L,
                                    acceptingOrders = acceptingOrders,
                                    primaryLanguage = primaryLanguage,
                                    backendBaseUrl = backendBaseUrl,
                                    whatsappPhoneNumberId = waPhoneId
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppTeal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_cafe_settings_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Settings")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = WhatsAppTeal)
                        Spacer(Modifier.width(8.dp))
                        Text("Admin Account & Backend Pairing", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Signed in as: $ownerEmail", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CAFE_OWNER_UID (for backend .env):", style = MaterialTheme.typography.labelMedium)
                            Text(currentUserId, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { clipboard.setText(AnnotatedString(currentUserId)) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Owner UID")
                        }
                    }
                    Text(
                        text = "WhatsApp Webhook: /webhook/whatsapp\nRazorpay Webhook: /webhook/razorpay (payment_link.paid & payment.captured)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesStatTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = contentColor)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = contentColor)
        }
    }
}
