package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.core.money.jsNumberOrZero
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.Loan
import com.ubykasir.pos.data.LoanInstallment
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.math.abs
import kotlin.time.Clock

data class LoanDraft(
    val lender: String = "",
    val principal: String = "",
    val disbursementDate: String,
    val annualRatePercent: String = "0",
    val tenorMonths: String = "12",
    val installmentMethod: String = "POKOK_TETAP",
    val accrueInterest: Boolean = false,
)

data class LoanPayment(val loanId: String, val installmentId: String?, val date: String, val principalAmount: String, val interestAmount: String, val method: String)
data class ScheduleRow(val id: String, val dueDate: String, val principalAmount: String, val interestAmount: String)

data class LoansState(
    val createOpen: Boolean = false,
    val draft: LoanDraft,
    val payment: LoanPayment? = null,
    val scheduleTarget: Loan? = null,
    val scheduleRows: List<ScheduleRow> = emptyList(),
    val voidTarget: Loan? = null,
    val voidReason: String = "",
)

/** Utang Bank / Leasing web (apps/web/app/app/finance/loans/page.tsx). */
class LoansViewModel(
    staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions
    val canWrite = staff.role == "OWNER" && "manage_loans" in staff.permissions
    val mutator = Mutator(viewModelScope, toasts)
    val cashGuard = CashGuard(api, today)
    private var newRows = 0

    private val _state = MutableStateFlow(LoansState(draft = LoanDraft(disbursementDate = today().toString())))
    val state: StateFlow<LoansState> = _state
    val loans = Query(viewModelScope, now = now::millis, keys = setOf("loans"), invalidations = invalidations) { api.loans("?limit=100") }

    fun canEditSchedule(loan: Loan) = loan.payments.isEmpty() && loan.installments.isNotEmpty()

    fun openCreate(open: Boolean) = _state.update { it.copy(createOpen = open) }
    fun setDraft(draft: LoanDraft) = _state.update { it.copy(draft = draft) }

    fun payLoan(loan: Loan) = _state.update { it.copy(payment = LoanPayment(loan.id, null, today().toString(), jsNumberString(loan.outstandingPrincipal), "0", "TRANSFER")) }
    fun payInstallment(loan: Loan, item: LoanInstallment) = _state.update {
        it.copy(payment = LoanPayment(loan.id, item.id, today().toString(), jsNumberString(item.principalAmount), jsNumberString(item.interestAmount), "TRANSFER"))
    }
    fun setPayment(payment: LoanPayment?) = _state.update { it.copy(payment = payment) }
    /** Web: disabled bila Number(pokok) + Number(bunga) <= 0 (NaN tidak menonaktifkan). */
    fun canPay() = _state.value.payment?.let { !(jsNumber(it.principalAmount) + jsNumber(it.interestAmount) <= 0) } ?: false

    fun editSchedule(loan: Loan?) = _state.update {
        it.copy(scheduleTarget = loan, scheduleRows = loan?.installments.orEmpty().map { i ->
            ScheduleRow(i.id, i.dueDate, jsNumberString(i.principalAmount), jsNumberString(i.interestAmount))
        })
    }
    fun setRow(index: Int, row: ScheduleRow) = _state.update { s -> s.copy(scheduleRows = s.scheduleRows.mapIndexed { i, r -> if (i == index) row else r }) }
    fun removeRow(index: Int) = _state.update { s -> s.copy(scheduleRows = s.scheduleRows.filterIndexed { i, _ -> i != index }) }
    fun addRow() = _state.update { it.copy(scheduleRows = it.scheduleRows + ScheduleRow("new-${newRows++}", today().toString(), "0", "0")) }
    fun scheduleTotal() = _state.value.scheduleRows.sumOf { jsNumberOrZero(it.principalAmount) }
    fun canSaveSchedule() = _state.value.let { s -> s.scheduleRows.isNotEmpty() && s.scheduleTarget != null && abs(scheduleTotal() - s.scheduleTarget.principal) <= 0.01 }

    fun openVoid(loan: Loan?) = _state.update { it.copy(voidTarget = loan, voidReason = "") }
    fun setVoidReason(reason: String) = _state.update { it.copy(voidReason = reason) }
    fun canSaveVoid() = _state.value.voidReason.trim().length >= 3

    private fun done(message: String) {
        toasts.show(message, ToastTone.SUCCESS)
        invalidations.invalidate("loans", "fixed-assets", "reports")
    }

    fun create() {
        val d = _state.value.draft
        mutator.run {
            val principal = jsNumber(d.principal)
            val tenor = jsNumber(d.tenorMonths)
            if (!(principal > 0) || !(tenor > 0)) throw IllegalArgumentException("Pokok dan tenor harus valid.")
            api.createLoan(buildJsonObject {
                put("lender", d.lender); put("principal", principal); put("disbursementDate", d.disbursementDate)
                put("annualRatePercent", jsNumberOrZero(d.annualRatePercent)); put("tenorMonths", tenor)
                put("installmentMethod", d.installmentMethod); put("accrueInterest", d.accrueInterest)
            })
            _state.update { it.copy(createOpen = false, draft = LoanDraft(disbursementDate = today().toString())) }
            done("Pinjaman dicatat.")
        }
    }

    fun pay() {
        val p = _state.value.payment ?: return
        mutator.run {
            val principal = jsNumberOrZero(p.principalAmount)
            val interest = jsNumberOrZero(p.interestAmount)
            if (p.method == "CASH" && !cashGuard.confirm(principal + interest, "pembayaran pinjaman tunai", true)) throw IllegalStateException("Dibatalkan.")
            api.loanAction(p.loanId, "payments", buildJsonObject {
                put("date", p.date); put("principalAmount", principal); put("interestAmount", interest); put("method", p.method)
                p.installmentId?.let { put("installmentId", it) }
            })
            _state.update { it.copy(payment = null) }
            done("Pembayaran pinjaman dicatat.")
        }
    }

    fun saveSchedule() {
        val s = _state.value
        val target = s.scheduleTarget ?: return
        if (!canSaveSchedule()) return
        mutator.run {
            api.loanAction(target.id, "installments", buildJsonObject {
                putJsonArray("installments") {
                    s.scheduleRows.forEach { r ->
                        addJsonObject { put("dueDate", r.dueDate); put("principalAmount", jsNumberOrZero(r.principalAmount)); put("interestAmount", jsNumberOrZero(r.interestAmount)) }
                    }
                }
            }, HttpMethod.Put)
            _state.update { it.copy(scheduleTarget = null, scheduleRows = emptyList()) }
            done("Jadwal angsuran diperbarui.")
        }
    }

    fun saveVoid() {
        val s = _state.value
        val target = s.voidTarget ?: return
        if (!canSaveVoid()) return
        mutator.run {
            api.loanAction(target.id, "void", buildJsonObject { put("reason", s.voidReason) })
            _state.update { it.copy(voidTarget = null, voidReason = "") }
            done("Pinjaman di-void.")
        }
    }
}
