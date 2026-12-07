package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.example.data.local.InvoiceEntity
import com.example.data.local.ShopDatabase
import com.example.data.remote.FirestoreSyncEngine
import com.example.data.remote.NetworkMonitor
import com.example.data.remote.SupabaseSyncClient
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
                val supabaseClient = SupabaseSyncClient(app, dao)
                val syncEngine = FirestoreSyncEngine(firestore, dao, networkMonitor, firebaseAuth, supabaseClient)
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
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val supabaseConfigured by viewModel.supabaseConfigured.collectAsStateWithLifecycle()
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
    var editingInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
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
            editingInvoice = null
            navStack = listOf(dest)
        } else if (currentDestination != dest) {
            navStack = navStack + dest
        }
    }

    fun navigateBack() {
        if (currentDestination == AppDestination.BILLING) {
            editingInvoice = null
        }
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
                                    onCreateBill = {
                                        editingInvoice = null
                                        navigateTo(AppDestination.BILLING)
                                    },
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
                                    onRecordInvoicePayment = viewModel::recordInvoicePayment,
                                    onEditInvoice = { inv ->
                                        editingInvoice = inv
                                        navigateTo(AppDestination.BILLING)
                                    },
                                    onDeleteInvoice = viewModel::deleteInvoice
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
                                    isOnline = isOnline,
                                    supabaseConfigured = supabaseConfigured,
                                    currentSupabaseUrl = viewModel.currentSupabaseUrl(),
                                    hasSavedSupabase = viewModel.hasSavedSupabaseCredentials(),
                                    staffAccounts = staffAccounts,
                                    activeStaff = activeStaff,
                                    userEmail = user?.email,
                                    onSaveSettings = viewModel::saveSettings,
                                    onOpenTemplatesStudio = { navigateTo(AppDestination.TEMPLATES_STUDIO) },
                                    onSyncNow = viewModel::syncNow,
                                    onRetryFailedSync = viewModel::retryFailedSync,
                                    onConnectSupabase = viewModel::connectSupabaseDatabase,
                                    onDisconnectSupabase = viewModel::disconnectSupabaseDatabase,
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
                                    onRecordInvoicePayment = viewModel::recordInvoicePayment,
                                    editingInvoice = editingInvoice,
                                    onUpdateInvoice = { existing, customer, walkName, walkPhone, items, gstBill, discAmt, discPct, paid, method, tplId, notes, terms, onUpdated ->
                                        viewModel.updateInvoice(
                                            existingInvoice = existing,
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
                                            onUpdated = onUpdated
                                        )
                                    }
                                )

                                AppDestination.INVOICES -> InvoicesScreen(
                                    invoices = invoices,
                                    settings = settings,
                                    onBack = { navigateBack() },
                                    onCreateBill = {
                                        editingInvoice = null
                                        navigateTo(AppDestination.BILLING)
                                    },
                                    onUpdateTemplate = viewModel::updateInvoiceTemplate,
                                    onRecordPayment = viewModel::recordInvoicePayment,
                                    onEditInvoice = { inv ->
                                        editingInvoice = inv
                                        navigateTo(AppDestination.BILLING)
                                    },
                                    onDeleteInvoice = viewModel::deleteInvoice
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
        shadowElevation = 18.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.25f),
                    Color(0xFF7DD3FC).copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.25f)
                )
            )
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0D338A),
                            Color(0xFF072160),
                            BottomNavNavy
                        )
                    )
                )
        ) {
            // Top glassy highlight sheen across the navigation bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MAIN_TABS.forEach { tab ->
                    val selected = currentDestination == tab.destination
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.07f else 1f,
                        animationSpec = spring(stiffness = 500f),
                        label = "navScale"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
                        label = "navText"
                    )

                    Surface(
                        onClick = { onSelect(tab.destination) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        border = if (selected) {
                            BorderStroke(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.65f),
                                        Color(0xFF60A5FA).copy(alpha = 0.35f)
                                    )
                                )
                            )
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .heightIn(min = 54.dp)
                            .testTag(tab.testTag)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) {
                                        Brush.verticalGradient(
                                            listOf(
                                                Color(0xFF4BA8FF),
                                                Color(0xFF1A73F8),
                                                Color(0xFF0F56D6)
                                            )
                                        )
                                    } else {
                                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.scale(iconScale)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 30.dp else 26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) Color.White.copy(alpha = 0.28f)
                                            else Color.Transparent
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    color = labelColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                                if (selected) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .height(2.5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFA5F3FC))
                                    )
                                }
                            }
                        }
                    }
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
