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

data class PrinterDevice(val id: String, val name: String)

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
        }
    }

    fun openPicker() {
        _state.update { it.copy(picking = true) }
        refreshDevices()
    }

    fun closePicker() {
        pending = null
        _state.update { it.copy(picking = false) }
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
    }
}
