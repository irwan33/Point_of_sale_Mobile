package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.core.money.jsNumberOrZero
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.jsRound
import com.ubykasir.pos.data.Purchase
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
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.time.Clock

val PURCHASE_STATUSES = listOf("UNPAID" to "Belum dibayar", "PARTIAL" to "Dibayar sebagian", "PAID" to "Lunas", "VOID" to "Void")

data class PurchaseItemDraft(val key: String, val ingredientId: String = "", val unit: String = "", val quantity: String = "1", val unitCost: String = "")
data class PurchasePay(val purchaseId: String, val date: String, val amount: String, val method: String)
data class PurchaseActions(val pay: Boolean, val refund: Boolean, val void: Boolean)

data class PurchasesState(
    val from: String,
    val to: String,
    val supplierFilter: String = "",
    val status: String = "",
    val createOpen: Boolean = false,
    val supplierId: String = "",
    val date: String,
    val reference: String = "",
    val items: List<PurchaseItemDraft>,
    val payment: PurchasePay? = null,
    val refund: PurchasePay? = null,
    val voidTarget: Purchase? = null,
    val voidReason: String = "",
    val supplierOpen: Boolean = false,
    val supplierName: String = "",
    val supplierContact: String = "",
)

/** ratio.toFixed(2) untuk rasio positif. shortcut: pembulatan setengah ke atas, bukan biner persis seperti toFixed; beda hanya di tepi x.xx5. */
private fun fixed2(value: Double): String {
    val cents = jsRound(value * 100).toLong()
    return "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}

private fun itemTotal(item: PurchaseItemDraft): Double {
    val quantity = jsNumber(item.quantity)
    val unitCost = jsNumber(item.unitCost)
    return if (quantity.isFinite() && unitCost.isFinite()) quantity * unitCost else 0.0
}

/** Pembelian Stok web (apps/web/app/app/finance/purchases/page.tsx). */
class PurchasesViewModel(
    staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "manage_purchases" in staff.permissions
    val mutator = Mutator(viewModelScope, toasts)
    /** Konfirmasi kas negatif dan harga menyimpang (window.confirm di web). */
    val confirm = CashGuard(api, today)
    private var keys = 0
    private fun newItem() = PurchaseItemDraft("item-${keys++}")

    private val _state = MutableStateFlow(today().let { PurchasesState(LocalDate(it.year, it.month, 1).toString(), it.toString(), date = it.toString(), items = listOf(newItem())) })
    val state: StateFlow<PurchasesState> = _state
    val purchases = Query(viewModelScope, now = now::millis, keys = setOf("purchases"), invalidations = invalidations) {
        _state.value.let { api.purchases(buildQuery("from" to it.from, "to" to it.to, "supplierId" to it.supplierFilter, "status" to it.status, "limit" to 100)) }
    }
    val suppliers = Query(viewModelScope, now = now::millis, keys = setOf("suppliers"), invalidations = invalidations) { api.suppliers() }
    val ingredients = Query(viewModelScope, now = now::millis, keys = setOf("ingredients"), invalidations = invalidations) { api.ingredients(200) }

    fun actions(p: Purchase): PurchaseActions {
        val voided = p.status == "VOID"
        return PurchaseActions(pay = !voided && p.remainingAmount > 0, refund = !voided && p.netPaidAmount > 0, void = !voided && p.netPaidAmount <= 0)
    }

    fun setFilter(from: String = _state.value.from, to: String = _state.value.to, supplier: String = _state.value.supplierFilter, status: String = _state.value.status) {
        _state.update { it.copy(from = from, to = to, supplierFilter = supplier, status = status) }
        purchases.reset()
    }
    fun openCreate(open: Boolean) = _state.update { it.copy(createOpen = open) }
    fun setHeader(supplierId: String = _state.value.supplierId, date: String = _state.value.date, reference: String = _state.value.reference) =
        _state.update { it.copy(supplierId = supplierId, date = date, reference = reference) }
    fun updateItem(key: String, change: (PurchaseItemDraft) -> PurchaseItemDraft) = _state.update { s -> s.copy(items = s.items.map { if (it.key == key) change(it) else it }) }
    fun selectIngredient(key: String, ingredientId: String) {
        val ingredient = ingredients.value.data?.find { it.id == ingredientId }
        updateItem(key) { it.copy(ingredientId = ingredientId, unit = ingredient?.baseUnit ?: "", unitCost = ingredient?.let { i -> jsNumberString(i.costPerBaseUnit) } ?: "") }
    }
    fun addItem() = _state.update { it.copy(items = it.items + newItem()) }
    fun removeItem(key: String) = _state.update { s -> s.copy(items = s.items.filter { it.key != key }) }
    fun draftTotal() = _state.value.items.sumOf(::itemTotal)
    fun itemTotalOf(item: PurchaseItemDraft) = itemTotal(item)

    fun openPayment(p: Purchase?) = _state.update { it.copy(payment = p?.let { PurchasePay(p.id, today().toString(), jsNumberString(p.remainingAmount), "TRANSFER") }) }
    fun setPayment(pay: PurchasePay) = _state.update { it.copy(payment = pay) }
    fun openRefund(p: Purchase?) = _state.update { it.copy(refund = p?.let { PurchasePay(p.id, today().toString(), jsNumberString(p.netPaidAmount), "TRANSFER") }) }
    fun setRefund(pay: PurchasePay) = _state.update { it.copy(refund = pay) }
    /** Web: disabled bila Number(amount) <= 0. */
    fun canSaveAmount(pay: PurchasePay?) = pay != null && !(jsNumber(pay.amount) <= 0)
    fun openVoid(p: Purchase?) = _state.update { it.copy(voidTarget = p, voidReason = "") }
    fun setVoidReason(reason: String) = _state.update { it.copy(voidReason = reason) }
    fun canSaveVoid() = _state.value.voidReason.trim().length >= 3
    fun openSupplier(open: Boolean) = _state.update { it.copy(supplierOpen = open) }
    fun setSupplierDraft(name: String, contact: String) = _state.update { it.copy(supplierName = name, supplierContact = contact) }
    fun canSaveSupplier() = _state.value.supplierName.trim().length >= 2

    private fun invalidateAll() = invalidations.invalidate("purchases", "reports", "ingredients", "products")

    fun create() {
        val s = _state.value
        val stock = ingredients.value.data.orEmpty()
        mutator.run {
            val items = s.items.map { Triple(it, jsNumber(it.quantity), jsNumber(it.unitCost)) }
            if (s.supplierId.isEmpty()) throw IllegalArgumentException("Pilih supplier.")
            if (items.any { (item) -> item.ingredientId.isEmpty() || item.unit.isEmpty() }) throw IllegalArgumentException("Lengkapi bahan dan satuan pada setiap item.")
            if (items.any { (_, qty, cost) -> !(qty > 0) || !(cost > 0) }) throw IllegalArgumentException("Jumlah dan harga satuan harus lebih dari 0.")
            val deviations = items.mapNotNull { (item, _, cost) ->
                val ingredient = stock.find { it.id == item.ingredientId } ?: return@mapNotNull null
                val factor = if (item.unit == ingredient.baseUnit) 1.0 else ingredient.units.find { it.name == item.unit }?.conversionFactor ?: 1.0
                val average = ingredient.costPerBaseUnit * factor
                if (average <= 0) return@mapNotNull null
                val ratio = cost / average
                if (ratio > 3 || ratio < 1.0 / 3) "${ingredient.name}: ${absMoney(cost)}/${item.unit} vs rata-rata ${absMoney(average)}/${item.unit} (${fixed2(ratio)}x)" else null
            }
            if (deviations.isNotEmpty() &&
                !confirm.ask("Harga satuan menyimpang dari rata-rata bahan (lebih dari 3x atau kurang dari 1/3):\n${deviations.joinToString("\n")}\n\nTetap simpan?")
            ) throw IllegalStateException("Pembelian dibatalkan karena harga menyimpang.")
            api.createPurchase(buildJsonObject {
                put("supplierId", s.supplierId); put("date", s.date)
                if (s.reference.isNotEmpty()) put("reference", s.reference)
                putJsonArray("items") {
                    items.forEach { (item, qty, cost) -> addJsonObject { put("ingredientId", item.ingredientId); put("quantity", qty); put("unit", item.unit); put("unitCost", cost) } }
                }
            })
            toasts.show("Pembelian dibuat.", ToastTone.SUCCESS)
            _state.update { it.copy(createOpen = false, items = listOf(newItem()), supplierId = "", reference = "") }
            invalidateAll()
        }
    }

    fun savePayment() {
        val p = _state.value.payment ?: return
        mutator.run {
            if (p.method == "CASH" && !confirm.confirm(jsNumberOrZero(p.amount), "pembayaran pembelian tunai", true)) throw IllegalStateException("Dibatalkan.")
            api.purchaseAction(p.purchaseId, "payments", buildJsonObject { put("date", p.date); put("amount", jsNumber(p.amount)); put("method", p.method) })
            toasts.show("Pembayaran dicatat.", ToastTone.SUCCESS)
            _state.update { it.copy(payment = null) }
            invalidateAll()
        }
    }

    fun saveRefund() {
        val p = _state.value.refund ?: return
        mutator.run {
            api.purchaseAction(p.purchaseId, "refunds", buildJsonObject { put("date", p.date); put("amount", jsNumber(p.amount)); put("method", p.method) })
            toasts.show("Pengembalian dana dicatat.", ToastTone.SUCCESS)
            _state.update { it.copy(refund = null) }
            invalidateAll()
        }
    }

    fun saveVoid() {
        val s = _state.value
        val target = s.voidTarget ?: return
        if (!canSaveVoid()) return
        mutator.run {
            api.purchaseAction(target.id, "void", buildJsonObject { put("reason", s.voidReason) })
            toasts.show("Pembelian di-void.", ToastTone.SUCCESS)
            _state.update { it.copy(voidTarget = null, voidReason = "") }
            invalidateAll()
        }
    }

    fun saveSupplier() {
        val s = _state.value
        if (!canSaveSupplier()) return
        mutator.run {
            val supplier = api.createSupplier(buildJsonObject { put("name", s.supplierName); put("contact", s.supplierContact) })
            toasts.show("Supplier ditambahkan.", ToastTone.SUCCESS)
            _state.update { it.copy(supplierOpen = false, supplierName = "", supplierContact = "", supplierId = supplier.id) }
            invalidations.invalidate("suppliers")
        }
    }
}
