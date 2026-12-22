package com.ubykasir.pos.ui.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.Ingredient
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.DataTable
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TabItem
import com.ubykasir.pos.ui.components.UnderlineTabs
import com.ubykasir.pos.ui.reports.Kpi
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.theme.Lv

private fun n(value: Double) = jsNumberString(value)

internal fun statusTone(status: String) = when (status) {
    "SAFE" -> BadgeTone.OK
    "LOW" -> BadgeTone.LOW
    "OUT" -> BadgeTone.OUT
    else -> BadgeTone.DEFAULT
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(vm: InventoryViewModel) {
    val state by vm.state.collectAsState()
    val ingredientsState by vm.ingredients.state.collectAsState()
    val ingredients = ingredientsState.data.orEmpty()
    val kpis = inventoryKpis(ingredients)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sm = maxWidth >= 640.dp
        val kpiColumns = if (maxWidth >= 1024.dp) 4 else 2
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth))) {
            PageHeader("Inventory", "Stok bahan, mutasi, restock, penyesuaian, dan waste.") {
                PosButton("Stok masuk", { vm.openRestock() }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                PosButton("Penyesuaian", { vm.openAdjustment() }, size = ButtonSize.SM)
                PosButton("Waste", { vm.openWaste() }, size = ButtonSize.SM)
                PosButton("+ Bahan", vm::openNew, size = ButtonSize.SM)
            }
            listOf("Total bahan" to "${kpis.total}", "Stok rendah" to "${kpis.low}", "Stok habis" to "${kpis.out}", "Reservasi aktif" to "${kpis.reserved} bahan")
                .chunked(kpiColumns).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (label, value) -> Kpi(label, value, Modifier.weight(1f)) }
                    }
                }
            UnderlineTabs(listOf(TabItem("bahan", "Bahan baku"), TabItem("log", "Riwayat stok")), state.tab, vm::setTab)
            when {
                ingredientsState.isLoading -> LoadingState("Memuat bahan...")
                ingredientsState.isError -> ErrorState(description = ingredientsState.error.orEmpty(), onRetry = vm.ingredients::refresh)
                state.tab == "bahan" -> Column(Modifier.padding(top = 8.dp)) {
                    if (ingredients.isEmpty()) EmptyState("Belum ada bahan", "Tambahkan bahan baku pertama.")
                    else if (sm) IngredientTable(vm, ingredients)
                    else ingredients.forEach { IngredientCard(vm, it) }
                }
            }
            if (state.tab == "log") MovementLog(vm, ingredients, sm)
        }
    }
    InventoryModals(vm, ingredients)
}

@Composable
private fun RowActions(vm: InventoryViewModel, ingredient: Ingredient) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PosButton("Batas", { vm.openBounds(ingredient) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
        PosButton("Restock", { vm.openRestock(ingredient) }, size = ButtonSize.SM)
    }
}

@Composable
private fun IngredientTable(vm: InventoryViewModel, items: List<Ingredient>) {
    val headers = listOf("Bahan" to false, "Satuan" to false, "Fisik" to true, "Reservasi" to true, "Tersedia" to true, "Minimum" to true, "Harga/satuan" to true, "Status" to false, "" to true)
    DataTable(headers, listOf(1.6f, 0.7f, 0.8f, 0.9f, 0.9f, 0.9f, 1.1f, 0.9f, 1.8f), items.size) { row, column ->
        val item = items[row]
        when (column) {
            0 -> T(item.name, 11, weight = FontWeight.Bold)
            1 -> T(item.baseUnit, 11)
            2 -> T(n(item.currentStock), 11)
            3 -> T(n(item.reservedStock), 11)
            4 -> T(n(item.available), 11, weight = FontWeight.Bold)
            5 -> T(n(item.minStock), 11)
            6 -> T(formatIDR(item.costPerBaseUnit), 11)
            7 -> Badge(item.statusLabel, statusTone(item.status))
            else -> RowActions(vm, item)
        }
    }
}

@Composable
private fun IngredientCard(vm: InventoryViewModel, item: Ingredient) {
    PosCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(item.name, 13, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Badge(item.statusLabel, statusTone(item.status))
            }
            T("Tersedia ${n(item.available)} ${item.baseUnit} · fisik ${n(item.currentStock)} · reservasi ${n(item.reservedStock)}", 11, Lv.muted)
            T("Minimum ${n(item.minStock)} · ${formatIDR(item.costPerBaseUnit)}/${item.baseUnit}", 11, Lv.muted)
            RowActions(vm, item)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovementLog(vm: InventoryViewModel, ingredients: List<Ingredient>, sm: Boolean) {
    val state by vm.state.collectAsState()
    val movementsState by vm.movements.state.collectAsState()
    val movements = movementsState.data.orEmpty()
    Column(Modifier.padding(top = 8.dp)) {
        FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectField(state.logType, { vm.setLogFilter(type = it) }, listOf("" to "Semua jenis") + STOCK_MOVEMENT_TYPE_LABELS.toList(), Modifier.width(200.dp), label = "Filter jenis mutasi")
            SelectField(state.logIngredient, { vm.setLogFilter(ingredientId = it) }, listOf("" to "Semua bahan") + ingredients.map { it.id to it.name }, Modifier.width(200.dp), label = "Filter bahan")
        }
        when {
            movementsState.isLoading -> LoadingState("Memuat riwayat stok...")
            movementsState.isError -> ErrorState(description = movementsState.error.orEmpty(), onRetry = vm.movements::refresh)
            movements.isEmpty() -> EmptyState("Belum ada mutasi stok")
            sm -> {
                val headers = listOf("Waktu" to false, "Bahan" to false, "Jenis" to false, "Jumlah" to true, "Referensi" to false, "Aktor" to false, "Alasan" to false)
                DataTable(headers, listOf(1.3f, 1.2f, 1.4f, 1f, 1f, 1f, 1.4f), movements.size) { row, column ->
                    val m = movements[row]
                    when (column) {
                        0 -> T(formatDateTime(m.createdAt), 11, maxLines = 1)
                        1 -> T(m.ingredientName, 11)
                        2 -> Row(verticalAlignment = Alignment.CenterVertically) {
                            T(m.typeLabel, 11)
                            if (!m.isPhysical) Badge("non-fisik", BadgeTone.MUTED, Modifier.padding(start = 6.dp))
                        }
                        3 -> T("${if (m.quantity > 0) "+" else ""}${n(m.quantity)} ${m.baseUnit}", 11, weight = FontWeight.Bold)
                        4 -> T(m.reference, 11)
                        5 -> T(m.actorName, 11)
                        else -> T(m.reason, 11)
                    }
                }
            }
            else -> movements.forEach { m ->
                PosCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(m.ingredientName, 12, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            T("${if (m.quantity > 0) "+" else ""}${n(m.quantity)} ${m.baseUnit}", 12, weight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(m.typeLabel, 11, Lv.muted)
                            if (!m.isPhysical) Badge("non-fisik", BadgeTone.MUTED, Modifier.padding(start = 6.dp))
                        }
                        T(listOf(formatDateTime(m.createdAt), m.reference, m.actorName, m.reason).filter { it.isNotEmpty() }.joinToString(" · "), 10, Lv.faint)
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberInput(value: String, onChange: (String) -> Unit, placeholder: String = "") =
    PosInput(value, onChange, Modifier.fillMaxWidth(), placeholder = placeholder, keyboardType = KeyboardType.Decimal)

@Composable
private fun TextInput(value: String, onChange: (String) -> Unit, placeholder: String = "") = PosInput(value, onChange, Modifier.fillMaxWidth(), placeholder = placeholder)

@Composable
private fun Pair2(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) { left() }
        Column(Modifier.weight(1f)) { right() }
    }
}

@Composable
private fun ModalFooter(vm: InventoryViewModel, scope: RowScope, danger: Boolean = false) = with(scope) {
    PosButton("Batal", vm::close, Modifier.weight(1f), variant = ButtonVariant.GHOST)
    PosButton("Simpan", vm::save, Modifier.weight(1f), variant = if (danger) ButtonVariant.DANGER else ButtonVariant.DARK, enabled = vm.canSave())
}

@Composable
private fun InventoryModals(vm: InventoryViewModel, ingredients: List<Ingredient>) {
    val state by vm.state.collectAsState()
    val options = ingredients.map { it.id to "${it.name} (${it.baseUnit})" }
    val spaced = Arrangement.spacedBy(8.dp)
    when (state.mode) {
        InventoryModal.RESTOCK -> PosModal(vm::close, "Stok masuk", "Harga beli wajib diisi; stok masuk otomatis membuat pembelian (utang usaha).", maxWidth = 384.dp, footer = { ModalFooter(vm, this) }) {
            val form = state.restock
            val selected = ingredients.firstOrNull { it.id == form.ingredientId }
            Column(verticalArrangement = spaced) {
                Field("Bahan") { SelectField(form.ingredientId, { vm.setRestock(form.copy(ingredientId = it, unitId = "")) }, options) }
                Pair2(
                    { Field("Jumlah") { NumberInput(form.quantity, { vm.setRestock(form.copy(quantity = it)) }) } },
                    {
                        Field("Satuan") {
                            SelectField(form.unitId, { vm.setRestock(form.copy(unitId = it)) },
                                listOf("" to (selected?.baseUnit ?: "satuan dasar")) + selected?.units.orEmpty().map { it.id to "${it.name} (${n(it.conversionFactor)} ${selected!!.baseUnit})" })
                        }
                    },
                )
                Field("Harga per satuan pembelian (wajib)") { NumberInput(form.purchasePrice, { vm.setRestock(form.copy(purchasePrice = it)) }) }
                Field("Catatan") { TextInput(form.note, { vm.setRestock(form.copy(note = it)) }) }
            }
        }
        InventoryModal.ADJUSTMENT -> PosModal(vm::close, "Penyesuaian stok", "Masukkan hasil hitung fisik. Selisih dicatat sebagai mutasi beralasan.", maxWidth = 384.dp, footer = { ModalFooter(vm, this) }) {
            val form = state.adjustment
            Column(verticalArrangement = spaced) {
                Field("Bahan") { SelectField(form.ingredientId, vm::pickAdjustmentIngredient, options) }
                Field("Hitungan fisik baru (satuan dasar)") { NumberInput(form.newPhysicalStock, { vm.setAdjustment(form.copy(newPhysicalStock = it)) }) }
                Field("Alasan (wajib)") { TextInput(form.reason, { vm.setAdjustment(form.copy(reason = it)) }, "Contoh: stok opname") }
            }
        }
        InventoryModal.WASTE -> PosModal(vm::close, "Catat waste", maxWidth = 384.dp, footer = { ModalFooter(vm, this, danger = true) }) {
            val form = state.waste
            Column(verticalArrangement = spaced) {
                Field("Bahan") { SelectField(form.ingredientId, { vm.setWaste(form.copy(ingredientId = it)) }, options) }
                Field("Jumlah (satuan dasar)") { NumberInput(form.quantity, { vm.setWaste(form.copy(quantity = it)) }) }
                Field("Alasan (wajib)") { SelectField(form.reason, { vm.setWaste(form.copy(reason = it)) }, WASTE_REASONS.map { it to it }) }
                Field("Catatan") { TextInput(form.note, { vm.setWaste(form.copy(note = it)) }) }
            }
        }
        InventoryModal.BOUNDS -> PosModal(vm::close, "Batas biaya bahan", state.bounds.ingredient?.name, maxWidth = 384.dp, footer = { ModalFooter(vm, this) }) {
            val form = state.bounds
            Column(verticalArrangement = spaced) {
                Field("Biaya rata-rata per satuan dasar") { NumberInput(form.costPerBaseUnit, { vm.setBounds(form.copy(costPerBaseUnit = it)) }) }
                Pair2(
                    { Field("Batas bawah (opsional)") { NumberInput(form.minCostPerBaseUnit, { vm.setBounds(form.copy(minCostPerBaseUnit = it)) }, "kosong = tanpa batas") } },
                    { Field("Batas atas (opsional)") { NumberInput(form.maxCostPerBaseUnit, { vm.setBounds(form.copy(maxCostPerBaseUnit = it)) }, "kosong = tanpa batas") } },
                )
                T("Pembelian di luar batas akan ditolak. Hanya Pemilik/Manajer dengan izin stok yang dapat menyimpan.", 10, Lv.muted)
            }
        }
        InventoryModal.NEW -> PosModal(vm::close, "Bahan baru", maxWidth = 384.dp, footer = { ModalFooter(vm, this) }) {
            val form = state.newIngredient
            Column(verticalArrangement = spaced) {
                Field("Nama bahan") { TextInput(form.name, { vm.setNewIngredient(form.copy(name = it)) }) }
                Pair2(
                    { Field("Satuan dasar") { SelectField(form.baseUnit, { vm.setNewIngredient(form.copy(baseUnit = it)) }, listOf("g" to "g", "ml" to "ml", "pcs" to "pcs")) } },
                    { Field("Harga per satuan dasar") { NumberInput(form.costPerBaseUnit, { vm.setNewIngredient(form.copy(costPerBaseUnit = it)) }) } },
                )
                Pair2(
                    { Field("Saldo awal") { NumberInput(form.initialStock, { vm.setNewIngredient(form.copy(initialStock = it)) }) } },
                    { Field("Batas minimum") { NumberInput(form.minStock, { vm.setNewIngredient(form.copy(minStock = it)) }) } },
                )
                Pair2(
                    { Field("Satuan beli (opsional)") { TextInput(form.purchaseUnitName, { vm.setNewIngredient(form.copy(purchaseUnitName = it)) }, "kg") } },
                    { Field("Konversi satuan beli") { NumberInput(form.purchaseUnitFactor, { vm.setNewIngredient(form.copy(purchaseUnitFactor = it)) }, "1000") } },
                )
            }
        }
        null -> Unit
    }
}
