package com.ubykasir.pos.ui.pos

import androidx.compose.foundation.background
import com.ubykasir.pos.data.inCategoryName
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.lineUnitPrice
import com.ubykasir.pos.data.ModifierDto
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LineIcon
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PathIcon
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.lineIcon
import com.ubykasir.pos.ui.components.liftShadow
import com.ubykasir.pos.ui.components.softShadow
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import com.ubykasir.pos.ui.shell.mainPadding

private val searchIcon = lineIcon("search", "M5 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0", "m20 20-4.5-4.5", strokeWidth = 2f)
private const val BAG = "M6 8h12l-1 12H7zM9 8V6a3 3 0 0 1 6 0v2"
private const val CHECK_CIRCLE = "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M8.5 12l2.5 2.5 4.5-5"
private val PAYMENT_METHOD_ICONS = mapOf(
    "CASH" to "M3 7h18v10H3zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5M6 10v4M18 10v4",
    "QRIS" to "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2h-2zM18 18h2v2h-2zM14 18h2M18 14h2",
    "CARD" to "M3 6h18v12H3zM3 10h18M7 15h4",
    "UNPAID" to "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M12 7v5l3 2",
    "COMPLIMENT" to "M4 11h16v9H4zM3 7h18v4H3zM12 7v13M12 7c-2-4-6-3-5 0M12 7c2-4 6-3 5 0",
)

@Composable
private fun Mono(text: String, size: Int, color: Color = Lv.ink, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) {
    Text(text, modifier, color, fontSize = fs(size), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, maxLines = 1)
}

/** Halaman Kasir (apps/web/app/app/pos/page.tsx). */
@Composable
fun PosScreen(staff: StaffDto, vm: PosViewModel, nav: ShellNav, addTo: String?) {
    val state by vm.state.collectAsState()
    val storeState by vm.store.state.collectAsState()
    val productsState by vm.products.state.collectAsState()
    val entitlements by vm.entitlements.state.collectAsState()
    val addTarget by vm.addTarget.state.collectAsState()
    // Query berikut harus diamati agar dimuat; nilainya dibaca lewat vm.
    vm.tableOpenOrders.state.collectAsState()
    vm.qris.state.collectAsState()
    LaunchedEffect(vm) { vm.events.collect { if (it is PosEvent.OpenOrder) nav.openOrder(it.orderNo) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isPhone = maxWidth < 768.dp
        // Landscape di bawah 1024dp (mis. Galaxy Tab A9 ±1000x600dp) juga berdampingan: susun atas-bawah membuat katalog tergencet.
        val lg = maxWidth >= 1024.dp || maxWidth > maxHeight
        // Tablet kecil (Tab A9, 7 inci ±1000dp): card dan Order detail diperkecil; tablet besar (1280dp) tetap.
        val small = lg && maxWidth < 1200.dp
        val error = storeState.error ?: productsState.error
        Column(Modifier.fillMaxSize().padding(mainPadding(maxWidth))) {
            when {
                storeState.isLoading || productsState.isLoading -> LoadingState("Memuat kasir...")
                error != null && (storeState.data == null || productsState.data == null) -> ErrorState(description = error) {
                    vm.store.refresh()
                    vm.products.refresh()
                }
                else -> {
                    if (addTo != null) AddBanner(addTo, addTarget.data?.let { listOfNotNull(it.tableName, it.customerName).filter { s -> s.isNotEmpty() }.joinToString(" · ") }) { nav.openOrder(addTo) }
                    if (isPhone) PhoneLayout(vm, staff) else TabletLayout(vm, staff, lg, small, addTo, addTarget.data?.tableName)
                }
            }
        }
    }
    state.selectedProduct?.let { ModifierPicker(vm, it) }
    state.noteLine?.let { state.cart.getOrNull(it) }?.let { LineNoteEditor(vm, it) }
    if (state.paymentOpen) PaymentModal(vm, addTo)
    state.confirmedOrder?.let { order ->
        PosModal(vm::dismissConfirmed, title = "Order dikonfirmasi ✓", description = "${order.orderNo} · ${order.typeLabel}${order.tableName?.let { " · $it" } ?: ""}", maxWidth = 384.dp, footer = {
            PosButton("Lihat pesanan", { vm.dismissConfirmed(); nav.openTab("orders") }, Modifier.weight(1f))
            PosButton("Order baru", vm::dismissConfirmed, Modifier.weight(1f), variant = ButtonVariant.DARK)
        }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    T("Total", 12, weight = FontWeight.Bold)
                    T(formatIDR(order.total), 12, weight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(order.statusLabel, BadgeTone.OK)
                    Badge(order.paymentStatusLabel, BadgeTone.OK)
                }
            }
        }
    }
}

@Composable
private fun AddBanner(addTo: String, detail: String?, onCancel: () -> Unit) {
    Row(
        Modifier.padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lv.action).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            T("Menambah pesanan", 12, Color.White.copy(alpha = 0.7f))
            T("#$addTo" + (detail?.let { " · $it" } ?: ""), 15, Color.White, FontWeight.SemiBold, maxLines = 1)
        }
        T("Batal", 13, Color.White, FontWeight.SemiBold, Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).clickable(role = Role.Button, onClick = onCancel).padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
private fun CategoryChips(vm: PosViewModel, textSize: Int, modifier: Modifier = Modifier) {
    vm.state.collectAsState().value // dibaca agar sorotan chip ikut berubah saat kategori dipilih
    vm.products.state.collectAsState().value // berlangganan agar daftar ikut diperbarui saat produk berubah
    val products = vm.posProducts()
    Row(modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.categories().forEach { item ->
            val count = if (item == "All") products.size else products.count { it.inCategoryName(item) }
            val active = vm.activeCategory() == item
            Row(
                Modifier.then(if (active) Modifier.liftShadow(CircleShape) else Modifier.softShadow(CircleShape)).clip(CircleShape)
                    .background(if (active) Lv.actionGradient else SolidColor(Lv.surface))
                    .clickable(role = Role.Button) { vm.setCategory(item) }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T("$item ", textSize, if (active) Color.White else Lv.ink, FontWeight.SemiBold, maxLines = 1)
                T("$count", 11, if (active) Color.White.copy(alpha = 0.7f) else Lv.muted, modifier = Modifier.padding(start = 2.dp))
            }
        }
    }
}

@Composable
private fun SearchRow(vm: PosViewModel, height: Int, textSize: Int, shapeRadius: Int, checkSize: Int) {
    val state by vm.state.collectAsState()
    val shape = RoundedCornerShape(shapeRadius.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(if (height > 40) 8.dp else 12.dp)) {
        Row(Modifier.weight(1f).height(height.dp).clip(shape).background(Lv.surface).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LineIcon(searchIcon, Lv.ink, 20.dp)
            Box(Modifier.weight(1f)) {
                if (state.search.isEmpty()) T("Cari menu...", textSize, Lv.muted, maxLines = 1)
                BasicTextField(state.search, vm::setSearch, singleLine = true, cursorBrush = SolidColor(Lv.action), textStyle = TextStyle(color = Lv.ink, fontSize = fs(textSize)),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cari menu" })
            }
        }
        Row(
            Modifier.height(height.dp).clip(shape).background(Lv.surface).clickable(role = Role.Switch, onClick = vm::toggleAvailableOnly).padding(horizontal = if (height > 40) 12.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(checkSize.dp).clip(CircleShape).background(if (state.availableOnly) Lv.ok else Lv.line), contentAlignment = Alignment.Center) { T("✓", if (checkSize > 16) 11 else 10, Color.White) }
            T("Tersedia", 14, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AddButton(product: ProductDto, vm: PosViewModel, size: Int = 40) {
    val out = product.stockStatus == "OUT"
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Lv.planBg).clickable(enabled = !out, role = Role.Button) { vm.openProduct(product) }
            .semantics { contentDescription = "Tambah ${product.name}" },
        contentAlignment = Alignment.Center,
    ) { T("+", if (size < 40) 18 else 22, Lv.action, lineHeight = 1f) }
}

@Composable
private fun ProductImage(url: String, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Lv.soft)) {
        if (url.isNotEmpty()) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun ColumnScope.PhoneLayout(vm: PosViewModel, staff: StaffDto) {
    val state by vm.state.collectAsState()
    vm.products.state.collectAsState().value // berlangganan agar daftar ikut diperbarui saat produk berubah
    val visible = vm.visibleProducts()
    CategoryChips(vm, 13, Modifier.padding(bottom = 12.dp))
    Box(Modifier.padding(bottom = 12.dp)) { SearchRow(vm, 48, 15, 12, 20) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        T("Menampilkan ${visible.size} menu", 12, Lv.muted)
        T("Ketuk + untuk tambah", 12, Lv.muted)
    }
    Box(Modifier.weight(1f)) {
        if (visible.isEmpty()) {
            EmptyState("Tidak ada produk ditemukan")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                items(visible, key = { it.id }) { product ->
                    val out = product.stockStatus == "OUT"
                    val stockText = product.capacity?.let { "${jsNumberString(it)} stok" } ?: if (out) "Habis" else ""
                    val meta = listOf(product.description, stockText).filter { it.isNotEmpty() }.joinToString(" · ")
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.fillMaxWidth().alpha(if (out) 0.6f else 1f).softShadow(shape).clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape)
                            .clickable(enabled = !out) { vm.openProduct(product) }.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProductImage(product.imageUrl, Modifier.size(64.dp))
                        Column(Modifier.weight(1f)) {
                            T(product.name, 16, weight = FontWeight.SemiBold, maxLines = 2, lineHeight = 1.375f)
                            if (meta.isNotEmpty()) {
                                T(meta, 12, when { product.stockStatus == "LOW" -> Lv.low; out -> Lv.out; else -> Lv.muted }, maxLines = 2, lineHeight = 1.375f, modifier = Modifier.padding(top = 2.dp))
                            }
                            // Harga di bawah teks agar nama dan stok tidak terpotong di layar sempit.
                            Mono(formatIDR(product.price), 14, Lv.action, FontWeight.SemiBold, Modifier.padding(top = 4.dp))
                        }
                        AddButton(product, vm)
                    }
                }
            }
        }
    }
    val totals = vm.totals(state)
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().liftShadow(CircleShape).clip(CircleShape).background(Lv.actionGradient)
            .clickable(role = Role.Button) { vm.setOrderOpen(true) }.padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PathIcon(BAG, Color.White, 20.dp)
        T("Order Detail", 16, Color.White, FontWeight.SemiBold)
        T("${state.itemCount} item", 12, Color.White, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 2.dp))
        Spacer(Modifier.weight(1f))
        Mono(formatIDR(totals.total), 16, Color.White, FontWeight.SemiBold)
    }
    if (state.orderOpen) {
        PosModal({ vm.setOrderOpen(false) }, bottomSheet = true, padding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    T("Order detail", 22, weight = FontWeight.Bold, letterSpacing = (-0.025).em)
                    T(vm.orderContextLabel(), 13, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("${state.itemCount} item", 12, weight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(Lv.soft).padding(horizontal = 12.dp, vertical = 4.dp))
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Lv.soft).clickable(role = Role.Button) { vm.setOrderOpen(false) }.semantics { contentDescription = "Tutup order detail" }, contentAlignment = Alignment.Center) {
                        T("✕", 18)
                    }
                }
            }
            OrderTypeControls(vm, staff, compact = false)
            if (state.cart.isEmpty()) {
                EmptyState("Belum ada item", "Ketuk + pada menu untuk memulai order.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.cart.forEachIndexed { index, line ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lv.soft).padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                T(line.name, 15, weight = FontWeight.SemiBold, maxLines = 1)
                                LineExtra(vm, index, line, 12)
                                Mono(formatIDR(line.unitPrice), 13)
                            }
                            QtyControls(vm, index, line, 36, 18, 15)
                        }
                    }
                }
            }
            CheckoutButton(vm, if (vm.mergeTarget() != null) "Tambah Pesanan" else "Lanjut Pembayaran", 16, PaddingValues(horizontal = 24.dp, vertical = 16.dp), Modifier.padding(top = 16.dp))
            if (state.cart.isNotEmpty()) {
                Text("Kosongkan order", Modifier.fillMaxWidth().padding(top = 8.dp).clickable(onClick = vm::clearOrder).padding(vertical = 8.dp), Lv.muted, fontSize = fs(13),
                    textDecoration = TextDecoration.Underline, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun LineExtra(vm: PosViewModel, index: Int, line: CartLine, size: Int) {
    // Tidak dipotong: kasir harus bisa memeriksa semua pilihan dan catatan sebelum mengirim ke dapur.
    if (line.modifierNames.isNotEmpty()) T(line.modifierNames.joinToString(" · "), size, Lv.muted)
    if (line.note.isNotEmpty()) T("Catatan: ${line.note}", size, Lv.ink)
    Text(
        if (line.note.isEmpty()) "+ Catatan" else "Ubah catatan",
        Modifier.clickable(role = Role.Button) { vm.openLineNote(index) }.padding(vertical = 4.dp).semantics { contentDescription = "Catatan ${line.name}" },
        Lv.action, fontSize = fs(size), fontWeight = FontWeight.SemiBold,
    )
}

/** Catatan baris keranjang: kosongkan lalu simpan untuk menghapus. */
@Composable
private fun LineNoteEditor(vm: PosViewModel, line: CartLine) {
    val state by vm.state.collectAsState()
    PosModal(vm::closeLineNote, title = "Catatan ${line.name}", description = "Maks $MAX_ITEM_NOTE_LENGTH karakter. Kosongkan untuk menghapus.", maxWidth = 384.dp, footer = {
        PosButton("Batal", vm::closeLineNote, Modifier.weight(1f), variant = ButtonVariant.GHOST)
        PosButton("Simpan", vm::saveLineNote, Modifier.weight(1f), variant = ButtonVariant.DARK)
    }) {
        Field("Catatan item") { PosInput(state.noteDraft, vm::setNoteDraft, placeholder = "Contoh: matang, tanpa bawang", label = "Catatan item") }
    }
}

@Composable
private fun QtyControls(vm: PosViewModel, index: Int, line: CartLine, buttonSize: Int, symbolSize: Int, countSize: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(if (buttonSize > 30) 12.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(buttonSize.dp).softShadow(CircleShape).clip(CircleShape).background(Lv.surface).clickable(role = Role.Button) { vm.changeQuantity(index, -1) }
            .semantics { contentDescription = "Kurangi jumlah ${line.name}" }, contentAlignment = Alignment.Center) { T("−", symbolSize) }
        T("${line.quantity}", countSize, weight = FontWeight.SemiBold, align = TextAlign.Center, modifier = Modifier.width(if (buttonSize > 30) 20.dp else 16.dp).semantics { contentDescription = "Jumlah ${line.name}" })
        Box(Modifier.size(buttonSize.dp).clip(CircleShape).background(Lv.accent).clickable(role = Role.Button) { vm.changeQuantity(index, 1) }
            .semantics { contentDescription = "Tambah jumlah ${line.name}" }, contentAlignment = Alignment.Center) { T("+", symbolSize) }
    }
}

@Composable
private fun CheckoutButton(vm: PosViewModel, label: String, size: Int, padding: PaddingValues, modifier: Modifier) {
    val state by vm.state.collectAsState()
    val enabled = state.cart.isNotEmpty()
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f).liftShadow(CircleShape).clip(CircleShape).background(Lv.actionGradient)
            .clickable(enabled = enabled, role = Role.Button, onClick = vm::openPayment).padding(padding),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        T(label, size, Color.White, FontWeight.SemiBold)
        Mono(formatIDR(vm.totals(state).total), size, Color.White, FontWeight.SemiBold)
    }
}

/** Tipe pesanan, meja/platform, info open order, pemberitahuan fitur QR. */
@Composable
private fun OrderTypeControls(vm: PosViewModel, staff: StaffDto, compact: Boolean) {
    val state by vm.state.collectAsState()
    val entitlements by vm.entitlements.state.collectAsState()
    val qrEnabled = vm.qrEnabled
    Row(Modifier.fillMaxWidth().padding(bottom = if (compact) 8.dp else 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectField(
            state.orderType, vm::setOrderType,
            buildList {
                if (qrEnabled) add("DINE_IN" to "Dine-in")
                add("TAKEAWAY" to "Takeaway")
                add("LANGSUNG" to "Langsung")
                add("ONLINE" to "Online Food")
                add("DELIVERY" to "Delivery")
            },
            Modifier.weight(1f), label = "Tipe pesanan",
        )
        Box(Modifier.weight(1f)) {
            when (state.orderType) {
                "DINE_IN" -> SoftField("M3 10h18M5 10v9M19 10v9M7 10V6h10v4", Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth()) {
                        if (state.tableLabel.isEmpty()) T("Nomor meja", 14, Lv.muted, maxLines = 1)
                        BasicTextField(
                            state.tableLabel, vm::setTableLabel, singleLine = true, cursorBrush = SolidColor(Lv.action),
                            textStyle = TextStyle(color = Lv.ink, fontSize = fs(14)),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Nomor meja" },
                        )
                    }
                }
                "ONLINE" -> SelectField(state.onlinePlatform, vm::setOnlinePlatform, Domain.ONLINE_PLATFORMS.map { it to (Domain.ONLINE_PLATFORM_LABELS[it] ?: it) }, label = "Platform online")
                else -> Box(Modifier.fillMaxWidth().padding(2.dp).height(34.dp).clip(RoundedCornerShape(8.dp)).background(Lv.soft), contentAlignment = Alignment.Center) {
                    T("Tanpa meja", if (compact) 13 else 12, Lv.muted)
                }
            }
        }
    }
    vm.tableOpenOrder()?.let { open ->
        Text(
            buildAnnotatedString {
                append("Meja ini masih open order ")
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append("#${open.orderNo}")
                pop()
                append(". Item akan ditambahkan ke pesanan itu.")
            },
            Modifier.padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(horizontal = 12.dp, vertical = 8.dp),
            Lv.ink, fontSize = fs(12),
        )
    }
    if (!qrEnabled && entitlements.data != null) com.ubykasir.pos.ui.components.FeatureNotice(staff, "qr", compact)
}

@Composable
private fun ColumnScope.TabletLayout(vm: PosViewModel, staff: StaffDto, lg: Boolean, small: Boolean, addTo: String?, addTargetTable: String?) {
    val catalog = @Composable { m: Modifier -> Catalog(vm, m, small) }
    val panel = @Composable { m: Modifier -> OrderPanel(vm, staff, addTo, addTargetTable, m, small) }
    if (lg) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            catalog(Modifier.weight(1f).fillMaxHeight())
            panel(Modifier.width(if (small) 300.dp else 380.dp))
        }
    } else {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val panelMax = maxHeight * 0.55f
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                catalog(Modifier.weight(1f).fillMaxWidth())
                panel(Modifier.fillMaxWidth().heightIn(max = panelMax))
            }
        }
    }
}

@Composable
private fun Catalog(vm: PosViewModel, modifier: Modifier, small: Boolean = false) {
    vm.products.state.collectAsState().value // berlangganan agar daftar ikut diperbarui saat produk berubah
    vm.state.collectAsState().value // kategori dan pencarian: tanpa ini grid tablet baru berubah saat produk dimuat ulang
    val visible = vm.visibleProducts()
    BoxWithConstraints(modifier) {
        val columns = if (small || maxWidth >= 1280.dp - 380.dp - 64.dp) 3 else 2
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryChips(vm, 14, Modifier.weight(1f))
                T("Menampilkan ${visible.size} menu", 12, Lv.muted)
            }
            Box(Modifier.padding(bottom = 16.dp)) { SearchRow(vm, 40, 14, 8, 16) }
            if (visible.isEmpty()) {
                EmptyState("Tidak ada produk ditemukan")
            } else {
                LazyVerticalGrid(GridCells.Fixed(columns), Modifier.weight(1f).padding(end = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(visible, key = { it.id }) { product ->
                        val out = product.stockStatus == "OUT"
                        val badge = when {
                            out -> "Habis"
                            product.stockStatus == "LOW" -> "Sisa ${jsNumberString(product.capacity ?: 0.0)}"
                            else -> ""
                        }
                        val meta = listOf(product.category.name, product.capacity?.let { "${jsNumberString(it)} tersedia" } ?: "").filter { it.isNotEmpty() }.joinToString(" · ")
                        val shape = RoundedCornerShape(16.dp)
                        Column(
                            Modifier.fillMaxWidth().alpha(if (out) 0.6f else 1f).softShadow(shape).clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape)
                                .clickable(enabled = !out) { vm.openProduct(product) }.padding(if (small) 8.dp else 12.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(if (small) 16f / 10f else 4f / 3f)) {
                                ProductImage(product.imageUrl, Modifier.fillMaxSize())
                                if (badge.isNotEmpty()) T(badge, 11, Lv.low, FontWeight.Bold, Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape).background(Color.White).padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                            T(product.name, if (small) 13 else 16, weight = FontWeight.SemiBold, maxLines = 2, lineHeight = 1.375f, modifier = Modifier.padding(top = if (small) 8.dp else 12.dp))
                            T(meta, if (small) 11 else 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                            Row(Modifier.fillMaxWidth().padding(top = if (small) 6.dp else 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Mono(formatIDR(product.price), if (small) 12 else 14, Lv.action, FontWeight.SemiBold)
                                AddButton(product, vm, if (small) 32 else 40)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderPanel(vm: PosViewModel, staff: StaffDto, addTo: String?, addTargetTable: String?, modifier: Modifier, small: Boolean = false) {
    val state by vm.state.collectAsState()
    val shape = RoundedCornerShape(16.dp)
    val tableName = state.tableLabel.trim().takeIf { it.isNotEmpty() }
    Column(modifier.softShadow(shape).clip(shape).background(Lv.surface).padding(if (small) 14.dp else 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                T("Order detail", if (small) 16 else 20, weight = FontWeight.Bold, letterSpacing = (-0.025).em)
                val context = if (addTo != null) {
                    "Item tambahan · ${addTargetTable ?: "#$addTo"}"
                } else {
                    "${Domain.ORDER_TYPE_LABELS[state.orderType]} · " + when (state.orderType) {
                        "DINE_IN" -> tableName ?: "Isi nomor meja"
                        "ONLINE" -> Domain.ONLINE_PLATFORM_LABELS[state.onlinePlatform].orEmpty()
                        else -> "Tanpa meja"
                    }
                }
                T(context, 12, Lv.muted, modifier = Modifier.padding(top = 2.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.cart.isNotEmpty()) Text("Kosongkan", Modifier.clickable(onClick = vm::clearOrder), Lv.muted, fontSize = fs(12), textDecoration = TextDecoration.Underline)
                T("${state.itemCount} item", 12, weight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(Lv.soft).padding(horizontal = 12.dp, vertical = 4.dp))
            }
        }
        if (addTo == null) OrderTypeControls(vm, staff, compact = true)
        Box(Modifier.weight(1f, fill = false).heightIn(min = 56.dp)) {
            if (state.cart.isEmpty()) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lv.canvas).padding(horizontal = 16.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PathIcon(BAG, Lv.ink, 28.dp, Modifier.padding(bottom = 8.dp))
                    T("Belum ada item", 15, weight = FontWeight.SemiBold)
                    T("Pilih produk dari katalog untuk memulai order.", 12, Lv.muted, modifier = Modifier.padding(top = 4.dp), align = TextAlign.Center)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.cart.size, key = { state.cart[it].key }) { index ->
                        val line = state.cart[index]
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lv.canvas).padding(if (small) 6.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(if (small) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(if (small) 36.dp else 44.dp).clip(RoundedCornerShape(6.dp)).background(Lv.surface)) {
                                if (line.imageUrl.isNotEmpty()) AsyncImage(line.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Column(Modifier.weight(1f)) {
                                T(line.name, if (small) 12 else 14, weight = FontWeight.SemiBold, maxLines = 1)
                                LineExtra(vm, index, line, if (small) 10 else 11)
                                Mono(formatIDR(line.unitPrice * line.quantity), if (small) 11 else 12)
                            }
                            if (small) QtyControls(vm, index, line, 24, 13, 12) else QtyControls(vm, index, line, 28, 15, 13)
                        }
                    }
                }
            }
        }
        CheckoutButton(vm, if (vm.mergeTarget() != null) "Tambah Pesanan" else "Lanjut ke pembayaran", if (small) 13 else 15, if (small) PaddingValues(horizontal = 14.dp, vertical = 10.dp) else PaddingValues(horizontal = 20.dp, vertical = 14.dp), Modifier.padding(top = if (small) 8.dp else 12.dp))
    }
}

@Composable
private fun ModifierPicker(vm: PosViewModel, product: ProductDto) {
    val state by vm.state.collectAsState()
    val missing = missingGroups(product, state.selectedModifiers)
    PosModal(vm::closeProduct, title = product.name, description = "Pilih tambahan. Stok dihitung sesuai pilihan.", maxWidth = 384.dp, footer = {
        PosButton("Batal", vm::closeProduct, Modifier.weight(1f), variant = ButtonVariant.GHOST)
        PosButton("Tambah ke order", vm::addSelectedProduct, Modifier.weight(1f), variant = ButtonVariant.DARK, enabled = missing.isEmpty())
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            pickerGroups(product).forEach { (group, choices) ->
                ChoiceSection(vm::toggleModifier, product, group.name, groupCaption(group), choices, state.selectedModifiers, radio = isRadio(group))
            }
            ungroupedModifiers(product).takeIf { it.isNotEmpty() }?.let { ChoiceSection(vm::toggleModifier, product, "Tambahan", null, it, state.selectedModifiers, radio = false) }
            val unit = lineUnitPrice(product.price, chosenModifiers(product, state.selectedModifiers).map { it.price })
            SummaryRow("Harga", formatIDR(unit * state.itemQuantity))
            if (missing.isNotEmpty()) T("Pilih dulu: ${missing.joinToString(", ")}", 11, Lv.out)
            Field("Catatan item") { PosInput(state.itemNote, vm::setItemNote, placeholder = "Contoh: less ice", label = "Catatan item") }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallStep("−") { vm.setItemQuantity(maxOf(1, state.itemQuantity - 1)) }
                T("${state.itemQuantity}", 11, weight = FontWeight.Bold)
                SmallStep("+") { vm.setItemQuantity(state.itemQuantity + 1) }
            }
        }
    }
}

@Composable
internal fun ChoiceSection(onToggle: (String) -> Unit, product: ProductDto, title: String, caption: String?, choices: List<ModifierDto>, selected: List<String>, radio: Boolean) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            T(title, 12, weight = FontWeight.SemiBold)
            if (caption != null) T(caption, 10, Lv.muted)
        }
        choices.forEach { choice ->
            val checked = choice.id in selected
            val enabled = !choiceDisabled(product, selected, choice.id)
            // Seperti web: grup maks 1 = tombol radio, lainnya kotak centang; seluruh baris bisa diketuk, nama ditulis sekali.
            Row(
                Modifier.fillMaxWidth().toggleable(checked, enabled, if (radio) Role.RadioButton else Role.Checkbox) { onToggle(choice.id) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChoiceMark(checked, enabled, radio)
                T(choice.name, 11, if (enabled) Lv.ink else Lv.muted, modifier = Modifier.weight(1f))
                if (choice.price != 0.0) T("+${formatIDR(choice.price)}", 10, Lv.muted)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
        }
    }
}

@Composable
internal fun ChoiceMark(checked: Boolean, enabled: Boolean, radio: Boolean) {
    val shape = if (radio) CircleShape else RoundedCornerShape(4.dp)
    val color = (if (checked) Lv.action else Lv.muted).copy(alpha = if (enabled) 1f else 0.4f)
    Box(
        Modifier.size(18.dp).clip(shape).border(2.dp, color, shape).background(if (checked && !radio) color else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        if (checked && radio) Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        if (checked && !radio) T("✓", 10, Color.White, weight = FontWeight.Bold)
    }
}

@Composable
private fun SmallStep(symbol: String, onClick: () -> Unit) {
    Box(Modifier.size(24.dp).clip(CircleShape).border(1.dp, Lv.line, CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) { T(symbol, 11) }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        T(label, 13, Lv.muted)
        Mono(value, 13, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun SoftField(icon: String, modifier: Modifier, content: @Composable () -> Unit) {
    Row(modifier.height(40.dp).clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PathIcon(icon, Lv.muted)
        content()
    }
}

/** Popup "Lanjut ke pembayaran". */
@Composable
private fun PaymentModal(vm: PosViewModel, addTo: String?) {
    val state by vm.state.collectAsState()
    val storeState by vm.store.state.collectAsState()
    val settings = storeState.data?.settings
    val totals = vm.totals(state)
    val methods = vm.availablePaymentMethods()
    val shippingError = vm.shippingError(state)
    val canConfirm = !state.creating && !(state.isCompliment && state.complimentReason.isBlank()) && shippingError == null
    BoxWithConstraints {
        val phone = maxWidth < 768.dp
        PosModal({ vm.setPaymentOpen(false) }, maxWidth = 384.dp, footer = {
            PosButton("Kembali", { vm.setPaymentOpen(false); vm.setOrderOpen(phone) }, Modifier.weight(0.7f), variant = ButtonVariant.SOFT, height = 44.dp)
            PosButton(
                "Konfirmasi order", { vm.createOrder(phone) }, Modifier.weight(1f), variant = ButtonVariant.DARK, height = 44.dp,
                enabled = canConfirm,
                leading = { PathIcon(CHECK_CIRCLE, if (canConfirm) Color.White else Color(0xFFA5A1BB)) },
            )
        }) {
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                T("Lanjut ke pembayaran", 17, weight = FontWeight.Bold, letterSpacing = (-0.025).em)
                Row(Modifier.clip(RoundedCornerShape(6.dp)).background(Lv.soft).padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PathIcon("M4 10h16M6 10v8M18 10v8M5 6h14l1 4H4z", Lv.muted, 14.dp)
                    T(vm.orderContextLabel(), 11, Lv.muted, FontWeight.Medium)
                }
            }
            T("Server memvalidasi ulang stok saat order dikonfirmasi.", 11, Lv.muted, modifier = Modifier.padding(top = 0.dp, bottom = 16.dp), lineHeight = 1.625f)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Lv.soft).padding(horizontal = 16.dp, vertical = 14.dp)) {
                SummaryRow("Total item", "${state.itemCount} item")
                SummaryRow("Subtotal", formatIDR(totals.subtotal))
                SummaryRow(if (state.isCompliment) "Komplimen (100%)" else "Diskon (${jsNumberString(state.discountPercent)}%)", "- ${formatIDR(totals.discountAmount)}")
                val fee = vm.serviceFee(state)
                if (fee != null) SummaryRow(if (fee.type == "PERCENT") "Service fee (${jsNumberString(fee.value)}%)" else "Service fee", formatIDR(totals.serviceAmount))
                else if (state.orderType != "ONLINE" && vm.effectiveServiceRate(state) > 0) SummaryRow("Layanan (${jsNumberString(vm.effectiveServiceRate(state))}%)", formatIDR(totals.serviceAmount))
                if ((settings?.taxRate ?: 0.0) > 0) SummaryRow("${settings!!.taxName.ifEmpty { "Pajak" }} (${jsNumberString(settings.taxRate)}%)", formatIDR(totals.taxAmount))
                val shipping = if (shippingError == null) vm.shippingAmount(state) ?: 0.0 else 0.0
                if (shipping > 0) SummaryRow("Ongkir", formatIDR(shipping))
                if (totals.roundingAmount != 0.0) SummaryRow("Pembulatan", formatIDR(totals.roundingAmount))
                Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(Lv.line))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    T("Total pembayaran", 15, weight = FontWeight.SemiBold)
                    T(formatIDR(totals.total), 22, weight = FontWeight.Bold, letterSpacing = (-0.025).em)
                }
            }
            if (addTo == null) {
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftField("M3 12V4h8l9 9-8 8zM7.5 7.5h.01", Modifier.weight(1f)) {
                        T("Diskon", 13, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        BasicTextField(
                            state.discountInput, vm::setDiscountInput, singleLine = true, cursorBrush = SolidColor(Lv.action),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(color = Lv.ink, fontSize = fs(14), fontFamily = FontFamily.Monospace, textAlign = TextAlign.End),
                            modifier = Modifier.width(64.dp).semantics { contentDescription = "Diskon persen" }
                                .onFocusChanged { if (!it.isFocused) vm.normalizeDiscountInput() },
                        )
                    }
                }
                if (vm.canEditServiceRate(state)) {
                    Row(Modifier.padding(top = 8.dp)) {
                        SoftField("M12 3v18M17 7H9.5a3 3 0 0 0 0 6h5a3 3 0 0 1 0 6H6", Modifier.weight(1f)) {
                            T("Layanan (%)", 13, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) {
                                if (state.serviceRateInput.isEmpty()) T(jsNumberString(settings?.serviceRate ?: 0.0), 14, Lv.muted)
                                BasicTextField(
                                    state.serviceRateInput, vm::setServiceRateInput, singleLine = true, cursorBrush = SolidColor(Lv.action),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(color = Lv.ink, fontSize = fs(14), fontFamily = FontFamily.Monospace, textAlign = TextAlign.End),
                                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Persen layanan" },
                                )
                            }
                        }
                    }
                }
                if (vm.serviceFee(state) != null) {
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SoftField("M12 3v18M17 7H9.5a3 3 0 0 0 0 6h5a3 3 0 0 1 0 6H6", Modifier.weight(1f)) {
                            T("Service fee", 13, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            BasicTextField(
                                state.serviceFeeInput, vm::setServiceFeeInput, singleLine = true, cursorBrush = SolidColor(Lv.action),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(color = Lv.ink, fontSize = fs(14), fontFamily = FontFamily.Monospace, textAlign = TextAlign.End),
                                modifier = Modifier.width(96.dp).semantics { contentDescription = "Service fee" },
                            )
                        }
                        listOf("AMOUNT" to "Rp", "PERCENT" to "%").forEach { (type, label) ->
                            PosButton(label, { vm.setServiceFeeType(type) }, variant = if (state.serviceFeeType == type) ButtonVariant.DARK else ButtonVariant.SOFT, height = 40.dp)
                        }
                    }
                }
                if (state.orderType == "DELIVERY") {
                    Row(Modifier.padding(top = 8.dp)) {
                        SoftField("M3 7h11v9H3zM14 10h4l3 3v3h-7zM7 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM17 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4z", Modifier.weight(1f)) {
                            T("Ongkir (Rp)", 13, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Box(Modifier.width(120.dp), contentAlignment = Alignment.CenterEnd) {
                                if (state.shippingInput.isEmpty()) T("0", 14, Lv.muted)
                                BasicTextField(
                                    state.shippingInput, vm::setShippingInput, singleLine = true, cursorBrush = SolidColor(Lv.action),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(color = Lv.ink, fontSize = fs(14), fontFamily = FontFamily.Monospace, textAlign = TextAlign.End),
                                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Ongkir (Rp)" },
                                )
                            }
                        }
                    }
                    if (shippingError != null) T(shippingError, 12, Lv.out, modifier = Modifier.padding(top = 4.dp))
                }
                SoftField("M4 6h16M4 11h10M4 16h7M15 19l5-5-2-2-5 5v2z", Modifier.padding(top = 8.dp).fillMaxWidth()) {
                    Box(Modifier.weight(1f)) {
                        if (state.note.isEmpty()) T("Catatan pesanan (opsional)", 14, Lv.muted, maxLines = 1)
                        BasicTextField(state.note, vm::setNote, singleLine = true, cursorBrush = SolidColor(Lv.action), textStyle = TextStyle(color = Lv.ink, fontSize = fs(14)),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Catatan pesanan" })
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                T("Metode pembayaran", 13, weight = FontWeight.SemiBold)
                if (state.paymentMethod in methods) T("Dipilih: ${Domain.PAYMENT_METHOD_LABELS[state.paymentMethod]}", 11, Lv.muted, FontWeight.Medium)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val regular = methods.filter { it != "COMPLIMENT" }
                regular.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { MethodButton(vm, it, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if ("COMPLIMENT" in methods) MethodButton(vm, "COMPLIMENT", Modifier.fillMaxWidth())
                if (methods.isEmpty()) T("Tidak ada metode pembayaran aktif. Aktifkan di Pengaturan.", 10, Lv.out)
            }
            val qrisImage = vm.qris.state.collectAsState().value.data
            if (state.paymentMethod == "QRIS" && qrisImage != null) {
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, Lv.line, RoundedCornerShape(12.dp)).padding(12.dp), contentAlignment = Alignment.Center) {
                    coil3.compose.AsyncImage(qrisImage, "QRIS toko", Modifier.heightIn(max = 256.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                }
            }
            if (state.isCompliment) {
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp)).background(Lv.soft).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (state.complimentReason.isEmpty()) T("Alasan komplimen (wajib), mis. tamu pemilik", 14, Lv.muted, maxLines = 1)
                    BasicTextField(state.complimentReason, { vm.setComplimentReason(it.take(160)) }, singleLine = true, cursorBrush = SolidColor(Lv.action),
                        textStyle = TextStyle(color = Lv.ink, fontSize = fs(14)), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Alasan komplimen" })
                }
            }
        }
    }
}

@Composable
private fun MethodButton(vm: PosViewModel, method: String, modifier: Modifier) {
    val state by vm.state.collectAsState()
    val selected = state.paymentMethod == method
    val compliment = method == "COMPLIMENT"
    val shape = RoundedCornerShape(8.dp)
    val (bg, border, fg) = when {
        compliment && selected -> Triple(SolidColor(Color(0xFFF6CFCB)), Color(0xFFB3261E), Color(0xFF5C1410))
        compliment -> Triple(SolidColor(Color(0xFFFADCD9)), Color(0xFFD46A62), Color(0xFF5C1410))
        selected -> Triple(Lv.actionGradient, Color.Transparent, Color.White)
        else -> Triple(SolidColor(Color(0xFFF6F4FD)), Lv.line, Lv.ink)
    }
    Row(
        modifier.height(if (compliment) 52.dp else 44.dp).then(if (selected && !compliment) Modifier.liftShadow(shape) else Modifier).clip(shape).background(bg)
            .border(if (compliment && selected) 2.dp else 1.dp, border, shape).clickable(role = Role.RadioButton) { vm.setPaymentMethod(method) }.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PathIcon(PAYMENT_METHOD_ICONS.getValue(method), fg)
        T(Domain.PAYMENT_METHOD_LABELS[method] ?: method, 14, fg, FontWeight.Medium, Modifier.weight(1f), maxLines = 1)
        if (compliment) T("Gratis · 100%", 11, Color.White, FontWeight.SemiBold, Modifier.clip(CircleShape).background(Color(0xFFB3261E)).padding(horizontal = 10.dp, vertical = 4.dp))
        if (selected) PathIcon(CHECK_CIRCLE, fg)
    }
}
