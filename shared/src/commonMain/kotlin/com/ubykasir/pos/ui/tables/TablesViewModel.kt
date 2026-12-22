package com.ubykasir.pos.ui.tables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.TableDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

val TABLE_AREAS = listOf("INDOOR" to "Indoor", "OUTDOOR" to "Outdoor")

data class TableForm(val name: String = "", val area: String = "INDOOR")

data class TablesState(
    val addOpen: Boolean = false,
    val form: TableForm = TableForm(),
    val qrTable: TableDto? = null,
    val ordersTable: TableDto? = null,
    val sheetOpen: Boolean = false,
    val areaFilter: String = "",
    val pending: Boolean = false,
)

data class TableCounts(val occupied: Int, val empty: Int, val inactive: Int)

fun isOccupied(table: TableDto) = table.isActive && (table.session != null || table.currentOrderCount > 0)

fun tableCounts(tables: List<TableDto>): TableCounts {
    val occupied = tables.count(::isOccupied)
    val inactive = tables.count { !it.isActive }
    return TableCounts(occupied, tables.size - occupied - inactive, inactive)
}

enum class PillKind { INACTIVE, ATTENTION, BUSY, EMPTY }
data class TablePill(val label: String, val kind: PillKind)

private val ATTENTION_CODES = setOf("BILL", "CALL", "PENDING_CONFIRMATION", "UNPAID", "READY_TO_CLOSE")

/** Status butuh perhatian memakai label API; selain itu Terisi/Kosong (tables/page.tsx). */
fun tablePill(table: TableDto) = when {
    !table.isActive -> TablePill("Nonaktif", PillKind.INACTIVE)
    table.status.code in ATTENTION_CODES -> TablePill(table.status.label, PillKind.ATTENTION)
    isOccupied(table) -> TablePill("Terisi", PillKind.BUSY)
    else -> TablePill("Kosong", PillKind.EMPTY)
}

fun tableDetail(table: TableDto) = when {
    !table.isActive -> "Meja ditutup"
    isOccupied(table) -> "${table.currentOrderCount} pesanan · ${formatIDR(table.currentTotal)}"
    else -> "Siap digunakan"
}

/** Halaman Meja & QR web (apps/web/app/app/tables/page.tsx). */
class TablesViewModel(
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
) : ViewModel() {
    private val _state = MutableStateFlow(TablesState())
    val state: StateFlow<TablesState> = _state

    private fun <T> query(key: String, fetch: suspend () -> T) = Query(viewModelScope, now = now::millis, keys = setOf(key), invalidations = invalidations, fetch = fetch)
    val tables = query("tables") { api.tables(activeOnly = false) }
    val qr = query("table-qr") { api.tableQr(_state.value.qrTable!!.id) }
    val tableOrders = query("table-orders") { api.tableOrders(_state.value.ordersTable!!.id) }
    val sheet = query("table-qr-sheet") { api.tableQrSheet() }

    fun visibleTables() = tables.value.data.orEmpty().filter { _state.value.areaFilter.isEmpty() || it.area == _state.value.areaFilter }
    fun setAreaFilter(area: String) = _state.update { it.copy(areaFilter = area) }

    fun openAdd(open: Boolean) = _state.update { it.copy(addOpen = open) }
    fun setForm(form: TableForm) = _state.update { it.copy(form = form) }
    fun canAdd() = !_state.value.pending && _state.value.form.name.isNotEmpty()

    fun openQr(table: TableDto?) {
        _state.update { it.copy(qrTable = table) }
        if (table != null) qr.reset()
    }
    fun openOrders(table: TableDto?) {
        _state.update { it.copy(ordersTable = table) }
        if (table != null) tableOrders.reset()
    }
    fun openSheet(open: Boolean) = _state.update { it.copy(sheetOpen = open) }

    private fun invalidateTables() = invalidations.invalidate("tables", "dashboard", "orders")

    private fun mutate(success: String, vararg extra: String, block: suspend () -> Unit) {
        if (_state.value.pending) return
        _state.update { it.copy(pending = true) }
        viewModelScope.launch {
            try {
                block()
                toasts.show(success, ToastTone.SUCCESS)
                if (extra.isNotEmpty()) invalidations.invalidate(*extra)
                invalidateTables()
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(pending = false) }
            }
        }
    }

    fun add() {
        if (!canAdd()) return
        val form = _state.value.form
        mutate("Meja ditambahkan.") {
            api.createTable(buildJsonObject {
                put("name", form.name)
                put("area", form.area)
                put("isActive", true)
            })
            _state.update { it.copy(addOpen = false, form = TableForm()) }
        }
    }

    fun toggle(table: TableDto) = mutate("Status meja diperbarui.") { api.tableAction(table.id, "toggle", HttpMethod.Patch) }
    fun regenerate(table: TableDto) = mutate("QR baru dibuat. Kode lama tidak valid lagi.", "table-qr") { api.tableAction(table.id, "regenerate-qr") }
    fun serve(table: TableDto) = mutate("Permintaan meja dilayani.") { api.serveTableRequests(table.id) }
    fun pay(table: TableDto) = mutate("Semua pesanan meja dilunasi.") { api.tableAction(table.id, "pay") }
    fun closeSession(table: TableDto) = mutate("Sesi meja ditutup.") { api.tableAction(table.id, "session/close") }
}
