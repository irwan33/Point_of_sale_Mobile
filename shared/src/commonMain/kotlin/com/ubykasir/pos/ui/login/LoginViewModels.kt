package com.ubykasir.pos.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.AccountAuth
import com.ubykasir.pos.data.AccountLoginResult
import com.ubykasir.pos.data.ApiException
import com.ubykasir.pos.data.PickerTenant
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.PublicStaff
import com.ubykasir.pos.data.Session
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.TenantsResponse
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Pola slug tenant dari @pos/shared config/domain.ts (isValidTenantSlug); slug terlarang dicek server.
private val TENANT_SLUG_PATTERN = Regex("^[a-z0-9](?:[a-z0-9-]{1,28}[a-z0-9])$")

fun normalizeStoreCode(input: String): String = input.trim().lowercase()

fun isValidStoreCode(slug: String): Boolean = slug.length in 3..30 && TENANT_SLUG_PATTERN.matches(slug) && "--" !in slug

data class StoreEntryState(val input: String = "", val error: String = "", val checking: Boolean = false, val done: String? = null)

/** Isi kode toko sekali (pengganti subdomain), dicek ke /public/store lalu disimpan. */
class StoreEntryViewModel(private val api: PosApi, private val session: Session) : ViewModel() {
    private val _state = MutableStateFlow(StoreEntryState())
    val state: StateFlow<StoreEntryState> = _state

    fun onInput(value: String) = _state.update { it.copy(input = value, error = "") }

    fun submit() {
        val slug = normalizeStoreCode(_state.value.input)
        if (!isValidStoreCode(slug)) {
            _state.update { it.copy(error = "Kode toko tidak valid. Gunakan huruf kecil, angka, dan tanda hubung.") }
            return
        }
        if (_state.value.checking) return
        _state.update { it.copy(checking = true, error = "") }
        viewModelScope.launch {
            try {
                api.publicStore(slug)
                session.selectTenant(slug)
                _state.update { it.copy(checking = false, done = slug) }
            } catch (error: Exception) {
                _state.update { it.copy(checking = false, error = apiErrorMessage(error)) }
            }
        }
    }
}

data class PinLoginState(
    val selected: PublicStaff? = null,
    val pin: String = "",
    val error: String = "",
    val tries: Int = 0,
    val lockUntil: Long = 0,
    val submitting: Boolean = false,
    val signedIn: StaffDto? = null,
)

/** login-client.tsx: pilih staf lalu PIN 4 digit; 3 kali gagal mengunci form 15 detik. */
class PinLoginViewModel(
    private val slug: String,
    private val api: PosApi,
    private val session: Session,
    private val now: Now = Now.System,
) : ViewModel() {
    val staff = Query(viewModelScope, staleMs = 30_000, now = now::millis) { api.publicStaff(slug) }
    val store = Query(viewModelScope, staleMs = 30_000, now = now::millis) { api.publicStore(slug) }

    private val _state = MutableStateFlow(PinLoginState())
    val state: StateFlow<PinLoginState> = _state

    fun isLocked(): Boolean = _state.value.lockUntil > now.millis()

    fun select(staff: PublicStaff?) = _state.update { it.copy(selected = staff, pin = "", error = "") }

    fun onPin(value: String) = _state.update { it.copy(pin = value) }

    fun submit(pin: String) {
        val current = _state.value
        val selected = current.selected ?: return
        if (isLocked() || current.submitting) return
        _state.update { it.copy(submitting = true, error = "") }
        viewModelScope.launch {
            try {
                val result = api.staffLogin(slug, selected.id, pin)
                session.signIn(slug, result.token)
                _state.update { it.copy(submitting = false, signedIn = result.staff) }
            } catch (error: Exception) {
                val tries = _state.value.tries + 1
                _state.update {
                    if (tries >= 3) {
                        it.copy(submitting = false, pin = "", tries = 0, lockUntil = now.millis() + 15_000, error = "Terlalu banyak percobaan. Coba lagi sebentar lagi.")
                    } else {
                        it.copy(submitting = false, pin = "", tries = tries, error = apiErrorMessage(error))
                    }
                }
            }
        }
    }
}

enum class AccountStep { FORM, CODE, PICKER }

data class AccountLoginState(
    val step: AccountStep = AccountStep.FORM,
    val identifier: String = "",
    val password: String = "",
    val identifierError: String = "",
    val passwordError: String = "",
    val formError: String = "",
    val submitting: Boolean = false,
    val sentTo: String = "",
    val code: String = "",
    val codeError: String = "",
    val notice: String = "",
    val wait: Int = 0,
    val tenant: PickerTenant? = null,
    val staffId: String? = null,
    val pin: String = "",
    val pickerError: String = "",
    val expired: Boolean = false,
    val done: Boolean = false,
    /** Usaha yang sedang dibuka saat "Ganti usaha" (badge "Saat ini"). */
    val current: String? = null,
)

/** Login akun pemilik/manajer: account-login.tsx, code-step.tsx, tenant-picker.tsx. */
class AccountLoginViewModel(private val auth: AccountAuth) : ViewModel() {
    private val _state = MutableStateFlow(AccountLoginState())
    val state: StateFlow<AccountLoginState> = _state
    private var waitJob: Job? = null
    private val _tenants = MutableStateFlow<TenantsResponse?>(null)
    val tenants: StateFlow<TenantsResponse?> = _tenants

    fun onIdentifier(value: String) = _state.update { it.copy(identifier = value) }
    fun onPassword(value: String) = _state.update { it.copy(password = value) }
    fun onCode(value: String) = _state.update { it.copy(code = value) }
    fun onPin(value: String) = _state.update { it.copy(pin = value) }

    /** passwordLoginSchema: identifier 3..200 setelah trim, password 1..200. */
    fun submit() {
        val current = _state.value
        val identifier = current.identifier.trim()
        val identifierError = when {
            identifier.length < 3 -> "Isi username atau email."
            identifier.length > 200 -> "String must contain at most 200 character(s)"
            else -> ""
        }
        val passwordError = when {
            current.password.isEmpty() -> "Isi password."
            current.password.length > 200 -> "String must contain at most 200 character(s)"
            else -> ""
        }
        _state.update { it.copy(identifierError = identifierError, passwordError = passwordError, formError = "") }
        if (identifierError.isNotEmpty() || passwordError.isNotEmpty() || current.submitting) return

        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            try {
                when (val result = auth.login(identifier, current.password)) {
                    is AccountLoginResult.CodeSent -> {
                        _state.update { it.copy(submitting = false, step = AccountStep.CODE, sentTo = result.email, code = "", codeError = "", notice = "") }
                        startWait()
                    }
                    AccountLoginResult.PickerReady -> openPicker()
                }
            } catch (error: Exception) {
                _state.update { it.copy(submitting = false, password = "", formError = apiErrorMessage(error)) }
            }
        }
    }

    fun cancelCode() {
        waitJob?.cancel()
        _state.update { it.copy(step = AccountStep.FORM, submitting = false) }
    }

    fun verify() {
        val code = _state.value.code.trim()
        _state.update { it.copy(notice = "") }
        if (!Regex("^\\d{6}$").matches(code)) {
            _state.update { it.copy(codeError = "Kode harus 6 digit angka.") }
            return
        }
        if (_state.value.submitting) return
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            try {
                auth.verify(_state.value.sentTo, code)
                waitJob?.cancel()
                openPicker()
            } catch (error: Exception) {
                _state.update { it.copy(submitting = false, codeError = apiErrorMessage(error)) }
            }
        }
    }

    fun resend() {
        _state.update { it.copy(codeError = "", notice = "") }
        viewModelScope.launch {
            try {
                auth.resendCode(_state.value.sentTo)
                _state.update { it.copy(notice = "Kode baru dikirim. Kode sebelumnya tidak berlaku lagi.") }
                startWait()
            } catch (error: Exception) {
                val message = if (error is ApiException && error.message == "Gagal mengirim ulang kode.") "Kode tidak dapat dikirim ulang." else apiErrorMessage(error)
                _state.update { it.copy(codeError = message) }
            }
        }
    }

    /** Dipanggil juga dari "Ganti usaha" (cookie pemilih usaha sudah terpasang lewat AccountAuth.resume). */
    fun openPicker(current: String? = null) {
        _state.update { it.copy(current = current) }
        viewModelScope.launch {
            try {
                val response = auth.tenants()
                _tenants.value = response
                val initial = response.tenants.singleOrNull()
                _state.update {
                    it.copy(
                        step = AccountStep.PICKER, submitting = false, expired = false, pickerError = "",
                        tenant = initial, staffId = initial?.roles?.singleOrNull()?.staffId, pin = "",
                    )
                }
            } catch (_: Exception) {
                // pilih-tenant/page.tsx: daftar usaha gagal dimuat apa pun sebabnya = sesi pemilihan berakhir.
                _state.update { it.copy(step = AccountStep.PICKER, submitting = false, expired = true) }
            }
        }
    }

    fun chooseTenant(tenant: PickerTenant?) = _state.update {
        it.copy(tenant = tenant, staffId = tenant?.roles?.singleOrNull()?.staffId, pin = "", pickerError = "")
    }

    fun chooseRole(staffId: String?) = _state.update { it.copy(staffId = staffId, pin = "", pickerError = "") }

    fun backToForm() = _state.update { AccountLoginState(identifier = it.identifier) }

    fun submitPin(pin: String) {
        val current = _state.value
        val tenant = current.tenant ?: return
        val staffId = current.staffId?.takeIf { id -> tenant.roles.any { it.staffId == id } } ?: return
        if (current.submitting) return
        _state.update { it.copy(submitting = true, pickerError = "") }
        viewModelScope.launch {
            try {
                auth.selectTenant(tenant.slug, staffId, pin)
                _state.update { it.copy(submitting = false, done = true) }
            } catch (error: Exception) {
                val message = apiErrorMessage(error)
                _state.update {
                    when {
                        error is ApiException && error.status == 401 && "kedaluwarsa" in message -> it.copy(submitting = false, pin = "", expired = true)
                        // Akses berubah sejak daftar dimuat: pilih ulang.
                        error is ApiException && error.status == 403 -> it.copy(submitting = false, pin = "", tenant = null, staffId = null, pickerError = message)
                        else -> it.copy(submitting = false, pin = "", pickerError = message)
                    }
                }
            }
        }
    }

    private fun startWait() {
        waitJob?.cancel()
        _state.update { it.copy(wait = RESEND_SECONDS) }
        waitJob = viewModelScope.launch {
            while (_state.value.wait > 0) {
                delay(1_000)
                _state.update { it.copy(wait = it.wait - 1) }
            }
        }
    }

    private companion object {
        const val RESEND_SECONDS = 60
    }
}
