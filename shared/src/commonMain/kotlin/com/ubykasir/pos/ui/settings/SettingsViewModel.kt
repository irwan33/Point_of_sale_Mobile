package com.ubykasir.pos.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.jsonNumber
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.StoreDto
import com.ubykasir.pos.data.StoreHour
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

// @pos/shared settings.ts dan order.ts.
val DAY_LABELS = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
val TAX_NAMES = listOf("Pajak", "PB1", "PPN")
val QR_PAYMENT_MODES = listOf("BOTH" to "Kasir atau online", "CASHIER" to "Hanya di kasir", "NOW" to "Hanya online")
val ROUNDING_OPTIONS = listOf(0 to "Tanpa pembulatan", 100 to "Ke Rp100", 500 to "Ke Rp500", 1000 to "Ke Rp1.000")
val PAYMENT_METHODS = listOf("CASH", "QRIS", "CARD", "UNPAID", "COMPLIMENT")

data class ProfileDraft(
    val name: String = "", val tagline: String = "", val address: String = "", val city: String = "",
    val phone: String = "", val email: String = "", val slug: String = "", val timezone: String = "WIB",
)

data class SettingsDraft(
    val taxName: String = "Pajak",
    val taxRate: String = "0",
    val serviceRate: String = "0",
    val rounding: Int = 0,
    val reservationMinutes: String = "2",
    val qrPaymentMode: String = "BOTH",
    val autoConfirmQr: Boolean = false,
    val maxPendingPerTable: String = "3",
    val etaStepMinutes: String = "2",
    val showEta: Boolean = true,
    val soundOnNewOrder: Boolean = false,
    val webEnabled: Boolean = true,
    val qrEnabled: Boolean = true,
    val hoursEnabled: Boolean = false,
    val paymentMethods: Map<String, Boolean> = mapOf("CASH" to true, "QRIS" to true, "CARD" to true, "UNPAID" to true, "COMPLIMENT" to false),
)

data class ReceiptDraft(
    val header: String = "", val footer: String = "", val showLogo: Boolean = true, val showAddress: Boolean = true,
    val showPhone: Boolean = true, val paperWidth: String = "80",
)

data class StaffForm(val name: String = "", val role: String = "CASHIER", val pin: String = "", val email: String = "")

data class SettingsState(
    val tab: String = "profil",
    val profile: ProfileDraft = ProfileDraft(),
    val settings: SettingsDraft = SettingsDraft(),
    val receipt: ReceiptDraft = ReceiptDraft(),
    val receiptName: String = "",
    val receiptAddress: String = "",
    val hours: List<StoreHour> = defaultHours(),
    val holidayDate: String = "",
    val holidayNote: String = "",
    val staffForm: StaffForm = StaffForm(),
    val pinStaff: StaffDto? = null,
    val newPin: String = "",
    val pending: Boolean = false,
)

private fun defaultHours() = DAY_LABELS.indices.map { StoreHour(it, true, "08:00", "22:00") }
private val PIN = Regex("^\\d{4}$")

/** Halaman Pengaturan web (apps/web/app/app/settings/page.tsx). Draf diisi sekali dari /store per toko. */
/** Panjang data URL foto QRIS maksimal di server (packages/shared limits.ts). */
const val MAX_QRIS_DATA_URL_LENGTH = 700_000

class SettingsViewModel(
    val staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val now: Now = Now.System,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state

    val canManageStaff = staff.role == "OWNER"
    val store = Query(viewModelScope, now = now::millis, keys = setOf("store"), invalidations = invalidations) { api.store().also(::initialize) }
    val staffList = Query(viewModelScope, now = now::millis, keys = setOf("staff"), invalidations = invalidations) { api.staffList() }
    val entitlements = Query(viewModelScope, staleMs = 30_000, now = now::millis, keys = setOf("entitlements"), invalidations = invalidations) { api.entitlements() }
    val qris = Query(viewModelScope, now = now::millis, keys = setOf("qris"), invalidations = invalidations) { api.qris().imageUrl }
    val audit = Query(viewModelScope, now = now::millis, keys = setOf("audit"), invalidations = invalidations) { api.auditLogs() }
    /** Untuk printer dapur: kategori yang dicetak tiap printer. */
    val categories = Query(viewModelScope, now = now::millis, keys = setOf("categories"), invalidations = invalidations) { api.categories() }

    private var initializedStore: String? = null

    private fun initialize(store: StoreDto) {
        if (initializedStore == store.id) return
        initializedStore = store.id
        val s = store.settings
        _state.update {
            it.copy(
                profile = ProfileDraft(store.name, store.tagline, store.address, store.city, store.phone, store.email, store.slug, store.timezone),
                settings = SettingsDraft(
                    s.taxName, jsNumberString(s.taxRate), jsNumberString(s.serviceRate), s.rounding.toInt(), s.reservationMinutes.toString(), s.qrPaymentMode,
                    s.autoConfirmQr, s.maxPendingPerTable.toString(), s.etaStepMinutes.toString(), s.showEta, s.soundOnNewOrder, s.webEnabled, s.qrEnabled,
                    s.hoursEnabled, s.paymentMethods,
                ),
                receipt = store.receipt.run { ReceiptDraft(header, footer, showLogo, showAddress, showPhone, paperWidth) },
                receiptName = store.name,
                receiptAddress = store.address,
                hours = if (store.hours.size == 7) store.hours else defaultHours(),
            )
        }
    }

    fun hasFeature(code: String) = entitlements.value.data?.features?.get(code) == true
    fun setTab(tab: String) = _state.update { it.copy(tab = tab) }
    fun setProfile(profile: ProfileDraft) = _state.update { it.copy(profile = profile) }
    fun setSettings(settings: SettingsDraft) = _state.update { it.copy(settings = settings) }
    fun setReceipt(receipt: ReceiptDraft) = _state.update { it.copy(receipt = receipt) }
    fun setReceiptStore(name: String, address: String) = _state.update { it.copy(receiptName = name, receiptAddress = address) }
    fun setHour(index: Int, hour: StoreHour) = _state.update { it.copy(hours = it.hours.mapIndexed { i, h -> if (i == index) hour else h }) }
    fun copyMonday() = _state.update { state ->
        val monday = state.hours.firstOrNull() ?: return@update state
        state.copy(hours = state.hours.map { it.copy(isOpen = monday.isOpen, openTime = monday.openTime, closeTime = monday.closeTime) })
    }
    fun setHoliday(date: String, note: String) = _state.update { it.copy(holidayDate = date, holidayNote = note) }
    fun setStaffForm(form: StaffForm) = _state.update { it.copy(staffForm = form) }
    fun openPin(member: StaffDto?) = _state.update { it.copy(pinStaff = member, newPin = "") }
    fun setNewPin(pin: String) = _state.update { it.copy(newPin = pin) }

    /** Akun Manajer dengan email hanya dibuat Pemilik. */
    fun managerEmailAllowed() = staff.role == "OWNER" && _state.value.staffForm.role == "MANAGER"
    fun canCreateStaff() = _state.value.run { !pending && staffForm.name.isNotEmpty() && PIN.matches(staffForm.pin) }
    fun canSavePin() = _state.value.run { !pending && PIN.matches(newPin) }

    private fun invalidateStore() = invalidations.invalidate("store", "public-store", "dashboard")

    private fun mutate(success: String, onDone: () -> Unit = ::invalidateStore, block: suspend () -> Unit) {
        if (_state.value.pending) return
        _state.update { it.copy(pending = true) }
        viewModelScope.launch {
            try {
                block()
                toasts.show(success, ToastTone.SUCCESS)
                onDone()
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _state.update { it.copy(pending = false) }
            }
        }
    }

    /** Foto QRIS dikirim sebagai data URL; batas panjang sama dengan server (MAX_QRIS_DATA_URL_LENGTH). */
    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    fun uploadQris(jpeg: ByteArray) {
        val dataUrl = "data:image/jpeg;base64," + kotlin.io.encoding.Base64.encode(jpeg)
        if (dataUrl.length > MAX_QRIS_DATA_URL_LENGTH) {
            toasts.show("Ukuran foto QRIS terlalu besar.", ToastTone.ERROR)
            return
        }
        mutate("Foto QRIS disimpan.", onDone = { invalidations.invalidate("qris") }) { api.saveQris(dataUrl) }
    }
    fun deleteQris() = mutate("Foto QRIS dihapus.", onDone = { invalidations.invalidate("qris") }) { api.deleteQris() }

    fun saveProfile() {
        val p = _state.value.profile
        mutate("Profil toko disimpan.") {
            api.updateStore(buildJsonObject {
                put("name", p.name); put("tagline", p.tagline); put("address", p.address); put("city", p.city)
                put("phone", p.phone); put("email", p.email); put("slug", p.slug); put("timezone", p.timezone)
            })
        }
    }

    fun deleteLogo() = mutate("Logo toko dihapus.") { api.updateStore(buildJsonObject { put("logoUrl", null as String?) }) }

    fun saveHours() {
        val hours = _state.value.hours
        mutate("Jam operasional disimpan.") {
            api.saveHours(buildJsonArray {
                hours.forEach { h -> addJsonObject { put("dayOfWeek", h.dayOfWeek); put("isOpen", h.isOpen); put("openTime", h.openTime); put("closeTime", h.closeTime) } }
            })
        }
    }

    fun addHoliday() {
        val state = _state.value
        if (state.holidayDate.isEmpty()) return
        mutate("Hari libur ditambahkan.") {
            api.addHoliday(buildJsonObject { put("date", state.holidayDate); put("note", state.holidayNote) })
            _state.update { it.copy(holidayDate = "", holidayNote = "") }
        }
    }

    fun deleteHoliday(id: String) = mutate("Hari libur dihapus.") { api.deleteHoliday(id) }

    /** Sakelar pengaturan: ubah draf lalu simpan kunci itu saja. */
    fun toggleSetting(key: String, value: Boolean) {
        _state.update {
            it.copy(settings = it.settings.run {
                when (key) {
                    "autoConfirmQr" -> copy(autoConfirmQr = value)
                    "showEta" -> copy(showEta = value)
                    "soundOnNewOrder" -> copy(soundOnNewOrder = value)
                    "webEnabled" -> copy(webEnabled = value)
                    "qrEnabled" -> copy(qrEnabled = value)
                    "hoursEnabled" -> copy(hoursEnabled = value)
                    else -> this
                }
            })
        }
        saveSettings(key)
    }

    fun setQrPaymentMode(mode: String) {
        _state.update { it.copy(settings = it.settings.copy(qrPaymentMode = mode)) }
        saveSettings("qrPaymentMode")
    }

    fun setPaymentMethod(method: String, enabled: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(paymentMethods = it.settings.paymentMethods + (method to enabled))) }
        saveSettings("paymentMethods")
    }

    /** PATCH /store/settings hanya dengan kunci yang diberikan, urutan dan konversi angka sama dengan web. */
    fun saveSettings(vararg keys: String) {
        val d = _state.value.settings
        val body = buildJsonObject {
            fun JsonObjectBuilder.number(key: String, value: String) { if (key in keys) put(key, jsonNumber(value)) }
            fun JsonObjectBuilder.flag(key: String, value: Boolean) { if (key in keys) put(key, value) }
            if ("taxName" in keys) put("taxName", d.taxName)
            number("taxRate", d.taxRate)
            number("serviceRate", d.serviceRate)
            if ("rounding" in keys) put("rounding", d.rounding)
            number("reservationMinutes", d.reservationMinutes)
            if ("qrPaymentMode" in keys) put("qrPaymentMode", d.qrPaymentMode)
            flag("autoConfirmQr", d.autoConfirmQr)
            number("maxPendingPerTable", d.maxPendingPerTable)
            number("etaStepMinutes", d.etaStepMinutes)
            flag("showEta", d.showEta)
            flag("soundOnNewOrder", d.soundOnNewOrder)
            flag("webEnabled", d.webEnabled)
            flag("qrEnabled", d.qrEnabled)
            flag("hoursEnabled", d.hoursEnabled)
            if ("paymentMethods" in keys) putJsonObject("paymentMethods") { d.paymentMethods.forEach { (k, v) -> put(k, v) } }
        }
        // Sakelar dikirim langsung tanpa menunggu simpanan lain selesai (useMutation web tidak memblokir).
        viewModelScope.launch {
            try {
                api.updateStoreSettings(body)
                toasts.show("Pengaturan disimpan.", ToastTone.SUCCESS)
                invalidateStore()
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            }
        }
    }

    fun saveReceipt() {
        val state = _state.value
        mutate("Pengaturan struk disimpan.") {
            api.updateStore(buildJsonObject { put("name", state.receiptName); put("address", state.receiptAddress) })
            api.updateReceipt(state.receipt.run {
                buildJsonObject {
                    put("header", header); put("footer", footer); put("showLogo", showLogo); put("showAddress", showAddress)
                    put("showPhone", showPhone); put("paperWidth", paperWidth)
                }
            })
        }
    }

    fun createStaff() {
        if (!canCreateStaff()) return
        val form = _state.value.staffForm
        val withEmail = managerEmailAllowed() && form.email.isNotBlank()
        mutate("Staf ditambahkan.", { invalidations.invalidate("staff") }) {
            api.createStaff(buildJsonObject {
                put("name", form.name); put("role", form.role); put("pin", form.pin)
                if (withEmail) put("email", form.email.trim().lowercase())
            })
            _state.update { it.copy(staffForm = StaffForm()) }
        }
    }

    fun toggleStaff(member: StaffDto) = mutate("Status staf diperbarui.", { invalidations.invalidate("staff") }) {
        api.setStaffStatus(member.id, buildJsonObject { put("isActive", !member.isActive) })
    }

    fun savePin() {
        val state = _state.value
        val member = state.pinStaff ?: return
        if (!canSavePin()) return
        mutate("PIN staf diperbarui.", { invalidations.invalidate("staff") }) {
            api.setStaffPin(member.id, buildJsonObject { put("pin", state.newPin) })
            _state.update { it.copy(pinStaff = null, newPin = "") }
        }
    }
}
