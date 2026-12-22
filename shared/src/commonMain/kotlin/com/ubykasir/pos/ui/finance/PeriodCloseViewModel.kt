package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.PeriodClose
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock

data class PeriodCloseState(
    val open: Boolean = false,
    val yearMonth: String,
    val note: String = "",
    val skipReason: String = "",
    val skipPendingReason: String = "",
    val reopenTarget: PeriodClose? = null,
    val reopenReason: String = "",
    val reopenPin: String = "",
)

/** Penutupan Periode web (apps/web/app/app/finance/period-close/page.tsx). */
class PeriodCloseViewModel(
    staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions
    val canWrite = "manage_period_close" in staff.permissions
    val mutator = Mutator(viewModelScope, toasts)

    private val _state = MutableStateFlow(PeriodCloseState(yearMonth = today().toString().take(7)))
    val state: StateFlow<PeriodCloseState> = _state
    val closes = Query(viewModelScope, now = now::millis, keys = setOf("period-closes"), invalidations = invalidations) { api.periodCloses() }

    /** PIN hanya angka (web: replace(/\D/g, ''), maxLength 4). */
    fun update(change: (PeriodCloseState) -> PeriodCloseState) =
        _state.update { change(it).let { next -> next.copy(reopenPin = next.reopenPin.filter(Char::isDigit).take(4)) } }

    fun canReopen() = _state.value.run { reopenReason.trim().length >= 3 && reopenPin.length == 4 }

    fun close() {
        val s = _state.value
        mutator.run {
            api.closePeriod(buildJsonObject {
                put("yearMonth", s.yearMonth); put("note", s.note)
                if (s.skipReason.isNotEmpty()) put("skipCashCountReason", s.skipReason)
                if (s.skipPendingReason.isNotEmpty()) put("skipPendingOrdersReason", s.skipPendingReason)
            })
            toasts.show("Periode ditutup.", ToastTone.SUCCESS)
            _state.update { it.copy(open = false, note = "", skipReason = "", skipPendingReason = "") }
            invalidations.invalidate("period-closes", "reports")
        }
    }

    fun reopen() {
        val s = _state.value
        val target = s.reopenTarget ?: return
        if (!canReopen()) return
        mutator.run {
            api.reopenPeriod(target.id, buildJsonObject { put("reason", s.reopenReason); put("pin", s.reopenPin) })
            toasts.show("Periode dibuka kembali.", ToastTone.SUCCESS)
            _state.update { it.copy(reopenTarget = null, reopenReason = "", reopenPin = "") }
            invalidations.invalidate("period-closes", "reports")
        }
    }
}
