package com.ubykasir.pos.ui.shell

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
