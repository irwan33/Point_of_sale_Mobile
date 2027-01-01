package com.ubykasir.pos.ui.pos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.OrderTotals
import com.ubykasir.pos.core.money.OrderTotalsInput
import com.ubykasir.pos.core.money.SHIPPING_AMOUNT_MESSAGE
import com.ubykasir.pos.core.money.ServiceFee
import com.ubykasir.pos.core.money.applyDiscountInput
import com.ubykasir.pos.core.money.cartSubtotal
import com.ubykasir.pos.core.money.computeOrderTotals
import com.ubykasir.pos.core.money.discountText
import com.ubykasir.pos.core.money.lineUnitPrice
import com.ubykasir.pos.core.money.parseShippingInput
import com.ubykasir.pos.data.ApiException
import com.ubykasir.pos.print.receiptLogo
import com.ubykasir.pos.data.inCategoryName
import com.ubykasir.pos.data.CreateOrderBody
import kotlin.time.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.KSerializer
import com.ubykasir.pos.data.ReceiptStore
import com.ubykasir.pos.data.ReceiptResponse
import com.ubykasir.pos.data.PendingOrder
import com.ubykasir.pos.data.OrderItemModifierDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.OfflineStore
import com.ubykasir.pos.data.Entitlements
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderLineBody
import com.ubykasir.pos.data.OrderSummaryDto
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.ModifierDto
import com.ubykasir.pos.data.ModifierGroupDto
import com.ubykasir.pos.data.modifierLabels
import com.ubykasir.pos.data.StoreDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.print.PrintService
import com.ubykasir.pos.print.PrinterDevice
import com.ubykasir.pos.print.escPos
import com.ubykasir.pos.print.kitchenLines
import com.ubykasir.pos.print.kitchenTickets
import com.ubykasir.pos.print.receiptLines
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

data class CartLine(
    val key: String,
    val productId: String,
    val name: String,
    val imageUrl: String,
    val unitPrice: Double,
    val quantity: Int,
    val modifierIds: List<String>,
    /** Disalin ke pesanan lokal (struk/tiket offline) dengan nama grup. */
    val modifiers: List<OrderItemModifierDto>,
    val note: String,
) {
    val modifierNames: List<String> get() = modifierLabels(modifiers)
}

// pos/page.tsx PAYMENT_METHODS
val POS_PAYMENT_METHODS = listOf("CASH", "QRIS", "CARD", "UNPAID", "COMPLIMENT")

@OptIn(ExperimentalUuidApi::class)
fun createIdempotencyKey(prefix: String = "ik"): String = "${prefix}_${Uuid.random()}"

/** Kunci pesanan kasir memuat nomor sementara (OFF-7K3Q) agar pesanan offline bisa dicari di Pesanan setelah sinkron. */
@OptIn(ExperimentalUuidApi::class)
fun createPosOrderKey(): String {
    val code = Uuid.random().toHexString().take(4).uppercase()
    return "OFF-$code-${Uuid.random()}"
}

fun tempOrderNo(idempotencyKey: String): String = idempotencyKey.take(8)

/** Sama dengan server MAX_ITEM_NOTE_LENGTH (packages/shared limits.ts). */
const val MAX_ITEM_NOTE_LENGTH = 120

/** Kunci gabung baris keranjang: produk + modifier + catatan (pos/page.tsx). */
fun cartLineKey(productId: String, modifierIds: List<String>, note: String): String =
    "$productId|${modifierIds.sorted().joinToString(",")}|$note"

// Aturan pemilih grup P-010c (apps/web/lib/modifier-picker.ts); server tetap penjaga terakhir.
/** Maks 1 = radio: memilih mengganti pilihan lain di grup. */
fun isRadio(group: ModifierGroupDto) = group.maxSelect == 1

private val byOrder = compareBy<ModifierDto>({ it.sortOrder }, { it.name.lowercase() })

fun groupCaption(group: ModifierGroupDto): String = when {
    group.minSelect == 0 -> "Opsional, maks ${group.maxSelect}"
    group.minSelect == group.maxSelect -> "Wajib pilih ${group.minSelect}"
    else -> "Pilih ${group.minSelect} sampai ${group.maxSelect}"
}

/** Grup berurutan beserta pilihannya (urut sortOrder); grup tanpa pilihan tertaut tidak tampil. */
fun pickerGroups(product: ProductDto): List<Pair<ModifierGroupDto, List<ModifierDto>>> =
    product.modifierGroups.sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
        .map { group -> group to product.modifiers.filter { it.isActive && it.groupId == group.id }.sortedWith(byOrder) }
        .filter { it.second.isNotEmpty() }

/** Tanpa grup: bagian "Tambahan" (seperti web). Pilihan nonaktif atau dari grup yang tidak dikirim (nonaktif) tidak bisa dipilih. */
fun ungroupedModifiers(product: ProductDto): List<ModifierDto> =
    product.modifiers.filter { it.isActive && it.groupId == null }.sortedWith(byOrder)

private fun groupOf(product: ProductDto, id: String): ModifierGroupDto? =
    product.modifiers.firstOrNull { it.id == id }?.groupId?.let { gid -> product.modifierGroups.firstOrNull { it.id == gid } }

private fun selectedIn(product: ProductDto, group: ModifierGroupDto, selected: List<String>): Int =
    product.modifiers.count { it.groupId == group.id && it.id in selected }

/** Mengetuk pilihan terpilih = melepasnya (seperti web); lainnya kotak centang yang berhenti di maksimal. */
fun toggleChoice(product: ProductDto, selected: List<String>, id: String): List<String> {
    val group = groupOf(product, id)
    if (id in selected) return selected - id
    return when {
        group == null -> selected + id
        isRadio(group) -> selected.filter { s -> product.modifiers.none { it.id == s && it.groupId == group.id } } + id
        selectedIn(product, group, selected) >= group.maxSelect -> selected
        else -> selected + id
    }
}

fun choiceDisabled(product: ProductDto, selected: List<String>, id: String): Boolean {
    val group = groupOf(product, id) ?: return false
    return id !in selected && !isRadio(group) && selectedIn(product, group, selected) >= group.maxSelect
}

/** Nama grup wajib yang belum terpenuhi, urut tampil. */
fun missingGroups(product: ProductDto, selected: List<String>): List<String> =
    pickerGroups(product).filter { (group, _) -> selectedIn(product, group, selected) < group.minSelect }.map { it.first.name }

/** Pilihan untuk baris keranjang: urut grup lalu pilihan, "Tambahan" di akhir; groupName ikut ke struk offline. */
fun chosenModifiers(product: ProductDto, modifierIds: List<String>): List<OrderItemModifierDto> =
    (pickerGroups(product).flatMap { (group, choices) -> choices.map { it to group.name } } + ungroupedModifiers(product).map { it to null })
        .filter { it.first.id in modifierIds }
        .map { (m, group) -> OrderItemModifierDto(modifierId = m.id, name = m.name, price = m.price, groupName = group) }

data class PosState(
    val category: String = "All",
    val search: String = "",
    val availableOnly: Boolean = false,
    val cart: List<CartLine> = emptyList(),
    val orderType: String = "DINE_IN",
    val onlinePlatform: String = "GOFOOD",
    /** Nomor meja dine-in yang diketik kasir (teks bebas, maks 16 huruf). */
    val tableLabel: String = "",
    /** Isian "Layanan (%)" saat bayar; kosong = tarif toko. */
    val serviceRateInput: String = "",
    val note: String = "",
    val discountPercent: Double = 0.0,
    val discountInput: String = "0",
    /** Service fee online food: AMOUNT (Rp) atau PERCENT; isian kosong = 0. */
    val serviceFeeType: String = "PERCENT",
    val serviceFeeInput: String = "",
    /** Isian "Ongkir (Rp)" untuk Delivery; kosong = 0. */
    val shippingInput: String = "",
    val paymentOpen: Boolean = false,
    val orderOpen: Boolean = false,
    val paymentMethod: String = "CASH",
    val complimentReason: String = "",
    val selectedProduct: ProductDto? = null,
    val selectedModifiers: List<String> = emptyList(),
    val itemNote: String = "",
    val itemQuantity: Int = 1,
    /** Baris keranjang yang catatannya sedang diubah (indeks), null bila dialog tertutup. */
    val noteLine: Int? = null,
    val noteDraft: String = "",
    val confirmedOrder: OrderDto? = null,
    val idempotencyKey: String = createPosOrderKey(),
    val creating: Boolean = false,
    val adding: Boolean = false,
) {
    val isCompliment: Boolean get() = paymentMethod == "COMPLIMENT"
    val itemCount: Int get() = cart.sumOf { it.quantity }
}

sealed interface PosEvent {
    /** Setelah item ditambahkan ke open order: buka Pesanan dengan pesanan itu terpilih. */
    data class OpenOrder(val orderNo: String) : PosEvent
}

/** Panjang maksimal nomor meja (sama dengan API). */
const val MAX_TABLE_LABEL = 16

/** Halaman Kasir (apps/web/app/app/pos/page.tsx). `addTo` = mode tambah pesanan (?tambah=NO). */
class PosViewModel(
    private val addTo: String?,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
    private val printer: PrintService? = null,
    private val offline: OfflineStore? = null,
) : ViewModel() {
    private suspend fun <T> cache(name: String, serializer: KSerializer<T>, fetch: suspend () -> T): T =
        offline?.cached(name, serializer, fetch) ?: fetch()

    private val _state = MutableStateFlow(PosState())
    val state: StateFlow<PosState> = _state
    private val _events = MutableSharedFlow<PosEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PosEvent> = _events

    val addTarget = Query(viewModelScope, now = now::millis, keys = setOf("order:$addTo"), invalidations = invalidations) {
        addTo?.let { api.order(it) }
    }
    val store = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("store"), invalidations = invalidations) { cache("store", StoreDto.serializer()) { api.store() } }
    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { cache("entitlements", Entitlements.serializer()) { api.entitlements() } }
    val products = Query(viewModelScope, intervalMs = 20_000, now = now::millis, keys = setOf("products"), invalidations = invalidations) { cache("products", ListSerializer(ProductDto.serializer())) { api.products() } }
    /** Foto QRIS toko; hanya diminta saat kasir memilih QRIS di dialog pembayaran. */
    val qris = Query<String?>(viewModelScope, now = now::millis, keys = setOf("qris"), invalidations = invalidations) {
        if (_state.value.paymentMethod == "QRIS") api.qris().imageUrl else null
    }

    /** Meja yang masih punya open order: item baru masuk ke pesanan itu, bukan nomor baru. */
    val tableOpenOrders = Query(viewModelScope, now = now::millis, keys = setOf("orders"), invalidations = invalidations) {
        val s = _state.value
        if (addTo == null && s.orderType == "DINE_IN" && queriedLabel.isNotEmpty()) api.tableOpenOrders(queriedLabel) else emptyList()
    }

    /** Nomor meja yang sudah lewat jeda ketik; hasil tableOpenOrders hanya dipakai bila sama dengan isian sekarang. */
    private var queriedLabel = ""
    private var labelJob: Job? = null

    val qrEnabled: Boolean get() = entitlements.value.data?.features?.get("qr") == true
    val modifiersEnabled: Boolean get() = entitlements.value.data?.features?.get("mod") == true

    init {
        viewModelScope.launch {
            entitlements.current.map { it.data?.features?.get("qr") }.distinctUntilChanged().collect { qr ->
                if (qr == null) return@collect
                if (!qr && _state.value.orderType == "DINE_IN") _state.update { it.copy(orderType = "TAKEAWAY", tableLabel = "") }
            }
        }
        viewModelScope.launch {
            store.current.map { it.data }.distinctUntilChanged().collect { correctPaymentMethod() }
        }
    }

    fun tableOpenOrder(): OrderSummaryDto? {
        val s = _state.value
        if (addTo != null || s.orderType != "DINE_IN" || s.tableLabel.trim().isEmpty() || s.tableLabel.trim() != queriedLabel) return null
        return tableOpenOrders.value.data?.firstOrNull { it.type == "DINE_IN" && it.status != "CANCELLED" }
    }

    fun mergeTarget(): String? = addTo ?: tableOpenOrder()?.orderNo

    fun availablePaymentMethods(store: StoreDto? = this.store.value.data): List<String> =
        POS_PAYMENT_METHODS.filter { method -> store?.settings?.paymentMethods?.get(method) ?: (method != "COMPLIMENT") }

    private fun correctPaymentMethod() {
        val available = availablePaymentMethods()
        if (available.isNotEmpty() && _state.value.paymentMethod !in available) {
            _state.update { it.copy(paymentMethod = available.firstOrNull() ?: "CASH") }
        }
    }

    fun posProducts(): List<ProductDto> = products.value.data.orEmpty().filter {
        it.isActive && it.publishedChannels["POS"] == true && it.stockStatus != "SETUP" && !it.modifiersIncomplete
    }

    /** Chip menurut urutan Kelola kategori (sortOrder, utama maupun tambahan); sama rata: urutan kemunculan. */
    fun categories(): List<String> = listOf("All") +
        posProducts().flatMap { listOf(it.category) + it.extraCategories }.distinctBy { it.name }.sortedBy { it.sortOrder }.map { it.name }

    /** Chip terpilih yang hilang (kategori diganti nama atau dihapus) kembali ke All, bukan daftar kosong. */
    fun activeCategory(): String = _state.value.category.takeIf { it in categories() } ?: "All"

    fun visibleProducts(): List<ProductDto> {
        val s = _state.value
        val query = s.search.trim().lowercase()
        val active = activeCategory()
        return posProducts().filter { product ->
            (active == "All" || product.inCategoryName(active)) &&
                (query.isEmpty() || "${product.name} ${product.description}".lowercase().contains(query)) &&
                !(s.availableOnly && product.stockStatus == "OUT")
        }
    }

    /** Layar mengoper state yang sudah di-collect agar total ikut digambar ulang saat keranjang/fee berubah. */
    fun totals(s: PosState = _state.value): OrderTotals {
        val settings = store.value.data?.settings
        return computeOrderTotals(
            OrderTotalsInput(
                subtotal = cartSubtotal(s.cart.map { it.unitPrice to it.quantity }),
                // Sama dengan server: komplimen = diskon 100%.
                discountPercent = if (s.isCompliment) 100.0 else s.discountPercent,
                serviceRate = effectiveServiceRate(s),
                taxRate = settings?.taxRate ?: 0.0,
                rounding = settings?.rounding ?: 0.0,
                serviceFee = serviceFee(s),
                shippingAmount = if (shippingError(s) == null) shippingAmount(s) ?: 0.0 else 0.0,
            ),
        )
    }

    /** Persen layanan boleh diubah kasir untuk pesanan kasir baru yang bukan Online dan bukan komplimen. */
    fun canEditServiceRate(s: PosState = _state.value): Boolean = addTo == null && s.orderType != "ONLINE" && !s.isCompliment

    /** Isian kasir (dijepit 0-100, tidak sah = 0) atau null bila kosong/tidak boleh diubah; null = tarif toko. */
    fun serviceRateOverride(s: PosState = _state.value): Double? =
        if (canEditServiceRate(s) && s.serviceRateInput.isNotBlank()) (s.serviceRateInput.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0).coerceIn(0.0, 100.0) else null
    fun effectiveServiceRate(s: PosState = _state.value): Double = serviceRateOverride(s) ?: (store.value.data?.settings?.serviceRate ?: 0.0)
    fun setServiceRateInput(value: String) = _state.update { it.copy(serviceRateInput = value) }

    /** Ongkir hanya untuk pesanan Delivery baru (bukan tambah item); null = isian tidak sah. */
    fun shippingAmount(s: PosState = _state.value): Double? =
        if (addTo == null && s.orderType == "DELIVERY") parseShippingInput(s.shippingInput) else 0.0

    /** Sama dengan server: isian tidak sah atau komplimen berongkir memblokir konfirmasi, bukan dibulatkan diam-diam. */
    fun shippingError(s: PosState = _state.value): String? {
        val amount = shippingAmount(s) ?: return SHIPPING_AMOUNT_MESSAGE
        return if (s.isCompliment && amount > 0) "Komplimen tidak memakai ongkir" else null
    }
    fun setShippingInput(value: String) = _state.update { it.copy(shippingInput = value) }

    /** Online food: service toko diganti fee yang diisi kasir (kosong = Rp0), sama dengan server; gugur pada komplimen. */
    fun serviceFee(s: PosState = _state.value): ServiceFee? {
        if (s.orderType != "ONLINE" || s.isCompliment) return null
        val value = s.serviceFeeInput.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
        return ServiceFee(s.serviceFeeType, value.coerceIn(0.0, if (s.serviceFeeType == "PERCENT") 100.0 else 1_000_000_000_000.0))
    }
    fun setServiceFeeInput(value: String) = _state.update { it.copy(serviceFeeInput = value) }
    fun setServiceFeeType(type: String) = _state.update { it.copy(serviceFeeType = type) }

    fun orderContextLabel(): String {
        val s = _state.value
        val target = addTarget.value.data
        return when {
            addTo != null -> "Item tambahan · ${target?.tableName ?: "#$addTo"}"
            s.orderType == "ONLINE" -> "${Domain.ORDER_TYPE_LABELS["ONLINE"]} · ${Domain.ONLINE_PLATFORM_LABELS[s.onlinePlatform]}"
            else -> {
                val tableName = s.tableLabel.trim().takeIf { s.orderType == "DINE_IN" && it.isNotEmpty() }
                "${Domain.ORDER_TYPE_LABELS[s.orderType]}${if (tableName != null) " · $tableName" else ""}"
            }
        }
    }

    // Filter menu
    fun setCategory(value: String) = _state.update { it.copy(category = value) }
    fun setSearch(value: String) = _state.update { it.copy(search = value) }
    fun toggleAvailableOnly() = _state.update { it.copy(availableOnly = !it.availableOnly) }

    // Detail order
    fun setOrderType(value: String) {
        _state.update { it.copy(orderType = value, shippingInput = "", serviceRateInput = "") }
        tableOpenOrders.reset()
    }
    fun setTableLabel(value: String) {
        val label = value.take(MAX_TABLE_LABEL)
        _state.update { it.copy(tableLabel = label) }
        // Jeda ketik 300 ms sebelum mencari open order di meja itu (sama dengan web).
        labelJob?.cancel()
        labelJob = viewModelScope.launch {
            delay(300)
            queriedLabel = label.trim()
            tableOpenOrders.reset()
        }
    }
    fun setOnlinePlatform(value: String) = _state.update { it.copy(onlinePlatform = value) }
    fun setNote(value: String) = _state.update { it.copy(note = value) }
    // Diskon berlaku saat diketik (sama dengan web pos/page.tsx); dijepit 0-100.
    fun setDiscountInput(value: String) = _state.update { it.copy(discountInput = value, discountPercent = applyDiscountInput(value)) }
    /** Saat kolom diskon ditinggalkan: tampilkan nilai yang dipakai. */
    fun normalizeDiscountInput() = _state.update { it.copy(discountInput = discountText(it.discountPercent)) }
    fun setOrderOpen(open: Boolean) = _state.update { it.copy(orderOpen = open) }
    fun setPaymentOpen(open: Boolean) = _state.update { it.copy(paymentOpen = open) }
    fun setPaymentMethod(value: String) {
        _state.update { it.copy(paymentMethod = value) }
        if (value == "QRIS") qris.refresh()
    }
    fun setComplimentReason(value: String) = _state.update { it.copy(complimentReason = value) }
    fun dismissConfirmed() = _state.update { it.copy(confirmedOrder = null) }

    // Pemilih produk/modifier
    fun openProduct(product: ProductDto) {
        if (product.stockStatus == "OUT" || product.stockStatus == "SETUP") {
            toasts.show(if (product.stockStatus == "OUT") "Produk sedang habis." else "Resep produk belum lengkap.", ToastTone.ERROR)
            return
        }
        if (product.modifiersIncomplete) {
            toasts.show("Pilihan menu belum lengkap.", ToastTone.ERROR)
            return
        }
        // Tanpa fitur modifier (BASIC) pemilih modifier tidak pernah dibuka.
        if (product.modifiers.isEmpty() || !modifiersEnabled) {
            addLine(product, emptyList(), 1, "")
            return
        }
        _state.update { it.copy(selectedProduct = product, selectedModifiers = emptyList(), itemNote = "", itemQuantity = 1) }
    }
    fun closeProduct() = _state.update { it.copy(selectedProduct = null) }
    fun toggleModifier(id: String) = _state.update { s ->
        s.selectedProduct?.let { s.copy(selectedModifiers = toggleChoice(it, s.selectedModifiers, id)) } ?: s
    }
    fun setItemNote(value: String) = _state.update { it.copy(itemNote = value.take(MAX_ITEM_NOTE_LENGTH)) }
    fun setItemQuantity(value: Int) = _state.update { it.copy(itemQuantity = value) }

    fun addSelectedProduct() {
        val s = _state.value
        val product = s.selectedProduct ?: return
        if (missingGroups(product, s.selectedModifiers).isNotEmpty()) return
        addLine(product, s.selectedModifiers, s.itemQuantity, s.itemNote.trim())
        _state.update { it.copy(selectedProduct = null) }
    }

    fun addLine(product: ProductDto, modifierIds: List<String>, quantity: Int, lineNote: String) {
        val modifiers = chosenModifiers(product, modifierIds)
        val unitPrice = lineUnitPrice(product.price, modifiers.map { it.price })
        val key = cartLineKey(product.id, modifierIds, lineNote)
        _state.update { s ->
            val existing = s.cart.any { it.key == key }
            s.copy(
                cart = if (existing) {
                    s.cart.map { if (it.key == key) it.copy(quantity = it.quantity + quantity) else it }
                } else {
                    s.cart + CartLine(key, product.id, product.name, product.imageUrl, unitPrice, quantity, modifierIds, modifiers, lineNote)
                },
            )
        }
    }

    fun changeQuantity(index: Int, delta: Int) = _state.update { s ->
        s.copy(cart = s.cart.mapIndexed { i, line -> if (i == index) line.copy(quantity = maxOf(0, line.quantity + delta)) else line }.filter { it.quantity > 0 })
    }

    // Catatan baris keranjang
    fun openLineNote(index: Int) = _state.update { s -> s.cart.getOrNull(index)?.let { s.copy(noteLine = index, noteDraft = it.note) } ?: s }
    fun setNoteDraft(value: String) = _state.update { it.copy(noteDraft = value.take(MAX_ITEM_NOTE_LENGTH)) }
    fun closeLineNote() = _state.update { it.copy(noteLine = null) }
    fun saveLineNote() {
        _state.value.noteLine?.let { setLineNote(it, _state.value.noteDraft) }
        closeLineNote()
    }

    /** Ubah/hapus catatan baris; bila kuncinya jadi sama dengan baris lain, keduanya digabung (jumlah dijumlah). */
    fun setLineNote(index: Int, value: String) = _state.update { s ->
        val line = s.cart.getOrNull(index) ?: return@update s
        val note = value.trim().take(MAX_ITEM_NOTE_LENGTH)
        val key = cartLineKey(line.productId, line.modifierIds, note)
        val target = s.cart.indexOfFirst { it.key == key }
        s.copy(
            cart = when (target) {
                index -> s.cart
                -1 -> s.cart.mapIndexed { i, l -> if (i == index) l.copy(key = key, note = note) else l }
                else -> s.cart.mapIndexedNotNull { i, l ->
                    when (i) {
                        index -> null
                        target -> l.copy(quantity = l.quantity + line.quantity)
                        else -> l
                    }
                }
            },
        )
    }

    fun clearOrder() {
        _state.update { it.copy(cart = emptyList(), discountPercent = 0.0, discountInput = "0", serviceFeeInput = "", shippingInput = "", note = "") }
        toasts.show("Order dikosongkan.")
    }

    fun openPayment() {
        val s = _state.value
        if (s.cart.isEmpty()) {
            toasts.show("Keranjang masih kosong.", ToastTone.ERROR)
            return
        }
        val target = mergeTarget()
        if (target != null) {
            if (!s.adding) addItems(target)
            return
        }
        if (s.orderType == "DINE_IN" && s.tableLabel.trim().isEmpty()) {
            toasts.show("Isi nomor meja untuk pesanan dine-in.", ToastTone.ERROR)
            return
        }
        // Satu dialog dalam satu waktu: lembar order ditutup, tombol Kembali membukanya lagi.
        _state.update { it.copy(orderOpen = false, paymentOpen = true) }
    }

    /** Setelah Konfirmasi Order: struk ke printer kasir, tiket ke printer dapur sesuai kategori produk. */
    private suspend fun autoPrint(printer: PrintService, order: OrderDto, receipt: suspend () -> ReceiptResponse = { api.receipt(order.orderNo) }) = try {
        buildPrintJobs(printer.state.value, order, receipt).let(printer::printJobs)
    } catch (error: Exception) {
        toasts.show("Gagal menyiapkan cetakan: ${error.message ?: "coba Cetak Struk"}", ToastTone.ERROR)
    }

    private suspend fun buildPrintJobs(setup: PrintService.State, order: OrderDto, receipt: suspend () -> ReceiptResponse): List<Pair<PrinterDevice, ByteArray>> {
        val jobs = mutableListOf<Pair<PrinterDevice, ByteArray>>()
        setup.selected?.let { device ->
            try {
                jobs += device to receipt().let { escPos(receiptLines(it), receiptLogo(it, api::mediaBytes)) }
            } catch (error: Exception) {
                toasts.show("Struk belum tercetak: ${apiErrorMessage(error)}", ToastTone.ERROR)
            }
        }
        val categories = products.value.data.orEmpty().associate { it.id to it.category.id }
        kitchenTickets(order, categories::get, setup.kitchens).forEach { (kitchen, items) ->
            jobs += kitchen.printer!! to escPos(kitchenLines(kitchen.name, order, items))
        }
        return jobs
    }

    private fun lines() = _state.value.cart.map { OrderLineBody(it.productId, it.quantity, it.modifierIds, it.note) }

    fun createOrder(isPhone: Boolean) {
        val s = _state.value
        if (s.creating) return
        shippingError(s)?.let { message ->
            toasts.show(message, ToastTone.ERROR)
            return
        }
        _state.update { it.copy(creating = true) }
        viewModelScope.launch {
            try {
                val result = api.createOrder(
                    CreateOrderBody(
                        idempotencyKey = s.idempotencyKey,
                        type = s.orderType,
                        tableLabel = if (s.orderType == "DINE_IN") s.tableLabel.trim() else null,
                        onlinePlatform = if (s.orderType == "ONLINE") s.onlinePlatform else null,
                        note = s.note,
                        discountPercent = s.discountPercent,
                        serviceRate = serviceRateOverride(s),
                        serviceFee = serviceFee(s),
                        shippingAmount = shippingAmount(s) ?: 0.0,
                        paymentMethod = s.paymentMethod,
                        complimentReason = if (s.isCompliment) s.complimentReason.trim() else null,
                        lines = lines(),
                    ),
                )
                _state.update {
                    it.copy(
                        creating = false, confirmedOrder = result.order, paymentOpen = false, orderOpen = false, cart = emptyList(),
                        discountInput = "0", discountPercent = 0.0, serviceFeeInput = "", shippingInput = "", serviceRateInput = "", note = "", tableLabel = "", orderType = "DINE_IN",
                        paymentMethod = "CASH", complimentReason = "", idempotencyKey = createPosOrderKey(),
                    )
                }
                correctPaymentMethod()
                toasts.show("Order berhasil dibuat.", ToastTone.SUCCESS)
                // Terpisah dari try order: gagal cetak tidak boleh terlihat seperti order gagal.
                printer?.let { p -> viewModelScope.launch { autoPrint(p, result.order) } }
                invalidations.invalidate("products", "orders", "dashboard", "tables", "ingredients")
            } catch (error: Exception) {
                // Jaringan putus atau lemah: simpan ke antrean offline (kunci sama, jadi aman bila server sebenarnya sudah menerima).
                if (offline != null && error is ApiException && error.status == 0) {
                    saveOffline(s)
                    return@launch
                }
                _state.update { it.copy(creating = false) }
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
                invalidations.invalidate("products")
                // Ditolak karena meja sudah punya open order: muat ulang agar tombol beralih ke "Tambah Pesanan".
                val orderNo = ((error as? ApiException)?.details as? JsonObject)?.get("orderNo") as? JsonPrimitive
                if (orderNo != null) {
                    tableOpenOrders.refresh()
                    _state.update { it.copy(paymentOpen = false, orderOpen = isPhone) }
                }
            }
        }
    }

    /** Pesanan offline: struk dan tiket dapur dicetak dari data lokal dengan nomor sementara. */
    private suspend fun saveOffline(s: PosState) {
        val order = localOrder(s)
        offline?.enqueue(
            PendingOrder(
                tempNo = order.orderNo, total = order.total, createdAt = order.createdAt,
                body = CreateOrderBody(
                    idempotencyKey = s.idempotencyKey, type = s.orderType,
                    tableLabel = if (s.orderType == "DINE_IN") s.tableLabel.trim() else null,
                    onlinePlatform = if (s.orderType == "ONLINE") s.onlinePlatform else null,
                    note = s.note, discountPercent = s.discountPercent, serviceRate = serviceRateOverride(s), serviceFee = serviceFee(s), shippingAmount = shippingAmount(s) ?: 0.0, paymentMethod = s.paymentMethod,
                    complimentReason = if (s.isCompliment) s.complimentReason.trim() else null,
                    offlineAt = order.createdAt, lines = lines(),
                ),
            ),
        )
        _state.update {
            it.copy(
                creating = false, confirmedOrder = order, paymentOpen = false, orderOpen = false, cart = emptyList(),
                discountInput = "0", discountPercent = 0.0, serviceFeeInput = "", shippingInput = "", serviceRateInput = "", note = "", tableLabel = "", orderType = "DINE_IN",
                paymentMethod = "CASH", complimentReason = "", idempotencyKey = createPosOrderKey(),
            )
        }
        correctPaymentMethod()
        toasts.show("Offline: pesanan ${order.orderNo} disimpan dan dikirim otomatis saat online.", ToastTone.SUCCESS)
        val store = store.value.data
        printer?.let { p ->
            viewModelScope.launch {
                autoPrint(p, order) {
                    ReceiptResponse(order, ReceiptStore(store?.name.orEmpty(), store?.address.orEmpty(), store?.city.orEmpty(), store?.phone.orEmpty(), store?.email.orEmpty()), store?.receipt, order.createdAt)
                }
            }
        }
    }

    /** Pesanan versi perangkat untuk struk/tiket offline; total memakai perhitungan yang sama dengan server. */
    fun localOrder(s: PosState = _state.value): OrderDto {
        val totals = totals(s)
        val method = if (s.paymentMethod == "UNPAID") null else s.paymentMethod
        val paid = if (method == null) "UNPAID" else "PAID"
        return OrderDto(
            orderNo = tempOrderNo(s.idempotencyKey), channel = "POS", type = s.orderType,
            typeLabel = Domain.ORDER_TYPE_LABELS[s.orderType] ?: s.orderType,
            tableName = s.tableLabel.trim().takeIf { s.orderType == "DINE_IN" && it.isNotEmpty() },
            note = s.note, subtotal = totals.subtotal, discountPercent = if (s.isCompliment) 100.0 else s.discountPercent,
            discountAmount = totals.discountAmount, serviceAmount = totals.serviceAmount, taxAmount = totals.taxAmount,
            shippingAmount = shippingAmount(s) ?: 0.0,
            roundingAmount = totals.roundingAmount, total = totals.total, status = "CONFIRMED",
            paymentStatus = paid, paymentStatusLabel = Domain.PAYMENT_STATUS_LABELS[paid].orEmpty(),
            paymentMethod = method, paymentMethodLabel = method?.let { Domain.PAYMENT_METHOD_LABELS[it] },
            createdAt = Instant.fromEpochMilliseconds(now.millis()).toString(),
            items = s.cart.map { line ->
                OrderItemDto(
                    productId = line.productId, name = line.name, unitPrice = line.unitPrice, quantity = line.quantity, note = line.note,
                    lineTotal = line.unitPrice * line.quantity, modifiers = line.modifiers,
                )
            },
        )
    }

    private fun addItems(target: String) {
        _state.update { it.copy(adding = true) }
        viewModelScope.launch {
            try {
                val order = api.addItems(target, lines())
                toasts.show("Item ditambahkan ke pesanan ${order.orderNo}.", ToastTone.SUCCESS)
                _state.update { it.copy(adding = false, cart = emptyList()) }
                invalidations.invalidate("orders", "order:${order.orderNo}", "products", "dashboard")
                _events.emit(PosEvent.OpenOrder(order.orderNo))
            } catch (error: Exception) {
                _state.update { it.copy(adding = false) }
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            }
        }
    }
}
