package com.ubykasir.pos.print

import com.ubykasir.pos.core.format.formatDateTime
import com.ubykasir.pos.core.format.formatStamp
import com.ubykasir.pos.core.money.formatIDR
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.core.money.receiptDifference
import com.ubykasir.pos.core.money.receiptNumber
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.ReceiptResponse
import com.ubykasir.pos.data.modifierLabels
import com.ubykasir.pos.ui.reports.ClosingPrint
import com.ubykasir.pos.ui.reports.receiptGroups
import kotlinx.datetime.TimeZone

/** Kertas thermal 58 mm (globals.css `.print-receipt { width: 58mm }`): 32 karakter font A. */
const val COLUMNS = 32

data class PrintLine(val text: String, val bold: Boolean = false)

private val TRANSLIT = mapOf(
    '×' to "x", '−' to "-", '·' to "-", '–' to "-", '—' to "-", '‘' to "'", '’' to "'", '“' to "\"", '”' to "\"",
    'á' to "a", 'à' to "a", 'â' to "a", 'ä' to "a", 'ã' to "a", 'é' to "e", 'è' to "e", 'ê' to "e", 'ë' to "e",
    'í' to "i", 'ì' to "i", 'î' to "i", 'ï' to "i", 'ó' to "o", 'ò' to "o", 'ô' to "o", 'ö' to "o", 'õ' to "o",
    'ú' to "u", 'ù' to "u", 'û' to "u", 'ü' to "u", 'ñ' to "n", 'ç' to "c",
    'Á' to "A", 'À' to "A", 'É' to "E", 'È' to "E", 'Í' to "I", 'Ó' to "O", 'Ú' to "U", 'Ñ' to "N", 'Ç' to "C",
)

/** Hanya ASCII yang dikirim: code page tiap printer murah berbeda-beda. */
fun printable(text: String): String = buildString {
    text.forEach { c -> append(if (c.code in 0x20..0x7E) c.toString() else TRANSLIT[c] ?: "?") }
}

/** Pecah per kata ke lebar tertentu; kata yang lebih panjang dipotong. */
private fun wrap(text: String, width: Int): List<String> {
    val lines = mutableListOf<String>()
    var current = ""
    text.split(' ').filter { it.isNotEmpty() }.forEach { word ->
        var rest = word
        while (rest.isNotEmpty()) {
            val joined = if (current.isEmpty()) rest else "$current $rest"
            when {
                joined.length <= width -> { current = joined; rest = "" }
                current.isNotEmpty() -> { lines += current; current = "" }
                else -> { lines += rest.take(width); rest = rest.drop(width) }
            }
        }
    }
    if (current.isNotEmpty() || lines.isEmpty()) lines += current
    return lines
}

/** `flex justify-between`: label kiri (dibungkus), nilai rata kanan di baris pertama. */
fun row(label: String, value: String): List<String> {
    val l = printable(label)
    val v = printable(value).take(COLUMNS)
    val parts = wrap(l, (COLUMNS - v.length - 1).coerceAtLeast(1))
    return listOf(parts.first() + " ".repeat(COLUMNS - parts.first().length - v.length) + v) + parts.drop(1)
}

private fun centered(text: String) = wrap(printable(text), COLUMNS).map { " ".repeat((COLUMNS - it.length) / 2) + it }

private class Lines {
    val all = mutableListOf<PrintLine>()
    // Elemen kosong di web tidak memakan tinggi.
    fun center(text: String, bold: Boolean = false) { if (text.isNotBlank()) centered(text).forEach { all += PrintLine(it, bold) } }
    fun row(label: String, value: String, bold: Boolean = false) = com.ubykasir.pos.print.row(label, value).forEach { all += PrintLine(it, bold) }
    fun text(text: String) = printable(text).let { if (it.length <= COLUMNS) listOf(it) else wrap(it, COLUMNS) }.forEach { all += PrintLine(it) }
    fun rule(char: Char = '-') { all += PrintLine(char.toString().repeat(COLUMNS)) }
}

/** receipt-view.tsx. */
fun receiptLines(data: ReceiptResponse, zone: TimeZone = TimeZone.currentSystemDefault()): List<PrintLine> = Lines().apply {
    val order = data.order
    val store = data.store
    val receipt = data.receipt
    center(store.name, bold = true)
    if (receipt?.showAddress ?: true) { center(store.address); center(store.city) }
    if (receipt?.showPhone ?: true) center(store.phone)
    receipt?.header?.takeIf { it.isNotEmpty() }?.let { center(it) }
    rule()
    row("No", order.orderNo)
    row("Waktu", formatDateTime(order.createdAt, zone))
    row("Layanan", order.typeLabel + (order.tableName?.let { " · $it" } ?: ""))
    rule()
    order.items.forEach {
        row("${it.quantity}× ${it.name}", formatIDR(it.lineTotal))
        // P-010c: pilihan (termasuk Rp0) menjelaskan selisih harga baris.
        modifierLabels(it.modifiers, "+ ").forEach { label -> text("  $label") }
        if (it.note.isNotBlank()) text("  Catatan: ${it.note}")
    }
    rule()
    row("Subtotal", formatIDR(order.subtotal))
    if (order.discountAmount > 0) row("Diskon", "− ${formatIDR(order.discountAmount)}")
    if (order.serviceAmount > 0) row(if (order.type == "ONLINE") "Service fee" else "Layanan", formatIDR(order.serviceAmount))
    if (order.taxAmount > 0) row("Pajak", formatIDR(order.taxAmount))
    if (order.shippingAmount > 0) row("Ongkir", formatIDR(order.shippingAmount))
    if (order.roundingAmount != 0.0) row("Pembulatan", formatIDR(order.roundingAmount))
    rule()
    row("Total", formatIDR(order.total), bold = true)
    row("Bayar", order.paymentStatusLabel + (order.paymentMethodLabel?.let { " · $it" } ?: ""))
    rule()
    center(receipt?.footer?.takeIf { it.isNotEmpty() } ?: "Terima kasih sudah berkunjung")
}.all

/** Item pesanan per printer dapur menurut kategori produk; printer tanpa perangkat atau tanpa item dilewati. */
fun kitchenTickets(order: OrderDto, categoryOf: (productId: String) -> String?, kitchens: List<KitchenPrinter>): List<Pair<KitchenPrinter, List<OrderItemDto>>> =
    kitchens.filter { it.printer != null }.mapNotNull { kitchen ->
        val items = order.items.filter { item -> item.productId?.let(categoryOf) in kitchen.categoryIds }
        if (items.isEmpty()) null else kitchen to items
    }

/** Tiket dapur: item, add-on, dan catatan tanpa harga. */
fun kitchenLines(title: String, order: OrderDto, items: List<OrderItemDto>, zone: TimeZone = TimeZone.currentSystemDefault()): List<PrintLine> = Lines().apply {
    center(title.uppercase(), bold = true)
    rule()
    row("No", order.orderNo)
    row("Waktu", formatDateTime(order.createdAt, zone))
    row("Layanan", order.typeLabel + (order.tableName?.let { " · $it" } ?: ""))
    rule()
    items.forEach { item ->
        wrap(printable("${item.quantity}x ${item.name}"), COLUMNS).forEach { all += PrintLine(it, bold = true) }
        modifierLabels(item.modifiers, "+ ").forEach { text("  $it") }
        if (item.note.isNotBlank()) text("  Catatan: ${item.note}")
    }
    if (order.note.isNotBlank()) { rule(); text("Catatan: ${order.note}") }
}.all

/** closing-receipt.tsx "Laporan Tutup Kasir". */
fun closingLines(job: ClosingPrint, zone: TimeZone = TimeZone.currentSystemDefault()): List<PrintLine> = Lines().apply {
    val data = job.data
    val cash = data.methods.firstOrNull { it.method == "CASH" }?.amount ?: 0.0
    val expected = job.opening + cash
    val opened = data.firstOrderAt?.let { formatStamp(it, zone) } ?: "-"
    fun header(title: String) {
        center("LAPORAN TUTUP KASIR", bold = true)
        center(title, bold = true)
        listOf("Kasir" to job.cashier, "Waktu Buka" to opened, "Waktu Tutup" to formatStamp(job.printedAt, zone)).forEach { (label, value) ->
            text(label.padEnd(11) + ": " + value)
        }
    }
    job.store?.let { store ->
        center(store.name, bold = true)
        listOf(store.address, store.city, store.phone).filter { it.isNotEmpty() }.forEach { center(it) }
    }
    rule()
    header("TRANSAKSI PENJUALAN")
    rule()
    row("Modal Awal", receiptNumber(job.opening))
    rule()
    data.methods.forEach { row(it.label, receiptNumber(it.amount)) }
    row("Total Penerimaan", receiptNumber(data.totalAmount), bold = true)
    rule()
    row("Saldo Akhir", receiptNumber(job.opening + data.totalAmount), bold = true)
    rule()
    row("Transaksi Selesai", "${data.transactions}")
    row("Transaksi Belum Terbayar", "${data.unpaidCount}")
    rule()
    row("Total Tunai Sistem", receiptNumber(expected))
    row("Total Tunai Aktual", job.counted?.let(::receiptNumber) ?: "-")
    row("Selisih", receiptDifference(job.counted, expected), bold = true)
    rule('=')
    header("PENJUALAN MENU")
    rule()
    text("Produk Terjual")
    val groups = receiptGroups(data.rows)
    if (groups.isEmpty()) text("-")
    groups.forEach { group ->
        row("[${group.category.uppercase()}]", jsNumberString(group.quantity), bold = true)
        group.rows.forEach { row(it.name, jsNumberString(it.quantity)) }
    }
    rule()
    row("Total Item", jsNumberString(data.items), bold = true)
}.all

/** ESC @ (reset), logo raster bila ada, ESC E n (tebal), LF per baris, lalu 3 LF agar struk keluar dari pemotong. */
fun escPos(lines: List<PrintLine>, logo: ByteArray? = null): ByteArray {
    val out = mutableListOf<Byte>()
    fun bytes(vararg b: Int) = b.forEach { out += it.toByte() }
    bytes(0x1B, 0x40)
    logo?.let { out += it.toList() } // dari logoEscPos: sudah rata tengah dan kembali rata kiri
    lines.forEach { line ->
        if (line.bold) bytes(0x1B, 0x45, 1)
        out += printable(line.text).encodeToByteArray().toList()
        if (line.bold) bytes(0x1B, 0x45, 0)
        bytes(0x0A)
    }
    bytes(0x0A, 0x0A, 0x0A)
    return out.toByteArray()
}
