package com.ubykasir.pos.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDate
import com.ubykasir.pos.core.format.formatTime
import com.ubykasir.pos.core.format.trialDaysLeft
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.LineIcon
import com.ubykasir.pos.ui.components.LineIcons
import com.ubykasir.pos.ui.components.LogoMark
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.rememberAlertSound
import com.ubykasir.pos.ui.components.liftShadow
import com.ubykasir.pos.ui.components.softShadow
import com.ubykasir.pos.ui.home.HomeScreen
import com.ubykasir.pos.ui.home.HomeViewModel
import com.ubykasir.pos.ui.kds.KdsScreen
import com.ubykasir.pos.ui.kds.KdsViewModel
import com.ubykasir.pos.ui.koinViewModel
import com.ubykasir.pos.ui.orders.OrdersScreen
import com.ubykasir.pos.ui.orders.OrdersViewModel
import com.ubykasir.pos.ui.pos.PosScreen
import com.ubykasir.pos.ui.pos.PosViewModel
import com.ubykasir.pos.ui.theme.Lv

/** staff-shell.tsx: header, navigasi tab, pita status langganan, isi halaman. */
@Composable
fun ShellScreen(slug: String, staff: StaffDto, onLogout: () -> Unit, onSwitchTenant: () -> Unit) {
    val vm = koinViewModel<ShellViewModel>("shell", staff)
    val storeState by vm.store.state.collectAsState()
    val entitlementsState by vm.entitlements.state.collectAsState()
    val linked by vm.linkedAccount.state.collectAsState()
    val switching by vm.switching.collectAsState()
    val switchError by vm.switchError.collectAsState()
    val store = storeState.data
    val entitlements = entitlementsState.data
    val brandName = store?.name ?: "Kopi Sore"
    val tabs = vm.tabs(entitlements?.features)
    val uri = LocalUriHandler.current

    val home = Domain.STAFF_ROLE_HOME[staff.role] ?: "home"
    var tab by rememberSaveable(staff.id) { mutableStateOf(home) }
    var addTo by remember { mutableStateOf<String?>(null) }
    var openOrderNo by remember { mutableStateOf<String?>(null) }
    val current = if (tab in tabs || tabs.isEmpty()) tab else tabs.first { it in NATIVE_TABS }
    val nav = remember(slug) {
        ShellNav(
            openTab = { next ->
                addTo = null
                tab = next
            },
            openWeb = { path -> uri.openUri(webUrl(slug, path)) },
            addToOrder = { orderNo ->
                addTo = orderNo
                tab = "pos"
            },
            openOrder = { orderNo ->
                addTo = null
                openOrderNo = orderNo
                tab = "orders"
            },
        )
    }
    fun select(next: String) = if (next in NATIVE_TABS) nav.openTab(next) else nav.openWeb(TAB_PATHS.getValue(next))

    BoxWithConstraints(Modifier.fillMaxSize().background(Lv.surface)) {
        val isPhone = maxWidth < 768.dp
        val sm = maxWidth >= 640.dp
        val cashier = staff.role == "CASHIER" && isPhone
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val switchButton: @Composable () -> Unit = {
                if (linked.data == true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderButton(if (sm) (if (switching) "Membuka…" else "Ganti Usaha") else null, LineIcons.switchTenant, "Ganti Usaha", !switching) { vm.switchTenant(onSwitchTenant) }
                        if (switchError.isNotEmpty()) T(switchError, 10, Lv.out)
                    }
                }
            }
            if (cashier) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LogoMark(brandName, store?.logoUrl, 44.dp, RoundedCornerShape(12.dp), 13, Lv.logoGradient)
                    Column(Modifier.weight(1f)) {
                        T(brandName, 17, weight = FontWeight.Bold, maxLines = 1, lineHeight = 1.25f)
                        T("${staff.name} · ${Domain.STAFF_ROLE_LABELS[staff.role]}", 12, Lv.muted, maxLines = 1)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        entitlements?.let { T(it.plan.name, 11, Lv.actionText, FontWeight.Bold, Modifier.clip(CircleShape).background(Lv.planBg).padding(horizontal = 12.dp, vertical = 4.dp)) }
                        val open = store?.operatingStatus?.isOpen == true
                        T(if (store == null) "..." else if (open) "Buka" else "Tutup", 11, if (open) Lv.ok else Lv.out, FontWeight.Bold,
                            Modifier.clip(CircleShape).background(if (open) Lv.okBg else Lv.outBg).padding(horizontal = 12.dp, vertical = 4.dp))
                        switchButton()
                        Box(
                            Modifier.size(36.dp).softShadow(CircleShape).clip(CircleShape).background(Lv.surface).border(1.dp, Lv.line, CircleShape)
                                .clickable(role = Role.Button, onClick = { vm.logout(onLogout) }).semantics { contentDescription = "Keluar" },
                            contentAlignment = Alignment.Center,
                        ) { LineIcon(LineIcons.logout, Lv.actionText, 18.dp) }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(start = if (sm) 24.dp else 16.dp, end = if (sm) 24.dp else 16.dp, top = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(1f).clickable { nav.openTab("home") }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        LogoMark(brandName, store?.logoUrl, 44.dp, RoundedCornerShape(12.dp), 14, Lv.logoGradient)
                        Column {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                T(brandName, 19, weight = FontWeight.Bold, maxLines = 1, lineHeight = 1.25f)
                                if (sm) {
                                    val open = store?.operatingStatus?.isOpen == true
                                    T(
                                        if (store == null) "..." else if (open) "Buka · Tutup ${store.operatingStatus.todayCloseTime ?: ""}" else "Tutup", 11,
                                        if (open) Lv.ok else Lv.out, FontWeight.SemiBold,
                                        Modifier.clip(CircleShape).background(if (open) Lv.okBg else Lv.outBg).padding(horizontal = 10.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            val label = Domain.STAFF_ROLE_LABELS[staff.role]
                            T((if (staff.name == label) staff.name else "${staff.name} · $label") + " · Mode Kasir Aktif", 12, Lv.muted, maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (sm && entitlements != null) {
                            val trial = if (entitlements.status == "TRIAL") (entitlements.endsAt?.let { " · Trial ${trialDaysLeft(it)} hari" } ?: " · Trial") else ""
                            T(entitlements.plan.name + trial, 11, Lv.actionText, FontWeight.SemiBold, Modifier.clip(CircleShape).background(Lv.planBg).padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                        switchButton()
                        HeaderButton(if (sm) "Keluar" else null, LineIcons.logout, "Keluar", true) { vm.logout(onLogout) }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(start = if (sm) 20.dp else 12.dp, end = if (sm) 20.dp else 12.dp, bottom = 12.dp)) {
                    Row(Modifier.clip(CircleShape).background(Lv.navBg).horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        tabs.forEach { item ->
                            val active = item == current
                            Box(
                                Modifier.then(if (active) Modifier.liftShadow(CircleShape) else Modifier).clip(CircleShape)
                                    .background(if (active) Lv.actionGradient else SolidColor(Color.Transparent))
                                    .clickable(role = Role.Tab) { select(item) }.padding(horizontal = 14.dp, vertical = 6.dp),
                            ) { T(Domain.STAFF_TAB_LABELS[item].orEmpty(), 14, if (active) Color.White else Lv.ink, if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1) }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            }
            if (entitlements != null && entitlements.status != "ACTIVE" && !(entitlements.status == "TRIAL" && sm)) {
                val (bg, fg, border) = when (entitlements.status) {
                    "SUSPENDED" -> Triple(Color(0xFFFBF3F3), Lv.out, Color(0xFFF0D6D6))
                    "OVERDUE" -> Triple(Color(0xFFFDF8ED), Lv.low, Color(0xFFECD9B6))
                    else -> Triple(Lv.soft, Lv.muted, Lv.line)
                }
                val text = when (entitlements.status) {
                    "SUSPENDED" -> "Langganan ditangguhkan. Mode baca saja; transaksi baru ditolak. Hubungi Pemilik untuk pembayaran."
                    "OVERDUE" -> "Langganan jatuh tempo. Masa tenggang masih mengizinkan transaksi hingga ${entitlements.graceEndsAt ?: "-"}."
                    "TRIAL" -> "Masa trial · " + (entitlements.endsAt?.let { "sisa ${trialDaysLeft(it)} hari (berakhir ${formatDate(it)})" } ?: "tanpa tanggal akhir") + ". Paket ${entitlements.plan.name}."
                    else -> ""
                }
                Column(Modifier.fillMaxWidth().background(bg)) {
                    T(text, 10, fg, modifier = Modifier.padding(horizontal = if (sm) 20.dp else 16.dp, vertical = 8.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(border))
                }
            }
            vm.offline?.let { OfflineBanner(it, sm) }
            val watch = vm.watchesServiceCalls(entitlements?.features)
            // Tunggu entitlements termuat: sebelum itu fitur QR belum diketahui.
            if (entitlements != null) LaunchedEffect(watch) { vm.syncPush(watch) }
            if (watch) ServiceCallBanner(vm, sm)
            Box(Modifier.weight(1f).fillMaxWidth().background(Lv.canvas)) {
              androidx.compose.runtime.CompositionLocalProvider(LocalCashierMode provides cashier) {
                when (current) {
                    "home" -> HomeScreen(staff, koinViewModel<HomeViewModel>("home", staff), nav)
                    "pos" -> PosScreen(staff, koinViewModel<PosViewModel>("pos-${addTo.orEmpty()}", addTo), nav, addTo)
                    "orders" -> OrdersScreen(staff, koinViewModel<OrdersViewModel>("orders"), nav, openOrderNo) { openOrderNo = null }
                    "kds" -> KdsScreen(koinViewModel<KdsViewModel>("kds"), nav)
                    "inv" -> com.ubykasir.pos.ui.inventory.InventoryScreen(koinViewModel<com.ubykasir.pos.ui.inventory.InventoryViewModel>("inv"))
                    "prod" -> com.ubykasir.pos.ui.products.ProductsScreen(staff, koinViewModel<com.ubykasir.pos.ui.products.ProductsViewModel>("prod"))
                    "tables" -> com.ubykasir.pos.ui.tables.TablesScreen(koinViewModel<com.ubykasir.pos.ui.tables.TablesViewModel>("tables"), nav)
                    "web" -> com.ubykasir.pos.ui.website.WebsiteScreen(koinViewModel<com.ubykasir.pos.ui.website.WebsiteViewModel>("web"), nav)
                    "bill" -> com.ubykasir.pos.ui.billing.BillingScreen(staff, koinViewModel<com.ubykasir.pos.ui.billing.BillingViewModel>("bill"))
                    "set" -> com.ubykasir.pos.ui.settings.SettingsScreen(koinViewModel<com.ubykasir.pos.ui.settings.SettingsViewModel>("set", staff))
                    "fin" -> com.ubykasir.pos.ui.finance.FinanceHost(staff, nav)
                    "rep" -> com.ubykasir.pos.ui.reports.ReportsScreen(staff, koinViewModel<com.ubykasir.pos.ui.reports.ReportsViewModel>("rep", staff), nav)
                }
              }
            }
            // Di web, menu bawah tetap di dasar layar dan tertutup keyboard; di sini disembunyikan selama keyboard tampil.
            val imeVisible = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
            if (cashier && !imeVisible) {
                Column(Modifier.background(Lv.surface).navigationBarsPadding()) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
                    Row(Modifier.fillMaxWidth()) {
                        tabs.forEach { item ->
                            val active = item == current
                            Column(
                                Modifier.weight(1f).background(if (active) Lv.actionGradient else SolidColor(Color.Transparent)).clickable(role = Role.Tab) { select(item) }.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LineIcon(LineIcons.tab(item), if (active) Color.White else Lv.ink, 24.dp)
                                T(Domain.STAFF_TAB_LABELS[item].orEmpty(), 11, if (active) Color.White else Lv.ink, if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun HeaderButton(text: String?, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.softShadow(CircleShape).clip(CircleShape).background(Lv.surface).border(1.dp, Lv.line, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon, Lv.actionText.copy(alpha = if (enabled) 1f else 0.6f))
        text?.let { T(it, 13, Lv.actionText, FontWeight.SemiBold, maxLines = 1) }
    }
}

/** Panggil pelayan / minta bill dari QR meja: bunyi sekali per panggilan baru, banner tampil di semua halaman. */
@Composable
private fun ServiceCallBanner(vm: ShellViewModel, sm: Boolean) {
    val state by vm.serviceCalls.state.collectAsState()
    val calls = state.data.orEmpty()
    val sound = rememberAlertSound()
    LaunchedEffect(calls) { if (vm.takeNewCalls(calls)) sound() }
    if (calls.isEmpty()) return
    Column(Modifier.fillMaxWidth().background(Lv.outBg)) {
        calls.take(3).forEach { call ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (sm) 20.dp else 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    T("${call.tableName} · ${call.typeLabel}", 13, Lv.out, FontWeight.Bold, maxLines = 1)
                    T("Sejak ${formatTime(call.createdAt)}", 11, Lv.muted, maxLines = 1)
                }
                PosButton("Selesai dilayani", { vm.serveCall(call.id) }, size = ButtonSize.SM, variant = ButtonVariant.DANGER)
            }
        }
        if (calls.size > 3) T("+${calls.size - 3} permintaan lain di Meja & QR", 11, Lv.muted, modifier = Modifier.padding(start = if (sm) 20.dp else 16.dp, bottom = 6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
    }
}

/** Status mode offline Kasir: offline/menyinkronkan, jumlah antrean, dan pesanan yang ditolak server. */
@Composable
private fun OfflineBanner(store: com.ubykasir.pos.data.OfflineStore, sm: Boolean) {
    val offline by store.offline.collectAsState()
    val pending by store.pending.collectAsState()
    val failed = pending.filter { it.error != null }
    val waiting = pending.size - failed.size
    var open by remember { mutableStateOf(false) }
    if (!offline && pending.isEmpty()) return
    val text = buildList {
        add(if (offline) "Offline · memakai data terakhir" else "Online · menyinkronkan")
        if (waiting > 0) add("$waiting pesanan menunggu sinkron")
        if (failed.isNotEmpty()) add("${failed.size} gagal")
    }.joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().background(if (offline) Lv.soft else Lv.okBg).padding(horizontal = if (sm) 20.dp else 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        T(text, 12, if (failed.isNotEmpty()) Lv.out else Lv.muted, FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 2)
        if (failed.isNotEmpty()) PosButton("Lihat", { open = true }, size = ButtonSize.SM, variant = ButtonVariant.SOFT)
    }
    if (open) com.ubykasir.pos.ui.components.PosModal({ open = false }, "Pesanan gagal sinkron", "Server menolak pesanan offline ini. Periksa alasannya, lalu coba lagi atau hapus.") {
        if (failed.isEmpty()) T("Tidak ada pesanan gagal.", 13, Lv.muted)
        failed.forEach { order ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("${order.tempNo} · ${com.ubykasir.pos.core.money.formatIDR(order.total)} · ${formatTime(order.createdAt)}", 13, Lv.ink, FontWeight.Bold)
                T(order.error.orEmpty(), 12, Lv.out)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosButton("Coba lagi", { store.retry(order.tempNo) }, size = ButtonSize.SM, variant = ButtonVariant.SOFT)
                    PosButton("Hapus", { store.discard(order.tempNo) }, size = ButtonSize.SM, variant = ButtonVariant.DANGER)
                }
            }
        }
    }
}
