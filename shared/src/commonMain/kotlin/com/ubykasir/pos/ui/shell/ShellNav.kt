package com.ubykasir.pos.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
    /** Subhalaman Finance yang diminta lewat go("/app/finance/<nama>"); dibaca dan dikosongkan oleh FinanceHost. */
    var financePage by androidx.compose.runtime.mutableStateOf<String?>(null)

    fun go(path: String) {
        val sub = path.removePrefix("/app/finance/").takeIf { it != path }
        if (sub != null && "fin" in NATIVE_TABS && sub in com.ubykasir.pos.ui.finance.NATIVE_FINANCE_PAGES) {
            financePage = sub
            openTab("fin")
            return
        }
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
