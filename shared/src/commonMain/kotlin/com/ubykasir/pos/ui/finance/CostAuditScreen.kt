package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.DataTable
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.theme.Lv

private val R8 = RoundedCornerShape(8.dp)

@Composable
private fun TitledCard(title: String, modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable ColumnScope.() -> Unit) {
    PosCard(modifier, padding = 12.dp) {
        T(title, 11, weight = FontWeight.Bold)
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

/** Baris tabel di tablet, kartu label/nilai di HP. */
@Composable
private fun ResponsiveTable(sm: Boolean, headers: List<Pair<String, Boolean>>, weights: List<Float>, count: Int, cell: (Int, Int) -> String, color: (Int, Int) -> Color = { _, _ -> Lv.ink }) {
    if (sm) {
        DataTable(headers, weights, count) { row, column -> T(cell(row, column), 11, color(row, column)) }
    } else {
        Column {
            repeat(count) { row ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    headers.indices.forEach { column ->
                        Row { T(headers[column].first, 10, Lv.muted, modifier = Modifier.weight(1f)); T(cell(row, column), 10, color(row, column)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CostAuditScreen(vm: CostAuditViewModel, onBack: () -> Unit) {
    if (!vm.canView) {
        ErrorState("Akses ditolak", "Audit biaya hanya untuk Pemilik dan Manajer.")
        return
    }
    val auditState = vm.audit.state.collectAsState().value
    val backfillState = vm.backfill.state.collectAsState().value
    vm.ingredientId.collectAsState().value
    FinancePage { sm ->
        PageHeader("Audit Biaya Bahan", "Telusuri movement, rata-rata berjalan, konversi satuan, dan dry-run backfill HPP. Tidak ada perubahan data.", Modifier.padding(bottom = 0.dp)) {
            PosButton("Kembali ke Laporan", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
        }
        val audit = auditState.data
        when {
            auditState.isLoading -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { LoadingState("Memuat audit biaya...") }
            auditState.isError -> PosCard(Modifier.fillMaxWidth(), padding = 16.dp) { ErrorState(description = auditState.error, onRetry = vm.audit::refresh) }
            audit != null -> {
                PosCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            T("Ringkasan", 12, weight = FontWeight.Bold)
                            T(auditSummary(audit), 10, Lv.muted)
                        }
                        if (audit.anomalies.isNotEmpty()) Badge("Ada anomali", BadgeTone.OUT) else Badge("Tidak ada anomali", BadgeTone.OK)
                    }
                }
                if (audit.ingredientsWithoutCostBounds.isNotEmpty()) TitledCard("Bahan belum punya batas biaya min/max") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        audit.ingredientsWithoutCostBounds.forEach {
                            Box(Modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, Lv.line, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 4.dp)) {
                                T("${it.name} (${absMoney(it.currentCost)}/${it.baseUnit})", 10, Lv.muted)
                            }
                        }
                    }
                }
                if (audit.costMismatches.isNotEmpty()) TitledCard("Rekonsiliasi biaya tersimpan vs replay movement") {
                    audit.costMismatches.forEach {
                        FlowRow(Modifier.fillMaxWidth().clip(R8).background(Color(0xFFFDF8ED)).border(1.dp, Color(0xFFECD9B6), R8).padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            T(it.name, 10)
                            T("tersimpan ${absMoney(it.currentCost)}/${it.baseUnit} · replay ${absMoney(it.replayedCost)}/${it.baseUnit} · selisih ${absMoney(it.costDifference)}", 10)
                        }
                    }
                }
                val selected = vm.selected()
                PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                        Field("Bahan", modifier = Modifier.width(240.dp)) {
                            SelectField(selected?.id ?: "", vm::select, audit.ingredients.map { it.id to "${it.name} (${it.baseUnit})" })
                        }
                        selected?.let { T(auditIngredientLine(it), 10, Lv.muted, modifier = Modifier.padding(bottom = 6.dp)) }
                    }
                }
                selected?.let { ing ->
                    PosCard(Modifier.fillMaxWidth()) {
                        T("Movement ${ing.name}", 12, weight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                        val ms = ing.movements
                        ResponsiveTable(sm, listOf("Tanggal" to false, "Jenis" to false, "Qty" to true, "Unit cost" to true, "Nilai" to true, "Rata-rata berjalan" to true, "Input pembelian" to false),
                            listOf(1f, 1f, 0.8f, 1f, 1f, 1.1f, 1.8f), ms.size, { row, column ->
                                val m = ms[row]
                                when (column) {
                                    0 -> m.date
                                    1 -> m.typeLabel
                                    2 -> "${jsNumberString(m.quantity)} ${m.unit}"
                                    3 -> m.unitCost?.let { "${absMoney(it)}/${m.unit}" } ?: "-"
                                    4 -> m.value?.let(::absMoney) ?: "-"
                                    5 -> "${absMoney(m.runningAverage)}/${m.unit}"
                                    else -> auditInputLine(m)
                                }
                            })
                    }
                }
                if (audit.productsWithoutRecipe.isNotEmpty() || audit.productsWithUntrackedRecipe.isNotEmpty() || audit.zeroHppOrders.isNotEmpty()) {
                    val cards: List<Pair<String, List<Pair<String, String?>>>> = listOf(
                        "Produk tanpa resep" to audit.productsWithoutRecipe.map { it.name to "${it.orderCount} item · ${absMoney(it.affectedRevenue)}" },
                        "Produk dengan resep belum tracked" to audit.productsWithUntrackedRecipe.map { it.name to null },
                        "Pesanan dengan HPP 0" to audit.zeroHppOrders.map { it.orderNo to absMoney(it.total) },
                    )
                    val body: @Composable (Pair<String, List<Pair<String, String?>>>, Modifier) -> Unit = { (title, rows), modifier ->
                        TitledCard(title, modifier) {
                            if (rows.isEmpty()) T("Tidak ada.", 10, Lv.muted)
                            rows.forEach { (name, right) -> Row { T(name, 10, modifier = Modifier.weight(1f), maxLines = 1); right?.let { T(it, 10, Lv.muted) } } }
                        }
                    }
                    if (sm) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { cards.forEach { body(it, Modifier.weight(1f)) } }
                    else cards.forEach { body(it, Modifier.fillMaxWidth()) }
                }
                val backfill = backfillState.data
                PosCard(Modifier.fillMaxWidth()) {
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        T("Dry-run backfill HPP", 12, weight = FontWeight.Bold)
                        backfill?.summary?.let {
                            T("${it.orderCount} pesanan · lama ${absMoney(it.oldHpp)} · baru ${absMoney(it.newHpp)} · selisih ${absMoney(it.difference)}", 10, Lv.muted)
                        }
                    }
                    when {
                        backfillState.isLoading -> Box(Modifier.padding(16.dp)) { LoadingState("Menghitung dry-run...") }
                        backfillState.isError -> Box(Modifier.padding(16.dp)) { ErrorState(description = backfillState.error) }
                        backfill != null -> ResponsiveTable(sm, listOf("Pesanan" to false, "Tanggal konfirmasi" to false, "HPP lama" to true, "HPP baru" to true, "Selisih" to true),
                            listOf(1f, 1.4f, 1f, 1f, 1f), backfill.orders.size, { row, column ->
                                val o = backfill.orders[row]
                                when (column) { 0 -> o.orderNo; 1 -> o.confirmedAt ?: "-"; 2 -> absMoney(o.oldHpp); 3 -> absMoney(o.newHpp); else -> absMoney(o.difference) }
                            }, color = { row, column -> if (column == 4 && backfill.orders[row].difference > 0) Lv.out else Lv.ink })
                    }
                }
                backfill?.summary?.let {
                    Box(Modifier.fillMaxWidth().clip(R8).background(Color(0xFFF4F8FC)).border(1.dp, Color(0xFFD8E4F0), R8).padding(horizontal = 12.dp, vertical = 8.dp)) {
                        T("${it.note} Dampak laba kotor: ${absMoney(it.grossProfitImpact)}; dampak persediaan: ${absMoney(it.inventoryImpact)}.", 10, Lv.muted, lineHeight = 1.6f)
                    }
                }
            }
        }
    }
}
