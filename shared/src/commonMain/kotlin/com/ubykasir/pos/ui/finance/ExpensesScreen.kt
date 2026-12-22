package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDisplayDate
import com.ubykasir.pos.data.Expense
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
import com.ubykasir.pos.ui.theme.Lv

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpensesScreen(vm: ExpensesViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Modul Beban Operasional hanya dapat diakses oleh Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val listState by vm.expenses.state.collectAsState()
    vm.entitlements.state.collectAsState().value
    val data = listState.data
    val categories = vm.categories()
    FinancePage { sm ->
        PageHeader("Beban Operasional", "Catat beban kas dan non-kas. Beban void tidak dihitung di laporan.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            PosButton("+ Tambah Beban", { vm.openCreate(true) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
        PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                Field("Dari", modifier = Modifier.width(140.dp)) { DateInput(state.from, { vm.setFilter(from = it) }) }
                Field("Sampai", modifier = Modifier.width(140.dp)) { DateInput(state.to, { vm.setFilter(to = it) }) }
                Field("Kategori", modifier = Modifier.width(180.dp)) {
                    SelectField(state.category, { vm.setFilter(category = it) }, listOf("" to "Semua kategori") + categories.map { it to EXPENSE_CATEGORY_LABELS.getValue(it) })
                }
                PosButton("Muat ulang", vm.expenses::refresh, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
        if (data?.items.orEmpty().any { it.category == "PENYUSUTAN" && it.voidedAt == null }) {
            WarnBox("Ada beban penyusutan manual lama. Penyusutan baru dihitung dari modul Aset Tetap; void data lama jika sudah dimigrasikan.")
        }
        val totals = data?.totals.orEmpty().associateBy { it.category }
        val cards = categories.map { Triple(EXPENSE_CATEGORY_LABELS.getValue(it), totals[it]?.amount ?: 0.0, "${totals[it]?.count ?: 0} transaksi") } +
            Triple("Total aktif", vm.activeTotal(), "tanpa beban void")
        val perRow = if (sm) 3 else 2
        cards.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, amount, sub) ->
                    PosCard(Modifier.weight(1f), padding = 12.dp) {
                        T(label, 9, Lv.muted)
                        T(absMoney(amount), 12, weight = FontWeight.Bold)
                        T(sub, 9, Lv.muted)
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat beban...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.expenses::refresh) }
            data!!.items.isEmpty() -> EmptyState("Belum ada beban", "Tambahkan beban operasional untuk periode ini.")
            sm -> PosCard(Modifier.fillMaxWidth()) {
                val headers = listOf("Tanggal" to false, "Kategori" to false, "Keterangan" to false, "Metode" to false, "Nominal" to true, "Status" to false, "" to true)
                DataTable(headers, listOf(1f, 0.9f, 1.6f, 0.8f, 1f, 1f, 0.7f), data.items.size) { row, column ->
                    ExpenseCell(vm, data.items[row], column)
                }
            }
            else -> data.items.forEach { expense ->
                PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T("${expense.categoryLabel} · ${expense.paymentMethodLabel}", 12, weight = FontWeight.Bold)
                            T(formatDisplayDate(expense.date) + (expense.createdByName?.let { " · oleh $it" } ?: ""), 10, Lv.muted)
                        }
                        ExpenseCell(vm, expense, 4)
                    }
                    T(expense.description.ifEmpty { "-" }, 11, Lv.muted, modifier = Modifier.padding(top = 4.dp))
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { ExpenseCell(vm, expense, 5) }
                        ExpenseCell(vm, expense, 6)
                    }
                }
            }
        }
    }
    if (state.createOpen) {
        val d = state.draft
        PosModal({ vm.openCreate(false) }, "Tambah beban", maxWidth = 384.dp, footer = { ModalActions({ vm.openCreate(false) }, vm::create, if (state.saving) "Menyimpan..." else "Simpan", !state.saving) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Tanggal dibayar") { DateInput(d.date, { vm.setDraft(d.copy(date = it)) }, max = todayLocal()) }
                Field("Kategori") { SelectField(d.category, { vm.setDraft(d.copy(category = it)) }, categories.filter { it != "PENYUSUTAN" }.map { it to EXPENSE_CATEGORY_LABELS.getValue(it) }) }
                Field("Nominal (Rupiah)") { NumberInput(d.amount, { vm.setDraft(d.copy(amount = it)) }) }
                Field("Metode bayar") { SelectField(d.paymentMethod, { vm.setDraft(d.copy(paymentMethod = it)) }, CASH_PAYMENT_METHODS) }
                Field("Keterangan (opsional)") { TextInput(d.description, { vm.setDraft(d.copy(description = it)) }, "Contoh: gaji staf November") }
            }
        }
    }
    state.voidTarget?.let { target ->
        PosModal({ vm.openVoid(null) }, "Void beban", "${target.categoryLabel} · ${absMoney(target.amount)} · ${formatDisplayDate(target.date)}", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openVoid(null) }, vm::saveVoid, if (state.saving) "Memproses..." else "Void", vm.canSaveVoid()) }) {
            Field("Alasan void") { TextInput(state.voidReason, vm::setVoidReason, "Contoh: salah input nominal") }
        }
    }
    CashGuardDialog(vm.cashGuard)
}

@Composable
private fun ExpenseCell(vm: ExpensesViewModel, e: Expense, column: Int) {
    val voided = e.voidedAt != null
    val color = if (voided) Lv.muted else Lv.ink
    when (column) {
        0 -> T(formatDisplayDate(e.date), 11, color)
        1 -> T(e.categoryLabel, 11, color)
        2 -> Column {
            T(e.description.ifEmpty { "-" }, 11, color, maxLines = 1)
            e.createdByName?.let { T("oleh $it", 9, Lv.muted) }
        }
        3 -> T(e.paymentMethodLabel, 11, color)
        4 -> T(absMoney(e.amount), 11, color, textDecoration = if (voided) TextDecoration.LineThrough else null)
        5 -> Column {
            if (voided) Badge("Void", BadgeTone.OUT) else Badge("Aktif", BadgeTone.OK)
            e.voidReason?.let { T(it, 9, Lv.muted, modifier = Modifier.padding(top = 4.dp)) }
        }
        else -> when {
            vm.canVoid(e) -> PosButton("Void", { vm.openVoid(e) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            !voided -> T("OWNER", 9, Lv.muted)
        }
    }
}
