package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.core.money.jsRound
import com.ubykasir.pos.data.EquityEntry
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.buildQuery
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock

val OWNER_EQUITY_TYPES = listOf("SETORAN_TUNAI" to "Setoran tunai", "SETORAN_PERSEDIAAN_AWAL" to "Setoran persediaan awal", "SETORAN_ASET" to "Setoran aset", "PRIVE" to "Prive")
const val OPENING_STOCK = "SETORAN_PERSEDIAAN_AWAL"

data class EquityDraft(val date: String, val type: String = "SETORAN_TUNAI", val amount: String = "", val paymentMethod: String = "TRANSFER", val description: String = "")

data class EquityState(
    val from: String,
    val to: String,
    val type: String = "",
    val createOpen: Boolean = false,
    val openingConfirm: Boolean = false,
    val draft: EquityDraft,
    val voidTarget: EquityEntry? = null,
    val voidReason: String = "",
)

/** Modal & Prive web (apps/web/app/app/finance/equity/page.tsx). */
class EquityViewModel(
    staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions
    val canWrite = staff.role == "OWNER" && "manage_equity" in staff.permissions
    val mutator = Mutator(viewModelScope, toasts)
    val cashGuard = CashGuard(api, today)

    private val _state = MutableStateFlow(today().let { EquityState(LocalDate(it.year, it.month, 1).toString(), it.toString(), draft = EquityDraft(it.toString())) })
    val state: StateFlow<EquityState> = _state
    val equity = Query(viewModelScope, now = now::millis, keys = setOf("equity"), invalidations = invalidations) {
        _state.value.let { api.equity(buildQuery("from" to it.from, "to" to it.to, "type" to it.type, "limit" to 100)) }
    }

    private fun openingAmount() = jsRound(equity.value.data?.openingBalanceValue ?: 0.0).toLong().toString()

    /** (total setoran, total prive) dari entri aktif. */
    fun totals(): Pair<Double, Double> {
        val active = equity.value.data?.items.orEmpty().filter { it.voidedAt == null }
        return active.filter { it.type != "PRIVE" }.sumOf { it.amount } to active.filter { it.type == "PRIVE" }.sumOf { it.amount }
    }
    fun openingApplied() = equity.value.data?.openingBalanceApplied.let { it != null && it !is JsonNull }
    fun canApplyOpening() = equity.value.data.let { it != null && !openingApplied() && it.openingBalanceValue > 0 }

    fun setFilter(from: String = _state.value.from, to: String = _state.value.to, type: String = _state.value.type) {
        _state.update { it.copy(from = from, to = to, type = type) }
        equity.reset()
    }
    fun openCreate(open: Boolean) = _state.update { it.copy(createOpen = open) }
    fun openOpeningConfirm(open: Boolean) = _state.update { it.copy(openingConfirm = open) }
    fun setDraft(draft: EquityDraft) = _state.update { it.copy(draft = draft) }
    fun setType(type: String) = _state.update {
        it.copy(draft = if (type == OPENING_STOCK) it.draft.copy(type = type, amount = openingAmount(), paymentMethod = "LAINNYA") else it.draft.copy(type = type))
    }
    fun applyOpening() {
        if (equity.value.data == null) return
        _state.update {
            it.copy(openingConfirm = false, createOpen = true,
                draft = EquityDraft(today().toString(), OPENING_STOCK, openingAmount(), "LAINNYA", "Offset saldo awal persediaan"))
        }
    }
    fun openVoid(entry: EquityEntry?) = _state.update { it.copy(voidTarget = entry, voidReason = "") }
    fun setVoidReason(reason: String) = _state.update { it.copy(voidReason = reason) }
    fun canSaveVoid() = _state.value.voidReason.trim().length >= 3

    private fun done(message: String) {
        toasts.show(message, ToastTone.SUCCESS)
        invalidations.invalidate("equity", "reports")
    }

    fun create() {
        val d = _state.value.draft
        mutator.run {
            val amount = jsNumber(d.amount)
            if (!(amount > 0)) throw IllegalArgumentException("Nominal harus lebih dari 0.")
            if (d.type == "PRIVE" && d.paymentMethod == "CASH" && !cashGuard.confirm(amount, "prive tunai", true)) throw IllegalStateException("Dibatalkan.")
            api.createEquity(buildJsonObject {
                put("date", d.date); put("type", d.type); put("amount", amount); put("paymentMethod", d.paymentMethod); put("description", d.description)
            })
            _state.update { it.copy(createOpen = false, draft = EquityDraft(today().toString())) }
            done("Entri modal/prive disimpan.")
        }
    }

    fun saveVoid() {
        val s = _state.value
        val target = s.voidTarget ?: return
        if (!canSaveVoid()) return
        mutator.run {
            api.voidEquity(target.id, buildJsonObject { put("reason", s.voidReason) })
            _state.update { it.copy(voidTarget = null, voidReason = "") }
            done("Entri di-void.")
        }
    }
}
