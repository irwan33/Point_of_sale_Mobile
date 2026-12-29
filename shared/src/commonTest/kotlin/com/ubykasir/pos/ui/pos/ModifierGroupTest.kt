package com.ubykasir.pos.ui.pos

import com.ubykasir.pos.core.money.lineUnitPrice
import com.ubykasir.pos.data.ApiJson
import com.ubykasir.pos.data.ModifierDto
import com.ubykasir.pos.data.ModifierGroupDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.ProductDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Aturan pemilih grup P-010c (kriteria 1-4). */
class ModifierGroupTest {
    private val steak = ProductDto(
        id = "s1", name = "Steak", price = 80_000.0,
        // Urutan sengaja diacak: tampilan mengikuti sortOrder.
        modifierGroups = listOf(
            ModifierGroupDto("gSambal", "Sambal", minSelect = 1, maxSelect = 2, sortOrder = 2),
            ModifierGroupDto("gSaus", "Saus steak", minSelect = 1, maxSelect = 1, sortOrder = 1),
            ModifierGroupDto("gNasi", "Nasi", minSelect = 0, maxSelect = 1, sortOrder = 3),
        ),
        modifiers = listOf(
            ModifierDto("p", "P", 0.0, groupId = "gSambal", sortOrder = 3),
            ModifierDto("sp", "SP", 0.0, groupId = "gSambal", sortOrder = 1),
            ModifierDto("s", "S", 0.0, groupId = "gSambal", sortOrder = 2),
            ModifierDto("bp", "Black pepper", 0.0, groupId = "gSaus", sortOrder = 1),
            ModifierDto("mush", "Mushroom", 0.0, groupId = "gSaus", sortOrder = 2),
            ModifierDto("nasi", "Nasi putih", 0.0, groupId = "gNasi"),
            ModifierDto("up", "Upgrade saus", 7_000.0),
        ),
    )

    @Test
    fun groupsFollowSortOrderWithCaptionsAndExtrasLast() {
        assertEquals(
            listOf("Saus steak" to listOf("Black pepper", "Mushroom"), "Sambal" to listOf("SP", "S", "P"), "Nasi" to listOf("Nasi putih")),
            pickerGroups(steak).map { (g, c) -> g.name to c.map { it.name } },
        )
        assertEquals(listOf("Wajib pilih 1", "Pilih 1 sampai 2", "Opsional, maks 1"), pickerGroups(steak).map { groupCaption(it.first) })
        assertEquals(listOf("up"), ungroupedModifiers(steak).map { it.id })
    }

    @Test
    fun extrasAreSortedTheSameForEveryProduct() {
        // Server bisa mengirim urutan tautan berbeda per produk; "Tambahan" tetap urut sortOrder lalu nama.
        val product = ProductDto(id = "x", name = "X", price = 10_000.0, modifiers = listOf(
            ModifierDto("k", "Ekstra kentang", 6_000.0), ModifierDto("b", "Basreng", 5_000.0), ModifierDto("m", "Ekstra saus madura", 3_000.0),
        ))
        assertEquals(listOf("Basreng", "Ekstra kentang", "Ekstra saus madura"), ungroupedModifiers(product).map { it.name })
    }

    @Test
    fun inactiveChoicesAndChoicesOfHiddenGroupsAreNotOffered() {
        // Server tidak mengirim grup nonaktif di modifierGroups; pilihannya tidak boleh jatuh ke "Tambahan".
        val stale = steak.copy(
            modifierGroups = steak.modifierGroups.filter { it.id != "gNasi" },
            modifiers = steak.modifiers.map { if (it.id == "s") it.copy(isActive = false) else it } + ModifierDto("off", "Keju", 3_000.0, isActive = false),
        )
        assertEquals(listOf("SP", "P"), pickerGroups(stale).first { it.first.id == "gSambal" }.second.map { it.name })
        assertEquals(listOf("up"), ungroupedModifiers(stale).map { it.id })
    }

    @Test
    fun maxOneReplacesLikeRadio() {
        var sel = toggleChoice(steak, listOf("sp"), "bp")
        sel = toggleChoice(steak, sel, "mush")
        assertEquals(listOf("sp", "mush"), sel)
        assertFalse(choiceDisabled(steak, sel, "bp"))
        // Opsional maks 1 juga mengganti; ketuk lagi = lepas (sama dengan web toggleOption).
        assertEquals(emptyList(), toggleChoice(steak, listOf("nasi"), "nasi"))
        // Dilepas, grup wajib jadi kurang lagi.
        assertEquals(listOf("Saus steak"), missingGroups(steak, toggleChoice(steak, sel, "mush")))
    }

    @Test
    fun maxDisablesOtherChoicesUntilOneIsRemoved() {
        val sel = listOf("sp", "p")
        assertTrue(choiceDisabled(steak, sel, "s"))
        assertEquals(sel, toggleChoice(steak, sel, "s"))
        assertFalse(choiceDisabled(steak, sel, "sp"))
        assertEquals(listOf("p", "s"), toggleChoice(steak, toggleChoice(steak, sel, "sp"), "s"))
        // Tanpa grup tidak dibatasi.
        assertFalse(choiceDisabled(steak, sel + "up", "up"))
    }

    @Test
    fun requiredGroupsGateAdding() {
        assertEquals(listOf("Saus steak", "Sambal"), missingGroups(steak, emptyList()))
        assertEquals(listOf("Sambal"), missingGroups(steak, listOf("bp", "up")))
        assertEquals(emptyList(), missingGroups(steak, listOf("bp", "sp")))
        // Server lama tanpa grup: tidak ada yang wajib.
        assertEquals(emptyList(), missingGroups(steak.copy(modifierGroups = emptyList()), emptyList()))
    }

    @Test
    fun linePriceAndGroupedTextMatchServer() {
        val chosen = chosenModifiers(steak, listOf("up", "p", "sp", "bp"))
        assertEquals(174_000.0, lineUnitPrice(steak.price, chosen.map { it.price }) * 2)
        val line = CartLine("k", "s1", "Steak", "", 0.0, 2, emptyList(), chosen, "")
        assertEquals("Saus steak: Black pepper · Sambal: SP, P · Upgrade saus", line.modifierNames.joinToString(" · "))
    }

    @Test
    fun labelsKeepAppearanceOrderAndOldRowsUsePrefix() {
        val mods = listOf(
            com.ubykasir.pos.data.OrderItemModifierDto(name = "Keju"),
            com.ubykasir.pos.data.OrderItemModifierDto(name = "SP", groupName = "Sambal"),
            com.ubykasir.pos.data.OrderItemModifierDto(name = "Telur", groupName = ""),
            com.ubykasir.pos.data.OrderItemModifierDto(name = "P", groupName = "Sambal"),
        )
        assertEquals(listOf("+ Keju", "Sambal: SP, P", "+ Telur"), com.ubykasir.pos.data.modifierLabels(mods, "+ "))
    }

    @Test
    fun mergeKeyIgnoresChoiceOrderButNotChoicesOrNote() {
        assertEquals(cartLineKey("s1", listOf("p", "sp"), ""), cartLineKey("s1", listOf("sp", "p"), ""))
        assertTrue(cartLineKey("s1", listOf("sp"), "") != cartLineKey("s1", listOf("sp", "p"), ""))
        assertTrue(cartLineKey("s1", listOf("sp"), "") != cartLineKey("s1", listOf("sp"), "pedas"))
    }

    @Test
    fun oldServerJsonWithoutGroupFieldsStillParses() {
        val product = ApiJson.decodeFromString(
            ProductDto.serializer(),
            """{"id":"p1","name":"Latte","price":20000,"modifiers":[{"id":"m1","name":"Oat","price":5000,"isActive":true}]}""",
        )
        assertEquals(listOf(null), product.modifiers.map { it.groupId })
        assertEquals(emptyList(), product.modifierGroups)
        assertFalse(product.modifiersIncomplete)
        assertEquals(listOf("m1"), ungroupedModifiers(product).map { it.id })
        val item = ApiJson.decodeFromString(OrderItemDto.serializer(), """{"name":"Latte","modifiers":[{"name":"Oat","price":5000}]}""")
        assertEquals(null, item.modifiers.single().groupName)
        // Respons baru: null pada field angka jatuh ke default.
        val fresh = ApiJson.decodeFromString(
            ProductDto.serializer(),
            """{"modifierGroups":[{"id":"g","name":"Saus","minSelect":1,"maxSelect":1,"sortOrder":null}],"modifiersIncomplete":true,"modifiers":[{"id":"m","groupId":"g","sortOrder":2}]}""",
        )
        assertEquals("g" to 2, fresh.modifiers.single().let { it.groupId to it.sortOrder })
        assertTrue(fresh.modifiersIncomplete)
    }
}
