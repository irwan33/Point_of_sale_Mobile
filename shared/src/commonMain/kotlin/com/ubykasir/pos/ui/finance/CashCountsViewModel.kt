package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.data.CashCount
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
import kotlin.math.abs
import kotlin.time.Clock

val CASH_COUNT_SOURCES = listOf("LACI_KASIR" to "Laci kasir", "REKENING_BANK" to "Rekening bank", "LAINNYA" to "Lainnya")

data class CashCountDraft(val date: String, val source: String = "LACI_KASIR", val countedAmount: String = "", val note: String = "")
data class CountActions(val adjust: Boolean, val voidAdjustment: Boolean, val void: Boolean)

/** adjustTarget: catat penyesuaian; voidTarget + voidAdjustment: void penyesuaian atau void pencocokan. */
data class CashCountsState(
    val createOpen: Boolean = false,
    val draft: CashCountDraft,
    val adjustTarget: CashCount? = null,
    val voidTarget: CashCount? = null,
    val voidAdjustment: Boolean = false,
    val note: String = "",
)

/** Pencocokan Kas Fisik web (apps/web/app/app/finance/cash-counts/page.tsx). */
class CashCountsViewModel(
    staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions
    val canWrite = "manage_cash_counts" in staff.permissions
    private val isOwner = staff.role == "OWNER"
    val mutator = Mutator(viewModelScope, toasts)

    private val _state = MutableStateFlow(CashCountsState(draft = CashCountDraft(today().toString())))
    val state: StateFlow<CashCountsState> = _state
    val counts = Query(viewModelScope, now = now::millis, keys = setOf("cash-counts"), invalidations = invalidations) { api.cashCounts() }

    fun actions(count: CashCount): CountActions {
        val voided = count.voidedAt != null
        val adjusted = count.adjustmentExpenseId != null || count.adjustmentOtherIncomeId != null
        return CountActions(
            adjust = isOwner && !voided && abs(count.difference) >= 0.01 && !adjusted,
            voidAdjustment = isOwner && adjusted && !voided,
            void = canWrite && !voided && !adjusted,
        )
    }

    fun openCreate(open: Boolean) = _state.update { it.copy(createOpen = open) }
    fun setDraft(draft: CashCountDraft) = _state.update { it.copy(draft = draft) }
    fun openAdjust(count: CashCount?) = _state.update { it.copy(adjustTarget = count, note = "") }
    fun openVoid(count: CashCount?, adjustment: Boolean = false) = _state.update { it.copy(voidTarget = count, voidAdjustment = adjustment, note = "") }
    fun setNote(note: String) = _state.update { it.copy(note = note) }
    fun canSaveNote() = _state.value.note.trim().length >= 3

    private fun done(message: String) {
        toasts.show(message, ToastTone.SUCCESS)
        invalidations.invalidate("cash-counts", "reports", "expenses")
    }

    fun create() {
        val draft = _state.value.draft
        mutator.run {
            val counted = jsNumber(draft.countedAmount)
            if (counted < 0 || counted.isNaN()) throw IllegalArgumentException("Nominal kas fisik tidak valid.")
            api.saveCashCount(com.ubykasir.pos.data.CashCountBody(draft.date, draft.source, counted, draft.note))
            _state.update { it.copy(createOpen = false, draft = CashCountDraft(today().toString())) }
            done("Kas fisik dicatat.")
        }
    }

    fun saveAdjust() {
        val state = _state.value
        val target = state.adjustTarget ?: return
        if (!canSaveNote()) return
        mutator.run {
            api.cashCountAction(target.id, "adjustment", buildJsonObject { put("note", state.note) })
            _state.update { it.copy(adjustTarget = null, note = "") }
            done("Penyesuaian kas dicatat.")
        }
    }

    fun saveVoid() {
        val state = _state.value
        val target = state.voidTarget ?: return
        if (!canSaveNote()) return
        mutator.run {
            api.cashCountAction(target.id, if (state.voidAdjustment) "void-adjustment" else "void", buildJsonObject { put("reason", state.note) })
            _state.update { it.copy(voidTarget = null, note = "") }
            done(if (state.voidAdjustment) "Penyesuaian kas di-void." else "Pencocokan kas di-void.")
        }
    }
}
