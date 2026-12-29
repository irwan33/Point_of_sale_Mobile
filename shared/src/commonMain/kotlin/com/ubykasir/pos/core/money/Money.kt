package com.ubykasir.pos.core.money

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

// Port dari packages/shared/src/utils/money.ts (repo POS). Semua nilai uang Double persis seperti number
// JavaScript (kolom uang di DB Decimal(14,2), jadi bisa pecahan); dites terhadap MoneyFixtures dari kode TS aslinya.

data class OrderTotalsInput(
    val subtotal: Double,
    val discountPercent: Double,
    val serviceRate: Double,
    val taxRate: Double,
    val rounding: Double,
    /** Service fee online food yang diisi kasir; bila ada, menggantikan service toko dan tidak dikenai pajak. */
    val serviceFee: ServiceFee? = null,
    /** Ongkir Delivery (P-011a): Rupiah bulat, tidak kena diskon, layanan, maupun pajak. */
    val shippingAmount: Double = 0.0,
)

/** type: AMOUNT (Rp) atau PERCENT (% dari subtotal setelah diskon); sama dengan ServiceFee di packages/shared. */
@kotlinx.serialization.Serializable
data class ServiceFee(val type: String, val value: Double)

data class OrderTotals(
    val subtotal: Double,
    val discountAmount: Double,
    val serviceAmount: Double,
    val taxAmount: Double,
    val roundingAmount: Double,
    val total: Double,
)

/** Math.round JavaScript: .5 selalu ke atas (-2.5 -> -2), dan -0.5..-0 menjadi -0. */
internal fun jsRound(x: Double): Double {
    if (x.isNaN() || x.isInfinite()) return x
    val floored = floor(x)
    val rounded = if (x - floored >= 0.5) floored + 1.0 else floored
    return if (rounded == 0.0 && (x < 0.0 || 1.0 / x < 0.0)) -0.0 else rounded
}

fun roundTo(value: Double, step: Double): Double {
    if (step <= 0) return value
    return jsRound(value / step) * step
}

fun computeOrderTotals(input: OrderTotalsInput): OrderTotals {
    val subtotal = max(0.0, input.subtotal)
    val discountAmount = jsRound((subtotal * input.discountPercent) / 100)
    val netSubtotal = subtotal - discountAmount
    val fee = input.serviceFee
    val serviceAmount = if (fee != null) {
        jsRound(if (fee.type == "PERCENT") (netSubtotal * fee.value) / 100 else fee.value)
    } else {
        jsRound((netSubtotal * input.serviceRate) / 100)
    }
    val taxAmount = jsRound(((netSubtotal + (if (fee != null) 0.0 else serviceAmount)) * input.taxRate) / 100)
    // Ongkir titipan kurir: tidak kena diskon, layanan, atau pajak; ikut dibulatkan bersama total.
    val beforeRounding = netSubtotal + serviceAmount + taxAmount + input.shippingAmount
    val total = roundTo(beforeRounding, input.rounding)
    val roundingAmount = total - beforeRounding

    return OrderTotals(subtotal, discountAmount, serviceAmount, taxAmount, roundingAmount, total)
}

const val SHIPPING_AMOUNT_MESSAGE = "Ongkir harus Rupiah bulat"
private const val MAX_MONEY_VALUE = 1_000_000_000_000.0
private val WHOLE_RUPIAH = Regex("^(\\d+|\\d{1,3}(\\.\\d{3})+)$")

/** Isian "Ongkir (Rp)": kosong = 0; titik hanya pemisah ribuan ("12.500" = 12500); selain itu null (ditolak). */
fun parseShippingInput(input: String): Double? {
    val text = input.trim()
    if (text.isEmpty()) return 0.0
    if (!WHOLE_RUPIAH.matches(text)) return null
    return text.replace(".", "").toDoubleOrNull()?.takeIf { it <= MAX_MONEY_VALUE }
}

data class RupiahInput(val value: Long? = null, val error: String? = null)

/** parseRupiah web (lib/format.ts): harga pilihan Rupiah bulat >= 0; "12.500" = 12500, "12.5"/"12,5"/"-1"/kosong ditolak. */
fun parseRupiah(input: String): RupiahInput {
    val text = input.trim()
    if (text.isEmpty()) return RupiahInput(error = "Harga wajib diisi. Isi 0 bila gratis.")
    if (!WHOLE_RUPIAH.matches(text)) return RupiahInput(error = "Harga harus Rupiah bulat tanpa koma, desimal, atau minus. Contoh: 12.500")
    val value = text.replace(".", "").toDoubleOrNull() ?: return RupiahInput(error = "Harga terlalu besar.")
    return if (value > MAX_MONEY_VALUE) RupiahInput(error = "Harga terlalu besar.") else RupiahInput(value.toLong())
}

/** `Rp` + toLocaleString('id-ID'): pemisah ribuan titik, tanpa desimal setelah dibulatkan. */
fun formatIDR(value: Double): String {
    // shortcut: NaN/Infinity tidak ditangani (uang dari API selalu bilangan bulat); tambahkan bila sumbernya berubah.
    val rounded = jsRound(value)
    val negative = rounded < 0.0 || 1.0 / rounded < 0.0
    val digits = abs(rounded).toLong().toString()
    val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
    return "Rp${if (negative) "-" else ""}$grouped"
}

/** Harga satuan baris Kasir: harga produk + harga modifier terpilih (apps/web/app/app/pos/page.tsx, addLine). */
/** Angka ringkas kartu metode (desain ponsel Laporan): "Rp 785rb", "Rp 1,48jt". */
fun formatCompactIDR(value: Double): String {
    val sign = if (value < 0) "-" else ""
    val v = abs(value)
    val thousands = jsRound(v / 1000)
    val body = when {
        v < 1000 -> jsNumberString(jsRound(v))
        thousands < 1000 -> "${jsNumberString(thousands)}rb"
        else -> "${jsNumberString(jsRound(v / 10_000) / 100).replace('.', ',')}jt"
    }
    return "Rp $sign$body"
}

fun lineUnitPrice(price: Double, modifierPrices: List<Double>): Double =
    price + modifierPrices.fold(0.0) { total, modifierPrice -> total + modifierPrice }

/** Subtotal keranjang: jumlah harga satuan x jumlah, dijumlah berurutan dari 0 (pos/page.tsx, `subtotal`). */
fun cartSubtotal(lines: List<Pair<Double, Int>>): Double =
    lines.fold(0.0) { total, (unitPrice, quantity) -> total + unitPrice * quantity }

// Bentuk yang bisa dihasilkan input type=number di peramban: angka desimal dengan eksponen opsional.
private val NUMBER_INPUT = Regex("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?$")

/** Kolom diskon Kasir: `Math.max(0, Math.min(100, Number(input) || 0))` (pos/page.tsx). */
fun applyDiscountInput(input: String): Double {
    val parsed = if (NUMBER_INPUT.matches(input)) input.toDouble() else 0.0
    return max(0.0, kotlin.math.min(100.0, if (parsed.isNaN()) 0.0 else parsed))
}

/** `Number(value)` dari input type=number: kosong = 0, teks bukan angka = NaN. */
fun jsNumber(input: String): Double = if (input.isEmpty()) 0.0 else if (NUMBER_INPUT.matches(input)) input.toDouble() else Double.NaN

/** `Number(value)` setelah JSON.stringify: NaN dikirim sebagai null. */
fun jsonNumber(input: String): Double? = jsNumber(input).takeUnless { it.isNaN() }

/** `Number(value) || 0`. */
fun jsNumberOrZero(input: String): Double = jsNumber(input).takeUnless { it.isNaN() } ?: 0.0

/** `String(number)` JavaScript untuk angka tampilan (diskon, stok): bilangan bulat tanpa ".0". */
fun jsNumberString(value: Double): String {
    // shortcut: |angka| < 0,001 atau >= 1e7 non-bulat ditulis Kotlin dengan notasi E (JS: desimal biasa); tidak terjadi untuk diskon/stok wajar.
    return if (value == floor(value) && kotlin.math.abs(value) < 1e15) value.toLong().toString() else value.toString()
}

fun discountText(value: Double): String = jsNumberString(value)

/** Refund saat ubah item pesanan lunas (orders/page.tsx, ItemEditModal): total lama dikurangi total baru. */
fun itemEditRefund(paid: Boolean, totalBefore: Double, totalAfter: Double): Double = if (paid) totalBefore - totalAfter else 0.0

data class RevenueStats(val today: Double, val change: Double?, val best: Double, val bestPercent: Double, val average: Double)

/** Kartu omzet Beranda (home/page.tsx, RevenueOverview): perubahan dari kemarin, % hari terbaik, rata-rata transaksi. */
fun revenueStats(dailyRevenues: List<Double>, revenueToday: Double, paidCount: Int): RevenueStats {
    val today = dailyRevenues.lastOrNull() ?: revenueToday
    val yesterday = dailyRevenues.getOrNull(dailyRevenues.size - 2) ?: 0.0
    val change = if (yesterday > 0) jsRound(((today - yesterday) / yesterday) * 100) else null
    val best = (listOf(today) + dailyRevenues).fold(Double.NEGATIVE_INFINITY) { acc, value -> max(acc, value) }
    val bestPercent = if (best > 0) jsRound((today / best) * 100) else 0.0
    val average = if (paidCount > 0) jsRound(revenueToday / paidCount) else 0.0
    return RevenueStats(today, change, best, bestPercent, average)
}

// Closing harian (apps/web/app/app/reports/page.tsx dan closing-receipt.tsx).

/** Nilai input type=number: teks yang bukan angka dibaca peramban sebagai "" (null di sini). */
private fun browserNumber(input: String): Double? = if (NUMBER_INPUT.matches(input)) input.toDouble() else null

/** Laci kasir: modal awal `Number(opening) || 0`, tunai diharapkan, dan selisih bila hitung aktual diisi. */
data class CashDrawer(val opening: Double, val expected: Double, val counted: Double?, val difference: Double?)

fun cashDrawer(cashSales: Double, opening: String, counted: String): CashDrawer {
    val openingValue = browserNumber(opening)?.takeUnless { it == 0.0 || it.isNaN() } ?: 0.0
    val expected = openingValue + cashSales
    val countedValue = browserNumber(counted)
    return CashDrawer(openingValue, expected, countedValue, countedValue?.let { it - expected })
}

fun cashDifferenceLabel(difference: Double): String =
    if (difference == 0.0) "Sesuai (Rp 0)" else "${if (difference > 0) "Lebih" else "Kurang"} ${formatIDR(abs(difference))}"

/** Persen kartu metode bayar dari total penjualan. */
fun methodSharePercent(amount: Double, total: Double): Double = if (total != 0.0 && !total.isNaN()) jsRound((amount / total) * 100) else 0.0

/** Total Closing: subtotal entri ditambah penyesuaian pesanan hanya saat kategori "Semua". */
fun closingTotalAmount(amounts: List<Double>, adjustment: Double, allCategories: Boolean): Double =
    amounts.fold(0.0) { sum, amount -> sum + amount } + (if (allCategories) adjustment else 0.0)

/** Angka struk tutup kasir: `Math.round(v).toLocaleString('id-ID')`. */
fun receiptNumber(value: Double): String = formatIDR(value).removePrefix("Rp")

/** Baris "Selisih" struk: kurang ditulis dalam kurung. */
fun receiptDifference(counted: Double?, expected: Double): String = when {
    counted == null -> "-"
    counted - expected < 0 -> "(${receiptNumber(expected - counted)})"
    else -> receiptNumber(counted - expected)
}

/** `money()` Finance web: `Math.round`, ribuan id-ID, negatif dalam kurung "(Rp 1.234)". */
fun financeMoney(value: Double): String {
    val digits = abs(jsRound(value)).toLong().toString().reversed().chunked(3).joinToString(".").reversed()
    return if (value < 0) "(Rp $digits)" else "Rp $digits"
}

/** `percent()` Finance web: toLocaleString id-ID maksimal 1 desimal (pembulatan menjauhi nol). */
fun financePercent(value: Double): String {
    // shortcut: pembulatan lewat x*10 (+1e-9), bukan desimal persis Intl; beda hanya pada x,x5 yang tak terwakili biner.
    val tenths = kotlin.math.floor(abs(value) * 10 + 0.5 + 1e-9).toLong()
    val whole = (tenths / 10).toString().reversed().chunked(3).joinToString(".").reversed()
    val fraction = tenths % 10
    val sign = if (value < 0 && tenths != 0L) "-" else ""
    return "$sign$whole${if (fraction != 0L) ",$fraction" else ""}%"
}
