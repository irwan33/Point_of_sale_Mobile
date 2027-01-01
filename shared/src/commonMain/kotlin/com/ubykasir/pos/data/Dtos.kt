package com.ubykasir.pos.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// DTO dari apps/web/lib/types.ts dan @pos/shared types (repo POS). Semua field punya default agar field yang
// hilang tidak menggagalkan satu layar (di web cukup jadi undefined). Uang Double: kolom DB Decimal(14,2).

@Serializable
data class PaginationMeta(val page: Int = 1, val limit: Int = 0, val total: Int = 0, val totalPages: Int = 0)

@Serializable
data class StaffDto(
    val id: String = "",
    val tenantId: String = "",
    val name: String = "",
    val role: String = "",
    val roleLabel: String = "",
    val permissions: List<String> = emptyList(),
    val isActive: Boolean = true,
    val mustChangePin: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class PublicStaff(val id: String = "", val name: String = "", val role: String = "", val roleLabel: String = "")

@Serializable
data class OperatingStatus(
    val isOpen: Boolean = false,
    val todayCloseTime: String? = null,
    val nextOpeningText: String? = null,
)

@Serializable
data class StoreSettings(
    val taxName: String = "",
    val taxRate: Double = 0.0,
    val serviceRate: Double = 0.0,
    val rounding: Double = 0.0,
    val reservationMinutes: Int = 0,
    val qrPaymentMode: String = "",
    val autoConfirmQr: Boolean = false,
    val maxPendingPerTable: Int = 0,
    val etaStepMinutes: Int = 0,
    val showEta: Boolean = false,
    val soundOnNewOrder: Boolean = false,
    val webEnabled: Boolean = false,
    val qrEnabled: Boolean = false,
    val hoursEnabled: Boolean = false,
    val outletClosed: Boolean = false,
    val paymentMethods: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class ReceiptSettings(
    val header: String = "",
    val footer: String = "",
    val showLogo: Boolean = false,
    val showAddress: Boolean = false,
    val showPhone: Boolean = false,
    val paperWidth: String = "58",
)

@Serializable
data class StoreDto(
    val id: String = "",
    val name: String = "",
    val slug: String = "",
    val tagline: String = "",
    val address: String = "",
    val city: String = "",
    val phone: String = "",
    val email: String = "",
    val timezone: String = "",
    val logoUrl: String? = null,
    val operatingStatus: OperatingStatus = OperatingStatus(),
    val settings: StoreSettings = StoreSettings(),
    val receipt: ReceiptSettings = ReceiptSettings(),
    val hours: List<StoreHour> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
)

@Serializable
data class StoreHour(val dayOfWeek: Int = 0, val isOpen: Boolean = true, val openTime: String = "08:00", val closeTime: String = "22:00")

@Serializable
data class Holiday(val id: String = "", val date: String = "", val note: String = "")

@Serializable
data class AuditLog(val id: String = "", val actorName: String = "", val action: String = "", val createdAt: String = "")

@Serializable
data class PublicStore(
    val name: String = "",
    val slug: String = "",
    val tagline: String = "",
    val logoUrl: String? = null,
    val operatingStatus: OperatingStatus = OperatingStatus(),
)

@Serializable
data class PublicStoreResponse(val store: PublicStore = PublicStore())

@Serializable
data class PlanSummary(val code: String = "", val name: String = "")

@Serializable
data class Entitlements(
    val tenantId: String = "",
    val tenantName: String = "",
    val tenantSlug: String = "",
    val status: String = "",
    val plan: PlanSummary = PlanSummary(),
    val features: Map<String, Boolean> = emptyMap(),
    val endsAt: String? = null,
    val graceEndsAt: String? = null,
    val suspendedAt: String? = null,
)

@Serializable
data class CategoryRef(val id: String = "", val name: String = "", val sortOrder: Int = 0, val productCount: Int = 0)

@Serializable
data class ModifierDto(
    val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val isActive: Boolean = true,
    /** P-010: null = tanpa grup (bagian "Tambahan"); field baru, server lama tidak mengirimnya. */
    val groupId: String? = null,
    val sortOrder: Int = 0,
)

/** Grup pilihan P-010: wajib = minSelect >= 1. */
/** GET /modifier-groups (ModifierGroupResponse): semua pilihan grup, aktif dan nonaktif. */
@Serializable
data class ModifierGroupFull(
    val id: String = "",
    val name: String = "",
    val minSelect: Int = 0,
    val maxSelect: Int = 1,
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val modifiers: List<ModifierDto> = emptyList(),
)

@Serializable
data class ModifierGroupDto(val id: String = "", val name: String = "", val minSelect: Int = 0, val maxSelect: Int = 1, val sortOrder: Int = 0)

@Serializable
data class ProductDto(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: CategoryRef = CategoryRef(),
    /** Kategori tambahan (mis. Favorite); kategori utama tetap `category`. */
    val extraCategories: List<CategoryRef> = emptyList(),
    val price: Double = 0.0,
    val imageUrl: String = "",
    val isTracked: Boolean = false,
    val isActive: Boolean = true,
    val stockQty: Int? = null,
    val publishedChannels: Map<String, Boolean> = emptyMap(),
    val modifiers: List<ModifierDto> = emptyList(),
    val modifierGroups: List<ModifierGroupDto> = emptyList(),
    /** Grup wajib kekurangan pilihan aktif: produk tidak bisa dijual ("Pilihan menu belum lengkap"). */
    val modifiersIncomplete: Boolean = false,
    val capacity: Double? = null,
    val stockStatus: String = "",
    val recipe: List<RecipeLine> = emptyList(),
    val costPrice: Double? = null,
    val hpp: Double? = null,
    val marginPercent: Double? = null,
    val limitingIngredient: LimitingIngredient? = null,
)

@Serializable
data class RecipeLine(val ingredientId: String = "", val quantity: Double = 0.0)

@Serializable
data class LimitingIngredient(val ingredientName: String = "")

@Serializable
data class OrderItemModifierDto(val id: String = "", val modifierId: String? = null, val name: String = "", val price: Double = 0.0, val groupName: String? = null)

/** apps/web/lib/modifier-picker.ts modifierLabels: "Sambal: SP, P" per grup, tanpa grup (baris lama) = prefix + nama. */
fun modifierLabels(modifiers: List<OrderItemModifierDto>, ungroupedPrefix: String = ""): List<String> {
    val labels = mutableListOf<Pair<String?, MutableList<String>>>()
    modifiers.forEach { m ->
        val group = m.groupName?.takeIf { it.isNotEmpty() }
        labels.firstOrNull { group != null && it.first == group }?.second?.add(m.name) ?: labels.add(group to mutableListOf(m.name))
    }
    return labels.map { (group, names) -> if (group != null) "$group: ${names.joinToString(", ")}" else ungroupedPrefix + names.first() }
}

@Serializable
data class OrderItemDto(
    val id: String = "",
    val productId: String? = null,
    val name: String = "",
    val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    val note: String = "",
    val lineTotal: Double = 0.0,
    val createdAt: String = "",
    val modifiers: List<OrderItemModifierDto> = emptyList(),
)

@Serializable
data class PaymentDto(
    val id: String = "",
    val method: String = "",
    val methodLabel: String = "",
    val amount: Double = 0.0,
    val status: String = "",
    val statusLabel: String = "",
    val reference: String? = null,
    val paidAt: String? = null,
    val createdAt: String = "",
)

@Serializable
data class OrderStatusHistoryDto(
    val id: String = "",
    val fromStatus: String? = null,
    val fromStatusLabel: String? = null,
    val toStatus: String = "",
    val toStatusLabel: String = "",
    val actorName: String = "",
    val note: String = "",
    val createdAt: String = "",
)

@Serializable
data class OrderDto(
    val id: String = "",
    val orderNo: String = "",
    val channel: String = "",
    val channelLabel: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val tableId: String? = null,
    val tableName: String? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val note: String = "",
    val subtotal: Double = 0.0,
    val discountPercent: Double = 0.0,
    val discountAmount: Double = 0.0,
    val serviceAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    /** Ongkir Delivery (P-011a); respons lama tanpa bidang ini dibaca 0. */
    val shippingAmount: Double = 0.0,
    val roundingAmount: Double = 0.0,
    val total: Double = 0.0,
    val status: String = "",
    val statusLabel: String = "",
    val paymentStatus: String = "",
    val paymentStatusLabel: String = "",
    val paymentMethod: String? = null,
    val paymentMethodLabel: String? = null,
    val cancelReason: String? = null,
    val canConfirm: Boolean = false,
    val canCancel: Boolean = false,
    val canAdvance: Boolean = false,
    val nextStatus: String? = null,
    val nextStatusLabel: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val confirmedAt: String? = null,
    val cancelledAt: String? = null,
    val reservationExpiresAt: String? = null,
    val items: List<OrderItemDto> = emptyList(),
    val payments: List<PaymentDto> = emptyList(),
    val statusHistory: List<OrderStatusHistoryDto> = emptyList(),
)

@Serializable
data class OrderSummaryDto(
    val id: String = "",
    val orderNo: String = "",
    val channel: String = "",
    val channelLabel: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val tableName: String? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    val total: Double = 0.0,
    val status: String = "",
    val statusLabel: String = "",
    val paymentStatus: String = "",
    val paymentStatusLabel: String = "",
    val paymentMethod: String? = null,
    val paymentMethodLabel: String? = null,
    val itemSummary: String = "",
    val pendingItemSummary: String? = null,
    val itemCount: Int = 0,
    val lineCount: Int = 0,
    val createdAt: String = "",
)

@Serializable
data class FinancialReport(
    val meta: FinancialMeta = FinancialMeta(),
    val income: IncomeStatement = IncomeStatement(),
    val balance: BalanceSheet? = null,
    val cashflow: CashFlow = CashFlow(),
)

@Serializable
data class FinancialMeta(
    val from: String = "",
    val to: String = "",
    val asOf: String = "",
    val periodOngoing: Boolean = false,
    val reconciliation: Reconciliation? = null,
    val periodClosed: PeriodClosed? = null,
    val notes: List<String> = emptyList(),
)

@Serializable
data class Reconciliation(val id: String = "", val date: String = "", val difference: Double = 0.0)

@Serializable
data class PeriodClosed(val yearMonth: String = "", val closedAt: String = "")

@Serializable
data class Revenue(val beverages: Double = 0.0, val food: Double = 0.0, val otherIncome: Double = 0.0, val refundPriorPeriod: Double = 0.0, val total: Double = 0.0)

@Serializable
data class OperatingExpenses(val salaries: Double = 0.0, val rent: Double = 0.0, val utilities: Double = 0.0, val depreciation: Double = 0.0, val other: Double = 0.0, val total: Double = 0.0)

@Serializable
data class IncomeStatement(
    val revenue: Revenue = Revenue(),
    val cogs: Double = 0.0,
    val grossProfit: Double = 0.0,
    val expenses: OperatingExpenses = OperatingExpenses(),
    val interestExpense: Double = 0.0,
    val legacyManualDepreciationCount: Int = 0,
    val zeroHppOrderCount: Int = 0,
    val zeroHppRevenue: Double = 0.0,
    val netProfit: Double = 0.0,
    val grossMargin: Double = 0.0,
    val netMargin: Double = 0.0,
    val expenseDataAvailable: Boolean = false,
)

@Serializable
data class CurrentAssets(val cash: Double = 0.0, val inventory: Double = 0.0, val total: Double = 0.0)

@Serializable
data class FixedAssets(val equipment: Double = 0.0, val accumulatedDepreciation: Double = 0.0, val netBookValue: Double = 0.0, val total: Double = 0.0)

@Serializable
data class Assets(val current: CurrentAssets = CurrentAssets(), val fixed: FixedAssets = FixedAssets(), val total: Double = 0.0)

@Serializable
data class Liabilities(
    val tradePayable: Double = 0.0, val bankLoan: Double = 0.0, val shortTerm: Double? = null, val longTerm: Double = 0.0,
    val unclassified: Double = 0.0, val interestPayable: Double = 0.0, val total: Double = 0.0,
)

@Serializable
data class Equity(val ownerCapital: Double = 0.0, val retainedEarnings: Double = 0.0, val total: Double = 0.0)

@Serializable
data class BalanceSheet(
    val asOf: String = "",
    val assets: Assets = Assets(),
    val liabilities: Liabilities = Liabilities(),
    val equity: Equity = Equity(),
    val totalLiabilitiesAndEquity: Double = 0.0,
    val isBalanced: Boolean = true,
    val difference: Double = 0.0,
    val negativeCash: Boolean = false,
    val depreciationWarning: Boolean = false,
    val openingBalancePending: Boolean = false,
)

@Serializable
data class Operating(
    val receipts: Double = 0.0, val supplierPayments: Double = 0.0, val rawMaterials: Double = 0.0, val salaries: Double = 0.0,
    val other: Double = 0.0, val interest: Double = 0.0, val total: Double = 0.0,
)

@Serializable
data class Investing(val equipmentPurchase: Double = 0.0, val equipmentSale: Double = 0.0, val total: Double = 0.0)

@Serializable
data class Financing(val debtReceived: Double = 0.0, val debtPaid: Double = 0.0, val capitalContribution: Double = 0.0, val drawings: Double = 0.0, val total: Double = 0.0)

@Serializable
data class CashFlow(
    val operating: Operating = Operating(),
    val investing: Investing = Investing(),
    val financing: Financing = Financing(),
    val netChange: Double = 0.0,
    val openingCash: Double? = null,
    val closingCash: Double? = null,
    val balanceSheetCash: Double? = null,
    val isReconciled: Boolean? = null,
    val supplierPaymentsAvailable: Boolean = false,
)

@Serializable
data class AuditMovement(
    val id: String = "",
    val date: String = "",
    val typeLabel: String = "",
    val quantity: Double = 0.0,
    val unit: String = "",
    val unitCost: Double? = null,
    val value: Double? = null,
    val runningAverage: Double = 0.0,
    val inputUnit: String? = null,
    val inputQuantity: Double? = null,
    val inputUnitCost: Double? = null,
    val inputLineTotal: Double? = null,
)

/** IngredientCostAuditItem web; juga dipakai untuk costMismatches dan ingredientsWithoutCostBounds. */
@Serializable
data class CostMismatch(
    val id: String = "",
    val name: String = "",
    val baseUnit: String = "",
    val currentCost: Double = 0.0,
    val currentStock: Double = 0.0,
    val minCostPerBaseUnit: Double? = null,
    val maxCostPerBaseUnit: Double? = null,
    val replayedCost: Double = 0.0,
    val costDifference: Double = 0.0,
    val movements: List<AuditMovement> = emptyList(),
)

@Serializable
data class AuditProduct(val id: String = "", val name: String = "", val orderCount: Int = 0, val affectedRevenue: Double = 0.0)

@Serializable
data class AuditOrder(val id: String = "", val orderNo: String = "", val total: Double = 0.0)

@Serializable
data class IngredientCostAudit(
    val ingredients: List<CostMismatch> = emptyList(),
    val anomalies: List<JsonElement> = emptyList(),
    val ingredientsWithoutCostBounds: List<CostMismatch> = emptyList(),
    val purchaseSpikes: List<JsonElement> = emptyList(),
    val costMismatches: List<CostMismatch> = emptyList(),
    val productsWithoutRecipe: List<AuditProduct> = emptyList(),
    val productsWithUntrackedRecipe: List<AuditProduct> = emptyList(),
    val zeroHppOrders: List<AuditOrder> = emptyList(),
)

@Serializable
data class BackfillOrder(val orderId: String = "", val orderNo: String = "", val confirmedAt: String? = null, val oldHpp: Double = 0.0, val newHpp: Double = 0.0, val difference: Double = 0.0)

@Serializable
data class BackfillSummary(
    val orderCount: Int = 0,
    val oldHpp: Double = 0.0,
    val newHpp: Double = 0.0,
    val difference: Double = 0.0,
    val grossProfitImpact: Double = 0.0,
    val inventoryImpact: Double = 0.0,
    val note: String = "",
)

@Serializable
data class HppBackfill(val orders: List<BackfillOrder> = emptyList(), val summary: BackfillSummary = BackfillSummary())

@Serializable
data class BankAccount(val id: String = "", val bankName: String = "", val accountNumber: String = "", val accountHolderName: String = "")

@Serializable
data class BillBusiness(val slug: String = "", val name: String = "", val current: Boolean = false, val planName: String = "", val trialEndsAt: String? = null, val amount: Double = 0.0)

@Serializable
data class SubscriptionBill(val total: Double = 0.0, val businesses: List<BillBusiness> = emptyList())

@Serializable
data class BillingOverview(
    val status: String = "",
    val planName: String = "",
    val subscriptionEndsAt: String? = null,
    val graceEndsAt: String? = null,
    val openInvoiceCount: Int = 0,
    val openInvoiceTotal: Double = 0.0,
    val bankAccounts: List<BankAccount> = emptyList(),
    val subscriptionBill: SubscriptionBill = SubscriptionBill(),
)

@Serializable
data class InvoiceProof(val id: String = "", val originalName: String = "")

@Serializable
data class InvoicePayment(val id: String = "", val amount: Double = 0.0, val paidAt: String = "")

@Serializable
data class Invoice(
    val id: String = "",
    val invoiceNo: String = "",
    val planName: String = "",
    val periodStart: String = "",
    val periodEnd: String = "",
    val dueAt: String = "",
    val baseAmount: Double = 0.0,
    val uniqueCode: Int = 0,
    val totalAmount: Double = 0.0,
    val status: String = "",
    val rejectionReason: String? = null,
    val proofs: List<InvoiceProof> = emptyList(),
    val payments: List<InvoicePayment> = emptyList(),
)

@Serializable
data class TenantNotification(val id: String = "", val type: String = "", val title: String = "", val message: String = "", val readAt: String? = null, val createdAt: String = "")

@Serializable
data class NotificationList(val items: List<TenantNotification> = emptyList(), val unreadCount: Int = 0)

@Serializable
data class ChannelSync(val id: String = "", val channel: String = "", val channelLabel: String = "", val status: String = "", val statusLabel: String = "")

@Serializable
data class TableSession(val id: String = "", val status: String = "")

@Serializable
data class TableQr(val dataUrl: String? = null, val url: String? = null, val token: String? = null)

@Serializable
data class TableQrItem(val id: String = "", val name: String = "", val url: String? = null, val dataUrl: String? = null)

@Serializable
data class TableStatus(val code: String = "", val label: String = "")

@Serializable
data class TableRequest(val id: String = "", val type: String = "", val typeLabel: String = "", val createdAt: String = "")

@Serializable
data class TableDto(
    val id: String = "",
    val name: String = "",
    val area: String = "",
    val areaLabel: String = "",
    val isActive: Boolean = true,
    val token: String? = null,
    val session: TableSession? = null,
    val status: TableStatus = TableStatus(),
    val orderCount: Int = 0,
    val pendingConfirmationCount: Int = 0,
    val unpaidTotal: Double = 0.0,
    val currentOrderCount: Int = 0,
    val currentTotal: Double = 0.0,
    val requests: List<TableRequest> = emptyList(),
)

@Serializable
data class PaymentMethodCount(val method: String = "", val label: String = "", val count: Int = 0)

@Serializable
data class DashboardKpis(
    val revenueToday: Double = 0.0,
    val paidCount: Int = 0,
    val activeOrders: Int = 0,
    val badProducts: Int = 0,
    val paymentMethods: List<PaymentMethodCount> = emptyList(),
)

@Serializable
data class IngredientUnit(val id: String = "", val name: String = "", val conversionFactor: Double = 0.0)

@Serializable
data class Ingredient(
    val id: String = "",
    val name: String = "",
    val baseUnit: String = "",
    val costPerBaseUnit: Double = 0.0,
    val minCostPerBaseUnit: Double? = null,
    val maxCostPerBaseUnit: Double? = null,
    val minStock: Double = 0.0,
    val currentStock: Double = 0.0,
    val reservedStock: Double = 0.0,
    val available: Double = 0.0,
    val status: String = "",
    val statusLabel: String = "",
    val units: List<IngredientUnit> = emptyList(),
)

@Serializable
data class StockMovement(
    val id: String = "",
    val ingredientName: String = "",
    val baseUnit: String = "",
    val typeLabel: String = "",
    val quantity: Double = 0.0,
    val isPhysical: Boolean = true,
    val reference: String = "",
    val reason: String = "",
    val actorName: String = "",
    val createdAt: String = "",
)

@Serializable
data class LowIngredient(
    val id: String = "",
    val name: String = "",
    val baseUnit: String = "",
    val currentStock: Double = 0.0,
    val minStock: Double = 0.0,
    val available: Double = 0.0,
    val statusLabel: String = "",
)

@Serializable
data class BadProduct(val id: String = "", val name: String = "", val categoryName: String = "", val reason: String = "")

@Serializable
data class DashboardServiceRequest(
    val id: String = "",
    val tableId: String = "",
    val tableName: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val createdAt: String = "",
)

@Serializable
data class DashboardData(
    val kpis: DashboardKpis = DashboardKpis(),
    val activeOrders: List<OrderSummaryDto> = emptyList(),
    val pendingOrders: List<OrderDto> = emptyList(),
    val lowIngredients: List<LowIngredient> = emptyList(),
    val badProducts: List<BadProduct> = emptyList(),
    val serviceRequests: List<DashboardServiceRequest> = emptyList(),
)

@Serializable
data class RevenuePoint(val key: String = "", val label: String = "", val revenue: Double = 0.0, val orderCount: Int = 0)

@Serializable
data class RevenueSeries(
    val daily: List<RevenuePoint> = emptyList(),
    val monthly: List<RevenuePoint> = emptyList(),
    val totalToday: Double = 0.0,
    val totalMonth: Double = 0.0,
    val paidToday: Int = 0,
)

@Serializable
data class TopProductRow(val name: String = "", val quantity: Double = 0.0, val revenue: Double = 0.0, val imageUrl: String = "")

@Serializable
data class ReceiptStore(
    val name: String = "",
    val address: String = "",
    val city: String = "",
    val phone: String = "",
    val email: String = "",
    val logoUrl: String? = null,
)

@Serializable
data class ReceiptResponse(
    val order: OrderDto = OrderDto(),
    val store: ReceiptStore = ReceiptStore(),
    val receipt: ReceiptSettings? = null,
    val printedAt: String = "",
)

// Login staf dan login akun (email) pemilik/manajer.
@Serializable
data class StaffLoginResponse(val token: String = "", val refreshToken: String = "", val staff: StaffDto = StaffDto())

@Serializable
data class PickerRole(val staffId: String = "", val role: String = "")

@Serializable
data class PickerTenant(
    val slug: String = "",
    val name: String = "",
    val logoUrl: String? = null,
    val outlets: Int = 0,
    val roles: List<PickerRole> = emptyList(),
)

@Serializable
data class TenantsResponse(val email: String? = null, val tenants: List<PickerTenant> = emptyList())

@Serializable
data class CreatedOrder(val order: OrderDto = OrderDto(), val duplicate: Boolean = false)

// Body request, sama dengan yang dikirim web.
@Serializable
data class OrderLineBody(val productId: String, val quantity: Int, val modifierIds: List<String>, val note: String)

@Serializable
data class CreateOrderBody(
    val idempotencyKey: String,
    val channel: String = "POS",
    val type: String,
    val tableId: String? = null,
    /** Nomor meja ketikan kasir (teks bebas, maks 16); tidak bersamaan dengan tableId. */
    val tableLabel: String? = null,
    val onlinePlatform: String? = null,
    val note: String,
    val discountPercent: Double,
    /** Persen layanan yang diubah kasir untuk pesanan ini; null = tarif toko. */
    val serviceRate: Double? = null,
    val serviceFee: com.ubykasir.pos.core.money.ServiceFee? = null,
    val shippingAmount: Double = 0.0,
    val paymentMethod: String,
    val complimentReason: String? = null,
    /** Jam penjualan di perangkat; hanya untuk pesanan dari antrean offline. */
    val offlineAt: String? = null,
    val lines: List<OrderLineBody>,
)

@Serializable
data class BusinessRevenue(
    val slug: String = "",
    val name: String = "",
    val current: Boolean = false,
    val outlets: Int = 0,
    val revenueToday: Double = 0.0,
    val revenueMonth: Double = 0.0,
    val paidToday: Int = 0,
)

@Serializable
data class BusinessesRevenue(val totalToday: Double = 0.0, val totalMonth: Double = 0.0, val businesses: List<BusinessRevenue> = emptyList())

/** Hanya kolom yang dipakai kartu langkah awal Beranda. */
@Serializable
data class IngredientSummary(val id: String = "", val currentStock: Double = 0.0)

@Serializable
data class ExpenseListResponse(val items: List<Expense> = emptyList(), val totals: List<ExpenseTotal> = emptyList())

@Serializable
data class Expense(
    val id: String = "",
    val date: String = "",
    val category: String = "",
    val categoryLabel: String = "",
    val description: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "",
    val paymentMethodLabel: String = "",
    val createdByName: String? = null,
    val voidedAt: String? = null,
    val voidReason: String? = null,
)

@Serializable
data class Supplier(val id: String = "", val name: String = "", val contact: String = "")

@Serializable
data class PurchaseItem(val ingredientName: String = "", val quantity: Double = 0.0, val unit: String = "")

@Serializable
data class Purchase(
    val id: String = "",
    val date: String = "",
    val reference: String? = null,
    val status: String = "",
    val statusLabel: String = "",
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val refundedAmount: Double = 0.0,
    val netPaidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val supplier: Supplier = Supplier(),
    val voidReason: String? = null,
    val items: List<PurchaseItem> = emptyList(),
)

@Serializable
data class PurchaseSummary(val totalAmount: Double = 0.0, val paidAmount: Double = 0.0, val outstanding: Double = 0.0)

@Serializable
data class PurchaseList(val items: List<Purchase> = emptyList(), val summary: PurchaseSummary = PurchaseSummary())

@Serializable
data class EquityEntry(
    val id: String = "",
    val date: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val amount: Double = 0.0,
    val paymentMethodLabel: String = "",
    val description: String = "",
    val createdByName: String? = null,
    val voidedAt: String? = null,
    val voidReason: String? = null,
)

@Serializable
data class EquityList(val items: List<EquityEntry> = emptyList(), val openingBalanceValue: Double = 0.0, val openingBalanceApplied: JsonElement? = null)

@Serializable
data class AssetLoanRef(val id: String = "", val lender: String = "")

@Serializable
data class FixedAsset(
    val id: String = "",
    val name: String = "",
    val acquisitionDate: String = "",
    val cost: Double = 0.0,
    val usefulLifeMonths: Int = 0,
    val salvageValue: Double = 0.0,
    val fundingSourceLabel: String = "",
    val loan: AssetLoanRef? = null,
    val monthlyDepreciation: Double = 0.0,
    val accumulatedDepreciation: Double = 0.0,
    val netBookValue: Double = 0.0,
    val voidedAt: String? = null,
)

@Serializable
data class LoanPaymentDto(val id: String = "", val date: String = "", val principalAmount: Double = 0.0, val interestAmount: Double = 0.0)

@Serializable
data class LoanInstallment(val id: String = "", val dueDate: String = "", val principalAmount: Double = 0.0, val interestAmount: Double = 0.0, val status: String = "")

@Serializable
data class Loan(
    val id: String = "",
    val lender: String = "",
    val principal: Double = 0.0,
    val disbursementDate: String = "",
    val annualRatePercent: Double = 0.0,
    val tenorMonths: Int = 0,
    val installmentMethod: String = "",
    val accrueInterest: Boolean = false,
    val status: String = "",
    val statusLabel: String = "",
    val paidPrincipal: Double = 0.0,
    val outstandingPrincipal: Double = 0.0,
    val paidInterest: Double = 0.0,
    val voidedAt: String? = null,
    val payments: List<LoanPaymentDto> = emptyList(),
    val installments: List<LoanInstallment> = emptyList(),
)

@Serializable
data class PeriodClose(
    val id: String = "",
    val yearMonth: String = "",
    val closedAt: String = "",
    val closedByName: String? = null,
    val note: String = "",
    val isClosed: Boolean = false,
    val reopenReason: String? = null,
)

@Serializable
data class CashCount(
    val id: String = "",
    val date: String = "",
    val sourceLabel: String = "",
    val countedAmount: Double = 0.0,
    val systemAmount: Double = 0.0,
    val difference: Double = 0.0,
    val status: String = "",
    val note: String = "",
    val adjustmentExpenseId: String? = null,
    val adjustmentOtherIncomeId: String? = null,
    val voidedAt: String? = null,
)

@Serializable
data class ExpenseTotal(val category: String = "", val count: Int = 0, val amount: Double = 0.0)

// Laporan (apps/web/lib/types.ts: DailyClosing, ReportSummary, dst.).

@Serializable
data class ClosingMethod(val method: String = "", val label: String = "", val amount: Double = 0.0, val items: Double = 0.0, val transactions: Int = 0)

@Serializable
data class ClosingCell(val amount: Double = 0.0, val quantity: Double = 0.0)

@Serializable
data class ClosingRow(
    val name: String = "",
    val category: String = "",
    val unitPrice: Double = 0.0,
    val imageUrl: String = "",
    val quantity: Double = 0.0,
    val subtotal: Double = 0.0,
    val cells: Map<String, ClosingCell> = emptyMap(),
)

@Serializable
data class DailyClosing(
    val date: String = "",
    val totalAmount: Double = 0.0,
    val transactions: Int = 0,
    val unpaidCount: Int = 0,
    val firstOrderAt: String? = null,
    val items: Double = 0.0,
    val adjustment: Double = 0.0,
    val methods: List<ClosingMethod> = emptyList(),
    val rows: List<ClosingRow> = emptyList(),
)

@Serializable
data class ReportSummary(val orderCount: Int = 0, val confirmedCount: Int = 0, val revenue: Double = 0.0, val hpp: Double = 0.0, val grossProfit: Double = 0.0)

@Serializable
data class SalesByChannelRow(val channel: String = "", val channelLabel: String = "", val orderCount: Int = 0, val total: Double = 0.0, val paidTotal: Double = 0.0)

@Serializable
data class IngredientUsageRow(val ingredientId: String = "", val ingredientName: String = "", val baseUnit: String = "", val used: Double = 0.0)

@Serializable
data class WasteRow(
    val id: String = "",
    val ingredientId: String = "",
    val ingredientName: String = "",
    val baseUnit: String = "",
    val type: String = "",
    val typeLabel: String = "",
    val quantity: Double = 0.0,
    val reason: String = "",
    val actorName: String = "",
    val createdAt: String = "",
)

@Serializable
data class StockReconciliationRow(
    val ingredientId: String = "",
    val ingredientName: String = "",
    val baseUnit: String = "",
    val book: Double = 0.0,
    val physical: Double = 0.0,
    val status: String = "",
)

@Serializable
data class OutletBody(val open: Boolean)

@Serializable
data class CashCountBody(val date: String, val source: String, val countedAmount: Double, val note: String)

@Serializable data class PushTokenBody(val token: String, val platform: String? = null)

@Serializable data class ProductImageUpload(val imageUrl: String = "")

/** Respons /store/qris: data URL foto QRIS toko, atau null bila belum diunggah. */
@Serializable
data class QrisDto(val imageUrl: String? = null)

@Serializable
data class QrisUploadBody(val dataUrl: String)

/** Menu masuk sebuah kategori bila itu kategori utamanya atau salah satu kategori tambahannya. */
fun ProductDto.inCategory(id: String) = category.id == id || extraCategories.any { it.id == id }

fun ProductDto.inCategoryName(name: String) = category.name == name || extraCategories.any { it.name == name }
