package com.ubykasir.pos.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DomainTest {
    private val kotlinLists: Map<String, List<String>> = mapOf(
        "STAFF_ROLES" to Domain.STAFF_ROLES, "STAFF_TABS" to Domain.STAFF_TABS, "ORDER_TYPES" to Domain.ORDER_TYPES,
        "ONLINE_PLATFORMS" to Domain.ONLINE_PLATFORMS, "ORDER_STATUSES" to Domain.ORDER_STATUSES,
        "PAYMENT_STATUSES" to Domain.PAYMENT_STATUSES, "PAYMENT_METHODS" to Domain.PAYMENT_METHODS,
        "ACTIVE_ORDER_STATUSES" to Domain.ACTIVE_ORDER_STATUSES, "TERMINAL_ORDER_STATUSES" to Domain.TERMINAL_ORDER_STATUSES,
        "ORDER_PAYMENT_PENDING_STATUSES" to Domain.ORDER_PAYMENT_PENDING_STATUSES, "ORDER_CHANNELS" to Domain.ORDER_CHANNELS,
        "CANCEL_REASONS" to Domain.CANCEL_REASONS, "HOME_VIEWS" to Domain.HOME_VIEWS, "TABLE_AREAS" to Domain.TABLE_AREAS,
    )
    private val kotlinMaps: Map<String, Map<String, String>> = mapOf(
        "STAFF_TAB_LABELS" to Domain.STAFF_TAB_LABELS, "STAFF_ROLE_LABELS" to Domain.STAFF_ROLE_LABELS,
        "STAFF_ROLE_HOME" to Domain.STAFF_ROLE_HOME, "ORDER_TYPE_LABELS" to Domain.ORDER_TYPE_LABELS,
        "ONLINE_PLATFORM_LABELS" to Domain.ONLINE_PLATFORM_LABELS, "ORDER_STATUS_LABELS" to Domain.ORDER_STATUS_LABELS,
        "PAYMENT_STATUS_LABELS" to Domain.PAYMENT_STATUS_LABELS, "PAYMENT_METHOD_LABELS" to Domain.PAYMENT_METHOD_LABELS,
        "NEXT_ORDER_STATUS" to Domain.NEXT_ORDER_STATUS, "NEXT_ORDER_STATUS_LABELS" to Domain.NEXT_ORDER_STATUS_LABELS,
        "ORDER_CHANNEL_LABELS" to Domain.ORDER_CHANNEL_LABELS, "HOME_VIEW_LABELS" to Domain.HOME_VIEW_LABELS,
        "TABLE_AREA_LABELS" to Domain.TABLE_AREA_LABELS,
    )
    private val kotlinListMaps: Map<String, Map<String, List<String>>> = mapOf(
        "STAFF_ROLE_TABS" to Domain.STAFF_ROLE_TABS.filterValues { it != null }.mapValues { it.value!! },
        "STAFF_PERMISSIONS" to Domain.STAFF_PERMISSIONS, "ORDER_STATUS_TRANSITIONS" to Domain.ORDER_STATUS_TRANSITIONS,
    )

    @Test
    fun constantsMatchWeb() {
        assertEquals(DomainFixtures.lists.keys, kotlinLists.keys)
        DomainFixtures.lists.forEach { (name, values) -> assertEquals(values, kotlinLists[name], name) }
        assertEquals(DomainFixtures.maps.keys, kotlinMaps.keys)
        // Urutan entri ikut dibandingkan karena layar menampilkan label sesuai urutan sumber.
        DomainFixtures.maps.forEach { (name, values) -> assertEquals(values.toList(), kotlinMaps[name]?.toList(), name) }
        assertEquals(DomainFixtures.listMaps.keys, kotlinListMaps.keys)
        DomainFixtures.listMaps.forEach { (name, values) -> assertEquals(values.toList(), kotlinListMaps[name]?.toList(), name) }
        assertEquals(DomainFixtures.rolesWithAllTabs, Domain.STAFF_ROLE_TABS.filterValues { it == null }.keys.toList())
        assertEquals(DomainFixtures.STORE_MEMBER_PIN_LENGTH, Domain.STORE_MEMBER_PIN_LENGTH)
    }

    @Test
    fun roleCanFollowsPermissions() {
        assertTrue(roleCan("CASHIER", "cancel_order"))
        assertFalse(roleCan("CASHIER", "manage_stock"))
        assertTrue(roleCan("KITCHEN", "advance_order"))
        assertFalse(roleCan("KITCHEN", "manage_orders"))
        assertFalse(roleCan("UNKNOWN", "advance_order"))
    }

    // Kasus mengikuti staff-shell.tsx (visibleTabs) di repo POS.
    @Test
    fun visibleTabsFollowStaffShell() {
        val allFeatures = mapOf("kds" to true, "inv" to true, "qr" to true, "web" to true)
        val ownerPermissions = Domain.STAFF_PERMISSIONS.getValue("OWNER")
        assertEquals(Domain.STAFF_TABS, visibleTabs("OWNER", ownerPermissions, allFeatures))
        assertEquals(
            Domain.STAFF_TABS - "bill",
            visibleTabs("MANAGER", Domain.STAFF_PERMISSIONS.getValue("MANAGER"), allFeatures),
        )
        assertEquals(
            Domain.STAFF_TABS - setOf("bill", "fin"),
            visibleTabs("MANAGER", Domain.STAFF_PERMISSIONS.getValue("MANAGER") - "view_reports", allFeatures),
        )
        assertEquals(
            listOf("pos", "orders", "rep"),
            visibleTabs("CASHIER", Domain.STAFF_PERMISSIONS.getValue("CASHIER"), mapOf("kds" to false, "qr" to false)),
        )
        assertEquals(listOf("kds", "orders"), visibleTabs("KITCHEN", emptyList(), null))
        // Entitlements belum dimuat: tab fitur tidak disaring, sama seperti web.
        assertEquals(Domain.STAFF_TABS, visibleTabs("OWNER", ownerPermissions, null))
        assertEquals(
            Domain.STAFF_TABS - setOf("kds", "inv", "tables", "web"),
            visibleTabs("OWNER", ownerPermissions, emptyMap()),
        )
    }
}
