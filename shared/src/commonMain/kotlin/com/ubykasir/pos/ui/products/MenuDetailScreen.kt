package com.ubykasir.pos.ui.products

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.lineUnitPrice
import com.ubykasir.pos.data.ModifierDto
import com.ubykasir.pos.data.ModifierGroupFull
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.FeatureNotice
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PillTabs
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TabItem
import com.ubykasir.pos.ui.theme.fs
import com.ubykasir.pos.ui.pos.ChoiceMark
import com.ubykasir.pos.ui.pos.ChoiceSection
import com.ubykasir.pos.ui.pos.chosenModifiers
import com.ubykasir.pos.ui.pos.groupCaption
import com.ubykasir.pos.ui.pos.isRadio
import com.ubykasir.pos.ui.pos.pickerGroups
import com.ubykasir.pos.ui.pos.toggleChoice
import com.ubykasir.pos.ui.pos.ungroupedModifiers
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.theme.Lv

// Tombol minimal 44dp (pola TAP web) agar nyaman di HP dan tablet.
private val TAP = 44.dp
private fun priceText(price: Double) = if (price > 0) "+${formatIDR(price)}" else "Gratis"
private fun names(products: List<ProductDto>) = products.joinToString(", ") { it.name }
private fun ruleTone(minSelect: Int) = if (minSelect > 0) BadgeTone.OUT else BadgeTone.MUTED

@Composable
private fun Small(text: String, onClick: () -> Unit, variant: ButtonVariant = ButtonVariant.DEFAULT, enabled: Boolean = true, modifier: Modifier = Modifier) =
    PosButton(text, onClick, modifier, variant = variant, size = ButtonSize.SM, enabled = enabled, height = TAP)

/** Halaman Detail menu (P-012b) di dalam tab Produk & HPP; "Ubah info" dan "Resep" memakai dialog Produk yang sudah ada. */
@Composable
fun MenuDetailScreen(staff: StaffDto, vm: MenuDetailViewModel, products: ProductsViewModel) {
    val state by vm.state.collectAsState()
    val productState by vm.product.state.collectAsState()
    val groupsState by vm.groups.state.collectAsState()
    val entitlementsState by vm.entitlements.state.collectAsState()
    vm.allProducts.state.collectAsState().value
    if (state.panel == Panel.Extras) vm.modifiers.state.collectAsState().value
    val back = { vm.requestLeave(products::closeDetail) }
    com.ubykasir.pos.ui.components.SystemBackHandler(back)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth >= 840.dp
        // Dua kolom: halaman tidak digulir; kiri dan kanan punya gulir sendiri agar pratinjau tetap terlihat saat mengisi formulir.
        Column(Modifier.fillMaxSize().then(if (wide) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(mainPadding(maxWidth))) {
            val product = productState.data?.product
            if (product != null) T("Produk & HPP  ›  ${product.name}", 11, Lv.muted, modifier = Modifier.padding(bottom = 4.dp))
            PageHeader("Detail menu", "Atur info menu dan pilihan yang ditanyakan ke pelanggan saat pesan.") {
                Small("← Kembali ke daftar", back)
                if (product != null && vm.hppEnabled() && vm.modEnabled() && vm.allowed(staff)) Small("Resep", { products.openRecipe(product) })
                if (product != null && !wide && vm.modEnabled() && vm.allowed(staff)) Small("Lihat tampilan di kasir", { vm.setPreviewOpen(true) }, ButtonVariant.SOFT)
            }
            when {
                !vm.allowed(staff) -> EmptyState("Halaman ini hanya untuk pemilik atau manajer", "Minta pemilik toko untuk mengatur pilihan menu.")
                entitlementsState.isLoading -> LoadingState("Memuat...")
                !vm.modEnabled() -> FeatureNotice(staff, "mod")
                productState.isLoading -> LoadingState("Memuat menu...")
                productState.isError -> ErrorState(description = productState.error, onRetry = vm.product::refresh)
                product == null -> EmptyState("Menu tidak ditemukan", "Menu ini sudah dihapus atau bukan milik outlet ini.")
                wide -> Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Settings(vm, product, products, groupsState.isLoading, groupsState.error)
                    }
                    Column(Modifier.width(360.dp).fillMaxHeight().verticalScroll(rememberScrollState())) { Preview(vm, Modifier.fillMaxWidth()) }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Settings(vm, product, products, groupsState.isLoading, groupsState.error) }
            }
        }
    }
    if (state.previewOpen) PosModal({ vm.setPreviewOpen(false) }, bottomSheet = true) { Preview(vm, Modifier.fillMaxWidth()) }
    if (state.leaveAsk) PosModal(vm::cancelLeave, "Ada isian yang belum disimpan. Tetap keluar?", "Isian yang belum disimpan akan hilang.", maxWidth = 384.dp, footer = {
        PosButton("Batal", vm::cancelLeave, Modifier.weight(1f), variant = ButtonVariant.GHOST, height = TAP)
        PosButton("Tetap keluar", vm::confirmLeave, Modifier.weight(1f), variant = ButtonVariant.DANGER, height = TAP)
    }) {}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Settings(vm: MenuDetailViewModel, product: ProductDto, products: ProductsViewModel, groupsLoading: Boolean, groupsError: String?) {
    val state by vm.state.collectAsState()
    val myGroups = vm.myGroups()
    val extras = vm.extras()
    PosCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T(product.name, 17, weight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Badge(statusLabel(product.stockStatus), statusTone(product.stockStatus))
                    if (product.modifiersIncomplete) Badge("Pilihan menu belum lengkap", BadgeTone.OUT)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column { T("Harga", 10, Lv.muted); T(formatIDR(product.price), 12, Lv.action, FontWeight.SemiBold) }
                    Column { T("Kategori", 10, Lv.muted); T(product.category.name, 12, weight = FontWeight.SemiBold) }
                    Column { T("Pilihan", 10, Lv.muted); T("${myGroups.size} grup · ${extras.size} tambahan", 12, weight = FontWeight.SemiBold) }
                }
            }
            Small("Ubah info", { products.openEdit(product) })
        }
    }

    PosCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.padding(end = 8.dp)) {
                    T("Pilihan untuk pelanggan", 15, weight = FontWeight.Bold)
                    T("Kasir dan pelanggan akan ditanya ini saat memesan menu ini. Pakai ↑ ↓ untuk ubah urutan.", 11, Lv.muted)
                }
                if (state.panel !is Panel.Group) PosButton("+ Tambah grup pilihan", vm::openNewGroup, variant = ButtonVariant.DARK, height = TAP)
            }
            when {
                groupsLoading -> LoadingState("Memuat grup...")
                groupsError != null -> ErrorState(description = groupsError, onRetry = vm.groups::refresh)
                else -> {
                    if (myGroups.isEmpty() && state.panel !is Panel.Group) T("Belum ada grup pilihan. Contoh: Saus steak (Wajib pilih 1), Level pedas (Pilih 1 sampai 2).", 11, Lv.muted)
                    myGroups.forEachIndexed { index, group -> GroupCard(vm, group, index, myGroups.size) }
                    if (state.panel is Panel.Group) NewGroupForm(vm)
                }
            }
        }
    }

    PosCard(Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.padding(end = 8.dp)) {
                    T("Tambahan", 15, weight = FontWeight.Bold)
                    T("Boleh dipilih bebas, tidak wajib. Contoh: ekstra kentang.", 11, Lv.muted)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosButton("Pakai tambahan yang sudah ada", vm::openExtras, height = TAP)
                    PosButton("+ Tambah tambahan", { vm.openOption(null) }, height = TAP)
                }
            }
            if (!groupsLoading && groupsError == null) {
                if (extras.isEmpty()) T("Belum ada tambahan.", 11, Lv.muted)
                extras.forEach { m -> OptionRow(vm, m, null, null, null, null) }
            }
            AddOptionEditor(vm, null, "Tambahan baru")
            if (state.panel == Panel.Extras) ExtrasPicker(vm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupCard(vm: MenuDetailViewModel, group: ModifierGroupFull, index: Int, count: Int) {
    val state by vm.state.collectAsState()
    val options = vm.optionsOf(group)
    val users = vm.usersOf(group)
    val activeCount = options.count { it.isActive }
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.line, shape)) {
        Column(Modifier.fillMaxWidth().background(Lv.soft).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                T(group.name, 13, weight = FontWeight.Bold)
                Badge(groupCaption(com.ubykasir.pos.data.ModifierGroupDto(minSelect = group.minSelect, maxSelect = group.maxSelect)), ruleTone(group.minSelect))
                if (!group.isActive) Badge("Nonaktif")
                if (group.isActive && group.minSelect > activeCount) Badge("Pilihan menu belum lengkap", BadgeTone.OUT)
                if (users.isNotEmpty()) T("Dipakai juga di ${names(users)}", 10, Lv.muted)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Small("↑", { vm.moveGroup(index, -1) }, ButtonVariant.GHOST, enabled = index > 0 && !state.saving)
                Small("↓", { vm.moveGroup(index, 1) }, ButtonVariant.GHOST, enabled = index < count - 1 && !state.saving)
                Small("Ubah aturan", { vm.openRule(group) })
                Small("⋯", { vm.toggleMenu(group.id) }, ButtonVariant.GHOST)
            }
            if (state.menuFor == group.id) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Small("Lepas dari menu ini", { vm.detachGroup(group) }, enabled = !state.saving)
                Small(if (group.isActive) "Nonaktifkan grup" else "Aktifkan lagi", { vm.toggleGroupActive(group) }, enabled = !state.saving)
                if (vm.canDeleteGroup(group)) Small("Hapus grup", { vm.deleteGroup(group) }, ButtonVariant.DANGER, enabled = !state.saving)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val panel = state.panel
            if (panel is Panel.Rule && panel.groupId == group.id) RuleForm(vm, group, users)
            options.forEachIndexed { i, m -> OptionRow(vm, m, group, options.getOrNull(i - 1), options.getOrNull(i + 1), vm.missingIn(group, m.id)) }
            if (!AddOptionEditor(vm, group.id, "Tambah pilihan ke ${group.name}")) Small("+ Tambah pilihan ke ${group.name}", { vm.openOption(group.id) }, ButtonVariant.GHOST)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionRow(vm: MenuDetailViewModel, m: ModifierDto, group: ModifierGroupFull?, prev: ModifierDto?, next: ModifierDto?, missing: List<ProductDto>?) {
    val state by vm.state.collectAsState()
    val panel = state.panel
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        if (panel is Panel.Option && panel.modifierId == m.id) {
            OptionEditor(vm, "Ubah ${m.name}", { vm.submitOption(group?.id, m.id) }) {
                Small(if (m.isActive) "Nonaktifkan" else "Aktifkan lagi", { vm.toggleOptionActive(m) }, if (m.isActive) ButtonVariant.DANGER else ButtonVariant.SOFT, enabled = !state.saving)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        T(m.name, 12)
                        if (!m.isActive) Badge("Nonaktif")
                    }
                    if (!missing.isNullOrEmpty()) T("Belum terpasang di ${names(missing)}", 10, Lv.low)
                }
                T(priceText(m.price), 11, Lv.muted)
                if (group != null) {
                    Small("↑", { prev?.let { vm.moveOption(group, m.id, it.id) } }, ButtonVariant.GHOST, enabled = prev != null && !state.saving)
                    Small("↓", { next?.let { vm.moveOption(group, m.id, it.id) } }, ButtonVariant.GHOST, enabled = next != null && !state.saving)
                }
                Small("Ubah", { vm.openOption(group?.id, m) }, ButtonVariant.GHOST)
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 1.dp).background(Lv.line))
    }
}

/** Baris isian pilihan baru di dalam kartu grup (atau Tambahan); true bila sedang tampil. */
@Composable
private fun AddOptionEditor(vm: MenuDetailViewModel, groupId: String?, label: String): Boolean {
    val panel = vm.state.collectAsState().value.panel
    if (panel !is Panel.Option || panel.modifierId != null || panel.groupId != groupId) return false
    OptionEditor(vm, label, { vm.submitOption(groupId) })
    return true
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionEditor(vm: MenuDetailViewModel, label: String, onSave: () -> Unit, extra: (@Composable () -> Unit)? = null) {
    val state by vm.state.collectAsState()
    val draft = state.optionDraft
    val errors = state.optionErrors
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.action, shape).background(Lv.soft).padding(8.dp).semantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Nama pilihan", error = errors.name, modifier = Modifier.weight(1f)) {
                PosInput(draft.name, { vm.setOptionDraft(draft.copy(name = it.take(60))) }, height = TAP, label = "Nama pilihan")
            }
            Field("Harga (Rp)", hint = "Isi 0 bila gratis.", error = errors.price, modifier = Modifier.width(140.dp)) {
                PriceInput(draft.price, { vm.setOptionDraft(draft.copy(price = it)) }, "Harga pilihan")
            }
        }
        errors.server?.let { T(it, 11, Lv.out) }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            extra?.invoke()
            Small("Batal", vm::close, ButtonVariant.GHOST)
            Small(if (state.saving) "Menyimpan..." else "Simpan", onSave, ButtonVariant.DARK, enabled = !state.saving)
        }
    }
}

@Composable
private fun RuleFields(vm: MenuDetailViewModel) {
    val state by vm.state.collectAsState()
    val draft = state.groupDraft
    val errors = state.groupErrors
    @Composable
    fun Choice(rule: GroupRule, title: String, hint: String, body: (@Composable () -> Unit)? = null) {
        val active = draft.rule == rule
        val shape = RoundedCornerShape(12.dp)
        Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, if (active) Lv.action else Lv.line, shape).background(if (active) Lv.soft else Lv.surface)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = TAP).clickable(role = Role.RadioButton) { vm.setGroupDraft(draft.copy(rule = rule)) }.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(active, true, radio = true)
                Column { T(title, 12, weight = FontWeight.SemiBold); T(hint, 10, Lv.muted) }
            }
            if (active) body?.invoke()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Pelanggan harus memilih bagaimana?", 10, Lv.muted, FontWeight.SemiBold)
        Choice(GroupRule.ONE, "Wajib pilih satu", "Harus pilih tepat 1. Contoh: saus steak.")
        Choice(GroupRule.MANY, "Boleh pilih beberapa", "Atur jumlahnya di bawah.") {
            Column(Modifier.padding(start = 40.dp, end = 12.dp, bottom = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Paling sedikit", error = errors.min, modifier = Modifier.weight(1f)) {
                        PosInput(draft.min, { vm.setGroupDraft(draft.copy(min = it)) }, height = TAP, keyboardType = KeyboardType.Number, label = "Paling sedikit")
                    }
                    Field("Paling banyak", error = errors.max, modifier = Modifier.weight(1f)) {
                        PosInput(draft.max, { vm.setGroupDraft(draft.copy(max = it)) }, height = TAP, keyboardType = KeyboardType.Number, label = "Paling banyak")
                    }
                }
                T("Isi 0 bila boleh dilewati.", 10, Lv.faint, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleForm(vm: MenuDetailViewModel, group: ModifierGroupFull, users: List<ProductDto>) {
    val state by vm.state.collectAsState()
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.action, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Nama grup", error = state.groupErrors.name) {
            PosInput(state.groupDraft.name, { vm.setGroupDraft(state.groupDraft.copy(name = it.take(60))) }, height = TAP, label = "Nama grup")
        }
        RuleFields(vm)
        if (users.isNotEmpty()) T("Dipakai juga di ${names(users)}. Perubahan aturan dan nama berlaku juga di sana.", 11, Lv.low,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(BadgeTone.LOW.bg).padding(8.dp))
        state.groupErrors.server?.let { T(it, 11, Lv.out) }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Small("Batal", vm::close, ButtonVariant.GHOST)
            Small(if (state.saving) "Menyimpan..." else "Simpan aturan", { vm.submitRule(group) }, ButtonVariant.DARK, enabled = !state.saving)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewGroupForm(vm: MenuDetailViewModel) {
    val state by vm.state.collectAsState()
    val tab = (state.panel as? Panel.Group)?.tab ?: return
    val draft = state.groupDraft
    val errors = state.groupErrors
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(2.dp, Lv.action, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            T("Grup pilihan baru", 14, weight = FontWeight.Bold)
            PillTabs(listOf(TabItem("new", "Buat grup baru"), TabItem("existing", "Pakai grup yang sudah ada")), tab, vm::setTab)
        }
        if (tab == "new") {
            Field("Nama grup", hint = "Contoh: Saus steak, Level pedas, Nasi", error = errors.name) {
                PosInput(draft.name, { vm.setGroupDraft(draft.copy(name = it.take(60))) }, height = TAP, label = "Nama grup")
            }
            RuleFields(vm)
            vm.cashierText()?.let { T(it, 11, Lv.actionText, FontWeight.SemiBold, Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.accent).padding(8.dp)) }
            T("Pilihan di grup ini (nama dan harga tambahan, isi 0 bila gratis)", 10, Lv.muted, FontWeight.SemiBold)
            draft.rows.forEachIndexed { index, row ->
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        PosInput(row.name, { vm.setRow(index, row.copy(name = it.take(60))) }, Modifier.weight(1f), placeholder = "Nama pilihan", height = TAP, label = "Nama pilihan ${index + 1}")
                        Box(Modifier.width(112.dp)) { PriceInput(row.price, { vm.setRow(index, row.copy(price = it)) }, "Harga pilihan ${index + 1}") }
                        Small("↑", { vm.moveRow(index, -1) }, ButtonVariant.GHOST, enabled = index > 0)
                        Small("↓", { vm.moveRow(index, 1) }, ButtonVariant.GHOST, enabled = index < draft.rows.size - 1)
                        Small("✕", { vm.removeRow(index) }, ButtonVariant.GHOST)
                    }
                    errors.row[index]?.name?.let { T(it, 10, Lv.out) }
                    errors.row[index]?.price?.let { T(it, 10, Lv.out) }
                }
            }
            errors.rows?.let { T(it, 10, Lv.out) }
            Small("+ Tambah pilihan", vm::addRow, ButtonVariant.GHOST)
            errors.server?.let { T(it, 11, Lv.out) }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                PosButton("Batal", vm::close, variant = ButtonVariant.GHOST, height = TAP)
                PosButton(if (state.saving) "Menyimpan..." else "Simpan grup", vm::submitGroup, variant = ButtonVariant.DARK, height = TAP, enabled = !state.saving)
            }
        } else {
            ExistingGroups(vm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExistingGroups(vm: MenuDetailViewModel) {
    val state by vm.state.collectAsState()
    val groups = vm.groups.value.data.orEmpty()
    val mine = vm.myGroups().map { it.id }.toSet()
    val keyword = state.search.trim().lowercase()
    T("Grup yang sama bisa dipakai di banyak menu. Ubah sekali, semua menu yang memakainya ikut berubah.", 11, Lv.muted)
    PosInput(state.search, vm::setSearch, placeholder = "Cari grup...", height = TAP, label = "Cari grup")
    if (groups.isEmpty()) T("Belum ada grup di outlet ini.", 11, Lv.muted)
    groups.filter { it.name.lowercase().contains(keyword) }.forEach { g ->
        val used = g.id in mine
        val active = g.modifiers.filter { it.isActive }
        val disabled = used || active.isEmpty()
        val users = vm.usersOf(g)
        val chosen = state.existingId == g.id
        val shape = RoundedCornerShape(12.dp)
        Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, if (chosen) Lv.action else Lv.line, shape)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = TAP).clickable(enabled = !disabled, role = Role.RadioButton) { vm.setExistingId(g.id) }.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(chosen, !disabled, radio = true)
                Column(Modifier.weight(1f)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        T(g.name, 12, if (disabled) Lv.muted else Lv.ink, FontWeight.Bold)
                        Badge(groupCaption(com.ubykasir.pos.data.ModifierGroupDto(minSelect = g.minSelect, maxSelect = g.maxSelect)), ruleTone(g.minSelect))
                        if (!g.isActive) Badge("Nonaktif")
                    }
                    val list = if (active.isNotEmpty()) active.joinToString(", ") { if (it.price > 0) "${it.name} ${priceText(it.price)}" else it.name } else "Belum ada pilihan aktif"
                    T(list + if (used) " · sudah dipakai menu ini" else if (users.isNotEmpty()) " · dipakai di ${names(users)}" else "", 10, Lv.muted)
                }
            }
            if (vm.canDeleteGroup(g)) Small("Hapus grup kosong", { vm.deleteGroup(g) }, ButtonVariant.DANGER, enabled = !state.saving, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        PosButton("Batal", vm::close, variant = ButtonVariant.GHOST, height = TAP)
        PosButton(if (state.saving) "Menyimpan..." else "Pakai di menu ini", vm::attachExistingGroup, variant = ButtonVariant.DARK, height = TAP, enabled = state.existingId != null && !state.saving)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtrasPicker(vm: MenuDetailViewModel) {
    val state by vm.state.collectAsState()
    val query by vm.modifiers.state.collectAsState()
    val candidates = vm.extraCandidates()
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(2.dp, Lv.action, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        T("Pakai tambahan yang sudah ada", 13, weight = FontWeight.Bold)
        when {
            query.isLoading -> LoadingState("Memuat tambahan...")
            query.isError -> ErrorState(description = query.error, onRetry = vm.modifiers::refresh)
            candidates.isEmpty() -> T("Semua tambahan aktif sudah terpasang di menu ini.", 11, Lv.muted)
        }
        candidates.forEach { m ->
            val checked = m.id in state.extrasPicked
            Row(
                Modifier.fillMaxWidth().heightIn(min = TAP).clickable(role = Role.Checkbox) { vm.toggleExtra(m.id, !checked) },
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(checked, true, radio = false)
                T(m.name, 12, modifier = Modifier.weight(1f))
                T(priceText(m.price), 11, Lv.muted)
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            PosButton("Batal", vm::close, variant = ButtonVariant.GHOST, height = TAP)
            PosButton(if (state.saving) "Menyimpan..." else "Pasang ke menu ini", vm::attachExtras, variant = ButtonVariant.DARK, height = TAP, enabled = state.extrasPicked.isNotEmpty() && !state.saving)
        }
    }
}

/** Pratinjau memakai bagian pemilih kasir (ChoiceSection) apa adanya; memilih di sini tidak menyimpan apa pun. */
@Composable
private fun Preview(vm: MenuDetailViewModel, modifier: Modifier) {
    val state by vm.state.collectAsState()
    val (product, highlight) = vm.preview()
    val selected = state.previewSelected
    val toggle: (String) -> Unit = { id -> vm.setPreviewSelected(toggleChoice(product, selected, id)) }
    PosCard(modifier, padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                T("Tampilan di kasir", 15, weight = FontWeight.Bold)
                T("Pratinjau ikut berubah saat Anda mengisi formulir. Tidak menyimpan apa pun.", 11, Lv.muted)
            }
            val shape = RoundedCornerShape(16.dp)
            Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Lv.line, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    T(product.name, 15, weight = FontWeight.Bold)
                    T("Pilih tambahan. Stok dihitung sesuai pilihan.", 10, Lv.muted)
                }
                pickerGroups(product).forEach { (group, choices) ->
                    val isNew = group.id in highlight
                    val frame = RoundedCornerShape(12.dp)
                    Column(if (isNew) Modifier.fillMaxWidth().clip(frame).border(2.dp, Lv.action, frame).padding(8.dp) else Modifier) {
                        if (isNew) Badge("Baru", BadgeTone.DARK, Modifier.padding(bottom = 4.dp))
                        ChoiceSection(toggle, product, group.name, groupCaption(group), choices, selected, radio = isRadio(group))
                    }
                }
                ungroupedModifiers(product).takeIf { it.isNotEmpty() }?.let { ChoiceSection(toggle, product, "Tambahan", null, it, selected, radio = false) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    T("Harga", 12, weight = FontWeight.SemiBold)
                    T(formatIDR(lineUnitPrice(product.price, chosenModifiers(product, selected).map { it.price })), 12, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Isian harga: bawaan "0", seluruh isi terpilih saat fokus agar langsung diketik ulang. */
@Composable
private fun PriceInput(value: String, onChange: (String) -> Unit, label: String, height: Dp = TAP) {
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    var selectAll by remember { mutableStateOf(false) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = field,
        onValueChange = { next ->
            // Ketukan yang memberi fokus ikut menaruh kursor; ganti sekali dengan pilih semua.
            field = if (selectAll && next.text == field.text) next.copy(selection = TextRange(0, next.text.length)) else next
            selectAll = false
            if (next.text != value) onChange(next.text)
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = TextStyle(color = Lv.ink, fontSize = fs(11)),
        cursorBrush = SolidColor(Lv.action),
        modifier = Modifier.fillMaxWidth().heightIn(min = height)
            .onFocusChanged { if (it.isFocused) { selectAll = true; field = field.copy(selection = TextRange(0, field.text.length)) } }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape).heightIn(min = height).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { inner() }
        },
    )
}
