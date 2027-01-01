package com.ubykasir.pos.ui.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.ReceiptResponse
import com.ubykasir.pos.print.PrinterRow
import com.ubykasir.pos.print.escPos
import com.ubykasir.pos.print.receiptLines
import com.ubykasir.pos.print.rememberPrintService
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.PosSwitch
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import androidx.compose.material3.Text

// lib/format.ts
fun orderStatusTone(status: String): BadgeTone = when (status) {
    "PENDING_CONFIRMATION" -> BadgeTone.LOW
    "CONFIRMED", "PREPARING", "READY" -> BadgeTone.DARK
    "COMPLETED" -> BadgeTone.OK
    "CANCELLED" -> BadgeTone.OUT
    else -> BadgeTone.DEFAULT
}

fun paymentStatusTone(status: String): BadgeTone = when (status) {
    "PAID" -> BadgeTone.OK
    "FAILED", "REFUNDED" -> BadgeTone.OUT
    "UNPAID", "PENDING" -> BadgeTone.LOW
    else -> BadgeTone.DEFAULT
}

fun tableStatusTone(code: String): BadgeTone = when (code) {
    "BILL", "CALL", "PENDING_CONFIRMATION", "UNPAID" -> BadgeTone.LOW
    "READY_TO_CLOSE" -> BadgeTone.OK
    "BUSY" -> BadgeTone.DARK
    else -> BadgeTone.DEFAULT
}


@Composable
fun OrderStatusBadges(status: String, statusLabel: String, paymentStatus: String, paymentStatusLabel: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Badge(statusLabel, orderStatusTone(status))
        Badge(paymentStatusLabel, paymentStatusTone(paymentStatus))
    }
}

private val Dashed = Color(0xFFBBBBBB)

@Composable
private fun DashedRule() {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).drawBehind {
            drawLine(Dashed, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
        },
    )
}

@Composable
private fun Mono(text: String, size: Int = 10, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(text, modifier, Lv.ink, fontSize = fs(size), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, textAlign = align, lineHeight = fs(size) * 1.625f)
}

@Composable
private fun MonoRow(left: String, right: String, size: Int = 10, weight: FontWeight = FontWeight.Normal) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Mono(left, size, weight, Modifier.weight(1f))
        Mono(right, size, weight)
    }
}

/** receipt-view.tsx: struk monospace 300px dengan garis putus-putus. */
@Composable
fun ReceiptView(data: ReceiptResponse) {
    val order = data.order
    val store = data.store
    val receipt = data.receipt
    val shape = RoundedCornerShape(4.dp)
    Column(
        Modifier.widthIn(max = 300.dp).fillMaxWidth().clip(shape).background(Color.White)
            .drawBehind {
                drawRoundRect(Dashed, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
            }
            .padding(12.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if ((receipt?.showLogo ?: true) && !store.logoUrl.isNullOrEmpty()) {
                AsyncImage(store.logoUrl, null, Modifier.padding(bottom = 4.dp).size(32.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            }
            Mono(store.name, 11, FontWeight.Bold, align = TextAlign.Center)
            if (receipt?.showAddress ?: true) {
                Mono(store.address, align = TextAlign.Center)
                Mono(store.city, align = TextAlign.Center)
            }
            if (receipt?.showPhone ?: true) Mono(store.phone, align = TextAlign.Center)
            if (!receipt?.header.isNullOrEmpty()) Mono(receipt!!.header, modifier = Modifier.padding(top = 4.dp), align = TextAlign.Center)
        }
        DashedRule()
        MonoRow("No", order.orderNo)
        MonoRow("Waktu", formatDateTime(order.createdAt))
        MonoRow("Layanan", order.typeLabel + (order.tableName?.let { " · $it" } ?: ""))
        DashedRule()
        order.items.forEach { MonoRow("${it.quantity}× ${it.name}", formatIDR(it.lineTotal)) }
        DashedRule()
        MonoRow("Subtotal", formatIDR(order.subtotal))
        if (order.discountAmount > 0) MonoRow("Diskon", "− ${formatIDR(order.discountAmount)}")
        if (order.serviceAmount > 0) MonoRow(if (order.type == "ONLINE") "Service fee" else "Layanan", formatIDR(order.serviceAmount))
        if (order.taxAmount > 0) MonoRow("Pajak", formatIDR(order.taxAmount))
        if (order.shippingAmount > 0) MonoRow("Ongkir", formatIDR(order.shippingAmount))
        if (order.roundingAmount != 0.0) MonoRow("Pembulatan", formatIDR(order.roundingAmount))
        Box(Modifier.padding(top = 4.dp).fillMaxWidth().drawBehind {
            drawLine(Dashed, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
        }.padding(top = 4.dp)) { MonoRow("Total", formatIDR(order.total), 11, FontWeight.Bold) }
        MonoRow("Bayar", order.paymentStatusLabel + (order.paymentMethodLabel?.let { " · $it" } ?: ""))
        DashedRule()
        Mono(receipt?.footer ?: "Terima kasih sudah berkunjung", modifier = Modifier.fillMaxWidth(), align = TextAlign.Center)
    }
}

/** Modal struk dengan tombol Cetak (order-detail-modal.tsx dan halaman Pesanan). */
@Composable
fun ReceiptModal(vm: OrderDetailViewModel, onClose: () -> Unit) {
    val receipt by vm.receipt.state.collectAsState()
    val printer = rememberPrintService()
    val scope = rememberCoroutineScope()
    val printing = printer.state.collectAsState().value.printing
    PosModal(onClose, title = "Struk", maxWidth = 384.dp, footer = {
        PosButton("Tutup", onClose, Modifier.weight(1f), variant = ButtonVariant.GHOST)
        PosButton(
            if (printing) "Mencetak..." else "Cetak", { receipt.data?.let { data -> scope.launch { printer.print(vm.receiptBytes(data)) } } }, Modifier.weight(1f),
            variant = ButtonVariant.DARK, enabled = receipt.data != null && !printing,
        )
    }) {
        PrinterRow(printer)
        when {
            receipt.isLoading -> LoadingState("Menyiapkan struk...")
            receipt.isError -> ErrorState(description = receipt.error)
        }
        receipt.data?.let { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ReceiptView(it) } }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, top: Int = 4) {
    Row(Modifier.fillMaxWidth().padding(top = top.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        T(label, 10, Lv.muted)
        T(value, 10, Lv.muted)
    }
}

/** order-detail-modal.tsx: detail pesanan dari Beranda. */
@Composable
fun OrderDetailModal(vm: OrderDetailViewModel, orderNo: String, onClose: () -> Unit) {
    val orderState by vm.order.state.collectAsState()
    val pending by vm.pending.collectAsState()
    var mode by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }
    var returnStock by remember { mutableStateOf(false) }
    var showReceipt by remember { mutableStateOf(false) }
    val order = orderState.data
    val refundOnCancel = order?.paymentStatus == "PAID" && order.total > 0
    fun reset() {
        mode = null
        reason = ""
        returnStock = false
    }
    fun closeAll() {
        reset()
        showReceipt = false
        onClose()
    }
    PosModal(
        ::closeAll,
        title = orderNo,
        description = order?.let { "${it.channelLabel} · ${it.typeLabel}${it.tableName?.let { t -> " · $t" } ?: ""} · ${formatDateTime(it.createdAt)}" },
        maxWidth = 672.dp,
        footer = {
            PosButton("Tutup", ::closeAll, Modifier.weight(1f), variant = ButtonVariant.GHOST)
            if (order != null && mode == null) {
                if (order.canAdvance && order.nextStatus != null) {
                    PosButton(order.nextStatusLabel ?: "Lanjutkan", { vm.modalAction("advance", onDone = ::reset) }, Modifier.weight(1f), variant = ButtonVariant.DARK, enabled = !pending)
                }
                if (order.paymentStatus != "PAID" && order.status != "CANCELLED") {
                    PosButton("Tandai lunas", { vm.modalAction("pay", onDone = ::reset) }, Modifier.weight(1f), enabled = !pending)
                }
            }
        },
    ) {
        if (orderState.isLoading) LoadingState("Memuat pesanan...")
        if (orderState.isError) ErrorState(description = orderState.error, onRetry = vm.order::refresh)
        if (order != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OrderStatusBadges(order.status, order.statusLabel, order.paymentStatus, order.paymentStatusLabel)
                    if (order.reservationExpiresAt != null && order.status == "PENDING_CONFIRMATION") Badge("Reservasi terbatas", BadgeTone.LOW)
                }
                if (order.customerName != null || order.customerPhone != null) {
                    val shape = RoundedCornerShape(8.dp)
                    Row(Modifier.fillMaxWidth().clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape).padding(12.dp)) {
                        T(order.customerName ?: "Pelanggan", 11, weight = FontWeight.Bold)
                        order.customerPhone?.let { T(it, 11, Lv.muted, modifier = Modifier.padding(start = 8.dp)) }
                    }
                }
                Column {
                    order.items.forEachIndexed { index, item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Row {
                                    T("${item.quantity}×", 11, weight = FontWeight.Bold)
                                    T(" ${item.name}", 11)
                                }
                                val extra = (com.ubykasir.pos.data.modifierLabels(item.modifiers) + item.note).filter { it.isNotEmpty() }
                                if (extra.isNotEmpty()) T(extra.joinToString(" · "), 10, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                            }
                            T(formatIDR(item.lineTotal), 11, weight = FontWeight.Bold, maxLines = 1)
                        }
                        if (index < order.items.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
                    }
                }
                val shape = RoundedCornerShape(8.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape).padding(12.dp)) {
                    SummaryLine("Subtotal", formatIDR(order.subtotal), 0)
                    SummaryLine("Diskon", "− ${formatIDR(order.discountAmount)}")
                    SummaryLine("Layanan & pajak", formatIDR(order.serviceAmount + order.taxAmount))
                    if (order.shippingAmount > 0) SummaryLine("Ongkir", formatIDR(order.shippingAmount))
                    if (order.roundingAmount != 0.0) SummaryLine("Pembulatan", formatIDR(order.roundingAmount))
                    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(Lv.line))
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        T("Total", 12, weight = FontWeight.Bold)
                        T(formatIDR(order.total), 12, weight = FontWeight.Bold)
                    }
                }
                if (order.note.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape).padding(8.dp)) {
                        T("Catatan: ${order.note}", 10, Lv.muted)
                    }
                }
                Column {
                    T("Riwayat", 11, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                    Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                        Box(Modifier.width(2.dp).fillMaxHeight().padding(bottom = 8.dp).background(Lv.line))
                        Column(Modifier.padding(start = 12.dp)) {
                            order.statusHistory.forEach { history ->
                                Row(Modifier.padding(bottom = 8.dp)) {
                                    Box(Modifier.offset(x = (-17).dp, y = 4.dp).size(6.dp).clip(CircleShape).background(Lv.actionGradient))
                                    Spacer(Modifier.width(0.dp))
                                    Text(
                                        androidx.compose.ui.text.buildAnnotatedString {
                                            pushStyle(androidx.compose.ui.text.SpanStyle(color = Lv.ink, fontWeight = FontWeight.Bold))
                                            append(history.toStatusLabel)
                                            pop()
                                            append(" · ${formatDateTime(history.createdAt)} · ${history.actorName}")
                                            if (history.note.isNotEmpty()) append(" · ${history.note}")
                                        },
                                        Modifier.offset(x = (-6).dp), color = Lv.muted, fontSize = fs(10),
                                    )
                                }
                            }
                        }
                    }
                }
                if (mode == "cancel") {
                    ActionBox("Batalkan pesanan") {
                        Field("Alasan") { SelectField(reason, { reason = it }, listOf("" to "Pilih alasan") + Domain.CANCEL_REASONS.map { it to it }) }
                        Box(Modifier.padding(top = 8.dp)) { PosSwitch(returnStock, { returnStock = it }, "Bahan belum terpakai, kembalikan stok") }
                        if (refundOnCancel) {
                            T("Pesanan sudah lunas. Membatalkan akan mencatat refund ${formatIDR(order.total)}; kembalikan uang ke pelanggan.", 11, Lv.out, modifier = Modifier.padding(top = 8.dp))
                        }
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PosButton("Batal", { mode = null }, Modifier.weight(1f), variant = ButtonVariant.GHOST)
                            PosButton(
                                if (refundOnCancel) "Batalkan & refund ${formatIDR(order.total)}" else "Batalkan pesanan",
                                { vm.modalAction("cancel", reason, returnStock, ::reset) }, Modifier.weight(1f),
                                variant = ButtonVariant.DANGER, enabled = reason.isNotEmpty() && !pending,
                            )
                        }
                    }
                }
                if (mode == "refund") {
                    ActionBox("Refund pesanan") {
                        Field("Alasan") { PosInput(reason, { reason = it }, label = "Alasan") }
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PosButton("Batal", { mode = null }, Modifier.weight(1f), variant = ButtonVariant.GHOST)
                            PosButton("Proses refund", { vm.modalAction("refund", reason, onDone = ::reset) }, Modifier.weight(1f), variant = ButtonVariant.DANGER, enabled = reason.isNotEmpty() && !pending)
                        }
                    }
                }
                if (mode == null) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosButton("Struk", { showReceipt = true }, size = ButtonSize.SM)
                        if (order.canCancel) PosButton("Batalkan", { mode = "cancel" }, size = ButtonSize.SM, variant = ButtonVariant.DANGER)
                        if (order.paymentStatus == "PAID") PosButton("Refund", { mode = "refund" }, size = ButtonSize.SM)
                    }
                }
                if (order.items.isEmpty()) EmptyState("Pesanan tanpa item")
            }
        }
    }
    if (showReceipt) ReceiptModal(vm) { showReceipt = false }
}

@Composable
private fun ActionBox(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.line, shape).padding(12.dp)) {
        T(title, 12, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}
