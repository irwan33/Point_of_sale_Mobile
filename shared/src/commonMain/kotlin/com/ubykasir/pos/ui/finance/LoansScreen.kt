package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDisplayDate
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.Loan
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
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
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoansScreen(vm: LoansViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Utang hanya dapat diakses Pemilik dan Manajer.")
        return
    }
    val state by vm.state.collectAsState()
    val busy by vm.mutator.busy.collectAsState()
    val listState by vm.loans.state.collectAsState()
    FinancePage { sm ->
        PageHeader("Utang Bank / Leasing", "Pencairan pinjaman, pembayaran pokok, dan bunga. Jadwal angsuran dapat diubah selama belum ada pembayaran.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            if (vm.canWrite) PosButton("+ Pinjaman", { vm.openCreate(true) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
        val loans = listState.data.orEmpty()
        when {
            listState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat pinjaman...") }
            listState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = listState.error, onRetry = vm.loans::refresh) }
            loans.isEmpty() -> EmptyState("Belum ada pinjaman", "Tambahkan utang bank atau leasing.")
            else -> loans.forEach { LoanCard(vm, it, sm) }
        }
    }
    if (state.createOpen) {
        val d = state.draft
        PosModal({ vm.openCreate(false) }, "Pinjaman baru", maxWidth = 384.dp,
            footer = { ModalActions({ vm.openCreate(false) }, vm::create, if (busy) "Menyimpan..." else "Simpan", !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Pemberi pinjaman") { TextInput(d.lender, { vm.setDraft(d.copy(lender = it)) }) }
                Field("Pokok pinjaman") { NumberInput(d.principal, { vm.setDraft(d.copy(principal = it)) }) }
                Field("Tanggal pencairan") { DateInput(d.disbursementDate, { vm.setDraft(d.copy(disbursementDate = it)) }, max = todayLocal()) }
                TwoColumns(
                    { Field("Bunga / tahun (%)") { NumberInput(d.annualRatePercent, { vm.setDraft(d.copy(annualRatePercent = it)) }) } },
                    { Field("Tenor (bulan)") { NumberInput(d.tenorMonths, { vm.setDraft(d.copy(tenorMonths = it)) }) } },
                )
                TwoColumns(
                    { Field("Metode angsuran") { SelectField(d.installmentMethod, { vm.setDraft(d.copy(installmentMethod = it)) }, listOf("POKOK_TETAP" to "Pokok tetap", "ANUITAS" to "Anuitas")) } },
                    {
                        Field("Bunga terutang") {
                            SelectField(d.accrueInterest.toString(), { vm.setDraft(d.copy(accrueInterest = it == "true")) }, listOf("false" to "Basis kas (default)", "true" to "Akrual"))
                        }
                    },
                )
            }
        }
    }
    state.payment?.let { p ->
        val loan = listState.data.orEmpty().find { it.id == p.loanId }
        PosModal({ vm.setPayment(null) }, "Bayar pinjaman", loan?.let { "Sisa pokok ${absMoney(it.outstandingPrincipal)}" }, maxWidth = 384.dp,
            footer = { ModalActions({ vm.setPayment(null) }, vm::pay, "Simpan", vm.canPay() && !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Tanggal bayar") { DateInput(p.date, { vm.setPayment(p.copy(date = it)) }, max = todayLocal()) }
                TwoColumns(
                    { Field("Pokok") { NumberInput(p.principalAmount, { vm.setPayment(p.copy(principalAmount = it)) }) } },
                    { Field("Bunga") { NumberInput(p.interestAmount, { vm.setPayment(p.copy(interestAmount = it)) }) } },
                )
                Field("Metode") { SelectField(p.method, { vm.setPayment(p.copy(method = it)) }, CASH_PAYMENT_METHODS) }
            }
        }
    }
    state.scheduleTarget?.let { target ->
        PosModal({ vm.editSchedule(null) }, "Ubah jadwal angsuran", "Total pokok jadwal harus sama dengan pokok pinjaman ${absMoney(target.principal)}", maxWidth = 512.dp,
            footer = { ModalActions({ vm.editSchedule(null) }, vm::saveSchedule, if (busy) "Menyimpan..." else "Simpan jadwal", vm.canSaveSchedule() && !busy) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.scheduleRows.forEachIndexed { index, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        Field("Jatuh tempo", modifier = Modifier.weight(1f)) { DateInput(row.dueDate, { vm.setRow(index, row.copy(dueDate = it)) }) }
                        Field("Pokok", modifier = Modifier.weight(1f)) { NumberInput(row.principalAmount, { vm.setRow(index, row.copy(principalAmount = it)) }) }
                        Field("Bunga", modifier = Modifier.weight(1f)) { NumberInput(row.interestAmount, { vm.setRow(index, row.copy(interestAmount = it)) }) }
                        PosButton("Hapus", { vm.removeRow(index) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                    }
                }
                PosButton("+ Baris angsuran", vm::addRow, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                T("Total pokok jadwal ${absMoney(vm.scheduleTotal())} dari ${absMoney(target.principal)}", 10, Lv.muted)
            }
        }
    }
    if (state.voidTarget != null) {
        PosModal({ vm.openVoid(null) }, "Void pinjaman", maxWidth = 384.dp, footer = { ModalActions({ vm.openVoid(null) }, vm::saveVoid, "Void", vm.canSaveVoid() && !busy) }) {
            Field("Alasan void") { TextInput(state.voidReason, vm::setVoidReason, "Contoh: pinjaman dibatalkan") }
        }
    }
    CashGuardDialog(vm.cashGuard)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoanCard(vm: LoansViewModel, loan: Loan, sm: Boolean) {
    PosCard(Modifier.fillMaxWidth()) {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.padding(end = 8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(loan.lender, 13, weight = FontWeight.Bold)
                    Badge(loan.statusLabel, when (loan.status) { "VOID" -> BadgeTone.OUT; "PAID" -> BadgeTone.OK; else -> BadgeTone.LOW })
                }
                T("Pencairan ${formatDisplayDate(loan.disbursementDate)} · bunga ${jsNumberString(loan.annualRatePercent)}% / tahun · tenor ${loan.tenorMonths} bulan · " +
                    (if (loan.installmentMethod == "ANUITAS") "anuitas" else "pokok tetap") + (if (loan.accrueInterest) " · bunga terutang aktif" else " · basis kas"),
                    10, Lv.muted, modifier = Modifier.padding(top = 2.dp))
            }
            if (vm.canWrite && loan.status != "VOID") Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PosButton("Bayar", { vm.payLoan(loan) }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                if (vm.canEditSchedule(loan)) PosButton("Edit jadwal", { vm.editSchedule(loan) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                PosButton("Void", { vm.openVoid(loan) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
        Divider()
        val stats = listOf("Pokok" to loan.principal, "Sudah dibayar" to loan.paidPrincipal, "Sisa utang" to loan.outstandingPrincipal, "Bunga dibayar" to loan.paidInterest)
        (if (sm) listOf(stats) else stats.chunked(2)).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (label, value) -> Column(Modifier.weight(1f)) { T(label, 9, Lv.muted); T(absMoney(value), 12, weight = FontWeight.Bold) } }
            }
        }
        if (loan.installments.isNotEmpty()) {
            Divider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("Jadwal angsuran", 9, Lv.muted, FontWeight.SemiBold)
                loan.installments.forEach { item ->
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                        T(formatDisplayDate(item.dueDate), 10)
                        T("pokok ${absMoney(item.principalAmount)} · bunga ${absMoney(item.interestAmount)}", 10)
                        when (item.status) {
                            "PAID" -> Badge("Dibayar", BadgeTone.OK)
                            "VOID" -> Badge("Void", BadgeTone.OUT)
                            else -> Badge("Terjadwal", BadgeTone.LOW)
                        }
                        if (vm.canWrite && item.status == "SCHEDULED" && loan.status != "VOID") {
                            PosButton("Bayar", { vm.payInstallment(loan, item) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                        }
                    }
                }
            }
        }
        if (loan.payments.isNotEmpty()) {
            Divider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("Pembayaran", 9, Lv.muted, FontWeight.SemiBold)
                loan.payments.forEach { item ->
                    Row(Modifier.fillMaxWidth()) {
                        T(formatDisplayDate(item.date), 10, if (loan.voidedAt != null) Lv.muted else Lv.ink, modifier = Modifier.weight(1f))
                        T("pokok ${absMoney(item.principalAmount)} · bunga ${absMoney(item.interestAmount)}", 10)
                    }
                }
            }
        }
    }
}
