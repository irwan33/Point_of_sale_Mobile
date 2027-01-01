package com.ubykasir.pos.ui.products

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.CategoryRef
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.DataTable
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.FeatureNotice
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.ModalActions
import com.ubykasir.pos.ui.components.NumberInput
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.PosSwitch
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.components.TwoColumns
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.theme.Lv

internal fun statusTone(status: String) = when (status) {
    "AVAILABLE" -> BadgeTone.OK
    "LOW", "SETUP" -> BadgeTone.LOW
    "OUT" -> BadgeTone.OUT
    else -> BadgeTone.DEFAULT
}

internal fun statusLabel(status: String) = when (status) {
    "AVAILABLE" -> "Tersedia"
    "LOW" -> "Menipis"
    "OUT" -> "Habis"
    else -> "Setup belum lengkap"
}

private fun channelLabel(channel: String) = if (channel == "WEB") "Web" else channel

@Composable
fun ProductsScreen(staff: StaffDto, vm: ProductsViewModel) {
    val productsState by vm.products.state.collectAsState()
    val entitlementsState by vm.entitlements.state.collectAsState()
    vm.categories.state.collectAsState().value
    vm.state.collectAsState().value
    // State dibaca di tingkat ini (bukan hanya di dalam BoxWithConstraints) agar daftar ikut diperbarui setelah Simpan.
    entitlementsState.data
    productsState.data
    val hpp = vm.hppEnabled()
    val manual = vm.manualHpp()
    val view = vm.state.collectAsState().value.view
    val products = vm.visibleProducts()
    val detailId = vm.state.collectAsState().value.detailId
    if (detailId != null) {
        MenuDetailScreen(staff, com.ubykasir.pos.ui.koinViewModel<MenuDetailViewModel>("menu-detail-$detailId", detailId), vm)
        ProductModals(vm)
        return
    }
    val open: ((ProductDto) -> Unit)? = if (vm.canOpenDetail(staff)) { p -> vm.openDetail(staff, p.id) } else null

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sm = maxWidth >= 640.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth))) {
            PageHeader("Produk & HPP", "Harga, HPP, margin, kapasitas, resep, dan publikasi kanal.") {
                if (vm.canManageCategories(staff)) PosButton("Kelola kategori", { vm.openManage(true) }, size = ButtonSize.SM)
                PosButton("+ Kategori", { vm.openCategory(true) }, size = ButtonSize.SM)
                PosButton("+ Produk", vm::openNew, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                PosButton("Muat ulang", vm.products::refresh, size = ButtonSize.SM)
            }
            if (!hpp && !manual && entitlementsState.data != null) FeatureNotice(staff, "hpp")
            if (!productsState.isLoading && !productsState.isError) {
                Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PosButton("Aktif (${vm.activeCount()})", { vm.setView(ProductView.ACTIVE) }, variant = if (view == ProductView.ACTIVE) ButtonVariant.DARK else ButtonVariant.DEFAULT, size = ButtonSize.SM)
                    PosButton("Nonaktif (${vm.inactiveCount()})", { vm.setView(ProductView.INACTIVE) }, variant = if (view == ProductView.INACTIVE) ButtonVariant.DARK else ButtonVariant.DEFAULT, size = ButtonSize.SM)
                }
            }
            if (!productsState.isLoading && !productsState.isError && productsState.data.orEmpty().isNotEmpty()) CategoryChips(vm, sm)
            val activeCategory = vm.chipCategories().firstOrNull { it.id == vm.activeCategoryId() }
            when {
                productsState.isLoading -> LoadingState("Memuat produk...")
                productsState.isError -> ErrorState(description = productsState.error.orEmpty(), onRetry = vm.products::refresh)
                products.isEmpty() && activeCategory != null -> {
                    if (view == ProductView.ACTIVE) EmptyState("Belum ada menu di kategori ${activeCategory.name}", "Tambahkan menu, atau pilih kategori lain.")
                    else EmptyState("Tidak ada menu nonaktif di kategori ${activeCategory.name}", "Menu yang dinonaktifkan muncul di sini.")
                    PosButton("Lihat semua kategori", { vm.setCategoryFilter(null) }, size = ButtonSize.SM, height = 44.dp)
                }
                products.isEmpty() -> if (view == ProductView.ACTIVE) EmptyState("Belum ada produk", "Tambahkan produk pertama.") else EmptyState("Tidak ada produk nonaktif", "Produk yang dihapus atau dinonaktifkan muncul di sini.")
                sm -> ProductTable(vm, products, hpp, manual, open)
                else -> products.forEach { ProductCard(vm, it, hpp, manual, open) }
            }
        }
    }
    ProductModals(vm)
}

/** Chip kategori P-013: "Semua N" + satu chip per kategori; ponsel satu baris geser, tablet/web melipat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(vm: ProductsViewModel, sm: Boolean) {
    // Dibaca agar chip ikut digambar ulang: parameter (vm, sm) tidak berubah sehingga Compose melewati fungsi ini.
    vm.state.collectAsState().value
    vm.categories.state.collectAsState().value
    vm.products.state.collectAsState().value
    val active = vm.activeCategoryId()
    val chips: @Composable () -> Unit = {
        PosButton("Semua ${vm.viewCount()}", { vm.setCategoryFilter(null) }, variant = if (active == null) ButtonVariant.DARK else ButtonVariant.DEFAULT, size = ButtonSize.SM, height = 44.dp)
        vm.shownChips().forEach { category ->
            PosButton("${category.name} ${vm.countIn(category.id)}", { vm.setCategoryFilter(category.id) }, variant = if (active == category.id) ButtonVariant.DARK else ButtonVariant.DEFAULT, size = ButtonSize.SM, height = 44.dp)
        }
    }
    if (sm) FlowRow(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { chips() }
    else Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { chips() }
}

private fun hppText(product: ProductDto, manual: Boolean) = product.hpp?.let(::formatIDR) ?: if (manual) "Belum diisi" else "-"
private fun marginText(product: ProductDto) = product.marginPercent?.let { "${jsNumberString(it)}%" } ?: "-"
private fun capacityText(product: ProductDto) = if (!product.isTracked) "∞" else if (product.stockStatus == "SETUP") "-" else product.capacity?.let(::jsNumberString) ?: "-"

/** Keputusan pemilik: hanya sel Produk (nama + kategori, min 48dp) membuka Detail menu; kolom lain dan tombol tidak. */
private fun productCell(p: ProductDto, open: ((ProductDto) -> Unit)?): Modifier =
    if (open == null) Modifier else Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Buka detail ${p.name}") { open(p) }

@Composable
private fun Actions(vm: ProductsViewModel, product: ProductDto, hpp: Boolean, manual: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hpp) PosButton("Resep", { vm.openRecipe(product) }, size = ButtonSize.SM)
        PosButton("Edit", { vm.openEdit(product) }, size = ButtonSize.SM)
        PosButton("Nonaktifkan", { vm.askDelete(product) }, size = ButtonSize.SM)
        PosButton("Hapus", { vm.askPurge(product) }, size = ButtonSize.SM, textColor = Lv.out)
    }
}

@Composable
private fun InactiveActions(vm: ProductsViewModel, product: ProductDto) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PosButton("Aktifkan", { vm.activate(product) }, size = ButtonSize.SM)
        PosButton("Hapus", { vm.askPurge(product) }, size = ButtonSize.SM, textColor = Lv.out)
    }
}

@Composable
private fun ChannelSwitch(vm: ProductsViewModel, product: ProductDto, channel: String) =
    PosSwitch(product.publishedChannels[channel] == true, { vm.toggleChannel(product, channel, it) }, enabled = product.isActive, ariaLabel = "Publikasi ${product.name} di $channel")

@Composable
private fun ProductTable(vm: ProductsViewModel, products: List<ProductDto>, hpp: Boolean, manual: Boolean, open: ((ProductDto) -> Unit)?) {
    val channels = vm.channels()
    // Kolom mengikuti web: QTY hanya HPP manual; HPP/Margin bila HPP aktif atau manual; Kapasitas/Pembatas hanya HPP resep.
    val columns = buildList {
        add("produk" to ("Produk" to false))
        add("harga" to ("Harga" to true))
        if (manual) add("qty" to ("QTY" to true))
        if (hpp || manual) add("hpp" to ((if (manual) "HPP" else "HPP bahan") to true))
        if (hpp || manual) add("margin" to ("Margin" to true))
        if (hpp) add("kapasitas" to ("Kapasitas" to true))
        if (hpp) add("pembatas" to ("Pembatas" to false))
        channels.forEach { add("ch:$it" to (channelLabel(it) to false)) }
        add("status" to ("Status" to false))
        add("aksi" to ("" to true))
    }
    val weights = columns.map { (key) -> when { key == "produk" -> 1.8f; key.startsWith("ch:") -> 0.7f; key == "status" -> 1.5f; key == "hpp" -> 1.3f; else -> 1f } }
    // Kolom aksi selebar tombolnya (Resep, Edit, Nonaktifkan, Hapus) agar tidak terpotong di tablet 7 inci (1024dp).
    val widths = columns.map { (key) -> if (key == "aksi") (if (hpp) 330.dp else 250.dp) else null }
    DataTable(columns.map { it.second }, weights, products.size, widths) { row, column ->
        val p = products[row]
        when (val key = columns[column].first) {
            "produk" -> Column(productCell(p, open), verticalArrangement = Arrangement.Center) {
                T(p.name, 11, weight = FontWeight.Bold)
                T(p.category.name + if (!p.isTracked && !manual) " · tidak dilacak stok" else "", 10, Lv.muted)
            }
            "harga" -> T(formatIDR(p.price), 11)
            "qty" -> T("${p.stockQty ?: 0}", 11)
            "hpp" -> T(hppText(p, manual), 11)
            "margin" -> T(marginText(p), 11)
            "kapasitas" -> T(capacityText(p), 11)
            "pembatas" -> T(p.limitingIngredient?.ingredientName ?: "-", 11)
            "status" -> if (p.isActive) Badge(statusLabel(p.stockStatus), statusTone(p.stockStatus), maxLines = 2) else Badge("Nonaktif", BadgeTone.OUT) // "Setup belum lengkap" tidak muat 1 baris di 1024dp
            "aksi" -> if (p.isActive) Actions(vm, p, hpp, manual) else InactiveActions(vm, p)
            else -> ChannelSwitch(vm, p, key.removePrefix("ch:"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductCard(vm: ProductsViewModel, p: ProductDto, hpp: Boolean, manual: Boolean, open: ((ProductDto) -> Unit)?) {
    PosCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).then(productCell(p, open)), verticalArrangement = Arrangement.Center) {
                    T(p.name, 13, weight = FontWeight.Bold)
                    T(p.category.name + if (!p.isTracked && !manual) " · tidak dilacak stok" else "", 10, Lv.muted)
                }
                if (p.isActive) Badge(statusLabel(p.stockStatus), statusTone(p.stockStatus)) else Badge("Nonaktif", BadgeTone.OUT)
            }
            val facts = buildList {
                add(formatIDR(p.price))
                if (manual) add("QTY ${p.stockQty ?: 0}")
                if (hpp || manual) add("${if (manual) "HPP" else "HPP bahan"} ${hppText(p, manual)}")
                if (hpp || manual) add("margin ${marginText(p)}")
                if (hpp) add("kapasitas ${capacityText(p)}")
                if (hpp) p.limitingIngredient?.let { add("dibatasi ${it.ingredientName}") }
            }
            T(facts.joinToString(" · "), 11, Lv.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                vm.channels().forEach { channel ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        T(channelLabel(channel), 11)
                        ChannelSwitch(vm, p, channel)
                    }
                }
            }
            if (p.isActive) Actions(vm, p, hpp, manual) else InactiveActions(vm, p)
        }
    }
}

@Composable
private fun ProductFields(form: ProductForm, set: (ProductForm) -> Unit, categories: List<CategoryRef>, manual: Boolean, uploading: Boolean, onImage: (ByteArray) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Nama produk") { TextInput(form.name, { set(form.copy(name = it)) }) }
        TwoColumns(
            { Field("Harga") { NumberInput(form.price, { set(form.copy(price = it)) }) } },
            { Field("Kategori") { SelectField(form.categoryId, { set(form.copy(categoryId = it)) }, categories.map { it.id to it.name }) } },
        )
        val others = categories.filter { it.id != form.categoryId }
        if (others.isNotEmpty()) {
            Field("Masuk juga ke kategori") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { category ->
                        val on = category.id in form.extraCategoryIds
                        PosButton(
                            category.name,
                            { set(form.copy(extraCategoryIds = if (on) form.extraCategoryIds - category.id else form.extraCategoryIds + category.id)) },
                            variant = if (on) ButtonVariant.DARK else ButtonVariant.DEFAULT, size = ButtonSize.SM, height = 44.dp,
                        )
                    }
                }
            }
        }
        Field("Deskripsi") { TextInput(form.description, { set(form.copy(description = it)) }) }
        Field("Gambar (opsional)", hint = "JPG, PNG, atau WebP; dikecilkan otomatis") {
            val pick = com.ubykasir.pos.ui.components.rememberImagePicker(onImage)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (form.imageUrl.isNotEmpty()) coil3.compose.AsyncImage(
                    form.imageUrl, "Gambar produk", Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, Lv.line, RoundedCornerShape(10.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                PosButton(if (uploading) "Mengunggah..." else if (form.imageUrl.isEmpty()) "Pilih gambar" else "Ganti gambar", pick, size = ButtonSize.SM, variant = ButtonVariant.SOFT, enabled = !uploading)
                if (form.imageUrl.isNotEmpty() && !uploading) PosButton("Hapus", { set(form.copy(imageUrl = "")) }, size = ButtonSize.SM, variant = ButtonVariant.GHOST)
            }
        }
        if (manual) {
            Field("HPP per porsi (opsional)", hint = "Modal bahan per porsi; dipakai Laba Rugi") { NumberInput(form.costPrice, { set(form.copy(costPrice = it)) }) }
            Field("QTY dijual", hint = "Stok produk; berkurang tiap terjual, kosong atau 0 = habis") { NumberInput(form.stockQty, { set(form.copy(stockQty = it)) }) }
        } else {
            T("Produk baru berstatus “Setup belum lengkap” sampai resep diisi.", 10, Lv.muted)
        }
    }
}

@Composable
private fun ProductModals(vm: ProductsViewModel) {
    val state by vm.state.collectAsState()
    val categories = vm.categories.state.collectAsState().value.data.orEmpty()
    // Web: query bahan hanya aktif bila paket punya Inventori.
    val ingredients = if (vm.hasFeature("inv")) vm.ingredients.state.collectAsState().value.data.orEmpty() else emptyList()
    val manual = vm.manualHpp()
    if (state.categoryOpen) PosModal(
        { vm.openCategory(false) }, "Kategori baru", "Kategori dipakai untuk mengelompokkan produk di katalog POS.", maxWidth = 384.dp,
        footer = { ModalActions({ vm.openCategory(false) }, vm::createCategory, if (state.saving) "Menyimpan..." else "Simpan kategori", vm.canCreateCategory()) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Nama kategori") { TextInput(state.categoryName, vm::setCategoryName, "Contoh: Coffee") }
        }
    }
    if (state.manageOpen) ManageCategoriesModal(vm)
    if (state.newOpen) PosModal(vm::closeNew, "Produk baru", maxWidth = 384.dp, footer = { ModalActions(vm::closeNew, vm::createProduct, "Buat produk", vm.canCreate()) }) {
        ProductFields(state.productForm, vm::setProductForm, categories, manual, state.imageUploading, vm::uploadImage)
    }
    state.editProduct?.let { product ->
        PosModal(
            vm::closeEdit, "Edit ${product.name}", if (manual) "Mengubah HPP tidak mengubah HPP pesanan yang sudah dikonfirmasi." else "HPP dihitung dari resep; ubah lewat tombol Resep.", maxWidth = 384.dp,
            footer = { ModalActions(vm::closeEdit, vm::saveEdit, if (state.saving) "Menyimpan..." else "Simpan", vm.canEdit()) },
        ) { ProductFields(state.editForm, vm::setEditForm, categories, manual, state.imageUploading, vm::uploadImage) }
    }
    state.deleteProduct?.let { product ->
        PosModal(
            { vm.askDelete(null) }, "Nonaktifkan ${product.name}?", "Produk hilang dari daftar, kasir, QR, dan website. Riwayat pesanan dan laporan tetap menyimpannya. Bisa diaktifkan lagi dari filter Nonaktif.", maxWidth = 384.dp,
            footer = { ModalActions({ vm.askDelete(null) }, vm::deleteProduct, if (state.saving) "Menonaktifkan..." else "Nonaktifkan produk", !state.saving) },
        ) { T("Tindakan ini tercatat di audit log.", 13, Lv.muted) }
    }
    state.purgeProduct?.let { product ->
        PosModal(
            { vm.askPurge(null) }, "Hapus menu permanen?", maxWidth = 384.dp,
            footer = { ModalActions({ vm.askPurge(null) }, vm::purgeProduct, if (state.saving) "Menghapus..." else "Ya, hapus permanen", !state.saving) },
        ) {
            T(
                "Apakah Anda yakin akan menghapus menu ${product.name} secara permanen? Menu beserta resep dan pengaturan kanalnya hilang dan tidak dapat dibatalkan. Riwayat pesanan dan laporan tetap menyimpan nama dan harganya. Kalau hanya ingin menyembunyikan, pakai Nonaktifkan.",
                13, Lv.muted,
            )
        }
    }
    state.recipeProduct?.let { product ->
        val description = "Harga ${formatIDR(product.price)}" + (product.hpp?.let { " · HPP ${formatIDR(it)} · margin ${jsNumberString(product.marginPercent ?: 0.0)}%" } ?: "")
        val soft = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).border(1.dp, Lv.line, RoundedCornerShape(8.dp)).padding(12.dp)
        PosModal(vm::closeRecipe, product.name, description, maxWidth = 672.dp, footer = { ModalActions(vm::closeRecipe, vm::saveRecipe, "Simpan resep", !state.saving) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(soft, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T("Produk tidak dilacak stok", 11)
                        T("Selalu tersedia, tanpa pemakaian bahan", 10, Lv.muted)
                    }
                    PosSwitch(!state.recipeTracked, { vm.setRecipeTracked(!it) }, ariaLabel = "Produk tidak dilacak stok")
                }
                if (state.recipeTracked) {
                    val options = listOf("" to "Pilih bahan") + ingredients.map { it.id to "${it.name} (${it.baseUnit})" }
                    state.recipeRows.forEachIndexed { index, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SelectField(row.ingredientId, { vm.updateRecipeRow(index, row.copy(ingredientId = it)) }, options, Modifier.weight(1f))
                            Column(Modifier.width(72.dp)) { NumberInput(row.quantity, { vm.updateRecipeRow(index, row.copy(quantity = it)) }, "Qty") }
                            PosButton("×", { vm.removeRecipeRow(index) }, variant = ButtonVariant.DANGER, size = ButtonSize.ICON, modifier = Modifier.width(32.dp))
                        }
                    }
                    PosButton("+ Tambah bahan", vm::addRecipeRow, size = ButtonSize.SM)
                }
                if (product.modifiers.isNotEmpty()) {
                    T("Tambahan: " + product.modifiers.joinToString(", ") { "${it.name} (+${formatIDR(it.price)})" }, 10, Lv.muted)
                }
                Column(soft) {
                    T("Kapasitas: ${product.capacity?.let(::jsNumberString) ?: "∞"} porsi" + (product.limitingIngredient?.let { " · dibatasi ${it.ingredientName}" } ?: ""), 10, Lv.muted)
                }
            }
        }
    }
}


@Composable
private fun ManageCategoriesModal(vm: ProductsViewModel) {
    val state by vm.state.collectAsState()
    val categoriesState by vm.categories.state.collectAsState()
    // Daftar dihitung di sini, jadi kedua sumbernya dibaca di sini: tanpa ini tambah/hapus kategori baru tampil setelah modal dibuka ulang.
    val rows = remember(categoriesState.data, state.order) { vm.orderedCategories() }
    PosModal(
        { vm.openManage(false) }, "Kelola kategori", "Urutan di sini dipakai di kasir dan di filter produk. Kategori berlaku untuk outlet ini saja.", maxWidth = 520.dp,
        footer = { PosButton("Selesai", { vm.openManage(false) }, Modifier.weight(1f), variant = ButtonVariant.DARK, height = 44.dp) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PosButton("+ Kategori baru", { vm.openCategory(true) }, size = ButtonSize.SM, height = 44.dp)
            state.orderFailed?.let {
                T("Urutan belum tersimpan. Periksa internet, lalu coba lagi.", 12, Lv.out)
                PosButton("Coba lagi", vm::retryOrder, size = ButtonSize.SM, height = 44.dp)
            }
            when {
                categoriesState.isLoading -> LoadingState("Memuat kategori...")
                categoriesState.isError -> ErrorState(description = "Kategori tidak bisa dimuat. Periksa internet Anda.", onRetry = vm.categories::refresh)
                rows.isEmpty() -> EmptyState("Belum ada kategori", "Buat kategori dulu, baru menu bisa ditambahkan.")
            }
            rows.forEachIndexed { index, category ->
                PosCard(Modifier.fillMaxWidth(), padding = 10.dp) {
                    if (state.renameId == category.id) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextInput(state.renameValue, vm::setRenameValue, "Nama kategori")
                            if (state.renameError.isNotEmpty()) T(state.renameError, 12, Lv.out)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PosButton(if (state.renameSaving) "Menyimpan..." else "Simpan", vm::saveRename, variant = ButtonVariant.DARK, size = ButtonSize.SM, enabled = !state.renameSaving, height = 44.dp)
                                PosButton("Batal", vm::cancelRename, size = ButtonSize.SM, height = 44.dp)
                            }
                        }
                    } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            T("${index + 1}", 11, Lv.muted)
                            T(category.name, 14, weight = FontWeight.SemiBold)
                            T(if (category.productCount > 0) "${category.productCount} menu" else "Kosong", 12, Lv.muted)
                            if (state.orderSaving) T("Menyimpan...", 11, Lv.muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PosButton("↑", { vm.moveCategory(index, -1) }, Modifier.width(44.dp).semantics { contentDescription = if (index == 0) "Sudah paling atas" else "Naikkan ${category.name}" }, size = ButtonSize.SM, enabled = !state.orderSaving && index > 0, height = 44.dp)
                            PosButton("↓", { vm.moveCategory(index, 1) }, Modifier.width(44.dp).semantics { contentDescription = if (index == rows.lastIndex) "Sudah paling bawah" else "Turunkan ${category.name}" }, size = ButtonSize.SM, enabled = !state.orderSaving && index < rows.lastIndex, height = 44.dp)
                            PosButton("Ganti nama", { vm.startRename(category) }, size = ButtonSize.SM, height = 44.dp)
                            PosButton("Hapus", { vm.askDeleteCategory(category) }, Modifier.padding(start = 8.dp), size = ButtonSize.SM, textColor = Lv.out, height = 44.dp)
                        }
                    }
                }
            }
        }
    }
    state.deleteCategory?.let { category ->
        PosModal(
            vm::dismissDeleteCategory, "Hapus kategori ${category.name}?", "Kategori ini tidak berisi menu. Setelah dihapus, kategori hilang dari daftar. Anda bisa membuatnya lagi kapan saja.", maxWidth = 384.dp,
            footer = { ModalActions(vm::dismissDeleteCategory, vm::confirmDeleteCategory, if (state.deleteSaving) "Menghapus..." else "Ya, hapus", !state.deleteSaving, danger = true) },
        ) { if (state.deleteError.isNotEmpty()) T(state.deleteError, 12, Lv.out) }
    }
    state.blocked?.let { blocked ->
        PosModal(
            vm::dismissBlocked, "Kategori ${blocked.category.name} belum bisa dihapus", maxWidth = 384.dp,
            footer = {
                PosButton("Mengerti", vm::dismissBlocked, Modifier.weight(1f), height = 44.dp)
                PosButton("Lihat menunya", { vm.showCategoryProducts(blocked) }, Modifier.weight(1f), variant = ButtonVariant.DARK, height = 44.dp)
            },
        ) { T(blocked.text, 13) }
    }
}
