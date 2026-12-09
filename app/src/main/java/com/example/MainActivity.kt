package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CafeRepository
import com.example.data.CafeSettings
import com.example.data.UiState
import com.example.ui.CafeViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomerOrderBotScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.SalesAndSettingsScreen
import com.example.ui.theme.MomosAddaTheme
import com.example.ui.theme.WhatsAppTeal
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    ORDERS("Orders", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    MENU("Menu", Icons.Filled.RestaurantMenu, Icons.Outlined.RestaurantMenu),
    ORDER_BOT("Order & Bot", Icons.Filled.Chat, Icons.Outlined.Chat),
    SALES_SETUP("Sales & Setup", Icons.Filled.Analytics, Icons.Outlined.Analytics)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MomosAddaTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            CafeDashboardShell(currentUserId = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CafeDashboardShell(currentUserId: String) {
    val viewModel: CafeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CafeViewModel(CafeRepository(db), currentUserId)
            }
        }
    )

    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val menuState by viewModel.menuState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val whatsappLogsState by viewModel.whatsappLogsState.collectAsStateWithLifecycle()
    val salesSummary by viewModel.salesSummary.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val lastPlacedOrder by viewModel.lastPlacedOrder.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: CafeSettings(userId = currentUserId)
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(MainTab.ORDERS) }

    LaunchedEffect(Unit) {
        viewModel.snackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (currentTab != MainTab.ORDERS) {
        BackHandler {
            currentTab = MainTab.ORDERS
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = settings.cafeName.ifBlank { "THE MOMOS ADDA" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (settings.acceptingOrders) "Open • WhatsApp & Razorpay Ready" else "Paused • Not Accepting Orders",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (settings.acceptingOrders) WhatsAppTeal else MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    actions = {
                        Surface(
                            color = if (settings.acceptingOrders) WhatsAppTeal else MaterialTheme.colorScheme.error,
                            contentColor = Color.White,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text(
                                text = if (settings.acceptingOrders) "LIVE" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                        when (currentTab) {
                            MainTab.ORDERS -> OrdersScreen(
                                ordersState = ordersState,
                                settings = settings,
                                salesSummary = salesSummary,
                                onUpdateOrderStatus = { order, status ->
                                    viewModel.updateOrderStatus(order, status, settings)
                                },
                                onSettleCashPayment = { order, src ->
                                    viewModel.settleCashPayment(order, src, settings)
                                },
                                onGoToPlaceOrder = { currentTab = MainTab.ORDER_BOT }
                            )
                            MainTab.MENU -> MenuScreen(
                                menuState = menuState,
                                currentUserId = currentUserId,
                                onToggleAvailability = { item -> viewModel.toggleMenuAvailability(item) },
                                onSaveMenuItem = { item -> viewModel.saveMenuItem(item) },
                                onDeleteMenuItem = { item -> viewModel.deleteMenuItem(item) }
                            )
                            MainTab.ORDER_BOT -> CustomerOrderBotScreen(
                                menuState = menuState,
                                cart = cart,
                                settings = settings,
                                lastPlacedOrder = lastPlacedOrder,
                                whatsappLogsState = whatsappLogsState,
                                onAddToCart = { viewModel.addToCart(it) },
                                onUpdateCartQuantity = { id, delta -> viewModel.updateCartQuantity(id, delta) },
                                onPlaceOrder = { name, phone, type, addr, notes, method, channel ->
                                    viewModel.placeCustomerOrder(name, phone, type, addr, notes, method, channel, settings)
                                },
                                onDismissLastOrder = { viewModel.dismissLastPlacedOrder() },
                                onLogSimulatedReply = { phone, orderNum, evt, body ->
                                    viewModel.logSimulatedBotReply(phone, orderNum, evt, body)
                                }
                            )
                            MainTab.SALES_SETUP -> SalesAndSettingsScreen(
                                currentUserId = currentUserId,
                                settings = settings,
                                salesSummary = salesSummary,
                                onSaveSettings = { updated -> viewModel.saveCafeSettings(updated) }
                            )
                        }
                    }
                }
            }
        }
    }
}
