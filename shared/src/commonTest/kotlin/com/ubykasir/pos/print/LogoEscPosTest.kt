package com.ubykasir.pos.print

import com.ubykasir.pos.data.ReceiptResponse
import com.ubykasir.pos.data.ReceiptSettings
import com.ubykasir.pos.data.ReceiptStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogoEscPosTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    // Header: ESC a 1, GS v 0 0 xL xH yL yH; ekor: LF, ESC a 0.
    @Test
    fun blackLeftHalfBecomesSetBitsAndWhiteStaysZero() {
        val w = 16
        val h = 8
        val out = logoEscPos(IntArray(w * h) { if (it % w < 8) black else white }, w, h, maxWidth = 16, maxHeight = 8)!!
        assertEquals(listOf(0x1B, 0x61, 1, 0x1D, 0x76, 0x30, 0), out.take(7).map { it.toInt() })
        assertEquals(2, out[7].toInt()) // 16 titik = 2 byte per baris
        assertEquals(0, out[8].toInt())
        assertEquals(8, out[9].toInt()) // tinggi
        assertEquals(0, out[10].toInt())
        val data = out.drop(11).dropLast(4)
        assertEquals(16, data.size)
        data.chunked(2).forEach { assertEquals(listOf(0xFF, 0x00), it.map { b -> b.toInt() and 0xFF }) }
        assertEquals(listOf(0x0A, 0x1B, 0x61, 0), out.takeLast(4).map { it.toInt() })
    }

    @Test
    fun transparentPixelsPrintAsWhite() {
        val out = logoEscPos(IntArray(8 * 8) { 0x00000000 }, 8, 8, maxWidth = 8, maxHeight = 8)!!
        assertTrue(out.drop(11).dropLast(4).all { it.toInt() == 0 })
    }

    @Test
    fun wideImageIsShrunkToPaperWidthInWholeBytes() {
        val out = logoEscPos(IntArray(1000 * 200) { black }, 1000, 200)!!
        assertEquals(48, out[7].toInt() and 0xFF) // 384 titik
        assertEquals(76, out[9].toInt() and 0xFF) // 200 * 384/1000 = 76 baris (< batas tinggi 160)
        assertEquals(11 + 48 * 76 + 4, out.size)
    }

    @Test
    fun tallImageIsLimitedByHeight() {
        val out = logoEscPos(IntArray(100 * 400) { black }, 100, 400)!!
        assertEquals(160, out[9].toInt() and 0xFF)
        assertTrue((out[7].toInt() and 0xFF) * 8 <= 40) // 100 * 160/400 = 40 titik
    }

    @Test
    fun invalidInputGivesNull() {
        assertNull(logoEscPos(IntArray(4), 0, 2))
        assertNull(logoEscPos(IntArray(3), 2, 2))
    }

    @Test
    fun escPosPutsLogoRightAfterResetAndKeepsTextUnchanged() {
        val plain = escPos(listOf(PrintLine("Halo")))
        val logo = byteArrayOf(9, 9, 9)
        val withLogo = escPos(listOf(PrintLine("Halo")), logo)
        assertEquals(plain.take(2) + logo.toList() + plain.drop(2), withLogo.toList())
    }

    private fun receipt(showLogo: Boolean, logoUrl: String?) =
        ReceiptResponse(store = ReceiptStore(logoUrl = logoUrl), receipt = ReceiptSettings(showLogo = showLogo))

    @Test
    fun receiptLogoOnlyFetchesWhenEnabledAndPresentAndSurvivesFailures() = runTest {
        var fetched = 0
        val png = suspend { url: String -> fetched++; byteArrayOf(1, 2, 3) }
        assertNull(receiptLogo(receipt(false, "/x.png"), png))
        assertNull(receiptLogo(receipt(true, null), png))
        assertNull(receiptLogo(receipt(true, ""), png))
        assertEquals(0, fetched)
        // Unduhan gagal atau gambar rusak: struk tetap jalan tanpa logo.
        assertNull(receiptLogo(receipt(true, "/x.png")) { throw RuntimeException("offline") })
        assertNull(receiptLogo(receipt(true, "/x.png"), png))
        assertEquals(1, fetched)
    }
}
