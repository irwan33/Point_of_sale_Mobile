package com.ubykasir.pos.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ikon garis SVG 24x24 dari web (stroke currentColor); path disalin apa adanya. */
fun lineIcon(name: String, vararg paths: String, strokeWidth: Float = 1.8f): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { d ->
            addPath(
                pathData = addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private fun rect(x: Int, y: Int, w: Int, h: Int, r: Int) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 -$r ${r}h-${w - 2 * r}a$r $r 0 0 1 -$r -${r}v-${h - 2 * r}a$r $r 0 0 1 $r -${r}z"

private fun circle(cx: Int, cy: Int, r: Int) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 -${2 * r} 0"

object LineIcons {
    // tab-icons.tsx
    val pos = lineIcon("pos", rect(4, 10, 16, 10, 2), "M7 10V5h10v5M8 14h2M14 14h2M8 17h8")
    val orders = lineIcon("orders", "M6 3h12v18l-3-2-3 2-3-2-3 2z", "M9 8h6M9 12h6M9 16h3")
    val kds = lineIcon("kds", "M7 3v8M5 3v5a2 2 0 0 0 4 0V3M7 11v10M17 3c-2 2-2 6 0 8v10")
    val tables = lineIcon("tables", rect(4, 4, 6, 6, 1), rect(14, 4, 6, 6, 1), rect(4, 14, 6, 6, 1), "M14 14h2v2M20 14v6h-4M17 18h0")
    val other = lineIcon("other", circle(12, 12, 7))
    val logout = lineIcon("logout", "M14 4h4a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4M10 16l-4-4 4-4M6 12h10")
    val switchTenant = lineIcon("switch", "M4 8h14l-3-3M20 16H6l3 3", strokeWidth = 2f)
    val eye = lineIcon("eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", circle(12, 12, 3), strokeWidth = 2f)
    val eyeOff = lineIcon("eyeOff", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", circle(12, 12, 3), "M3 3l18 18", strokeWidth = 2f)

    fun tab(tab: String) = when (tab) {
        "pos" -> pos
        "orders" -> orders
        "kds" -> kds
        "tables" -> tables
        else -> other
    }
}

@Composable
fun LineIcon(icon: ImageVector, tint: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier.size(size))
}

/** `<LineIcon path=...>` di halaman web (stroke 1.8). */
@Composable
fun PathIcon(path: String, tint: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
    val icon = remember(path) { lineIcon(path, path) }
    LineIcon(icon, tint, size, modifier)
}
