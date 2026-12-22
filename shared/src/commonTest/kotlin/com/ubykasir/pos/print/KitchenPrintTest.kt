package com.ubykasir.pos.print

import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.OrderItemModifierDto
import com.ubykasir.pos.data.createPreferences
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class KitchenPrintTest {
    private val bar = PrinterDevice("AA", "Bar")
    private val kitchen = PrinterDevice("BB", "Dapur")
    private val order = OrderDto(
        orderNo = "KS-0042", createdAt = "2026-12-10T06:30:00Z", typeLabel = "Dine in", tableName = "Meja 3", note = "Cepat ya",
        items = listOf(
            OrderItemDto(id = "1", productId = "latte", name = "Café Latte", quantity = 2, note = "Less sugar", modifiers = listOf(OrderItemModifierDto(name = "Extra shot"))),
            OrderItemDto(id = "2", productId = "croissant", name = "Croissant", quantity = 1),
            OrderItemDto(id = "3", productId = "cookies", name = "Cookies", quantity = 1),
        ),
    )
    private val categories = mapOf("latte" to "coffee", "croissant" to "dessert", "cookies" to "snack")

    @Test
    fun ticketsFollowCategoriesAndSkipPrintersWithoutDeviceOrItems() {
        val stations = listOf(
            KitchenPrinter("k1", "Dapur minuman", bar, listOf("coffee")),
            KitchenPrinter("k2", "Dapur makanan", kitchen, listOf("dessert")),
            KitchenPrinter("k3", "Belum ada printer", null, listOf("snack")),
            KitchenPrinter("k4", "Tidak ada item", kitchen, listOf("tea")),
        )
        val tickets = kitchenTickets(order, categories::get, stations)
        assertEquals(listOf("k1" to listOf("1"), "k2" to listOf("2")), tickets.map { (k, items) -> k.id to items.map { it.id } })
    }

    @Test
    fun kitchenTicketHasItemsModifiersAndNotesWithoutPrices() {
        val lines = kitchenLines("Dapur minuman", order, order.items.take(1), TimeZone.UTC)
        val rule = "-".repeat(32)
        fun r(label: String, value: String) = PrintLine(label + " ".repeat(32 - label.length - value.length) + value)
        assertEquals(
            listOf(
                PrintLine("         DAPUR MINUMAN", bold = true),
                PrintLine(rule),
                r("No", "KS-0042"),
                r("Waktu", "10 Des, 06.30"),
                r("Layanan", "Dine in - Meja 3"),
                PrintLine(rule),
                PrintLine("2x Cafe Latte", bold = true),
                PrintLine("  + Extra shot"),
                PrintLine("  Catatan: Less sugar"),
                PrintLine(rule),
                PrintLine("Catatan: Cepat ya"),
            ),
            lines,
        )
        assertTrue(lines.none { "Rp" in it.text })
    }

    @Test
    fun kitchenPrintersAreRememberedAndPrintedOneByOne() = runTest {
        val sent = mutableListOf<String>()
        val printers = object : Printers {
            override val pairHint = ""
            override suspend fun list() = listOf(bar, kitchen)
            override suspend fun send(id: String, bytes: ByteArray) {
                if (id == "BB") throw PrinterException("Printer mati.")
                sent += id
            }
        }
        val toasts = Toasts()
        val shown = mutableListOf<Pair<String, ToastTone>>()
        val collector = launch { toasts.events.collect { shown += it.message to it.tone } }
        val prefs = createPreferences((okio.FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "kitchen-${kotlin.random.Random.nextLong()}.preferences_pb").toString(), backgroundScope)
        val service = PrintService(printers, prefs, toasts, this)
        advanceUntilIdle()

        service.addKitchen()
        val id = service.state.value.kitchens.single().id
        service.updateKitchen(id) { it.copy(name = "Dapur minuman", categoryIds = listOf("coffee")) }
        service.openPicker(id)
        advanceUntilIdle()
        service.select(bar)
        advanceUntilIdle()
        assertEquals(KitchenPrinter(id, "Dapur minuman", bar, listOf("coffee")), service.state.value.kitchens.single())
        // Memilih printer dapur tidak mengganti printer struk.
        assertEquals(null, service.state.value.selected)

        val again = PrintService(printers, prefs, toasts, this)
        advanceUntilIdle()
        assertEquals(service.state.value.kitchens, again.state.value.kitchens)

        // Satu printer gagal tidak menghentikan printer lain.
        again.printJobs(listOf(kitchen to byteArrayOf(1), bar to byteArrayOf(2)))
        advanceUntilIdle()
        assertEquals(listOf("AA"), sent)
        assertEquals(listOf("Dapur: Printer mati." to ToastTone.ERROR, "Dicetak ke Bar." to ToastTone.SUCCESS), shown.takeLast(2))

        again.removeKitchen(id)
        advanceUntilIdle()
        assertTrue(again.state.value.kitchens.isEmpty())
        collector.cancel()
    }
}
