package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDisplayDate
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.Purchase
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.DataTable
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.ModalActions
import com.ubykasir.pos.ui.components.NumberInput
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.components.DateInput
import com.ubykasir.pos.ui.components.todayLocal
import com.ubykasir.pos.ui.components.TwoColumns
import com.ubykasir.pos.ui.theme.Lv

private fun statusTone(status: String) = when (status) {
    "PAID" -> BadgeTone.OK
    "PARTIAL" -> BadgeTone.LOW
    "VOID" -> BadgeTone.OUT
    else -> BadgeTone.MUTED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchasesScreen(vm: PurchasesViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Modul Pembelian hanya dapat diakses oleh Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val busy by vm.mutator.busy.collectAsState()
    val listState by vm.purchases.state.collectAsState()
    val suppliers = vm.suppliers.state.collectAsState().value.data.orEmpty()
    FinancePage { sm ->
        PageHeader("Pembelian Stok", "Pembelian, pembayaran pemasok, dan utang usaha. Pembelian void tidak dihitung laporan.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            PosButton("+ Pembelian", { vm.openCreate(true) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
        val summary = listState.data?.summary
        val kpis = listOf("Total pembelian" to (summary?.totalAmount ?: 0.0), "Sudah dibayar" to (summary?.paidAmount ?: 0.0), "Utang usaha (sisa)" to (summary?.outstanding ?: 0.0))
        val kpi: @Composable (Pair<String, Double>, Modifier) -> Unit = { (label, value), m -> PosCard(m, padding = 12.dp) { T(label, 9, Lv.muted); T(absMoney(value), 14, weight = FontWeight.Bold) } }
        if (sm) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { kpis.forEach { kpi(it, Modifier.weight(1f)) } } else kpis.forEach { kpi(it, Modifier.fillMaxWidth()) }
        PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                Field("Dari", modifier = Modifier.width(140.dp)) { DateInput(state.from, { vm.setFilter(from = it) }) }
                Field("Sampai", modifier = Modifier.width(140.dp)) { DateInput(state.to, { vm.setFilter(to = it) }) }
                Field("Supplier", modifier = Modifier.width(180.dp)) { SelectField(state.supplierFilter, { vm.setFilter(supplier = it) }, listOf("" to "Semua supplier") + suppliers.map { it.id to it.name }) }
                Field("Status", modifier = Modifier.width(150.dp)) { SelectField(state.status, { vm.setFilter(status = it) }, listOf("" to "Semua status") + PURCHASE_STATUSES) }
                PosButton("Muat supplier", vm.suppliers::refresh, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
        val purchases = listState.data?.items.orEmpty()
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat pembelian...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.purchases::refresh) }
            purchases.isEmpty() -> EmptyState("Belum ada pembelian", "Tambahkan pembelian stok untuk periode ini.")
            sm -> PosCard(Modifier.fillMaxWidth()) {
                DataTable(listOf("Tanggal" to false, "Supplier / Nota" to false, "Status" to false, "Total" to true, "Dibayar" to true, "Sisa" to true, "" to true),
                    listOf(0.9f, 1.8f, 1f, 0.9f, 0.9f, 0.9f, 1.4f), purchases.size) { row, column -> PurchaseCell(vm, purchases[row], column) }
            }
            else -> purchases.forEach { p ->
                PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) { PurchaseCell(vm, p, 1); T(formatDisplayDate(p.date), 10, Lv.muted, modifier = Modifier.padding(top = 2.dp)) }
                        PurchaseCell(vm, p, 2)
                    }
                    listOf("Total" to 3, "Dibayar" to 4, "Sisa" to 5).forEach { (label, column) ->
                        Row(Modifier.padding(top = 4.dp)) { T(label, 11, Lv.muted, modifier = Modifier.weight(1f)); PurchaseCell(vm, p, column) }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) { PurchaseCell(vm, p, 6) }
                }
            }
        }
    }
    if (state.createOpen) CreatePurchaseModal(vm, state, busy, suppliers.map { it.id to it.name })
    state.payment?.let { p ->
        val target = listState.data?.items?.find { it.id == p.purchaseId }
        PosModal({ vm.openPayment(null) }, "Catat pembayaran", target?.let { "${it.supplier.name} · sisa ${absMoney(it.remainingAmount)}" }, maxWidth = 384.dp,
            footer = { ModalActions({ vm.openPayment(null) }, vm::savePayment, if (busy) "Menyimpan..." else "Simpan", vm.canSaveAmount(p) && !busy) }) {
            PayFields("Tanggal bayar", p, vm::setPayment)
        }
    }
    state.refund?.let { p ->
        val target = listState.data?.items?.find { it.id == p.purchaseId }
        PosModal({ vm.openRefund(null) }, "Pengembalian dana dari pemasok", target?.let { "${it.supplier.name} · dapat dikembalikan ${absMoney(it.netPaidAmount)}" }, maxWidth = 384.dp,
            footer = { ModalActions({ vm.openRefund(null) }, vm::saveRefund, if (busy) "Menyimpan..." else "Simpan", vm.canSaveAmount(p) && !busy) }) {
            PayFields("Tanggal refund", p, vm::setRefund)
        }
    }
    if (state.voidTarget != null) {
        PosModal({ vm.openVoid(null) }, "Void pembelian", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openVoid(null) }, vm::saveVoid, if (busy) "Memproses..." else "Void", vm.canSaveVoid() && !busy) }) {
            Field("Alasan void") { TextInput(state.voidReason, vm::setVoidReason, "Contoh: nota batal") }
        }
    }
    if (state.supplierOpen) {
        PosModal({ vm.openSupplier(false) }, "Supplier baru", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openSupplier(false) }, vm::saveSupplier, "Simpan", vm.canSaveSupplier() && !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Nama supplier") { TextInput(state.supplierName, { vm.setSupplierDraft(it, state.supplierContact) }) }
                Field("Kontak (opsional)") { TextInput(state.supplierContact, { vm.setSupplierDraft(state.supplierName, it) }) }
            }
        }
    }
    CashGuardDialog(vm.confirm)
}

@Composable
private fun PayFields(dateLabel: String, p: PurchasePay, set: (PurchasePay) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(dateLabel) { DateInput(p.date, { set(p.copy(date = it)) }, max = todayLocal()) }
        Field("Nominal") { NumberInput(p.amount, { set(p.copy(amount = it)) }) }
        Field("Metode") { SelectField(p.method, { set(p.copy(method = it)) }, CASH_PAYMENT_METHODS) }
    }
}

@Composable
private fun CreatePurchaseModal(vm: PurchasesViewModel, state: PurchasesState, busy: Boolean, suppliers: List<Pair<String, String>>) {
    val ingredients = vm.ingredients.state.collectAsState().value.data.orEmpty()
    val total = vm.draftTotal()
    PosModal({ vm.openCreate(false) }, "Pembelian stok", maxWidth = 896.dp,
        footer = { ModalActions({ vm.openCreate(false) }, vm::create, if (busy) "Menyimpan..." else "Simpan · ${absMoney(total)}", !busy && total > 0) }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                Field("Supplier", modifier = Modifier.weight(1f)) { SelectField(state.supplierId, { vm.setHeader(supplierId = it) }, listOf("" to "Pilih supplier") + suppliers) }
                // Setinggi SelectField (38dp) agar "+" sejajar tengah dengan dropdown.
                Box(Modifier.height(38.dp), contentAlignment = Alignment.Center) { PosButton("+", { vm.openSupplier(true) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM) }
            }
            TwoColumns(
                { Field("Tanggal pembelian") { DateInput(state.date, { vm.setHeader(date = it) }, max = todayLocal()) } },
                { Field("Nota / referensi") { TextInput(state.reference, { vm.setHeader(reference = it) }, "Opsional") } },
            )
            state.items.forEachIndexed { index, item ->
                val ingredient = ingredients.find { it.id == item.ingredientId }
                val units = ingredient?.let { listOf(it.baseUnit) + it.units.map { u -> u.name } }.orEmpty()
                PosCard(Modifier.fillMaxWidth(), padding = 10.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("Bahan #${index + 1}") { SelectField(item.ingredientId, { vm.selectIngredient(item.key, it) }, listOf("" to "Pilih bahan") + ingredients.map { it.id to it.name }) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Satuan", modifier = Modifier.weight(1f)) { SelectField(item.unit, { v -> vm.updateItem(item.key) { it.copy(unit = v) } }, listOf("" to "-") + units.map { it to it }) }
                            Field("Jumlah", modifier = Modifier.weight(1f)) { NumberInput(item.quantity, { v -> vm.updateItem(item.key) { it.copy(quantity = v) } }) }
                            Field("Harga / satuan", modifier = Modifier.weight(1f)) { NumberInput(item.unitCost, { v -> vm.updateItem(item.key) { it.copy(unitCost = v) } }) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(absMoney(vm.itemTotalOf(item)), 11, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (state.items.size > 1) PosButton("Hapus", { vm.removeItem(item.key) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PosButton("+ Item", vm::addItem, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                T("Total ${absMoney(total)}", 13, weight = FontWeight.Bold)
            }
            if (suppliers.isEmpty()) T("Belum ada supplier. Tambahkan supplier terlebih dahulu.", 10, Lv.muted)
        }
    }
}

@Composable
private fun PurchaseCell(vm: PurchasesViewModel, p: Purchase, column: Int) {
    val color = if (p.status == "VOID") Lv.muted else Lv.ink
    when (column) {
        0 -> T(formatDisplayDate(p.date), 11, color)
        1 -> Column {
            T(p.supplier.name, 11, color, FontWeight.Bold)
            T("${p.reference?.ifEmpty { null } ?: p.id.take(8)} · ${p.items.size} item", 9, Lv.muted)
            T(p.items.take(2).joinToString(", ") { "${it.ingredientName} ${jsNumberString(it.quantity)} ${it.unit}" } + if (p.items.size > 2) "…" else "", 9, Lv.muted)
        }
        2 -> Column {
            Badge(p.statusLabel, statusTone(p.status))
            p.voidReason?.let { T(it, 9, Lv.muted, modifier = Modifier.padding(top = 4.dp)) }
        }
        3 -> T(absMoney(p.totalAmount), 11, color)
        4 -> Column(horizontalAlignment = Alignment.End) {
            T(absMoney(p.paidAmount), 11, color)
            if (p.refundedAmount > 0) T("refund ${absMoney(p.refundedAmount)}", 9, Lv.muted)
        }
        5 -> T(absMoney(p.remainingAmount), 11, color)
        else -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val a = vm.actions(p)
            if (a.pay) PosButton("Bayar", { vm.openPayment(p) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
            if (a.refund) PosButton("Refund", { vm.openRefund(p) }, variant = ButtonVariant.SOFT, size = ButtonSize.SM)
            if (a.void) PosButton("Void", { vm.openVoid(p) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
        }
    }
}
