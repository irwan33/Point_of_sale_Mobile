package com.ubykasir.pos.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.format.formatTime
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.itemEditRefund
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.OrderSummaryDto
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Aturan tampilan dari orders/page.tsx.

/** Open order: dine-in belum dibayar (termasuk yang sudah diantar); hanya ini yang bisa ditambah item. */
fun isOpenOrder(type: String, paymentStatus: String, status: String): Boolean =
    type == "DINE_IN" && paymentStatus == "UNPAID" && status != "CANCELLED"

data class StatusPill(val label: String, val tone: String)

private val STATUS_SHORT = mapOf(
    "PENDING_CONFIRMATION" to StatusPill("Menunggu", "out-soft"),
    "CONFIRMED" to StatusPill("Dikonfirmasi", "low"),
    "PREPARING" to StatusPill("Diproses", "low"),
    "READY" to StatusPill("Siap", "ok"),
    "COMPLETED" to StatusPill("Selesai", "ok"),
    "CANCELLED" to StatusPill("Dibatalkan", "out-solid"),
)

/** Open order yang sudah Selesai berarti sudah diantar ke meja tetapi belum dibayar. */
fun statusPill(type: String, paymentStatus: String, status: String): StatusPill =
    if (status == "COMPLETED" && isOpenOrder(type, paymentStatus, status)) StatusPill("Diantar", "ok")
    else STATUS_SHORT[status] ?: StatusPill(status, "default")

/** `timeOf`: jam id-ID dengan titik diganti titik dua ("14:30"). */
fun timeOf(iso: String): String = formatTime(iso).replaceFirst('.', ':')

fun orderTitle(tableName: String?, typeLabel: String, customerName: String?, channel: String): String {
    val place = tableName ?: if (channel == "WEBSITE") "Web Order" else typeLabel
    return if (customerName != null) "$place · $customerName" else place
}

fun paymentText(type: String, paymentStatus: String, status: String, paymentStatusLabel: String, paymentMethod: String?, paymentMethodLabel: String?): String {
    if (isOpenOrder(type, paymentStatus, status)) return "Open Order (Bayar Nanti)"
    val method = if (paymentMethod != null) " (${paymentMethodLabel ?: paymentMethod})" else ""
    return "$paymentStatusLabel$method"
}

fun OrderSummaryDto.matches(keyword: String): Boolean =
    keyword.isEmpty() || listOfNotNull(orderNo, customerName, tableName).filter { it.isNotEmpty() }.any { keyword in it.lowercase() }

data class OrdersFilters(val channel: String = "", val status: String = "", val payment: String = "", val search: String = "")

class OrdersViewModel(
    private val api: PosApi,
    invalidations: Invalidations,
    now: Now = Now.System,
) : ViewModel() {
    private val _filters = MutableStateFlow(OrdersFilters())
    val filters: StateFlow<OrdersFilters> = _filters

    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected
    private val _sheetOpen = MutableStateFlow(false)
    val sheetOpen: StateFlow<Boolean> = _sheetOpen

    val orders = Query(viewModelScope, intervalMs = 15_000, now = now::millis, keys = setOf("orders"), invalidations = invalidations) {
        val f = _filters.value
        api.orders(channel = f.channel, status = f.status, paymentStatus = f.payment)
    }

    fun setChannel(value: String) = changeFilter { it.copy(channel = value) }
    fun setStatus(value: String) = changeFilter { it.copy(status = value) }
    fun setPayment(value: String) = changeFilter { it.copy(payment = value) }
    fun setSearch(value: String) = _filters.update { it.copy(search = value) }

    private fun changeFilter(change: (OrdersFilters) -> OrdersFilters) {
        _filters.update(change)
        orders.reset()
    }

    fun visible(list: List<OrderSummaryDto>): List<OrderSummaryDto> {
        val keyword = _filters.value.search.trim().lowercase()
        return list.filter { it.matches(keyword) }
    }

    /** Pesanan aktif: pilihan staf, atau pesanan pertama di tablet (di ponsel tidak ada yang terpilih otomatis). */
    fun activeNo(visible: List<OrderSummaryDto>, isPhone: Boolean): String? =
        _selected.value ?: if (isPhone) null else visible.firstOrNull()?.orderNo

    /** Juga dipakai saat kembali dari Kasir setelah tambah pesanan (?order=NO). */
    fun select(orderNo: String) {
        _selected.value = orderNo
        _sheetOpen.value = true
    }

    fun closeSheet() {
        _sheetOpen.value = false
    }
}

/** Detail pesanan di halaman Pesanan dan modal detail (orders/page.tsx, order-detail-modal.tsx). */
class OrderDetailViewModel(
    private val orderNo: String,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
) : ViewModel() {
    /** Struk siap cetak: teks ditambah logo toko bila diaktifkan di Pengaturan struk. */
    suspend fun receiptBytes(data: com.ubykasir.pos.data.ReceiptResponse): ByteArray =
        com.ubykasir.pos.print.escPos(com.ubykasir.pos.print.receiptLines(data), com.ubykasir.pos.print.receiptLogo(data, api::mediaBytes))

    val order = Query(viewModelScope, now = now::millis, keys = setOf("order:$orderNo"), invalidations = invalidations) { api.order(orderNo) }
    val receipt = Query(viewModelScope, now = now::millis, keys = setOf("receipt:$orderNo"), invalidations = invalidations) { api.receipt(orderNo) }

    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending

    private fun refreshAll(vararg extra: String) =
        invalidations.invalidate("orders", "order:$orderNo", "dashboard", "tables", *extra)

    private fun run(block: suspend () -> Unit) {
        if (_pending.value) return
        _pending.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _pending.value = false
            }
        }
    }

    /** Tutup = selesaikan bila dapur sudah menandai siap; selain itu tetap di alur dapur. */
    fun pay(method: String, onDone: () -> Unit = {}) = run {
        val paid = api.pay(orderNo, method)
        val result = if (paid.status == "READY") api.updateStatus(orderNo, "COMPLETED") else paid
        toasts.show(if (result.status == "COMPLETED") "Pembayaran diterima, pesanan ditutup." else "Pembayaran diterima.", ToastTone.SUCCESS)
        onDone()
        refreshAll()
    }

    fun advance(target: String) = run {
        api.updateStatus(orderNo, target)
        toasts.show("Status pesanan diperbarui.", ToastTone.SUCCESS)
        refreshAll()
    }

    /** ItemEditModal: ubah jumlah/catatan atau hapus (jumlah 0) dengan alasan wajib. */
    fun editItem(current: OrderDto, item: OrderItemDto, quantity: Int, note: String, reason: String, onDone: () -> Unit) = run {
        val updated = api.updateItem(orderNo, item.id, quantity, note, reason)
        val refund = itemEditRefund(current.paymentStatus == "PAID", current.total, updated.total)
        val methodLabel = current.paymentMethodLabel ?: "Tunai"
        toasts.show(
            when {
                refund > 0 -> "Item diperbarui. Refund ${formatIDR(refund)} ($methodLabel)."
                quantity == 0 -> "Item dihapus."
                else -> "Item diperbarui."
            },
            ToastTone.SUCCESS,
        )
        onDone()
        refreshAll()
    }

    /** Aksi modal detail: lanjut status, bayar tunai, batal (refund otomatis bila lunas), refund. */
    fun modalAction(kind: String, reason: String = "", returnStock: Boolean = false, onDone: () -> Unit = {}) = run {
        when (kind) {
            "advance" -> {
                val next = order.value.data?.nextStatus ?: throw IllegalStateException("Pesanan tidak memiliki status berikutnya.")
                api.updateStatus(orderNo, next)
            }
            "pay" -> api.pay(orderNo, "CASH")
            "cancel" -> api.cancel(orderNo, reason, returnStock)
            "refund" -> api.refund(orderNo, reason)
        }
        toasts.show("Aksi pesanan berhasil.", ToastTone.SUCCESS)
        onDone()
        refreshAll("products", "ingredients", "stock-movements")
    }
}

/** Aturan tombol di ItemEditModal (orders/page.tsx). */
data class ItemEditRules(val canDelete: Boolean, val canSave: Boolean)

fun itemEditRules(order: OrderDto, item: OrderItemDto, quantity: Int, note: String, reason: String, canRefund: Boolean, pending: Boolean): ItemEditRules {
    val paid = order.paymentStatus == "PAID"
    val onlyItem = order.items.size == 1
    val changed = quantity != item.quantity || note.trim() != item.note
    val ready = reason.trim().isNotEmpty() && !pending
    val needsRefundRight = paid && !canRefund
    return ItemEditRules(
        canDelete = ready && !onlyItem && !needsRefundRight,
        canSave = ready && changed && quantity >= 1 && !(needsRefundRight && quantity < item.quantity),
    )
}

/** Item yang dibuat bersamaan dengan item pertama adalah pesanan awal; sisanya tambahan. */
fun itemRound(order: OrderDto, item: OrderItemDto): String =
    if (item.createdAt == order.items.firstOrNull()?.createdAt) "Pesanan Awal" else "Tambahan"

fun itemsEditable(order: OrderDto): Boolean =
    order.status != "CANCELLED" && (order.paymentStatus == "UNPAID" || order.paymentStatus == "PAID")
