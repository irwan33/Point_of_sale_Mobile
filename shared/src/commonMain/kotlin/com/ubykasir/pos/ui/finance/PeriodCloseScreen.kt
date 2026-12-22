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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.data.PeriodClose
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
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.theme.Lv

@Composable
fun PeriodCloseScreen(vm: PeriodCloseViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Penutupan periode hanya untuk Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val busy by vm.mutator.busy.collectAsState()
    val listState by vm.closes.state.collectAsState()
    FinancePage(maxWidth = 1024.dp) { sm ->
        PageHeader("Penutupan Periode", "Periode tertutup menolak transaksi bertanggal pada bulan tersebut sampai dibuka kembali.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            if (vm.canWrite) PosButton("Tutup Periode", { vm.update { it.copy(open = true) } }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
        val closes = listState.data.orEmpty()
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat periode...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.closes::refresh) }
            closes.isEmpty() -> EmptyState("Belum ada periode ditutup", "Tutup periode setelah laporan seimbang dan kas fisik dicocokkan.")
            sm -> PosCard(Modifier.fillMaxWidth()) {
                DataTable(listOf("Periode" to false, "Status" to false, "Ditutup" to false, "Catatan" to false, "" to true), listOf(0.8f, 1f, 1.4f, 1.6f, 1f), closes.size) { row, column ->
                    CloseCell(vm, closes[row], column)
                }
            }
            else -> closes.forEach { close ->
                PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { CloseCell(vm, close, 0); CloseCell(vm, close, 2) }
                        CloseCell(vm, close, 1)
                    }
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { CloseCell(vm, close, 3) }
                        CloseCell(vm, close, 4)
                    }
                }
            }
        }
    }
    if (state.open) {
        val dismiss = { vm.update { it.copy(open = false) } }
        PosModal(dismiss, "Tutup periode", maxWidth = 384.dp, footer = { ModalActions(dismiss, vm::close, "Tutup", !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Bulan (YYYY-MM)") { TextInput(state.yearMonth, { v -> vm.update { it.copy(yearMonth = v) } }, "2026-11") }
                Field("Catatan") { TextInput(state.note, { v -> vm.update { it.copy(note = v) } }) }
                Field("Alasan lewati CashCount (opsional)") { TextInput(state.skipReason, { v -> vm.update { it.copy(skipReason = v) } }, "Contoh: kas fisik belum tersedia") }
                Field("Alasan lewati pesanan pending (opsional, OWNER)") {
                    TextInput(state.skipPendingReason, { v -> vm.update { it.copy(skipPendingReason = v) } }, "Contoh: pesanan uji akan dibatalkan besok")
                }
            }
        }
    }
    if (state.reopenTarget != null) {
        val dismiss = { vm.update { it.copy(reopenTarget = null) } }
        PosModal(dismiss, "Buka kembali periode", maxWidth = 384.dp, footer = { ModalActions(dismiss, vm::reopen, "Buka", vm.canReopen()) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Alasan wajib") { TextInput(state.reopenReason, { v -> vm.update { it.copy(reopenReason = v) } }) }
                Field("PIN OWNER") {
                    PosInput(state.reopenPin, { v -> vm.update { it.copy(reopenPin = v) } }, Modifier.fillMaxWidth(), keyboardType = KeyboardType.NumberPassword,
                        visualTransformation = PasswordVisualTransformation())
                }
                T("Wajib untuk membuka kembali periode", 9, Lv.muted)
            }
        }
    }
}

@Composable
private fun CloseCell(vm: PeriodCloseViewModel, c: PeriodClose, column: Int) {
    when (column) {
        0 -> T(c.yearMonth, 11, weight = FontWeight.Bold)
        1 -> if (c.isClosed) Badge("Ditutup", BadgeTone.OK) else Badge("Dibuka kembali", BadgeTone.MUTED)
        2 -> Column {
            T(c.closedByName ?: "-", 11)
            if (c.closedAt.isNotEmpty()) T(formatDateTime(c.closedAt), 9, Lv.muted)
        }
        3 -> Column {
            T(c.note.ifEmpty { "-" }, 11)
            c.reopenReason?.let { T("Reopen: $it", 9, Lv.muted) }
        }
        else -> if (vm.canWrite && c.isClosed) PosButton("Buka kembali", { vm.update { it.copy(reopenTarget = c, reopenReason = "") } }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
    }
}
