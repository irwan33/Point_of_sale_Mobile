package com.ubykasir.pos.print

import com.ubykasir.pos.data.ClosingCell
import com.ubykasir.pos.data.ClosingMethod
import com.ubykasir.pos.data.ClosingRow
import com.ubykasir.pos.data.DailyClosing
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.OrderItemModifierDto
import com.ubykasir.pos.data.ReceiptResponse
import com.ubykasir.pos.data.ReceiptSettings
import com.ubykasir.pos.data.ReceiptStore
import com.ubykasir.pos.data.StoreDto
import com.ubykasir.pos.ui.reports.ClosingPrint
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class EscPosTest {
    private val rule = "-".repeat(32)
    private fun r(label: String, value: String) = label + " ".repeat(32 - label.length - value.length) + value

    @Test
    fun orderReceiptFollowsReceiptViewAt32Columns() {
        val data = ReceiptResponse(
            order = OrderDto(
                orderNo = "KS-0042", createdAt = "2026-12-10T06:30:00Z", typeLabel = "Dine in", tableName = "Meja 3",
                items = listOf(
                    OrderItemDto(id = "1", name = "Café Latte Gula Aren Extra Shot", quantity = 2, lineTotal = 56_000.0),
                    OrderItemDto(id = "2", name = "Croissant", quantity = 1, lineTotal = 22_000.0),
                ),
                subtotal = 78_000.0, discountAmount = 5_000.0, taxAmount = 8_030.0, roundingAmount = -30.0, total = 81_000.0,
                paymentStatusLabel = "Lunas", paymentMethodLabel = "QRIS",
            ),
            store = ReceiptStore(name = "Kopi Sore", address = "Jl. Melati 1", city = "Bandung", phone = "0812"),
            receipt = ReceiptSettings(header = "", footer = "", showLogo = true, showAddress = true, showPhone = false),
        )
        val expected = listOf(
            PrintLine("           Kopi Sore", bold = true),
            PrintLine("          Jl. Melati 1"),
            PrintLine("            Bandung"),
            PrintLine(rule),
            PrintLine(r("No", "KS-0042")),
            PrintLine(r("Waktu", "10 Des, 06.30")),
            PrintLine(r("Layanan", "Dine in - Meja 3")),
            PrintLine(rule),
            PrintLine("2x Cafe Latte Gula Aren Rp56.000"),
            PrintLine("Extra Shot"),
            PrintLine(r("1x Croissant", "Rp22.000")),
            PrintLine(rule),
            PrintLine(r("Subtotal", "Rp78.000")),
            PrintLine(r("Diskon", "- Rp5.000")),
            PrintLine(r("Pajak", "Rp8.030")),
            PrintLine(r("Pembulatan", "Rp-30")),
            PrintLine(rule),
            PrintLine(r("Total", "Rp81.000"), bold = true),
            PrintLine(r("Bayar", "Lunas - QRIS")),
            PrintLine(rule),
            PrintLine(" Terima kasih sudah berkunjung"),
        )
        assertEquals(expected, receiptLines(data, TimeZone.UTC))
    }

    @Test
    fun orderReceiptPrintsItemNoteOnlyUnderNotedItem() {
        val data = ReceiptResponse(
            order = OrderDto(
                orderNo = "KS-0043", createdAt = "2026-12-10T06:30:00Z", typeLabel = "Bawa pulang",
                items = listOf(
                    OrderItemDto(id = "1", name = "Steak", quantity = 2, lineTotal = 100_000.0, note = "matang 😀"),
                    OrderItemDto(id = "2", name = "Teh", quantity = 1, lineTotal = 5_000.0),
                ),
                subtotal = 105_000.0, total = 105_000.0, paymentStatusLabel = "Lunas",
            ),
            store = ReceiptStore(name = "Steak Pak", address = "", city = "", phone = ""),
            receipt = null,
        )
        val lines = receiptLines(data, TimeZone.UTC).map { it.text }
        val steak = lines.indexOf(r("2x Steak", "Rp100.000"))
        assertEquals("  Catatan: matang ??", lines[steak + 1])
        assertEquals(r("1x Teh", "Rp5.000"), lines[steak + 2])
        assertEquals(1, lines.count { "Catatan" in it })
    }

    @Test
    fun orderReceiptPrintsShippingLineOnlyWhenPositive() {
        fun lines(shipping: Double) = receiptLines(
            ReceiptResponse(
                order = OrderDto(
                    orderNo = "KS-0044", createdAt = "2026-12-10T06:30:00Z", typeLabel = "Delivery",
                    items = listOf(OrderItemDto(id = "1", name = "Teh", quantity = 1, lineTotal = 50_000.0)),
                    subtotal = 50_000.0, taxAmount = 5_000.0, shippingAmount = shipping, total = 55_000.0 + shipping, paymentStatusLabel = "Lunas",
                ),
                store = ReceiptStore(name = "Warung", address = "", city = "", phone = ""),
                receipt = null,
            ),
            TimeZone.UTC,
        ).map { it.text }
        val withShipping = lines(12_500.0)
        assertEquals(withShipping.indexOf(r("Pajak", "Rp5.000")) + 1, withShipping.indexOf(r("Ongkir", "Rp12.500")))
        assertEquals(0, lines(0.0).count { "Ongkir" in it })
    }

    @Test
    fun orderReceiptGroupsChoicesUnderItemIncludingZeroPrice() {
        val mods = listOf(
            OrderItemModifierDto(name = "Black pepper", groupName = "Saus steak"),
            OrderItemModifierDto(name = "SP", groupName = "Sambal"),
            OrderItemModifierDto(name = "P", groupName = "Sambal"),
            OrderItemModifierDto(name = "Upgrade saus", price = 7_000.0),
        )
        val data = ReceiptResponse(
            order = OrderDto(
                orderNo = "KS-0044", createdAt = "2026-12-10T06:30:00Z", typeLabel = "Bawa pulang",
                items = listOf(OrderItemDto(id = "1", name = "Steak", quantity = 2, lineTotal = 174_000.0, note = "matang", modifiers = mods)),
                subtotal = 174_000.0, total = 174_000.0, paymentStatusLabel = "Lunas",
            ),
            store = ReceiptStore(name = "Steak Pak", address = "", city = "", phone = ""),
            receipt = null,
        )
        val lines = receiptLines(data, TimeZone.UTC).map { it.text }
        val steak = lines.indexOf(r("2x Steak", "Rp174.000"))
        assertEquals(
            listOf("  Saus steak: Black pepper", "  Sambal: SP, P", "  + Upgrade saus", "  Catatan: matang"),
            lines.subList(steak + 1, steak + 5),
        )
        val ticket = kitchenLines("Dapur", data.order, data.order.items, TimeZone.UTC).map { it.text }
        val item = ticket.indexOf("2x Steak")
        assertEquals(listOf("  Saus steak: Black pepper", "  Sambal: SP, P", "  + Upgrade saus"), ticket.subList(item + 1, item + 4))
    }

    @Test
    fun closingReceiptFollowsClosingReceiptTsx() {
        val data = DailyClosing(
            totalAmount = 132_000.0, transactions = 3, unpaidCount = 1, firstOrderAt = "2026-12-10T01:05:00Z", items = 5.0,
            methods = listOf(ClosingMethod("QRIS", "QRIS", 100_000.0), ClosingMethod("CASH", "Tunai", 32_000.0)),
            rows = listOf(
                ClosingRow(name = "Spanish Latte", category = "Coffee", quantity = 3.0, cells = mapOf("QRIS" to ClosingCell(96_000.0, 3.0))),
                ClosingRow(name = "Americano", category = "Coffee", quantity = 1.0),
                ClosingRow(name = "Brownies", category = "Bakery", quantity = 1.0),
            ),
        )
        val job = ClosingPrint(data, StoreDto(name = "Kopi Sore", city = "Bandung"), "Rina", 100_000.0, 131_500.0, "2026-12-10T14:20:00Z")
        val expected = listOf(
            PrintLine("           Kopi Sore", bold = true),
            PrintLine("            Bandung"),
            PrintLine(rule),
            PrintLine("      LAPORAN TUTUP KASIR", bold = true),
            PrintLine("      TRANSAKSI PENJUALAN", bold = true),
            PrintLine("Kasir      : Rina"),
            PrintLine("Waktu Buka : 10 Des 2026, 01:05"),
            PrintLine("Waktu Tutup: 10 Des 2026, 14:20"),
            PrintLine(rule),
            PrintLine(r("Modal Awal", "100.000")),
            PrintLine(rule),
            PrintLine(r("QRIS", "100.000")),
            PrintLine(r("Tunai", "32.000")),
            PrintLine(r("Total Penerimaan", "132.000"), bold = true),
            PrintLine(rule),
            PrintLine(r("Saldo Akhir", "232.000"), bold = true),
            PrintLine(rule),
            PrintLine(r("Transaksi Selesai", "3")),
            PrintLine(r("Transaksi Belum Terbayar", "1")),
            PrintLine(rule),
            PrintLine(r("Total Tunai Sistem", "132.000")),
            PrintLine(r("Total Tunai Aktual", "131.500")),
            PrintLine(r("Selisih", "(500)"), bold = true),
            PrintLine("=".repeat(32)),
            PrintLine("      LAPORAN TUTUP KASIR", bold = true),
            PrintLine("         PENJUALAN MENU", bold = true),
            PrintLine("Kasir      : Rina"),
            PrintLine("Waktu Buka : 10 Des 2026, 01:05"),
            PrintLine("Waktu Tutup: 10 Des 2026, 14:20"),
            PrintLine(rule),
            PrintLine("Produk Terjual"),
            PrintLine(r("[BAKERY]", "1"), bold = true),
            PrintLine(r("Brownies", "1")),
            PrintLine(r("[COFFEE]", "4"), bold = true),
            PrintLine(r("Americano", "1")),
            PrintLine(r("Spanish Latte", "3")),
            PrintLine(rule),
            PrintLine(r("Total Item", "5"), bold = true),
        )
        assertEquals(expected, closingLines(job, TimeZone.UTC))
    }

    @Test
    fun encodesInitBoldAndAsciiOnly() {
        val bytes = escPos(listOf(PrintLine("Tot", bold = true), PrintLine("é·×−€")))
        val expected = byteArrayOf(0x1B, 0x40) +
            byteArrayOf(0x1B, 0x45, 1) + "Tot".encodeToByteArray() + byteArrayOf(0x1B, 0x45, 0, 0x0A) +
            "e-x-?".encodeToByteArray() + byteArrayOf(0x0A) +
            byteArrayOf(0x0A, 0x0A, 0x0A)
        assertContentEquals(expected, bytes)
    }

    @Test
    fun longWordsAreCutAndValueStaysOnFirstLine() {
        assertEquals(
            listOf("ABCDEFGHIJKLMNOPQRSTUVWX Rp1.000", "YZ"),
            row("ABCDEFGHIJKLMNOPQRSTUVWXYZ", "Rp1.000"),
        )
    }
}
