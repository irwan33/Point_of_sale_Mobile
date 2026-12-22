package com.ubykasir.pos.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// @pos/shared billing.ts dan plans.ts.
val INVOICE_STATUS_LABELS = mapOf(
    "UNPAID" to "Belum dibayar", "PENDING_VERIFICATION" to "Menunggu verifikasi", "PAID" to "Lunas", "OVERDUE" to "Jatuh tempo", "CANCELLED" to "Dibatalkan",
)
val NOTIFICATION_TYPE_LABELS = mapOf(
    "BILLING_REMINDER" to "Pengingat tagihan", "INVOICE_PAID" to "Pembayaran diterima", "INVOICE_REJECTED" to "Bukti pembayaran ditolak",
    "SUBSCRIPTION_OVERDUE" to "Langganan jatuh tempo", "SUBSCRIPTION_SUSPENDED" to "Langganan ditangguhkan", "SUBSCRIPTION_TERMINATED" to "Langganan berhenti",
    "GENERAL" to "Informasi",
)
data class SignupPlan(val code: String, val displayName: String, val price: Double)
val SIGNUP_PLANS = listOf(SignupPlan("BASIC", "Basic", 50_000.0), SignupPlan("USAHA", "Expert", 50_000.0))

/** Paket tujuan PlanSwitch: hanya bila paket saat ini salah satu paket daftar. */
fun planTargets(current: String?): List<String> =
    if (SIGNUP_PLANS.none { it.code == current }) emptyList() else SIGNUP_PLANS.map { it.code }.filter { it != current }

fun invoiceTone(status: String) = when (status) {
    "PAID" -> BadgeTone.OK
    "CANCELLED" -> BadgeTone.MUTED
    "OVERDUE" -> BadgeTone.OUT
    else -> BadgeTone.LOW
}

/** Halaman Tagihan & Langganan web (apps/web/app/app/billing/page.tsx). */
class BillingViewModel(
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
) : ViewModel() {
    private fun <T> query(key: String, fetch: suspend () -> T) = Query(viewModelScope, now = now::millis, keys = setOf("billing", key), invalidations = invalidations, fetch = fetch)
    val overview = query("billing-overview") { api.billingOverview() }
    val invoices = query("billing-invoices") { api.invoices() }
    val notifications = query("billing-notifications") { api.billingNotifications() }
    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { api.entitlements() }

    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected
    val invoice = query("billing-invoice") { api.invoice(_selected.value!!) }

    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending

    fun openInvoice(id: String?) {
        _selected.value = id
        if (id != null) invoice.reset()
    }

    fun markRead() {
        if (_pending.value) return
        _pending.value = true
        viewModelScope.launch {
            try {
                api.markNotificationsRead()
                invalidations.invalidate("billing-notifications")
            } catch (_: Exception) {
                // Web tidak menampilkan toast untuk kegagalan tandai dibaca.
            } finally {
                _pending.value = false
            }
        }
    }

    fun switchPlan(code: String) {
        if (_pending.value) return
        _pending.update { true }
        viewModelScope.launch {
            try {
                val entitlements = api.switchPlan(buildJsonObject { put("plan", code) })
                toasts.show("Paket diganti ke ${entitlements.plan.name}. Berlaku sekarang.", ToastTone.SUCCESS)
                invalidations.invalidate("*")
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _pending.value = false
            }
        }
    }
}
