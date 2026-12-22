package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import com.ubykasir.pos.data.EquityEntry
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
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.components.DateInput
import com.ubykasir.pos.ui.components.todayLocal
import com.ubykasir.pos.ui.theme.Lv

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquityScreen(vm: EquityViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Modul Modal & Prive hanya dapat dilihat oleh Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val busy by vm.mutator.busy.collectAsState()
    val listState by vm.equity.state.collectAsState()
    val data = listState.data
    FinancePage { sm ->
        PageHeader("Modal & Prive", if (vm.canWrite) "Catat setoran modal, prive, dan offset saldo awal persediaan." else "Mode baca saja. Hanya Pemilik yang dapat mengubah data.",
            Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            if (vm.canWrite) {
                PosButton("Terapkan Saldo Awal Persediaan", { vm.openOpeningConfirm(true) }, variant = ButtonVariant.SOFT, size = ButtonSize.SM, enabled = vm.canApplyOpening())
                PosButton("+ Setoran / Prive", { vm.openCreate(true) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
            }
        }
        val (setoran, prive) = vm.totals()
        val kpis: List<@Composable (Modifier) -> Unit> = listOf(
            { m -> PosCard(m, padding = 12.dp) { T("Total setoran (periode)", 9, Lv.muted); T(absMoney(setoran), 14, weight = FontWeight.Bold) } },
            { m -> PosCard(m, padding = 12.dp) { T("Total prive (periode)", 9, Lv.muted); T(absMoney(prive), 14, weight = FontWeight.Bold) } },
            { m ->
                PosCard(m, padding = 12.dp) {
                    T("Saldo awal persediaan", 9, Lv.muted)
                    T(absMoney(data?.openingBalanceValue ?: 0.0), 14, weight = FontWeight.Bold)
                    T(if (vm.openingApplied()) "Sudah diterapkan" else "Belum diterapkan", 9, Lv.muted)
                }
            },
        )
        if (sm) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { kpis.forEach { it(Modifier.weight(1f)) } }
        else kpis.forEach { it(Modifier.fillMaxWidth()) }
        PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                Field("Dari", modifier = Modifier.width(140.dp)) { DateInput(state.from, { vm.setFilter(from = it) }) }
                Field("Sampai", modifier = Modifier.width(140.dp)) { DateInput(state.to, { vm.setFilter(to = it) }) }
                Field("Tipe", modifier = Modifier.width(190.dp)) { SelectField(state.type, { vm.setFilter(type = it) }, listOf("" to "Semua tipe") + OWNER_EQUITY_TYPES) }
                PosButton("Muat ulang", vm.equity::refresh, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
        val entries = data?.items.orEmpty()
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat modal & prive...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.equity::refresh) }
            entries.isEmpty() -> EmptyState("Belum ada entri", "Catat setoran modal atau prive untuk periode ini.")
            sm -> PosCard(Modifier.fillMaxWidth()) {
                DataTable(listOf("Tanggal" to false, "Tipe" to false, "Keterangan" to false, "Nominal" to true, "Status" to false, "" to true),
                    listOf(1f, 1.2f, 1.8f, 1f, 1f, 0.6f), entries.size) { row, column -> EquityCell(vm, entries[row], column) }
            }
            else -> entries.forEach { e ->
                PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { EquityCell(vm, e, 1); T(formatDisplayDate(e.date), 10, Lv.muted, modifier = Modifier.padding(top = 4.dp)) }
                        EquityCell(vm, e, 3)
                    }
                    Column(Modifier.padding(top = 4.dp)) { EquityCell(vm, e, 2) }
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { EquityCell(vm, e, 4) }
                        EquityCell(vm, e, 5)
                    }
                }
            }
        }
    }
    if (state.openingConfirm) {
        PosModal({ vm.openOpeningConfirm(false) }, "Terapkan saldo awal persediaan sebagai modal", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openOpeningConfirm(false) }, vm::applyOpening, "Setuju & Terapkan") }) {
            T("Mengasumsikan stok awal dibiayai pemilik.", 11, weight = FontWeight.Bold)
            T("Nominal otomatis sama dengan total OPENING_BALANCE (${absMoney(data?.openingBalanceValue ?: 0.0)}) dan tidak masuk arus kas. Tindakan ini hanya dapat dilakukan sekali.",
                11, Lv.muted, lineHeight = 1.6f)
        }
    }
    if (state.createOpen) {
        val d = state.draft
        val opening = d.type == OPENING_STOCK
        PosModal({ vm.openCreate(false) }, "Setoran / prive", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openCreate(false) }, vm::create, if (busy) "Menyimpan..." else "Simpan", !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Tanggal") { DateInput(d.date, { vm.setDraft(d.copy(date = it)) }, max = todayLocal()) }
                Field("Tipe") { SelectField(d.type, vm::setType, OWNER_EQUITY_TYPES) }
                Field("Nominal") {
                    if (opening) PosInput(d.amount, {}, Modifier.fillMaxWidth(), enabled = false) else NumberInput(d.amount, { vm.setDraft(d.copy(amount = it)) })
                }
                Field("Metode") {
                    if (opening) PosInput(CASH_PAYMENT_METHODS.toMap()[d.paymentMethod].orEmpty(), {}, Modifier.fillMaxWidth(), enabled = false)
                    else SelectField(d.paymentMethod, { vm.setDraft(d.copy(paymentMethod = it)) }, CASH_PAYMENT_METHODS)
                }
                Field("Keterangan (opsional)") { TextInput(d.description, { vm.setDraft(d.copy(description = it)) }) }
                if (opening) T("Nominal otomatis dari total OPENING_BALANCE. Tidak masuk arus kas.", 10, Lv.muted)
            }
        }
    }
    if (state.voidTarget != null) {
        PosModal({ vm.openVoid(null) }, "Void entri", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openVoid(null) }, vm::saveVoid, if (busy) "Memproses..." else "Void", vm.canSaveVoid() && !busy) }) {
            Field("Alasan void") { TextInput(state.voidReason, vm::setVoidReason) }
        }
    }
    CashGuardDialog(vm.cashGuard)
}

@Composable
private fun EquityCell(vm: EquityViewModel, e: EquityEntry, column: Int) {
    val voided = e.voidedAt != null
    val color = if (voided) Lv.muted else Lv.ink
    when (column) {
        0 -> T(formatDisplayDate(e.date), 11, color)
        1 -> Badge(e.typeLabel, if (e.type == "PRIVE") BadgeTone.LOW else BadgeTone.MUTED)
        2 -> Column {
            T(e.description.ifEmpty { "-" }, 11, color, maxLines = 1)
            T(e.paymentMethodLabel + (e.createdByName?.let { " · oleh $it" } ?: ""), 9, Lv.muted)
        }
        3 -> T(absMoney(e.amount), 11, color, textDecoration = if (voided) TextDecoration.LineThrough else null)
        4 -> Column {
            if (voided) Badge("Void", BadgeTone.OUT) else Badge("Aktif", BadgeTone.OK)
            e.voidReason?.let { T(it, 9, Lv.muted, modifier = Modifier.padding(top = 4.dp)) }
        }
        else -> if (vm.canWrite && !voided) PosButton("Void", { vm.openVoid(e) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
    }
}
