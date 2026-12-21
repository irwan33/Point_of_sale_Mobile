package com.ubykasir.pos.ui.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Token warna Lavender OS (apps/web/app/globals.css). */
object Lv {
    val canvas = Color(0xFFF3F1FB)
    val surface = Color(0xFFFFFFFF)
    val soft = Color(0xFFF7F6FD)
    val ink = Color(0xFF24213A)
    val muted = Color(0xFF6C6884)
    val faint = Color(0xFFA29EB8)
    val line = Color(0xFFE8E4F4)
    val action = Color(0xFF7464D8)
    val hover = Color(0xFF6352C8)
    val accent = Color(0xFFECE9FC)
    val low = Color(0xFFB7791F)
    val out = Color(0xFFC2455A)
    val ok = Color(0xFF2C8A5E)

    // Warna yang ditulis langsung di kelas Tailwind web.
    val violet = Color(0xFF8B7CE8)
    val violetDeep = Color(0xFF5A49C2)
    val actionText = Color(0xFF4A3FA8)
    val planBg = Color(0xFFDDD7FB)
    val navBg = Color(0xFFF1EEFB)
    val okBg = Color(0xFFE3F3EA)
    val outBg = Color(0xFFFBE4E4)
    val authGreen = Color(0xFF2F9A7A)

    /** bg-gradient-to-b from-[#8b7ce8] to-action */
    val actionGradient = Brush.verticalGradient(listOf(violet, action))

    /** bg-gradient-to-br from-[#8b7ce8] to-[#5a49c2] */
    val logoGradient = Brush.linearGradient(listOf(violet, violetDeep))
}

private val SCALED = setOf(7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 20, 21, 22)

/** Ukuran teks Tailwind `text-[Npx]`: plugin font-scale web menambah 2px untuk ukuran tertentu. */
fun fs(px: Int): TextUnit = (if (px in SCALED) px + 2 else px).sp

@Composable
fun LavenderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Lv.action, onPrimary = Color.White, background = Lv.canvas, surface = Lv.surface,
            onSurface = Lv.ink, onBackground = Lv.ink, outline = Lv.line, error = Lv.out,
        ),
    ) {
        // Web tidak memberi jarak huruf; Material bawaan menambah 0,5sp.
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(Lv.action, Lv.accent),
            androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(letterSpacing = 0.sp),
            content = content,
        )
    }
}
