package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ShopDatabase
import com.example.data.remote.FirestoreSyncEngine
import com.example.data.remote.NetworkMonitor
import com.example.data.repository.ShopRepository
import com.example.ui.screens.*
import com.example.ui.theme.ARMobileTheme
import com.example.ui.theme.ActiveNavGlow
import com.example.ui.theme.BottomNavNavy
import com.example.ui.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppDestination {
    HOME,
    PRODUCTS,
    CUSTOMERS,
    REPORTS,
    SETTINGS,
    BILLING,
    INVOICES,
    EXPENSES,
    TEMPLATES_STUDIO
}

private data class MainTabItem(
    val destination: AppDestination,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    MainTabItem(AppDestination.HOME, "Home", Icons.Rounded.Home, "nav_home"),
    MainTabItem(AppDestination.PRODUCTS, "Products", Icons.Rounded.Inventory2, "nav_products"),
    MainTabItem(AppDestination.CUSTOMERS, "Customers", Icons.Rounded.Groups, "nav_customers"),
    MainTabItem(AppDestination.REPORTS, "Reports", Icons.Rounded.BarChart, "nav_reports"),
    MainTabItem(AppDestination.SETTINGS, "Settings", Icons.Rounded.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val firebaseReady = remember(applicationContext) {
                runCatching { FirebaseApp.getApps(applicationContext).isNotEmpty() }.getOrDefault(false)
            }
            val auth = remember(firebaseReady) {
                if (firebaseReady) runCatching { Firebase.auth }.getOrNull() else null
            }
            var currentUser by remember(auth) { mutableStateOf<FirebaseUser?>(auth?.currentUser) }

            DisposableEffect(auth) {
                if (auth != null) {
                    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                        currentUser = firebaseAuth.currentUser
                    }
                    auth.addAuthStateListener(listener)
                    onDispose { auth.removeAuthStateListener(listener) }
                } else {
                    onDispose {}
                }
            }

            val activeUid = currentUser?.uid ?: ShopRepository.LOCAL_DEFAULT_USER_ID
            key(activeUid) {
                ShopAppRoot(
                    activeUid = activeUid,
                    user = currentUser,
                    firebaseReady = firebaseReady,
                    onAuthChanged = { currentUser = auth?.currentUser }
                )
            }
        }
    }
}

@Composable
private fun ShopAppRoot(
    activeUid: String,
    user: FirebaseUser?,
    firebaseReady: Boolean,
    onAuthChanged: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val viewModel: ShopViewModel = viewModel(
        key = activeUid,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val dao = ShopDatabase.getInstance(app).shopDao()
                val isFirebaseReady = firebaseReady &&
                    runCatching { FirebaseApp.getApps(app).isNotEmpty() }.getOrDefault(false)
                val firestore = if (isFirebaseReady) {
                    runCatching {
                        FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    }.getOrNull()
                } else {
                    null
                }
                val firebaseAuth = if (isFirebaseReady) {
                    runCatching { Firebase.auth }.getOrNull()
                } else {
                    null
                }
                val networkMonitor = NetworkMonitor(app)
                val syncEngine = FirestoreSyncEngine(firestore, dao, networkMonitor, firebaseAuth)
                val repository = ShopRepository(dao, syncEngine)
                return ShopViewModel(
                    repository = repository,
                    syncEngine = syncEngine,
                    networkMonitor = networkMonitor,
                    currentUserId = activeUid,
                    ownerDisplayName = user?.displayName ?: "Shop Owner"
                ) as T
            }
        }
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val imeiUnits by viewModel.imeiUnits.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val staffAccounts by viewModel.staffAccounts.collectAsStateWithLifecycle()
    val activeStaff by viewModel.activeStaff.collectAsStateWithLifecycle()
    val syncQueue by viewModel.syncQueue.collectAsStateWithLifecycle()
    val manualOffline by viewModel.manualOfflineOverride.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val chartRange by viewModel.chartRange.collectAsStateWithLifecycle()
    val chartPoints by viewModel.salesChartPoints.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearToast()
        }
    }

    var navStack by remember { mutableStateOf(listOf(AppDestination.HOME)) }
    val currentDestination = navStack.lastOrNull() ?: AppDestination.HOME
    val isMainTab = MAIN_TABS.any { it.destination == currentDestination }

    fun navigateTo(dest: AppDestination) {
        val staff = activeStaff
        if (staff != null) {
            val allowed = when (dest) {
                AppDestination.BILLING -> staff.canCreateBill
                AppDestination.PRODUCTS -> staff.canManageInventory
                AppDestination.CUSTOMERS -> staff.canManageCustomers
                AppDestination.REPORTS -> staff.canViewReports
                AppDestination.SETTINGS, AppDestination.TEMPLATES_STUDIO -> staff.canManageSettings
                else -> true
            }
            if (!allowed) {
                viewModel.showToast("Access restricted for ${staff.name} (${staff.role})")
                return
            }
        }
        if (MAIN_TABS.any { it.destination == dest }) {
            navStack = listOf(dest)
        } else if (currentDestination != dest) {
            navStack = navStack + dest
        }
    }

    fun navigateBack() {
        if (navStack.size > 1) {
            navStack = navStack.dropLast(1)
        } else if (currentDestination != AppDestination.HOME) {
            navStack = listOf(AppDestination.HOME)
        }
    }

    if (currentDestination != AppDestination.HOME) {
        BackHandler { navigateBack() }
    }

    ARMobileTheme(darkThemeMode = settings.darkThemeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail && isMainTab) {
                        ShopBottomNavigationBar(
                            currentDestination = currentDestination,
                            onSelect = { navigateTo(it) }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && isMainTab) {
                        ShopNavigationRail(
                            currentDestination = currentDestination,
                            onSelect = { navigateTo(it) }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .let { mod ->
                                if (isMainTab && currentDestination != AppDestination.HOME) {
                                    mod.statusBarsPadding()
                                } else mod
                            }
                    ) {
                        Crossfade(targetState = currentDestination, label = "screen_crossfade") { dest ->
                            when (dest) {
                                AppDestination.HOME -> DashboardScreen(
                                    settings = settings,
                                    metrics = metrics,
                                    chartRange = chartRange,
                                    chartPoints = chartPoints,
                                    syncState = syncState,
                                    activeStaff = activeStaff,
                                    dueCustomers = customers.filter { it.pendingDues > 0.01 },
                                    onSelectChartRange = viewModel::setChartRange,
                                    onCreateBill = { navigateTo(AppDestination.BILLING) },
                                    onAddProduct = { navigateTo(AppDestination.PRODUCTS) },
                                    onAddCustomer = { navigateTo(AppDestination.CUSTOMERS) },
                                    onViewInvoices = { navigateTo(AppDestination.INVOICES) },
                                    onRecordExpense = { navigateTo(AppDestination.EXPENSES) },
                                    onViewProducts = { navigateTo(AppDestination.PRODUCTS) },
                                    onViewCustomers = { navigateTo(AppDestination.CUSTOMERS) },
                                    onViewReports = { navigateTo(AppDestination.REPORTS) },
                                    onOpenTemplatesStudio = { navigateTo(AppDestination.TEMPLATES_STUDIO) },
                                    onOpenSyncCenter = { navigateTo(AppDestination.SETTINGS) },
                                    onOpenStaffSwitcher = { navigateTo(AppDestination.SETTINGS) },
                                    onQuickRefillStock = { prod, qty -> viewModel.quickRefillStock(prod, qty) },
                                    onUpdateInvoiceTemplate = viewModel::updateInvoiceTemplate,
                                    onRecordInvoicePayment = viewModel::recordInvoicePayment
                                )

                                AppDestination.PRODUCTS -> ProductsScreen(
                                    products = products,
                                    imeiUnits = imeiUnits,
                                    stockMovements = stockMovements,
                                    suppliers = suppliers,
                                    purchases = purchases,
                                    settings = settings,
                                    onSaveProduct = viewModel::saveProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onQuickRefill = { prod, qty -> viewModel.quickRefillStock(prod, qty) },
                                    onAddImei = viewModel::addImeiToProduct,
                                    onSaveSupplier = viewModel::saveSupplier,
                                    onRecordPurchase = viewModel::recordPurchase
                                )

                                AppDestination.CUSTOMERS -> CustomersScreen(
                                    customers = customers,
                                    invoices = invoices,
                                    payments = customerPayments,
                                    settings = settings,
                                    onSaveCustomer = { cust -> viewModel.saveCustomer(cust) },
                                    onDeleteCustomer = viewModel::deleteCustomer,
                                    onRecordPayment = { cust, amt, method, note ->
                                        viewModel.recordCustomerPayment(cust, amt, method, null, note)
                                    }
                                )

                                AppDestination.REPORTS -> ReportsScreen(
                                    invoices = invoices,
                                    purchases = purchases,
                                    products = products,
                                    customers = customers,
                                    suppliers = suppliers,
                                    expenses = expenses,
                                    settings = settings
                                )

                                AppDestination.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    syncState = syncState,
                                    syncQueue = syncQueue,
                                    manualOffline = manualOffline,
                                    staffAccounts = staffAccounts,
                                    activeStaff = activeStaff,
                                    userEmail = user?.email,
                                    onSaveSettings = viewModel::saveSettings,
                                    onOpenTemplatesStudio = { navigateTo(AppDestination.TEMPLATES_STUDIO) },
                                    onSyncNow = viewModel::syncNow,
                                    onRetryFailedSync = viewModel::retryFailedSync,
                                    onToggleOfflineSimulation = viewModel::toggleOfflineSimulation,
                                    onSaveStaff = viewModel::saveStaffAccount,
                                    onDeleteStaff = viewModel::deleteStaffAccount,
                                    onSelectActiveStaff = viewModel::selectActiveStaff,
                                    onExportBackupJson = viewModel::exportBackupJson,
                                    onConnectGoogleSync = {
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                viewModel.showToast("Cloud backup connected — syncing shop data...")
                                                onAuthChanged()
                                            },
                                            onAuthError = { msg -> viewModel.showToast(msg) },
                                            scope = scope
                                        )
                                    },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onAuthChanged
                                        )
                                    }
                                )

                                AppDestination.BILLING -> BillingScreen(
                                    products = products,
                                    imeiUnits = imeiUnits,
                                    customers = customers,
                                    settings = settings,
                                    onBack = { navigateBack() },
                                    onQuickAddCustomer = { cust, cb -> viewModel.saveCustomer(cust, cb) },
                                    onCreateInvoice = { customer, walkName, walkPhone, items, gstBill, discAmt, discPct, paid, method, tplId, notes, terms, onCreated ->
                                        viewModel.createInvoice(
                                            customer = customer,
                                            walkInName = walkName,
                                            walkInPhone = walkPhone,
                                            items = items,
                                            gstBill = gstBill,
                                            billDiscountAmount = discAmt,
                                            billDiscountPercent = discPct,
                                            paidAmount = paid,
                                            paymentMethod = method,
                                            templateId = tplId,
                                            notes = notes,
                                            terms = terms,
                                            onCreated = onCreated
                                        )
                                    },
                                    onUpdateInvoiceTemplate = viewModel::updateInvoiceTemplate,
                                    onRecordInvoicePayment = viewModel::recordInvoicePayment
                                )

                                AppDestination.INVOICES -> InvoicesScreen(
                                    invoices = invoices,
                                    settings = settings,
                                    onBack = { navigateBack() },
                                    onCreateBill = { navigateTo(AppDestination.BILLING) },
                                    onUpdateTemplate = viewModel::updateInvoiceTemplate,
                                    onRecordPayment = viewModel::recordInvoicePayment
                                )

                                AppDestination.EXPENSES -> ExpensesScreen(
                                    expenses = expenses,
                                    settings = settings,
                                    onBack = { navigateBack() },
                                    onSaveExpense = viewModel::saveExpense,
                                    onDeleteExpense = viewModel::deleteExpense
                                )

                                AppDestination.TEMPLATES_STUDIO -> TemplatesStudioScreen(
                                    settings = settings,
                                    onBack = { navigateBack() },
                                    onSaveSettings = viewModel::saveSettings
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopBottomNavigationBar(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    Surface(
        color = BottomNavNavy,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MAIN_TABS.forEach { tab ->
                val selected = currentDestination == tab.destination
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(tab.destination) }
                        )
                        .padding(vertical = 4.dp)
                        .testTag(tab.testTag)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) {
                                    Brush.verticalGradient(listOf(ActiveNavGlow, Color(0xFF0E5AD8)))
                                } else {
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) Color.White else Color(0xFFCBD5E1),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShopNavigationRail(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    NavigationRail(
        containerColor = BottomNavNavy,
        contentColor = Color.White,
        modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding()
    ) {
        Spacer(Modifier.height(16.dp))
        MAIN_TABS.forEach { tab ->
            val selected = currentDestination == tab.destination
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab.destination) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label, fontSize = 11.sp) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = Color.White,
                    indicatorColor = ActiveNavGlow,
                    unselectedIconColor = Color(0xFFCBD5E1),
                    unselectedTextColor = Color(0xFFCBD5E1)
                ),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}
