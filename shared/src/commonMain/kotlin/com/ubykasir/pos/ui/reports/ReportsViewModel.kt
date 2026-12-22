package com.ubykasir.pos.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.format.IdCollator
import com.ubykasir.pos.core.money.CashDrawer
import com.ubykasir.pos.core.money.cashDrawer
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.CashCountBody
import com.ubykasir.pos.data.ClosingRow
import com.ubykasir.pos.data.DailyClosing
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.data.buildQuery
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Instant

/** Satu baris tabel "Penjualan per Item": item x metode bayar yang terjual. */
data class ClosingEntry(
    val name: String, val category: String, val unitPrice: Double, val imageUrl: String,
    val method: String, val label: String, val amount: Double, val quantity: Double,
)

/** reports/page.tsx `entries`: urutan item dari server, lalu urutan metode dari server. */
fun closingEntries(data: DailyClosing?, category: String): List<ClosingEntry> =
    data?.rows.orEmpty().filter { category == "ALL" || it.category == category }.flatMap { row ->
        data!!.methods.mapNotNull { item ->
            val cell = row.cells[item.method] ?: return@mapNotNull null
            if (cell.quantity > 0) ClosingEntry(row.name, row.category, row.unitPrice, row.imageUrl, item.method, item.label, cell.amount, cell.quantity) else null
        }
    }

data class ReceiptGroup(val category: String, val rows: List<ClosingRow>, val quantity: Double)

/** closing-receipt.tsx: produk per kategori (A-Z), item A-Z, dengan subtotal qty kategori. */
fun receiptGroups(rows: List<ClosingRow>): List<ReceiptGroup> =
    rows.groupBy { it.category }.entries.sortedWith { a, b -> IdCollator.compare(a.key, b.key) }.map { (category, items) ->
        ReceiptGroup(category, items.sortedWith { a, b -> IdCollator.compare(a.name, b.name) }, items.fold(0.0) { sum, row -> sum + row.quantity })
    }

data class ReportsState(
    val date: String,
    val category: String = "ALL",
    val opening: String = "",
    val counted: String = "",
    val confirmClose: Boolean = false,
    val outletPending: Boolean = false,
    val saving: Boolean = false,
    val showPeriod: Boolean = false,
    /** Waktu "Cetak Rekap" ditekan (ISO); null = popup struk tertutup. */
    val printedAt: String? = null,
    val from: String = "",
    val to: String = "",
    val channel: String = "",
)

/** Halaman Laporan (apps/web/app/app/reports): closing harian, struk tutup kasir, laporan periode. */
class ReportsViewModel(
    private val staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
    private val todayProvider: () -> String = { Clock.System.todayIn(TimeZone.currentSystemDefault()).toString() },
) : ViewModel() {
    val today: String get() = todayProvider()
    val canSave = "manage_cash_counts" in staff.permissions
    // Kasir hanya melihat closing hariannya; laporan periode (HPP, waste, stok) untuk pemilik/manajer.
    val canViewPeriod = "view_reports" in staff.permissions
    val canToggleOutlet = "toggle_outlet" in staff.permissions

    private val _state = MutableStateFlow(ReportsState(date = todayProvider()))
    val state: StateFlow<ReportsState> = _state

    private fun <T> query(key: String, staleMs: Long = 10_000, fetch: suspend () -> T) =
        Query(viewModelScope, staleMs = staleMs, now = now::millis, keys = setOf(key), invalidations = invalidations, fetch = fetch)

    val store = query("store", staleMs = 30_000) { api.store() }
    val entitlements = query("entitlements", staleMs = 30_000) { api.entitlements() }
    val closing = query("reports") { api.dailyClosing(_state.value.date) }

    private fun periodQuery() = _state.value.let { buildQuery("from" to it.from, "to" to it.to, "channel" to it.channel) }
    val summary = query("reports") { api.reportSummary(periodQuery()) }
    val sales = query("reports") { api.salesByChannel(periodQuery()) }
    val top = query("reports") { _state.value.let { api.periodTopProducts(it.from, it.to, it.channel) } }
    // Tiga laporan bahan hanya diamati layar bila paket punya Inventori (web: enabled: inventoryEnabled).
    val waste = query("reports") { api.waste(periodQuery()) }
    val usage = query("reports") { api.ingredientUsage(periodQuery()) }
    val reconciliation = query("reports") { api.stockReconciliation() }
    private val periodQueries get() = listOf(summary, sales, top, waste, usage, reconciliation)

    fun drawer(data: DailyClosing?, state: ReportsState = _state.value): CashDrawer =
        cashDrawer(data?.methods?.firstOrNull { it.method == "CASH" }?.amount ?: 0.0, state.opening, state.counted)

    fun setDate(date: String) {
        if (date.isEmpty() || date == _state.value.date) return
        _state.update { it.copy(date = date) }
        closing.reset()
    }

    fun setCategory(category: String) = _state.update { it.copy(category = category) }
    fun setOpening(value: String) = _state.update { it.copy(opening = value) }
    fun setCounted(value: String) = _state.update { it.copy(counted = value) }
    fun setConfirmClose(open: Boolean) = _state.update { it.copy(confirmClose = open) }
    fun togglePeriod() = _state.update { it.copy(showPeriod = !it.showPeriod) }
    fun openPrint() = _state.update { it.copy(printedAt = Instant.fromEpochMilliseconds(now.millis()).toString()) }
    fun closePrint() = _state.update { it.copy(printedAt = null) }

    fun setPeriod(from: String = _state.value.from, to: String = _state.value.to, channel: String = _state.value.channel) {
        _state.update { it.copy(from = from, to = to, channel = channel) }
        // Kunci query web berubah bersama filter; reconciliation tidak memakai filter.
        listOf(summary, sales, top, waste, usage).forEach { it.reset() }
    }

    fun refreshPeriod() = periodQueries.forEach { it.refresh() }

    fun setOutletOpen(open: Boolean) {
        if (_state.value.outletPending) return
        _state.update { it.copy(outletPending = true) }
        viewModelScope.launch {
            try {
                val updated = api.setOutletOpen(open)
                _state.update { it.copy(confirmClose = false) }
                invalidations.invalidate("store")
                toasts.show(
                    if (updated.settings.outletClosed) "Outlet ditutup. Pemesanan dihentikan." else "Outlet dibuka. Pemesanan aktif kembali.",
                    ToastTone.SUCCESS,
                )
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(outletPending = false) }
            }
        }
    }

    fun save() {
        val drawer = drawer(closing.value.data)
        val counted = drawer.counted ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val note = "Closing harian · modal awal ${formatIDR(drawer.opening)} · tunai diharapkan ${formatIDR(drawer.expected)}".take(300)
                api.saveCashCount(CashCountBody(_state.value.date, "LACI_KASIR", counted, note))
                toasts.show("Closing harian disimpan ke Pencocokan Kas.", ToastTone.SUCCESS)
                invalidations.invalidate("cash-counts")
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
