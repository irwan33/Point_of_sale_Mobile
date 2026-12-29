package com.ubykasir.pos.ui.products

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.parseRupiah
import com.ubykasir.pos.data.ApiException
import com.ubykasir.pos.data.ModifierDto
import com.ubykasir.pos.data.ModifierGroupDto
import com.ubykasir.pos.data.ModifierGroupFull
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.pos.groupCaption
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

// Port apps/web/components/staff/menu-detail.tsx (P-012b); batas sama dengan packages/shared modifier-group.ts.
const val MAX_MODIFIER_GROUP_SELECT = 20
private const val MAX_MODIFIER_GROUP_OPTIONS = MAX_MODIFIER_GROUP_SELECT
private const val MIN_GT_MAX = "Minimal tidak boleh lebih besar dari maksimal"
const val DRAFT_GROUP = "grup-baru"
const val GROUP_GONE = "Grup sudah tidak ada. Muat ulang."
const val LEGACY_PRICE_ERROR = "Harga lama berdesimal; bulatkan ke Rupiah, contoh 1.500"

enum class GroupRule { ONE, MANY }
data class DraftRow(val key: Int, val name: String = "", val price: String = "0")
data class GroupDraft(
    val name: String = "",
    val rule: GroupRule = GroupRule.ONE,
    val min: String = "0",
    val max: String = "1",
    val rows: List<DraftRow> = listOf(DraftRow(0)),
)
data class RowErrors(val name: String? = null, val price: String? = null)
data class GroupErrors(
    val name: String? = null,
    val min: String? = null,
    val max: String? = null,
    val rows: String? = null,
    val server: String? = null,
    val row: Map<Int, RowErrors> = emptyMap(),
)
data class OptionDraft(val name: String = "", val price: String = "0")
data class OptionErrors(val name: String? = null, val price: String? = null, val server: String? = null)

sealed interface Panel {
    data object None : Panel
    data class Group(val tab: String) : Panel
    data class Rule(val groupId: String) : Panel
    data class Option(val groupId: String?, val modifierId: String? = null) : Panel
    data object Extras : Panel
}

data class MenuDetailState(
    val panel: Panel = Panel.None,
    val groupDraft: GroupDraft = GroupDraft(),
    val groupErrors: GroupErrors = GroupErrors(),
    val optionDraft: OptionDraft = OptionDraft(),
    val optionErrors: OptionErrors = OptionErrors(),
    val existingId: String? = null,
    val search: String = "",
    val extrasPicked: List<String> = emptyList(),
    val menuFor: String? = null,
    val previewSelected: List<String> = emptyList(),
    val saving: Boolean = false,
    val leaveAsk: Boolean = false,
    val previewOpen: Boolean = false,
    /** Teks harga lama berdesimal yang diisi ke form Ubah (data sebelum aturan Rupiah bulat). */
    val legacyPrice: String? = null,
)

/** `product` null = 404 "Menu tidak ditemukan" (dibedakan dari belum termuat). */
data class ProductLoad(val product: ProductDto?)

private fun wholeNumber(text: String): Int? = text.trim().takeIf { Regex("^\\d+$").matches(it) }?.toIntOrNull()

/** Aturan sah dari isian, atau null; pratinjau tidak menampilkan aturan yang belum valid. */
fun draftRule(draft: GroupDraft): Pair<Int, Int>? {
    if (draft.rule == GroupRule.ONE) return 1 to 1
    val min = wholeNumber(draft.min) ?: return null
    val max = wholeNumber(draft.max) ?: return null
    return if (max < 1 || max > MAX_MODIFIER_GROUP_SELECT || min > max) null else min to max
}

data class GroupValidation(val errors: GroupErrors, val body: JsonObject?)

/** validateGroup web: skema bersama (productModifierGroupCreateSchema / updateModifierGroupSchema); `withRows` false untuk "Ubah aturan". */
fun validateGroup(draft: GroupDraft, withRows: Boolean): GroupValidation {
    val min = if (draft.rule == GroupRule.ONE) 1 else wholeNumber(draft.min)
    val max = if (draft.rule == GroupRule.ONE) 1 else wholeNumber(draft.max)
    var minError = if (min == null) "Paling sedikit harus angka bulat, 0 atau lebih." else null
    val maxError = if (max == null || max < 1 || max > MAX_MODIFIER_GROUP_SELECT) "Paling banyak harus angka bulat 1 sampai $MAX_MODIFIER_GROUP_SELECT." else null
    val rowErrors = mutableMapOf<Int, RowErrors>()
    val prices = draft.rows.mapIndexed { index, row ->
        val price = parseRupiah(row.price)
        if (price.error != null) rowErrors[index] = RowErrors(price = price.error)
        price.value ?: 0L
    }
    val minSelect = min ?: 0
    val maxSelect = max ?: 1
    val name = draft.name.trim()
    val nameError = when {
        name.isEmpty() -> "Nama grup wajib diisi"
        name.length > 60 -> "Nama grup maksimal 60 karakter"
        else -> null
    }
    // shortcut: zod memberi pesan bawaan Inggris untuk minimal > 20; di sini tertangkap pesan minimal > maksimal (maksimal <= 20).
    if (minSelect > maxSelect) minError = minError ?: MIN_GT_MAX
    var rowsError: String? = null
    if (withRows) {
        if (draft.rows.isEmpty()) rowsError = "Isi minimal 1 pilihan"
        if (draft.rows.size > MAX_MODIFIER_GROUP_OPTIONS) rowsError = "Pilihan maksimal $MAX_MODIFIER_GROUP_OPTIONS"
        val seen = mutableSetOf<String>()
        draft.rows.forEachIndexed { index, row ->
            val option = row.name.trim()
            val error = when {
                option.isEmpty() -> "Nama pilihan wajib diisi"
                option.length > 60 -> "Nama pilihan maksimal 60 karakter"
                !seen.add(option.lowercase()) -> "Nama tambahan sudah dipakai."
                else -> null
            }
            if (error != null) rowErrors[index] = (rowErrors[index] ?: RowErrors()).let { it.copy(name = it.name ?: error) }
        }
        if (minSelect > draft.rows.size) minError = minError ?: "Minimal pilih $minSelect, tetapi pilihan hanya ${draft.rows.size}"
    }
    val errors = GroupErrors(name = nameError, min = minError, max = maxError, rows = rowsError, row = rowErrors)
    val ok = nameError == null && minError == null && maxError == null && rowsError == null && rowErrors.isEmpty()
    // Body sama dengan web: nama apa adanya (server memangkas), harga bulat.
    val body = if (!ok) null else buildJsonObject {
        put("name", draft.name)
        put("minSelect", minSelect)
        put("maxSelect", maxSelect)
        if (withRows) putJsonArray("options") {
            draft.rows.forEachIndexed { index, row ->
                addJsonObject {
                    put("name", row.name)
                    put("price", prices[index])
                }
            }
        }
    }
    return GroupValidation(errors, body)
}

private val byGroupOrder = compareBy<ModifierGroupFull>({ it.sortOrder }, { it.name.lowercase() })

/** Halaman Detail menu (P-012b) di dalam tab Produk & HPP. */
class MenuDetailViewModel(
    val productId: String,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
) : ViewModel() {
    private val _state = MutableStateFlow(MenuDetailState())
    val state: StateFlow<MenuDetailState> = _state

    private fun <T> query(key: String, fetch: suspend () -> T) = Query(viewModelScope, now = now::millis, keys = setOf(key), invalidations = invalidations, fetch = fetch)
    val product = query("products") {
        try {
            ProductLoad(api.product(productId))
        } catch (error: ApiException) {
            if (error.status == 404) ProductLoad(null) else throw error
        }
    }
    val groups = query("modifiers") { api.modifierGroups() }
    val allProducts = query("products") { api.allActiveProducts() }
    /** Diamati layar hanya saat "Pakai tambahan yang sudah ada" terbuka (enabled di web). */
    val modifiers = query("modifiers") { api.allModifiers() }
    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { api.entitlements() }

    fun allowed(staff: StaffDto) = "manage_products" in staff.permissions
    fun modEnabled() = entitlements.value.data?.features?.get("mod") == true
    fun hppEnabled() = entitlements.value.data?.features?.get("hpp") == true
    fun dirty() = _state.value.panel != Panel.None

    private fun loaded(): ProductDto? = product.value.data?.product
    private fun linkedIds() = loaded()?.modifiers.orEmpty().map { it.id }.toSet()

    fun myGroups(): List<ModifierGroupFull> {
        val linked = linkedIds()
        return groups.value.data.orEmpty().filter { g -> g.modifiers.any { it.id in linked } }.sortedWith(byGroupOrder)
    }
    fun extras(): List<ModifierDto> {
        val grouped = myGroups().flatMap { g -> g.modifiers.map { it.id } }.toSet()
        return loaded()?.modifiers.orEmpty().filter { it.id !in grouped }
    }
    /** Pilihan grup yang terpasang di menu ini, urut grup. */
    fun optionsOf(group: ModifierGroupFull): List<ModifierDto> = linkedIds().let { linked -> group.modifiers.filter { it.id in linked } }
    fun usersOf(group: ModifierGroupFull): List<ProductDto> {
        val ids = group.modifiers.map { it.id }.toSet()
        return allProducts.value.data.orEmpty().filter { p -> p.id != productId && p.modifiers.any { it.id in ids } }
    }
    /** "Belum terpasang di ...": menu lain pemakai grup yang belum punya pilihan ini. */
    fun missingIn(group: ModifierGroupFull, modifierId: String): List<ProductDto> = usersOf(group).filter { p -> p.modifiers.none { it.id == modifierId } }
    fun canDeleteGroup(group: ModifierGroupFull) = group.modifiers.isEmpty()
    fun extraCandidates(): List<ModifierDto> {
        val linked = linkedIds()
        return modifiers.value.data.orEmpty().filter { it.groupId == null && it.isActive && it.id !in linked }.sortedBy { it.name.lowercase() }
    }

    fun cashierText(): String? {
        val draft = _state.value.groupDraft
        val rule = draftRule(draft) ?: return null
        val name = draft.name.trim().takeIf { it.isNotEmpty() } ?: return null
        return "Di kasir tertulis: \"$name · ${groupCaption(ModifierGroupDto(name = name, minSelect = rule.first, maxSelect = rule.second))}\""
    }

    /** Pratinjau "Tampilan di kasir": data menu + isian yang belum disimpan, dan id grup yang disorot "Baru". */
    fun preview(): Pair<ProductDto, Set<String>> {
        val product = loaded() ?: ProductDto()
        val s = _state.value
        val panel = s.panel
        val draftGroups = mutableListOf<ModifierGroupDto>()
        val draftOptions = mutableListOf<ModifierDto>()
        val highlight = mutableSetOf<String>()
        var previewGroups = product.modifierGroups
        val linked = linkedIds()
        if (panel is Panel.Group && panel.tab == "new") {
            val rule = draftRule(s.groupDraft)
            val rows = s.groupDraft.rows.filter { it.name.isNotBlank() }
            if (rule != null && rows.isNotEmpty()) {
                draftGroups += ModifierGroupDto(DRAFT_GROUP, s.groupDraft.name.trim().ifEmpty { "Grup baru" }, rule.first, rule.second, 99999)
                rows.forEachIndexed { index, row ->
                    draftOptions += ModifierDto("$DRAFT_GROUP-${row.key}", row.name.trim(), (parseRupiah(row.price).value ?: 0L).toDouble(), groupId = DRAFT_GROUP, sortOrder = index)
                }
                highlight += DRAFT_GROUP
            }
        }
        val chosen = if (panel is Panel.Group && panel.tab == "existing") groups.value.data.orEmpty().firstOrNull { it.id == s.existingId } else null
        if (chosen != null && chosen.isActive) {
            draftGroups += ModifierGroupDto(chosen.id, chosen.name, chosen.minSelect, chosen.maxSelect, 99999)
            chosen.modifiers.filter { it.isActive && it.id !in linked }.forEach { draftOptions += it.copy(groupId = chosen.id) }
            highlight += chosen.id
        }
        if (panel is Panel.Rule) {
            draftRule(s.groupDraft)?.let { (min, max) ->
                previewGroups = previewGroups.map { if (it.id == panel.groupId) it.copy(name = s.groupDraft.name.trim().ifEmpty { it.name }, minSelect = min, maxSelect = max) else it }
                highlight += panel.groupId
            }
        }
        if (panel is Panel.Option && panel.modifierId == null && s.optionDraft.name.isNotBlank()) {
            draftOptions += ModifierDto("pilihan-baru", s.optionDraft.name.trim(), (parseRupiah(s.optionDraft.price).value ?: 0L).toDouble(), groupId = panel.groupId, sortOrder = 99999)
            panel.groupId?.let { highlight += it }
        }
        return product.copy(modifiers = product.modifiers + draftOptions, modifierGroups = previewGroups + draftGroups) to highlight
    }

    // Penjaga "Ada isian yang belum disimpan": formulir terbuka = tanya dulu.
    private var pendingLeave: (() -> Unit)? = null
    fun requestLeave(action: () -> Unit) {
        if (!dirty()) return action()
        pendingLeave = action
        _state.update { it.copy(leaveAsk = true) }
    }
    fun confirmLeave() {
        val action = pendingLeave
        pendingLeave = null
        _state.update { it.copy(leaveAsk = false, panel = Panel.None) }
        action?.invoke()
    }
    fun cancelLeave() {
        pendingLeave = null
        _state.update { it.copy(leaveAsk = false) }
    }

    fun openNewGroup() = requestLeave {
        _state.update { it.copy(groupDraft = GroupDraft(), groupErrors = GroupErrors(), existingId = null, search = "", panel = Panel.Group("new")) }
    }
    fun setTab(tab: String) = _state.update { it.copy(panel = Panel.Group(tab)) }
    fun openRule(group: ModifierGroupFull) = requestLeave {
        val one = group.minSelect == 1 && group.maxSelect == 1
        _state.update {
            it.copy(
                groupDraft = GroupDraft(group.name, if (one) GroupRule.ONE else GroupRule.MANY, group.minSelect.toString(), group.maxSelect.toString(), emptyList()),
                groupErrors = GroupErrors(), menuFor = null, panel = Panel.Rule(group.id),
            )
        }
    }
    fun openOption(groupId: String?, modifier: ModifierDto? = null) = requestLeave {
        val price = modifier?.price?.let { if (it == kotlin.math.floor(it)) it.toLong().toString() else it.toString() } ?: "0"
        val legacy = price.takeIf { modifier != null && modifier.price != kotlin.math.floor(modifier.price) }
        _state.update { it.copy(optionDraft = OptionDraft(modifier?.name.orEmpty(), price), optionErrors = OptionErrors(), menuFor = null, panel = Panel.Option(groupId, modifier?.id), legacyPrice = legacy) }
    }
    fun openExtras() = requestLeave { _state.update { it.copy(extrasPicked = emptyList(), panel = Panel.Extras) } }
    fun close() = _state.update { it.copy(panel = Panel.None) }

    fun setGroupDraft(draft: GroupDraft) = _state.update { it.copy(groupDraft = draft) }
    fun setRow(index: Int, row: DraftRow) = _state.update { s -> s.copy(groupDraft = s.groupDraft.copy(rows = s.groupDraft.rows.mapIndexed { i, r -> if (i == index) row else r })) }
    fun addRow() = _state.update { s -> s.copy(groupDraft = s.groupDraft.copy(rows = s.groupDraft.rows + DraftRow((s.groupDraft.rows.maxOfOrNull { it.key } ?: -1) + 1))) }
    fun removeRow(index: Int) = _state.update { s -> s.copy(groupDraft = s.groupDraft.copy(rows = s.groupDraft.rows.filterIndexed { i, _ -> i != index })) }
    fun moveRow(index: Int, delta: Int) = _state.update { s ->
        val rows = s.groupDraft.rows.toMutableList()
        if (index + delta !in rows.indices) return@update s
        rows.add(index + delta, rows.removeAt(index))
        s.copy(groupDraft = s.groupDraft.copy(rows = rows))
    }
    fun setOptionDraft(draft: OptionDraft) = _state.update { it.copy(optionDraft = draft) }
    fun setExistingId(id: String) = _state.update { it.copy(existingId = id) }
    fun setSearch(value: String) = _state.update { it.copy(search = value) }
    fun toggleExtra(id: String, checked: Boolean) = _state.update { s -> s.copy(extrasPicked = if (checked) s.extrasPicked + id else s.extrasPicked - id) }
    fun toggleMenu(groupId: String) = _state.update { it.copy(menuFor = if (it.menuFor == groupId) null else groupId) }
    fun setPreviewSelected(ids: List<String>) = _state.update { it.copy(previewSelected = ids) }
    fun setPreviewOpen(open: Boolean) = _state.update { it.copy(previewOpen = open) }

    /** Simpan satu aksi; sesudahnya (berhasil atau gagal) daftar menu dan pilihan dimuat ulang seperti onSettled web. */
    /** Panel saat simpan dimulai; done() hanya menutup panel itu, bukan panel lain yang dibuka pengguna selama simpan. */
    private var savingPanel: Panel = Panel.None

    private fun save(call: suspend () -> Unit, onDone: () -> Unit, onFail: (String) -> Unit = { toasts.show(it, ToastTone.ERROR) }) {
        if (_state.value.saving) return
        savingPanel = _state.value.panel
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                call()
                onDone()
            } catch (error: Exception) {
                onFail(apiErrorMessage(error))
            } finally {
                _state.update { it.copy(saving = false) }
                invalidations.invalidate("products", "modifiers")
            }
        }
    }

    private fun done(message: String, closePanel: Boolean = true) {
        toasts.show(message, ToastTone.SUCCESS)
        if (closePanel && _state.value.panel == savingPanel) close()
    }

    fun submitGroup() {
        val (errors, body) = validateGroup(_state.value.groupDraft, withRows = true)
        _state.update { it.copy(groupErrors = errors) }
        if (body == null) return
        save({ api.createProductGroup(productId, body) }, { done("Grup pilihan disimpan.") }) { message ->
            _state.update { s -> s.copy(groupErrors = if (Regex("nama grup", RegexOption.IGNORE_CASE).containsMatchIn(message)) s.groupErrors.copy(name = message) else s.groupErrors.copy(server = message)) }
        }
    }

    fun submitRule(group: ModifierGroupFull) {
        val (errors, body) = validateGroup(_state.value.groupDraft, withRows = false)
        _state.update { it.copy(groupErrors = errors) }
        if (body == null) return
        save({ api.updateModifierGroup(group.id, body) }, { done("Aturan grup disimpan.") }) { message ->
            _state.update { s -> s.copy(groupErrors = s.groupErrors.copy(server = message)) }
        }
    }

    fun submitOption(groupId: String?, modifierId: String? = null) {
        val draft = _state.value.optionDraft
        val price = parseRupiah(draft.price)
        val name = draft.name.trim()
        val nameError = when {
            name.isEmpty() -> "Nama pilihan wajib diisi"
            name.length > 60 -> "Nama pilihan maksimal 60 karakter"
            else -> null
        }
        val priceError = if (price.error != null && modifierId != null && draft.price.trim() == _state.value.legacyPrice) LEGACY_PRICE_ERROR else price.error
        _state.update { it.copy(optionErrors = OptionErrors(name = nameError, price = priceError)) }
        if (nameError != null || price.value == null) return
        val body = buildJsonObject {
            put("name", name)
            put("price", price.value)
            if (modifierId == null && groupId != null) put("groupId", groupId)
        }
        save(
            // Tanpa `effects`: efek bahan yang ada tetap tersimpan.
            { if (modifierId != null) api.updateModifier(modifierId, body) else api.createProductOption(productId, body) },
            { done(if (modifierId != null) "Pilihan diperbarui." else "Pilihan ditambahkan.") },
        ) { message -> _state.update { it.copy(optionErrors = OptionErrors(server = message)) } }
    }

    fun toggleOptionActive(modifier: ModifierDto) = save(
        { if (modifier.isActive) api.deleteModifier(modifier.id) else api.updateModifier(modifier.id, buildJsonObject { put("isActive", true) }) },
        { done(if (modifier.isActive) "Pilihan dinonaktifkan." else "Pilihan diaktifkan lagi.") },
    )

    /** Urutan melekat pada grup (berlaku di semua menu pemakainya); posisi di menu ini menjadi sortOrder. */
    fun moveGroup(index: Int, delta: Int) {
        val order = myGroups().toMutableList()
        if (index + delta !in order.indices) return
        order.add(index + delta, order.removeAt(index))
        save({
            order.forEachIndexed { i, g -> if (g.sortOrder != i) api.updateModifierGroup(g.id, buildJsonObject { put("sortOrder", i) }) }
        }, {})
    }

    private suspend fun latestGroup(id: String): ModifierGroupFull =
        api.modifierGroups().firstOrNull { it.id == id } ?: throw IllegalStateException(GROUP_GONE)

    /** PUT mengganti seluruh isi grup: ambil anggota terbaru dulu agar pilihan yang baru ditambah staf lain tidak terlepas. */
    fun moveOption(group: ModifierGroupFull, firstId: String, secondId: String) = save({
        val latest = latestGroup(group.id)
        val ids = latest.modifiers.map { it.id }.toMutableList()
        val a = ids.indexOf(firstId)
        val b = ids.indexOf(secondId)
        if (a < 0 || b < 0) return@save
        ids[a] = secondId
        ids[b] = firstId
        api.setGroupModifiers(group.id, buildJsonObject { putJsonArray("modifierIds") { ids.forEach { add(it) } } })
    }, {})

    /** PUT mengganti seluruh daftar: ambil tautan terbaru dulu agar tambahan yang baru dipasang staf lain tidak ikut terhapus. */
    fun detachGroup(group: ModifierGroupFull) {
        _state.update { it.copy(menuFor = null) }
        save({
            // Anggota grup terbaru: pilihan yang baru ditambah staf lain ke grup ini juga ikut dilepas.
            val members = latestGroup(group.id).modifiers.map { it.id }.toSet()
            val latest = api.product(productId)
            api.setProductModifiers(productId, buildJsonObject { putJsonArray("modifierIds") { latest.modifiers.filter { it.id !in members }.forEach { add(it.id) } } })
        }, { done("${group.name} dilepas dari menu ini.", closePanel = false) })
    }

    fun toggleGroupActive(group: ModifierGroupFull) {
        _state.update { it.copy(menuFor = null) }
        save({ api.updateModifierGroup(group.id, buildJsonObject { put("isActive", !group.isActive) }) }, {
            done(if (group.isActive) "Grup dinonaktifkan." else "Grup diaktifkan lagi.", closePanel = false)
        })
    }

    fun deleteGroup(group: ModifierGroupFull) {
        _state.update { it.copy(menuFor = null) }
        save({ api.deleteModifierGroup(group.id) }, { done("Grup dihapus.", closePanel = false) })
    }

    fun attachExistingGroup() {
        val id = _state.value.existingId ?: return
        save({ api.attachProductGroup(productId, id) }, { done("Grup dipasang ke menu ini.") })
    }

    fun attachExtras() {
        val picked = _state.value.extrasPicked
        save({ api.addProductModifiers(productId, buildJsonObject { putJsonArray("modifierIds") { picked.forEach { add(it) } } }) }, { done("Tambahan dipasang ke menu ini.") })
    }
}
