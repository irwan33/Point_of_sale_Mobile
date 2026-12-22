package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDisplayDate
import com.ubykasir.pos.data.CashCount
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

@Composable
fun CashCountsScreen(vm: CashCountsViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Kas Fisik hanya untuk Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val busy by vm.mutator.busy.collectAsState()
    val listState by vm.counts.state.collectAsState()
    FinancePage { sm ->
        PageHeader("Pencocokan Kas Fisik", "Bandingkan kas fisik dengan saldo sistem. Selisih tidak dijurnal otomatis.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            if (vm.canWrite) PosButton("+ Kas Fisik", { vm.openCreate(true) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
        val counts = listState.data.orEmpty()
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat kas fisik...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.counts::refresh) }
            counts.isEmpty() -> EmptyState("Belum ada pencocokan", "Catat kas fisik untuk mencocokkan saldo sistem.")
            sm -> PosCard(Modifier.fillMaxWidth()) {
                val headers = listOf("Tanggal" to false, "Sumber" to false, "Kas fisik" to true, "Sistem" to true, "Selisih" to true, "Status" to false, "" to true)
                DataTable(headers, listOf(1f, 1.2f, 1f, 1f, 1f, 0.8f, 1.8f), counts.size) { row, column -> CountCell(vm, counts[row], column) }
            }
            else -> counts.forEach { count ->
                PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(formatDisplayDate(count.date), 12, weight = FontWeight.Bold)
                            CountCell(vm, count, 1)
                        }
                        CountCell(vm, count, 5)
                    }
                    listOf("Kas fisik" to count.countedAmount, "Sistem" to count.systemAmount, "Selisih" to count.difference).forEach { (label, value) ->
                        Row(Modifier.padding(top = 4.dp)) { T(label, 11, Lv.muted, modifier = Modifier.weight(1f)); T(absMoney(value), 11) }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) { CountCell(vm, count, 6) }
                }
            }
        }
    }
    if (state.createOpen) {
        val d = state.draft
        PosModal({ vm.openCreate(false) }, "Catat kas fisik", maxWidth = 384.dp, footer = { ModalActions({ vm.openCreate(false) }, vm::create, "Simpan", !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Tanggal") { DateInput(d.date, { vm.setDraft(d.copy(date = it)) }, max = todayLocal()) }
                Field("Sumber") { SelectField(d.source, { vm.setDraft(d.copy(source = it)) }, CASH_COUNT_SOURCES) }
                Field("Jumlah kas fisik") { NumberInput(d.countedAmount, { vm.setDraft(d.copy(countedAmount = it)) }) }
                Field("Catatan (opsional)") { TextInput(d.note, { vm.setDraft(d.copy(note = it)) }) }
            }
        }
    }
    state.adjustTarget?.let { target ->
        PosModal({ vm.openAdjust(null) }, "Catat penyesuaian kas", "Selisih ${absMoney(target.difference)}", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openAdjust(null) }, vm::saveAdjust, "Simpan", vm.canSaveNote() && !busy) }) {
            Field("Keterangan wajib") { TextInput(state.note, vm::setNote, "Contoh: selisih hitung laci") }
        }
    }
    state.voidTarget?.let {
        PosModal({ vm.openVoid(null) }, if (state.voidAdjustment) "Void penyesuaian kas" else "Void pencocokan kas", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openVoid(null) }, vm::saveVoid, "Void", vm.canSaveNote()) }) {
            Field("Alasan void") { TextInput(state.note, vm::setNote) }
        }
    }
}

@Composable
private fun CountCell(vm: CashCountsViewModel, c: CashCount, column: Int) {
    val color = if (c.voidedAt != null) Lv.muted else Lv.ink
    when (column) {
        0 -> T(formatDisplayDate(c.date), 11, color)
        1 -> Column {
            T(c.sourceLabel, 11, color)
            if (c.note.isNotEmpty()) T(c.note, 9, Lv.muted)
        }
        2 -> T(absMoney(c.countedAmount), 11, color)
        3 -> T(absMoney(c.systemAmount), 11, color)
        4 -> T(absMoney(c.difference), 11, color)
        5 -> when {
            c.voidedAt != null -> Badge("Void", BadgeTone.OUT)
            c.status == "MATCH" -> Badge("Sesuai", BadgeTone.OK)
            else -> Badge("Selisih", BadgeTone.LOW)
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val actions = vm.actions(c)
            if (actions.adjust) PosButton("Sesuaikan", { vm.openAdjust(c) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
            if (actions.voidAdjustment) PosButton("Void penyesuaian", { vm.openVoid(c, adjustment = true) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            if (actions.void) PosButton("Void", { vm.openVoid(c) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
        }
    }
}
