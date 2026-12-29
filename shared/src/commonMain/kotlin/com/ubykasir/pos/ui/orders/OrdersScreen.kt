package com.ubykasir.pos.ui.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.OrderSummaryDto
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LineIcon
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.lineIcon
import com.ubykasir.pos.ui.components.liftShadow
import com.ubykasir.pos.ui.components.softShadow
import com.ubykasir.pos.ui.koinViewModel
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import com.ubykasir.pos.ui.shell.mainPadding

// STATUS_SHORT di orders/page.tsx: warna kapsul per nada.
private fun pillColors(tone: String): Pair<Color, Color> = when (tone) {
    "out-soft" -> Lv.outBg to Lv.out
    "low" -> Color(0xFFFDF1CF) to Color(0xFF8A5A00)
    "ok" -> Lv.okBg to Lv.ok
    "out-solid" -> Lv.out to Color.White
    else -> Lv.soft to Lv.muted
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color) {
    Box(Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 2.dp)) { T(text, 11, fg, FontWeight.SemiBold, maxLines = 1) }
}

private val OpenOrderBg = Color(0xFFFDE9D6)
private val OpenOrderFg = Color(0xFF9A5B12)
private val searchIcon = lineIcon("search", "M5 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0", "m20 20-4.5-4.5", strokeWidth = 2f)

@Composable
private fun Mono(text: String, size: Int, color: Color = Lv.ink, weight: FontWeight = FontWeight.Normal, strike: Boolean = false, modifier: Modifier = Modifier) {
    Text(text, modifier, color, fontSize = fs(size), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
        textDecoration = if (strike) TextDecoration.LineThrough else null)
}

/** orders/page.tsx */
@Composable
fun OrdersScreen(staff: StaffDto, vm: OrdersViewModel, nav: ShellNav, openOrderNo: String?, onOpenOrderConsumed: () -> Unit) {
    val state by vm.orders.state.collectAsState()
    val filters by vm.filters.collectAsState()
    val selected by vm.selected.collectAsState()
    val sheetOpen by vm.sheetOpen.collectAsState()
    LaunchedEffect(openOrderNo) {
        if (openOrderNo != null) {
            vm.select(openOrderNo)
            onOpenOrderConsumed()
        }
    }
    val orders = vm.visible(state.data?.data.orEmpty())

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isPhone = maxWidth < 768.dp
        val activeNo = selected ?: if (isPhone) null else orders.firstOrNull()?.orderNo
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth)), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.padding(end = 12.dp)) {
                    T("Pesanan", 26, weight = FontWeight.Bold, letterSpacing = (-0.025).em)
                    T("Pesanan masuk dari kasir, QR meja, dan website dalam satu daftar.", 13, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                }
                PosButton("↻ Muat ulang", vm.orders::refresh, height = 36.dp, textSize = 13)
            }
            val barShape = RoundedCornerShape(16.dp)
            FlowRow(
                Modifier.fillMaxWidth().softShadow(barShape).clip(barShape).background(Lv.surface).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.widthIn(min = 220.dp).weight(1f).height(40.dp).clip(CircleShape).background(Lv.surface).border(1.dp, Lv.line, CircleShape).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineIcon(searchIcon, Lv.ink)
                    Box(Modifier.weight(1f)) {
                        if (filters.search.isEmpty()) T("Cari no. pesanan atau nama...", 14, Lv.muted, maxLines = 1)
                        BasicTextField(
                            filters.search, vm::setSearch, singleLine = true, cursorBrush = SolidColor(Lv.action),
                            textStyle = TextStyle(color = Lv.ink, fontSize = fs(14)), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cari pesanan" },
                        )
                    }
                }
                FilterSelect(filters.channel, vm::setChannel, "Semua kanal", Domain.ORDER_CHANNELS, Domain.ORDER_CHANNEL_LABELS, "Filter kanal")
                FilterSelect(filters.status, vm::setStatus, "Semua status", Domain.ORDER_STATUSES, Domain.ORDER_STATUS_LABELS, "Filter status")
                FilterSelect(filters.payment, vm::setPayment, "Semua pembayaran", Domain.PAYMENT_STATUSES, Domain.PAYMENT_STATUS_LABELS, "Filter pembayaran")
                Box(Modifier.clip(CircleShape).background(Lv.soft).padding(horizontal = 12.dp, vertical = 6.dp)) { Mono("${orders.size} pesanan", 12, Lv.muted) }
            }
            if (state.isLoading) LoadingState("Memuat pesanan...")
            if (state.isError) ErrorState(description = state.error, onRetry = vm.orders::refresh)
            if (!state.isLoading && !state.isError && orders.isEmpty()) {
                EmptyState("Belum ada pesanan", "Pesanan dari kasir, QR meja, dan website muncul di sini.")
            }
            if (orders.isNotEmpty()) {
                val list = @Composable { m: Modifier ->
                    Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        orders.forEach { OrderRow(it, it.orderNo == activeNo) { vm.select(it.orderNo) } }
                    }
                }
                if (!isPhone && activeNo != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                        list(Modifier.weight(1f))
                        val shape = RoundedCornerShape(16.dp)
                        Box(Modifier.weight(1f).widthIn(max = 440.dp).softShadow(shape).clip(shape).background(Lv.surface).padding(20.dp)) {
                            OrderPanel(staff, activeNo, nav)
                        }
                    }
                } else {
                    list(Modifier.fillMaxWidth())
                }
            }
        }
        if (isPhone && selected != null && sheetOpen) {
            PosModal(vm::closeSheet, bottomSheet = true, padding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) {
                OrderPanel(staff, selected!!, nav)
            }
        }
    }
}

@Composable
private fun FilterSelect(value: String, onChange: (String) -> Unit, all: String, values: List<String>, labels: Map<String, String>, label: String) {
    Box(Modifier.clip(CircleShape).background(Lv.soft)) {
        SelectField(value, onChange, listOf("" to all) + values.map { it to (labels[it] ?: it) }, Modifier.widthIn(min = 150.dp).width(IntrinsicSize.Max), height = 40.dp, label = label) // lebar isi, seperti <select> web
    }
}

@Composable
private fun OrderRow(order: OrderSummaryDto, active: Boolean, onClick: () -> Unit) {
    val short = statusPill(order.type, order.paymentStatus, order.status)
    val (shortBg, shortFg) = pillColors(short.tone)
    val cancelled = order.status == "CANCELLED"
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(Lv.surface).border(2.dp, if (active) Lv.action else Lv.line, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Mono("#${order.orderNo}", 14, if (active) Lv.action else Lv.ink, FontWeight.SemiBold)
                Pill(order.channelLabel, Lv.soft, Lv.muted)
                if (isOpenOrder(order.type, order.paymentStatus, order.status)) Pill("Open Order", OpenOrderBg, OpenOrderFg)
                Pill(short.label, shortBg, shortFg)
            }
            Text(
                orderTitle(order.tableName, order.typeLabel, order.customerName, order.channel), Modifier.padding(top = 4.dp),
                if (cancelled) Lv.muted else Lv.ink, fontSize = fs(17), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (cancelled) TextDecoration.LineThrough else null,
            )
            T(
                "Pukul ${timeOf(order.createdAt)} · ${order.lineCount} menu · ${paymentText(order.type, order.paymentStatus, order.status, order.paymentStatusLabel, order.paymentMethod, order.paymentMethodLabel)}",
                12, Lv.muted, maxLines = 2, modifier = Modifier.padding(top = 2.dp),
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mono(formatIDR(order.total), 14, if (cancelled) Lv.muted else Lv.ink, FontWeight.SemiBold, strike = cancelled)
            T("›", 18, Lv.muted, lineHeight = 1f)
        }
    }
}

private val PAY_METHODS = listOf("CASH" to "Tunai", "QRIS" to "QRIS", "CARD" to "Kartu")

@Composable
private fun OrderPanel(staff: StaffDto, orderNo: String, nav: ShellNav) {
    val vm = koinViewModel<OrderDetailViewModel>("order-$orderNo", orderNo)
    val orderState by vm.order.state.collectAsState()
    val pending by vm.pending.collectAsState()
    var choosingMethod by remember(orderNo) { mutableStateOf(false) }
    var showReceipt by remember(orderNo) { mutableStateOf(false) }
    var showMore by remember(orderNo) { mutableStateOf(false) }
    var editingItem by remember(orderNo) { mutableStateOf<OrderItemDto?>(null) }

    if (orderState.isLoading) {
        LoadingState("Memuat pesanan...")
        return
    }
    val order = orderState.data
    if (order == null) {
        ErrorState(description = orderState.error ?: "Terjadi kesalahan. Coba lagi.")
        return
    }
    val open = isOpenOrder(order.type, order.paymentStatus, order.status)
    val short = statusPill(order.type, order.paymentStatus, order.status)
    val (shortBg, shortFg) = pillColors(short.tone)
    val unpaid = order.paymentStatus != "PAID" && order.status != "CANCELLED"
    val editable = itemsEditable(order)

    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Mono("#${order.orderNo} · ${order.channelLabel} · ${timeOf(order.createdAt)}", 12, Lv.muted)
                T(orderTitle(order.tableName, order.typeLabel, order.customerName, order.channel), 20, weight = FontWeight.Bold, letterSpacing = (-0.025).em, modifier = Modifier.padding(top = 4.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (open) Pill("Open Order", OpenOrderBg, OpenOrderFg)
                Pill(short.label, shortBg, shortFg)
            }
        }
        T("Rincian Item", 14, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            order.items.forEach { item ->
                val extra = com.ubykasir.pos.data.modifierLabels(item.modifiers) + listOfNotNull(item.note.takeIf { it.isNotEmpty() })
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape).background(Lv.canvas)
                        .then(if (editable) Modifier.clickable(role = Role.Button) { editingItem = item }.semantics { contentDescription = "Ubah item ${item.name}" } else Modifier)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Mono("${item.quantity}x", 13, modifier = Modifier.width(28.dp))
                    Column(Modifier.weight(1f)) {
                        T(item.name, 14, maxLines = 1)
                        if (extra.isNotEmpty()) T(extra.joinToString(" · "), 11, Lv.muted)
                        T("${itemRound(order, item)} · ${timeOf(item.createdAt)}", 11, Lv.muted, maxLines = 1)
                    }
                    Mono(formatIDR(item.lineTotal), 12, weight = FontWeight.SemiBold)
                }
            }
        }
        if (open) {
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(CircleShape).background(Lv.soft).clickable(role = Role.Button) { nav.addToOrder(order.orderNo) }.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) { T("+  Tambah Pesanan", 14, weight = FontWeight.SemiBold) }
        }
        if (order.note.isNotEmpty()) {
            T("Catatan: ${order.note}", 12, Lv.muted, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(12.dp))
        }
        Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lv.canvas).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                T("Status Pembayaran", 12, Lv.muted)
                T(if (open) "Open Order · Bayar Nanti" else paymentText(order.type, order.paymentStatus, order.status, order.paymentStatusLabel, order.paymentMethod, order.paymentMethodLabel), 12, weight = FontWeight.SemiBold)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            if (order.discountAmount > 0) MoneyLine("Diskon", "- ${formatIDR(order.discountAmount)}")
            if (order.serviceAmount + order.taxAmount > 0) MoneyLine("Layanan & pajak", formatIDR(order.serviceAmount + order.taxAmount))
            if (order.shippingAmount > 0) MoneyLine("Ongkir", formatIDR(order.shippingAmount))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                T("Total", 16, weight = FontWeight.SemiBold)
                T(formatIDR(order.total), 24, Lv.action, FontWeight.Bold)
            }
        }
        if (choosingMethod) {
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(shape).border(1.dp, Lv.line, shape).padding(12.dp)) {
                T("Bayar dengan", 13, weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PAY_METHODS.forEach { (value, label) ->
                        GradientButton(label, Modifier.weight(1f), enabled = !pending) { vm.pay(value) { choosingMethod = false } }
                    }
                }
                Text("Batal", Modifier.fillMaxWidth().padding(top = 8.dp).clickable { choosingMethod = false }.padding(vertical = 4.dp), Lv.muted, fontSize = fs(12),
                    textDecoration = TextDecoration.Underline, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PosButton("⎙  Cetak Struk", { showReceipt = true }, Modifier.weight(1f), height = 46.dp, textSize = 14)
                when {
                    unpaid -> GradientButton("✓  Bayar & Tutup", Modifier.weight(1f)) { choosingMethod = true }
                    order.canAdvance && order.nextStatus != null -> GradientButton(order.nextStatusLabel ?: "Lanjutkan", Modifier.weight(1f), enabled = !pending) { vm.advance(order.nextStatus) }
                    else -> PosButton("Detail & riwayat", { showMore = true }, Modifier.weight(1f), height = 46.dp, textSize = 14)
                }
            }
        }
        Text("Aksi lain (batal, refund, riwayat)", Modifier.fillMaxWidth().padding(top = 12.dp).clickable { showMore = true }, Lv.muted, fontSize = fs(12),
            textDecoration = TextDecoration.Underline, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
    editingItem?.let { item -> ItemEditModal(staff, vm, order, item) { editingItem = null } }
    if (showMore) OrderDetailModal(vm, orderNo) { showMore = false }
    if (showReceipt) ReceiptModal(vm) { showReceipt = false }
}

@Composable
private fun MoneyLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        T(label, 12, Lv.muted)
        Mono(value, 12, Lv.muted)
    }
}

@Composable
private fun GradientButton(text: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.liftShadow(CircleShape).clip(CircleShape).background(Lv.actionGradient).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp).padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { T(text, 13, Color.White.copy(alpha = if (enabled) 1f else 0.6f), FontWeight.SemiBold, maxLines = 1) }
}

@Composable
private fun SoftInput(value: String, onChange: (String) -> Unit, placeholder: String, maxLength: Int, label: String) {
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) T(placeholder, 14, Lv.muted, maxLines = 1)
        BasicTextField(
            value, { onChange(it.take(maxLength)) }, singleLine = true, cursorBrush = SolidColor(Lv.action),
            textStyle = TextStyle(color = Lv.ink, fontSize = fs(14)), modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/** ItemEditModal: ubah jumlah/catatan atau hapus, dengan alasan wajib. */
@Composable
private fun ItemEditModal(staff: StaffDto, vm: OrderDetailViewModel, order: OrderDto, item: OrderItemDto, onClose: () -> Unit) {
    val pending by vm.pending.collectAsState()
    var quantity by remember(item.id) { mutableStateOf(item.quantity) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var reason by remember(item.id) { mutableStateOf("") }
    val paid = order.paymentStatus == "PAID"
    val canRefund = "refund_order" in staff.permissions
    val methodLabel = order.paymentMethodLabel ?: "Tunai"
    val rules = itemEditRules(order, item, quantity, note, reason, canRefund, pending)
    PosModal(onClose, title = item.name, description = "${formatIDR(item.unitPrice)} / item", maxWidth = 384.dp, footer = {
        PosButton("Hapus item", { vm.editItem(order, item, 0, note, reason, onClose) }, Modifier.weight(1f), variant = ButtonVariant.GHOST, enabled = rules.canDelete, textColor = Lv.out)
        PosButton("Simpan", { vm.editItem(order, item, quantity, note, reason, onClose) }, Modifier.weight(1f), variant = ButtonVariant.DARK, enabled = rules.canSave)
    }) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            T("Jumlah", 13, Lv.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", Lv.surface, quantity > 1, "Kurangi jumlah ${item.name}") { quantity = maxOf(1, quantity - 1) }
                T("$quantity", 15, weight = FontWeight.SemiBold, modifier = Modifier.width(24.dp).semantics { contentDescription = "Jumlah ${item.name}" }, align = androidx.compose.ui.text.style.TextAlign.Center)
                StepButton("+", Lv.accent, !(paid && quantity >= item.quantity), "Tambah jumlah ${item.name}") { quantity = minOf(999, quantity + 1) }
            }
        }
        SoftInput(note, { note = it }, "Catatan item (opsional)", 120, "Catatan item")
        SoftInput(reason, { reason = it }, "Alasan perubahan (wajib)", 160, "Alasan perubahan item")
        T(
            "Stok bahan dari item yang dikurangi atau dihapus dikembalikan." +
                (if (paid) " Pesanan sudah lunas: jumlah hanya bisa dikurangi dan selisih total direfund ke $methodLabel." else "") +
                (if (order.items.size == 1) " Item terakhir tidak bisa dihapus; gunakan batal atau refund pesanan." else ""),
            11, Lv.muted, modifier = Modifier.padding(top = 8.dp),
        )
        if (paid && !canRefund) T("Mengurangi item pesanan lunas butuh izin refund.", 11, Lv.out, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun StepButton(symbol: String, bg: Color, enabled: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(bg).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { T(symbol, 18, Lv.ink.copy(alpha = if (enabled) 1f else 0.4f)) }
}
