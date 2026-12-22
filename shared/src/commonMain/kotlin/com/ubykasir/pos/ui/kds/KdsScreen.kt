package com.ubykasir.pos.ui.kds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import com.ubykasir.pos.ui.shell.mainPadding

private data class ColumnStyle(val variant: ButtonVariant, val chipBg: Color, val chipFg: Color)

// kds/page.tsx COLUMNS: varian tombol dan warna chip per kolom.
private val COLUMN_STYLES = mapOf(
    "CONFIRMED" to ColumnStyle(ButtonVariant.DARK, Color(0xFFFDEBD8), Color(0xFF9A5B12)),
    "PREPARING" to ColumnStyle(ButtonVariant.SOFT, Color(0xFFE4DFFB), Lv.actionText),
    "READY" to ColumnStyle(ButtonVariant.SUCCESS, Color(0xFFDCF3E8), Lv.ok),
)

@Composable
fun KdsScreen(vm: KdsViewModel, nav: ShellNav) {
    val state by vm.orders.state.collectAsState()
    val pendingAction by vm.pending.collectAsState()
    val board = kdsBoard(state.data.orEmpty())
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lg = maxWidth >= 1024.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth))) {
            PageHeader("Dapur", "Pesanan yang sudah dikonfirmasi dan siap diproses.") {
                PosButton("Muat ulang", vm.orders::refresh, size = ButtonSize.SM)
            }
            if (board.pendingCount > 0) {
                val shape = RoundedCornerShape(12.dp)
                Text(
                    buildAnnotatedString {
                        pushStyle(SpanStyle(color = Lv.ink, fontWeight = FontWeight.Bold))
                        append("${board.pendingCount} pesanan")
                        pop()
                        append(" menunggu konfirmasi sebelum masuk dapur. ")
                        pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                        append("Buka Pesanan")
                        pop()
                    },
                    Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape)
                        .clickable { nav.openTab("orders") }.padding(horizontal = 12.dp, vertical = 10.dp),
                    color = Lv.muted, fontSize = fs(11),
                )
            }
            if (state.isLoading) LoadingState("Memuat antrean dapur...")
            if (state.isError) ErrorState(description = state.error, onRetry = vm.orders::refresh)
            if (!state.isLoading && !state.isError) {
                val columns = board.columns.map { (column, orders) ->
                    @Composable { m: Modifier ->
                        val style = COLUMN_STYLES.getValue(column.status)
                        val shape = RoundedCornerShape(24.dp)
                        Column(m.clip(shape).background(Color(0xFFF6F4FD)).border(1.dp, Lv.line, shape).padding(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                T(column.title, 16, weight = FontWeight.Bold)
                                T("${orders.size}", 11, style.chipFg, FontWeight.Bold, Modifier.clip(CircleShape).background(style.chipBg).padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (orders.isEmpty()) EmptyState("Kosong")
                                orders.forEach { order ->
                                    PosCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("#${order.orderNo}", color = Lv.action, fontSize = fs(11), fontWeight = FontWeight.Normal, fontFamily = FontFamily.Monospace)
                                            T(formatDateTime(order.createdAt), 11, Lv.muted, FontWeight.SemiBold)
                                        }
                                        T(
                                            (order.tableName?.let { "$it · " } ?: "") + order.channelLabel + (order.customerName?.let { " · $it" } ?: ""),
                                            14, weight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp),
                                        )
                                        // Pesanan tambahan meja: dapur hanya membuat item baru; item lama sudah diantar.
                                        val extra = order.pendingItemSummary
                                        if (!extra.isNullOrEmpty()) T("Tambahan: $extra", 12, weight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 10.dp))
                                        else T(order.itemSummary, 12, Lv.muted, modifier = Modifier.padding(vertical = 10.dp), lineHeight = 1.625f)
                                        PosButton(column.action, { vm.advance(order.orderNo, column.target) }, Modifier.fillMaxWidth(), variant = style.variant, enabled = !pendingAction)
                                    }
                                }
                            }
                        }
                    }
                }
                if (lg) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        columns.forEach { it(Modifier.weight(1f)) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { columns.forEach { it(Modifier.fillMaxWidth()) } }
                }
            }
        }
    }
}
