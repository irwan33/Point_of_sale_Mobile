package com.ubykasir.pos.print

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/** Diisi MainActivity: meminta izin runtime lalu mengembalikan apakah diberikan. */
object BluetoothPermission {
    var request: (suspend (String) -> Boolean)? = null
}

/** Printer thermal lewat Bluetooth Classic (profil SPP); printer dipasangkan dulu di Pengaturan Bluetooth Android. */
@SuppressLint("MissingPermission") // izin diperiksa di ensurePermission()
class AndroidPrinters(private val context: Context) : Printers {
    override val pairHint = "Belum ada perangkat Bluetooth yang dipasangkan. Nyalakan printer, pasangkan di Pengaturan > Bluetooth HP, lalu ketuk Muat ulang."

    private suspend fun adapter(): BluetoothAdapter {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            val granted = BluetoothPermission.request?.invoke(Manifest.permission.BLUETOOTH_CONNECT) ?: false
            if (!granted) throw PrinterException("Izin Perangkat sekitar (Bluetooth) ditolak. Izinkan di Pengaturan aplikasi untuk mencetak.")
        }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: throw PrinterException("Perangkat ini tidak punya Bluetooth.")
        if (!adapter.isEnabled) throw PrinterException("Bluetooth mati. Nyalakan Bluetooth lalu coba lagi.")
        return adapter
    }

    override suspend fun list(): List<PrinterDevice> {
        val adapter = adapter()
        return withContext(Dispatchers.IO) {
            adapter.bondedDevices.orEmpty().map { PrinterDevice(it.address, it.name ?: it.address) }.sortedBy { it.name.lowercase() }
        }
    }

    override suspend fun send(id: String, bytes: ByteArray) {
        val adapter = adapter()
        withContext(Dispatchers.IO) {
            val device = try {
                adapter.getRemoteDevice(id)
            } catch (_: IllegalArgumentException) {
                throw PrinterException("Alamat printer tidak valid. Pilih ulang printer.")
            }
            try {
                device.createRfcommSocketToServiceRecord(SPP).use { socket ->
                    socket.connect()
                    socket.outputStream.write(bytes)
                    socket.outputStream.flush()
                    // shortcut: jeda tetap agar printer selesai menerima sebelum soket ditutup; ganti dengan status printer bila ada keluhan struk terpotong.
                    delay(500L + bytes.size / 2)
                }
            } catch (_: IOException) {
                throw PrinterException("Gagal terhubung ke ${device.name ?: "printer"}. Pastikan printer menyala, berkertas, dan dekat dengan HP.")
            }
        }
    }

    private companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
