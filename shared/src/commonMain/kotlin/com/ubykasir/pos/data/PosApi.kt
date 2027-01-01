package com.ubykasir.pos.data

import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.serializer

/** Endpoint yang dipakai layar staf tahap pertama; path, query, dan body sama dengan apps/web. */
class PosApi(private val client: ApiClient) {
    // Login staf (apps/web/components/auth/login-client.tsx, auth-provider.tsx).
    suspend fun publicStaff(slug: String): List<PublicStaff> = client.get("/public/staff", authenticated = false, slug = slug)
    suspend fun publicStore(slug: String): PublicStoreResponse = client.get("/public/store", authenticated = false, slug = slug)
    suspend fun staffLogin(slug: String, staffId: String, pin: String): StaffLoginResponse =
        client.send(HttpMethod.Post, "/auth/staff/login", StaffLoginBody(staffId, pin), authenticated = false, slug = slug)
    suspend fun me(): StaffDto = client.get("/auth/me")
    /** Token diberikan eksplisit karena sesi lokal langsung dihapus tanpa menunggu balasan (auth-provider.tsx). */
    suspend fun logout(token: String) {
        client.request(HttpMethod.Post, "/auth/logout", serializer<JsonElement>(), token = token)
    }
    suspend fun hasLinkedAccount(): Boolean = client.get<LinkedAccount>("/auth/me/account").linked
    suspend fun switchTenant(): String = client.post<RedirectBody>("/auth/switch").redirectUrl

    // Shell, Beranda.
    suspend fun store(): StoreDto = client.get("/store")
    suspend fun entitlements(): Entitlements = client.get("/entitlements")
    suspend fun dashboard(): DashboardData = client.get("/dashboard")
    suspend fun revenue(): RevenueSeries = client.get("/dashboard/revenue")
    suspend fun topProducts(from: String, to: String): List<TopProductRow> =
        client.get("/reports/top-products" + buildQuery("limit" to 5, "from" to from, "to" to to))
    suspend fun businesses(): BusinessesRevenue = client.get("/dashboard/businesses")

    // Finance (apps/web/app/app/finance).
    suspend fun financialReport(query: String): FinancialReport = client.get("/reports/financial$query")
    suspend fun ingredientCostAudit(): IngredientCostAudit = client.get("/reports/ingredient-cost-audit")
    suspend fun hppBackfillDryRun(): HppBackfill = client.get("/reports/hpp-backfill/dry-run")
    suspend fun purchases(query: String): PurchaseList = client.get("/purchases$query")
    suspend fun suppliers(): List<Supplier> = client.get("/suppliers")
    suspend fun createSupplier(body: JsonObject): Supplier = client.send(HttpMethod.Post, "/suppliers", body)
    suspend fun createPurchase(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/purchases", body)
    suspend fun purchaseAction(id: String, action: String, body: JsonObject): JsonElement =
        client.send(HttpMethod.Post, "/purchases/${id.encodeURLPathPart()}/$action", body)
    suspend fun equity(query: String): EquityList = client.get("/equity$query")
    suspend fun createEquity(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/equity", body)
    suspend fun voidEquity(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/equity/${id.encodeURLPathPart()}/void", body)
    suspend fun fixedAssets(): List<FixedAsset> = client.get("/fixed-assets?limit=100")
    suspend fun createFixedAsset(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/fixed-assets", body)
    suspend fun voidFixedAsset(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/fixed-assets/${id.encodeURLPathPart()}/void", body)
    suspend fun loans(query: String): List<Loan> = client.get("/loans$query")
    suspend fun createLoan(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/loans", body)
    suspend fun loanAction(id: String, action: String, body: JsonObject, method: HttpMethod = HttpMethod.Post): JsonElement =
        client.send(method, "/loans/${id.encodeURLPathPart()}/$action", body)
    suspend fun periodCloses(): List<PeriodClose> = client.get("/period-closes")
    suspend fun closePeriod(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/period-closes", body)
    suspend fun reopenPeriod(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/period-closes/${id.encodeURLPathPart()}/reopen", body)
    suspend fun cashCounts(): List<CashCount> = client.get("/cash-counts")
    suspend fun cashCountAction(id: String, action: String, body: JsonObject): JsonElement =
        client.send(HttpMethod.Post, "/cash-counts/${id.encodeURLPathPart()}/$action", body)
    suspend fun expenses(query: String): ExpenseListResponse = client.get("/expenses$query")
    suspend fun createExpense(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/expenses", body)
    suspend fun voidExpense(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/expenses/${id.encodeURLPathPart()}/void", body)

    // Pengaturan (apps/web/app/app/settings).
    suspend fun updateStore(body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/store", body)
    suspend fun saveHours(body: JsonArray): JsonElement = client.send(HttpMethod.Put, "/store/hours", body)
    suspend fun addHoliday(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/store/holidays", body)
    suspend fun deleteHoliday(id: String): JsonElement = client.request(HttpMethod.Delete, "/store/holidays/${id.encodeURLPathPart()}", serializer<JsonElement>()).data
    suspend fun updateReceipt(body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/store/receipt", body)
    suspend fun staffList(): List<StaffDto> = allPages("/staff")
    suspend fun createStaff(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/staff", body)
    suspend fun setStaffStatus(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/staff/${id.encodeURLPathPart()}/status", body)
    suspend fun setStaffPin(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/staff/${id.encodeURLPathPart()}/pin", body)
    suspend fun auditLogs(): List<AuditLog> = client.get("/audit-logs?limit=50")

    // Tagihan (apps/web/app/app/billing).
    suspend fun billingOverview(): BillingOverview = client.get("/billing/overview")
    suspend fun invoices(): List<Invoice> = client.get("/billing/invoices?limit=30")
    suspend fun invoice(id: String): Invoice = client.get("/billing/invoices/${id.encodeURLPathPart()}")
    suspend fun billingNotifications(): NotificationList = client.get("/billing/notifications")
    suspend fun markNotificationsRead(): JsonElement = client.send(HttpMethod.Post, "/billing/notifications/read", JsonObject(emptyMap()))
    suspend fun switchPlan(body: JsonObject): Entitlements = client.send(HttpMethod.Post, "/billing/plan", body)

    // Website (apps/web/app/app/website) dan Pengaturan.
    suspend fun updateStoreSettings(body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/store/settings", body)
    suspend fun channelSyncs(): List<ChannelSync> = client.get("/channels/sync")
    suspend fun setChannelStatus(channel: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/channels/${channel.encodeURLPathPart()}/status", body)
    suspend fun resyncChannel(channel: String): JsonElement = client.request(HttpMethod.Post, "/channels/${channel.encodeURLPathPart()}/resync", serializer<JsonElement>()).data

    // Meja & QR (apps/web/app/app/tables).
    private fun tablePath(id: String, action: String) = "/tables/${id.encodeURLPathPart()}/$action"
    suspend fun createTable(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/tables", body)
    suspend fun tableAction(id: String, action: String, method: HttpMethod = HttpMethod.Post): JsonElement =
        client.request(method, tablePath(id, action), serializer<JsonElement>()).data
    suspend fun serveTableRequests(id: String): JsonElement = client.send(HttpMethod.Post, tablePath(id, "serve-requests"), JsonObject(emptyMap()))
    suspend fun tableQr(id: String): TableQr = client.get(tablePath(id, "qr"))
    suspend fun tableOrders(id: String): List<OrderDto> = client.get(tablePath(id, "orders"))
    suspend fun tableQrSheet(): List<TableQrItem> = client.get("/tables/qr-sheet")

    // Produk & HPP (apps/web/app/app/products).
    suspend fun manageProducts(): List<ProductDto> = allPages("/products?includeInactive=true")
    suspend fun categories(): List<CategoryRef> = allPages("/categories")
    suspend fun createCategory(body: JsonObject): CategoryRef = client.send(HttpMethod.Post, "/categories", body)
    suspend fun reorderCategories(ids: List<String>): JsonElement = client.send(HttpMethod.Put, "/categories/order", buildJsonObject { putJsonArray("ids") { ids.forEach { add(it) } } })
    suspend fun renameCategory(id: String, name: String): CategoryRef = client.send(HttpMethod.Patch, "/categories/${id.encodeURLPathPart()}", buildJsonObject { put("name", name) })
    suspend fun deleteCategory(id: String): JsonElement = client.request(HttpMethod.Delete, "/categories/${id.encodeURLPathPart()}", serializer<JsonElement>()).data
    suspend fun setProductChannels(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/products/${id.encodeURLPathPart()}/channels", body)
    suspend fun createProduct(body: JsonObject): ProductDto = client.send(HttpMethod.Post, "/products", body)
    suspend fun updateProduct(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/products/${id.encodeURLPathPart()}", body)
    suspend fun deleteProduct(id: String): ProductDto = client.request(HttpMethod.Delete, "/products/${id.encodeURLPathPart()}", serializer<ProductDto>()).data
    suspend fun purgeProduct(id: String): ProductDto = client.request(HttpMethod.Delete, "/products/${id.encodeURLPathPart()}/permanent", serializer<ProductDto>()).data
    suspend fun qris(): QrisDto = client.get("/store/qris")
    suspend fun saveQris(dataUrl: String): QrisDto = client.send(HttpMethod.Post, "/store/qris", QrisUploadBody(dataUrl))
    suspend fun deleteQris(): QrisDto = client.request(HttpMethod.Delete, "/store/qris", serializer<QrisDto>()).data
    suspend fun saveRecipe(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Put, "/products/${id.encodeURLPathPart()}/recipe", body)

    // Detail menu P-012 (apps/web/components/staff/menu-detail.tsx).
    suspend fun product(id: String): ProductDto = client.get(productPath(id))
    /** fetchAllPages web: halaman 100 sampai meta.totalPages. */
    private suspend inline fun <reified T> allPages(path: String): List<T> {
        val items = mutableListOf<T>()
        var page = 1
        while (true) {
            val result = client.getResult<List<T>>("$path${if ('?' in path) '&' else '?'}page=$page&limit=100")
            items += result.data
            if (result.meta == null || page >= result.meta.totalPages) return items
            page++
        }
    }
    suspend fun allActiveProducts(): List<ProductDto> = allPages("/products")
    suspend fun modifierGroups(): List<ModifierGroupFull> = allPages("/modifier-groups")
    suspend fun allModifiers(): List<ModifierDto> = allPages("/modifiers")
    suspend fun createProductGroup(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "${productPath(id)}/modifier-groups", body)
    suspend fun attachProductGroup(id: String, groupId: String): JsonElement = client.post("${productPath(id)}/modifier-groups/${groupId.encodeURLPathPart()}")
    suspend fun createProductOption(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "${productPath(id)}/modifier-options", body)
    suspend fun addProductModifiers(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Post, "${productPath(id)}/modifiers", body)
    suspend fun setProductModifiers(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Put, "${productPath(id)}/modifiers", body)
    suspend fun updateModifierGroup(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/modifier-groups/${id.encodeURLPathPart()}", body)
    suspend fun deleteModifierGroup(id: String): JsonElement = client.request(HttpMethod.Delete, "/modifier-groups/${id.encodeURLPathPart()}", serializer<JsonElement>()).data
    suspend fun setGroupModifiers(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Put, "/modifier-groups/${id.encodeURLPathPart()}/modifiers", body)
    suspend fun updateModifier(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/modifiers/${id.encodeURLPathPart()}", body)
    suspend fun deleteModifier(id: String): JsonElement = client.request(HttpMethod.Delete, "/modifiers/${id.encodeURLPathPart()}", serializer<JsonElement>()).data
    private fun productPath(id: String) = "/products/${id.encodeURLPathPart()}"

    // Inventori (apps/web/app/app/inventory).
    suspend fun ingredients(limit: Int = 100): List<Ingredient> = client.get("/ingredients?limit=$limit&active=true")
    suspend fun stockMovements(query: String): List<StockMovement> = client.get("/stock-movements$query")
    suspend fun ingredientAction(id: String, action: String, body: JsonObject): JsonElement =
        client.send(HttpMethod.Post, "/ingredients/${id.encodeURLPathPart()}/$action", body)
    suspend fun updateIngredient(id: String, body: JsonObject): JsonElement = client.send(HttpMethod.Patch, "/ingredients/${id.encodeURLPathPart()}", body)
    suspend fun createIngredient(body: JsonObject): JsonElement = client.send(HttpMethod.Post, "/ingredients", body)

    // Laporan (apps/web/app/app/reports).
    suspend fun dailyClosing(date: String): DailyClosing = client.get("/reports/daily-closing?date=$date")
    suspend fun setOutletOpen(open: Boolean): StoreDto = client.send(HttpMethod.Patch, "/store/outlet", OutletBody(open))
    suspend fun saveCashCount(body: CashCountBody): JsonElement = client.send(HttpMethod.Post, "/cash-counts", body)
    suspend fun reportSummary(query: String): ReportSummary = client.get("/reports/summary$query")
    suspend fun salesByChannel(query: String): List<SalesByChannelRow> = client.get("/reports/sales-by-channel$query")
    suspend fun periodTopProducts(from: String, to: String, channel: String): List<TopProductRow> =
        client.get("/reports/top-products" + buildQuery("from" to from, "to" to to, "channel" to channel, "limit" to 8))
    suspend fun waste(query: String): List<WasteRow> = client.get("/reports/waste$query")
    suspend fun ingredientUsage(query: String): List<IngredientUsageRow> = client.get("/reports/ingredient-usage$query")
    suspend fun stockReconciliation(): List<StockReconciliationRow> = client.get("/reports/stock-reconciliation")

    // Kartu langkah awal (onboarding-card.tsx).
    suspend fun onboardingProducts(): List<ProductDto> = allPages("/products")
    suspend fun onboardingCategories(): List<JsonElement> = client.get("/categories?limit=1")
    suspend fun onboardingExpenses(): ExpenseListResponse = client.get("/expenses?limit=1")
    suspend fun onboardingIngredients(): List<IngredientSummary> = allPages("/ingredients?active=true")

    /** JPEG yang sudah dikecilkan di perangkat; mengembalikan imageUrl untuk form produk. */
    suspend fun uploadProductImage(jpeg: ByteArray): String =
        client.request(HttpMethod.Post, "/products/images", ProductImageUpload.serializer(), jpeg = jpeg).data.imageUrl

    suspend fun serviceRequests(): List<DashboardServiceRequest> = client.get("/service-requests?status=PENDING&limit=50")

    suspend fun registerPushToken(token: String, platform: String) {
        client.send<JsonElement, PushTokenBody>(HttpMethod.Post, "/devices/push-token", PushTokenBody(token, platform))
    }

    suspend fun removePushToken(token: String) {
        client.send<JsonElement, PushTokenBody>(HttpMethod.Post, "/devices/push-token/remove", PushTokenBody(token))
    }

    suspend fun serveRequest(requestId: String) {
        client.post<JsonElement>("/service-requests/${requestId.encodeURLPathPart()}/serve")
    }

    // Kasir.
    suspend fun tables(activeOnly: Boolean): List<TableDto> =
        allPages(if (activeOnly) "/tables?active=true" else "/tables")
    suspend fun products(): List<ProductDto> = allPages("/products?includeInactive=false")
    suspend fun createOrder(body: CreateOrderBody): CreatedOrder = client.send(HttpMethod.Post, "/orders", body)
    suspend fun addItems(orderNo: String, lines: List<OrderLineBody>): OrderDto =
        client.send(HttpMethod.Post, "${orderPath(orderNo)}/items", AddItemsBody(lines))
    suspend fun tableOpenOrders(tableLabel: String): List<OrderSummaryDto> =
        client.get("/orders" + buildQuery("tableLabel" to tableLabel, "paymentStatus" to "UNPAID", "limit" to 10))

    // Pesanan dan Dapur.
    suspend fun orders(channel: String? = null, status: String? = null, paymentStatus: String? = null): ApiResult<List<OrderSummaryDto>> =
        client.getResult(
            "/orders" + buildQuery("page" to 1, "limit" to 100, "channel" to channel, "status" to status, "paymentStatus" to paymentStatus),
        )
    suspend fun kitchenOrders(): List<OrderSummaryDto> = client.get("/orders?limit=100")
    suspend fun order(orderNo: String): OrderDto = client.get(orderPath(orderNo))
    /** Berkas gambar toko (logo) apa adanya, untuk dicetak di struk. */
    suspend fun mediaBytes(url: String): ByteArray = client.bytes(ApiConfig.imageUrl(url))
    suspend fun receipt(orderNo: String): ReceiptResponse = client.get("${orderPath(orderNo)}/receipt")
    suspend fun updateStatus(orderNo: String, status: String): OrderDto =
        client.send(HttpMethod.Patch, "${orderPath(orderNo)}/status", StatusBody(status, ""))
    suspend fun confirm(orderNo: String): OrderDto = client.post("${orderPath(orderNo)}/confirm")
    suspend fun pay(orderNo: String, method: String): OrderDto =
        client.send(HttpMethod.Post, "${orderPath(orderNo)}/payments", PayBody(method))
    suspend fun cancel(orderNo: String, reason: String, returnStock: Boolean = false): OrderDto =
        client.send(HttpMethod.Post, "${orderPath(orderNo)}/cancel", CancelBody(reason.ifEmpty { "Dibatalkan staf" }, returnStock))
    suspend fun refund(orderNo: String, reason: String): OrderDto =
        client.send(HttpMethod.Post, "${orderPath(orderNo)}/refund", ReasonBody(reason.ifEmpty { "Refund staf" }))
    suspend fun updateItem(orderNo: String, itemId: String, quantity: Int, note: String, reason: String): OrderDto =
        client.send(HttpMethod.Patch, "${orderPath(orderNo)}/items/${itemId.encodeURLPathPart()}", ItemEditBody(quantity, note.trim(), reason.trim()))

    private fun orderPath(orderNo: String) = "/orders/${orderNo.encodeURLPathPart()}"
}

@Serializable internal data class StaffLoginBody(val staffId: String, val pin: String)
@Serializable internal data class LinkedAccount(val linked: Boolean = false)
@Serializable internal data class RedirectBody(val redirectUrl: String = "")
@Serializable internal data class AddItemsBody(val lines: List<OrderLineBody>)
@Serializable internal data class StatusBody(val status: String, val note: String)
@Serializable internal data class PayBody(val method: String)
@Serializable internal data class CancelBody(val reason: String, val returnStock: Boolean)
@Serializable internal data class ReasonBody(val reason: String)
@Serializable internal data class ItemEditBody(val quantity: Int, val note: String, val reason: String)
