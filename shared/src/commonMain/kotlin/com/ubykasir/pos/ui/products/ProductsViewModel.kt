package com.ubykasir.pos.ui.products

import androidx.lifecycle.ViewModel
import com.ubykasir.pos.data.inCategory
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.jsonNumber
import com.ubykasir.pos.data.ApiException
import com.ubykasir.pos.data.CategoryRef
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
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
    val extraCategoryIds: List<String> = emptyList(),
)

/** Filter daftar Produk: aktif (bawaan) atau nonaktif (dihapus/dinonaktifkan). */
enum class ProductView { ACTIVE, INACTIVE }

const val MAX_CATEGORY_NAME = 40

/** Kategori yang belum bisa dihapus; `active`/`inactive` null bila rinciannya belum diketahui. */
data class BlockedCategory(val category: CategoryRef, val total: Int, val active: Int? = null, val inactive: Int? = null) {
    val text: String
        get() = when {
            active == null || inactive == null -> "Masih ada $total menu di kategori ini."
            inactive == 0 -> "Masih ada $total menu di kategori ini, semuanya aktif."
            active == 0 -> "Masih ada $inactive menu nonaktif di kategori ini. Menu nonaktif tetap dihitung; hapus permanen atau pindahkan dulu lewat filter Nonaktif."
            else -> "Masih ada $total menu di kategori ini: $active aktif dan $inactive nonaktif. Pindahkan menunya ke kategori lain, atau hapus menunya, lalu coba lagi."
        }
}

data class RecipeRow(val ingredientId: String, val quantity: String)

data class ProductsState(
    val imageUploading: Boolean = false,
    val newOpen: Boolean = false,
    val categoryOpen: Boolean = false,
    val categoryName: String = "",
    /** Kelola kategori (P-013). */
    val manageOpen: Boolean = false,
    /** Urutan lokal setelah naik/turun; null = ikut server. */
    val order: List<String>? = null,
    val orderSaving: Boolean = false,
    /** Urutan yang gagal disimpan, untuk "Coba lagi". */
    val orderFailed: List<String>? = null,
    val renameId: String? = null,
    val renameValue: String = "",
    val renameError: String = "",
    val renameSaving: Boolean = false,
    val deleteCategory: CategoryRef? = null,
    val deleteError: String = "",
    val deleteSaving: Boolean = false,
    val blocked: BlockedCategory? = null,
    /** Filter kategori di daftar produk; null = Semua. */
    val categoryFilter: String? = null,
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
    private fun inView() = products.value.data.orEmpty().filter { it.isActive == (_state.value.view == ProductView.ACTIVE) }
    fun visibleProducts(): List<ProductDto> {
        val id = activeCategoryId()
        return inView().filter { id == null || it.inCategory(id) }
    }

    // Filter kategori (P-013): chip menurut urutan Kelola kategori; bila daftar kategori belum ada, urutan kemunculan di daftar menu.
    fun chipCategories(): List<CategoryRef> = categories.value.data.orEmpty().ifEmpty { products.value.data.orEmpty().map { it.category }.distinctBy { it.id } }
    fun activeCategoryId(): String? = _state.value.categoryFilter?.takeIf { id -> chipCategories().any { it.id == id } }
    fun countIn(categoryId: String) = inView().count { it.inCategory(categoryId) }
    /** Chip kosong disembunyikan kecuali yang sedang terpilih. */
    fun shownChips() = chipCategories().filter { countIn(it.id) > 0 || it.id == activeCategoryId() }
    fun viewCount() = inView().size
    fun setCategoryFilter(id: String?) = _state.update { it.copy(categoryFilter = id) }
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
    fun canCreateCategory() = !_state.value.saving && _state.value.categoryName.trim().isNotEmpty()
    fun createCategory() {
        if (!canCreateCategory()) return
        val state = _state.value
        mutate {
            val category = api.createCategory(buildJsonObject {
                put("name", state.categoryName)
            })
            toasts.show("Kategori ${category.name} ditambahkan.", ToastTone.SUCCESS)
            _state.update { it.copy(productForm = it.productForm.copy(categoryId = category.id), categoryOpen = false, categoryName = "") }
            invalidations.invalidate("categories")
        }
    }


    // Kelola kategori (P-013): tiap ketukan langsung tersimpan.
    fun canManageCategories(staff: com.ubykasir.pos.data.StaffDto) = "manage_products" in staff.permissions
    fun openManage(open: Boolean) = _state.update {
        if (open) it.copy(manageOpen = true) else it.copy(manageOpen = false, order = null, orderFailed = null, renameId = null, renameError = "")
    }

    /** Urutan tampil: urutan lokal bila ada (kategori baru di belakang, yang hilang dibuang), selain itu urutan server. */
    fun orderedCategories(): List<CategoryRef> {
        val server = categories.value.data.orEmpty()
        val local = _state.value.order ?: return server
        val byId = server.associateBy { it.id }
        val known = local.mapNotNull(byId::get)
        return known + server.filter { it.id !in local }
    }

    fun moveCategory(index: Int, delta: Int) {
        val state = _state.value
        if (state.orderSaving) return
        val ids = orderedCategories().map { it.id }.toMutableList()
        val target = index + delta
        if (index !in ids.indices || target !in ids.indices) return
        ids[index] = ids[target].also { ids[target] = ids[index] }
        saveOrder(ids)
    }

    fun retryOrder() = _state.value.orderFailed?.let(::saveOrder)

    private fun saveOrder(ids: List<String>) {
        _state.update { it.copy(order = ids, orderSaving = true, orderFailed = null) }
        viewModelScope.launch {
            try {
                api.reorderCategories(ids)
                toasts.show("Urutan disimpan.", ToastTone.SUCCESS)
                invalidations.invalidate("categories")
            } catch (error: Exception) {
                _state.update { it.copy(order = null, orderFailed = ids) }
            } finally {
                _state.update { it.copy(orderSaving = false) }
            }
        }
    }

    fun startRename(category: CategoryRef) = _state.update { it.copy(renameId = category.id, renameValue = category.name, renameError = "") }
    fun cancelRename() = _state.update { it.copy(renameId = null, renameError = "") }
    fun setRenameValue(value: String) = _state.update { it.copy(renameValue = value) }
    fun saveRename() {
        val state = _state.value
        val id = state.renameId ?: return
        if (state.renameSaving) return
        val name = state.renameValue.trim()
        val problem = when {
            name.isEmpty() -> "Nama kategori wajib diisi."
            name.length > MAX_CATEGORY_NAME -> "Paling banyak 40 huruf."
            else -> ""
        }
        if (problem.isNotEmpty()) { _state.update { it.copy(renameError = problem) }; return }
        _state.update { it.copy(renameSaving = true, renameError = "") }
        viewModelScope.launch {
            try {
                api.renameCategory(id, name)
                toasts.show("Nama kategori diganti.", ToastTone.SUCCESS)
                _state.update { it.copy(renameId = null) }
                invalidations.invalidate("categories", "products")
            } catch (error: Exception) {
                val twin = error is ApiException && error.status == 409
                _state.update { it.copy(renameError = if (twin) "Sudah ada kategori bernama ini. Pakai nama lain." else "Nama belum tersimpan. Periksa internet, lalu coba lagi.") }
            } finally {
                _state.update { it.copy(renameSaving = false) }
            }
        }
    }

    /** Kategori berisi menu tidak pernah dikirim ke server: dialog rincian saja. */
    fun askDeleteCategory(category: CategoryRef) {
        if (category.productCount > 0) {
            val own = products.value.data?.filter { it.inCategory(category.id) }
            val active = own?.count { it.isActive }
            _state.update { it.copy(blocked = BlockedCategory(category, category.productCount, active, own?.let { list -> list.size - active!! })) }
        } else {
            _state.update { it.copy(deleteCategory = category, deleteError = "") }
        }
    }
    fun dismissDeleteCategory() = _state.update { if (it.deleteSaving) it else it.copy(deleteCategory = null, deleteError = "") }
    fun dismissBlocked() = _state.update { it.copy(blocked = null) }
    fun confirmDeleteCategory() {
        val state = _state.value
        val category = state.deleteCategory ?: return
        if (state.deleteSaving) return
        _state.update { it.copy(deleteSaving = true, deleteError = "") }
        viewModelScope.launch {
            try {
                api.deleteCategory(category.id)
                toasts.show("Kategori ${category.name} dihapus.", ToastTone.SUCCESS)
                _state.update { it.copy(deleteCategory = null) }
                invalidations.invalidate("categories")
            } catch (error: Exception) {
                val counts = (error as? ApiException)?.takeIf { it.status == 409 }?.details?.let { runCatching { it.jsonObject }.getOrNull() }
                if (counts != null) {
                    fun n(key: String) = counts[key]?.jsonPrimitive?.int
                    val total = n("total")
                    _state.update { it.copy(deleteCategory = null, blocked = BlockedCategory(category, total ?: category.productCount, n("active"), n("inactive"))) }
                    invalidations.invalidate("categories")
                } else {
                    _state.update { it.copy(deleteError = "Kategori belum terhapus. Periksa internet, lalu coba lagi.") }
                }
            } finally {
                _state.update { it.copy(deleteSaving = false) }
            }
        }
    }

    /** "Lihat menunya": tutup modal, pilih chip kategori itu; status Nonaktif bila semuanya nonaktif. */
    fun showCategoryProducts(blocked: BlockedCategory) = _state.update {
        it.copy(
            blocked = null, manageOpen = false, order = null, orderFailed = null, categoryFilter = blocked.category.id,
            view = if (blocked.active == 0 && (blocked.inactive ?: 0) > 0) ProductView.INACTIVE else ProductView.ACTIVE,
        )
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
                putJsonArray("extraCategoryIds") { form.extraCategoryIds.filter { it != form.categoryId }.forEach { add(it) } }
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
                product.extraCategories.map { extra -> extra.id },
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
                putJsonArray("extraCategoryIds") { state.editForm.extraCategoryIds.filter { it != state.editForm.categoryId }.forEach { add(it) } }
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
