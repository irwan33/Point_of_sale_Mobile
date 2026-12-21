package com.ubykasir.pos.core.money

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

// Port dari packages/shared/src/utils/money.ts (repo POS). Hitungan memakai Double persis seperti
// JavaScript agar hasilnya identik; dites terhadap MoneyFixtures yang dibuat dari kode TS aslinya.

data class OrderTotalsInput(
    val subtotal: Long,
    val discountPercent: Double,
    val serviceRate: Double,
    val taxRate: Double,
    val rounding: Long,
)

data class OrderTotals(
    val subtotal: Long,
    val discountAmount: Long,
    val serviceAmount: Long,
    val taxAmount: Long,
    val roundingAmount: Long,
    val total: Long,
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
    val subtotal = max(0.0, input.subtotal.toDouble())
    val discountAmount = jsRound((subtotal * input.discountPercent) / 100)
    val netSubtotal = subtotal - discountAmount
    val serviceAmount = jsRound((netSubtotal * input.serviceRate) / 100)
    val taxAmount = jsRound(((netSubtotal + serviceAmount) * input.taxRate) / 100)
    val beforeRounding = netSubtotal + serviceAmount + taxAmount
    val total = roundTo(beforeRounding, input.rounding.toDouble())
    val roundingAmount = total - beforeRounding

    return OrderTotals(
        subtotal = subtotal.toLong(),
        discountAmount = discountAmount.toLong(),
        serviceAmount = serviceAmount.toLong(),
        taxAmount = taxAmount.toLong(),
        roundingAmount = roundingAmount.toLong(),
        total = total.toLong(),
    )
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

fun formatIDR(value: Long): String = formatIDR(value.toDouble())

/** Harga satuan baris Kasir: harga produk + harga modifier terpilih (apps/web/app/app/pos/page.tsx, addLine). */
fun lineUnitPrice(price: Long, modifierPrices: List<Long>): Long = price + modifierPrices.sum()

/** Subtotal keranjang: jumlah harga satuan x jumlah (pos/page.tsx, `subtotal`). */
fun cartSubtotal(lines: List<Pair<Long, Int>>): Long = lines.sumOf { (unitPrice, quantity) -> unitPrice * quantity }
