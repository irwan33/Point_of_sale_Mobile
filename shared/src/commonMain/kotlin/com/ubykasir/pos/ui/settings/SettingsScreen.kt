package com.ubykasir.pos.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.core.format.initials
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.data.StoreDto
import com.ubykasir.pos.print.KitchenPrinterSettings
import com.ubykasir.pos.print.PrinterRow
import com.ubykasir.pos.print.rememberPrintService
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.DataTable
import com.ubykasir.pos.ui.components.EmptyState
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.ModalActions
import com.ubykasir.pos.ui.components.NumberInput
import com.ubykasir.pos.ui.components.PageHeader
import com.ubykasir.pos.ui.components.PillTabs
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.PosSwitch
import com.ubykasir.pos.ui.components.SelectField
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.TabItem
import com.ubykasir.pos.ui.components.TextInput
import com.ubykasir.pos.ui.components.DateInput
import com.ubykasir.pos.ui.components.TimeInput
import com.ubykasir.pos.ui.components.todayLocal
import com.ubykasir.pos.ui.components.TwoColumns
import com.ubykasir.pos.ui.shell.LocalStoreSlug
import com.ubykasir.pos.ui.shell.mainPadding
import com.ubykasir.pos.ui.shell.webUrl
import com.ubykasir.pos.ui.theme.Lv

private val TABS = listOf(
    TabItem("profil", "Profil toko"), TabItem("jam", "Jam operasional"), TabItem("pesanan", "Pesanan dan QR"), TabItem("bayar", "Pembayaran dan pajak"),
    TabItem("struk", "Struk"), TabItem("staf", "Staf dan peran"), TabItem("data", "Data dan sistem"), TabItem("akun", "Akun saya"),
)
private val Box12 = RoundedCornerShape(12.dp)

/** `rounded-xl border border-line p-3.5` dengan judul h3 12 tebal. */
@Composable
private fun Panel(title: String? = null, modifier: Modifier = Modifier, background: Color = Color.Transparent, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(Box12).background(background).border(1.dp, Lv.line, Box12).padding(14.dp)) {
        title?.let { T(it, 12, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp)) }
        content()
    }
}

/** `grid gap-3 lg:grid-cols-2`. */
@Composable
private fun Columns(lg: Boolean, left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    if (lg) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = left)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = right)
    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { left(); right() }
}

@Composable
private fun Divided(count: Int, row: @Composable (Int) -> Unit) = repeat(count) {
    row(it)
    if (it < count - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
}

@Composable
private fun Logo(store: StoreDto, name: String, size: Int, text: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Lv.actionGradient), contentAlignment = Alignment.Center) {
        if (store.logoUrl != null) AsyncImage(store.logoUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else T(initials(name), text, Color.White, FontWeight.Bold)
    }
}

/** Unggah berkas (logo, CSV), ekspor JSON, dan akun email/password belum native: dibuka di Pengaturan web. */
@Composable
private fun WebButton(text: String) {
    val uri = LocalUriHandler.current
    val store = LocalStoreSlug.current
    PosButton(text, { uri.openUri(webUrl(store, "/app/settings")) }, size = ButtonSize.SM)
}

@Composable
fun SettingsScreen(vm: SettingsViewModel) {
    val storeState by vm.store.state.collectAsState()
    val state by vm.state.collectAsState()
    vm.entitlements.state.collectAsState().value
    val store = storeState.data
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lg = maxWidth >= 1024.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(mainPadding(maxWidth))) {
            when {
                storeState.isLoading -> LoadingState("Memuat pengaturan...")
                storeState.isError -> ErrorState(description = storeState.error, onRetry = vm.store::refresh)
                store == null -> EmptyState("Pengaturan toko tidak tersedia")
                else -> {
                    PageHeader("Pengaturan", "Profil toko, jam operasional, pesanan, pembayaran, struk, staf, dan data.")
                    PillTabs(TABS, state.tab, vm::setTab, Modifier.padding(bottom = 12.dp))
                    when (state.tab) {
                        "profil" -> ProfileTab(vm, state, store, lg)
                        "jam" -> HoursTab(vm, state, store, lg)
                        "pesanan" -> OrdersTab(vm, state, lg)
                        "bayar" -> PaymentTab(vm, state, lg)
                        "struk" -> ReceiptTab(vm, state, store, lg)
                        "staf" -> StaffTab(vm, state, lg)
                        "data" -> DataTab(vm, lg)
                        "akun" -> AccountTab()
                    }
                }
            }
        }
    }
    state.pinStaff?.let { member ->
        PosModal({ vm.openPin(null) }, "Ubah PIN ${member.name}", maxWidth = 384.dp, footer = { ModalActions({ vm.openPin(null) }, vm::savePin, enabled = vm.canSavePin()) }) {
            Field("PIN baru (4 digit)") { NumberInput(state.newPin, { vm.setNewPin(it.take(4)) }) }
        }
    }
}

@Composable
private fun ProfileTab(vm: SettingsViewModel, state: SettingsState, store: StoreDto, lg: Boolean) {
    val p = state.profile
    Columns(lg, {
        Panel {
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Logo(store, p.name.ifEmpty { store.name }, 48, 15)
                Column(Modifier.weight(1f)) {
                    T("Logo", 12, weight = FontWeight.Bold)
                    T("PNG atau JPG, maksimal 1 MB", 10, Lv.muted)
                }
                WebButton("Unggah")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Nama toko") { TextInput(p.name, { vm.setProfile(p.copy(name = it.take(40))) }) }
                Field("Deskripsi singkat") { TextInput(p.tagline, { vm.setProfile(p.copy(tagline = it.take(80))) }) }
                Field("Alamat") { TextInput(p.address, { vm.setProfile(p.copy(address = it)) }) }
                TwoColumns(
                    { Field("Kota") { TextInput(p.city, { vm.setProfile(p.copy(city = it)) }) } },
                    { Field("Zona waktu") { SelectField(p.timezone, { vm.setProfile(p.copy(timezone = it)) }, listOf("WIB", "WITA", "WIT").map { it to it }) } },
                )
                TwoColumns(
                    { Field("Telepon") { TextInput(p.phone, { vm.setProfile(p.copy(phone = it)) }) } },
                    { Field("Email") { TextInput(p.email, { vm.setProfile(p.copy(email = it)) }) } },
                )
                Field("Alamat tautan QR", hint = "Contoh: kopisore.id/m/...") { TextInput(p.slug, { vm.setProfile(p.copy(slug = it.take(30))) }) }
            }
            PosButton("Simpan profil", vm::saveProfile, Modifier.padding(top = 8.dp), variant = ButtonVariant.DARK, size = ButtonSize.SM, enabled = !state.pending)
        }
    }, {
        Panel("Pratinjau") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).border(1.dp, Lv.line, RoundedCornerShape(8.dp)).padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Logo(store, p.name.ifEmpty { store.name }, 40, 12)
                    Column {
                        T(p.name.ifEmpty { store.name }, 12, weight = FontWeight.Bold)
                        T(p.tagline, 10, Lv.muted)
                    }
                }
                T("${p.address}, ${p.city} · ${p.phone}\n${p.email} · ${p.timezone}", 10, Lv.muted, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Panel("Status hari ini") {
            val open = store.operatingStatus.isOpen
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(if (open) "Toko buka" else "Toko tutup", 11, modifier = Modifier.weight(1f))
                Badge(if (open) "Tutup ${store.operatingStatus.todayCloseTime.orEmpty()}" else "Buka ${store.operatingStatus.nextOpeningText ?: "segera"}", if (open) BadgeTone.OK else BadgeTone.OUT)
            }
        }
    })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HoursTab(vm: SettingsViewModel, state: SettingsState, store: StoreDto, lg: Boolean) {
    Columns(lg, {
        Panel("Jam operasional") {
            DataTable(listOf("Hari" to false, "Buka" to false, "Mulai" to false, "Selesai" to false), listOf(1f, 0.8f, 1.2f, 1.2f), state.hours.size) { row, column ->
                val hour = state.hours[row]
                when (column) {
                    0 -> T(DAY_LABELS[row], 11, weight = FontWeight.Bold)
                    1 -> PosSwitch(hour.isOpen, { vm.setHour(row, hour.copy(isOpen = it)) }, ariaLabel = "Buka ${DAY_LABELS[row]}")
                    2 -> TimeInput(hour.openTime, { vm.setHour(row, hour.copy(openTime = it)) }, enabled = hour.isOpen, placeholder = "08:00")
                    else -> TimeInput(hour.closeTime, { vm.setHour(row, hour.copy(closeTime = it)) }, enabled = hour.isOpen, placeholder = "22:00")
                }
            }
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PosButton("Simpan jam", vm::saveHours, variant = ButtonVariant.DARK, size = ButtonSize.SM, enabled = !state.pending)
                PosButton("Salin jam Senin", vm::copyMonday, size = ButtonSize.SM)
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(Lv.line))
            Box(Modifier.padding(top = 12.dp)) { PosSwitch(state.settings.hoursEnabled, { vm.toggleSetting("hoursEnabled", it) }, "Batasi pesanan pelanggan sesuai jam") }
        }
    }, {
        Panel("Hari libur khusus") {
            TwoColumns(
                { Field("Tanggal") { DateInput(state.holidayDate, { vm.setHoliday(it.take(10), state.holidayNote) }) } },
                { Field("Keterangan") { TextInput(state.holidayNote, { vm.setHoliday(state.holidayDate, it) }, "Libur nasional") } },
            )
            PosButton("Tambah hari libur", vm::addHoliday, Modifier.padding(top = 8.dp), variant = ButtonVariant.DARK, size = ButtonSize.SM, enabled = !state.pending && state.holidayDate.isNotEmpty())
            Column(Modifier.padding(top = 12.dp)) {
                if (store.holidays.isEmpty()) EmptyState("Belum ada hari libur khusus")
                else Divided(store.holidays.size) { index ->
                    val holiday = store.holidays[index]
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(holiday.date, 11, weight = FontWeight.Bold)
                            T(holiday.note.ifEmpty { "Tutup" }, 10, Lv.muted)
                        }
                        PosButton("Hapus", { vm.deleteHoliday(holiday.id) }, variant = ButtonVariant.DANGER, size = ButtonSize.SM, enabled = !state.pending)
                    }
                }
            }
        }
    })
}

@Composable
private fun OrdersTab(vm: SettingsViewModel, state: SettingsState, lg: Boolean) {
    val s = state.settings
    // Angka disimpan saat kolom kehilangan fokus (onBlur di web).
    @Composable
    fun BlurNumber(label: String, value: String, key: String, set: (String) -> SettingsDraft) = Field(label) {
        Box(Modifier.onFocusLost { vm.saveSettings(key) }) { NumberInput(value, { vm.setSettings(set(it)) }) }
    }
    Columns(lg, {
        Panel("Kanal pemesanan") {
            PosSwitch(s.qrEnabled, { vm.toggleSetting("qrEnabled", it) }, "QR meja")
            Box(Modifier.padding(top = 8.dp)) { PosSwitch(s.webEnabled, { vm.toggleSetting("webEnabled", it) }, "Website pemesanan") }
        }
        Panel("Konfirmasi dan reservasi stok") {
            PosSwitch(s.autoConfirmQr, { vm.toggleSetting("autoConfirmQr", it) }, "Konfirmasi otomatis pesanan QR dan online")
            Box(Modifier.padding(top = 12.dp)) {
                TwoColumns(
                    { BlurNumber("Maks. pesanan menunggu per meja", s.maxPendingPerTable, "maxPendingPerTable") { s.copy(maxPendingPerTable = it) } },
                    { BlurNumber("Batas bayar online (menit)", s.reservationMinutes, "reservationMinutes") { s.copy(reservationMinutes = it) } },
                    alignBottom = true,
                )
            }
            Field("Pembayaran pelanggan", modifier = Modifier.padding(top = 8.dp)) { SelectField(s.qrPaymentMode, vm::setQrPaymentMode, QR_PAYMENT_MODES) }
        }
    }, {
        Panel("Pengalaman pelanggan") {
            PosSwitch(s.showEta, { vm.toggleSetting("showEta", it) }, "Tampilkan perkiraan waktu siap")
            Box(Modifier.padding(top = 8.dp)) { BlurNumber("Tambahan waktu per antrean (menit)", s.etaStepMinutes, "etaStepMinutes") { s.copy(etaStepMinutes = it) } }
        }
        Panel("Notifikasi staf") { PosSwitch(s.soundOnNewOrder, { vm.toggleSetting("soundOnNewOrder", it) }, "Bunyi saat pesanan baru masuk") }
        Panel(background = Lv.soft) {
            T("Stok dicadangkan saat pesanan dibuat dan dikonsumsi satu kali saat pesanan dikonfirmasi. Reservasi dilepas bila pesanan ditolak, dibatalkan, atau batas bayar habis.", 10, Lv.muted, lineHeight = 1.6f)
        }
    })
}

@Composable
private fun PaymentTab(vm: SettingsViewModel, state: SettingsState, lg: Boolean) {
    val s = state.settings
    Columns(lg, {
        Panel("Pajak dan biaya") {
            TwoColumns(
                { Field("Nama pajak") { SelectField(s.taxName, { vm.setSettings(s.copy(taxName = it)) }, TAX_NAMES.map { it to it }) } },
                { Field("Tarif pajak (%)") { NumberInput(s.taxRate, { vm.setSettings(s.copy(taxRate = it)) }) } },
            )
            Box(Modifier.padding(top = 8.dp)) {
                TwoColumns(
                    { Field("Biaya layanan (%)") { NumberInput(s.serviceRate, { vm.setSettings(s.copy(serviceRate = it)) }) } },
                    { Field("Pembulatan total") { SelectField(s.rounding.toString(), { vm.setSettings(s.copy(rounding = it.toInt())) }, ROUNDING_OPTIONS.map { (v, l) -> v.toString() to l }) } },
                )
            }
            T("Urutan: subtotal, diskon, layanan, pajak (dari subtotal ditambah layanan), lalu pembulatan.", 10, Lv.muted, modifier = Modifier.padding(top = 8.dp))
            PosButton("Simpan pajak dan biaya", { vm.saveSettings("taxName", "taxRate", "serviceRate", "rounding") }, Modifier.padding(top = 8.dp), variant = ButtonVariant.DARK, size = ButtonSize.SM)
        }
    }, {
        Panel("Metode pembayaran kasir") {
            Divided(PAYMENT_METHODS.size) { index ->
                val method = PAYMENT_METHODS[index]
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(if (method == "UNPAID") "Belum dibayar (bayar nanti)" else Domain.PAYMENT_METHOD_LABELS[method].orEmpty(), 11, modifier = Modifier.weight(1f))
                    PosSwitch(s.paymentMethods[method] == true, { vm.setPaymentMethod(method, it) }, ariaLabel = "Metode ${Domain.PAYMENT_METHOD_LABELS[method]}", enabled = method != "CASH")
                }
            }
            T("Tunai selalu aktif. Metode lain dapat dinonaktifkan.", 10, Lv.muted, modifier = Modifier.padding(top = 8.dp))
        }
        QrisPanel(vm, state)
    })
}

@Composable
private fun QrisPanel(vm: SettingsViewModel, state: SettingsState) {
    val image = vm.qris.state.collectAsState().value.data
    val pick = com.ubykasir.pos.ui.components.rememberImagePicker(vm::uploadQris)
    Panel("Foto QRIS") {
        T("Tampil di layar pembayaran saat kasir memilih QRIS. Kasir tetap memastikan uang masuk sebelum konfirmasi.", 10, Lv.muted, modifier = Modifier.padding(bottom = 8.dp))
        if (image != null) coil3.compose.AsyncImage(
            image, "Foto QRIS toko", Modifier.fillMaxWidth().heightIn(max = 220.dp).padding(bottom = 8.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PosButton(if (image == null) "Pilih foto" else "Ganti foto", pick, size = ButtonSize.SM, variant = ButtonVariant.SOFT, enabled = !state.pending)
            if (image != null) PosButton("Hapus", vm::deleteQris, variant = ButtonVariant.DANGER, size = ButtonSize.SM, enabled = !state.pending)
        }
    }
}

@Composable
private fun ReceiptTab(vm: SettingsViewModel, state: SettingsState, store: StoreDto, lg: Boolean) {
    val r = state.receipt
    Columns(lg, {
        Panel("Isi struk") {
            Row(
                Modifier.padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Lv.soft).border(1.dp, Lv.line, RoundedCornerShape(8.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Logo(store, state.receiptName.ifEmpty { store.name }, 56, 14)
                Column(Modifier.weight(1f)) {
                    T("Logo struk", 11, weight = FontWeight.Bold)
                    T("Tampil di atas nama toko.", 10, Lv.muted)
                }
                WebButton("Unggah")
                if (store.logoUrl != null) PosButton("Hapus", vm::deleteLogo, variant = ButtonVariant.DANGER, size = ButtonSize.SM, enabled = !state.pending)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Nama toko di struk") { TextInput(state.receiptName, { vm.setReceiptStore(it.take(40), state.receiptAddress) }) }
                Field("Alamat di struk", hint = "Nama dan alamat ini juga dipakai pada profil toko.") { TextInput(state.receiptAddress, { vm.setReceiptStore(state.receiptName, it) }) }
                Field("Teks tambahan di atas") { TextInput(r.header, { vm.setReceipt(r.copy(header = it)) }, "Contoh: Wi-Fi: kopisore123") }
                Field("Pesan di bawah") { TextInput(r.footer, { vm.setReceipt(r.copy(footer = it)) }) }
                PosSwitch(r.showLogo, { vm.setReceipt(r.copy(showLogo = it)) }, "Tampilkan logo")
                PosSwitch(r.showAddress, { vm.setReceipt(r.copy(showAddress = it)) }, "Tampilkan alamat")
                PosSwitch(r.showPhone, { vm.setReceipt(r.copy(showPhone = it)) }, "Tampilkan telepon")
                Field("Lebar kertas") { SelectField(r.paperWidth, { vm.setReceipt(r.copy(paperWidth = it)) }, listOf("58" to "58 mm", "80" to "80 mm")) }
            }
            PosButton("Simpan struk", vm::saveReceipt, Modifier.padding(top = 8.dp), variant = ButtonVariant.DARK, size = ButtonSize.SM, enabled = !state.pending)
        }
    }, {
        Panel("Pratinjau struk") {
            Column(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 300.dp).fillMaxWidth().border(1.dp, Color(0xFFBBBBBB), RoundedCornerShape(4.dp)).background(Color.White).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (r.showLogo && store.logoUrl != null) AsyncImage(store.logoUrl, null, Modifier.padding(bottom = 4.dp).size(32.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                T(state.receiptName.ifEmpty { store.name }, 11, weight = FontWeight.Bold)
                if (r.showAddress) { T(state.receiptAddress, 10, align = TextAlign.Center); T(state.profile.city, 10) }
                if (r.showPhone) T(state.profile.phone, 10)
                if (r.header.isNotEmpty()) T(r.header, 10, align = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(Color(0xFFBBBBBB)))
                Row(Modifier.fillMaxWidth()) { T("Contoh item", 10, modifier = Modifier.weight(1f)); T(formatIDR(28_000.0), 10) }
                Row(Modifier.fillMaxWidth()) { T("Total", 10, modifier = Modifier.weight(1f)); T(formatIDR(28_000.0), 10) }
                Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(Color(0xFFBBBBBB)))
                T(r.footer.ifEmpty { "Terima kasih" }, 10, align = TextAlign.Center)
            }
        }
        // Pengganti BluetoothPrinterCard web: printer Bluetooth aplikasi (PrintService).
        val printService = rememberPrintService()
        Panel("Printer struk (kasir)") { PrinterRow(printService) }
        val categories by vm.categories.state.collectAsState()
        Panel("Printer dapur") { KitchenPrinterSettings(printService, categories.data.orEmpty()) }
    })
}

@Composable
private fun StaffTab(vm: SettingsViewModel, state: SettingsState, lg: Boolean) {
    val staffState = if (vm.canManageStaff) vm.staffList.state.collectAsState().value else null
    Columns(lg, {
        Panel("Staf") {
            when {
                staffState == null -> EmptyState("Hanya Owner", "Hanya Owner yang dapat mengelola staf.")
                staffState.isLoading -> LoadingState("Memuat staf...")
                else -> {
                    val list = staffState.data.orEmpty()
                    BoxWithConstraints {
                    if (maxWidth < 480.dp) {
                        // Layar sempit: tabel 4 kolom memotong peran/status, jadi tiap staf ditumpuk.
                        Column { Divided(list.size) { row ->
                            val member = list[row]
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    T(member.name, 11, weight = FontWeight.Bold)
                                    T(member.roleLabel, 11, Lv.muted, modifier = Modifier.weight(1f))
                                    Badge(if (member.isActive) "Aktif" else "Nonaktif", if (member.isActive) BadgeTone.OK else BadgeTone.MUTED)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PosButton("Ubah PIN", { vm.openPin(member) }, size = ButtonSize.SM)
                                    PosButton(if (member.isActive) "Nonaktifkan" else "Aktifkan", { vm.toggleStaff(member) }, size = ButtonSize.SM, enabled = !state.pending)
                                }
                            }
                        } }
                    } else DataTable(listOf("Nama" to false, "Peran" to false, "Status" to false, "" to true), listOf(1.2f, 0.9f, 0.9f, 2.2f), list.size) { row, column ->
                        val member = list[row]
                        when (column) {
                            0 -> T(member.name, 11, weight = FontWeight.Bold)
                            1 -> T(member.roleLabel, 11)
                            2 -> Badge(if (member.isActive) "Aktif" else "Nonaktif", if (member.isActive) BadgeTone.OK else BadgeTone.MUTED)
                            else -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PosButton("Ubah PIN", { vm.openPin(member) }, size = ButtonSize.SM)
                                PosButton(if (member.isActive) "Nonaktifkan" else "Aktifkan", { vm.toggleStaff(member) }, size = ButtonSize.SM, enabled = !state.pending)
                            }
                        }
                    }
                }
                    }
            }
        }
    }, {
        if (vm.canManageStaff) Panel("Tambah staf") {
            val f = state.staffForm
            TwoColumns(
                { Field("Nama") { TextInput(f.name, { vm.setStaffForm(f.copy(name = it)) }) } },
                { Field("Peran") { SelectField(f.role, { vm.setStaffForm(f.copy(role = it)) }, Domain.STAFF_ROLES.map { it to Domain.STAFF_ROLE_LABELS.getValue(it) }) } },
            )
            Box(Modifier.padding(top = 8.dp)) {
                TwoColumns(
                    { Field("PIN (4 digit)") { NumberInput(f.pin, { vm.setStaffForm(f.copy(pin = it.take(4))) }) } },
                    {
                        if (vm.managerEmailAllowed()) Field("Email login manajer (opsional)", hint = "Manajer mengatur password lewat kode di halaman Lupa password.") {
                            TextInput(f.email, { vm.setStaffForm(f.copy(email = it)) })
                        }
                    },
                )
            }
            PosButton("Tambah staf", vm::createStaff, Modifier.padding(top = 8.dp), variant = ButtonVariant.DARK, size = ButtonSize.SM, enabled = vm.canCreateStaff())
        }
        Panel("Hak akses per peran") {
            Divided(Domain.STAFF_ROLES.size) { index ->
                val role = Domain.STAFF_ROLES[index]
                Column(Modifier.padding(vertical = 8.dp)) {
                    T(Domain.STAFF_ROLE_LABELS.getValue(role), 11, weight = FontWeight.Bold)
                    T(when (role) {
                        "OWNER" -> "Semua pengaturan, laporan, dan stok"
                        "MANAGER" -> "Stok, resep, publikasi, pembatalan, refund"
                        "CASHIER" -> "Membuat order, menerima pembayaran, mengubah status"
                        else -> "Mengubah status persiapan"
                    }, 10, Lv.muted, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    })
}

@Composable
private fun DataTab(vm: SettingsViewModel, lg: Boolean) {
    val audit = vm.hasFeature("audit")
    Columns(lg, {
        if (vm.hasFeature("backup")) Panel("Data") {
            WebButton("Ekspor data JSON")
            T("Ekspor berisi profil, kategori, produk, bahan, dan pesanan terbaru.", 10, Lv.muted, modifier = Modifier.padding(top = 8.dp))
        }
        if (vm.hasFeature("inv")) Panel("Impor produk dan resep (CSV)") {
            WebButton("Buka impor CSV")
        }
        Panel {
            T("Data transaksi tersimpan di database.", 10, Lv.muted)
        }
    }, {
        if (audit) Panel("Audit perubahan") {
            val logs by vm.audit.state.collectAsState()
            when {
                logs.isLoading -> LoadingState("Memuat audit...")
                logs.isError -> ErrorState(description = logs.error)
                logs.data!!.isEmpty() -> EmptyState("Belum ada catatan audit")
                else -> Divided(logs.data!!.size) { index ->
                    val log = logs.data!![index]
                    Column(Modifier.padding(vertical = 8.dp)) {
                        T(log.action, 11, weight = FontWeight.Bold)
                        T("${log.actorName} · ${formatDateTime(log.createdAt)}", 10, Lv.muted)
                    }
                }
            }
        }
    })
}

@Composable
private fun AccountTab() {
    Panel("Akun saya") {
        T("Login email + password, verifikasi email, dan tambah usaha diatur di Pengaturan web.", 11, Lv.muted, modifier = Modifier.padding(bottom = 8.dp))
        WebButton("Buka Akun saya di web")
    }
}

/** onBlur web: aksi saat kolom kehilangan fokus. */
private fun Modifier.onFocusLost(action: () -> Unit): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    onFocusChanged { if (focused && !it.hasFocus) action(); focused = it.hasFocus }
}
