package com.ubykasir.pos.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.format.formatLongDate
import com.ubykasir.pos.core.money.cashDifferenceLabel
import com.ubykasir.pos.core.money.closingTotalAmount
import com.ubykasir.pos.core.money.formatCompactIDR
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.methodSharePercent
import com.ubykasir.pos.data.DailyClosing
import com.ubykasir.pos.data.StoreDto
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PathIcon
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.theme.Lv

private const val LOCK = "M6 11h12v10H6zM8 11V7a4 4 0 0 1 8 0v4"
private const val UNLOCK = "M8 11V7a4 4 0 0 1 7.5-2M6 11h12v10H6z"
private const val PRINT = "M7 9V3h10v6M7 17H4v-7h16v7h-3M7 14h10v7H7z"
private val Gray = Color(0xFFE6E4EC)

private fun Modifier.topLine() = drawBehind { drawLine(Lv.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
private fun Modifier.card(radius: Dp = 24.dp) = clip(RoundedCornerShape(radius)).background(Lv.surface).border(1.dp, Lv.line, RoundedCornerShape(radius))

/** "QRIS, Tunai & Transfer". */
private fun joinLabels(labels: List<String>) = if (labels.size < 2) labels.joinToString() else labels.dropLast(1).joinToString(", ") + " & " + labels.last()

@Composable
private fun CircleIcon(path: String, label: String, filled: Boolean, tint: Color = Lv.action, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).then(if (filled) Modifier.background(Lv.accent) else Modifier.background(Lv.surface).border(1.dp, Lv.line, CircleShape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { PathIcon(path, tint, 18.dp) }
}

@Composable
private fun InlineMoney(label: String, value: String, placeholder: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        if (value.isEmpty()) Mono(placeholder, 13, Lv.faint)
        BasicTextField(
            value, onChange, singleLine = true, cursorBrush = SolidColor(Lv.action),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(color = Lv.ink, fontSize = com.ubykasir.pos.ui.theme.fs(13), fontFamily = FontFamily.Monospace, textAlign = TextAlign.End),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/** Tata letak ponsel Closing Harian (desain "Html → Body.png"); data dan aksi sama dengan versi lebar. */
@Composable
internal fun PhoneReports(vm: ReportsViewModel, nav: ShellNav, store: StoreDto?, width: Dp, onPickDate: () -> Unit) {
    val state by vm.state.collectAsState()
    val closingState by vm.closing.state.collectAsState()
    val data = closingState.data
    val outletClosed = store?.settings?.outletClosed == true
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(Lv.surface).bottomLine().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIcon("M19 12H5M11 6l-6 6 6 6", "Kembali ke Beranda", filled = true) { nav.go("/app/home") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                T("Closing Harian", 18, weight = FontWeight.Bold, maxLines = 1)
                T(
                    listOfNotNull(formatLongDate(state.date), store?.name?.ifEmpty { null }).joinToString(" · "), 12, Lv.muted, maxLines = 2,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onPickDate).semantics { contentDescription = "Tanggal closing" },
                )
            }
            if (vm.canToggleOutlet && store != null) {
                CircleIcon(
                    if (outletClosed) UNLOCK else LOCK, if (outletClosed) "Buka Outlet" else "Tutup Outlet", filled = false,
                    tint = if (outletClosed) Lv.ok else Lv.out, enabled = !state.outletPending,
                ) { if (outletClosed) vm.setOutletOpen(true) else vm.setConfirmClose(true) }
            }
            CircleIcon(PRINT, "Cetak Rekap", filled = false, onClick = vm::openPrint)
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(mainPadding(width)), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (outletClosed) {
                T(
                    "Outlet sedang tutup: pemesanan dari kasir, QR meja, dan website dihentikan.", 13, Lv.out, FontWeight.SemiBold,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lv.outBg).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            if (closingState.isLoading) LoadingState("Memuat closing harian...")
            closingState.error?.let { ErrorState(description = it, onRetry = vm.closing::refresh) }
            if (data != null) {
                TotalCard(data)
                MethodCards(data)
                ItemList(vm, data, state.category)
                Reconciliation(vm, data, state)
            }
            if (vm.canViewPeriod) {
                Column {
                    Pill(if (state.showPeriod) "Sembunyikan laporan periode" else "Laporan periode (HPP, kanal, waste, stok)", null, onClick = vm::togglePeriod)
                    if (state.showPeriod) Box(Modifier.padding(top = 16.dp)) { PeriodReports(vm, sm = false, lg = false) }
                }
            }
        }

        if (vm.canSave) {
            Box(Modifier.fillMaxWidth().background(Lv.surface).topLine().padding(horizontal = 16.dp, vertical = 12.dp)) {
                PosButton(
                    if (state.saving) "Menyimpan..." else "Simpan Closing Harian", vm::save, Modifier.fillMaxWidth(),
                    variant = ButtonVariant.DARK, enabled = vm.drawer(data, state).counted != null && !state.saving, height = 52.dp,
                    leading = { PathIcon(LOCK, Color.White) },
                )
            }
        }
    }
}

@Composable
private fun TotalCard(data: DailyClosing) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Lv.logoGradient).padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T("Total Penjualan", 14, Color.White, FontWeight.SemiBold, Modifier.weight(1f))
            T("${data.transactions} transaksi", 12, Lv.actionText, FontWeight.SemiBold, Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 12.dp, vertical = 4.dp))
        }
        T(formatIDR(data.totalAmount), 36, Color.White, FontWeight.Bold, Modifier.padding(top = 12.dp), maxLines = 1)
        val methods = joinLabels(data.methods.filter { it.amount != 0.0 }.map { it.label })
        T("${jsNumberString(data.items)} item terjual${if (methods.isEmpty()) "" else " · $methods"}", 12, Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun MethodCards(data: DailyClosing) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        data.methods.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Column(Modifier.weight(1f).card(18.dp).padding(horizontal = 10.dp, vertical = 10.dp)) {
                        // Persen di baris nominal agar label panjang (mis. "Komplimen") tidak terbelah.
                        T(item.label, 12, Lv.action, FontWeight.SemiBold, maxLines = 1)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Mono(formatCompactIDR(item.amount), 14, modifier = Modifier.weight(1f))
                            T("${jsNumberString(methodSharePercent(item.amount, data.totalAmount))}%", 11, Lv.muted)
                        }
                        T("${jsNumberString(item.items)} item", 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MethodBadge(method: String, label: String) {
    val (bg, fg) = when (method) {
        "QRIS" -> Lv.planBg to Lv.actionText
        "CASH" -> Mint to Lv.ok
        else -> Gray to Lv.ink
    }
    T(label, 11, fg, FontWeight.SemiBold, Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 2.dp), maxLines = 1)
}

@Composable
private fun ItemList(vm: ReportsViewModel, data: DailyClosing, category: String) {
    val entries = closingEntries(data, category)
    val totalQty = entries.fold(0.0) { sum, entry -> sum + entry.quantity }
    val totalAmount = closingTotalAmount(entries.map { it.amount }, data.adjustment, category == "ALL")
    Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Penjualan per Item", 17, weight = FontWeight.Bold)
        T("Total kuantitas dan metode pembayaran per menu", 12, Lv.muted)
        Row(Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(CircleShape).background(Lv.navBg).horizontalScroll(rememberScrollState()).padding(4.dp)) {
            (listOf("ALL") + data.rows.map { it.category }.distinct()).forEach { key ->
                val active = category == key
                T(
                    if (key == "ALL") "Semua" else key, 12, if (active) Color.White else Lv.ink, FontWeight.SemiBold,
                    Modifier.clip(CircleShape).background(if (active) Lv.action else Color.Transparent).clickable(role = Role.Button) { vm.setCategory(key) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    maxLines = 1,
                )
            }
        }
        if (entries.isEmpty()) {
            T("Belum ada penjualan lunas pada tanggal ini.", 13, Lv.muted, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), align = TextAlign.Center)
        }
        entries.forEach { entry ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lv.soft).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val thumb = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                if (entry.imageUrl.isNotEmpty()) {
                    AsyncImage(entry.imageUrl, null, thumb, contentScale = ContentScale.Crop)
                } else {
                    Box(thumb.background(Lv.accent), contentAlignment = Alignment.Center) { T(entry.name.take(1), 14, Lv.muted, FontWeight.SemiBold) }
                }
                Column(Modifier.weight(1f)) {
                    T(entry.name, 14, weight = FontWeight.SemiBold, maxLines = 1)
                    T("${entry.category} · ${jsNumberString(entry.quantity)} pcs", 12, Lv.muted, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MethodBadge(entry.method, entry.label)
                    Mono(formatIDR(entry.amount), 12, Lv.action)
                }
            }
        }
        if (category == "ALL" && data.adjustment != 0.0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Diskon & penyesuaian pesanan", 12, Lv.muted, modifier = Modifier.weight(1f))
                Mono(formatIDR(data.adjustment), 12, Lv.muted)
            }
        }
        Row(
            Modifier.padding(top = 4.dp).fillMaxWidth().clip(CircleShape).background(Lv.planBg).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            T("Total (${jsNumberString(totalQty)} pcs)", 14, Lv.muted, FontWeight.SemiBold, Modifier.weight(1f))
            T(formatIDR(totalAmount), 17, Lv.actionText, FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun Reconciliation(vm: ReportsViewModel, data: DailyClosing, state: ReportsState) {
    val drawer = vm.drawer(data, state)
    val cashSales = data.methods.firstOrNull { it.method == "CASH" }?.amount ?: 0.0
    Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("Rekonsiliasi Kas Tunai", 17, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
            drawer.difference?.let { difference ->
                T(
                    cashDifferenceLabel(difference), 12, weight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (difference == 0.0) Mint else if (difference > 0) Color(0xFFFDF0C4) else Color(0xFFFBD9D6))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lv.soft).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Modal awal laci", 13, Lv.muted, modifier = Modifier.weight(1f))
                InlineMoney("Modal awal laci", state.opening, "0", vm::setOpening, Modifier.width(110.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Penjualan tunai masuk", 13, Lv.muted, modifier = Modifier.weight(1f))
                Mono(formatIDR(cashSales), 13)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Tunai diharapkan", 14, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Mono(formatIDR(drawer.expected), 14, Lv.action)
            }
        }
        Row(Modifier.fillMaxWidth().card(8.dp).padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Tunai aktual", 14, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            InlineMoney("Hitung tunai aktual", state.counted, jsNumberString(drawer.expected), vm::setCounted, Modifier.width(140.dp))
        }
    }
}
