package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.data.Expense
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
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.floor
import kotlin.time.Clock

// @pos/shared expenses.ts.
val EXPENSE_CATEGORIES = listOf("GAJI" to "Gaji", "SEWA" to "Sewa", "UTILITAS" to "Utilitas", "PENYUSUTAN" to "Penyusutan", "LAINNYA" to "Beban lainnya", "BELANJA_BAHAN" to "Belanja bahan")
val EXPENSE_CATEGORY_LABELS = EXPENSE_CATEGORIES.toMap()
/** Metode bayar beban, pembelian, modal: CASH/TRANSFER/LAINNYA. */
val CASH_PAYMENT_METHODS = listOf("CASH" to "Tunai", "TRANSFER" to "Transfer", "LAINNYA" to "Lainnya")

data class ExpenseDraft(val date: String, val category: String = "GAJI", val amount: String = "", val paymentMethod: String = "TRANSFER", val description: String = "")

data class ExpensesState(
    val from: String,
    val to: String,
    val category: String = "",
    val createOpen: Boolean = false,
    val draft: ExpenseDraft,
    val voidTarget: Expense? = null,
    val voidReason: String = "",
    val saving: Boolean = false,
)

internal fun isWholePositive(value: Double) = value.isFinite() && value == floor(value) && value > 0

/** Beban Operasional web (apps/web/app/app/finance/expenses/page.tsx). */
class ExpensesViewModel(
    private val staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "manage_expenses" in staff.permissions
    val cashGuard = CashGuard(api, today)

    private val _state = MutableStateFlow(today().let { ExpensesState(from = LocalDate(it.year, it.month, 1).toString(), to = it.toString(), draft = ExpenseDraft(it.toString())) })
    val state: StateFlow<ExpensesState> = _state

    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { api.entitlements() }
    val expenses = Query(viewModelScope, now = now::millis, keys = setOf("expenses"), invalidations = invalidations) {
        _state.value.let { api.expenses(buildQuery("from" to it.from, "to" to it.to, "category" to it.category, "limit" to 100)) }
    }

    private fun hasFeature(code: String) = entitlements.value.data?.features?.get(code) == true

    /** Belanja bahan hanya untuk paket tanpa modul Pembelian. */
    fun categories() = EXPENSE_CATEGORIES.map { it.first }.filter { it != "BELANJA_BAHAN" || (entitlements.value.data != null && !hasFeature("buy")) }
    fun activeTotal() = expenses.value.data?.totals.orEmpty().sumOf { it.amount }

    fun canVoid(expense: Expense): Boolean {
        val old = runCatching { LocalDate.parse(expense.date) < today().minus(7, DateTimeUnit.DAY) }.getOrDefault(false)
        return expense.voidedAt == null && (staff.role == "OWNER" || !old)
    }

    fun setFilter(from: String = _state.value.from, to: String = _state.value.to, category: String = _state.value.category) {
        _state.update { it.copy(from = from, to = to, category = category) }
        expenses.reset()
    }
    fun openCreate(open: Boolean) = _state.update { it.copy(createOpen = open) }
    fun setDraft(draft: ExpenseDraft) = _state.update { it.copy(draft = draft) }
    fun openVoid(expense: Expense?) = _state.update { it.copy(voidTarget = expense, voidReason = "") }
    fun setVoidReason(reason: String) = _state.update { it.copy(voidReason = reason) }
    fun canSaveVoid() = _state.value.run { !saving && voidReason.trim().length >= 3 }

    private fun mutate(block: suspend () -> Unit) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun create() {
        val draft = _state.value.draft
        mutate {
            val amount = jsNumber(draft.amount)
            if (!isWholePositive(amount)) throw IllegalArgumentException("Nominal harus bilangan bulat lebih dari 0.")
            if (draft.paymentMethod == "CASH" && !cashGuard.confirm(amount, "beban tunai", hasFeature("bal"))) throw IllegalStateException("Dibatalkan.")
            api.createExpense(buildJsonObject {
                put("date", draft.date); put("category", draft.category); put("amount", amount.toLong())
                put("paymentMethod", draft.paymentMethod); put("description", draft.description)
            })
            toasts.show("Beban dicatat.", ToastTone.SUCCESS)
            _state.update { it.copy(createOpen = false, draft = ExpenseDraft(today().toString())) }
            invalidations.invalidate("expenses", "reports")
        }
    }

    fun saveVoid() {
        val state = _state.value
        val target = state.voidTarget ?: return
        if (!canSaveVoid()) return
        mutate {
            api.voidExpense(target.id, buildJsonObject { put("reason", state.voidReason) })
            toasts.show("Beban di-void.", ToastTone.SUCCESS)
            _state.update { it.copy(voidTarget = null, voidReason = "") }
            invalidations.invalidate("expenses", "reports")
        }
    }
}
