package com.ubykasir.pos.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.format.formatLongDate
import com.ubykasir.pos.core.format.formatStamp
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.cashDifferenceLabel
import com.ubykasir.pos.core.money.closingTotalAmount
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.methodSharePercent
import com.ubykasir.pos.core.money.receiptDifference
import com.ubykasir.pos.core.money.receiptNumber
import com.ubykasir.pos.data.DailyClosing
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.StoreDto
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PathIcon
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SectionCard
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.liftShadow
import com.ubykasir.pos.ui.components.softShadow
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.print.PrinterRow
import com.ubykasir.pos.print.closingLines
import com.ubykasir.pos.print.escPos
import com.ubykasir.pos.print.rememberPrintService

/** Data struk tutup kasir (closing-receipt.tsx), tampil di popup dan dicetak ke printer thermal. */
data class ClosingPrint(val data: DailyClosing, val store: StoreDto?, val cashier: String, val opening: Double, val counted: Double?, val printedAt: String)

private val METHOD_ICON = mapOf(
    "QRIS" to "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2h-2zM18 18h2v2h-2zM14 18h2M18 14h2",
    "CASH" to "M3 7h18v10H3zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5M6 10v4M18 10v4",
    "CARD" to "M3 6h18v12H3zM3 10h18M7 15h4",
    "COMPLIMENT" to "M4 11h16v9H4zM3 7h18v4H3zM12 7v13M12 7c-2-4-6-3-5 0M12 7c2-4 6-3 5 0",
)
internal val Mint = Color(0xFFD7F0E3)
private val GRID_WEIGHTS = listOf(2.4f, 1f, 0.6f, 1.1f, 1.1f)

@Composable
internal fun Mono(text: String, size: Int, color: Color = Lv.ink, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(text, modifier, color, fontSize = fs(size), fontFamily = FontFamily.Monospace, textAlign = align, maxLines = 1)
}

/** PILL dan DARK_PILL reports/page.tsx. */
@Composable
internal fun Pill(text: String, icon: String?, dark: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.alpha(if (enabled) 1f else 0.6f).then(if (dark) Modifier.liftShadow(CircleShape) else Modifier.softShadow(CircleShape)).clip(CircleShape)
            .background(if (dark) Lv.actionGradient else SolidColor(Lv.surface)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { PathIcon(it, if (dark) Color.White else Lv.ink) }
        T(text, 13, if (dark) Color.White else Lv.ink, FontWeight.SemiBold, maxLines = 1)
    }
}

/** "2026-12-21" ditampilkan seperti input tanggal peramban berlokal Indonesia. */
private fun displayDate(date: String) = date.split("-").takeIf { it.size == 3 }?.let { (y, m, d) -> "$d/$m/$y" } ?: date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerPopup(value: String, max: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    fun millis(date: String) = LocalDate.parse(date).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
    val maxMillis = max?.let(::millis)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = value.takeIf { it.isNotEmpty() }?.let(::millis),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = maxMillis == null || utcTimeMillis <= maxMillis
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                state.selectedDateMillis?.let { onPick(Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date.toString()) }
                onDismiss()
            }) { Text("Pilih") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    ) { DatePicker(state) }
}

/** Halaman Laporan (apps/web/app/app/reports/page.tsx). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(staff: StaffDto, vm: ReportsViewModel, nav: ShellNav) {
    val state by vm.state.collectAsState()
    val storeState by vm.store.state.collectAsState()
    val closingState by vm.closing.state.collectAsState()
    val data = closingState.data
    val store = storeState.data
    val outletClosed = store?.settings?.outletClosed == true
    val today = vm.today
    var picking by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val sm = width >= 640.dp
        val lg = width >= 1024.dp
        if (!sm) PhoneReports(vm, nav, store, width) { picking = true } else Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(width)),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.Bottom) {
                Column(Modifier.padding(end = 12.dp)) {
                    Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.clickable { nav.go("/app/home") }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            PathIcon("M19 12H5M11 6l-6 6 6 6", Lv.muted, 14.dp)
                            T("Beranda", 12, Lv.muted)
                        }
                        T("/", 12, Lv.muted)
                        T("Closing Harian", 12, weight = FontWeight.SemiBold)
                    }
                    T("Closing Harian Penjualan", if (sm) 28 else 24, weight = FontWeight.Bold)
                    T(
                        "Rekap penjualan per item berdasarkan metode ${data?.methods?.joinToString(", ") { it.label } ?: "pembayaran"} · ${formatLongDate(state.date)}",
                        13, Lv.muted, modifier = Modifier.padding(top = 4.dp),
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    T(
                        displayDate(state.date), 13,
                        modifier = Modifier.softShadow(CircleShape).clip(CircleShape).background(Lv.surface).clickable(role = Role.Button) { picking = true }
                            .semantics { contentDescription = "Tanggal closing" }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    if (vm.canToggleOutlet && store != null) {
                        Pill(
                            if (outletClosed) "Buka Outlet" else "Tutup Outlet",
                            if (outletClosed) "M8 11V7a4 4 0 0 1 7.5-2M6 11h12v10H6z" else "M6 11h12v10H6zM8 11V7a4 4 0 0 1 8 0v4",
                            dark = outletClosed, enabled = !state.outletPending,
                        ) { if (outletClosed) vm.setOutletOpen(true) else vm.setConfirmClose(true) }
                    }
                    Pill("Cetak Rekap", "M7 9V3h10v6M7 17H4v-7h16v7h-3M7 14h10v7H7z", onClick = vm::openPrint)
                    if (vm.canSave) {
                        val counted = vm.drawer(data, state).counted
                        Pill(if (state.saving) "Menyimpan..." else "Simpan Closing Harian", "M6 11h12v10H6zM8 11V7a4 4 0 0 1 8 0v4", dark = true, enabled = counted != null && !state.saving, onClick = vm::save)
                    }
                }
            }

            if (outletClosed) {
                T(
                    "Outlet sedang tutup: pemesanan dari kasir, QR meja, dan website dihentikan.", 13, Lv.out, FontWeight.SemiBold,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFBE4E4)).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            if (closingState.isLoading) LoadingState("Memuat closing harian...")
            closingState.error?.let { ErrorState(description = it, onRetry = vm.closing::refresh) }

            if (data != null) {
                SummaryCards(data, state.date == today, if (lg) 5 else if (sm) 2 else 1)
                ItemSales(vm, data, state.category, sm)
                Drawer(vm, data, sm, lg)
            }

            if (vm.canViewPeriod) {
                Column {
                    Pill(if (state.showPeriod) "Sembunyikan laporan periode" else "Laporan periode (HPP, kanal, waste, stok)", null, onClick = vm::togglePeriod)
                    if (state.showPeriod) Box(Modifier.padding(top = 16.dp)) { PeriodReports(vm, sm, lg) }
                }
            }
        }
    }

    if (picking) DatePickerPopup(state.date, today, vm::setDate) { picking = false }

    if (state.confirmClose) {
        PosModal(
            { vm.setConfirmClose(false) }, title = "Tutup outlet?",
            description = "Semua pemesanan (kasir, QR meja, website) dihentikan sampai outlet dibuka lagi. Pesanan yang sudah ada tetap bisa diproses dan dibayar.",
            maxWidth = 384.dp,
            footer = {
                PosButton("Batal", { vm.setConfirmClose(false) }, Modifier.weight(1f), variant = ButtonVariant.GHOST)
                PosButton("Tutup Outlet", { vm.setOutletOpen(false) }, Modifier.weight(1f), variant = ButtonVariant.DARK, enabled = !state.outletPending)
            },
        ) {}
    }

    val printedAt = state.printedAt
    if (data != null && printedAt != null) {
        val printer = rememberPrintService()
        val printing = printer.state.collectAsState().value.printing
        val drawer = vm.drawer(data, state)
        val job = ClosingPrint(data, store, staff.name.ifEmpty { "-" }, drawer.opening, drawer.counted, printedAt)
        PosModal(
            vm::closePrint, title = "Cetak Rekap", description = "Laporan tutup kasir format struk thermal.",
            footer = {
                PosButton("Tutup", vm::closePrint, Modifier.weight(1f), variant = ButtonVariant.GHOST)
                PosButton(if (printing) "Mencetak..." else "Cetak", { printer.print(escPos(closingLines(job))) }, Modifier.weight(1f), variant = ButtonVariant.DARK, enabled = !printing)
            },
        ) {
            PrinterRow(printer)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { ClosingReceipt(job) } }
    }
}

@Composable
private fun SummaryCards(data: DailyClosing, isToday: Boolean, columns: Int) {
    val cards: List<@Composable (Modifier) -> Unit> = listOf<@Composable (Modifier) -> Unit>({ m ->
        Column(m.clip(RoundedCornerShape(22.dp)).background(Lv.action).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                T("Total Penjualan", 14, Color.White, FontWeight.SemiBold)
                T("${data.transactions} transaksi", 11, Lv.ink, FontWeight.SemiBold, Modifier.clip(CircleShape).background(Mint).padding(horizontal = 12.dp, vertical = 4.dp))
            }
            T(formatIDR(data.totalAmount), 26, Color.White, FontWeight.Bold, Modifier.padding(top = 16.dp))
            T("${jsNumberString(data.items)} item terjual ${if (isToday) "hari ini" else ""}", 12, Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
        }
    }) + data.methods.map { item ->
        { m: Modifier ->
            val shape = RoundedCornerShape(22.dp)
            Column(m.softShadow(shape).clip(shape).background(Lv.surface).padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        METHOD_ICON[item.method]?.let { PathIcon(it, Lv.ink) }
                        T(item.label, 14, weight = FontWeight.SemiBold)
                    }
                    T("${jsNumberString(methodSharePercent(item.amount, data.totalAmount))}%", 12, Lv.muted)
                }
                T(formatIDR(item.amount), 22, weight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
                T("${jsNumberString(item.items)} item · ${item.transactions} transaksi", 12, Lv.muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun GridRow(modifier: Modifier = Modifier, vararg cells: @Composable RowScope.(Modifier) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { index, cell -> cell(Modifier.weight(GRID_WEIGHTS[index])) }
    }
}

internal fun Modifier.bottomLine() = drawBehind { drawLine(Lv.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }

@Composable
private fun ItemSales(vm: ReportsViewModel, data: DailyClosing, category: String, sm: Boolean) {
    val categories = data.rows.map { it.category }.distinct()
    val entries = closingEntries(data, category)
    val totalQty = entries.fold(0.0) { sum, entry -> sum + entry.quantity }
    val totalAmount = closingTotalAmount(entries.map { it.amount }, data.adjustment, category == "ALL")
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(Lv.surface).padding(if (sm) 24.dp else 16.dp)) {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.padding(end = 12.dp)) {
                T("Penjualan per Item", 17, weight = FontWeight.SemiBold)
                T("Daftar item terjual lengkap dengan total kuantitas dan metode pembayaran", 12, Lv.muted)
            }
            Row(Modifier.clip(CircleShape).background(Lv.canvas).horizontalScroll(rememberScrollState()).padding(4.dp)) {
                (listOf("ALL") + categories).forEach { key ->
                    val active = category == key
                    T(
                        if (key == "ALL") "Semua" else key, 12, if (active) Color.White else Lv.ink, FontWeight.SemiBold,
                        Modifier.clip(CircleShape).background(if (active) Lv.action else Color.Transparent).clickable(role = Role.Button) { vm.setCategory(key) }
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        BoxWithConstraints(Modifier.padding(top = 20.dp).fillMaxWidth()) {
            val tableWidth = max(maxWidth, 680.dp)
            Column(Modifier.horizontalScroll(rememberScrollState()).width(tableWidth)) {
                GridRow(
                    Modifier.bottomLine().padding(bottom = 12.dp),
                    { T("Menu / Produk", 12, Lv.muted, FontWeight.SemiBold, it) },
                    { T("Kategori", 12, Lv.muted, FontWeight.SemiBold, it) },
                    { T("Total Qty", 12, Lv.muted, FontWeight.SemiBold, it, align = TextAlign.End) },
                    { T("Pembayaran", 12, Lv.muted, FontWeight.SemiBold, it) },
                    { T("Subtotal", 12, Lv.muted, FontWeight.SemiBold, it, align = TextAlign.End) },
                )
                if (entries.isEmpty()) {
                    T("Belum ada penjualan lunas pada tanggal ini.", 13, Lv.muted, modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), align = TextAlign.Center)
                }
                entries.forEach { entry ->
                    GridRow(
                        Modifier.bottomLine().padding(vertical = 12.dp),
                        { m ->
                            Row(m, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (entry.imageUrl.isNotEmpty()) {
                                    AsyncImage(entry.imageUrl, null, Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                                } else {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(Lv.canvas), contentAlignment = Alignment.Center) {
                                        T(entry.name.take(1), 14, Lv.muted, FontWeight.SemiBold)
                                    }
                                }
                                Column {
                                    T(entry.name, 14, weight = FontWeight.Medium, maxLines = 1)
                                    Mono(formatIDR(entry.unitPrice), 12, Lv.muted)
                                }
                            }
                        },
                        { T(entry.category, 12, Lv.muted, modifier = it, maxLines = 1) },
                        { Mono(jsNumberString(entry.quantity), 13, modifier = it, align = TextAlign.End) },
                        { m ->
                            Box(m) {
                                Row(
                                    Modifier.clip(CircleShape).background(if (entry.method == "CASH") Mint else Lv.canvas).padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    METHOD_ICON[entry.method]?.let { PathIcon(it, Lv.ink, 14.dp) }
                                    T(entry.label, 11, weight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        },
                        { Mono(formatIDR(entry.amount), 14, modifier = it, align = TextAlign.End) },
                    )
                }
                if (category == "ALL" && data.adjustment != 0.0) {
                    GridRow(
                        Modifier.bottomLine().padding(vertical = 12.dp),
                        { T("Diskon & penyesuaian pesanan", 13, Lv.muted, modifier = it) },
                        { Spacer(it) }, { Spacer(it) }, { Spacer(it) },
                        { Mono(formatIDR(data.adjustment), 13, Lv.muted, it, TextAlign.End) },
                    )
                }
                GridRow(
                    Modifier.padding(top = 4.dp).clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)).background(Lv.canvas).padding(horizontal = 8.dp, vertical = 16.dp),
                    { T("Total Closing", 16, weight = FontWeight.SemiBold, modifier = it) },
                    { Spacer(it) },
                    { Mono("${jsNumberString(totalQty)} pcs", 13, modifier = it, align = TextAlign.End) },
                    { T("${entries.size} entri", 12, Lv.muted, modifier = it) },
                    { T(formatIDR(totalAmount), 20, weight = FontWeight.Bold, modifier = it, align = TextAlign.End, maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun MoneyInput(label: String, value: String, placeholder: String, onChange: (String) -> Unit) {
    Column {
        T(label, 12, Lv.muted)
        Box(Modifier.padding(top = 4.dp).width(160.dp).clip(RoundedCornerShape(8.dp)).background(Lv.canvas).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (value.isEmpty()) Mono(placeholder, 15, Lv.faint)
            BasicTextField(
                value, onChange, singleLine = true, cursorBrush = SolidColor(Lv.action),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(color = Lv.ink, fontSize = fs(15), fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Drawer(vm: ReportsViewModel, data: DailyClosing, sm: Boolean, lg: Boolean) {
    val state by vm.state.collectAsState()
    val drawer = vm.drawer(data, state)
    val cashSales = data.methods.firstOrNull { it.method == "CASH" }?.amount ?: 0.0
    val shape = RoundedCornerShape(24.dp)
    val columns = if (lg) 4 else if (sm) 2 else 1
    val cells: List<@Composable () -> Unit> = listOf(
        { MoneyInput("Modal awal laci", state.opening, "0", vm::setOpening) },
        {
            Column {
                T("Penjualan tunai masuk", 12, Lv.muted)
                Mono(formatIDR(cashSales), 15, modifier = Modifier.padding(top = 8.dp))
            }
        },
        {
            Column {
                T("Tunai diharapkan di laci", 12, Lv.muted)
                T(formatIDR(drawer.expected), 20, weight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            }
        },
        {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                MoneyInput("Hitung tunai aktual", state.counted, jsNumberString(drawer.expected), vm::setCounted)
                drawer.difference?.let { difference ->
                    T(
                        cashDifferenceLabel(difference), 12, weight = FontWeight.SemiBold, maxLines = 1,
                        modifier = Modifier.padding(bottom = 4.dp).clip(CircleShape)
                            .background(if (difference == 0.0) Mint else if (difference > 0) Color(0xFFFDF0C4) else Color(0xFFFBD9D6))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        },
    )
    Column(Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(Lv.surface).padding(if (sm) 24.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                row.forEachIndexed { index, cell ->
                    // Kolom terakhir lg selebar isinya (grid-cols-[1fr_1fr_1fr_auto]).
                    Box(if (lg && index == 3) Modifier else Modifier.weight(1f)) { cell() }
                }
            }
        }
    }
}

private val ReceiptRule = Color(0xFF888888)

@Composable
private fun DashedLine(thickness: Dp = 1.dp, vertical: Dp = 8.dp) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = vertical).height(thickness).drawBehind {
            drawLine(ReceiptRule, Offset(0f, 0f), Offset(size.width, 0f), thickness.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
        },
    )
}

@Composable
private fun ReceiptText(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(text, modifier, Color.Black, fontSize = fs(10), fontFamily = FontFamily.Monospace, textAlign = align, lineHeight = fs(10) * 1.375f)
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReceiptText(label, Modifier.weight(1f))
        ReceiptText(value, align = TextAlign.End)
    }
}

/** closing-receipt.tsx: "Laporan Tutup Kasir" format kertas thermal. */
@Composable
fun ClosingReceipt(job: ClosingPrint) {
    val data = job.data
    val cash = data.methods.firstOrNull { it.method == "CASH" }?.amount ?: 0.0
    val expected = job.opening + cash
    val opened = data.firstOrderAt?.let { formatStamp(it) } ?: "-"
    val header = @Composable { title: String ->
        ReceiptText("LAPORAN TUTUP KASIR\n$title", Modifier.fillMaxWidth(), TextAlign.Center)
        Column(Modifier.padding(top = 8.dp)) {
            listOf("Kasir" to job.cashier, "Waktu Buka" to opened, "Waktu Tutup" to formatStamp(job.printedAt)).forEach { (label, value) ->
                // grid-cols-[11ch_2ch_1fr]
                ReceiptText(label.padEnd(11) + ": " + value)
            }
        }
    }
    Column(
        Modifier.widthIn(max = 280.dp).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color.White)
            .drawBehind {
                drawRoundRect(Color(0xFFBBBBBB), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
            }
            .padding(12.dp),
    ) {
        job.store?.let { store ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                listOf(store.name, store.address, store.city, store.phone).filter { it.isNotEmpty() }.forEach { ReceiptText(it, align = TextAlign.Center) }
            }
        }
        DashedLine()
        header("TRANSAKSI PENJUALAN")
        DashedLine()
        ReceiptLine("Modal Awal", receiptNumber(job.opening))
        DashedLine()
        data.methods.forEach { ReceiptLine(it.label, receiptNumber(it.amount)) }
        ReceiptLine("Total Penerimaan", receiptNumber(data.totalAmount))
        DashedLine()
        ReceiptLine("Saldo Akhir", receiptNumber(job.opening + data.totalAmount))
        DashedLine()
        ReceiptLine("Transaksi Selesai", "${data.transactions}")
        ReceiptLine("Transaksi Belum Terbayar", "${data.unpaidCount}")
        DashedLine()
        ReceiptLine("Total Tunai Sistem", receiptNumber(expected))
        ReceiptLine("Total Tunai Aktual", job.counted?.let(::receiptNumber) ?: "-")
        ReceiptLine("Selisih", receiptDifference(job.counted, expected))
        DashedLine(thickness = 2.dp, vertical = 16.dp)
        header("PENJUALAN MENU")
        DashedLine()
        ReceiptText("Produk Terjual", Modifier.padding(bottom = 4.dp))
        val groups = receiptGroups(data.rows)
        if (groups.isEmpty()) ReceiptText("-")
        groups.forEach { group ->
            Column(Modifier.padding(top = 8.dp)) {
                ReceiptLine("[${group.category.uppercase()}]", jsNumberString(group.quantity))
                group.rows.forEach { ReceiptLine(it.name, jsNumberString(it.quantity)) }
            }
        }
        DashedLine()
        ReceiptLine("Total Item", jsNumberString(data.items))
    }
}

/** period-reports.tsx */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeriodReports(vm: ReportsViewModel, sm: Boolean, lg: Boolean) {
    val state by vm.state.collectAsState()
    val entitlements by vm.entitlements.state.collectAsState()
    val inventory = entitlements.data?.features?.get("inv") == true
    val summaryState by vm.summary.state.collectAsState()
    val salesState by vm.sales.state.collectAsState()
    val topState by vm.top.state.collectAsState()
    val inventoryStates = if (inventory) {
        Triple(vm.waste.state.collectAsState().value, vm.usage.state.collectAsState().value, vm.reconciliation.state.collectAsState().value)
    } else {
        null
    }
    var picking by remember { mutableStateOf<String?>(null) }
    val all = listOfNotNull(summaryState, salesState, topState) + listOfNotNull(inventoryStates?.first, inventoryStates?.second, inventoryStates?.third)
    val loading = all.any { it.isLoading }
    val error = all.firstNotNullOfOrNull { it.error }
    val summary = summaryState.data

    Column {
        PageHeader("Laporan", "Penjualan, HPP, produk terlaris, waste, dan rekonsiliasi stok.") {
            PosButton("Muat ulang", vm::refreshPeriod, size = ButtonSize.SM)
        }
        FlowRow(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
            listOf("from" to "Dari", "to" to "Sampai").forEach { (key, label) ->
                val value = if (key == "from") state.from else state.to
                Column {
                    T(label, 10, Lv.muted, modifier = Modifier.padding(bottom = 4.dp))
                    Box(
                        Modifier.height(38.dp).widthIn(min = 128.dp).clip(RoundedCornerShape(12.dp)).background(Lv.surface).border(1.dp, Lv.line, RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { picking = key }.semantics { contentDescription = label }.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) { T(if (value.isEmpty()) "dd/mm/yyyy" else displayDate(value), 11, if (value.isEmpty()) Lv.faint else Lv.ink) }
                }
            }
            SelectField(
                state.channel, { vm.setPeriod(channel = it) },
                listOf("" to "Semua kanal") + Domain.ORDER_CHANNELS.map { it to (Domain.ORDER_CHANNEL_LABELS[it] ?: it) },
                Modifier.width(160.dp), label = "Filter kanal",
            )
            PosButton("Reset", { vm.setPeriod("", "", "") }, size = ButtonSize.SM, variant = ButtonVariant.GHOST)
        }

        if (loading) LoadingState("Memuat laporan...")
        error?.let { ErrorState(description = it, onRetry = vm::refreshPeriod) }

        if (!loading && error == null && summary != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val kpis = listOf(
                    "Pesanan" to "${summary.orderCount}",
                    "Penjualan terkonfirmasi" to formatIDR(summary.revenue),
                    "HPP bahan" to formatIDR(summary.hpp),
                    "Laba kotor" to formatIDR(summary.grossProfit),
                )
                val kpiColumns = if (lg) 4 else if (sm) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    kpis.chunked(kpiColumns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (label, value) -> Kpi(label, value, Modifier.weight(1f)) } }
                    }
                }
                val sections = buildList<@Composable (Modifier) -> Unit> {
                    add { m ->
                        SectionCard(m, title = "Penjualan per kanal") {
                            ReportTable(
                                listOf("Kanal" to false, "Pesanan" to true, "Total" to true, "Lunas" to true),
                                salesState.data.orEmpty().map { listOf(Cell(it.channelLabel), Cell("${it.orderCount}"), Cell(formatIDR(it.total)), Cell(formatIDR(it.paidTotal))) },
                            )
                        }
                    }
                    add { m ->
                        SectionCard(m, title = "Produk terlaris") {
                            val rows = topState.data.orEmpty()
                            if (rows.isEmpty()) EmptyState("Belum ada data")
                            else ReportTable(listOf("Produk" to false, "Terjual" to true), rows.map { listOf(Cell(it.name), Cell(jsNumberString(it.quantity))) })
                        }
                    }
                    if (inventoryStates != null) {
                        add { m ->
                            SectionCard(m, title = "Pemakaian bahan") {
                                val rows = inventoryStates.second.data.orEmpty()
                                if (rows.isEmpty()) EmptyState("Belum ada data")
                                else ReportTable(listOf("Bahan" to false, "Terpakai" to true), rows.map { listOf(Cell(it.ingredientName), Cell("${jsNumberString(it.used)} ${it.baseUnit}")) })
                            }
                        }
                        add { m ->
                            SectionCard(m, title = "Waste dan penyesuaian") {
                                val rows = inventoryStates.first.data.orEmpty()
                                if (rows.isEmpty()) EmptyState("Belum ada data")
                                else ReportTable(
                                    listOf("Bahan" to false, "Jenis" to false, "Jumlah" to true, "Alasan" to false),
                                    rows.map {
                                        listOf(Cell(it.ingredientName), Cell(it.typeLabel), Cell("${if (it.quantity > 0) "+" else ""}${jsNumberString(it.quantity)} ${it.baseUnit}"), Cell(it.reason))
                                    },
                                )
                            }
                        }
                    }
                }
                val sectionColumns = if (lg) 2 else 1
                sections.chunked(sectionColumns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { it(Modifier.weight(1f)) }
                        repeat(sectionColumns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (inventoryStates != null) {
                    SectionCard(title = "Rekonsiliasi stok", description = "Saldo awal + mutasi fisik") {
                        ReportTable(
                            listOf("Bahan" to false, "Hitungan buku" to true, "Stok fisik" to true, "Status" to false),
                            inventoryStates.third.data.orEmpty().map {
                                listOf(
                                    Cell(it.ingredientName), Cell("${jsNumberString(it.book)} ${it.baseUnit}"), Cell("${jsNumberString(it.physical)} ${it.baseUnit}"),
                                    Cell(if (it.status == "OK") "Sesuai" else "Selisih", badge = if (it.status == "OK") BadgeTone.OK else BadgeTone.OUT),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    picking?.let { key ->
        DatePickerPopup(if (key == "from") state.from else state.to, null, { if (key == "from") vm.setPeriod(from = it) else vm.setPeriod(to = it) }) { picking = null }
    }
}

@Composable
internal fun Kpi(label: String, value: String, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.softShadow(shape).clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape).padding(horizontal = 14.dp, vertical = 12.dp)) {
        T(label, 10, Lv.muted)
        T(value, 20, weight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp), lineHeight = 1.25f)
    }
}

internal data class Cell(val text: String, val badge: BadgeTone? = null)

/** Table/Th/Td @pos/ui: teks 11, judul kolom 10 tebal abu-abu, garis bawah tiap baris. Layar sempit: geser ke samping (overflow-x-auto web). */
@Composable
internal fun ReportTable(headers: List<Pair<String, Boolean>>, rows: List<List<Cell>>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fixed = headers.indices.map { if (it == 0) 130.dp else 96.dp }
        val scroll = maxWidth < fixed.reduce { a, b -> a + b }
        val cellModifier: RowScope.(Int) -> Modifier = { index ->
            (if (scroll) Modifier.width(fixed[index]) else Modifier.weight(if (index == 0) 1.2f else 1f)).padding(horizontal = 6.dp, vertical = 8.dp)
        }
        Column(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth()) {
            Row(Modifier.bottomLine()) {
                headers.forEachIndexed { index, (label, right) ->
                    T(label, 10, Lv.muted, FontWeight.SemiBold, cellModifier(index), align = if (right) TextAlign.End else TextAlign.Start, maxLines = 1)
                }
            }
            rows.forEach { cells ->
                Row(Modifier.bottomLine(), verticalAlignment = Alignment.CenterVertically) {
                    cells.forEachIndexed { index, cell ->
                        Box(cellModifier(index), contentAlignment = if (headers[index].second) Alignment.CenterEnd else Alignment.CenterStart) {
                            // Angka (kolom kanan) satu baris agar "Rp168.000" tidak terbelah.
                            if (cell.badge != null) Badge(cell.text, cell.badge) else T(cell.text, 11, maxLines = if (headers[index].second) 1 else Int.MAX_VALUE)
                        }
                    }
                }
            }
        }
    }
}
