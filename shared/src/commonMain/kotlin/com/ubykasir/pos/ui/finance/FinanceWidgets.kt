package com.ubykasir.pos.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.money.jsRound
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.theme.Lv
import kotlin.math.abs

/** `Rp ${Math.abs(Math.round(v)).toLocaleString('id-ID')}` subhalaman Finance (tanpa tanda). */
fun absMoney(value: Double): String = "Rp " + abs(jsRound(value)).toLong().toString().reversed().chunked(3).joinToString(".").reversed()

/** Wadah halaman Finance: `mx-auto max-w-6xl`, bisa digulir; `sm` = lebar >= 640dp. */
@Composable
fun FinancePage(maxWidth: Dp = 1152.dp, content: @Composable ColumnScope.(sm: Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sm = this.maxWidth >= 640.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(this.maxWidth)), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = maxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) { content(sm) }
        }
    }
}

@Composable
fun WarnBox(text: String) {
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.fillMaxWidth().clip(shape).background(Color(0xFFFDF8ED)).border(1.dp, Color(0xFFECD9B6), shape).padding(horizontal = 12.dp, vertical = 8.dp)) { T(text, 10, Lv.low, lineHeight = 1.6f) }
}
