// DIBUAT OTOMATIS oleh tools/fixtures/generate.mjs dari repo POS commit 878bab7. Jangan diedit manual.
package com.ubykasir.pos.core.model

internal object DomainFixtures {
    val lists: Map<String, List<String>> = mapOf(
        "STAFF_ROLES" to listOf("OWNER", "MANAGER", "CASHIER", "KITCHEN"),
        "STAFF_TABS" to listOf("home", "pos", "orders", "kds", "inv", "prod", "tables", "web", "rep", "bill", "fin", "set"),
        "ORDER_TYPES" to listOf("DINE_IN", "TAKEAWAY", "LANGSUNG", "ONLINE", "DELIVERY"),
        "ONLINE_PLATFORMS" to listOf("GOFOOD", "GRABFOOD", "SHOPEEFOOD"),
        "ORDER_STATUSES" to listOf("PENDING_CONFIRMATION", "CONFIRMED", "PREPARING", "READY", "COMPLETED", "CANCELLED"),
        "PAYMENT_STATUSES" to listOf("UNPAID", "PENDING", "PAID", "FAILED", "REFUNDED"),
        "PAYMENT_METHODS" to listOf("CASH", "QRIS", "CARD", "UNPAID", "COMPLIMENT"),
        "ACTIVE_ORDER_STATUSES" to listOf("PENDING_CONFIRMATION", "CONFIRMED", "PREPARING", "READY"),
        "TERMINAL_ORDER_STATUSES" to listOf("COMPLETED", "CANCELLED"),
        "ORDER_PAYMENT_PENDING_STATUSES" to listOf("UNPAID", "PENDING"),
        "ORDER_CHANNELS" to listOf("POS", "TABLE_QR", "WEBSITE"),
        "CANCEL_REASONS" to listOf("Pelanggan membatalkan", "Stok tidak cukup", "Kesalahan input", "Lainnya"),
        "HOME_VIEWS" to listOf("FOKUS", "PAPAN", "TAB", "KLASIK"),
        "TABLE_AREAS" to listOf("INDOOR", "OUTDOOR"),
    )
    val maps: Map<String, Map<String, String>> = mapOf(
        "STAFF_TAB_LABELS" to mapOf("home" to "Beranda", "pos" to "Kasir", "orders" to "Pesanan", "kds" to "Dapur", "inv" to "Inventory", "prod" to "Produk & HPP", "tables" to "Meja & QR", "web" to "Website", "rep" to "Laporan", "bill" to "Tagihan", "fin" to "Finance", "set" to "Pengaturan"),
        "STAFF_ROLE_LABELS" to mapOf("OWNER" to "Pemilik", "MANAGER" to "Manajer", "CASHIER" to "Kasir", "KITCHEN" to "Dapur"),
        "STAFF_ROLE_HOME" to mapOf("OWNER" to "home", "MANAGER" to "home", "CASHIER" to "pos", "KITCHEN" to "kds"),
        "ORDER_TYPE_LABELS" to mapOf("DINE_IN" to "Dine-in", "TAKEAWAY" to "Takeaway", "LANGSUNG" to "Langsung", "ONLINE" to "Online Food", "DELIVERY" to "Delivery"),
        "ONLINE_PLATFORM_LABELS" to mapOf("GOFOOD" to "GoFood", "GRABFOOD" to "GrabFood", "SHOPEEFOOD" to "ShopeeFood"),
        "ORDER_STATUS_LABELS" to mapOf("PENDING_CONFIRMATION" to "Menunggu konfirmasi", "CONFIRMED" to "Dikonfirmasi", "PREPARING" to "Diproses", "READY" to "Siap", "COMPLETED" to "Selesai", "CANCELLED" to "Dibatalkan"),
        "PAYMENT_STATUS_LABELS" to mapOf("UNPAID" to "Belum dibayar", "PENDING" to "Menunggu bayar", "PAID" to "Lunas", "FAILED" to "Gagal", "REFUNDED" to "Dikembalikan"),
        "PAYMENT_METHOD_LABELS" to mapOf("CASH" to "Tunai", "QRIS" to "QRIS", "CARD" to "Kartu", "UNPAID" to "Belum dibayar", "COMPLIMENT" to "Komplimen"),
        "NEXT_ORDER_STATUS" to mapOf("PENDING_CONFIRMATION" to "CONFIRMED", "CONFIRMED" to "PREPARING", "PREPARING" to "READY", "READY" to "COMPLETED"),
        "NEXT_ORDER_STATUS_LABELS" to mapOf("PENDING_CONFIRMATION" to "Konfirmasi", "CONFIRMED" to "Mulai proses", "PREPARING" to "Tandai siap", "READY" to "Selesaikan"),
        "ORDER_CHANNEL_LABELS" to mapOf("POS" to "Kasir", "TABLE_QR" to "QR meja", "WEBSITE" to "Website"),
        "HOME_VIEW_LABELS" to mapOf("FOKUS" to "Fokus tugas", "PAPAN" to "Papan antrean", "TAB" to "Tab ringkas", "KLASIK" to "Klasik"),
        "TABLE_AREA_LABELS" to mapOf("INDOOR" to "Indoor", "OUTDOOR" to "Outdoor"),
    )
    val listMaps: Map<String, Map<String, List<String>>> = mapOf(
        "STAFF_ROLE_TABS" to mapOf("CASHIER" to listOf("pos", "orders", "kds", "tables", "rep"), "KITCHEN" to listOf("kds", "orders")),
        "STAFF_PERMISSIONS" to mapOf("OWNER" to listOf("manage_store", "manage_staff", "manage_settings", "manage_stock", "manage_products", "manage_tables", "manage_table_sessions", "manage_orders", "manage_payments", "manage_expenses", "manage_purchases", "manage_equity", "manage_fixed_assets", "manage_loans", "manage_cash_counts", "record_shipping_handover", "manage_period_close", "view_reports", "view_daily_closing", "toggle_outlet", "view_billing", "confirm_order", "advance_order", "cancel_order", "refund_order", "export_data", "reset_data"), "MANAGER" to listOf("manage_store", "manage_settings", "manage_stock", "manage_products", "manage_tables", "manage_table_sessions", "manage_orders", "manage_payments", "manage_expenses", "manage_purchases", "manage_cash_counts", "record_shipping_handover", "view_reports", "view_daily_closing", "toggle_outlet", "confirm_order", "advance_order", "cancel_order", "refund_order"), "CASHIER" to listOf("manage_orders", "manage_payments", "manage_table_sessions", "confirm_order", "advance_order", "view_daily_closing", "toggle_outlet", "cancel_order", "refund_order", "record_shipping_handover"), "KITCHEN" to listOf("advance_order")),
        "ORDER_STATUS_TRANSITIONS" to mapOf("PENDING_CONFIRMATION" to listOf("CONFIRMED", "CANCELLED"), "CONFIRMED" to listOf("PREPARING", "CANCELLED"), "PREPARING" to listOf("READY", "CANCELLED"), "READY" to listOf("COMPLETED", "CANCELLED"), "COMPLETED" to listOf(), "CANCELLED" to listOf()),
    )

    /** Peran dengan STAFF_ROLE_TABS = null (semua tab). */
    val rolesWithAllTabs = listOf("OWNER", "MANAGER")
    const val STORE_MEMBER_PIN_LENGTH = 4
}
