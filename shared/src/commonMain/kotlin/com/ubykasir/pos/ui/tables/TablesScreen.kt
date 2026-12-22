package com.ubykasir.pos.ui.tables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.TableDto
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.ModalActions
import com.ubykasir.pos.ui.components.PathIcon
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.shell.LocalStoreSlug
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.shell.webUrl
import com.ubykasir.pos.ui.theme.Lv

private const val QR_ICON = "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2h-2zM18 18h2v2h-2zM14 18h2M18 14h2"
private const val EYE_OFF = "M3 3l18 18M10.6 6.1A9.8 9.8 0 0 1 12 6c5 0 9 6 9 6a16 16 0 0 1-2.6 3.2M6.6 6.6C4.4 8.1 3 12 3 12s4 6 9 6a8.7 8.7 0 0 0 4.4-1.2M9.9 9.9a3 3 0 0 0 4.2 4.2"
private const val EYE = "M3 12s4-6 9-6 9 6 9 6-4 6-9 6-9-6-9-6zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z"
private val AttentionBg = Color(0xFFFDF1CF)
private val AttentionFg = Color(0xFF8A5A00)

private fun pillColors(kind: PillKind) = when (kind) {
    PillKind.INACTIVE -> Color(0xFFFBE4E4) to Lv.out
    PillKind.ATTENTION -> AttentionBg to AttentionFg
    PillKind.BUSY -> Color(0xFFE3F3EA) to Lv.ok
    PillKind.EMPTY -> Lv.soft to Lv.muted
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TablesScreen(vm: TablesViewModel, nav: ShellNav) {
    val state by vm.state.collectAsState()
    val tablesState by vm.tables.state.collectAsState()
    val tables = tablesState.data.orEmpty()
    val counts = tableCounts(tables)
    val visible = vm.visibleTables()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 1180.dp -> 4
            maxWidth >= 1024.dp -> 3
            maxWidth >= 640.dp -> 2
            else -> 1
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth)), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.padding(end = 12.dp)) {
                    T("Meja & QR", 26, weight = FontWeight.Bold)
                    T("Pantau status meja, pesanan aktif, dan kelola kode QR tiap meja.", 13, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosButton("Cetak Semua QR", { vm.openSheet(true) }, textColor = Color(0xFF4A3FA8), leading = { PathIcon("M7 8V3h10v5M6 17H4v-7h16v7h-2M7 14h10v7H7z", Color(0xFF4A3FA8)) })
                    PosButton("+ Tambah Meja", { vm.openAdd(true) }, variant = ButtonVariant.DARK)
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.semantics { contentDescription = "Filter area" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("" to "Semua") + TABLE_AREAS).forEach { (value, label) ->
                        val active = state.areaFilter == value
                        Box(Modifier.clip(CircleShape).background(if (active) Lv.action else Lv.surface).clickable { vm.setAreaFilter(value) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            T(label, 14, if (active) Color.White else Lv.ink, FontWeight.SemiBold)
                        }
                    }
                }
                T("${counts.occupied} terisi · ${counts.empty} kosong · ${counts.inactive} nonaktif", 12, Lv.muted)
            }
            when {
                tablesState.isLoading -> LoadingState("Memuat meja...")
                tablesState.isError -> ErrorState(description = tablesState.error.orEmpty(), onRetry = vm.tables::refresh)
                tables.isEmpty() -> EmptyState("Belum ada meja", "Tambahkan meja pertama.")
            }
            visible.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { TableCard(vm, it, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    TableModals(vm, nav)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TableCard(vm: TablesViewModel, table: TableDto, modifier: Modifier) {
    val busy = isOccupied(table)
    val pill = tablePill(table)
    val (pillBg, pillFg) = pillColors(pill.kind)
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(if (table.isActive) Lv.surface else Color(0xFFEFEFED)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            T(table.name, 17, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(Modifier.clip(CircleShape).background(pillBg).padding(horizontal = 10.dp, vertical = 4.dp)) { T(pill.label, 11, pillFg, FontWeight.SemiBold) }
        }
        T("${table.areaLabel} · ${tableDetail(table)}", 12, Lv.muted, modifier = Modifier.padding(top = 4.dp))
        if (table.requests.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                table.requests.forEach { request ->
                    Box(Modifier.clip(CircleShape).background(AttentionBg).padding(horizontal = 10.dp, vertical = 2.dp)) { T(request.typeLabel, 11, AttentionFg, FontWeight.SemiBold) }
                }
                T("Layani", 12, weight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { vm.serve(table) })
            }
        }
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(Lv.line))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(CircleShape).background(Lv.soft).clickable { vm.openQr(table) }.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                PathIcon(QR_ICON, Lv.ink)
                T("Kelola QR", 14, weight = FontWeight.SemiBold)
            }
            if (busy) {
                PosButton("Pesanan", { vm.openOrders(table) }, variant = ButtonVariant.DARK, height = 40.dp, textSize = 14)
            } else {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Lv.soft).clickable { vm.toggle(table) }
                        .semantics { contentDescription = if (table.isActive) "Nonaktifkan ${table.name}" else "Aktifkan ${table.name}" },
                    contentAlignment = Alignment.Center,
                ) { PathIcon(if (table.isActive) EYE_OFF else EYE, Lv.ink) }
            }
        }
    }
}

@Composable
private fun TableModals(vm: TablesViewModel, nav: ShellNav) {
    val state by vm.state.collectAsState()
    val uri = LocalUriHandler.current
    val store = LocalStoreSlug.current
    if (state.addOpen) PosModal({ vm.openAdd(false) }, "Meja baru", maxWidth = 384.dp, footer = { ModalActions({ vm.openAdd(false) }, vm::add, enabled = vm.canAdd()) }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Nama meja") { TextInput(state.form.name, { vm.setForm(state.form.copy(name = it)) }, "Meja 09") }
            Field("Area") { SelectField(state.form.area, { vm.setForm(state.form.copy(area = it)) }, TABLE_AREAS) }
        }
    }
    state.qrTable?.let { table ->
        val qr by vm.qr.state.collectAsState()
        PosModal({ vm.openQr(null) }, table.name, "Pelanggan memindai kode ini untuk membuka menu meja.", maxWidth = 384.dp, footer = {
            PosButton("Tutup", { vm.openQr(null) }, Modifier.weight(1f), variant = ButtonVariant.GHOST)
            PosButton("Ganti QR", { vm.regenerate(table) }, Modifier.weight(1f), variant = ButtonVariant.DARK, enabled = !state.pending)
        }) {
            when {
                qr.isLoading -> LoadingState("Membuat QR...")
                qr.isError -> ErrorState(description = qr.error)
                else -> qr.data?.let { data ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(220.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Lv.line, RoundedCornerShape(12.dp)).padding(12.dp)) {
                            AsyncImage(data.dataUrl, "QR ${table.name}", Modifier.fillMaxWidth())
                        }
                        T(data.url.orEmpty(), 10, Lv.muted, align = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            table.token?.let { token ->
                                T("Pratinjau menu", 12, weight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { uri.openUri(webUrl(store, "/m/$token")) })
                            }
                            T(if (table.isActive) "Nonaktifkan meja" else "Aktifkan meja", 12, Lv.muted, FontWeight.SemiBold, textDecoration = TextDecoration.Underline,
                                modifier = Modifier.clickable { vm.toggle(table); vm.openQr(null) })
                        }
                    }
                }
            }
        }
    }
    state.ordersTable?.let { table ->
        val orders by vm.tableOrders.state.collectAsState()
        PosModal({ vm.openOrders(null) }, "Pesanan ${table.name}", maxWidth = 672.dp, footer = {
            PosButton("Tutup", { vm.openOrders(null) }, Modifier.weight(1f), variant = ButtonVariant.GHOST)
            if (table.unpaidTotal > 0) PosButton("Lunasi ${formatIDR(table.unpaidTotal)}", { vm.pay(table) }, Modifier.weight(1f), enabled = !state.pending)
            if (table.session != null) PosButton("Tutup sesi", { vm.closeSession(table) }, Modifier.weight(1f), variant = ButtonVariant.DANGER, enabled = !state.pending)
        }) {
            when {
                orders.isLoading -> LoadingState("Memuat pesanan meja...")
                orders.isError -> ErrorState(description = orders.error)
                orders.data!!.isEmpty() -> EmptyState("Belum ada pesanan")
                else -> orders.data!!.forEachIndexed { index, order ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(order.orderNo, 11, weight = FontWeight.Bold)
                            T(order.items.joinToString(", ") { "${it.quantity}× ${it.name}" }, 10, Lv.muted)
                            T("${order.statusLabel} · ${order.paymentStatusLabel} · ${formatIDR(order.total)}", 10, Lv.muted)
                        }
                        // Web membuka modal detail; di aplikasi pesanan dibuka di tab Pesanan.
                        PosButton("Buka", { vm.openOrders(null); nav.openOrder(order.orderNo) }, size = ButtonSize.SM)
                    }
                    if (index < orders.data!!.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
                }
            }
        }
    }
    if (state.sheetOpen) {
        val sheet by vm.sheet.state.collectAsState()
        PosModal({ vm.openSheet(false) }, "Cetak QR meja", "Satu QR per meja aktif. Tempel di meja yang sesuai.", maxWidth = 896.dp, footer = {
            PosButton("Tutup", { vm.openSheet(false) }, Modifier.weight(1f), variant = ButtonVariant.GHOST)
            // Aplikasi tidak punya cetak halaman (window.print); Cetak membuka halaman Meja web di peramban.
            PosButton("Cetak", { uri.openUri(webUrl(store, "/app/tables")) }, Modifier.weight(1f), variant = ButtonVariant.DARK)
        }) {
            when {
                sheet.isLoading -> LoadingState("Menyiapkan QR...")
                sheet.isError -> ErrorState(description = sheet.error)
            }
            BoxWithConstraints {
                val perRow = if (maxWidth >= 600.dp) 3 else 1
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    sheet.data.orEmpty().chunked(perRow).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { item ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).border(1.dp, Lv.line, RoundedCornerShape(12.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    T(item.name, 11, weight = FontWeight.Bold)
                                    item.dataUrl?.let { AsyncImage(it, "QR ${item.name}", Modifier.padding(vertical = 8.dp).size(112.dp)) }
                                    T(item.url ?: "-", 9, Lv.muted, align = TextAlign.Center)
                                }
                            }
                            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}
