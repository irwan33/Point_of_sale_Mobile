package com.ubykasir.pos.print

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCharacteristic
import platform.CoreBluetooth.CBCharacteristicPropertyWrite
import platform.CoreBluetooth.CBCharacteristicPropertyWriteWithoutResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithoutResponse
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.CoreBluetooth.CBPeripheral
import platform.CoreBluetooth.CBPeripheralDelegateProtocol
import platform.CoreBluetooth.CBService
import platform.CoreBluetooth.CBUUID
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSNumber
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.darwin.NSObject
import kotlin.time.Duration.Companion.seconds

/** UUID layanan printer thermal BLE yang sama dengan bluetooth-printer-card.tsx. */
private val PRINTER_SERVICES = listOf(
    "000018f0-0000-1000-8000-00805f9b34fb",
    "0000ff00-0000-1000-8000-00805f9b34fb",
    "e7810a71-73ae-499d-8c15-faa9aef0c3f2",
).map { CBUUID.UUIDWithString(it) }

/**
 * Printer thermal lewat BLE (iOS tidak mengizinkan SPP tanpa MFi).
 * Butuh NSBluetoothAlwaysUsageDescription di Info.plist proyek Xcode.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosPrinters : Printers {
    override val pairHint = "Tidak ada printer BLE terdeteksi. Nyalakan printer dan Bluetooth iPhone/iPad, dekatkan printer, lalu ketuk Muat ulang."

    private val ble = Ble()

    override suspend fun list(): List<PrinterDevice> {
        ble.awaitReady()
        return ble.scan()
    }

    override suspend fun send(id: String, bytes: ByteArray) {
        ble.awaitReady()
        val peripheral = ble.peripheral(id) ?: throw PrinterException("Printer tidak ditemukan. Ketuk Ganti lalu pilih ulang printer.")
        val name = peripheral.name ?: "printer"
        try {
            withTimeout(15.seconds) {
                val characteristic = ble.connect(peripheral)
                val type = if (characteristic.properties and CBCharacteristicPropertyWriteWithoutResponse != 0uL) CBCharacteristicWriteWithoutResponse else CBCharacteristicWriteWithResponse
                val chunk = peripheral.maximumWriteValueLengthForType(type).toInt().coerceIn(20, 180)
                bytes.toList().chunked(chunk).forEach { part ->
                    val array = part.toByteArray()
                    val data = array.usePinned { NSData.create(bytes = it.addressOf(0), length = array.size.toULong()) }
                    peripheral.writeValue(data, characteristic, type)
                    // shortcut: jeda tetap antar potongan, bukan menunggu peripheralIsReadyToSendWriteWithoutResponse; ganti bila struk terpotong.
                    delay(30)
                }
                delay(500)
            }
        } catch (error: PrinterException) {
            throw error
        } catch (_: Exception) {
            throw PrinterException("Gagal terhubung ke $name. Pastikan printer menyala, berkertas, dan dekat dengan perangkat.")
        } finally {
            ble.disconnect(peripheral)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class Ble : NSObject(), CBCentralManagerDelegateProtocol, CBPeripheralDelegateProtocol {
    private val central = CBCentralManager(this, null)
    private val found = linkedMapOf<String, CBPeripheral>()
    private var ready = CompletableDeferred<Unit>()
    private var connected: CompletableDeferred<Unit>? = null
    private var writable: CompletableDeferred<CBCharacteristic>? = null
    private var pendingServices = 0

    suspend fun awaitReady() = withTimeout(5.seconds) { ready.await() }

    suspend fun scan(): List<PrinterDevice> {
        found.clear()
        // Web memakai acceptAllDevices: banyak printer tidak mengiklankan UUID layanannya.
        central.scanForPeripheralsWithServices(null, null)
        delay(4_000)
        central.stopScan()
        return found.values.filter { !it.name.isNullOrEmpty() }.map { PrinterDevice(it.identifier.UUIDString, it.name!!) }
    }

    fun peripheral(id: String): CBPeripheral? = found[id] ?: NSUUID(uUIDString = id).let { uuid ->
        central.retrievePeripheralsWithIdentifiers(listOf(uuid)).firstOrNull() as? CBPeripheral
    }

    suspend fun connect(peripheral: CBPeripheral): CBCharacteristic {
        val link = CompletableDeferred<Unit>().also { connected = it }
        val target = CompletableDeferred<CBCharacteristic>().also { writable = it }
        peripheral.delegate = this
        central.connectPeripheral(peripheral, null)
        link.await()
        peripheral.discoverServices(PRINTER_SERVICES)
        return target.await()
    }

    fun disconnect(peripheral: CBPeripheral) {
        connected = null
        writable = null
        central.cancelPeripheralConnection(peripheral)
    }

    override fun centralManagerDidUpdateState(central: CBCentralManager) {
        when (central.state) {
            CBManagerStatePoweredOn -> settle(null)
            CBManagerStatePoweredOff -> settle("Bluetooth mati. Nyalakan Bluetooth lalu coba lagi.")
            CBManagerStateUnauthorized -> settle("Izin Bluetooth ditolak. Izinkan di Pengaturan > Privasi > Bluetooth.")
            CBManagerStateUnsupported -> settle("Perangkat ini tidak mendukung Bluetooth LE.")
            else -> return
        }
    }

    /** Status pertama menyelesaikan penunggu awal; perubahan berikutnya (mis. Bluetooth dimatikan) mengganti statusnya. */
    private fun settle(error: String?) {
        val next = if (ready.isCompleted) CompletableDeferred<Unit>().also { ready = it } else ready
        if (error == null) next.complete(Unit) else next.completeExceptionally(PrinterException(error))
    }

    override fun centralManager(central: CBCentralManager, didDiscoverPeripheral: CBPeripheral, advertisementData: Map<Any?, *>, RSSI: NSNumber) {
        found[didDiscoverPeripheral.identifier.UUIDString] = didDiscoverPeripheral
    }

    override fun centralManager(central: CBCentralManager, didConnectPeripheral: CBPeripheral) {
        connected?.complete(Unit)
    }

    @ObjCSignatureOverride
    override fun centralManager(central: CBCentralManager, didFailToConnectPeripheral: CBPeripheral, error: NSError?) {
        connected?.completeExceptionally(PrinterException("Gagal terhubung ke printer."))
    }

    override fun peripheral(peripheral: CBPeripheral, didDiscoverServices: NSError?) {
        val services = peripheral.services.orEmpty().filterIsInstance<CBService>()
        if (services.isEmpty()) {
            writable?.completeExceptionally(PrinterException("Perangkat ini bukan printer struk yang didukung."))
            return
        }
        pendingServices = services.size
        services.forEach { peripheral.discoverCharacteristics(null, it) }
    }

    override fun peripheral(peripheral: CBPeripheral, didDiscoverCharacteristicsForService: CBService, error: NSError?) {
        val writableProps = CBCharacteristicPropertyWrite or CBCharacteristicPropertyWriteWithoutResponse
        didDiscoverCharacteristicsForService.characteristics.orEmpty().filterIsInstance<CBCharacteristic>()
            .firstOrNull { it.properties and writableProps != 0uL }
            ?.let { writable?.complete(it); return }
        if (--pendingServices <= 0) writable?.completeExceptionally(PrinterException("Perangkat ini bukan printer struk yang didukung."))
    }
}
