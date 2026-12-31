package com.ubykasir.pos.ui.products

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.core.money.jsNumberOrZero
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.jsonNumber
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.math.floor

val PRODUCT_CHANNELS = listOf("POS", "QR", "WEB")
private val CHANNEL_FEATURES = mapOf("QR" to "qr", "WEB" to "web")

data class ProductForm(
    val name: String = "",
    val description: String = "",
    val categoryId: String = "",
    val price: String = "",
    val imageUrl: String = "",
    val costPrice: String = "",
    val stockQty: String = "",
)

/** Filter daftar Produk: aktif (bawaan) atau nonaktif (dihapus/dinonaktifkan). */
enum class ProductView { ACTIVE, INACTIVE }

data class RecipeRow(val ingredientId: String, val quantity: String)

data class ProductsState(
    val imageUploading: Boolean = false,
    val newOpen: Boolean = false,
    val categoryOpen: Boolean = false,
    val categoryName: String = "",
    val categorySortOrder: String = "0",
    val productForm: ProductForm = ProductForm(),
    val editProduct: ProductDto? = null,
    val editForm: ProductForm = ProductForm(),
    val deleteProduct: ProductDto? = null,
    val purgeProduct: ProductDto? = null,
    val view: ProductView = ProductView.ACTIVE,
    val recipeProduct: ProductDto? = null,
    val recipeTracked: Boolean = true,
    val recipeRows: List<RecipeRow> = emptyList(),
    val saving: Boolean = false,
    /** Detail menu (P-012) yang sedang terbuka di tab ini; null = daftar. */
    val detailId: String? = null,
)

/** `value !== '' && Number.isInteger(Number(value)) && Number(value) >= 0`. */
fun validQty(value: String): Boolean = jsNumber(value).let { value.isNotEmpty() && it.isFinite() && it == floor(it) && it >= 0 }

/** Halaman Produk & HPP web (apps/web/app/app/products/page.tsx). */
class ProductsViewModel(
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
) : ViewModel() {
    private val _state = MutableStateFlow(ProductsState())
    val state: StateFlow<ProductsState> = _state

    private fun <T> query(key: String, fetch: suspend () -> T) = Query(viewModelScope, now = now::millis, keys = setOf(key), invalidations = invalidations, fetch = fetch)
    val products = query("products") { api.manageProducts() }
    val categories = query("categories") { api.categories() }
    val ingredients = query("ingredients") { api.ingredients() }
    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { api.entitlements() }

    fun hasFeature(code: String) = entitlements.value.data?.features?.get(code) == true
    fun hppEnabled() = hasFeature("hpp")
    /** Paket tanpa Inventori (BASIC): HPP manual per produk, tanpa resep. */
    fun manualHpp() = entitlements.value.data != null && !hasFeature("inv")
    fun channels() = PRODUCT_CHANNELS.filter { channel -> CHANNEL_FEATURES[channel]?.let(::hasFeature) ?: true }
    fun visibleProducts() = products.value.data.orEmpty().filter { it.isActive == (_state.value.view == ProductView.ACTIVE) }
    fun activeCount() = products.value.data.orEmpty().count { it.isActive }
    fun inactiveCount() = products.value.data.orEmpty().count { !it.isActive }
    fun setView(view: ProductView) = _state.update { it.copy(view = view) }

    /** canManageModifiers web: Expert (fitur mod) + izin manage_products; selain itu sel Produk tidak bisa diketuk. */
    fun canOpenDetail(staff: com.ubykasir.pos.data.StaffDto) = hasFeature("mod") && "manage_products" in staff.permissions
    fun openDetail(staff: com.ubykasir.pos.data.StaffDto, productId: String) {
        if (canOpenDetail(staff)) _state.update { it.copy(detailId = productId) }
    }
    fun closeDetail() = _state.update { it.copy(detailId = null) }

    private fun invalidateProducts() = invalidations.invalidate("products", "dashboard", "ingredients")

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

    fun toggleChannel(product: ProductDto, channel: String, checked: Boolean) = viewModelScope.launch {
        try {
            val channels = PRODUCT_CHANNELS.filter { if (it == channel) checked else product.publishedChannels[it] == true }
            api.setProductChannels(product.id, buildJsonObject { putJsonArray("channels") { channels.forEach { add(it) } } })
            toasts.show("Publikasi produk diperbarui.", ToastTone.SUCCESS)
            invalidateProducts()
        } catch (error: Exception) {
            toasts.show(apiErrorMessage(error), ToastTone.ERROR)
        }
    }

    // Kategori.
    fun openCategory(open: Boolean) = _state.update { it.copy(categoryOpen = open) }
    fun setCategoryName(value: String) = _state.update { it.copy(categoryName = value) }
    fun setCategorySortOrder(value: String) = _state.update { it.copy(categorySortOrder = value) }
    fun canCreateCategory() = !_state.value.saving && _state.value.categoryName.trim().isNotEmpty()
    fun createCategory() {
        if (!canCreateCategory()) return
        val state = _state.value
        mutate {
            val category = api.createCategory(buildJsonObject {
                put("name", state.categoryName)
                put("sortOrder", jsNumberOrZero(state.categorySortOrder))
            })
            toasts.show("Kategori ${category.name} ditambahkan.", ToastTone.SUCCESS)
            _state.update { it.copy(productForm = it.productForm.copy(categoryId = category.id), categoryOpen = false, categoryName = "", categorySortOrder = "0") }
            invalidations.invalidate("categories")
        }
    }

    // Produk baru.
    fun openNew() {
        val categories = categories.value.data.orEmpty()
        val current = categories.firstOrNull { it.id == _state.value.productForm.categoryId }
        _state.update { it.copy(newOpen = true, productForm = ProductForm(categoryId = current?.id ?: categories.firstOrNull()?.id.orEmpty())) }
    }
    fun closeNew() = _state.update { it.copy(newOpen = false) }
    fun setProductForm(form: ProductForm) = _state.update { it.copy(productForm = form) }

    /** Unggah JPEG dari pemilih foto; hasilnya masuk ke form yang sedang terbuka (edit atau produk baru). */
    fun uploadImage(jpeg: ByteArray) {
        viewModelScope.launch {
            _state.update { it.copy(imageUploading = true) }
            try {
                val url = api.uploadProductImage(jpeg)
                _state.update { s -> if (s.editProduct != null) s.copy(editForm = s.editForm.copy(imageUrl = url)) else s.copy(productForm = s.productForm.copy(imageUrl = url)) }
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(imageUploading = false) }
            }
        }
    }
    fun canCreate(): Boolean = _state.value.run {
        !saving && !imageUploading && productForm.name.isNotEmpty() && productForm.categoryId.isNotEmpty() && jsNumber(productForm.price) > 0 && !(manualHpp() && !validQty(productForm.stockQty))
    }
    fun createProduct() {
        if (!canCreate()) return
        val form = _state.value.productForm
        val manual = manualHpp()
        mutate {
            val product = api.createProduct(buildJsonObject {
                put("name", form.name)
                put("description", form.description)
                put("categoryId", form.categoryId)
                put("price", jsonNumber(form.price))
                put("imageUrl", form.imageUrl)
                put("isTracked", !manual)
                if (manual && form.costPrice.isNotEmpty()) put("costPrice", jsonNumber(form.costPrice))
                if (manual) put("stockQty", jsonNumber(form.stockQty))
                putJsonArray("publishedChannels") { PRODUCT_CHANNELS.forEach { add(it) } }
                putJsonArray("recipe") {}
            })
            toasts.show(if (manual) "Produk baru dibuat." else "Produk baru dibuat. Lengkapi resepnya.", ToastTone.SUCCESS)
            _state.update { it.copy(newOpen = false, productForm = ProductForm()) }
            invalidateProducts()
            if (!manual) openRecipe(product)
        }
    }

    // Edit (HPP manual).
    fun openEdit(product: ProductDto) = _state.update {
        it.copy(
            editProduct = product,
            editForm = ProductForm(
                product.name, product.description, product.category.id, jsNumberString(product.price), product.imageUrl,
                product.costPrice?.let(::jsNumberString).orEmpty(), product.stockQty?.toString().orEmpty(),
            ),
        )
    }
    fun closeEdit() = _state.update { it.copy(editProduct = null) }
    fun setEditForm(form: ProductForm) = _state.update { it.copy(editForm = form) }
    fun canEdit(): Boolean = _state.value.run {
        !saving && !imageUploading && editForm.name.isNotEmpty() && editForm.categoryId.isNotEmpty() && jsNumber(editForm.price) > 0 &&
            (!manualHpp() || (!(editForm.costPrice.isNotEmpty() && !(jsNumber(editForm.costPrice) >= 0)) && validQty(editForm.stockQty)))
    }
    fun saveEdit() {
        if (!canEdit()) return
        val state = _state.value
        val product = state.editProduct ?: return
        mutate {
            api.updateProduct(product.id, buildJsonObject {
                put("name", state.editForm.name)
                put("description", state.editForm.description)
                put("categoryId", state.editForm.categoryId)
                put("price", jsonNumber(state.editForm.price))
                put("imageUrl", state.editForm.imageUrl)
                // Paket Inventory: HPP dari resep dan stok dari bahan, jadi HPP manual dan QTY tidak dikirim.
                if (manualHpp()) {
                    put("costPrice", if (state.editForm.costPrice.isEmpty()) null else jsonNumber(state.editForm.costPrice))
                    put("stockQty", jsonNumber(state.editForm.stockQty))
                }
            })
            toasts.show(if (manualHpp()) "Produk disimpan. HPP pesanan lama tidak berubah." else "Produk disimpan.", ToastTone.SUCCESS)
            _state.update { it.copy(editProduct = null) }
            invalidateProducts()
        }
    }

    // Nonaktifkan (tombol "Hapus" lama di web dan APK hanya menonaktifkan).
    fun askDelete(product: ProductDto?) = _state.update { it.copy(deleteProduct = product) }
    fun deleteProduct() {
        val product = _state.value.deleteProduct ?: return
        mutate {
            val deleted = api.deleteProduct(product.id)
            toasts.show("Produk ${deleted.name} dinonaktifkan.", ToastTone.SUCCESS)
            _state.update { it.copy(deleteProduct = null) }
            invalidateProducts()
        }
    }

    fun activate(product: ProductDto) = mutate {
        api.updateProduct(product.id, buildJsonObject { put("isActive", true) })
        toasts.show("Produk ${product.name} diaktifkan.", ToastTone.SUCCESS)
        invalidateProducts()
    }

    // Hapus permanen (menu, resep, kanal, dan pilihan hilang; riwayat pesanan tetap).
    fun askPurge(product: ProductDto?) = _state.update { it.copy(purgeProduct = product) }
    fun purgeProduct() {
        val product = _state.value.purgeProduct ?: return
        mutate {
            val gone = api.purgeProduct(product.id)
            toasts.show("Produk ${gone.name} dihapus permanen.", ToastTone.SUCCESS)
            _state.update { it.copy(purgeProduct = null) }
            invalidateProducts()
        }
    }

    // Resep.
    fun openRecipe(product: ProductDto) = _state.update {
        it.copy(recipeProduct = product, recipeTracked = product.isTracked, recipeRows = product.recipe.map { line -> RecipeRow(line.ingredientId, jsNumberString(line.quantity)) })
    }
    fun closeRecipe() = _state.update { it.copy(recipeProduct = null) }
    fun setRecipeTracked(tracked: Boolean) = _state.update { it.copy(recipeTracked = tracked) }
    fun addRecipeRow() = _state.update { it.copy(recipeRows = it.recipeRows + RecipeRow(ingredients.value.data?.firstOrNull()?.id.orEmpty(), "")) }
    fun updateRecipeRow(index: Int, row: RecipeRow) = _state.update { it.copy(recipeRows = it.recipeRows.mapIndexed { i, r -> if (i == index) row else r }) }
    fun removeRecipeRow(index: Int) = _state.update { it.copy(recipeRows = it.recipeRows.filterIndexed { i, _ -> i != index }) }
    fun saveRecipe() {
        val state = _state.value
        val product = state.recipeProduct ?: return
        mutate {
            api.saveRecipe(product.id, recipeBody(state))
            toasts.show("Resep produk disimpan.", ToastTone.SUCCESS)
            _state.update { it.copy(recipeProduct = null, recipeRows = emptyList()) }
            invalidateProducts()
        }
    }

    private fun recipeBody(state: ProductsState): JsonObject = buildJsonObject {
        put("isTracked", state.recipeTracked)
        putJsonArray("items") {
            state.recipeRows.filter { it.ingredientId.isNotEmpty() && jsNumber(it.quantity) > 0 }.forEach { row ->
                addJsonObject {
                    put("ingredientId", row.ingredientId)
                    put("quantity", jsNumber(row.quantity))
                }
            }
        }
    }
}
