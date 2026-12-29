package com.ubykasir.pos.core.model

// Port konstanta @pos/shared (constants/roles.ts, order.ts, channels.ts, stock.ts, settings.ts) di repo POS.
// Nilainya string kode API apa adanya; DomainTest mencocokkannya dengan fixture dari sumber TS.
object Domain {
    val STAFF_ROLES = listOf("OWNER", "MANAGER", "CASHIER", "KITCHEN")

    val STAFF_TABS = listOf("home", "pos", "orders", "kds", "inv", "prod", "tables", "web", "rep", "bill", "fin", "set")

    /** FEATURE_CATALOG (packages/shared/src/constants/saas.ts): nama fitur paket. */
    val FEATURE_LABELS = mapOf(
        "hpp" to "Resep & HPP", "qr" to "QR meja", "kds" to "Layar dapur (KDS)", "web" to "Pesanan website", "crm" to "Data pelanggan (CRM)",
        "exp" to "Ekspor laporan", "inv" to "Inventori & stok", "mod" to "Modifier menu", "bal" to "Neraca", "cash" to "Hitung kas",
        "close" to "Tutup periode", "buy" to "Pembelian & supplier", "asset" to "Aset tetap", "loan" to "Pinjaman", "equity" to "Modal pemilik",
        "audit" to "Jejak audit", "multi" to "Multi-usaha", "backup" to "Ekspor lengkap",
    )

    val STAFF_TAB_LABELS = mapOf(
        "home" to "Beranda", "pos" to "Kasir", "orders" to "Pesanan", "kds" to "Dapur", "inv" to "Inventory",
        "prod" to "Produk & HPP", "tables" to "Meja & QR", "web" to "Website", "rep" to "Laporan", "bill" to "Tagihan",
        "fin" to "Finance", "set" to "Pengaturan",
    )

    val STAFF_ROLE_LABELS = mapOf("OWNER" to "Pemilik", "MANAGER" to "Manajer", "CASHIER" to "Kasir", "KITCHEN" to "Dapur")

    /** null berarti semua tab. */
    val STAFF_ROLE_TABS: Map<String, List<String>?> = mapOf(
        "OWNER" to null,
        "MANAGER" to null,
        "CASHIER" to listOf("pos", "orders", "kds", "tables", "rep"),
        "KITCHEN" to listOf("kds", "orders"),
    )

    val STAFF_ROLE_HOME = mapOf("OWNER" to "home", "MANAGER" to "home", "CASHIER" to "pos", "KITCHEN" to "kds")

    val STAFF_PERMISSIONS: Map<String, List<String>> = mapOf(
        "OWNER" to listOf(
            "manage_store", "manage_staff", "manage_settings", "manage_stock", "manage_products", "manage_tables",
            "manage_table_sessions", "manage_orders", "manage_payments", "manage_expenses", "manage_purchases",
            "manage_equity", "manage_fixed_assets", "manage_loans", "manage_cash_counts", "record_shipping_handover", "manage_period_close",
            "view_reports", "view_daily_closing", "toggle_outlet", "view_billing", "confirm_order", "advance_order",
            "cancel_order", "refund_order", "export_data", "reset_data",
        ),
        "MANAGER" to listOf(
            "manage_store", "manage_settings", "manage_stock", "manage_products", "manage_tables",
            "manage_table_sessions", "manage_orders", "manage_payments", "manage_expenses", "manage_purchases",
            "manage_cash_counts", "record_shipping_handover", "view_reports", "view_daily_closing", "toggle_outlet", "confirm_order",
            "advance_order", "cancel_order", "refund_order",
        ),
        "CASHIER" to listOf(
            "manage_orders", "manage_payments", "manage_table_sessions", "confirm_order", "advance_order",
            "view_daily_closing", "toggle_outlet", "cancel_order", "refund_order", "record_shipping_handover",
        ),
        "KITCHEN" to listOf("advance_order"),
    )

    val ORDER_TYPES = listOf("DINE_IN", "TAKEAWAY", "LANGSUNG", "ONLINE", "DELIVERY")
    val ORDER_TYPE_LABELS = mapOf("DINE_IN" to "Dine-in", "TAKEAWAY" to "Takeaway", "LANGSUNG" to "Langsung", "ONLINE" to "Online Food", "DELIVERY" to "Delivery")

    val ONLINE_PLATFORMS = listOf("GOFOOD", "GRABFOOD", "SHOPEEFOOD")
    val ONLINE_PLATFORM_LABELS = mapOf("GOFOOD" to "GoFood", "GRABFOOD" to "GrabFood", "SHOPEEFOOD" to "ShopeeFood")

    val ORDER_STATUSES = listOf("PENDING_CONFIRMATION", "CONFIRMED", "PREPARING", "READY", "COMPLETED", "CANCELLED")
    val ORDER_STATUS_LABELS = mapOf(
        "PENDING_CONFIRMATION" to "Menunggu konfirmasi", "CONFIRMED" to "Dikonfirmasi", "PREPARING" to "Diproses",
        "READY" to "Siap", "COMPLETED" to "Selesai", "CANCELLED" to "Dibatalkan",
    )

    val PAYMENT_STATUSES = listOf("UNPAID", "PENDING", "PAID", "FAILED", "REFUNDED")
    val PAYMENT_STATUS_LABELS = mapOf(
        "UNPAID" to "Belum dibayar", "PENDING" to "Menunggu bayar", "PAID" to "Lunas", "FAILED" to "Gagal",
        "REFUNDED" to "Dikembalikan",
    )

    val PAYMENT_METHODS = listOf("CASH", "QRIS", "CARD", "UNPAID", "COMPLIMENT")
    val PAYMENT_METHOD_LABELS = mapOf(
        "CASH" to "Tunai", "QRIS" to "QRIS", "CARD" to "Kartu", "UNPAID" to "Belum dibayar", "COMPLIMENT" to "Komplimen",
    )

    val TERMINAL_ORDER_STATUSES = listOf("COMPLETED", "CANCELLED")
    val ACTIVE_ORDER_STATUSES = listOf("PENDING_CONFIRMATION", "CONFIRMED", "PREPARING", "READY")

    val ORDER_STATUS_TRANSITIONS: Map<String, List<String>> = mapOf(
        "PENDING_CONFIRMATION" to listOf("CONFIRMED", "CANCELLED"),
        "CONFIRMED" to listOf("PREPARING", "CANCELLED"),
        "PREPARING" to listOf("READY", "CANCELLED"),
        "READY" to listOf("COMPLETED", "CANCELLED"),
        "COMPLETED" to emptyList(),
        "CANCELLED" to emptyList(),
    )

    val NEXT_ORDER_STATUS = mapOf(
        "PENDING_CONFIRMATION" to "CONFIRMED", "CONFIRMED" to "PREPARING", "PREPARING" to "READY", "READY" to "COMPLETED",
    )
    val NEXT_ORDER_STATUS_LABELS = mapOf(
        "PENDING_CONFIRMATION" to "Konfirmasi", "CONFIRMED" to "Mulai proses", "PREPARING" to "Tandai siap",
        "READY" to "Selesaikan",
    )

    val ORDER_PAYMENT_PENDING_STATUSES = listOf("UNPAID", "PENDING")

    val ORDER_CHANNELS = listOf("POS", "TABLE_QR", "WEBSITE")
    val ORDER_CHANNEL_LABELS = mapOf("POS" to "Kasir", "TABLE_QR" to "QR meja", "WEBSITE" to "Website")

    val CANCEL_REASONS = listOf("Pelanggan membatalkan", "Stok tidak cukup", "Kesalahan input", "Lainnya")

    val HOME_VIEWS = listOf("FOKUS", "PAPAN", "TAB", "KLASIK")
    val HOME_VIEW_LABELS = mapOf("FOKUS" to "Fokus tugas", "PAPAN" to "Papan antrean", "TAB" to "Tab ringkas", "KLASIK" to "Klasik")

    val TABLE_AREAS = listOf("INDOOR", "OUTDOOR")
    val TABLE_AREA_LABELS = mapOf("INDOOR" to "Indoor", "OUTDOOR" to "Outdoor")

    const val STORE_MEMBER_PIN_LENGTH = 4
}

fun roleCan(role: String, permission: String): Boolean =
    Domain.STAFF_PERMISSIONS[role]?.contains(permission) == true

// Tab yang butuh fitur paket (staff-shell.tsx, TAB_FEATURES).
private val TAB_FEATURES = mapOf("kds" to "kds", "inv" to "inv", "tables" to "qr", "web" to "web")

/** Tab yang tampil untuk staf (staff-shell.tsx, visibleTabs). `features` null = entitlements belum dimuat. */
fun visibleTabs(role: String, permissions: List<String>, features: Map<String, Boolean>?): List<String> =
    (Domain.STAFF_ROLE_TABS[role] ?: Domain.STAFF_TABS).filter { tab ->
        when {
            tab == "bill" && role != "OWNER" -> false
            tab == "fin" && (role !in listOf("OWNER", "MANAGER") || "view_reports" !in permissions) -> false
            else -> {
                val feature = TAB_FEATURES[tab]
                !(feature != null && features != null && features[feature] != true)
            }
        }
    }
