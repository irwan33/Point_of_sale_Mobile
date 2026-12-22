package com.ubykasir.pos.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.material3.Text
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.core.format.greeting
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.jsRound
import com.ubykasir.pos.core.money.revenueStats
import com.ubykasir.pos.data.DashboardData
import com.ubykasir.pos.data.DashboardKpis
import com.ubykasir.pos.data.OrderSummaryDto
import com.ubykasir.pos.data.RevenuePoint
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PathIcon
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.SectionCard
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TabItem
import com.ubykasir.pos.ui.components.UnderlineTabs
import com.ubykasir.pos.ui.components.liftShadow
import com.ubykasir.pos.ui.components.softShadow
import com.ubykasir.pos.ui.orders.OrderDetailModal
import com.ubykasir.pos.ui.orders.OrderDetailViewModel
import com.ubykasir.pos.ui.orders.orderStatusTone
import com.ubykasir.pos.ui.orders.tableStatusTone
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import com.ubykasir.pos.ui.koinViewModel
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.ubykasir.pos.ui.shell.mainPadding

private val CardShape = RoundedCornerShape(22.dp)

/** Kartu Beranda: rounded-22, garis, bayangan lembut, p-5. */
@Composable
private fun HomeCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.softShadow(CardShape).clip(CardShape).background(Lv.surface).border(1.dp, Lv.line, CardShape).padding(20.dp), content = content)
}

/** PILL dan DARK_PILL di home/page.tsx. */
@Composable
private fun Pill(text: String, dark: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.then(if (dark) Modifier.liftShadow(CircleShape) else Modifier).clip(CircleShape)
            .background(if (dark) Lv.actionGradient else SolidColor(Color(0xFFE4DFFB)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
    ) { T(text, 12, (if (dark) Color.White else Lv.actionText).copy(alpha = if (enabled) 1f else 0.6f), FontWeight.SemiBold, maxLines = 1) }
}

/** Grid responsif sederhana: kolom sama lebar bila layar cukup lebar. */
@Composable
private fun Grid(columns: Int, gap: Dp, items: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun HomeScreen(staff: StaffDto, vm: HomeViewModel, nav: ShellNav) {
    val dashboardState by vm.dashboard.state.collectAsState()
    val entitlementsState by vm.entitlements.state.collectAsState()
    val variant by vm.variant.collectAsState()
    val selectedOrder by vm.selectedOrder.collectAsState()
    val features = entitlementsState.data?.features.orEmpty()
    val inventoryEnabled = features["inv"] == true
    val qrEnabled = features["qr"] == true
    val multiEnabled = features["multi"] == true
    val data = dashboardState.data

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val sm = width >= 640.dp
        val md = width >= 768.dp
        val lg = width >= 1024.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                dashboardState.isLoading -> LoadingState("Memuat beranda...")
                dashboardState.isError && data == null -> ErrorState(description = dashboardState.error, onRetry = vm.dashboard::refresh)
                data == null -> EmptyState("Data beranda tidak tersedia")
                else -> HomeContent(staff, vm, nav, data, variant, inventoryEnabled, qrEnabled, multiEnabled, md, lg, sm)
            }
        }
    }
    selectedOrder?.let { orderNo ->
        val detail = koinViewModel<OrderDetailViewModel>("order-$orderNo", orderNo)
        OrderDetailModal(detail, orderNo) { vm.selectOrder(null) }
    }
}

@Composable
private fun HomeContent(
    staff: StaffDto, vm: HomeViewModel, nav: ShellNav, data: DashboardData, variant: String,
    inventoryEnabled: Boolean, qrEnabled: Boolean, multiEnabled: Boolean, md: Boolean, lg: Boolean, sm: Boolean,
) {
    val pendingAction by vm.pending.collectAsState()
    val active = data.activeOrders
    val pending = data.pendingOrders
    val processing = active.filter { it.status == "CONFIRMED" || it.status == "PREPARING" }
    val ready = active.filter { it.status == "READY" }

    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(end = 12.dp)) {
            val hour = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour
            T("${greeting(hour)}, ${staff.name.ifEmpty { "Pemilik" }}", 26, weight = FontWeight.Bold, letterSpacing = (-0.025).em)
            T("${data.kpis.activeOrders} pesanan aktif · ${data.kpis.paidCount} transaksi lunas hari ini", 13, Lv.muted, modifier = Modifier.padding(top = 2.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderLink("Lihat Pesanan", "M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6", count = data.kpis.activeOrders) { nav.openTab("orders") }
            HeaderLink("Mulai Transaksi", "M4 10h16v10H4zM7 10V5h10v5M8 14h2M14 14h2M8 17h8", dark = true) { nav.openTab("pos") }
        }
    }
    if (staff.role == "OWNER") OnboardingCard(vm, inventoryEnabled, nav)
    RevenueOverview(vm, data.kpis, inventoryEnabled, md, lg, nav)

    when (variant) {
        "FOKUS" -> Grid(if (lg) 2 else 1, 16.dp, listOf({ m -> InboxCard(vm, data, inventoryEnabled, nav, m) }, { m -> TopProductsCard(vm, nav, sm, m) }))
        "PAPAN" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val shape = RoundedCornerShape(12.dp)
            FlowRow(
                Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.line, shape).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KpiLine(data.kpis)
                if (data.serviceRequests.isNotEmpty()) Badge("${data.serviceRequests.size} permintaan meja", BadgeTone.LOW, Modifier.clickable { nav.go("/app/tables") })
                if (data.lowIngredients.isNotEmpty()) Badge("${data.lowIngredients.size} bahan stok rendah", BadgeTone.LOW, Modifier.clickable { nav.go("/app/inventory") })
            }
            Grid(if (lg) 3 else 1, 12.dp, listOf(
                { m ->
                    BoardColumn("Menunggu konfirmasi", pending.size, m) {
                        pending.forEach { order ->
                            BoardCard(order.orderNo, order.channelLabel, order.tableName, order.customerName, order.items.joinToString(", ") { "${it.quantity}× ${it.name}" }, vm::selectOrder) {
                                PosButton("Konfirmasi", { vm.confirm(order) }, size = ButtonSize.SM, variant = ButtonVariant.DARK, enabled = !pendingAction)
                            }
                        }
                    }
                },
                { m ->
                    BoardColumn("Diproses", processing.size, m) {
                        processing.forEach { order ->
                            BoardCard(order.orderNo, order.channelLabel, order.tableName, order.customerName, order.itemSummary, vm::selectOrder) {
                                PosButton(
                                    if (order.status == "CONFIRMED") "Mulai proses" else "Tandai siap",
                                    { vm.advance(order.orderNo, if (order.status == "CONFIRMED") "PREPARING" else "READY") },
                                    size = ButtonSize.SM, variant = ButtonVariant.DARK, enabled = !pendingAction,
                                )
                            }
                        }
                    }
                },
                { m ->
                    BoardColumn("Siap diantar", ready.size, m) {
                        ready.forEach { order ->
                            BoardCard(order.orderNo, order.channelLabel, order.tableName, order.customerName, order.itemSummary, vm::selectOrder) {
                                PosButton("Selesaikan", { vm.advance(order.orderNo, "COMPLETED") }, size = ButtonSize.SM, variant = ButtonVariant.DARK, enabled = !pendingAction)
                            }
                        }
                    }
                },
            ))
        }
        "TAB" -> TabVariant(vm, data, qrEnabled, inventoryEnabled, nav)
        "KLASIK" -> ClassicVariant(vm, data, inventoryEnabled, nav, sm, lg)
    }

    if (staff.role == "OWNER" && multiEnabled) BusinessesOverview(vm, sm)

    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        T("Tampilan beranda", 12, Lv.muted)
        Row(Modifier.clip(CircleShape).background(Lv.surface).horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Domain.HOME_VIEWS.forEach { view ->
                val on = variant == view
                Box(
                    Modifier.then(if (on) Modifier.liftShadow(CircleShape) else Modifier).clip(CircleShape)
                        .background(if (on) Lv.actionGradient else SolidColor(Color.Transparent))
                        .clickable(role = Role.Button) { vm.changeVariant(view) }.padding(horizontal = 12.dp, vertical = 4.dp),
                ) { T(Domain.HOME_VIEW_LABELS[view].orEmpty(), 12, if (on) Color.White else Lv.muted, FontWeight.SemiBold, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun HeaderLink(text: String, icon: String, dark: Boolean = false, count: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.then(if (dark) Modifier.liftShadow(CircleShape) else Modifier.softShadow(CircleShape)).clip(CircleShape)
            .background(if (dark) Lv.actionGradient else SolidColor(Lv.surface))
            .then(if (dark) Modifier else Modifier.border(1.dp, Lv.line, CircleShape))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (dark) Color.White else Lv.actionText
        PathIcon(icon, color)
        T(text, 13, color, FontWeight.SemiBold, maxLines = 1)
        count?.let {
            Box(Modifier.heightIn(min = 20.dp).widthIn(min = 20.dp).clip(CircleShape).background(Lv.soft).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                T("$it", 11, color, FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun KpiLine(kpis: DashboardKpis) {
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
            append(formatIDR(kpis.revenueToday))
            pop()
            append(" hari ini · ${kpis.paidCount} transaksi · ${kpis.activeOrders} pesanan aktif")
        },
        color = Lv.ink, fontSize = fs(11),
    )
}

@Composable
private fun OnboardingCard(vm: HomeViewModel, inventory: Boolean, nav: ShellNav) {
    val entitlements by vm.entitlements.state.collectAsState()
    if (entitlements.data == null) return
    val products by vm.onboardingProducts.state.collectAsState()
    val categories by vm.onboardingCategories.state.collectAsState()
    val expenses by vm.onboardingExpenses.state.collectAsState()
    val ingredients by vm.onboardingIngredients.state.collectAsState()
    val menu = products.data ?: return
    val steps = onboardingSteps(inventory, menu, ingredients.data, categories.data, expenses.data) ?: return
    PosCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        T("Langkah awal usaha", 13, weight = FontWeight.Bold)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.forEachIndexed { index, step ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    T("${index + 1}. ${step.label}", 11)
                    if (step.done) Badge("Selesai", BadgeTone.OK) else PosButton("Mulai", { nav.go(step.path) }, size = ButtonSize.SM)
                }
            }
        }
    }
}

@Composable
private fun RevenueOverview(vm: HomeViewModel, kpis: DashboardKpis, inventoryEnabled: Boolean, md: Boolean, lg: Boolean, nav: ShellNav) {
    var range by remember { mutableStateOf("14H") }
    val revenueState by vm.revenue.state.collectAsState()
    val revenue = revenueState.data
    val daily = revenue?.daily.orEmpty()
    val stats = revenueStats(daily.map { it.revenue }, kpis.revenueToday, kpis.paidCount)

    val todayCard: @Composable (Modifier) -> Unit = { m ->
        Column(
            m.liftShadow(CardShape).clip(CardShape).background(Brush.linearGradient(listOf(Lv.violet, Color(0xFF4F3FB8)))).padding(20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        PathIcon("M3 6h18v12H3zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z", Color.White)
                    }
                    T("Omzet hari ini", 14, Color.White, FontWeight.SemiBold)
                }
                stats.change?.let { change ->
                    val up = change >= 0
                    Box(Modifier.clip(CircleShape).background(if (up) Color(0xFFDFF5E8) else Lv.outBg).padding(horizontal = 12.dp, vertical = 4.dp)) {
                        T("${if (up) "+" else ""}${jsNumberString(change)}% kemarin", 12, if (up) Lv.ink else Lv.out, FontWeight.SemiBold)
                    }
                }
            }
            Box(Modifier.weight(1f, fill = false).heightIn(min = 24.dp))
            T(formatIDR(stats.today), if (lg || md) 40 else 34, Color.White, FontWeight.Bold, letterSpacing = (-0.025).em, lineHeight = 1f, modifier = Modifier.padding(top = 24.dp))
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                T("Tertinggi 14 hari ${formatIDR(stats.best)}", 11, Color.White.copy(alpha = 0.8f))
                T("${jsNumberString(stats.bestPercent)}%", 11, Color.White, FontWeight.SemiBold)
            }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxWidth((stats.bestPercent / 100).toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Color.White))
            }
        }
    }
    val paidCard: @Composable (Modifier) -> Unit = { m ->
        HomeCard(m) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconTile("M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6", Lv.planBg, Lv.action)
                if (stats.average > 0) T("Rata-rata ${formatIDR(stats.average)}", 12, Lv.muted)
            }
            T("Transaksi lunas", 12, Lv.muted, modifier = Modifier.padding(top = 20.dp))
            T("${kpis.paidCount} pesanan", 22, weight = FontWeight.Bold)
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (kpis.paymentMethods.isEmpty()) {
                    T("Belum ada pembayaran hari ini", 12, Lv.muted)
                } else {
                    kpis.paymentMethods.forEach {
                        Box(Modifier.clip(CircleShape).background(Lv.soft).padding(horizontal = 10.dp, vertical = 4.dp)) { T("${it.label} · ${it.count}", 11, weight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
    val productCard: @Composable (Modifier) -> Unit = { m ->
        HomeCard(m) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconTile("M5 3h14v18H5zM8 7h8M8 11h2M12 11h2M8 15h2M12 15h2M16 11v4", Color(0xFFFDF1CF), Color(0xFF9A6B00))
                Pill("${if (inventoryEnabled) "Perbaiki" else "Atur HPP"} →") { nav.go("/app/products") }
            }
            T(if (inventoryEnabled) "Produk tidak siap" else "Produk belum punya HPP", 12, Lv.muted, modifier = Modifier.padding(top = 20.dp))
            T("${kpis.badProducts} produk", 22, weight = FontWeight.Bold)
            T(if (inventoryEnabled) "Lengkapi resep dan stok agar siap dijual" else "Lengkapi modal agar margin akurat", 12, Lv.muted, modifier = Modifier.padding(top = 12.dp))
        }
    }
    when {
        lg -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            todayCard(Modifier.weight(1.45f).fillMaxHeight())
            paidCard(Modifier.weight(1f).fillMaxHeight())
            productCard(Modifier.weight(1f).fillMaxHeight())
        }
        md -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            todayCard(Modifier.fillMaxWidth())
            Grid(2, 16.dp, listOf(paidCard, productCard))
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            todayCard(Modifier.fillMaxWidth())
            paidCard(Modifier.fillMaxWidth())
            productCard(Modifier.fillMaxWidth())
        }
    }

    val chartError: @Composable () -> Unit = { T("Grafik omset belum dapat dimuat. Data lain tetap dapat digunakan.", 12, Lv.muted, modifier = Modifier.padding(vertical = 24.dp)) }
    Grid(if (lg) 2 else 1, 16.dp, listOf(
        { m ->
            HomeCard(m) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        T("Omset harian", 16, weight = FontWeight.Bold)
                        T("${if (range == "7H") "7" else "14"} hari terakhir · pesanan lunas", 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    Row(Modifier.clip(CircleShape).background(Lv.soft).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("7H", "14H").forEach { key ->
                            val on = range == key
                            Box(
                                Modifier.then(if (on) Modifier.liftShadow(CircleShape) else Modifier).clip(CircleShape)
                                    .background(if (on) Lv.actionGradient else SolidColor(Color.Transparent))
                                    .clickable(role = Role.Button) { range = key }.padding(horizontal = 12.dp, vertical = 4.dp),
                            ) { T(key, 11, if (on) Color.White else Lv.muted, FontWeight.SemiBold) }
                        }
                    }
                }
                when {
                    revenueState.isLoading -> LoadingState("Memuat grafik omset...")
                    revenueState.isError || revenue == null -> chartError()
                    else -> RevenueBars(if (range == "7H") daily.takeLast(7) else daily)
                }
            }
        },
        { m ->
            HomeCard(m) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        T("Omset bulanan", 16, weight = FontWeight.Bold)
                        T("6 bulan terakhir · tren pertumbuhan", 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    revenue?.let {
                        Column(horizontalAlignment = Alignment.End) {
                            T("Bulan ini", 11, Lv.muted)
                            Text(formatIDR(it.totalMonth), color = Lv.ink, fontSize = fs(15), fontWeight = FontWeight.Normal, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                when {
                    revenueState.isLoading -> LoadingState("Memuat grafik omset...")
                    revenueState.isError || revenue == null -> chartError()
                    else -> RevenueLine(revenue.monthly)
                }
            }
        },
    ))
}

@Composable
private fun IconTile(path: String, bg: Color, tint: Color) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) { PathIcon(path, tint, 20.dp) }
}

@Composable
private fun RevenueBars(points: List<RevenuePoint>) {
    val max = maxOf(1.0, points.maxOfOrNull { it.revenue } ?: 0.0)
    val last = points.lastOrNull()
    val labelIndexes = if (points.size <= 7) points.indices.toList() else listOf(0, (points.size - 1) / 2, points.size - 1)
    Column(Modifier.padding(top = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            points.forEachIndexed { index, point ->
                val isLast = index == points.size - 1
                val height = maxOf(if (point.revenue > 0) 6.0 else 3.0, jsRound((point.revenue / max) * 100))
                Box(
                    Modifier.weight(1f).fillMaxHeight((height / 100).toFloat().coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(if (isLast) Brush.verticalGradient(listOf(Lv.violet, Lv.violetDeep)) else SolidColor(Color(0xFFD5CFFA))),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            labelIndexes.forEach { index ->
                val point = points.getOrNull(index) ?: return@forEach
                val isLast = point == last
                T(point.label + if (isLast) " · ${formatIDR(point.revenue)}" else "", 11, if (isLast) Lv.ink else Lv.muted, if (isLast) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

/** RevenueLine: kurva kubik di kanvas 600x170 dengan area gradasi dan titik. */
@Composable
private fun RevenueLine(points: List<RevenuePoint>) {
    val width = 600f
    val height = 170f
    val padX = 50f
    val top = 20f
    val bottom = 150f
    val max = maxOf(1.0, points.maxOfOrNull { it.revenue } ?: 0.0)
    val step = if (points.size > 1) (width - padX * 2) / (points.size - 1) else 0f
    val coords = points.mapIndexed { index, point -> Offset(padX + index * step, (bottom - (point.revenue / max) * (bottom - top)).toFloat()) }
    Column(Modifier.padding(top = 16.dp)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(width / height)) {
            val s = size.width / width
            fun o(p: Offset) = Offset(p.x * s, p.y * s)
            val grid = Color(0xFFE6E2F4)
            listOf(60f, 105f).forEach { y -> drawLine(grid, Offset(0f, y * s), Offset(size.width, y * s), s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * s, 5 * s))) }
            drawLine(grid, Offset(0f, bottom * s), Offset(size.width, bottom * s), s)
            if (coords.isEmpty()) return@Canvas
            val line = Path().apply {
                coords.forEachIndexed { index, point ->
                    if (index == 0) moveTo(o(point).x, o(point).y)
                    else {
                        val previous = coords[index - 1]
                        val mid = (previous.x + point.x) / 2
                        cubicTo(mid * s, previous.y * s, mid * s, point.y * s, point.x * s, point.y * s)
                    }
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(coords.last().x * s, bottom * s)
                lineTo(coords.first().x * s, bottom * s)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(Color(0xFFC9C1F7).copy(alpha = 0.6f), Color(0xFFC9C1F7).copy(alpha = 0.05f)), startY = 0f, endY = height * s))
            drawPath(line, Lv.violetDeep, style = Stroke(3 * s, cap = StrokeCap.Round))
            coords.forEachIndexed { index, point ->
                drawCircle(if (index == coords.size - 1) Lv.violetDeep else Color.White, 5.5f * s, o(point))
                drawCircle(Lv.violetDeep, 5.5f * s, o(point), style = Stroke(2.5f * s))
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp).height(18.dp)) {
            val w = maxWidth
            coords.forEachIndexed { index, point ->
                val isLast = index == coords.size - 1
                Box(Modifier.fillMaxWidth().padding(start = (w * (point.x / width)) - 24.dp.coerceAtMost(w * (point.x / width)))) {
                    T(points[index].label, 11, if (isLast) Lv.ink else Lv.muted, if (isLast) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

private data class InboxItem(val key: String, val kind: String, val title: String, val description: String, val action: @Composable () -> Unit)

private val INBOX_ICONS = mapOf(
    "order" to ("M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2M18 18h2v2M14 20h2" to Lv.out),
    "request" to ("M12 4a6 6 0 0 0-6 6v4l-2 3h16l-2-3v-4a6 6 0 0 0-6-6zM10 20h4" to Lv.low),
    "product" to ("M5 3h14v18H5zM8 7h8M8 11h2M12 11h2M8 15h2M12 15h2M16 11v4" to Lv.ink),
    "stock" to ("M4 7h16v13H4zM3 4h18v3H3zM10 11h4" to Color(0xFFC2410C)),
)

@Composable
private fun InboxCard(vm: HomeViewModel, data: DashboardData, inventoryEnabled: Boolean, nav: ShellNav, modifier: Modifier) {
    val pendingAction by vm.pending.collectAsState()
    val inbox = buildList {
        data.lowIngredients.forEach { ingredient ->
            add(InboxItem("ingredient-${ingredient.id}", "stock", "Stok ${ingredient.name} menipis",
                "Tersisa ${jsNumberString(ingredient.available)} ${ingredient.baseUnit} · Batas aman ${jsNumberString(ingredient.minStock)} ${ingredient.baseUnit}") { Pill("Isi Stok") { nav.go("/app/inventory") } })
        }
        if (data.badProducts.isNotEmpty()) {
            val names = data.badProducts.map { it.name }
            add(InboxItem("products", "product", "${names.size} produk ${if (inventoryEnabled) "tidak siap" else "belum punya HPP"}",
                if (names.size > 3) "${names.take(3).joinToString(", ")}, +${names.size - 3} lagi" else names.joinToString(", ")) {
                Pill(if (inventoryEnabled) "Perbaiki" else "Atur HPP") { nav.go("/app/products") }
            })
        }
        if (data.pendingOrders.isNotEmpty()) {
            val first = data.pendingOrders.first()
            val sameChannel = data.pendingOrders.all { it.channel == first.channel }
            add(InboxItem("orders", "order", "${data.pendingOrders.size} pesanan ${if (sameChannel) "${first.channelLabel} " else ""}menunggu",
                listOfNotNull("#${first.orderNo}", first.tableName, first.customerName).filter { it.isNotEmpty() }.joinToString(" · ")) {
                Pill("Cek Pesanan", dark = true) { nav.openTab("orders") }
            })
        }
        data.serviceRequests.forEach { request ->
            add(InboxItem("request-${request.id}", "request", request.tableName, "${request.typeLabel} · ${formatDateTime(request.createdAt)}") {
                Pill("Selesai dilayani", enabled = !pendingAction) { vm.serve(request.id) }
            })
        }
    }
    HomeCard(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                T("Perlu tindakan", 16, weight = FontWeight.Bold)
                T(if (inbox.isNotEmpty()) "${inbox.size} hal yang perlu perhatian hari ini" else "Semua beres", 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
            }
            if (inbox.isNotEmpty()) Box(Modifier.clip(CircleShape).background(Lv.outBg).padding(horizontal = 12.dp, vertical = 4.dp)) { T("${inbox.size} tugas", 12, Lv.out, FontWeight.SemiBold) }
        }
        if (inbox.isEmpty()) {
            EmptyState("Semua beres", "Tidak ada tugas yang menunggu.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                inbox.take(8).forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lv.canvas).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val (path, tone) = INBOX_ICONS.getValue(item.kind)
                            PathIcon(path, tone, 20.dp, Modifier.padding(top = 2.dp))
                            Column {
                                T(item.title, 14, weight = FontWeight.Bold)
                                T(item.description, 12, Lv.muted, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        item.action()
                    }
                }
            }
        }
    }
}

@Composable
private fun TopProductsCard(vm: HomeViewModel, nav: ShellNav, sm: Boolean, modifier: Modifier) {
    val top by vm.topProducts.state.collectAsState()
    HomeCard(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                T("Produk terlaris hari ini", 16, weight = FontWeight.Bold)
                T("Berdasarkan jumlah item terjual", 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
            }
            Pill("Lihat Laporan") { nav.go("/app/reports") }
        }
        val rows = top.data.orEmpty()
        when {
            top.isLoading -> LoadingState("Memuat produk terlaris...")
            top.isError -> T("Produk terlaris belum dapat dimuat.", 12, Lv.muted, modifier = Modifier.padding(vertical = 12.dp))
            rows.isEmpty() -> EmptyState("Belum ada penjualan hari ini", "Produk terlaris muncul setelah ada transaksi.")
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val max = rows.first().quantity
                rows.forEach { product ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Lv.soft)) {
                            if (product.imageUrl.isNotEmpty()) AsyncImage(product.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Column(Modifier.weight(1f)) {
                            T(product.name, 14, weight = FontWeight.SemiBold, maxLines = 1)
                            Box(Modifier.padding(top = 4.dp).widthIn(max = 140.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(Lv.soft)) {
                                val pct = maxOf(6.0, jsRound((product.quantity / max) * 100))
                                Box(Modifier.fillMaxWidth((pct / 100).toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Lv.actionGradient))
                            }
                        }
                        T("${jsNumberString(product.quantity)} terjual", 12, Lv.muted, modifier = if (sm) Modifier.widthIn(min = 80.dp) else Modifier, align = TextAlign.End)
                        Text(formatIDR(product.revenue), color = Lv.ink, fontSize = fs(13), fontWeight = FontWeight.Normal, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End,
                            modifier = if (sm) Modifier.widthIn(min = 96.dp) else Modifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardColumn(title: String, count: Int, modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.heightIn(min = 200.dp).softShadow(shape).clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape).padding(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            T(title, 11, weight = FontWeight.Bold)
            Badge("$count", BadgeTone.MUTED)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { if (count == 0) EmptyState("Kosong") else content() }
    }
}

@Composable
private fun BoardCard(orderNo: String, channelLabel: String, tableName: String?, customerName: String?, items: String, onOpen: (String) -> Unit, action: @Composable () -> Unit) {
    PosCard(Modifier.fillMaxWidth(), padding = 10.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            T(orderNo, 11, weight = FontWeight.Bold)
            // Sama dengan web: waktu yang tampil adalah waktu sekarang, bukan waktu pesanan dibuat.
            T(formatDateTime(Clock.System.now().toString()), 9, Lv.faint)
        }
        T(channelLabel + (tableName?.let { " · $it" } ?: "") + (customerName?.let { " · $it" } ?: ""), 9, Lv.muted, modifier = Modifier.padding(top = 2.dp))
        T(items, 10, modifier = Modifier.padding(vertical = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            action()
            PosButton("Detail", { onOpen(orderNo) }, size = ButtonSize.SM)
        }
    }
}

@Composable
private fun ListRow(content: @Composable RowScope.() -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = content)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
    }
}

@Composable
private fun OrderLine(order: OrderSummaryDto, withTable: Boolean, onOpen: (String) -> Unit) {
    ListRow {
        Column(Modifier.weight(1f)) {
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, fontSize = fs(11)))
                    append(order.orderNo)
                    pop()
                    append(" · ${order.channelLabel}")
                    if (withTable && order.tableName != null) append(" · ${order.tableName}")
                },
                color = Lv.ink, fontSize = fs(11),
            )
            T(order.itemSummary, 10, Lv.muted, modifier = Modifier.padding(top = 2.dp))
        }
        Badge(order.statusLabel, orderStatusTone(order.status))
        PosButton("Buka", { onOpen(order.orderNo) }, size = ButtonSize.SM)
    }
}

@Composable
private fun TabVariant(vm: HomeViewModel, data: DashboardData, qrEnabled: Boolean, inventoryEnabled: Boolean, nav: ShellNav) {
    val tab by vm.tab.collectAsState()
    val pendingAction by vm.pending.collectAsState()
    val counts = homeTabCounts(data)
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.line, shape).padding(horizontal = 12.dp, vertical = 10.dp)) { KpiLine(data.kpis) }
        UnderlineTabs(
            buildList {
                add(TabItem("pesanan", "Pesanan", counts["pesanan"]))
                if (qrEnabled) add(TabItem("meja", "Meja", counts["meja"]))
                if (inventoryEnabled) add(TabItem("stok", "Stok", counts["stok"]))
                add(TabItem("produk", "Produk", counts["produk"]))
            },
            tab, vm::setTab,
        )
        when (tab) {
            "pesanan" -> Column {
                if (data.pendingOrders.isNotEmpty()) {
                    PosButton("Konfirmasi semua (${data.pendingOrders.size})", { data.pendingOrders.forEach(vm::confirm) }, Modifier.padding(bottom = 8.dp), size = ButtonSize.SM, variant = ButtonVariant.DARK, enabled = !pendingAction)
                }
                if (data.activeOrders.isEmpty()) EmptyState("Tidak ada pesanan aktif", "Pesanan baru muncul di sini.")
                else data.activeOrders.forEach { OrderLine(it, withTable = true, onOpen = vm::selectOrder) }
            }
            "meja" -> if (qrEnabled) {
                val tables by vm.tables.state.collectAsState()
                if (tables.isLoading) {
                    LoadingState("Memuat meja...")
                } else {
                    Column {
                        tables.data.orEmpty().filter { it.isActive }.forEach { table ->
                            ListRow {
                                Column(Modifier.weight(1f)) {
                                    T(table.name, 11, weight = FontWeight.Bold)
                                    T("${table.areaLabel} · ${table.orderCount} pesanan", 10, Lv.muted)
                                }
                                Badge(table.status.label, tableStatusTone(table.status.code))
                                if (table.requests.isNotEmpty()) PosButton("Layani", { nav.go("/app/tables") }, size = ButtonSize.SM, variant = ButtonVariant.DARK)
                            }
                        }
                    }
                }
            }
            "stok" -> if (data.lowIngredients.isEmpty()) {
                EmptyState("Stok aman", "Semua bahan di atas batas minimum.")
            } else {
                Column {
                    data.lowIngredients.forEach { ingredient ->
                        ListRow {
                            Column(Modifier.weight(1f)) {
                                T(ingredient.name, 11, weight = FontWeight.Bold)
                                T("Tersedia ${jsNumberString(ingredient.available)} ${ingredient.baseUnit} · minimum ${jsNumberString(ingredient.minStock)} ${ingredient.baseUnit}", 10, Lv.muted)
                            }
                            PosButton("Restock", { nav.go("/app/inventory") }, size = ButtonSize.SM, variant = ButtonVariant.DARK)
                        }
                    }
                }
            }
            "produk" -> if (data.badProducts.isEmpty()) {
                EmptyState("Semua produk siap", "Tidak ada produk habis atau belum lengkap.")
            } else {
                Column {
                    data.badProducts.forEach { product ->
                        ListRow {
                            Column(Modifier.weight(1f)) {
                                T(product.name, 11, weight = FontWeight.Bold)
                                T(product.reason, 10, Lv.muted)
                            }
                            PosButton("Perbaiki", { nav.go("/app/products") }, size = ButtonSize.SM)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicVariant(vm: HomeViewModel, data: DashboardData, inventoryEnabled: Boolean, nav: ShellNav, sm: Boolean, lg: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val kpis = listOf(
            "Omzet hari ini" to formatIDR(data.kpis.revenueToday), "Transaksi lunas" to "${data.kpis.paidCount}",
            "Pesanan aktif" to "${data.kpis.activeOrders}", "Produk tidak siap" to "${data.kpis.badProducts}",
        )
        Grid(if (lg) 4 else if (sm) 2 else 1, 8.dp, kpis.map { (label, value) -> { m: Modifier -> KpiCard(label, value, m) } })
        Grid(if (lg) 2 else 1, 12.dp, listOf(
            { m ->
                SectionCard(m, title = "Pesanan aktif (${data.activeOrders.size})") {
                    if (data.activeOrders.isEmpty()) EmptyState("Belum ada pesanan aktif")
                    else data.activeOrders.forEach { OrderLine(it, withTable = false, onOpen = vm::selectOrder) }
                }
            },
            { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionCard(Modifier.fillMaxWidth(), title = "Tindakan cepat") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PosButton("Mulai transaksi", { nav.openTab("pos") }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                            if (inventoryEnabled) PosButton("Tambah stok", { nav.go("/app/inventory") }, size = ButtonSize.SM)
                            PosButton("Buat produk", { nav.go("/app/products") }, size = ButtonSize.SM)
                            PosButton("Cek pesanan", { nav.openTab("orders") }, size = ButtonSize.SM)
                        }
                    }
                    if (!inventoryEnabled) {
                        SectionCard(Modifier.fillMaxWidth(), title = "Produk belum punya HPP (${data.badProducts.size})") {
                            if (data.badProducts.isEmpty()) EmptyState("Semua produk sudah punya HPP")
                            else data.badProducts.forEach { product ->
                                ListRow {
                                    T(product.name, 11, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    PosButton("Isi HPP", { nav.go("/app/products") }, size = ButtonSize.SM)
                                }
                            }
                        }
                    } else {
                        SectionCard(Modifier.fillMaxWidth(), title = "Bahan stok rendah (${data.lowIngredients.size})") {
                            if (data.lowIngredients.isEmpty()) EmptyState("Semua bahan di atas batas minimum")
                            else data.lowIngredients.forEach { ingredient ->
                                ListRow {
                                    Column(Modifier.weight(1f)) {
                                        T(ingredient.name, 11, weight = FontWeight.Bold)
                                        T("Tersedia ${jsNumberString(ingredient.available)} ${ingredient.baseUnit}", 10, Lv.muted)
                                    }
                                    Badge(ingredient.statusLabel, BadgeTone.LOW)
                                }
                            }
                        }
                    }
                }
            },
        ))
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier) {
    PosCard(modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            T(label, 10, Lv.muted)
            T(value, 20, weight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp), lineHeight = 1.25f)
        }
    }
}

@Composable
private fun BusinessesOverview(vm: HomeViewModel, sm: Boolean) {
    val state by vm.businesses.state.collectAsState()
    val data = state.data ?: return
    if (data.businesses.size < 2) return
    PosCard(Modifier.fillMaxWidth(), padding = if (sm) 20.dp else 16.dp) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                T("Omset semua usaha", 12, weight = FontWeight.Bold)
                T("${data.businesses.size} usaha · pesanan lunas", 10, Lv.muted, modifier = Modifier.padding(top = 2.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf("Hari ini" to data.totalToday, "Bulan ini" to data.totalMonth).forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.End) {
                        T(label, 9, Lv.muted)
                        T(formatIDR(value), 14, weight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
            T("Usaha", 9, Lv.muted, FontWeight.SemiBold, Modifier.weight(2f))
            T("Hari ini", 9, Lv.muted, FontWeight.SemiBold, Modifier.weight(1f), align = TextAlign.End)
            T("Bulan ini", 9, Lv.muted, FontWeight.SemiBold, Modifier.weight(1f), align = TextAlign.End)
        }
        data.businesses.forEach { business ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.weight(2f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(business.name, 11, weight = FontWeight.SemiBold)
                        if (business.current) Badge("Saat ini", BadgeTone.MUTED)
                    }
                    T("${business.outlets} outlet · ${business.paidToday} pesanan hari ini", 9, Lv.muted)
                }
                T(formatIDR(business.revenueToday), 11, modifier = Modifier.weight(1f), align = TextAlign.End)
                T(formatIDR(business.revenueMonth), 11, modifier = Modifier.weight(1f), align = TextAlign.End)
            }
        }
    }
}
