package com.ubykasir.pos.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.StaffDto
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
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.shell.LocalStoreSlug
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.shell.webUrl
import com.ubykasir.pos.ui.theme.Lv

private val Rounded = RoundedCornerShape(8.dp)
private fun Modifier.lined() = clip(Rounded).border(1.dp, Lv.line, Rounded)

@Composable
private fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))

@Composable
fun BillingScreen(staff: StaffDto, vm: BillingViewModel) {
    val overviewState by vm.overview.state.collectAsState()
    val invoicesState by vm.invoices.state.collectAsState()
    val notificationsState by vm.notifications.state.collectAsState()
    val pending by vm.pending.collectAsState()
    val overview = overviewState.data
    val unread = notificationsState.data?.unreadCount ?: 0

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sm = maxWidth >= 640.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth)), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 896.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeader("Tagihan & Langganan", "Kelola pembayaran transfer dan pantau status langganan.", Modifier.padding(bottom = 0.dp), actions = if (unread > 0) {
                    { PosButton("Tandai $unread notifikasi dibaca", vm::markRead, variant = ButtonVariant.GHOST, size = ButtonSize.SM, enabled = !pending) }
                } else null)
                when {
                    overviewState.isLoading -> LoadingState()
                    overviewState.isError -> ErrorState("Gagal memuat tagihan", onRetry = vm.overview::refresh)
                    overview != null -> {
                        val subscription: @Composable ColumnScope.() -> Unit = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                T("Langganan", 11, Lv.muted, FontWeight.Bold, Modifier.weight(1f))
                                Badge(overview.status, when (overview.status) { "ACTIVE" -> BadgeTone.OK; "TRIAL" -> BadgeTone.LOW; else -> BadgeTone.OUT })
                            }
                            T(overview.planName, 20, weight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                            if (staff.role == "OWNER") PlanSwitch(vm)
                            T(overview.subscriptionEndsAt?.let { "Aktif hingga ${formatDateTime(it)}" } ?: "Belum ada tanggal aktif", 11, Lv.muted, modifier = Modifier.padding(top = 4.dp))
                            overview.graceEndsAt?.let { T("Masa tenggang hingga ${formatDateTime(it)}", 10, Lv.low, modifier = Modifier.padding(top = 4.dp)) }
                            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(Rounded).background(Lv.soft).padding(10.dp)) {
                                T("Total tagihan terbuka", 10, Lv.muted)
                                T(formatIDR(overview.openInvoiceTotal), 16, weight = FontWeight.Bold)
                                T("${overview.openInvoiceCount} tagihan", 10, Lv.muted)
                            }
                        }
                        val banks: @Composable ColumnScope.() -> Unit = {
                            T("Rekening tujuan transfer", 11, Lv.muted, FontWeight.Bold)
                            if (overview.bankAccounts.isEmpty()) T("Admin belum menambahkan rekening penerima.", 11, Lv.muted, modifier = Modifier.padding(top = 8.dp))
                            else Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                overview.bankAccounts.forEach { account ->
                                    Column(Modifier.fillMaxWidth().lined().padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            T(account.bankName, 12, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            androidx.compose.material3.Text(account.accountNumber, fontFamily = FontFamily.Monospace, fontSize = com.ubykasir.pos.ui.theme.fs(12), color = Lv.ink)
                                        }
                                        T("a.n. ${account.accountHolderName}", 10, Lv.muted)
                                    }
                                }
                            }
                            T("Transfer sesuai total tagihan (termasuk kode unik) lalu unggah bukti pada tagihan terkait.", 10, Lv.muted, modifier = Modifier.padding(top = 8.dp), lineHeight = 1.6f)
                        }
                        if (sm) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PosCard(Modifier.weight(1f), padding = 16.dp, content = subscription)
                            PosCard(Modifier.weight(1.2f), padding = 16.dp, content = banks)
                        } else {
                            PosCard(Modifier.fillMaxWidth(), padding = 16.dp, content = subscription)
                            PosCard(Modifier.fillMaxWidth(), padding = 16.dp, content = banks)
                        }
                        PosCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                            Row {
                                Column(Modifier.weight(1f)) {
                                    T("Tagihan langganan per bulan", 11, Lv.muted, FontWeight.Bold)
                                    T("Per usaha sesuai paket; selama masa trial Rp0.", 10, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    T("Total tagihan", 10, Lv.muted)
                                    T(formatIDR(overview.subscriptionBill.total), 16, weight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.padding(top = 12.dp)) {
                                overview.subscriptionBill.businesses.forEachIndexed { index, business ->
                                    if (index > 0) Line()
                                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                T(business.name, 12, weight = FontWeight.Bold)
                                                if (business.current) Badge("Saat ini", BadgeTone.MUTED)
                                            }
                                            T(business.planName + (business.trialEndsAt?.let { " · Trial hingga ${formatDateTime(it)}" } ?: ""), 10, Lv.muted)
                                        }
                                        T(formatIDR(business.amount), 12, weight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                val notifications = notificationsState.data?.items.orEmpty()
                if (notifications.isNotEmpty()) PosCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                    T("Notifikasi", 11, weight = FontWeight.Bold)
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        notifications.take(5).forEach { n ->
                            val unreadStyle = if (n.readAt == null) Modifier.clip(Rounded).background(Color(0xFFF4F8FC)).border(1.dp, Color(0xFFD8E4F0), Rounded) else Modifier.lined()
                            Column(Modifier.fillMaxWidth().then(unreadStyle).padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    T(n.title, 11, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    T(NOTIFICATION_TYPE_LABELS[n.type] ?: n.type, 9, Lv.muted)
                                }
                                T(n.message, 10, Lv.muted)
                                T(formatDateTime(n.createdAt), 9, Lv.faint)
                            }
                        }
                    }
                }
                PosCard(Modifier.fillMaxWidth()) {
                    T("Riwayat tagihan", 12, weight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                    Line()
                    val invoices = invoicesState.data.orEmpty()
                    when {
                        invoicesState.isLoading -> Box(Modifier.padding(16.dp)) { LoadingState() }
                        invoices.isEmpty() -> Box(Modifier.padding(16.dp)) { EmptyState("Belum ada tagihan", "Tagihan akan muncul di sini.") }
                        else -> invoices.forEachIndexed { index, invoice ->
                            if (index > 0) Line()
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        T(invoice.invoiceNo, 11, weight = FontWeight.Bold)
                                        Badge(INVOICE_STATUS_LABELS[invoice.status] ?: invoice.status, invoiceTone(invoice.status))
                                    }
                                    T("${invoice.planName} · jatuh tempo ${formatDateTime(invoice.dueAt)}", 10, Lv.muted)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    T(formatIDR(invoice.totalAmount), 12, weight = FontWeight.Bold)
                                    T("kode unik ${invoice.uniqueCode}", 9, Lv.muted)
                                }
                                PosButton("Lihat", { vm.openInvoice(invoice.id) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                            }
                        }
                    }
                }
            }
        }
    }
    InvoiceModal(vm)
}

@Composable
private fun PlanSwitch(vm: BillingViewModel) {
    val entitlements by vm.entitlements.state.collectAsState()
    val pending by vm.pending.collectAsState()
    val targets = planTargets(entitlements.data?.plan?.code)
    if (targets.isEmpty()) return
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().lined().padding(10.dp)) {
        targets.forEach { code ->
            val plan = SIGNUP_PLANS.first { it.code == code }
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("${plan.displayName} · ${formatIDR(plan.price)}/bulan per usaha", 11, Lv.muted, modifier = Modifier.weight(1f))
                PosButton("Ganti ke ${plan.displayName}", { vm.switchPlan(code) }, size = ButtonSize.SM, enabled = !pending)
            }
        }
        T("Berlaku segera tanpa prorata. Turun paket tidak menghapus data; modul di luar paket hanya disembunyikan.", 10, Lv.muted, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Info(label: String, value: String, modifier: Modifier) {
    Column(modifier.lined().padding(horizontal = 10.dp, vertical = 6.dp)) {
        T(label, 9, Lv.muted)
        T(value, 11, weight = FontWeight.Bold)
    }
}

@Composable
private fun InvoiceModal(vm: BillingViewModel) {
    val selected by vm.selected.collectAsState()
    if (selected == null) return
    val state by vm.invoice.state.collectAsState()
    val detail = state.data
    val uri = LocalUriHandler.current
    val store = LocalStoreSlug.current
    PosModal({ vm.openInvoice(null) }, detail?.let { "Tagihan ${it.invoiceNo}" } ?: "Detail tagihan", maxWidth = 672.dp) {
        when {
            state.isLoading -> LoadingState()
            detail == null -> ErrorState("Gagal memuat tagihan", onRetry = vm.invoice::refresh)
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    "Status" to (INVOICE_STATUS_LABELS[detail.status] ?: detail.status), "Paket" to detail.planName,
                    "Periode mulai" to formatDateTime(detail.periodStart), "Periode berakhir" to formatDateTime(detail.periodEnd),
                    "Jatuh tempo" to formatDateTime(detail.dueAt), "Kode unik" to detail.uniqueCode.toString(),
                ).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { (label, value) -> Info(label, value, Modifier.weight(1f)) } }
                }
                Column(Modifier.fillMaxWidth().clip(Rounded).background(Lv.soft).padding(12.dp)) {
                    Row { T("Harga paket", 11, Lv.muted, modifier = Modifier.weight(1f)); T(formatIDR(detail.baseAmount), 11) }
                    Row { T("Kode unik", 11, Lv.muted, modifier = Modifier.weight(1f)); T(formatIDR(detail.uniqueCode.toDouble()), 11) }
                    Box(Modifier.padding(top = 4.dp)) { Line() }
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        T("Total transfer", 11, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        T(formatIDR(detail.totalAmount), 14, weight = FontWeight.Bold)
                    }
                }
                detail.rejectionReason?.let {
                    Box(Modifier.fillMaxWidth().clip(Rounded).background(Color(0xFFFBF3F3)).border(1.dp, Color(0xFFF0D6D6), Rounded).padding(10.dp)) { T("Bukti ditolak: $it", 11, Lv.out) }
                }
                Column {
                    T("Bukti pembayaran", 11, weight = FontWeight.Bold)
                    if (detail.proofs.isEmpty()) T("Belum ada bukti diunggah.", 11, Lv.muted, modifier = Modifier.padding(top = 4.dp))
                    else Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        detail.proofs.forEach { proof ->
                            Row(Modifier.fillMaxWidth().lined().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                T(proof.originalName, 11, maxLines = 1, modifier = Modifier.weight(1f))
                                // shortcut: unduh/unggah berkas belum ada di aplikasi (butuh pemilih berkas Android/iOS); dibuka di halaman Tagihan web.
                                PosButton("Unduh", { uri.openUri(webUrl(store, "/app/billing")) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                            }
                        }
                    }
                    if (detail.status != "PAID" && detail.status != "CANCELLED") {
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PosButton("Unggah bukti", { uri.openUri(webUrl(store, "/app/billing")) }, size = ButtonSize.SM)
                            T("JPG/PNG/PDF, maks. 5 MB · dibuka di peramban", 9, Lv.muted)
                        }
                    }
                }
                if (detail.payments.isNotEmpty()) Column {
                    T("Pembayaran terverifikasi", 11, weight = FontWeight.Bold)
                    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        detail.payments.forEach { payment ->
                            Row(Modifier.fillMaxWidth().lined().padding(horizontal = 10.dp, vertical = 6.dp)) {
                                T(formatDateTime(payment.paidAt), 11, modifier = Modifier.weight(1f))
                                T(formatIDR(payment.amount), 11, weight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
