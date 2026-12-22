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
import com.ubykasir.pos.data.FixedAsset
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

@Composable
fun FixedAssetsScreen(vm: FixedAssetsViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Aset Tetap hanya dapat diakses Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val busy by vm.mutator.busy.collectAsState()
    val listState by vm.assets.state.collectAsState()
    val loans = vm.loans.state.collectAsState().value.data.orEmpty()
    FinancePage { sm ->
        PageHeader("Aset Tetap", "Penyusutan dimulai pada bulan perolehan. Penjualan/pelepasan belum didukung.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            if (vm.canWrite) PosButton("+ Aset Tetap", { vm.openCreate(true) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
        val assets = listState.data.orEmpty()
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat aset...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.assets::refresh) }
            assets.isEmpty() -> EmptyState("Belum ada aset tetap", "Tambahkan peralatan atau aset tetap lainnya.")
            sm -> PosCard(Modifier.fillMaxWidth()) {
                val headers = listOf("Aset" to false, "Perolehan" to false, "Pendanaan" to false, "Harga" to true, "Penyusutan/bln" to true, "Akumulasi" to true, "Nilai buku" to true, "" to true)
                DataTable(headers, listOf(1.6f, 1f, 1f, 1f, 1f, 1f, 1f, 0.6f), assets.size) { row, column -> AssetCell(vm, assets[row], column) }
            }
            else -> assets.forEach { asset ->
                PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) { AssetCell(vm, asset, 0) }
                        AssetCell(vm, asset, 2)
                    }
                    listOf("Perolehan" to formatDisplayDate(asset.acquisitionDate), "Harga" to absMoney(asset.cost), "Penyusutan/bln" to absMoney(asset.monthlyDepreciation),
                        "Akumulasi" to absMoney(asset.accumulatedDepreciation), "Nilai buku" to absMoney(asset.netBookValue)).forEach { (label, value) ->
                        Row(Modifier.padding(top = 4.dp)) { T(label, 11, Lv.muted, modifier = Modifier.weight(1f)); T(value, 11) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { AssetCell(vm, asset, 7) }
                }
            }
        }
    }
    if (state.createOpen) {
        val d = state.draft
        PosModal({ vm.openCreate(false) }, "Aset tetap baru", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openCreate(false) }, vm::create, if (busy) "Menyimpan..." else "Simpan", !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Nama aset") { TextInput(d.name, { vm.setDraft(d.copy(name = it)) }) }
                Field("Tanggal perolehan") { DateInput(d.acquisitionDate, { vm.setDraft(d.copy(acquisitionDate = it)) }, max = todayLocal()) }
                TwoColumns(
                    { Field("Harga perolehan") { NumberInput(d.cost, { vm.setDraft(d.copy(cost = it)) }) } },
                    { Field("Umur (bulan)") { NumberInput(d.usefulLifeMonths, { vm.setDraft(d.copy(usefulLifeMonths = it)) }) } },
                )
                Field("Nilai residu") { NumberInput(d.salvageValue, { vm.setDraft(d.copy(salvageValue = it)) }) }
                Field("Sumber dana") { SelectField(d.fundingSource, vm::setFunding, FIXED_ASSET_FUNDING_SOURCES) }
                if (d.fundingSource == "UTANG") Field("Pinjaman") {
                    SelectField(d.loanId, { vm.setDraft(d.copy(loanId = it)) }, listOf("" to "Pilih pinjaman") + loans.map { it.id to "${it.lender} · sisa ${absMoney(it.outstandingPrincipal)}" })
                }
                if (d.fundingSource == "SETORAN_PEMILIK") T("Aset ini otomatis dicatat sebagai setoran modal pemilik (non-kas).", 10, Lv.muted)
            }
        }
    }
    if (state.voidTarget != null) {
        PosModal({ vm.openVoid(null) }, "Void aset tetap", maxWidth = 384.dp, footer = { ModalActions({ vm.openVoid(null) }, vm::saveVoid, "Void", vm.canSaveVoid() && !busy) }) {
            Field("Alasan void") { TextInput(state.voidReason, vm::setVoidReason, "Contoh: salah input aset") }
        }
    }
    CashGuardDialog(vm.cashGuard)
}

@Composable
private fun AssetCell(vm: FixedAssetsViewModel, a: FixedAsset, column: Int) {
    val color = if (a.voidedAt != null) Lv.muted else Lv.ink
    when (column) {
        0 -> Column {
            T(a.name, 11, color, FontWeight.Bold)
            T("${a.usefulLifeMonths} bulan · residu ${absMoney(a.salvageValue)}", 9, Lv.muted)
            if (a.voidedAt != null) Badge("Void", BadgeTone.OUT, Modifier.padding(top = 4.dp))
        }
        1 -> T(formatDisplayDate(a.acquisitionDate), 11, color)
        2 -> Column(horizontalAlignment = Alignment.End) {
            Badge(a.fundingSourceLabel, BadgeTone.MUTED)
            a.loan?.let { T(it.lender, 9, Lv.muted, modifier = Modifier.padding(top = 4.dp)) }
        }
        3 -> T(absMoney(a.cost), 11, color)
        4 -> T(absMoney(a.monthlyDepreciation), 11, color)
        5 -> T(absMoney(a.accumulatedDepreciation), 11, color)
        6 -> T(absMoney(a.netBookValue), 11, color)
        else -> if (vm.canWrite && a.voidedAt == null) PosButton("Void", { vm.openVoid(a) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
    }
}
