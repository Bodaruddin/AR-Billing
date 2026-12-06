package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.*
import com.example.data.remote.SyncSummaryState
import com.example.data.remote.SyncVisualStatus
import com.example.ui.theme.*
import com.example.ui.viewmodel.ChartPoint
import com.example.ui.viewmodel.DashboardMetrics
import com.example.ui.viewmodel.SalesChartRange
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    settings: ShopSettingsEntity,
    metrics: DashboardMetrics,
    chartRange: SalesChartRange,
    chartPoints: List<ChartPoint>,
    syncState: SyncSummaryState,
    activeStaff: StaffAccountEntity?,
    dueCustomers: List<CustomerEntity>,
    onSelectChartRange: (SalesChartRange) -> Unit,
    onCreateBill: () -> Unit,
    onAddProduct: () -> Unit,
    onAddCustomer: () -> Unit,
    onViewInvoices: () -> Unit,
    onRecordExpense: () -> Unit,
    onViewProducts: () -> Unit,
    onViewCustomers: () -> Unit,
    onViewReports: () -> Unit,
    onOpenTemplatesStudio: () -> Unit,
    onOpenSyncCenter: () -> Unit,
    onOpenStaffSwitcher: () -> Unit,
    onQuickRefillStock: (ProductEntity, Int) -> Unit,
    onUpdateInvoiceTemplate: (InvoiceEntity, String) -> Unit,
    onRecordInvoicePayment: (InvoiceEntity, Double, String) -> Unit
) {
    val cur = settings.currencySymbol
    var showNotifications by remember { mutableStateOf(false) }
    var showQuickHub by remember { mutableStateOf(false) }
    var selectedInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
    var refillProduct by remember { mutableStateOf<ProductEntity?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Curved Royal Blue Header + Welcome Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(listOf(HeaderNavyTop, HeaderBlueBottom)),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = if (!settings.logoUri.isNullOrBlank()) {
                                    rememberAsyncImagePainter(settings.logoUri)
                                } else {
                                    painterResource(id = R.drawable.ic_launcher_art_1796554418545)
                                },
                                contentDescription = "${settings.shopName} Logo",
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.shopName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = settings.tagline,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        // Sync Status Pill
                        val (pillColor, pillIcon, pillLabel) = when (syncState.status) {
                            SyncVisualStatus.ONLINE_SYNCED -> Triple(Color(0xFF16A34A), Icons.Rounded.CloudDone, "Online\nSynced")
                            SyncVisualStatus.LOCAL_ONLY -> Triple(Color(0xFF0D9488), Icons.Rounded.VerifiedUser, "Local\nReady")
                            SyncVisualStatus.OFFLINE -> Triple(Color(0xFFD97706), Icons.Rounded.CloudOff, "Offline\nMode")
                            SyncVisualStatus.SYNCING -> Triple(Color(0xFF0284C7), Icons.Rounded.CloudSync, "Syncing\nNow...")
                            SyncVisualStatus.SYNC_ERROR -> Triple(Color(0xFFDC2626), Icons.Rounded.SyncProblem, "Sync\nError")
                        }
                        Surface(
                            onClick = onOpenSyncCenter,
                            shape = RoundedCornerShape(18.dp),
                            color = pillColor,
                            modifier = Modifier.testTag("dashboard_sync_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(pillIcon, contentDescription = "Sync status", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = pillLabel,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 11.sp
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        // Notification Bell with Red Badge
                        Box(contentAlignment = Alignment.TopEnd) {
                            IconButton(
                                onClick = { showNotifications = true },
                                modifier = Modifier.size(42.dp).testTag("dashboard_notifications_button")
                            ) {
                                Icon(Icons.Rounded.NotificationsNone, contentDescription = "Alerts", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            if (metrics.notificationCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 4.dp, end = 4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(DangerRed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (metrics.notificationCount > 99) "99" else "${metrics.notificationCount}",
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Glass Welcome Banner
                    Surface(
                        onClick = onOpenStaffSwitcher,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth().testTag("dashboard_welcome_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Storefront, contentDescription = null, tint = HeaderNavyTop, modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome Back${activeStaff?.let { ", ${it.name}" } ?: ""}!",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = "Manage your shop with ease (${activeStaff?.role ?: "OWNER"})",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                        }
                    }
                }
            }
        }

        // 2. 2x3 Vibrant Gradient KPI Cards
        item {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiGradientCard(
                        title = "Today's Sales",
                        value = Formatters.formatCurrency(metrics.todaySales, cur),
                        subLabel = "Tap for bills",
                        icon = Icons.Rounded.ShoppingCart,
                        colors = listOf(CardBlueStart, CardBlueEnd),
                        onClick = onViewInvoices,
                        modifier = Modifier.weight(1f).testTag("kpi_today_sales")
                    )
                    KpiGradientCard(
                        title = "Today's Purchase",
                        value = Formatters.formatCurrency(metrics.todayPurchases, cur),
                        subLabel = "Stock inward",
                        icon = Icons.Rounded.ShoppingBag,
                        colors = listOf(CardGreenStart, CardGreenEnd),
                        onClick = onViewProducts,
                        modifier = Modifier.weight(1f).testTag("kpi_today_purchase")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiGradientCard(
                        title = "This Month Sales",
                        value = Formatters.formatCurrency(metrics.monthSales, cur),
                        subLabel = "Month revenue",
                        icon = Icons.Rounded.TrendingUp,
                        colors = listOf(CardPurpleStart, CardPurpleEnd),
                        onClick = onViewReports,
                        modifier = Modifier.weight(1f).testTag("kpi_month_sales")
                    )
                    KpiGradientCard(
                        title = "Total Profit",
                        value = Formatters.formatCurrency(metrics.totalProfit, cur),
                        subLabel = "Net margin",
                        icon = Icons.Rounded.Savings,
                        colors = listOf(CardOrangeStart, CardOrangeEnd),
                        onClick = onViewReports,
                        modifier = Modifier.weight(1f).testTag("kpi_total_profit")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiGradientCard(
                        title = "Total Expenses",
                        value = Formatters.formatCurrency(metrics.totalExpenses, cur),
                        subLabel = "Tap to manage",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        colors = listOf(CardTealStart, CardTealEnd),
                        onClick = onRecordExpense,
                        modifier = Modifier.weight(1f).testTag("kpi_total_expenses")
                    )
                    KpiGradientCard(
                        title = "Customer Dues",
                        value = Formatters.formatCurrency(metrics.customerDues, cur),
                        subLabel = "Collect pending",
                        icon = Icons.Rounded.Groups,
                        colors = listOf(CardRoseStart, CardRoseEnd),
                        showChevron = true,
                        onClick = onViewCustomers,
                        modifier = Modifier.weight(1f).testTag("kpi_customer_dues")
                    )
                }
            }
        }

        // 3. Sales Overview Bezier Area Chart Card
        item {
            val periodTotal = remember(chartPoints) { chartPoints.sumOf { it.value } }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = CardBlueEnd, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sales Overview", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                SalesChartRange.entries.forEach { range ->
                                    val selected = chartRange == range
                                    Surface(
                                        onClick = { onSelectChartRange(range) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) CardBlueStart else Color.Transparent
                                    ) {
                                        Text(
                                            text = range.label,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0F172A)
                        ) {
                            Text(
                                text = "${chartRange.label}: ${Formatters.formatCurrency(periodTotal, cur)}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    SalesBezierChart(
                        points = chartPoints,
                        currencySymbol = cur,
                        modifier = Modifier.fillMaxWidth().height(135.dp)
                    )
                }
            }
        }

        // 4. 2-Column Mid Row: Stock Status Donut + Grow Your Business Promo Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Stock Status Donut
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.weight(1f).height(186.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = CardBlueEnd, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stock Status", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            }
                            Text(
                                text = "View All",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable(onClick = onViewProducts)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StockDonutRing(
                                inStockCount = metrics.inStockCount,
                                lowStockCount = metrics.lowStockCount,
                                outOfStockCount = metrics.outOfStockCount,
                                inStockPercent = metrics.inStockPercent,
                                modifier = Modifier.size(86.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                StockLegendDot(SuccessGreen, "In Stock", metrics.inStockCount)
                                StockLegendDot(WarningAmber, "Low", metrics.lowStockCount)
                                StockLegendDot(Color(0xFF94A3B8), "Out", metrics.outOfStockCount)
                            }
                        }
                    }
                }

                // Grow Your Business Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(186.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF8C3BF7), Color(0xFF3B82F6), Color(0xFF0A3A8C))))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_promo_phones_1796554418439),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.28f,
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Grow Your\nBusiness",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 19.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "with ${settings.shopName}",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = onCreateBill,
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            modifier = Modifier.testTag("promo_start_billing_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Start Billing", color = DeepCobalt, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = DeepCobalt, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 5. Quick Actions Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Quick Actions", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        TextButton(
                            onClick = { showQuickHub = true },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("View All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionSquare("Create\nBill", Icons.Rounded.PostAdd, listOf(CardBlueStart, CardBlueEnd), onCreateBill, Modifier.weight(1f).testTag("qa_create_bill"))
                        QuickActionSquare("Add\nProduct", Icons.Rounded.Inventory2, listOf(CardGreenStart, CardGreenEnd), onAddProduct, Modifier.weight(1f).testTag("qa_add_product"))
                        QuickActionSquare("Add\nCustomer", Icons.Rounded.GroupAdd, listOf(CardPurpleStart, CardPurpleEnd), onAddCustomer, Modifier.weight(1f).testTag("qa_add_customer"))
                        QuickActionSquare("View\nInvoices", Icons.Rounded.Description, listOf(CardOrangeStart, CardOrangeEnd), onViewInvoices, Modifier.weight(1f).testTag("qa_view_invoices"))
                        QuickActionSquare("Record\nExpense", Icons.Rounded.AccountBalanceWallet, listOf(CardTealStart, CardTealEnd), onRecordExpense, Modifier.weight(1f).testTag("qa_record_expense"))
                    }
                }
            }
        }

        // 6. 2-Column Bottom Row: Recent Invoices + Low Stock Alert
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Recent Invoices
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Invoices", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            Text(
                                text = "View All",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable(onClick = onViewInvoices)
                            )
                        }
                        if (metrics.recentInvoices.isEmpty()) {
                            Text(
                                text = "No bills created yet. Tap Start Billing to generate your first invoice.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            metrics.recentInvoices.take(3).forEach { inv ->
                                val stColor = when (inv.paymentStatus) {
                                    "PAID" -> SuccessGreen
                                    "PARTIAL" -> WarningAmber
                                    else -> DangerRed
                                }
                                Surface(
                                    onClick = { selectedInvoice = inv },
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(inv.invoiceNumber, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                            Text(inv.customerName, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(Formatters.formatCurrency(inv.grandTotal, cur), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Surface(
                                            color = stColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = inv.paymentStatus,
                                                color = stColor,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Low Stock Alert
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Low Stock Alert", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        }
                        val alertProd = metrics.lowStockProducts.firstOrNull()
                        if (alertProd == null) {
                            Surface(
                                color = SuccessGreen.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text("All Stock Healthy", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = SuccessGreen)
                                    Text("${metrics.totalStockUnits} total units", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = if (!alertProd.imageUri.isNullOrBlank()) {
                                        rememberAsyncImagePainter(alertProd.imageUri)
                                    } else {
                                        painterResource(id = R.drawable.img_phone_sample_1796554420614)
                                    },
                                    contentDescription = alertProd.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alertProd.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (alertProd.stockQty <= 0) "Out of Stock" else "Only ${alertProd.stockQty} Left",
                                        color = DangerRed,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            Button(
                                onClick = { refillProduct = alertProd },
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth().testTag("low_stock_refill_button")
                            ) {
                                Text("Refill Stock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Selected Recent Invoice Detail Modal
    selectedInvoice?.let { inv ->
        InvoiceDetailDialog(
            invoice = inv,
            settings = settings,
            onDismiss = { selectedInvoice = null },
            onSwitchTemplate = { tpl -> onUpdateInvoiceTemplate(inv, tpl) },
            onRecordPayment = { amt, method -> onRecordInvoicePayment(inv, amt, method) }
        )
    }

    // Quick Refill Stock Dialog
    refillProduct?.let { prod ->
        var qtyStr by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { refillProduct = null },
            title = { Text("Refill ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current stock: ${prod.stockQty} units", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Quantity to Add") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val qty = qtyStr.toIntOrNull() ?: 0
                    if (qty > 0) {
                        onQuickRefillStock(prod, qty)
                        refillProduct = null
                    }
                }) { Text("Add Stock") }
            },
            dismissButton = { TextButton(onClick = { refillProduct = null }) { Text("Cancel") } }
        )
    }

    // Notifications Alert Sheet
    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Shop Alerts (${metrics.notificationCount})") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (metrics.lowStockProducts.isEmpty() && dueCustomers.isEmpty()) {
                        Text("No urgent stock or payment alerts right now.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        if (metrics.lowStockProducts.isNotEmpty()) {
                            Text("Low / Out of Stock Products", fontWeight = FontWeight.Bold, color = DangerRed, fontSize = 13.sp)
                            metrics.lowStockProducts.forEach { p ->
                                Surface(
                                    color = DangerRed.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${p.name} (${p.stockQty} left)", fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        TextButton(onClick = {
                                            showNotifications = false
                                            refillProduct = p
                                        }) { Text("Refill") }
                                    }
                                }
                            }
                        }
                        if (dueCustomers.isNotEmpty()) {
                            Text("Pending Customer Dues", fontWeight = FontWeight.Bold, color = WarningAmber, fontSize = 13.sp)
                            dueCustomers.take(8).forEach { c ->
                                Surface(
                                    color = WarningAmber.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(c.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(Formatters.formatCurrency(c.pendingDues, cur), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNotifications = false }) { Text("Close") } }
        )
    }

    // Quick Hub Dialog (View All Quick Actions)
    if (showQuickHub) {
        AlertDialog(
            onDismissRequest = { showQuickHub = false },
            title = { Text("All Shop Modules") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { showQuickHub = false; onOpenTemplatesStudio() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Style, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("8 Invoice Templates Studio")
                    }
                    FilledTonalButton(
                        onClick = { showQuickHub = false; onViewInvoices() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("All Invoices & Printing")
                    }
                    FilledTonalButton(
                        onClick = { showQuickHub = false; onRecordExpense() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Expense Management & PDF")
                    }
                    FilledTonalButton(
                        onClick = { showQuickHub = false; onViewProducts() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Suppliers & Stock Purchases")
                    }
                    FilledTonalButton(
                        onClick = { showQuickHub = false; onOpenSyncCenter() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Online / Offline Sync Center")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQuickHub = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun KpiGradientCard(
    title: String,
    value: String,
    subLabel: String,
    icon: ImageVector,
    colors: List<Color>,
    showChevron: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        shadowElevation = 3.dp,
        modifier = modifier.height(94.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(colors))
                .padding(11.dp)
        ) {
            // Subtle bar chart watermark on bottom-right
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(width = 48.dp, height = 34.dp)
            ) {
                val barW = size.width / 6f
                val heights = listOf(0.35f, 0.55f, 0.45f, 0.78f, 0.95f)
                heights.forEachIndexed { idx, h ->
                    val bh = size.height * h
                    drawRect(
                        color = Color.White.copy(alpha = 0.2f),
                        topLeft = Offset(idx * (barW * 1.15f), size.height - bh),
                        size = Size(barW * 0.8f, bh)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = value,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subLabel,
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                if (showChevron) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickActionSquare(
    label: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        shadowElevation = 2.dp,
        modifier = modifier.height(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors))
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 9.8.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun SalesBezierChart(
    points: List<ChartPoint>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(100.0)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

    Column(modifier = modifier) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Y-Axis ticks
            Column(
                modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(Formatters.formatCompactCurrency(maxVal, currencySymbol), fontSize = 9.5.sp, color = labelColor)
                Text(Formatters.formatCompactCurrency(maxVal / 2.0, currencySymbol), fontSize = 9.5.sp, color = labelColor)
                Text("${currencySymbol}0", fontSize = 9.5.sp, color = labelColor)
            }

            Canvas(modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp)) {
                val w = size.width
                val h = size.height
                // Grid lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = h * frac
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }

                if (points.isEmpty()) return@Canvas
                val stepX = if (points.size > 1) w / (points.size - 1) else w
                val coords = points.mapIndexed { idx, pt ->
                    val x = if (points.size > 1) idx * stepX else w / 2f
                    val y = h - ((pt.value / maxVal).toFloat().coerceIn(0f, 1f) * h)
                    Offset(x, y)
                }

                val strokePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val p0 = coords[i - 1]
                        val p1 = coords[i]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(CardBlueStart.copy(alpha = 0.35f), CardBlueStart.copy(alpha = 0.02f))
                    )
                )

                drawPath(
                    path = strokePath,
                    color = CardBlueStart,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                coords.forEach { pt ->
                    drawCircle(Color.White, radius = 4.5.dp.toPx(), center = pt)
                    drawCircle(CardBlueStart, radius = 3.dp.toPx(), center = pt)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = if (points.size > 7) 2 else 1
            points.forEachIndexed { idx, pt ->
                if (idx % step == 0 || idx == points.lastIndex) {
                    Text(pt.label, fontSize = 10.sp, color = labelColor)
                }
            }
        }
    }
}

@Composable
private fun StockDonutRing(
    inStockCount: Int,
    lowStockCount: Int,
    outOfStockCount: Int,
    inStockPercent: Int,
    modifier: Modifier = Modifier
) {
    val total = (inStockCount + lowStockCount + outOfStockCount).coerceAtLeast(1)
    val animatedPct by animateFloatAsState(targetValue = inStockPercent.toFloat(), label = "stockPct")

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = 10.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)

            drawArc(
                color = Color(0xFFE2E8F0),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )

            if (inStockCount + lowStockCount + outOfStockCount > 0) {
                val greenSweep = (inStockCount.toFloat() / total) * 360f
                val amberSweep = (lowStockCount.toFloat() / total) * 360f
                val greySweep = (outOfStockCount.toFloat() / total) * 360f
                var start = -90f
                if (greenSweep > 0f) {
                    drawArc(SuccessGreen, start, greenSweep, false, topLeft, arcSize, style = Stroke(stroke))
                    start += greenSweep
                }
                if (amberSweep > 0f) {
                    drawArc(WarningAmber, start, amberSweep, false, topLeft, arcSize, style = Stroke(stroke))
                    start += amberSweep
                }
                if (greySweep > 0f) {
                    drawArc(Color(0xFF94A3B8), start, greySweep, false, topLeft, arcSize, style = Stroke(stroke))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${animatedPct.toInt()}%", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("In Stock", fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StockLegendDot(color: Color, label: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text("$label ($count)", fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
