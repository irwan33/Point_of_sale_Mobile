package com.ubykasir.pos.core.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Semua harapan berasal dari MoneyFixtures (keluaran money.ts asli), bukan dihitung ulang di sini.
class MoneyTest {
    // Angka sama dengan money.test.ts "computeOrderTotals with online service fee" (lulus di TS).
    @Test
    fun onlineServiceFeeReplacesStoreServiceAndIsUntaxed() {
        fun t(fee: ServiceFee, discount: Double, rounding: Double) = computeOrderTotals(
            OrderTotalsInput(subtotal = 100_000.0, discountPercent = discount, serviceRate = 5.0, taxRate = 11.0, rounding = rounding, serviceFee = fee),
        )
        assertEquals(OrderTotals(100_000.0, 0.0, 10_000.0, 11_000.0, 0.0, 121_000.0), t(ServiceFee("PERCENT", 10.0), 0.0, 0.0))
        assertEquals(OrderTotals(100_000.0, 10_000.0, 5_000.0, 9_900.0, 100.0, 105_000.0), t(ServiceFee("AMOUNT", 5_000.0), 10.0, 500.0))
        assertEquals(111_000.0, t(ServiceFee("AMOUNT", 0.0), 0.0, 0.0).total)
    }

    // P-011a kriteria 2: ongkir ditambahkan setelah pajak, sebelum pembulatan; tidak kena diskon, layanan, pajak.
    @Test
    fun shippingAmountAddedAfterTaxBeforeRounding() {
        fun t(subtotal: Double, discount: Double, service: Double, tax: Double, rounding: Double, shipping: Double) = computeOrderTotals(
            OrderTotalsInput(subtotal = subtotal, discountPercent = discount, serviceRate = service, taxRate = tax, rounding = rounding, shippingAmount = shipping),
        )
        // (a)
        assertEquals(OrderTotals(100_000.0, 10_000.0, 0.0, 0.0, 0.0, 102_000.0), t(100_000.0, 10.0, 0.0, 0.0, 0.0, 12_000.0))
        // (b) sebelum pembulatan 115.950
        assertEquals(OrderTotals(100_000.0, 10_000.0, 4_500.0, 9_450.0, 50.0, 116_000.0), t(100_000.0, 10.0, 5.0, 10.0, 500.0, 12_000.0))
        // (c)
        assertEquals(OrderTotals(50_000.0, 0.0, 0.0, 0.0, 0.0, 62_500.0), t(50_000.0, 0.0, 0.0, 0.0, 0.0, 12_500.0))
        // Diskon 100% bukan komplimen: total = ongkir.
        assertEquals(12_000.0, t(100_000.0, 100.0, 5.0, 10.0, 0.0, 12_000.0).total)
        // (d) tanpa ongkir identik dengan sebelumnya (tabel lama di computeOrderTotalsMatchesWeb tetap tanpa diubah).
        assertEquals(
            computeOrderTotals(OrderTotalsInput(subtotal = 100_000.0, discountPercent = 10.0, serviceRate = 5.0, taxRate = 10.0, rounding = 500.0)),
            t(100_000.0, 10.0, 5.0, 10.0, 500.0, 0.0),
        )
    }

    // P-011a kriteria 3: kosong/"0" = 0; selain Rupiah bulat (titik hanya ribuan) ditolak (null).
    @Test
    fun shippingInputIsStrictWholeRupiah() {
        listOf("" to 0.0, " " to 0.0, "0" to 0.0, "12500" to 12_500.0, "12.500" to 12_500.0, "1.000.000" to 1_000_000.0, "1000000000000" to 1e12)
            .forEach { (input, want) -> assertEquals(want, parseShippingInput(input), "ongkir '$input'") }
        listOf("12500,5", "12.5", "12.500,5", "-1", "abc", "12rb", "1.00", "1000000000001", "99999999999999999999")
            .forEach { assertEquals(null, parseShippingInput(it), "ongkir '$it' harus ditolak") }
    }

    @Test
    fun computeOrderTotalsMatchesWeb() {
        MoneyFixtures.totals.forEachIndexed { index, (input, expected) ->
            val actual = computeOrderTotals(
                OrderTotalsInput(
                    subtotal = input[0],
                    discountPercent = input[1],
                    serviceRate = input[2],
                    taxRate = input[3],
                    rounding = input[4],
                ),
            )
            val actualValues = listOf(
                actual.subtotal, actual.discountAmount, actual.serviceAmount,
                actual.taxAmount, actual.roundingAmount, actual.total,
            )
            expected.toList().zip(actualValues).forEach { (want, got) ->
                assertSameDouble(want, got, "kasus totals #$index input=${input.toList()}")
            }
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
    }

    @Test
    fun cartLinePricesMatchWeb() {
        MoneyFixtures.cart.forEachIndexed { index, case ->
            val unitPrices = case.lines.map { lineUnitPrice(it.price, it.modifierPrices) }
            case.unitPrices.zip(unitPrices).forEach { (want, got) -> assertSameDouble(want, got, "harga satuan kasus #$index") }
            val subtotal = cartSubtotal(case.lines.mapIndexed { i, line -> unitPrices[i] to line.quantity })
            assertSameDouble(case.subtotal, subtotal, "subtotal kasus #$index")
        }
    }

    @Test
    fun discountInputMatchesWeb() {
        MoneyFixtures.discountInputs.forEach { (input, value, text) ->
            val applied = applyDiscountInput(input)
            assertSameDouble(value, applied, "diskon '$input'")
            assertEquals(text, discountText(applied), "teks diskon '$input'")
        }
    }

    @Test
    fun closingCashDrawerMatchesWeb() {
        MoneyFixtures.closingCash.forEachIndexed { index, case ->
            val drawer = cashDrawer(case.cashSales, case.opening, case.counted)
            assertSameDouble(case.expected, drawer.expected, "diharapkan #$index")
            assertEquals(case.difference, drawer.difference, "selisih #$index")
            assertEquals(case.label, drawer.difference?.let(::cashDifferenceLabel), "label #$index")
            assertEquals(case.receiptOpening, receiptNumber(drawer.opening), "struk modal #$index")
            assertEquals(case.receiptExpected, receiptNumber(drawer.expected), "struk diharapkan #$index")
            assertEquals(case.receiptCounted, drawer.counted?.let(::receiptNumber) ?: "-", "struk aktual #$index")
            assertEquals(case.receiptDifference, receiptDifference(drawer.counted, drawer.expected), "struk selisih #$index")
        }
    }

    @Test
    fun closingSharesTotalsAndReceiptNumbersMatchWeb() {
        MoneyFixtures.methodShare.forEach { (amount, total, percent) -> assertSameDouble(percent, methodSharePercent(amount, total), "persen $amount/$total") }
        MoneyFixtures.closingTotal.forEach { (input, total) -> assertSameDouble(total, closingTotalAmount(input.first, input.second, input.third), "total $input") }
        MoneyFixtures.receiptNumber.forEach { (value, text) -> assertEquals(text, receiptNumber(value), "struk $value") }
    }

    @Test
    fun revenueStatsMatchWeb() {
        MoneyFixtures.revenueStats.forEachIndexed { index, case ->
            val stats = revenueStats(case.revenues, case.revenueToday, case.paidCount)
            assertSameDouble(case.today, stats.today, "hari ini #$index")
            assertEquals(case.change, stats.change, "perubahan #$index")
            assertSameDouble(case.best, stats.best, "tertinggi #$index")
            assertSameDouble(case.bestPercent, stats.bestPercent, "persen terbaik #$index")
            assertSameDouble(case.average, stats.average, "rata-rata #$index")
        }
    }

    @Test
    fun itemEditRefundMatchesWeb() {
        MoneyFixtures.itemRefunds.forEach { (input, refund) ->
            assertSameDouble(refund, itemEditRefund(input.first, input.second, input.third), "refund $input")
        }
    }

    @Test
    fun fixturesCoverRequiredEdges() {
        assertEquals(300, MoneyFixtures.totals.size)
        assertTrue(MoneyFixtures.formatIDR.any { it.second == "Rp-0" })
        // Ada subtotal pecahan (kolom uang Decimal(14,2)) dan akumulasi float khas JS.
        assertTrue(MoneyFixtures.totals.any { it.first[0] != kotlin.math.floor(it.first[0]) })
        assertTrue(MoneyFixtures.cart.any { case -> case.unitPrices.any { it != kotlin.math.floor(it) } })
    }

    @Test
    fun compactIdrForMethodCards() {
        // Kartu metode desain ponsel: "Rp 785rb", "Rp 1,48jt".
        val cases = listOf(
            0.0 to "Rp 0", 500.0 to "Rp 500", 785_000.0 to "Rp 785rb", 457_000.0 to "Rp 457rb",
            999_499.0 to "Rp 999rb", 999_500.0 to "Rp 1jt", 1_480_000.0 to "Rp 1,48jt",
            12_500_000.0 to "Rp 12,5jt", 2_000_000.0 to "Rp 2jt", -32_000.0 to "Rp -32rb",
        )
        cases.forEach { (value, expected) -> assertEquals(expected, formatCompactIDR(value), "nilai $value") }
    }

    @Test
    fun financeStatementFormatsMatchWeb() {
        // money(): Math.round lalu toLocaleString id-ID; negatif dalam kurung.
        assertEquals("Rp 1.500", financeMoney(1500.0))
        assertEquals("(Rp 2.500)", financeMoney(-2500.0))
        assertEquals("Rp 3", financeMoney(2.5))
        assertEquals("(Rp 2)", financeMoney(-2.5))
        assertEquals("(Rp 0)", financeMoney(-0.4))
        assertEquals("Rp 1.234.568", financeMoney(1234567.6))
        // percent(): maksimal 1 desimal, koma desimal id-ID.
        assertEquals("12%", financePercent(12.0))
        assertEquals("12,3%", financePercent(12.34))
        assertEquals("12,4%", financePercent(12.36))
        assertEquals("-5,3%", financePercent(-5.25))
        assertEquals("1.234,5%", financePercent(1234.5))
    }

    @Test
    fun numberInputsBehaveLikeJsNumber() {
        // Number(value) dari <input type="number">: kosong = 0, bukan angka = NaN (JSON.stringify -> null).
        assertEquals(0.0, jsNumber(""))
        assertEquals(12.0, jsNumber("12"))
        assertEquals(1.5, jsNumber("1.5"))
        assertEquals(1000.0, jsNumber("1e3"))
        assertTrue(jsNumber("abc").isNaN())
        assertEquals(0.0, jsonNumber(""))
        assertEquals(null, jsonNumber("1,5"))
        assertEquals(7.0, jsonNumber("7"))
    }

    // Membedakan 0.0 dan -0.0 seperti Object.is di JavaScript.
    private fun assertSameDouble(expected: Double, actual: Double, message: String) {
        assertTrue(expected.equals(actual), "$message: diharapkan $expected, didapat $actual")
    }
}
