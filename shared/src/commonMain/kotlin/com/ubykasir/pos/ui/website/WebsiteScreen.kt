package com.ubykasir.pos.ui.website

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosCard
import com.ubykasir.pos.ui.components.PosSwitch
import com.ubykasir.pos.ui.components.SectionCard
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.shell.LocalStoreSlug
import com.ubykasir.pos.ui.shell.ShellNav
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.shell.webUrl
import com.ubykasir.pos.ui.theme.Lv

@Composable
private fun Divided(items: Int, row: @Composable (Int) -> Unit) {
    repeat(items) { index ->
        row(index)
        if (index < items - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebsiteScreen(vm: WebsiteViewModel, nav: ShellNav) {
    val storeState by vm.store.state.collectAsState()
    val syncState by vm.syncs.state.collectAsState()
    val productsState by vm.products.state.collectAsState()
    val syncing by vm.syncing.collectAsState()
    val uri = LocalUriHandler.current
    val slug = LocalStoreSlug.current
    fun openOrder() = uri.openUri(webUrl(slug, "/order"))

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lg = maxWidth >= 1024.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth))) {
            val error = storeState.error ?: syncState.error ?: productsState.error
            val store = storeState.data
            when {
                storeState.isLoading || syncState.isLoading || productsState.isLoading -> LoadingState("Memuat website...")
                error != null -> ErrorState(description = error) { vm.store.refresh(); vm.syncs.refresh(); vm.products.refresh() }
                store == null -> EmptyState("Pengaturan toko tidak tersedia")
                else -> {
                    PageHeader("Website", "Kanal pemesanan, sinkronisasi katalog, dan produk publik.") {
                        PosButton("Buka website pemesanan", ::openOrder, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                    }
                    val left: @Composable ColumnScope.() -> Unit = {
                        SectionCard(title = "Kanal pemesanan") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PosSwitch(store.settings.qrEnabled, { vm.setSetting("qrEnabled", it) }, "QR meja")
                                PosSwitch(store.settings.webEnabled, { vm.setSetting("webEnabled", it) }, "Website pemesanan")
                                PosSwitch(store.settings.hoursEnabled, { vm.setSetting("hoursEnabled", it) }, "Batasi pesanan sesuai jam operasional")
                            }
                        }
                        SectionCard(title = "Pratinjau pelanggan") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PosButton("Buka website pemesanan", ::openOrder, variant = ButtonVariant.DARK, size = ButtonSize.SM)
                                PosButton("Pratinjau dari QR meja", { nav.go("/app/tables") }, size = ButtonSize.SM)
                            }
                            T("Pelanggan hanya melihat produk yang dipublikasikan, nama, harga, dan ketersediaan. HPP, margin, dan stok bahan tidak ditampilkan.", 10, Lv.muted, modifier = Modifier.padding(top = 8.dp), lineHeight = 1.6f)
                        }
                    }
                    val right: @Composable ColumnScope.() -> Unit = {
                        val syncs = syncState.data.orEmpty()
                        SectionCard(title = "Status sinkronisasi katalog") {
                            Divided(syncs.size) { index ->
                                val sync = syncs[index]
                                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        T(sync.channelLabel, 11, weight = FontWeight.Bold)
                                        T(if (sync.status == "OK") "Katalog tersinkron" else "Sinkronisasi gagal. Menu mungkin belum terbaru.", 10, Lv.muted)
                                    }
                                    Badge(sync.statusLabel, if (sync.status == "OK") BadgeTone.OK else BadgeTone.OUT)
                                    PosButton(if (sync.status == "OK") "Simulasikan gagal" else "Coba ulang", { vm.sync(sync) }, size = ButtonSize.SM, enabled = !syncing)
                                }
                            }
                        }
                        val web = vm.webProducts()
                        SectionCard(title = "Produk di website (${web.size} produk)", action = { PosButton("Kelola produk", { nav.go("/app/products") }, size = ButtonSize.SM) }) {
                            if (web.isEmpty()) EmptyState("Belum ada produk publik")
                            else Divided(web.size) { index ->
                                val product = web[index]
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    T(product.name, 11, modifier = Modifier.weight(1f))
                                    when (product.stockStatus) {
                                        "OUT" -> Badge("Habis", BadgeTone.OUT)
                                        "LOW" -> Badge("Menipis", BadgeTone.LOW)
                                        else -> Badge("Tersedia", BadgeTone.OK)
                                    }
                                }
                            }
                        }
                        PosCard(padding = 14.dp) {
                            T("Sinkronisasi katalog mensimulasikan status kanal. Produk yang tidak dipublikasikan tetap tersedia di kanal lain sesuai pengaturan masing-masing.", 10, Lv.muted, lineHeight = 1.6f)
                        }
                    }
                    if (lg) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = left)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = right)
                    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        left()
                        right()
                    }
                }
            }
        }
    }
}
