package com.ubykasir.pos.print

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class PrinterDevice(val id: String, val name: String)

/** Printer dapur (mis. Dapur minuman) dan kategori produk yang dicetaknya; disimpan di perangkat. */
@Serializable
data class KitchenPrinter(val id: String, val name: String, val printer: PrinterDevice? = null, val categoryIds: List<String> = emptyList())

/** Pesan untuk kasir (bahasa Indonesia), ditampilkan apa adanya. */
class PrinterException(message: String) : Exception(message)

/** Printer thermal Bluetooth per platform: Android Classic SPP, iOS BLE. */
interface Printers {
    /** Petunjuk bila daftar kosong. */
    val pairHint: String

    /** Printer yang bisa dipilih: Android = sudah dipasangkan di Pengaturan Bluetooth; iOS = hasil pindai BLE. */
    suspend fun list(): List<PrinterDevice>

    suspend fun send(id: String, bytes: ByteArray)
}

/** Printer terpilih disimpan di perangkat (web: localStorage `pos.bluetoothPrinter`). */
class PrintService(
    private val printers: Printers,
    private val prefs: DataStore<Preferences>,
    private val toasts: Toasts,
    private val scope: CoroutineScope,
) {
    data class State(
        val selected: PrinterDevice? = null,
        val picking: Boolean = false,
        val devices: List<PrinterDevice>? = null,
        val loading: Boolean = false,
        val error: String? = null,
        val printing: Boolean = false,
        val kitchens: List<KitchenPrinter> = emptyList(),
        /** Id printer dapur yang sedang dipilihkan perangkatnya; null = printer struk. */
        val pickingFor: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    val pairHint get() = printers.pairHint

    /** Cetakan yang menunggu printer dipilih. */
    private var pending: ByteArray? = null

    init {
        scope.launch {
            val saved = prefs.data.first()
            val id = saved[PRINTER_ID]
            if (!id.isNullOrEmpty() && _state.value.selected == null) {
                _state.update { it.copy(selected = PrinterDevice(id, saved[PRINTER_NAME] ?: "Printer Bluetooth")) }
            }
            saved[KITCHENS]?.let { json ->
                runCatching { Json.decodeFromString(KITCHEN_LIST, json) }.onSuccess { list -> _state.update { it.copy(kitchens = list) } }
            }
        }
    }

    fun openPicker(kitchenId: String? = null) {
        _state.update { it.copy(picking = true, pickingFor = kitchenId) }
        refreshDevices()
    }

    fun addKitchen() = saveKitchens { list ->
        list + KitchenPrinter("k${kotlin.random.Random.nextLong().toULong()}", "Dapur ${list.size + 1}")
    }

    fun updateKitchen(id: String, change: (KitchenPrinter) -> KitchenPrinter) = saveKitchens { list -> list.map { if (it.id == id) change(it) else it } }

    fun removeKitchen(id: String) = saveKitchens { list -> list.filterNot { it.id == id } }

    private fun saveKitchens(change: (List<KitchenPrinter>) -> List<KitchenPrinter>) {
        val list = change(_state.value.kitchens)
        _state.update { it.copy(kitchens = list) }
        scope.launch { prefs.edit { it[KITCHENS] = Json.encodeToString(KITCHEN_LIST, list) } }
    }

    /** Cetak otomatis ke beberapa printer berurutan; satu printer gagal tidak menghentikan yang lain. */
    fun printJobs(jobs: List<Pair<PrinterDevice, ByteArray>>) {
        if (jobs.isEmpty()) return
        scope.launch {
            val done = mutableListOf<String>()
            jobs.forEach { (printer, bytes) ->
                try {
                    printers.send(printer.id, bytes)
                    if (printer.name !in done) done += printer.name
                } catch (error: Exception) {
                    toasts.show("${printer.name}: ${error.message ?: "Gagal mencetak."}", ToastTone.ERROR)
                }
            }
            if (done.isNotEmpty()) toasts.show("Dicetak ke ${done.joinToString(", ")}.", ToastTone.SUCCESS)
        }
    }

    fun closePicker() {
        pending = null
        _state.update { it.copy(picking = false, pickingFor = null) }
    }

    fun refreshDevices() {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, error = null) }
        scope.launch {
            try {
                val devices = printers.list()
                _state.update { it.copy(devices = devices) }
            } catch (error: Exception) {
                _state.update { it.copy(error = error.message ?: "Gagal membaca daftar printer.") }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    fun select(device: PrinterDevice) {
        _state.value.pickingFor?.let { id ->
            updateKitchen(id) { it.copy(printer = device) }
            _state.update { it.copy(picking = false, pickingFor = null) }
            return
        }
        _state.update { it.copy(selected = device, picking = false) }
        scope.launch {
            prefs.edit {
                it[PRINTER_ID] = device.id
                it[PRINTER_NAME] = device.name
            }
        }
        pending?.let { bytes ->
            pending = null
            send(device, bytes)
        }
    }

    fun print(bytes: ByteArray) {
        val printer = _state.value.selected
        if (printer == null) {
            pending = bytes
            openPicker()
        } else {
            send(printer, bytes)
        }
    }

    private fun send(printer: PrinterDevice, bytes: ByteArray) {
        if (_state.value.printing) return
        _state.update { it.copy(printing = true) }
        scope.launch {
            try {
                printers.send(printer.id, bytes)
                toasts.show("Struk dikirim ke printer ${printer.name}.", ToastTone.SUCCESS)
            } catch (error: Exception) {
                toasts.show(error.message ?: "Gagal mencetak. Coba lagi.", ToastTone.ERROR)
            } finally {
                _state.update { it.copy(printing = false) }
            }
        }
    }

    private companion object {
        val PRINTER_ID = stringPreferencesKey("printer.id")
        val PRINTER_NAME = stringPreferencesKey("printer.name")
        val KITCHENS = stringPreferencesKey("printer.kitchens")
        val KITCHEN_LIST = ListSerializer(KitchenPrinter.serializer())
    }
}
