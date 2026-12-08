package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.*
import com.example.data.remote.SyncSummaryState
import com.example.data.remote.SyncVisualStatus
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.inner3DBevel
import com.example.ui.components.isThemeDark
import com.example.ui.theme.*
import com.example.ui.viewmodel.ChartPoint
import com.example.ui.viewmodel.DashboardMetrics
import com.example.ui.viewmodel.SalesChartRange
import com.example.util.Formatters
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    settings: ShopSettingsEntity,
    metrics: DashboardMetrics,
    chartRange: SalesChartRange,
    chartPoints: List<ChartPoint>,
    syncState: SyncSummaryState,
    activeStaff: StaffAccountEntity?,
    customers: List<CustomerEntity> = emptyList(),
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
    onRecordInvoicePayment: (InvoiceEntity, Double, String) -> Unit,
    onEditInvoice: (InvoiceEntity) -> Unit = {},
    onDeleteInvoice: (InvoiceEntity) -> Unit = {}
) {
    val cur = settings.currencySymbol
    var showNotifications by remember { mutableStateOf(false) }
    var showQuickHub by remember { mutableStateOf(false) }
    var selectedInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
    var refillProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val isExplicitDark = isThemeDark()
    val dashboardBg = if (isExplicitDark) DarkBackground else LightBackground
    val panelBg = if (isExplicitDark) Color(0xFF131C2E).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.92f)
    val panelBorderBrush = if (isExplicitDark) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color(0xFF3B82F6).copy(alpha = 0.25f)))
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                Color(0xFFBFDBFE).copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.95f)
            )
        )
    }
    val panelText = if (isExplicitDark) DarkOnSurface else Color(0xFF0F172A)
    val panelMuted = if (isExplicitDark) DarkOnSurfaceMuted else Color(0xFF64748B)
    val subRowBg = if (isExplicitDark) DarkSurfaceVariant.copy(alpha = 0.8f) else Color(0xFFF3F8FF).copy(alpha = 0.9f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(dashboardBg)
            .drawBehind {
                if (!isExplicitDark) {
                    // Soft luminous sky-blue & lavender ambient glow behind frosted glass panels
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF93C5FD).copy(alpha = 0.36f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.45f),
                            radius = size.width * 0.65f
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.45f),
                        radius = size.width * 0.65f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFC4B5FD).copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.68f),
                            radius = size.width * 0.6f
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.68f),
                        radius = size.width * 0.6f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF67E8F9).copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.52f, size.height * 0.92f),
                            radius = size.width * 0.55f
                        ),
                        center = Offset(size.width * 0.52f, size.height * 0.92f),
                        radius = size.width * 0.55f
                    )
                }
            },
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Deep Navy & Bright Royal Blue Shining Glass Header wrapping Logo + Welcome Banner + 2x3 KPI Cards
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                HeaderNavyTop,
                                HeaderBlueMid,
                                HeaderBlueBottom,
                                Color(0xFF338BFF).copy(alpha = 0.94f)
                            )
                        )
                    )
                    .drawBehind {
                        // Radiant glass light orbs + crisp diagonal specular beam
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF60A5FA).copy(alpha = 0.44f), Color.Transparent),
                                center = Offset(size.width * 0.80f, size.height * 0.14f),
                                radius = size.width * 0.68f
                            ),
                            center = Offset(size.width * 0.80f, size.height * 0.14f),
                            radius = size.width * 0.68f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.30f), Color.Transparent),
                                center = Offset(size.width * 0.10f, size.height * 0.62f),
                                radius = size.width * 0.55f
                            ),
                            center = Offset(size.width * 0.10f, size.height * 0.62f),
                            radius = size.width * 0.55f
                        )
                        val glossPath = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width * 0.62f, 0f)
                            lineTo(size.width * 0.18f, size.height * 0.55f)
                            lineTo(0f, size.height * 0.36f)
                            close()
                        }
                        drawPath(
                            path = glossPath,
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                            )
                        )
                    }
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Header Top Row: Circular Logo + Title/Tagline + Sync Pill + Bell Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(2.5.dp, Color.White.copy(alpha = 0.82f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = if (!settings.logoUri.isNullOrBlank()) {
                                    rememberAsyncImagePainter(settings.logoUri)
                                } else {
                                    painterResource(id = R.drawable.ic_app_logo)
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
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = settings.tagline,
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontStyle = FontStyle.Italic,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        // Online Synced Pill
                        val (pillColor, pillIcon, pillLabel) = when (syncState.status) {
                            SyncVisualStatus.ONLINE_SYNCED -> Triple(Color(0xFF138644), Icons.Rounded.CloudDone, "Online\nSynced")
                            SyncVisualStatus.LOCAL_ONLY -> Triple(Color(0xFF0E7C7B), Icons.Rounded.CloudDone, "Online\nSynced")
                            SyncVisualStatus.OFFLINE -> Triple(Color(0xFFD97706), Icons.Rounded.CloudOff, "Offline\nMode")
                            SyncVisualStatus.SYNCING -> Triple(Color(0xFF0284C7), Icons.Rounded.CloudSync, "Syncing\nNow...")
                            SyncVisualStatus.SYNC_ERROR -> Triple(Color(0xFFDC2626), Icons.Rounded.SyncProblem, "Sync\nError")
                        }
                        Surface(
                            onClick = onOpenSyncCenter,
                            shape = RoundedCornerShape(20.dp),
                            color = pillColor,
                            border = BorderStroke(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.18f))
                                )
                            ),
                            shadowElevation = 4.dp,
                            modifier = Modifier.testTag("dashboard_sync_pill")
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)
                                        )
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.24f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(pillIcon, contentDescription = "Sync status", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = pillLabel,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 11.5.sp
                                )
                            }
                        }

                        Spacer(Modifier.width(4.dp))

                        // Notification Bell with Red Counter Badge
                        Box(contentAlignment = Alignment.TopEnd) {
                            IconButton(
                                onClick = { showNotifications = true },
                                modifier = Modifier.size(44.dp).testTag("dashboard_notifications_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = "Alerts",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            if (metrics.notificationCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp, end = 5.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444))
                                        .border(1.dp, HeaderNavyTop, CircleShape),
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

                    // Frosted Shining Glass Welcome Banner (3D)
                    Surface(
                        onClick = onOpenStaffSwitcher,
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1442A6).copy(alpha = 0.46f),
                        border = card3DBorder(isDark = true, isColoredCard = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .card3DShadow(
                                cornerRadius = 16.dp,
                                isDark = true,
                                elevation = 10.dp,
                                glowColor = Color(0xFF0A2463)
                            )
                            .testTag("dashboard_welcome_banner")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.22f),
                                            Color.White.copy(alpha = 0.06f),
                                            Color(0xFF0A2463).copy(alpha = 0.25f)
                                        )
                                    )
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ColorfulShopBadge(modifier = Modifier.size(36.dp))
                                Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activeStaff != null && activeStaff.role != "OWNER") {
                                        "Welcome Back, ${activeStaff.name}!"
                                    } else {
                                        "Welcome Back!"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Manage your shop with ease",
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = FontStyle.Italic,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        }
                    }

                    // 2x3 Colorful Statistics Cards Grid (inside the navy-royal gradient backdrop!)
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiGradientCard(
                                title = "Today's Sales",
                                value = Formatters.formatCurrency(metrics.todaySales, cur),
                                growthPct = metrics.todaySalesGrowthPct,
                                icon = Icons.Rounded.ShoppingCart,
                                colors = listOf(CardBlueStart, CardBlueEnd),
                                showTrendLine = true,
                                showBars = true,
                                onClick = onViewInvoices,
                                modifier = Modifier.weight(1f).testTag("kpi_today_sales")
                            )
                            KpiGradientCard(
                                title = "Today's Purchase",
                                value = Formatters.formatCurrency(metrics.todayPurchases, cur),
                                growthPct = metrics.todayPurchaseGrowthPct,
                                icon = Icons.Rounded.ShoppingBag,
                                colors = listOf(CardGreenStart, CardGreenEnd),
                                showBars = true,
                                onClick = onViewProducts,
                                modifier = Modifier.weight(1f).testTag("kpi_today_purchase")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiGradientCard(
                                title = "This Month Sales",
                                value = Formatters.formatCurrency(metrics.monthSales, cur),
                                growthPct = metrics.monthSalesGrowthPct,
                                icon = Icons.Rounded.TrendingUp,
                                colors = listOf(CardPurpleStart, CardPurpleEnd),
                                showBars = true,
                                onClick = onViewReports,
                                modifier = Modifier.weight(1f).testTag("kpi_month_sales")
                            )
                            KpiGradientCard(
                                title = "Total Profit",
                                value = Formatters.formatCurrency(metrics.totalProfit, cur),
                                growthPct = metrics.profitMarginPct,
                                icon = Icons.Rounded.MonetizationOn,
                                colors = listOf(CardOrangeStart, CardOrangeEnd),
                                showBars = true,
                                onClick = onViewReports,
                                modifier = Modifier.weight(1f).testTag("kpi_total_profit")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiGradientCard(
                                title = "Total Expenses",
                                value = Formatters.formatCurrency(metrics.totalExpenses, cur),
                                growthPct = metrics.expensesGrowthPct,
                                icon = Icons.Rounded.AccountBalanceWallet,
                                colors = listOf(CardTealStart, CardTealEnd),
                                showBars = true,
                                onClick = onRecordExpense,
                                modifier = Modifier.weight(1f).testTag("kpi_total_expenses")
                            )
                            val customerCardSub = when {
                                metrics.dueCustomersCount > 0 -> "${metrics.dueCustomersCount} Due • ${metrics.totalCustomersCount} Total"
                                metrics.totalCustomersCount > 0 -> "${metrics.totalCustomersCount} Customer${if (metrics.totalCustomersCount == 1) "" else "s"}"
                                else -> "0 Customers"
                            }
                            KpiGradientCard(
                                title = "Customer Dues",
                                value = Formatters.formatCurrency(metrics.customerDues, cur),
                                growthPct = null,
                                subtitle = customerCardSub,
                                icon = Icons.Rounded.Groups,
                                colors = listOf(CardRoseStart, CardRoseEnd),
                                showBars = true,
                                showChevron = true,
                                onClick = onViewCustomers,
                                modifier = Modifier.weight(1f).testTag("kpi_customer_dues")
                            )
                        }
                    }
                }
            }
        }

        // 2. Sales Overview Glassy Rounded Analytics Card (3D)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = panelBg,
                border = card3DBorder(isDark = isExplicitDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .card3DShadow(cornerRadius = 20.dp, isDark = isExplicitDark, elevation = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .inner3DBevel(isDark = isExplicitDark)
                ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = CardBlueEnd,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Sales Overview",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = panelText
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isExplicitDark) DarkSurfaceVariant else Color(0xFFEFF6FF),
                            border = BorderStroke(1.dp, panelBorderBrush)
                        ) {
                            Row(
                                modifier = Modifier.padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                SalesChartRange.entries.forEach { range ->
                                    val selected = chartRange == range
                                    Surface(
                                        onClick = { onSelectChartRange(range) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) CardBlueEnd else Color.Transparent,
                                        shadowElevation = if (selected) 2.dp else 0.dp
                                    ) {
                                        Text(
                                            text = range.label,
                                            color = if (selected) Color.White else panelMuted,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    SalesInteractiveAreaChart(
                        points = chartPoints,
                        currencySymbol = cur,
                        labelColor = panelMuted,
                        gridColor = if (isExplicitDark) Color(0xFF334155) else Color(0xFFE6EDF7),
                        modifier = Modifier.fillMaxWidth().height(122.dp)
                    )
                }
                }
            }
        }

        // 3. Side-by-Side Equal Height Row: Stock Status + Grow Your Business Promo Banner
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(182.dp)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Stock Status (Glassy 3D)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = panelBg,
                    border = card3DBorder(isDark = isExplicitDark),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .card3DShadow(cornerRadius = 20.dp, isDark = isExplicitDark, elevation = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .inner3DBevel(isDark = isExplicitDark)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.ViewInAr,
                                    contentDescription = null,
                                    tint = CardBlueEnd,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Stock Status",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp,
                                    color = panelText,
                                    maxLines = 1
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onViewProducts)
                                    .padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "View All",
                                    color = CardBlueEnd,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = CardBlueEnd,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StockDonutRing(
                                inStockCount = metrics.inStockCount,
                                lowStockCount = metrics.lowStockCount,
                                outOfStockCount = metrics.outOfStockCount,
                                inStockPercent = metrics.inStockPercent,
                                textColor = panelText,
                                mutedColor = panelMuted,
                                modifier = Modifier.size(84.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                StockLegendDot(Color(0xFF00B85C), "In Stock", metrics.inStockCount, panelText, panelMuted)
                                StockLegendDot(Color(0xFFF59E0B), "Low Stock", metrics.lowStockCount, panelText, panelMuted)
                                StockLegendDot(Color(0xFF94A3B8), "Out of Stock", metrics.outOfStockCount, panelText, panelMuted)
                            }
                        }
                    }
                }

                // Right: Grow Your Business Shining Glassy Promo Banner (3D)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = card3DBorder(isDark = isExplicitDark, isColoredCard = true),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .card3DShadow(
                            cornerRadius = 20.dp,
                            isDark = isExplicitDark,
                            elevation = 12.dp,
                            glowColor = Color(0xFF4F16CC)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF5FA2FF),
                                        Color(0xFF6B46FF),
                                        Color(0xFF4F16CC)
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(450f, 450f)
                                )
                            )
                            .drawBehind {
                                // Subtle sparkle stars matching promo card atmosphere
                                val sparkles = listOf(
                                    Offset(size.width * 0.25f, size.height * 0.14f) to 4.dp.toPx(),
                                    Offset(size.width * 0.62f, size.height * 0.12f) to 2.5.dp.toPx(),
                                    Offset(size.width * 0.90f, size.height * 0.28f) to 3.dp.toPx(),
                                    Offset(size.width * 0.56f, size.height * 0.62f) to 2.dp.toPx()
                                )
                                sparkles.forEach { (center, r) ->
                                    drawCircle(Color.White.copy(alpha = 0.45f), radius = r, center = center)
                                }
                            }
                    ) {
                        // Attractive smartphone product images positioned on the LEFT side
                        Image(
                            painter = painterResource(id = R.drawable.img_promo_phones_1796554418439),
                            contentDescription = "Smartphones Showcase",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxHeight(0.84f)
                                .width(84.dp)
                                .clip(RoundedCornerShape(topEnd = 16.dp))
                        )

                        // Soft horizontal blend from phone art into rich blue-purple right text area
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Transparent,
                                        0.30f to Color(0xFF4F5EF7).copy(alpha = 0.22f),
                                        0.48f to Color(0xFF5A3BF6).copy(alpha = 0.88f),
                                        1.0f to Color(0xFF4712B8).copy(alpha = 0.95f)
                                    )
                                )
                        )

                        // Right-aligned promotional copy + white Start Billing pill button
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 66.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Column {
                                Text(
                                    text = "Grow Your\nBusiness",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.5.sp,
                                    lineHeight = 17.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "with ${settings.shopName}",
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = FontStyle.Italic,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = onCreateBill,
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                shadowElevation = 3.dp,
                                modifier = Modifier.testTag("promo_start_billing_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Start Billing",
                                        color = Color(0xFF0A2E7A),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF0A2E7A),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Quick Actions Full-Width Frosted Glass Container (3D)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = panelBg,
                border = card3DBorder(isDark = isExplicitDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .card3DShadow(cornerRadius = 20.dp, isDark = isExplicitDark, elevation = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .inner3DBevel(isDark = isExplicitDark)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Quick Actions",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = panelText
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showQuickHub = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "View All",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CardBlueEnd
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = CardBlueEnd,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        QuickActionSquare(
                            label = "Create\nBill",
                            icon = Icons.Rounded.PostAdd,
                            colors = listOf(CardBlueStart, CardBlueEnd),
                            onClick = onCreateBill,
                            modifier = Modifier.weight(1f).testTag("qa_create_bill")
                        )
                        QuickActionSquare(
                            label = "Add\nProduct",
                            icon = Icons.Rounded.ViewInAr,
                            colors = listOf(CardGreenStart, CardGreenEnd),
                            onClick = onAddProduct,
                            modifier = Modifier.weight(1f).testTag("qa_add_product")
                        )
                        QuickActionSquare(
                            label = "Add\nCustomer",
                            icon = Icons.Rounded.Groups,
                            colors = listOf(CardPurpleStart, CardPurpleEnd),
                            onClick = onAddCustomer,
                            modifier = Modifier.weight(1f).testTag("qa_add_customer")
                        )
                        QuickActionSquare(
                            label = "View\nInvoices",
                            icon = Icons.Rounded.Description,
                            colors = listOf(CardOrangeStart, CardOrangeEnd),
                            onClick = onViewInvoices,
                            modifier = Modifier.weight(1f).testTag("qa_view_invoices")
                        )
                        QuickActionSquare(
                            label = "Record\nExpense",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            colors = listOf(CardTealStart, CardTealEnd),
                            onClick = onRecordExpense,
                            modifier = Modifier.weight(1f).testTag("qa_record_expense")
                        )
                    }
                }
            }
        }

        // 5. Recent Invoices (3 latest) and Low Stock Alert (Side by Side Equal Height)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(174.dp)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Recent Invoices (latest 3) (3D)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = panelBg,
                    border = card3DBorder(isDark = isExplicitDark),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .card3DShadow(cornerRadius = 20.dp, isDark = isExplicitDark, elevation = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .inner3DBevel(isDark = isExplicitDark)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Rounded.Receipt,
                                    contentDescription = null,
                                    tint = Color(0xFF0A2E7A),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Recent Invoices",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp,
                                    color = panelText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onViewInvoices)
                                    .padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "View All",
                                    color = CardBlueEnd,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = CardBlueEnd,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        if (metrics.recentInvoices.isEmpty()) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No bills yet.\nTap Start Billing.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = panelMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                metrics.recentInvoices.take(3).forEach { inv ->
                                    val stColor = when (inv.paymentStatus) {
                                        "PAID" -> Color(0xFF16A34A)
                                        "PARTIAL" -> WarningAmber
                                        else -> DangerRed
                                    }
                                    val stLabel = when (inv.paymentStatus) {
                                        "PAID" -> "Paid"
                                        "PARTIAL" -> "Part"
                                        else -> "Due"
                                    }
                                    Surface(
                                        onClick = { selectedInvoice = inv },
                                        color = subRowBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = Color(0xFFE5F0FF),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = inv.invoiceNumber,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 8.8.sp,
                                                    color = CardBlueEnd,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(5.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    inv.customerName,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = panelText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    lineHeight = 11.sp
                                                )
                                                Text(
                                                    "${Formatters.formatShortDate(inv.invoiceDateEpochMs)} • ${Formatters.formatCurrency(inv.grandTotal, cur)}",
                                                    fontSize = 8.3.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = panelMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    lineHeight = 10.sp
                                                )
                                            }
                                            Spacer(Modifier.width(3.dp))
                                            Surface(
                                                color = stColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = stLabel,
                                                    color = stColor,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Right: Low Stock Alert (3D)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = panelBg,
                    border = card3DBorder(isDark = isExplicitDark),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .card3DShadow(cornerRadius = 20.dp, isDark = isExplicitDark, elevation = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .inner3DBevel(isDark = isExplicitDark)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = DangerRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Low Stock Alert",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = panelText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        val alertProd = metrics.lowStockProducts.firstOrNull()
                        if (alertProd == null) {
                            Surface(
                                color = SuccessGreen.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.25f)),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "All Stock Healthy",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.5.sp,
                                        color = SuccessGreen,
                                        maxLines = 1
                                    )
                                    Text(
                                        "${metrics.totalStockUnits} total units",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = panelMuted
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = subRowBg,
                                        border = BorderStroke(1.dp, panelBorderBrush),
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        Image(
                                            painter = if (!alertProd.imageUri.isNullOrBlank()) {
                                                rememberAsyncImagePainter(alertProd.imageUri)
                                            } else {
                                                painterResource(id = R.drawable.img_phone_sample_1796554420614)
                                            },
                                            contentDescription = alertProd.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            alertProd.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = panelText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 13.sp
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (alertProd.stockQty <= 0) "Out of Stock" else "Only ${alertProd.stockQty} Left",
                                            color = DangerRed,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }

                                Button(
                                    onClick = { refillProduct = alertProd },
                                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    modifier = Modifier.fillMaxWidth().height(34.dp).testTag("low_stock_refill_button")
                                ) {
                                    Text("Refill Stock", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Customers Overview Card
        item {
            val sortedCustomers = remember(customers) {
                customers.sortedWith(
                    compareByDescending<CustomerEntity> { it.pendingDues > 0.01 }
                        .thenByDescending { it.pendingDues }
                        .thenByDescending { it.updatedAtEpochMs }
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = panelBg,
                border = card3DBorder(isDark = isExplicitDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .card3DShadow(cornerRadius = 20.dp, isDark = isExplicitDark, elevation = 12.dp)
                    .testTag("dashboard_customers_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .inner3DBevel(isDark = isExplicitDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = CardRoseEnd,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Customers (${customers.size})",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = panelText
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onViewCustomers)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "View All",
                                color = CardBlueEnd,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = CardBlueEnd,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    if (sortedCustomers.isEmpty()) {
                        Surface(
                            color = subRowBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "No customers added yet.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = panelMuted
                                )
                                TextButton(onClick = onAddCustomer) {
                                    Text("Add Customer", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        sortedCustomers.take(3).forEach { cust ->
                            val hasDue = cust.pendingDues > 0.01
                            val badgeColor = if (hasDue) DangerRed else SuccessGreen
                            val badgeText = if (hasDue) {
                                "Due ${Formatters.formatCurrency(cust.pendingDues, cur)}"
                            } else {
                                "Settled"
                            }
                            Surface(
                                onClick = onViewCustomers,
                                color = subRowBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(CardRoseStart.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cust.name.firstOrNull()?.uppercase() ?: "C",
                                            color = CardRoseEnd,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cust.name,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = panelText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                if (cust.phone.isNotBlank()) {
                                                    append(cust.phone)
                                                    append(" • ")
                                                }
                                                append("Bought ${Formatters.formatCurrency(cust.totalPurchases, cur)}")
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = panelMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            color = badgeColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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

    // Selected Recent Invoice Detail Modal
    selectedInvoice?.let { inv ->
        val freshInv = metrics.recentInvoices.firstOrNull { it.id == inv.id } ?: inv
        InvoiceDetailDialog(
            invoice = freshInv,
            settings = settings,
            onDismiss = { selectedInvoice = null },
            onSwitchTemplate = { tpl -> onUpdateInvoiceTemplate(freshInv, tpl) },
            onRecordPayment = { amt, method -> onRecordInvoicePayment(freshInv, amt, method) },
            onEditInvoice = {
                selectedInvoice = null
                onEditInvoice(freshInv)
            },
            onDeleteInvoice = {
                selectedInvoice = null
                onDeleteInvoice(freshInv)
            }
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
private fun ColorfulShopBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            // Shop base body
            drawRoundRect(
                color = Color(0xFFEFF6FF),
                topLeft = Offset(w * 0.12f, h * 0.42f),
                size = Size(w * 0.76f, h * 0.50f),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            // Blue storefront window
            drawRoundRect(
                color = Color(0xFF2563EB),
                topLeft = Offset(w * 0.22f, h * 0.54f),
                size = Size(w * 0.30f, h * 0.28f),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            // Coral door
            drawRoundRect(
                color = Color(0xFFF59E0B),
                topLeft = Offset(w * 0.58f, h * 0.54f),
                size = Size(w * 0.20f, h * 0.38f),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            // Striped roof awning
            val stripes = 4
            val stripeW = (w * 0.86f) / stripes
            for (i in 0 until stripes) {
                drawRoundRect(
                    color = if (i % 2 == 0) Color(0xFFEF4444) else Color(0xFF38BDF8),
                    topLeft = Offset(w * 0.07f + i * stripeW, h * 0.14f),
                    size = Size(stripeW - 1.dp.toPx(), h * 0.28f),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun KpiGradientCard(
    title: String,
    value: String,
    growthPct: Int?,
    subtitle: String? = null,
    icon: ImageVector,
    colors: List<Color>,
    showTrendLine: Boolean = false,
    showBars: Boolean = true,
    showChevron: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "kpiScale"
    )

    val isDark = isThemeDark()
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = card3DBorder(isDark = isDark, isColoredCard = true),
        modifier = modifier
            .height(82.dp)
            .scale(scale)
            .card3DShadow(
                cornerRadius = 16.dp,
                isDark = isDark,
                elevation = 12.dp,
                glowColor = colors.lastOrNull()
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(colors))
                .inner3DBevel(isDark = isDark, isColoredCard = true)
                .drawBehind {
                    val shinePath = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width * 0.52f, 0f)
                        lineTo(size.width * 0.22f, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(
                        path = shinePath,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
                }
                .padding(horizontal = 11.dp, vertical = 8.dp)
        ) {
            if (showBars) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(width = 44.dp, height = 34.dp)
                ) {
                    val barW = size.width / 6.2f
                    val heights = listOf(0.32f, 0.50f, 0.42f, 0.72f, 0.92f)
                    heights.forEachIndexed { idx, h ->
                        val bh = size.height * h
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.24f),
                            topLeft = Offset(idx * (barW * 1.18f), size.height - bh),
                            size = Size(barW * 0.85f, bh),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }
                    if (showTrendLine) {
                        val trendPath = Path().apply {
                            moveTo(0f, size.height * 0.48f)
                            lineTo(size.width * 0.30f, size.height * 0.24f)
                            lineTo(size.width * 0.55f, size.height * 0.36f)
                            lineTo(size.width * 0.95f, size.height * 0.04f)
                        }
                        drawPath(
                            path = trendPath,
                            color = Color.White.copy(alpha = 0.42f),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 12.sp
                    )
                    Text(
                        text = value,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp
                    )
                    if (growthPct != null) {
                        val isDown = growthPct < 0
                        val arrow = if (isDown) "↓" else "↑"
                        val sign = if (growthPct > 0) "+" else ""
                        val pctColor = when {
                            isDown -> Color(0xFFFECACA)
                            growthPct > 0 -> Color(0xFFBBF7D0)
                            else -> Color.White.copy(alpha = 0.90f)
                        }
                        Text(
                            text = "$arrow $sign$growthPct%",
                            color = pctColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            lineHeight = 12.sp
                        )
                    } else if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.95f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 12.sp
                        )
                    }
                }
            }
            if (showChevron) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                )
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = 650f),
        label = "qaScale"
    )

    val isDark = isThemeDark()
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = card3DBorder(isDark = isDark, isColoredCard = true),
        modifier = modifier
            .height(80.dp)
            .scale(scale)
            .card3DShadow(
                cornerRadius = 14.dp,
                isDark = isDark,
                elevation = 10.dp,
                glowColor = colors.lastOrNull()
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors))
                .inner3DBevel(isDark = isDark, isColoredCard = true)
                .padding(horizontal = 3.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 9.5.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun SalesInteractiveAreaChart(
    points: List<ChartPoint>,
    currencySymbol: String,
    labelColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(3000.0)
    val defaultSelectedIdx = remember(points) {
        if (points.isEmpty()) 0
        else {
            val peakIdx = points.indices.maxByOrNull { points[it].value } ?: 0
            if (points[peakIdx].value > 0.0) peakIdx else (points.size / 2).coerceAtMost(points.lastIndex)
        }
    }
    var selectedIdx by remember(points) { mutableIntStateOf(defaultSelectedIdx) }
    var chartCanvasSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val density = LocalDensity.current

    val periodTotal = remember(points) { points.sumOf { it.value } }
    val safeIdx = selectedIdx.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val activePoint = points.getOrNull(safeIdx)
    val tooltipText = if (activePoint != null) {
        if (activePoint.value > 0.0) Formatters.formatCurrency(activePoint.value, currencySymbol)
        else Formatters.formatCurrency(periodTotal, currencySymbol)
    } else "${currencySymbol}0"

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Y-axis ticks (3 compact steps: top, mid, 0k)
                Column(
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .padding(top = 22.dp, bottom = 5.dp, end = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(Formatters.formatCompactCurrency(maxVal, ""), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = labelColor, maxLines = 1)
                    Text(Formatters.formatCompactCurrency(maxVal / 2.0, ""), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = labelColor, maxLines = 1)
                    Text("0k", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = labelColor, maxLines = 1)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onSizeChanged { chartCanvasSize = it }
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isEmpty()) return@detectTapGestures
                                val padPx = 10.dp.toPx()
                                val usableW = (size.width - padPx * 2f).coerceAtLeast(1f)
                                val frac = ((offset.x - padPx) / usableW).coerceIn(0f, 1f)
                                val nearest = (frac * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                selectedIdx = nearest
                            }
                        }
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 22.dp, bottom = 5.dp, start = 10.dp, end = 10.dp)
                    ) {
                        val w = size.width
                        val h = size.height

                        // Horizontal grid lines
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = h * frac
                            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                        }

                        if (points.isEmpty()) return@Canvas

                        val stepX = if (points.size > 1) w / (points.size - 1) else w
                        // Vertical faint grid lines aligned with X points
                        points.indices.forEach { idx ->
                            val x = if (points.size > 1) idx * stepX else w / 2f
                            drawLine(gridColor.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, h), strokeWidth = 0.8.dp.toPx())
                        }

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
                                listOf(Color(0xFF1677FF).copy(alpha = 0.30f), Color(0xFF1677FF).copy(alpha = 0.02f))
                            )
                        )

                        drawPath(
                            path = strokePath,
                            color = Color(0xFF1677FF),
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                        )

                        coords.forEachIndexed { idx, pt ->
                            val isSelected = idx == safeIdx
                            if (isSelected) {
                                drawCircle(Color(0xFF1677FF).copy(alpha = 0.18f), radius = 8.5.dp.toPx(), center = pt)
                            }
                            drawCircle(Color.White, radius = if (isSelected) 5.5.dp.toPx() else 4.5.dp.toPx(), center = pt)
                            drawCircle(Color(0xFF1677FF), radius = if (isSelected) 3.8.dp.toPx() else 3.dp.toPx(), center = pt)
                        }
                    }

                    // Floating Dark Navy Tooltip with pointer right above selected point
                    if (points.isNotEmpty() && chartCanvasSize.width > 0) {
                        val padPx = with(density) { 10.dp.toPx() }
                        val topPadPx = with(density) { 22.dp.toPx() }
                        val bottomPadPx = with(density) { 5.dp.toPx() }
                        val usableW = (chartCanvasSize.width - padPx * 2f).coerceAtLeast(1f)
                        val usableH = (chartCanvasSize.height - topPadPx - bottomPadPx).coerceAtLeast(1f)
                        val dotX = if (points.size > 1) padPx + safeIdx * (usableW / (points.size - 1)) else chartCanvasSize.width / 2f
                        val ptVal = points[safeIdx].value
                        val dotY = topPadPx + usableH - ((ptVal / maxVal).toFloat().coerceIn(0f, 1f) * usableH)

                        val tooltipW = with(density) { 88.dp.toPx() }
                        val tooltipH = with(density) { 22.dp.toPx() }
                        val clampedX = (dotX - tooltipW / 2f).coerceIn(0f, (chartCanvasSize.width - tooltipW).coerceAtLeast(0f))
                        val targetY = (dotY - tooltipH - with(density) { 8.dp.toPx() }).coerceAtLeast(0f)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .offset { IntOffset(clampedX.roundToInt(), targetY.roundToInt()) }
                                .width(88.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF0A2458),
                                shadowElevation = 3.dp
                            ) {
                                Text(
                                    text = tooltipText,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Canvas(modifier = Modifier.size(width = 10.dp, height = 5.dp)) {
                                val tri = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(size.width, 0f)
                                    lineTo(size.width / 2f, size.height)
                                    close()
                                }
                                drawPath(tri, Color(0xFF0A2458))
                            }
                        }
                    }
                }
            }
        }

        // X-axis day/month labels aligned with plotted points
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp, end = 8.dp, top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = if (points.size > 7) 2 else 1
            points.forEachIndexed { idx, pt ->
                if (idx % step == 0 || idx == points.lastIndex) {
                    Text(
                        text = pt.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == safeIdx) CardBlueEnd else labelColor
                    )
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
    textColor: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier
) {
    val total = (inStockCount + lowStockCount + outOfStockCount).coerceAtLeast(1)
    val animatedPct by animateFloatAsState(targetValue = inStockPercent.toFloat(), label = "stockPct")

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val stroke = 9.5.dp.toPx()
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
                    drawArc(Color(0xFF00B85C), start, greenSweep, false, topLeft, arcSize, style = Stroke(stroke))
                    start += greenSweep
                }
                if (amberSweep > 0f) {
                    drawArc(Color(0xFFFACC15), start, amberSweep, false, topLeft, arcSize, style = Stroke(stroke))
                    start += amberSweep
                }
                if (greySweep > 0f) {
                    drawArc(Color(0xFFCBD5E1), start, greySweep, false, topLeft, arcSize, style = Stroke(stroke))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${animatedPct.toInt()}%",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.5.sp,
                color = textColor,
                lineHeight = 17.sp
            )
            Text(
                "In Stock",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = mutedColor,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
private fun StockLegendDot(
    color: Color,
    label: String,
    count: Int,
    textColor: Color,
    mutedColor: Color
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(7.5.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Column {
            Text(
                label,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                "($count)",
                fontSize = 9.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = mutedColor,
                maxLines = 1
            )
        }
    }
}
