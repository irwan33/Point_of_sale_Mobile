package com.ubykasir.pos.core.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Semua harapan berasal dari MoneyFixtures (keluaran money.ts asli), bukan dihitung ulang di sini.
class MoneyTest {
    @Test
    fun computeOrderTotalsMatchesWeb() {
        MoneyFixtures.totals.forEachIndexed { index, (input, expected) ->
            val actual = computeOrderTotals(
                OrderTotalsInput(
                    subtotal = input[0].toLong(),
                    discountPercent = input[1],
                    serviceRate = input[2],
                    taxRate = input[3],
                    rounding = input[4].toLong(),
                ),
            )
            val actualValues = listOf(
                actual.subtotal, actual.discountAmount, actual.serviceAmount,
                actual.taxAmount, actual.roundingAmount, actual.total,
            )
            expected.forEach { assertTrue(it == kotlin.math.floor(it), "fixture $index bukan bilangan bulat") }
            assertEquals(expected.map { it.toLong() }, actualValues, "kasus totals #$index input=${input.toList()}")
        }
    }

    @Test
    fun roundToMatchesWeb() {
        MoneyFixtures.roundTo.forEachIndexed { index, (value, step, expected) ->
            assertSameDouble(expected, roundTo(value, step), "kasus roundTo #$index ($value, $step)")
        }
    }

    @Test
    fun formatIdrMatchesWeb() {
        MoneyFixtures.formatIDR.forEach { (value, expected) ->
            assertEquals(expected, formatIDR(value), "formatIDR($value)")
        }
        assertEquals("Rp22.000", formatIDR(22_000L))
    }

    @Test
    fun cartLinePricesMatchWeb() {
        MoneyFixtures.cart.forEachIndexed { index, case ->
            val unitPrices = case.lines.map { lineUnitPrice(it.price, it.modifierPrices) }
            assertEquals(case.unitPrices, unitPrices, "harga satuan kasus #$index")
            val subtotal = cartSubtotal(case.lines.mapIndexed { i, line -> unitPrices[i] to line.quantity })
            assertEquals(case.subtotal, subtotal, "subtotal kasus #$index")
        }
    }

    @Test
    fun fixturesCoverRequiredEdges() {
        assertEquals(300, MoneyFixtures.totals.size)
        assertTrue(MoneyFixtures.formatIDR.any { it.second == "Rp-0" })
    }

    // Membedakan 0.0 dan -0.0 seperti Object.is di JavaScript.
    private fun assertSameDouble(expected: Double, actual: Double, message: String) {
        assertTrue(expected.equals(actual), "$message: diharapkan $expected, didapat $actual")
    }
}
