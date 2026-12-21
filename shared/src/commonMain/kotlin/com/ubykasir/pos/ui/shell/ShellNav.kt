package com.ubykasir.pos.ui.shell

import androidx.compose.ui.unit.dp
/** Navigasi antar tab shell; path web yang belum diport dibuka di peramban (keputusan pemilik no. 13). */
class ShellNav(
    val openTab: (String) -> Unit,
    val openWeb: (String) -> Unit,
    /** Kasir mode tambah pesanan (`/app/pos?tambah=NO`). */
    val addToOrder: (String) -> Unit,
    /** Pesanan dengan pesanan terpilih (`/app/orders?order=NO`). */
    val openOrder: (String) -> Unit,
) {
    fun go(path: String) {
        val tab = TAB_PATHS.entries.firstOrNull { it.value == path }?.key
        if (tab != null && tab in NATIVE_TABS) openTab(tab) else openWeb(path)
    }
}

/** Mode kasir staff-shell.tsx: peran Kasir di layar ponsel (header ringkas dan navigasi bawah). */
val LocalCashierMode = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Padding `<main>` staff-shell.tsx: kasir `px-4 pb-3 pt-2`, lainnya `p-3 sm:p-5 lg:p-6`. */
@androidx.compose.runtime.Composable
fun mainPadding(width: androidx.compose.ui.unit.Dp): androidx.compose.foundation.layout.PaddingValues {
    if (LocalCashierMode.current) return androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
    return androidx.compose.foundation.layout.PaddingValues(if (width >= 1024.dp) 24.dp else if (width >= 640.dp) 20.dp else 12.dp)
}
