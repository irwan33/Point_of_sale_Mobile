package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.format.financePeriodRange
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.buildQuery
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

val PERIOD_LABELS = listOf("thisMonth" to "Bulan ini", "lastMonth" to "Bulan lalu", "thisYear" to "Tahun ini", "custom" to "Kustom")

data class FinanceState(val tab: String = "income", val period: String = "thisMonth", val from: String = "", val to: String = "", val asOf: String = "")

/** Halaman Finance web (apps/web/app/app/finance/page.tsx): laba rugi, neraca, arus kas. */
class FinanceViewModel(
    staff: StaffDto,
    private val api: PosApi,
    invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions

    private val _state = MutableStateFlow(financePeriodRange("thisMonth", today()).let { (from, to) -> FinanceState(from = from, to = to, asOf = to) })
    val state: StateFlow<FinanceState> = _state

    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { api.entitlements() }
    val costAudit = Query(viewModelScope, staleMs = 60_000, now = now::millis, keys = setOf("reports"), invalidations = invalidations) { api.ingredientCostAudit() }
    // asOf (posisi Neraca) hanya dikirim bila paket punya Neraca; tanpa itu API menolak 402.
    val report = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("reports"), invalidations = invalidations) {
        val s = _state.value
        val asOf = if (hasFeature("bal")) (if (s.tab == "balance") s.asOf else s.to) else null
        api.financialReport(buildQuery("from" to s.from, "to" to s.to, "asOf" to asOf))
    }

    fun hasFeature(code: String) = entitlements.value.data?.features?.get(code) == true

    private fun change(block: (FinanceState) -> FinanceState) {
        val before = _state.value
        _state.update(block)
        if (_state.value != before) report.reset()
    }

    fun setTab(tab: String) = change { it.copy(tab = tab) }
    fun setFrom(from: String) = change { it.copy(from = from) }
    fun setTo(to: String) = change { it.copy(to = to, asOf = to) }
    fun setAsOf(asOf: String) = change { it.copy(asOf = asOf) }
    fun choosePeriod(period: String) = change {
        if (period == "custom") it.copy(period = period)
        else financePeriodRange(period, today()).let { (from, to) -> it.copy(period = period, from = from, to = to, asOf = to) }
    }
}
