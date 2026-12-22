package com.ubykasir.pos.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.model.visibleTabs
import com.ubykasir.pos.data.AccountAuth
import com.ubykasir.pos.data.ApiConfig
import com.ubykasir.pos.data.DashboardServiceRequest
import com.ubykasir.pos.data.OfflineStore
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.data.devicePushToken
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Path web per tab (staff-shell.tsx TAB_PATHS), untuk tab yang belum diport (keputusan pemilik no. 13). */
val TAB_PATHS = mapOf(
    "home" to "/app/home", "pos" to "/app/pos", "orders" to "/app/orders", "kds" to "/app/kds", "inv" to "/app/inventory",
    "prod" to "/app/products", "tables" to "/app/tables", "web" to "/app/website", "rep" to "/app/reports",
    "bill" to "/app/billing", "fin" to "/app/finance", "set" to "/app/settings",
)

/** Tab yang sudah punya layar native; tab lain dibuka di web. */
val NATIVE_TABS = setOf("home", "pos", "orders", "kds", "inv", "prod", "tables", "web", "rep", "bill", "fin", "set")

fun webUrl(slug: String, path: String) = "https://$slug.${ApiConfig.BASE_DOMAIN}$path"

/** Slug toko yang sedang dibuka, untuk tautan ke versi web. */
val LocalStoreSlug = androidx.compose.runtime.staticCompositionLocalOf { "" }

/** staff-shell.tsx dan switch-tenant-button.tsx. */
class ShellViewModel(
    private val staff: StaffDto,
    private val api: PosApi,
    private val accountAuth: AccountAuth,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val toasts: Toasts? = null,
    private val pushToken: suspend () -> Pair<String, String>? = ::devicePushToken,
    val offline: OfflineStore? = null,
) : ViewModel() {
    val store = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("store"), invalidations = invalidations) {
        // Offline: nama toko dan tab mengikuti data terakhir tenant ini (cache yang sama dengan Kasir).
        offline?.cached("store", com.ubykasir.pos.data.StoreDto.serializer()) { api.store() } ?: api.store()
    }
    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) {
        offline?.cached("entitlements", com.ubykasir.pos.data.Entitlements.serializer()) { api.entitlements() } ?: api.entitlements()
    }

    private val dashboardRole = staff.role == "OWNER" || staff.role == "MANAGER"
    val linkedAccount = Query(viewModelScope, staleMs = 60_000, now = now::millis) { dashboardRole && api.hasLinkedAccount() }

    fun tabs(features: Map<String, Boolean>?): List<String> = visibleTabs(staff.role, staff.permissions, features)

    /** Panggil pelayan / minta bill dari QR meja: semua peran kecuali Dapur, hanya bila toko punya fitur QR. */
    fun watchesServiceCalls(features: Map<String, Boolean>?): Boolean = staff.role != "KITCHEN" && features?.get("qr") == true

    val serviceCalls = Query(viewModelScope, intervalMs = 10_000, now = now::millis, keys = setOf("service-requests"), invalidations = invalidations) { api.serviceRequests() }
    private val seenCalls = mutableSetOf<String>()

    /** true bila ada panggilan yang belum pernah terlihat di perangkat ini (bunyi sekali per panggilan). */
    fun takeNewCalls(calls: List<DashboardServiceRequest>): Boolean = calls.map { it.id }.filter(seenCalls::add).isNotEmpty()

    /** Push hanya untuk peran yang dipantau; peran lain melepas token agar perangkat bersama tidak ikut berbunyi. */
    fun syncPush(watch: Boolean) {
        viewModelScope.launch {
            runCatching {
                val (token, platform) = pushToken() ?: return@launch
                if (watch) api.registerPushToken(token, platform) else api.removePushToken(token)
            }
        }
    }

    /** Lepas token push dulu (selagi sesi masih berlaku), lalu keluar walau gagal. */
    fun logout(onLogout: () -> Unit) {
        viewModelScope.launch {
            runCatching { withTimeoutOrNull(3_000) { pushToken()?.let { api.removePushToken(it.first) } } }
            onLogout()
        }
    }

    fun serveCall(id: String) {
        viewModelScope.launch {
            try {
                api.serveRequest(id)
                toasts?.show("Permintaan meja dilayani.", ToastTone.SUCCESS)
                invalidations.invalidate("service-requests", "dashboard", "tables")
            } catch (error: Exception) {
                toasts?.show(apiErrorMessage(error), ToastTone.ERROR)
            }
        }
    }

    private val _switching = MutableStateFlow(false)
    val switching: StateFlow<Boolean> = _switching
    private val _switchError = MutableStateFlow("")
    val switchError: StateFlow<String> = _switchError

    /** "Ganti usaha": URL dari /auth/switch dibuka di domain pusat, lalu pemilih usaha ditampilkan. */
    fun switchTenant(onReady: () -> Unit) {
        if (_switching.value) return
        _switching.value = true
        _switchError.value = ""
        viewModelScope.launch {
            try {
                accountAuth.resume(api.switchTenant())
                onReady()
            } catch (error: Exception) {
                _switchError.value = apiErrorMessage(error)
            } finally {
                _switching.value = false
            }
        }
    }
}
