package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDisplayDate
import com.ubykasir.pos.core.money.financeMoney
import com.ubykasir.pos.core.money.financePercent
import com.ubykasir.pos.data.FinancialReport
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TabItem
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.components.DateInput
import com.ubykasir.pos.ui.components.todayLocal
import com.ubykasir.pos.ui.components.UnderlineTabs
import com.ubykasir.pos.ui.shell.LocalStoreSlug
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.shell.webUrl
import com.ubykasir.pos.ui.theme.Lv

private val R8 = RoundedCornerShape(8.dp)

@Composable
private fun Notice(text: String, bg: Color, border: Color, fg: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().clip(R8).background(bg).border(1.dp, border, R8).padding(horizontal = 12.dp, vertical = 8.dp)) { T(text, 10, fg, lineHeight = 1.6f) }
}

@Composable
private fun Warn(text: String) = Notice(text, Color(0xFFFDF8ED), Color(0xFFECD9B6), Lv.low)

/** Baris Table laporan: label (indent/tebal) dan nilai kanan, negatif merah. */
private class Rows {
    val items = mutableListOf<@Composable () -> Unit>()
    fun section(label: String) {
        items += { Box(Modifier.fillMaxWidth().background(Lv.soft).padding(8.dp)) { T(label.uppercase(), 10, Lv.muted, FontWeight.Bold) } }
    }
    fun row(label: String, value: Double = 0.0, strong: Boolean = false, indent: Boolean = false, text: String? = null) {
        items += {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                val weight = if (strong) FontWeight.Bold else FontWeight.Normal
                T(label, 11, weight = weight, modifier = Modifier.weight(1f).padding(start = if (indent) 16.dp else 0.dp))
                T(text ?: financeMoney(value), 11, if (value < 0) Lv.out else Lv.ink, weight)
            }
        }
    }
}

@Composable
private fun Statement(title: String, range: String, note: String, badges: @Composable () -> Unit, banners: @Composable ColumnScope.() -> Unit = {}, build: Rows.() -> Unit) {
    PosCard(Modifier.fillMaxWidth()) {
        banners()
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.padding(end = 8.dp)) {
                T(title, 13, weight = FontWeight.Bold)
                T(range, 10, Lv.muted)
                T(note, 9, Lv.muted, modifier = Modifier.padding(top = 2.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { badges() }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
        Row(Modifier.fillMaxWidth().padding(8.dp)) {
            T("Komponen", 10, Lv.muted, FontWeight.SemiBold, Modifier.weight(1f))
            T("Nilai", 10, Lv.muted, FontWeight.SemiBold)
        }
        Rows().apply(build).items.forEach { item ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            item()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceScreen(vm: FinanceViewModel, nav: ShellNav, open: (String) -> Unit) {
    if (!vm.canView) {
        Box(Modifier.fillMaxSize().padding(16.dp)) { ErrorState("Akses ditolak", "Finance hanya dapat diakses oleh Pemilik dan Manajer.") }
        return
    }
    val state by vm.state.collectAsState()
    val entitlements by vm.entitlements.state.collectAsState()
    val reportState = if (entitlements.data != null) vm.report.state.collectAsState().value else null
    val costAudit = if (vm.hasFeature("inv")) vm.costAudit.state.collectAsState().value.data else null
    val withBalance = vm.hasFeature("bal")
    val uri = LocalUriHandler.current
    val slug = LocalStoreSlug.current
    val report = reportState?.data
    val balance = report?.balance
    val hppNote = if (withBalance) "HPP: berdasarkan pemakaian bahan." else "HPP: dari HPP manual produk."
    val range = if (state.tab == "balance") "Per ${formatDisplayDate(balance?.asOf ?: state.asOf)}"
    else "${formatDisplayDate(report?.meta?.from ?: state.from)} s/d ${formatDisplayDate(report?.meta?.to ?: state.to)}"

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth)), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 1152.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeader("Finance", "Laba rugi, neraca, dan arus kas dari transaksi toko.", Modifier.padding(bottom = 0.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "close" to ("Tutup Periode" to "period-close"), "cash" to ("Kas Fisik" to "cash-counts"), "inv" to ("Audit Biaya" to "audit"),
                            "asset" to ("Aset Tetap" to "assets"), "loan" to ("Utang" to "loans"), "equity" to ("Modal & Prive" to "equity"), "buy" to ("Kelola Pembelian" to "purchases"),
                        ).forEach { (feature, link) ->
                            if (vm.hasFeature(feature)) PosButton(link.first, { open(link.second) }, variant = ButtonVariant.SOFT, size = ButtonSize.SM)
                        }
                        PosButton("Kelola Beban", { open("expenses") }, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                        // shortcut: ekspor Excel/PDF (berkas) dibuka di Finance web; generator berkas belum ada di aplikasi.
                        if (report != null) {
                            PosButton("Excel", { uri.openUri(webUrl(slug, "/app/finance")) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                            PosButton("PDF", { uri.openUri(webUrl(slug, "/app/finance")) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                        }
                    }
                }
                UnderlineTabs(listOf(TabItem("income", "Laba Rugi")) + (if (withBalance) listOf(TabItem("balance", "Neraca")) else emptyList()) + TabItem("cashflow", "Arus Kas"), state.tab, vm::setTab)
                PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                    if (state.tab == "balance") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                            Field("Posisi per tanggal", modifier = Modifier.width(160.dp)) { DateInput(state.asOf, vm::setAsOf) }
                            T(range, 10, Lv.muted, modifier = Modifier.padding(bottom = 4.dp))
                        }
                    } else {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                            PERIOD_LABELS.forEach { (value, label) ->
                                val active = state.period == value
                                Box(Modifier.clip(R8).background(if (active) Lv.action else Lv.surface).border(1.dp, if (active) Lv.action else Lv.line, R8).clickable { vm.choosePeriod(value) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    T(label, 10, if (active) Color.White else Lv.ink, if (active) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                            if (state.period == "custom") {
                                Field("Dari", modifier = Modifier.width(140.dp)) { DateInput(state.from, vm::setFrom) }
                                Field("Sampai", modifier = Modifier.width(140.dp)) { DateInput(state.to, vm::setTo) }
                            }
                            T(range, 10, Lv.muted, modifier = Modifier.padding(bottom = 4.dp))
                            PosButton("Muat ulang", vm.report::refresh, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                        }
                    }
                }
                costAudit?.costMismatches?.takeIf { it.isNotEmpty() }?.let { list ->
                    Warn("Biaya bahan tidak konsisten dengan replay movement: ${list.joinToString(", ") { "${it.name} (${financeMoney(it.costDifference)})" }}. Jalankan Audit Biaya/rekonsiliasi sebelum memakai data riil.")
                }
                report?.meta?.periodClosed?.let { Notice("Periode ditutup: ${formatDisplayDate(it.closedAt.take(10))}", Color(0xFFF4FBF6), Color(0xFFBFE0CF), Lv.ok) }
                if (state.tab != "balance" && report?.meta?.periodClosed == null && report?.meta?.periodOngoing == true) {
                    Notice("Periode berjalan; angka dapat berubah.", Color(0xFFF4F8FC), Color(0xFFD8E4F0), Lv.muted)
                }
                if (balance != null && (balance.depreciationWarning || balance.negativeCash || balance.openingBalancePending)) {
                    Warn(buildString {
                        if (balance.depreciationWarning) append("Ada beban penyusutan manual lama; gunakan modul Aset Tetap. ")
                        if (balance.negativeCash) append("Saldo kas negatif; periksa setoran modal atau data pembayaran. ")
                        if (balance.openingBalancePending) append("Saldo awal persediaan belum di-offset sebagai modal pemilik. ")
                    }.trim())
                }
                when {
                    reportState == null || reportState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat laporan keuangan...") }
                    reportState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = reportState.error, onRetry = vm.report::refresh) }
                    report != null -> Statements(report, state.tab, range, "Pendapatan dan beban: basis kas. $hppNote Arus kas operasi: ${financeMoney(report.cashflow.operating.total)}.", withBalance)
                }
            }
        }
    }
}

@Composable
private fun Statements(report: FinancialReport, tab: String, range: String, note: String, withBalance: Boolean) {
    val income = report.income
    when (tab) {
        "income" -> Statement("Laba Rugi", range, note, badges = {
            Badge("Margin kotor ${financePercent(income.grossMargin)}", BadgeTone.MUTED)
            Badge("Margin bersih ${financePercent(income.netMargin)}", BadgeTone.MUTED)
        }, banners = {
            if (!income.expenseDataAvailable) Warn("Beban operasional belum terisi. Laba bersih belum memperhitungkan gaji, sewa, utilitas, penyusutan, dan beban lain.")
            else Box(Modifier.fillMaxWidth().background(Lv.soft).padding(horizontal = 16.dp, vertical = 8.dp)) { T("Berdasarkan beban yang dicatat.", 10, Lv.muted) }
            if (income.legacyManualDepreciationCount > 0) Warn("Ada beban penyusutan manual lama. Penyusutan baru memakai jadwal aset tetap.")
            if (income.zeroHppOrderCount > 0) Warn("HPP mungkin kurang: ${income.zeroHppOrderCount} pesanan dengan HPP 0 (pendapatan terdampak ${financeMoney(income.zeroHppRevenue)}).")
        }) {
            section("Pendapatan")
            row("Penjualan minuman", income.revenue.beverages, indent = true)
            row("Penjualan makanan", income.revenue.food, indent = true)
            if (income.revenue.otherIncome != 0.0) row("Pendapatan lain", income.revenue.otherIncome, indent = true)
            if (income.revenue.refundPriorPeriod != 0.0) row("Refund pesanan periode sebelumnya", -income.revenue.refundPriorPeriod, indent = true)
            row("Total pendapatan", income.revenue.total, strong = true)
            row("Harga pokok penjualan (HPP)", income.cogs, strong = true)
            row("Laba kotor", income.grossProfit, strong = true)
            section("Beban operasional")
            row("Gaji", income.expenses.salaries, indent = true)
            row("Sewa", income.expenses.rent, indent = true)
            row("Utilitas", income.expenses.utilities, indent = true)
            row("Penyusutan", income.expenses.depreciation, indent = true)
            row("Beban lainnya", income.expenses.other, indent = true)
            row("Total beban operasional", income.expenses.total, strong = true)
            row("Beban bunga", income.interestExpense)
            row("Laba bersih", income.netProfit, strong = true)
        }
        "balance" -> report.balance?.let { b ->
            Statement("Neraca", range, note, badges = {
                Badge(if (b.isBalanced) "Seimbang" else "Tidak seimbang · selisih ${financeMoney(b.difference)}", if (b.isBalanced) BadgeTone.OK else BadgeTone.OUT)
            }) {
                section("Aset lancar")
                row("Kas", b.assets.current.cash, indent = true)
                row("Persediaan (nilai historis, rata-rata tertimbang)", b.assets.current.inventory, indent = true)
                row("Total aset lancar", b.assets.current.total, strong = true)
                section("Aset tetap")
                row("Peralatan (harga perolehan)", b.assets.fixed.equipment, indent = true)
                row("Akumulasi penyusutan", -b.assets.fixed.accumulatedDepreciation, indent = true)
                row("Nilai buku bersih", b.assets.fixed.netBookValue, indent = true)
                row("Total aset tetap", b.assets.fixed.total, strong = true)
                row("Total aset", b.assets.total, strong = true)
                section("Kewajiban")
                row("Utang usaha", b.liabilities.tradePayable, indent = true)
                row("Utang bank", b.liabilities.bankLoan, indent = true)
                row("Utang bank jangka pendek (<= 12 bulan)", indent = true, text = b.liabilities.shortTerm?.let(::financeMoney) ?: "Belum tersedia")
                row("Utang bank jangka panjang", b.liabilities.longTerm, indent = true)
                row("Utang bank belum diklasifikasikan", b.liabilities.unclassified, indent = true)
                row("Bunga terutang", b.liabilities.interestPayable, indent = true)
                row("Total kewajiban", b.liabilities.total, strong = true)
                section("Ekuitas")
                row("Modal pemilik", b.equity.ownerCapital, indent = true)
                row("Laba ditahan / laba tahun berjalan", b.equity.retainedEarnings, indent = true)
                row("Total ekuitas", b.equity.total, strong = true)
                row("Total kewajiban + ekuitas", b.totalLiabilitiesAndEquity, strong = true)
            }
        }
        else -> {
            val c = report.cashflow
            Statement("Arus Kas", range, note, badges = {
                c.isReconciled?.let { reconciled ->
                    val text = report.meta.reconciliation?.let { "Terakhir dicocokkan dengan kas fisik: ${formatDisplayDate(it.date)} (selisih ${financeMoney(it.difference)})" }
                        ?: if (reconciled) "Konsisten dengan data transaksi" else "Selisih kas ${financeMoney((c.closingCash ?: 0.0) - (c.balanceSheetCash ?: 0.0))}"
                    Badge(text, if (reconciled) BadgeTone.OK else BadgeTone.OUT)
                }
            }) {
                section("Aktivitas operasi")
                row("Penerimaan dari pelanggan", c.operating.receipts, indent = true)
                if (withBalance) row("Pembayaran ke pemasok (pembelian dibayar)", if (c.supplierPaymentsAvailable) -c.operating.supplierPayments else 0.0, indent = true,
                    text = if (c.supplierPaymentsAvailable) financeMoney(-c.operating.supplierPayments) else "Belum ada data")
                if (!withBalance || c.operating.rawMaterials > 0) row("Belanja bahan", -c.operating.rawMaterials, indent = true)
                row("Gaji", -c.operating.salaries, indent = true)
                row("Beban operasional lain", -c.operating.other, indent = true)
                if (withBalance) row("Beban bunga", -c.operating.interest, indent = true)
                row("Total arus kas operasi", c.operating.total, strong = true)
                if (withBalance) {
                    section("Aktivitas investasi")
                    row("Pembelian peralatan", -c.investing.equipmentPurchase, indent = true)
                    row("Penjualan peralatan", c.investing.equipmentSale, indent = true)
                    row("Total arus kas investasi", c.investing.total, strong = true)
                    section("Aktivitas pendanaan")
                    row("Penerimaan utang", c.financing.debtReceived, indent = true)
                    row("Pembayaran utang", -c.financing.debtPaid, indent = true)
                    row("Tambahan modal pemilik", c.financing.capitalContribution, indent = true)
                    row("Prive", -c.financing.drawings, indent = true)
                    row("Total arus kas pendanaan", c.financing.total, strong = true)
                }
                row("Kenaikan/penurunan bersih kas", c.netChange, strong = true)
                if (withBalance) {
                    row("Kas awal", c.openingCash ?: 0.0)
                    row("Kas akhir", c.closingCash ?: 0.0, strong = true)
                }
            }
        }
    }
    PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        T("Catatan data", 11, weight = FontWeight.Bold)
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            report.meta.notes.forEach { T("•  $it", 10, Lv.muted, lineHeight = 1.6f) }
        }
    }
}
