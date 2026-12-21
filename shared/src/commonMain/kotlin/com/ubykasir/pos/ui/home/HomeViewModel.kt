package com.ubykasir.pos.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.data.DashboardData
import com.ubykasir.pos.data.Entitlements
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.Session
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Jumlah per tab ringkas Beranda (home/page.tsx tabCounts). */
fun homeTabCounts(data: DashboardData?): Map<String, Int> = mapOf(
    "pesanan" to (data?.pendingOrders?.size?.takeIf { it > 0 } ?: data?.activeOrders?.size ?: 0),
    "meja" to (data?.serviceRequests?.size ?: 0),
    "stok" to (data?.lowIngredients?.size ?: 0),
    "produk" to (data?.badProducts?.size ?: 0),
)

data class OnboardingStep(val key: String, val label: String, val path: String, val done: Boolean)

/** onboarding-card.tsx: null = kartu tidak tampil (belum siap atau semua langkah selesai). */
fun onboardingSteps(
    inventory: Boolean,
    products: List<ProductDto>,
    ingredients: List<com.ubykasir.pos.data.IngredientSummary>?,
    categoryCount: Int?,
    expenseCount: Int?,
): List<OnboardingStep>? {
    val steps = if (inventory) {
        listOf(
            OnboardingStep("bahan", "Tambah bahan", "/app/inventory", ingredients.orEmpty().isNotEmpty()),
            OnboardingStep("menu", "Buat menu", "/app/products", products.isNotEmpty()),
            OnboardingStep("resep", "Isi resep", "/app/products", products.any { it.recipe.isNotEmpty() }),
            OnboardingStep("stok", "Catat stok awal", "/app/inventory", ingredients.orEmpty().any { it.currentStock > 0 }),
        )
    } else {
        listOf(
            OnboardingStep("kategori", "Buat kategori", "/app/products", (categoryCount ?: 0) > 0),
            OnboardingStep("menu", "Buat menu", "/app/products", products.isNotEmpty()),
            OnboardingStep("hpp", "Isi HPP menu", "/app/products", products.isNotEmpty() && products.all { it.costPrice != null }),
            OnboardingStep("biaya", "Catat biaya operasional", "/app/finance/expenses", (expenseCount ?: 0) > 0),
        )
    }
    return steps.takeUnless { list -> list.all { it.done } }
}

/** Halaman Beranda (home/page.tsx, RevenueOverview, OnboardingCard, BusinessesOverview). */
class HomeViewModel(
    private val staff: StaffDto,
    private val api: PosApi,
    private val session: Session,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
) : ViewModel() {
    private fun <T> query(key: String, intervalMs: Long? = null, staleMs: Long = 10_000, fetch: suspend () -> T) =
        Query(viewModelScope, intervalMs = intervalMs, staleMs = staleMs, now = now::millis, keys = setOf(key), invalidations = invalidations, fetch = fetch)

    val dashboard = query("dashboard", intervalMs = 15_000) { api.dashboard() }
    val revenue = query("dashboard", intervalMs = 60_000) { api.revenue() }
    val businesses = query("dashboard", intervalMs = 60_000) { api.businesses() }
    val entitlements = query("entitlements", staleMs = 30_000) { api.entitlements() }

    /** Tab "Meja" di tampilan Tab ringkas (hanya dimuat saat tab itu tampil). */
    val tables = query("tables") { api.tables(activeOnly = false) }

    // shortcut: tanggal hari ini dari zona waktu perangkat, bukan zona toko (sama dengan web).
    val topProducts = query("reports", staleMs = 60_000) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        api.topProducts(today, today)
    }

    // Kartu langkah awal hanya untuk pemilik; query disesuaikan fitur stok bahan ('inv').
    private fun inventory(e: Entitlements) = e.features["inv"] == true
    val onboardingProducts = query("products") { api.onboardingProducts() }
    val onboardingCategories = query("categories") { requireEntitlements().let { if (inventory(it)) null else api.onboardingCategories().size } }
    val onboardingExpenses = query("expenses") { requireEntitlements().let { if (inventory(it)) null else api.onboardingExpenses().items.size } }
    val onboardingIngredients = query("ingredients") { requireEntitlements().let { if (inventory(it)) api.onboardingIngredients() else null } }

    private suspend fun requireEntitlements(): Entitlements = entitlements.value.data ?: api.entitlements()

    val showOnboarding: Boolean get() = staff.role == "OWNER"

    /** `pos.homeView`; nilai tak dikenal diabaikan, bawaan FOKUS. */
    val variant: StateFlow<String> = session.homeView
        .map { stored -> stored?.takeIf { it in Domain.HOME_VIEWS } ?: "FOKUS" }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "FOKUS")

    fun changeVariant(next: String) {
        viewModelScope.launch { session.setHomeView(next) }
    }

    private val _tab = MutableStateFlow("pesanan")
    val tab: StateFlow<String> = _tab
    fun setTab(value: String) {
        _tab.value = value
    }

    private val _selectedOrder = MutableStateFlow<String?>(null)
    val selectedOrder: StateFlow<String?> = _selectedOrder
    fun selectOrder(orderNo: String?) {
        _selectedOrder.value = orderNo
    }

    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending

    private fun mutate(success: String, vararg keys: String, block: suspend () -> Unit) {
        _pending.value = true
        viewModelScope.launch {
            try {
                block()
                toasts.show(success, ToastTone.SUCCESS)
                invalidations.invalidate(*keys)
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _pending.value = false
            }
        }
    }

    fun advance(orderNo: String, target: String) =
        mutate("Status pesanan diperbarui.", "dashboard", "orders", "tables") { api.updateStatus(orderNo, target) }

    fun confirm(order: OrderDto) =
        mutate("Pesanan dikonfirmasi. Stok dikonsumsi.", "dashboard", "orders", "tables", "products", "ingredients") { api.confirm(order.orderNo) }

    fun serve(requestId: String) =
        mutate("Permintaan meja dilayani.", "dashboard", "tables", "service-requests") { api.serveRequest(requestId) }
}
