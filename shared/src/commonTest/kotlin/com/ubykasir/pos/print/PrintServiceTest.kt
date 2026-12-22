package com.ubykasir.pos.print

import com.ubykasir.pos.data.createPreferences
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PrintServiceTest {
    private class FakePrinters : Printers {
        val sent = mutableListOf<Pair<String, ByteArray>>()
        var fail: String? = null
        override val pairHint = "pasangkan dulu"
        override suspend fun list() = listOf(PrinterDevice("AA:BB", "RPP02N"), PrinterDevice("CC:DD", "Speaker"))
        override suspend fun send(id: String, bytes: ByteArray) {
            fail?.let { throw PrinterException(it) }
            sent += id to bytes
        }
    }

    private fun path() = (okio.FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "print-${kotlin.random.Random.nextLong()}.preferences_pb").toString()

    @Test
    fun printWithoutPrinterOpensPickerThenPrintsAfterChoosingAndRemembers() = runTest {
        val printers = FakePrinters()
        val toasts = Toasts()
        val shown = mutableListOf<Pair<String, ToastTone>>()
        val collector = launch { toasts.events.collect { shown += it.message to it.tone } }
        val path = path()
        val prefs = createPreferences(path, backgroundScope)
        val service = PrintService(printers, prefs, toasts, this)
        advanceUntilIdle()
        assertNull(service.state.value.selected)

        service.print(byteArrayOf(1, 2))
        advanceUntilIdle()
        assertTrue(service.state.value.picking)
        assertEquals(listOf("RPP02N", "Speaker"), service.state.value.devices?.map { it.name })
        assertTrue(printers.sent.isEmpty())

        service.select(PrinterDevice("AA:BB", "RPP02N"))
        advanceUntilIdle()
        assertFalse(service.state.value.picking)
        assertEquals("AA:BB", printers.sent.single().first)
        assertContentEquals(byteArrayOf(1, 2), printers.sent.single().second)
        assertEquals("Struk dikirim ke printer RPP02N." to ToastTone.SUCCESS, shown.last())

        // Pilihan tersimpan: layanan baru (mis. setelah aplikasi dibuka ulang) langsung memakai printer yang sama.
        val again = PrintService(printers, prefs, toasts, this)
        advanceUntilIdle()
        assertEquals(PrinterDevice("AA:BB", "RPP02N"), again.state.value.selected)
        again.print(byteArrayOf(3))
        advanceUntilIdle()
        assertEquals(2, printers.sent.size)
        assertFalse(again.state.value.picking)

        printers.fail = "Gagal terhubung ke printer."
        again.print(byteArrayOf(4))
        advanceUntilIdle()
        assertEquals("Gagal terhubung ke printer." to ToastTone.ERROR, shown.last())
        assertFalse(again.state.value.printing)

        // Tutup pemilih tanpa memilih: cetakan tertunda dibuang.
        val fresh = PrintService(printers, createPreferences(path(), backgroundScope), toasts, this)
        advanceUntilIdle()
        fresh.print(byteArrayOf(5))
        advanceUntilIdle()
        fresh.closePicker()
        fresh.select(PrinterDevice("CC:DD", "Speaker"))
        advanceUntilIdle()
        assertEquals(2, printers.sent.size)
        collector.cancel()
    }
}
