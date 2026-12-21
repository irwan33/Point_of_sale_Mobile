package com.ubykasir.pos.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.material3.Text
import com.ubykasir.pos.data.ApiConfig
import com.ubykasir.pos.data.PickerTenant
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.components.Badge
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.Field
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.LogoMark
import com.ubykasir.pos.ui.components.PasswordInput
import com.ubykasir.pos.ui.components.PinPad
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.components.softShadow
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.resources.Res
import com.ubykasir.pos.resources.uby_kasir_light_bg
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

private val CENTRAL_WEB = "https://${ApiConfig.BASE_DOMAIN}"

/** a***z@domain (code-step.tsx maskEmail). */
fun maskEmail(email: String): String {
    val local = email.substringBefore('@', email)
    val domain = if ('@' in email) email.substringAfter('@').substringBefore('@') else ""
    val visible = if (local.length <= 2) local.take(1) else "${local.first()}${"*".repeat(minOf(6, local.length - 2))}${local.last()}"
    return "$visible@$domain"
}

/** Kartu login staf (login-client.tsx, tenant-picker.tsx): max-w-md, rounded-22, di tengah kanvas. */
@Composable
private fun LoginCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Lv.canvas).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 448.dp).fillMaxWidth().softShadow(shape).clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape).padding(24.dp),
            content = content,
        )
    }
}

/** auth-shell.tsx versi ponsel: logo, judul, formulir, footer, tautan dokumen hukum. */
@Composable
private fun AuthShell(title: String, footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val uri = LocalUriHandler.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxSize().background(Lv.canvas).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(Modifier.widthIn(max = 448.dp).fillMaxWidth().clip(shape).background(Lv.surface).border(1.dp, Lv.accent, shape).padding(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(Res.drawable.uby_kasir_light_bg), contentDescription = "Uby kasir", modifier = Modifier.width(160.dp))
                T(title, 24, weight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
            }
            content()
            footer?.let { Box(Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) { it() } }
        }
        Row(Modifier.padding(top = 32.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            T("Kebijakan Privasi", 13, Lv.muted, modifier = Modifier.clickable { uri.openUri("$CENTRAL_WEB/legal/privacy") })
            T("Syarat Layanan", 13, Lv.muted, modifier = Modifier.clickable { uri.openUri("$CENTRAL_WEB/legal/terms") })
        }
        T("© ${kotlin.time.Clock.System.now().toString().take(4)} UbyKasir", 12, Lv.faint, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun AuthLink(text: String, size: Int = 13, onClick: () -> Unit) {
    T(text, size, Lv.authGreen, FontWeight.SemiBold, Modifier.clickable(role = Role.Button, onClick = onClick))
}

/** Pengganti subdomain toko: kode toko diisi sekali lalu disimpan (keputusan pemilik no. 12). */
@Composable
fun StoreEntryScreen(vm: StoreEntryViewModel, onDone: (String) -> Unit, onAccountLogin: () -> Unit) {
    val state by vm.state.collectAsState()
    LaunchedEffect(state.done) { state.done?.let(onDone) }
    LoginCard {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T("Masukkan kode toko", 21, weight = FontWeight.Bold, align = TextAlign.Center)
            T("Kode toko adalah nama di alamat usaha Anda, misalnya namausaha.${ApiConfig.BASE_DOMAIN}.", 11, Lv.muted, modifier = Modifier.padding(top = 4.dp), align = TextAlign.Center)
        }
        Field(label = "Kode toko", error = state.error) {
            PosInput(state.input, vm::onInput, placeholder = "namausaha", height = 48.dp, isError = state.error.isNotEmpty(), label = "Kode toko")
        }
        PosButton(
            if (state.checking) "Memeriksa…" else "Lanjut", vm::submit, Modifier.fillMaxWidth().padding(top = 16.dp),
            variant = ButtonVariant.DARK, enabled = !state.checking, height = 48.dp, textSize = 14,
        )
        CentralLoginFooter(onAccountLogin)
    }
}

@Composable
private fun CentralLoginFooter(onAccountLogin: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
        Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
            Text(
                "Pemilik atau manajer: masuk dengan email", color = Lv.ink, fontSize = fs(12), fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline, modifier = Modifier.clickable(role = Role.Button, onClick = onAccountLogin),
            )
        }
    }
}

/** login-client.tsx: pilih staf lalu PIN. "‹ Kembali" (ke beranda web) di sini kembali ke isian kode toko. */
@Composable
fun PinLoginScreen(vm: PinLoginViewModel, now: Now, onSignedIn: (StaffDto) -> Unit, onChangeStore: () -> Unit, onAccountLogin: () -> Unit) {
    val state by vm.state.collectAsState()
    val staffQuery by vm.staff.state.collectAsState()
    val storeQuery by vm.store.state.collectAsState()
    LaunchedEffect(state.signedIn) { state.signedIn?.let(onSignedIn) }
    val tick = remember { mutableLongStateOf(now.millis()) }
    LaunchedEffect(state.lockUntil) {
        while (state.lockUntil > now.millis()) {
            tick.longValue = now.millis()
            delay(500)
        }
        tick.longValue = now.millis()
    }
    val locked = state.lockUntil > tick.longValue
    val lockSeconds = if (locked) ((state.lockUntil - tick.longValue + 999) / 1000) else 0
    val store = storeQuery.data?.store
    val brandName = store?.name ?: "Kopi Sore"
    val selected = state.selected

    LoginCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            PosButton("‹ Kembali", onChangeStore, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            selected?.let { Badge(it.roleLabel, BadgeTone.MUTED) }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(brandName, store?.logoUrl, 48.dp, CircleShape, 14, modifier = Modifier.padding(bottom = 12.dp))
            T(selected?.name ?: "Masuk sebagai staf", 21, weight = FontWeight.Bold, align = TextAlign.Center)
            T(if (selected != null) "Masukkan PIN 4 digit." else "Pilih nama Anda untuk masuk.", 11, Lv.muted, modifier = Modifier.padding(top = 4.dp))
        }
        if (selected == null) {
            when {
                staffQuery.isLoading -> LoadingState("Memuat staf...")
                staffQuery.isError -> ErrorState(description = staffQuery.error!!, onRetry = vm.staff::refresh)
                staffQuery.data.orEmpty().isEmpty() -> {
                    val shape = RoundedCornerShape(8.dp)
                    Box(Modifier.fillMaxWidth().clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape).padding(16.dp), contentAlignment = Alignment.Center) {
                        T("Belum ada akun staf aktif.", 11, Lv.muted)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                staffQuery.data.orEmpty().forEach { staff ->
                    ChoiceRow(onClick = { vm.select(staff) }) {
                        Column(Modifier.weight(1f)) {
                            T(staff.name, 13, weight = FontWeight.Bold)
                            T(staff.roleLabel, 10, Lv.muted)
                        }
                        T("→", 16, Lv.faint)
                    }
                }
            }
        } else {
            T(if (locked) "Coba lagi dalam $lockSeconds detik." else state.error, 10, Lv.out, modifier = Modifier.fillMaxWidth().heightIn(min = 16.dp).padding(bottom = 8.dp), align = TextAlign.Center)
            PinPad(state.pin, vm::onPin, { vm.submit(it) }, enabled = !locked && !state.submitting)
            Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                PosButton("‹ Ganti staf", { vm.select(null) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
        if (selected != null && (selected.role == "CASHIER" || selected.role == "KITCHEN")) {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
                T("Kasir dan staf dapur masuk dengan PIN. Masuk dengan email hanya untuk pemilik dan manajer.", 12, Lv.muted, modifier = Modifier.fillMaxWidth().padding(top = 20.dp), align = TextAlign.Center)
            }
        } else {
            CentralLoginFooter(onAccountLogin)
        }
    }
}

@Composable
private fun ChoiceRow(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().softShadow(shape).clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private val LOGIN_STEPS = listOf("Akun", "Usaha", "Peran", "PIN")

/** login-steps.tsx */
@Composable
private fun LoginSteps(current: String) {
    val active = LOGIN_STEPS.indexOf(current)
    Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        LOGIN_STEPS.forEachIndexed { index, step ->
            val bg = when {
                index < active -> Lv.ink
                index == active -> Lv.action
                else -> Color.Transparent
            }
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(bg).then(if (index > active) Modifier.border(1.dp, Lv.line, CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) { T(if (index < active) "✓" else "${index + 1}", 10, if (index > active) Lv.muted else Color.White, FontWeight.SemiBold) }
            T(step, 10, if (index == active) Lv.ink else Lv.muted, if (index == active) FontWeight.SemiBold else FontWeight.Normal)
            if (index < LOGIN_STEPS.size - 1) T("›", 10, Lv.faint)
        }
    }
}

private val ROLE_LABELS = mapOf(
    "OWNER" to ("Pemilik" to "Akses penuh: keuangan, staf, paket, dan pengaturan."),
    "MANAGER" to ("Manajer" to "Operasional harian, produk, stok, dan laporan."),
)

/** account-login.tsx + code-step.tsx + tenant-picker.tsx. */
@Composable
fun AccountLoginScreen(vm: AccountLoginViewModel, onDone: () -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val tenants by vm.tenants.collectAsState()
    val uri = LocalUriHandler.current
    LaunchedEffect(state.done) {
        if (state.done) {
            delay(400)
            onDone()
        }
    }
    if (state.step == AccountStep.PICKER) {
        TenantPicker(vm, state, tenants?.email, tenants?.tenants.orEmpty(), onBack)
        return
    }
    AuthShell(
        "Masuk",
        footer = {
            Row {
                T("Belum punya akun? ", 13, Lv.muted)
                AuthLink("Daftar") { uri.openUri("$CENTRAL_WEB/daftar") }
            }
        },
    ) {
        LoginSteps("Akun")
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Field("Email", hint = "Akun lama tanpa email: isi username.", error = state.identifierError) {
                PosInput(state.identifier, vm::onIdentifier, height = 48.dp, keyboardType = KeyboardType.Email, isError = state.identifierError.isNotEmpty(), label = "Email")
            }
            Field("Password", error = state.passwordError) {
                PasswordInput(state.password, vm::onPassword, height = 48.dp, isError = state.passwordError.isNotEmpty())
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                AuthLink("Lupa password?", 12) { uri.openUri("$CENTRAL_WEB/lupa-password") }
            }
            if (state.formError.isNotEmpty()) T(state.formError, 12, Lv.out, modifier = Modifier.fillMaxWidth(), align = TextAlign.Center)
            PosButton(
                if (state.submitting && state.step == AccountStep.FORM) "Memeriksa…" else "Lanjut", vm::submit, Modifier.fillMaxWidth(),
                variant = ButtonVariant.ACCENT, enabled = !state.submitting, height = 48.dp, textSize = 16,
            )
        }
        Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
            T(
                "Kasir dan staf dapur masuk dengan PIN di alamat usaha masing-masing, misalnya namausaha.${ApiConfig.BASE_DOMAIN}.",
                12, Lv.muted, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), align = TextAlign.Center,
            )
            Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                PosButton("‹ Kembali", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
    }
    if (state.step == AccountStep.CODE) CodeStep(vm, state)
}

@Composable
private fun CodeStep(vm: AccountLoginViewModel, state: AccountLoginState) {
    PosModal(onClose = vm::cancelCode, closeOnBackdrop = false, padding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            T("Verifikasi Email", 20, weight = FontWeight.Bold)
            T("×", 22, Lv.muted, modifier = Modifier.clickable(role = Role.Button, onClick = vm::cancelCode), lineHeight = 1f)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                T("Masukkan 6 digit kode verifikasi yang dikirimkan ke", 14)
                T(maskEmail(state.sentTo), 14, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                T("Kode hanya dikirim bila email itu bisa dipakai. Berlaku 10 menit.", 12, Lv.muted, modifier = Modifier.padding(top = 8.dp))
            }
            PosInput(
                state.code, { vm.onCode(it.filter(Char::isDigit).take(6)) }, placeholder = "Masukkan kode", height = 48.dp, textSize = 18,
                keyboardType = KeyboardType.NumberPassword, isError = state.codeError.isNotEmpty(), letterSpacing = 0.35.em,
                borderColor = Lv.authGreen, label = "Kode verifikasi",
            )
            if (state.codeError.isNotEmpty()) T(state.codeError, 12, Lv.out)
            if (state.notice.isNotEmpty()) T(state.notice, 12)
            T(
                if (state.wait > 0) "Kirim ulang kode (${state.wait} d)" else "Kirim ulang kode", 13,
                if (state.wait > 0) Lv.faint else Lv.authGreen, FontWeight.SemiBold,
                Modifier.clickable(enabled = state.wait == 0, role = Role.Button, onClick = vm::resend),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            AuthLink("Kembali", 15, vm::cancelCode)
            PosButton(
                if (state.submitting) "Memeriksa…" else "Verifikasi", vm::verify, variant = ButtonVariant.ACCENT,
                enabled = !state.submitting && state.code.length == 6, height = 44.dp, textSize = 15,
            )
        }
    }
}

@Composable
private fun TenantPicker(vm: AccountLoginViewModel, state: AccountLoginState, email: String?, tenants: List<PickerTenant>, onBack: () -> Unit) {
    val tenant = state.tenant
    val role = tenant?.roles?.firstOrNull { it.staffId == state.staffId }
    val step = when {
        tenant == null -> "Usaha"
        role == null -> "Peran"
        else -> "PIN"
    }
    LoginCard {
        LoginSteps(if (state.expired) "Akun" else step)
        when {
            state.expired -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                T("Sesi berakhir", 19, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                T("Sesi pemilihan usaha sudah kedaluwarsa. Masuk lagi.", 12, Lv.muted, modifier = Modifier.padding(bottom = 16.dp), align = TextAlign.Center)
                Text(
                    "Kembali ke halaman masuk", color = Lv.ink, fontSize = fs(12), fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(role = Role.Button, onClick = vm::backToForm),
                )
            }
            tenants.isEmpty() -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                T("Belum ada akses usaha", 19, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                T(
                    "Akun ${email ?: "ini"} belum memiliki akses pemilik atau manajer ke usaha aktif mana pun. Minta undangan dari pemilik usaha.",
                    12, Lv.muted, align = TextAlign.Center,
                )
            }
            step == "Usaha" -> {
                Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    T("Pilih usaha", 21, weight = FontWeight.Bold)
                    email?.let { T(it, 11, Lv.muted, modifier = Modifier.padding(top = 4.dp)) }
                }
                if (state.pickerError.isNotEmpty()) T(state.pickerError, 11, Lv.out, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), align = TextAlign.Center)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tenants.forEach { item ->
                        ChoiceRow(onClick = { vm.chooseTenant(item) }) {
                            LogoMark(item.name, item.logoUrl, 40.dp, CircleShape, 12)
                            Column(Modifier.weight(1f)) {
                                T(item.name, 13, weight = FontWeight.Bold, maxLines = 1)
                                T("${item.roles.joinToString(", ") { ROLE_LABELS[it.role]?.first ?: it.role }} · ${item.outlets} outlet", 10, Lv.muted)
                            }
                            if (state.current == item.slug) Badge("Saat ini", BadgeTone.MUTED)
                            T("→", 16, Lv.faint)
                        }
                    }
                }
            }
            else -> {
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LogoMark(tenant!!.name, tenant!!.logoUrl, 40.dp, CircleShape, 12)
                    Column(Modifier.weight(1f)) {
                        T(tenant!!.name, 13, weight = FontWeight.Bold, maxLines = 1)
                        T(role?.let { ROLE_LABELS[it.role]?.first } ?: "${tenant!!.outlets} outlet", 10, Lv.muted)
                    }
                    if (tenants.size > 1) PosButton("Ganti", { vm.chooseTenant(null) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                }
                if (step == "Peran") {
                    T("Pilih peran", 19, weight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), align = TextAlign.Center)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tenant!!.roles.forEach { item ->
                            ChoiceRow(onClick = { vm.chooseRole(item.staffId) }) {
                                Column {
                                    T(ROLE_LABELS[item.role]?.first ?: item.role, 13, weight = FontWeight.Bold)
                                    T(ROLE_LABELS[item.role]?.second.orEmpty(), 10, Lv.muted)
                                }
                            }
                        }
                    }
                } else {
                    T("Masukkan PIN", 19, weight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), align = TextAlign.Center)
                    T("PIN 4 digit akun Anda di usaha ini.", 11, Lv.muted, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), align = TextAlign.Center)
                    T(if (state.done) "" else state.pickerError, 10, Lv.out, modifier = Modifier.fillMaxWidth().heightIn(min = 16.dp).padding(bottom = 8.dp), align = TextAlign.Center)
                    if (state.done) {
                        T("PIN benar. Membuka dashboard…", 12, modifier = Modifier.fillMaxWidth(), align = TextAlign.Center)
                    } else {
                        PinPad(state.pin, vm::onPin, vm::submitPin, enabled = !state.submitting)
                    }
                    if (state.submitting && !state.done) T("Memeriksa PIN…", 11, Lv.muted, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), align = TextAlign.Center)
                    if (tenant!!.roles.size > 1 && !state.done) {
                        Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                            PosButton("‹ Ganti peran", { vm.chooseRole(null) }, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
                        }
                    }
                    T(
                        "Lupa PIN? Manajer: minta pemilik mengatur ulang PIN di menu Staf. Pemilik: hubungi admin UbyKasir.",
                        10, Lv.faint, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), align = TextAlign.Center,
                    )
                }
            }
        }
        if (!state.done) {
            Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                PosButton("‹ Kembali", onBack, variant = ButtonVariant.GHOST, size = ButtonSize.SM)
            }
        }
    }
}
