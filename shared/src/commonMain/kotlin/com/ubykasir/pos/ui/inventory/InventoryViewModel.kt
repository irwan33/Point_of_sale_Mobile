package com.ubykasir.pos.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.core.money.jsNumberOrZero
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.jsonNumber
import com.ubykasir.pos.data.Ingredient
import com.ubykasir.pos.data.PosApi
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
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

// Konstanta @pos/shared (packages/shared/src/constants/stock.ts).
val STOCK_MOVEMENT_TYPE_LABELS = linkedMapOf(
    "OPENING" to "Saldo awal",
    "OPENING_BALANCE" to "Saldo awal berbasis nilai",
    "PURCHASE" to "Stok masuk",
    "CONSUMPTION" to "Pemakaian pesanan",
    "WASTE" to "Waste",
    "ADJUSTMENT" to "Penyesuaian",
    "RESERVE" to "Reservasi",
    "RELEASE" to "Pelepasan reservasi",
    "REVERSAL" to "Pengembalian",
)
val WASTE_REASONS = listOf("Tumpah", "Kedaluwarsa", "Rusak", "Lainnya")

data class RestockForm(val ingredientId: String = "", val quantity: String = "", val unitId: String = "", val purchasePrice: String = "", val note: String = "Stok masuk")
data class AdjustmentForm(val ingredientId: String = "", val newPhysicalStock: String = "", val reason: String = "")
data class WasteForm(val ingredientId: String = "", val quantity: String = "", val reason: String = WASTE_REASONS[0], val note: String = "")
data class BoundsForm(val ingredient: Ingredient? = null, val costPerBaseUnit: String = "", val minCostPerBaseUnit: String = "", val maxCostPerBaseUnit: String = "")
data class NewIngredientForm(
    val name: String = "",
    val baseUnit: String = "g",
    val costPerBaseUnit: String = "0",
    val minStock: String = "0",
    val initialStock: String = "0",
    val purchaseUnitName: String = "",
    val purchaseUnitFactor: String = "",
)

enum class InventoryModal { RESTOCK, ADJUSTMENT, WASTE, NEW, BOUNDS }

data class InventoryState(
    val tab: String = "bahan",
    val mode: InventoryModal? = null,
    val restock: RestockForm = RestockForm(),
    val adjustment: AdjustmentForm = AdjustmentForm(),
    val waste: WasteForm = WasteForm(),
    val newIngredient: NewIngredientForm = NewIngredientForm(),
    val bounds: BoundsForm = BoundsForm(),
    val logType: String = "",
    val logIngredient: String = "",
    val saving: Boolean = false,
)

data class InventoryKpis(val total: Int, val low: Int, val out: Int, val reserved: Int)

fun inventoryKpis(items: List<Ingredient>) = InventoryKpis(
    total = items.size,
    low = items.count { it.status == "LOW" },
    out = items.count { it.status == "OUT" },
    reserved = items.count { it.reservedStock > 0 },
)

/** Halaman Inventori web (apps/web/app/app/inventory/page.tsx): bahan, riwayat stok, dan lima form. */
class InventoryViewModel(
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
) : ViewModel() {
    private val _state = MutableStateFlow(InventoryState())
    val state: StateFlow<InventoryState> = _state

    val ingredients = Query(viewModelScope, now = now::millis, keys = setOf("ingredients"), invalidations = invalidations) { api.ingredients() }
    val movements = Query(viewModelScope, now = now::millis, keys = setOf("stock-movements"), invalidations = invalidations) {
        _state.value.let { api.stockMovements(buildQuery("limit" to 100, "type" to it.logType.ifEmpty { null }, "ingredientId" to it.logIngredient.ifEmpty { null })) }
    }

    private val items get() = ingredients.value.data.orEmpty()

    fun setTab(tab: String) = _state.update { it.copy(tab = tab) }
    fun setLogFilter(type: String = _state.value.logType, ingredientId: String = _state.value.logIngredient) {
        _state.update { it.copy(logType = type, logIngredient = ingredientId) }
        movements.reset()
    }

    fun close() = _state.update { it.copy(mode = null) }
    fun openRestock(ingredient: Ingredient? = null) =
        _state.update { it.copy(mode = InventoryModal.RESTOCK, restock = RestockForm(ingredientId = (ingredient ?: items.firstOrNull())?.id.orEmpty())) }
    fun openAdjustment(ingredient: Ingredient? = null) = (ingredient ?: items.firstOrNull()).let { selected ->
        _state.update { it.copy(mode = InventoryModal.ADJUSTMENT, adjustment = AdjustmentForm(selected?.id.orEmpty(), selected?.let { s -> jsNumberString(s.currentStock) }.orEmpty())) }
    }
    fun openWaste(ingredient: Ingredient? = null) =
        _state.update { it.copy(mode = InventoryModal.WASTE, waste = WasteForm(ingredientId = (ingredient ?: items.firstOrNull())?.id.orEmpty())) }
    fun openNew() = _state.update { it.copy(mode = InventoryModal.NEW) }
    fun openBounds(ingredient: Ingredient) = _state.update {
        it.copy(
            mode = InventoryModal.BOUNDS,
            bounds = BoundsForm(
                ingredient,
                jsNumberString(ingredient.costPerBaseUnit),
                ingredient.minCostPerBaseUnit?.let(::jsNumberString).orEmpty(),
                ingredient.maxCostPerBaseUnit?.let(::jsNumberString).orEmpty(),
            ),
        )
    }

    fun setRestock(form: RestockForm) = _state.update { it.copy(restock = form) }
    fun setAdjustment(form: AdjustmentForm) = _state.update { it.copy(adjustment = form) }
    fun setWaste(form: WasteForm) = _state.update { it.copy(waste = form) }
    fun setBounds(form: BoundsForm) = _state.update { it.copy(bounds = form) }
    fun setNewIngredient(form: NewIngredientForm) = _state.update { it.copy(newIngredient = form) }

    /** Pemilih bahan di Penyesuaian ikut mengisi hitungan fisik dari stok bahan itu. */
    fun pickAdjustmentIngredient(id: String) = setAdjustment(
        _state.value.adjustment.copy(ingredientId = id, newPhysicalStock = items.firstOrNull { it.id == id }?.let { jsNumberString(it.currentStock) }.orEmpty()),
    )

    fun canSave(state: InventoryState = _state.value): Boolean = !state.saving && when (state.mode) {
        InventoryModal.RESTOCK -> state.restock.run { ingredientId.isNotEmpty() && quantity.isNotEmpty() && jsNumber(purchasePrice) > 0 }
        InventoryModal.ADJUSTMENT -> state.adjustment.run { ingredientId.isNotEmpty() && reason.isNotEmpty() }
        InventoryModal.WASTE -> state.waste.run { ingredientId.isNotEmpty() && quantity.isNotEmpty() }
        InventoryModal.BOUNDS -> state.bounds.ingredient != null
        InventoryModal.NEW -> state.newIngredient.name.isNotEmpty()
        null -> false
    }

    fun save() {
        val state = _state.value
        val mode = state.mode ?: return
        if (!canSave(state)) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val success = when (mode) {
                    InventoryModal.RESTOCK -> state.restock.run {
                        api.ingredientAction(ingredientId, "restock", buildJsonObject {
                            put("quantity", jsonNumber(quantity))
                            if (unitId.isNotEmpty()) put("unitId", unitId)
                            if (purchasePrice.isNotEmpty()) put("purchasePrice", jsonNumber(purchasePrice))
                            put("note", note.ifEmpty { "Stok masuk" })
                        })
                        _state.update { it.copy(restock = RestockForm()) }
                        "Stok masuk dicatat."
                    }
                    InventoryModal.ADJUSTMENT -> state.adjustment.run {
                        api.ingredientAction(ingredientId, "adjustment", buildJsonObject {
                            put("newPhysicalStock", jsonNumber(newPhysicalStock))
                            put("reason", reason)
                        })
                        _state.update { it.copy(adjustment = AdjustmentForm()) }
                        "Penyesuaian stok dicatat."
                    }
                    InventoryModal.WASTE -> state.waste.run {
                        api.ingredientAction(ingredientId, "waste", buildJsonObject {
                            put("quantity", jsonNumber(quantity))
                            put("reason", reason)
                            put("note", note)
                        })
                        _state.update { it.copy(waste = WasteForm()) }
                        "Waste dicatat."
                    }
                    InventoryModal.BOUNDS -> state.bounds.run {
                        api.updateIngredient(ingredient!!.id, buildJsonObject {
                            put("costPerBaseUnit", jsNumberOrZero(costPerBaseUnit))
                            put("minCostPerBaseUnit", if (minCostPerBaseUnit.isBlank()) null else jsonNumber(minCostPerBaseUnit.trim()))
                            put("maxCostPerBaseUnit", if (maxCostPerBaseUnit.isBlank()) null else jsonNumber(maxCostPerBaseUnit.trim()))
                        })
                        _state.update { it.copy(bounds = BoundsForm()) }
                        "Batas biaya bahan disimpan."
                    }
                    InventoryModal.NEW -> state.newIngredient.run {
                        val factor = jsNumber(purchaseUnitFactor)
                        api.createIngredient(buildJsonObject {
                            put("name", name)
                            put("baseUnit", baseUnit)
                            put("costPerBaseUnit", jsNumberOrZero(costPerBaseUnit))
                            put("minStock", jsNumberOrZero(minStock))
                            put("initialStock", jsNumberOrZero(initialStock))
                            putJsonArray("purchaseUnits") {
                                if (purchaseUnitName.isNotEmpty() && factor > 0) addJsonObject {
                                    put("name", purchaseUnitName)
                                    put("conversionFactor", factor)
                                }
                            }
                        })
                        _state.update { it.copy(newIngredient = NewIngredientForm()) }
                        "Bahan baru ditambahkan."
                    }
                }
                toasts.show(success, ToastTone.SUCCESS)
                _state.update { it.copy(mode = null) }
                invalidations.invalidate("ingredients", "stock-movements", "products", "dashboard")
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
