package com.ubykasir.pos.ui

import com.ubykasir.pos.data.AccountAuth
import com.ubykasir.pos.data.ApiClient
import com.ubykasir.pos.data.OrderDto
import com.ubykasir.pos.data.OrderItemDto
import com.ubykasir.pos.data.OrderSummaryDto
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.ProductDto
import com.ubykasir.pos.data.PublicStaff
import com.ubykasir.pos.data.SecureStore
import com.ubykasir.pos.data.Session
import com.ubykasir.pos.ui.home.HomeViewModel
import com.ubykasir.pos.ui.home.homeTabCounts
import com.ubykasir.pos.ui.home.onboardingSteps
import com.ubykasir.pos.ui.kds.KdsViewModel
import com.ubykasir.pos.ui.kds.kdsBoard
import com.ubykasir.pos.ui.login.AccountLoginViewModel
import com.ubykasir.pos.ui.login.PinLoginViewModel
import com.ubykasir.pos.ui.login.AccountStep
import com.ubykasir.pos.ui.inventory.InventoryKpis
import com.ubykasir.pos.ui.inventory.InventoryViewModel
import com.ubykasir.pos.ui.inventory.inventoryKpis
import com.ubykasir.pos.ui.products.ProductView
import com.ubykasir.pos.ui.products.ProductsViewModel
import com.ubykasir.pos.ui.products.RecipeRow
import com.ubykasir.pos.ui.tables.TableCounts
import com.ubykasir.pos.ui.tables.TablesViewModel
import com.ubykasir.pos.ui.tables.tableCounts
import com.ubykasir.pos.ui.tables.tableDetail
import com.ubykasir.pos.ui.tables.tablePill
import com.ubykasir.pos.ui.website.WebsiteViewModel
import com.ubykasir.pos.ui.settings.SettingsViewModel
import com.ubykasir.pos.ui.settings.StaffForm
import com.ubykasir.pos.ui.finance.FinanceViewModel
import com.ubykasir.pos.ui.finance.ExpensesViewModel
import com.ubykasir.pos.ui.finance.CashCountsViewModel
import com.ubykasir.pos.ui.finance.CountActions
import com.ubykasir.pos.ui.finance.PeriodCloseViewModel
import com.ubykasir.pos.ui.finance.CostAuditViewModel
import com.ubykasir.pos.ui.finance.FixedAssetsViewModel
import com.ubykasir.pos.ui.finance.EquityViewModel
import com.ubykasir.pos.ui.finance.EquityDraft
import com.ubykasir.pos.ui.finance.LoansViewModel
import com.ubykasir.pos.ui.finance.LoanPayment
import com.ubykasir.pos.ui.finance.PurchasesViewModel
import com.ubykasir.pos.ui.finance.PurchaseActions
import com.ubykasir.pos.ui.finance.PurchaseItemDraft
import com.ubykasir.pos.ui.finance.PurchasePay
import com.ubykasir.pos.ui.finance.auditSummary
import com.ubykasir.pos.ui.finance.auditInputLine
import com.ubykasir.pos.ui.finance.auditIngredientLine
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.billing.BillingViewModel
import com.ubykasir.pos.ui.billing.invoiceTone
import com.ubykasir.pos.ui.billing.planTargets
import com.ubykasir.pos.ui.components.BadgeTone
import com.ubykasir.pos.ui.orders.OrderDetailViewModel
import com.ubykasir.pos.ui.orders.OrdersViewModel
import com.ubykasir.pos.ui.orders.itemEditRules
import com.ubykasir.pos.ui.orders.statusPill
import com.ubykasir.pos.ui.pos.PosEvent
import com.ubykasir.pos.ui.pos.PosViewModel
import com.ubykasir.pos.ui.pos.MAX_ITEM_NOTE_LENGTH
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Toast
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private class MemorySecureStore : SecureStore {
        val values = mutableMapOf<String, String>()
        override fun get(key: String) = values[key]
        override fun put(key: String, value: String?) {
            if (value == null) values.remove(key) else values[key] = value
        }
    }

    /** DataStore dalam memori: persistensi berkas sudah dites di DataTest; di sini cukup perilaku Session. */
    private class MemoryPreferences : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }

    private val secure = MemorySecureStore()
    private val requests = mutableListOf<HttpRequestData>()
    private val routes = mutableMapOf<String, () -> Pair<HttpStatusCode, String>>()
    private val toasts = Toasts()
    private val invalidations = Invalidations()
    private val shown = mutableListOf<Toast>()
    private lateinit var engine: MockEngine
    private lateinit var session: Session
    private lateinit var api: PosApi

    private fun route(key: String, status: HttpStatusCode = HttpStatusCode.OK, data: () -> String) {
        routes[key] = { status to if (status.value < 400) """{"success":true,"data":${data()}}""" else data() }
    }

    private fun HttpRequestData.json() = Json.parseToJsonElement((body as TextContent).text).jsonObject

    /** MockEngine dan DataStore memakai dispatcher tes agar advanceUntilIdle ikut menunggu I/O. */
    private fun TestScope.setup(): Now {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        engine = MockEngine(
            MockEngineConfig().apply {
                this.dispatcher = dispatcher
                addHandler { request ->
                    requests += request
                    val key = "${request.method.value} ${request.url.encodedPath.removePrefix("/api/v1")}"
                    val (status, body) = routes[key]?.invoke()
                        ?: (HttpStatusCode.NotFound to """{"success":false,"error":{"code":"NOT_FOUND","message":"tidak ada rute $key"}}""")
                    respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                }
            },
        )
        session = Session(secure, MemoryPreferences())
        api = PosApi(ApiClient(engine, session))
        backgroundScope.launch { toasts.events.collect { shown += it } }
        return Now { testScheduler.currentTime }
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun appStartResolvesStoreAndSession() = runTest {
        setup()
        assertEquals(AuthState.NeedsStore, AppViewModel(api, session).also { advanceUntilIdle() }.state.value)

        // Dibuka ulang saat online: selalu mulai dari pilih peran, sesi lama dicabut di server dan perangkat.
        session.signIn("kopisore", "jwt-1")
        route("GET /auth/me") { """{"id":"st1","name":"Rina","role":"CASHIER"}""" }
        route("POST /auth/logout") { "null" }
        assertEquals(AuthState.SignedOut("kopisore"), AppViewModel(api, session).also { advanceUntilIdle() }.state.value)
        assertNull(secure.values["pos.token"])
        assertEquals("Bearer jwt-1", requests.last { it.url.encodedPath.endsWith("/auth/logout") }.headers[HttpHeaders.Authorization])

        // Setelah login akun (handoff), reload() memuat staf tanpa memaksa pilih peran lagi.
        val vm = AppViewModel(api, session).also { advanceUntilIdle() }
        session.signIn("kopisore", "jwt-2")
        vm.reload()
        advanceUntilIdle()
        val signedIn = vm.state.value
        assertIs<AuthState.SignedIn>(signedIn)
        assertEquals("Rina", signedIn.staff.name)

        session.signIn("kopisore", "jwt-3")
        // Gagal apa pun saat /auth/me berarti token dihapus, sama dengan auth-provider.tsx.
        routes.remove("GET /auth/me")
        val app = AppViewModel(api, session).also { advanceUntilIdle() }
        assertEquals(AuthState.SignedOut("kopisore"), app.state.value)
        assertNull(secure.values["pos.token"])
    }

    @Test
    fun appStartOfflineKeepsSessionAndUsesLastStaff() = runTest {
        setup()
        session.signIn("kopisore", "jwt-1")
        val offline = com.ubykasir.pos.data.OfflineStore(MemoryPreferences(), session, api, toasts, invalidations, backgroundScope)
        val down: () -> Pair<HttpStatusCode, String> = { throw IllegalStateException("tidak ada koneksi") }

        // Belum pernah online di perangkat ini: tidak bisa masuk, tetapi token tidak dihapus.
        routes["GET /auth/me"] = down
        assertEquals(AuthState.SignedOut("kopisore"), AppViewModel(api, session, offline).also { advanceUntilIdle() }.state.value)
        assertEquals("jwt-1", secure.values["pos.token"])

        // Login PIN (tanpa /auth/me) juga menyimpan staf untuk dibuka offline.
        AppViewModel(api, session, offline).also { advanceUntilIdle() }.onSignedIn(com.ubykasir.pos.data.StaffDto(id = "st1", name = "Rina", role = "CASHIER"))
        advanceUntilIdle()
        val offlineStart = AppViewModel(api, session, offline).also { advanceUntilIdle() }.state.value
        assertIs<AuthState.SignedIn>(offlineStart)
        assertEquals("Rina", offlineStart.staff.name)
    }

    @Test
    fun logoutSendsTokenAndClearsSession() = runTest {
        setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /auth/me") { """{"id":"st1","name":"Rina","role":"CASHIER"}""" }
        route("POST /auth/logout") { "null" }
        val app = AppViewModel(api, session).also { advanceUntilIdle() }

        app.logout()
        assertEquals(AuthState.SignedOut("kopisore"), app.state.value)
        assertNull(session.token.value)
        advanceUntilIdle()
        assertEquals("Bearer jwt-1", requests.last { it.url.encodedPath.endsWith("/auth/logout") }.headers[HttpHeaders.Authorization])
    }

    @Test
    fun deviceSetupPicksOutletAfterEmailCodeThenStaffPinLogin() = runTest {
        setup()
        routes["POST /auth/login"] = { HttpStatusCode.OK to """{"success":true,"data":{"sent":true}}""" }
        routes["POST /auth/login/verify"] = { HttpStatusCode.OK to """{"success":true,"data":{"redirectUrl":"/pilih-tenant"}}""" }
        val two = """{"success":true,"data":{"email":"owner@x.id","tenants":[
            {"slug":"kopisore","name":"Kopi Sore","logoUrl":null,"outlets":1,"roles":[{"staffId":"s1","role":"OWNER"}]},
            {"slug":"warkopujo","name":"Warkop Ujo","logoUrl":null,"outlets":2,"roles":[{"staffId":"s2","role":"MANAGER"}]}]}}"""
        routes["GET /auth/tenants"] = { HttpStatusCode.OK to two }
        val vm = AccountLoginViewModel(AccountAuth(engine, session), session, setup = true)
        vm.onIdentifier("owner@x.id")
        vm.onPassword("rahasia")
        vm.submit()
        advanceTimeBy(100)
        assertEquals(AccountStep.CODE, vm.state.value.step)
        vm.onCode("123456")
        vm.verify()
        advanceTimeBy(100)
        // Lebih dari satu outlet: menunggu pilihan, belum ada yang disimpan.
        assertEquals(AccountStep.PICKER, vm.state.value.step)
        assertNull(vm.state.value.tenant)
        assertNull(vm.state.value.storeChosen)
        assertNull(session.tenantSlug.value)

        vm.chooseTenant(vm.tenants.value!!.tenants[1])
        advanceTimeBy(100)
        assertEquals("warkopujo", vm.state.value.storeChosen)
        assertEquals("warkopujo", session.tenantSlug.value)
        // Pilih outlet tidak memakai PIN akun: staf memilih dirinya sendiri di daftar staf outlet.
        assertTrue(requests.none { it.url.encodedPath.endsWith("/auth/select-tenant") })
        vm.cancelCode()

        // Satu outlet: langsung dipilih tanpa layar pilih outlet.
        routes["GET /auth/tenants"] = { HttpStatusCode.OK to """{"success":true,"data":{"email":"owner@x.id","tenants":[
            {"slug":"kopisore","name":"Kopi Sore","logoUrl":null,"outlets":1,"roles":[{"staffId":"s1","role":"OWNER"}]}]}}""" }
        val single = AccountLoginViewModel(AccountAuth(engine, session), session, setup = true)
        single.openPicker()
        advanceTimeBy(100)
        assertEquals("kopisore", single.state.value.storeChosen)
        assertEquals("kopisore", session.tenantSlug.value)
    }

    @Test
    fun inventoryFormsSendWebBodiesAndInvalidate() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val invalidated = mutableListOf<Set<String>>()
        backgroundScope.launch { invalidations.events.collect { invalidated += it } }
        route("GET /ingredients") {
            """[{"id":"i1","name":"Susu","baseUnit":"ml","costPerBaseUnit":20,"minCostPerBaseUnit":null,"maxCostPerBaseUnit":30,
               "minStock":500,"currentStock":1250.5,"reservedStock":100,"available":1150.5,"status":"SAFE","statusLabel":"Aman",
               "units":[{"id":"u1","name":"liter","conversionFactor":1000}]},
               {"id":"i2","name":"Gula","baseUnit":"g","currentStock":0,"status":"OUT","statusLabel":"Habis","units":[]}]"""
        }
        route("POST /ingredients/i1/restock") { """{"id":"i1"}""" }
        route("POST /ingredients/i1/adjustment") { """{"id":"i1"}""" }
        route("PATCH /ingredients/i1") { """{"id":"i1"}""" }
        route("POST /ingredients") { """{"id":"i3"}""" }
        fun sent() = requests.last { it.method != HttpMethod.Get }
        val vm = InventoryViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.ingredients.state.collect {} }
        runCurrent()
        assertEquals(InventoryKpis(total = 2, low = 0, out = 1, reserved = 1), inventoryKpis(vm.ingredients.value.data!!))

        // Stok masuk: tanpa harga beli > 0 tidak bisa disimpan; satuan beli dan harga ikut dikirim.
        vm.openRestock()
        assertEquals("i1", vm.state.value.restock.ingredientId)
        vm.setRestock(vm.state.value.restock.copy(quantity = "2", unitId = "u1"))
        assertFalse(vm.canSave())
        vm.setRestock(vm.state.value.restock.copy(purchasePrice = "15000"))
        assertTrue(vm.canSave())
        vm.save()
        runCurrent()
        val restock = sent().json()
        assertEquals(2.0, restock["quantity"]!!.jsonPrimitive.double)
        assertEquals("u1", restock["unitId"]!!.jsonPrimitive.content)
        assertEquals(15000.0, restock["purchasePrice"]!!.jsonPrimitive.double)
        assertEquals("Stok masuk", restock["note"]!!.jsonPrimitive.content)
        assertEquals(Toast("Stok masuk dicatat.", ToastTone.SUCCESS), shown.last())
        assertNull(vm.state.value.mode)
        assertEquals(setOf("ingredients", "stock-movements", "products", "dashboard"), invalidated.last())

        // Penyesuaian: hitungan fisik diisi dari stok saat ini seperti String(number) di web.
        vm.openAdjustment(vm.ingredients.value.data!![0])
        assertEquals("1250.5", vm.state.value.adjustment.newPhysicalStock)
        assertFalse(vm.canSave())
        vm.setAdjustment(vm.state.value.adjustment.copy(reason = "stok opname"))
        vm.save()
        runCurrent()
        assertEquals("""{"newPhysicalStock":1250.5,"reason":"stok opname"}""", (sent().body as TextContent).text)

        // Batas biaya: kosong = null (tanpa batas).
        vm.openBounds(vm.ingredients.value.data!![0])
        assertEquals("30", vm.state.value.bounds.maxCostPerBaseUnit)
        vm.setBounds(vm.state.value.bounds.copy(maxCostPerBaseUnit = " "))
        vm.save()
        runCurrent()
        assertEquals("""{"costPerBaseUnit":20.0,"minCostPerBaseUnit":null,"maxCostPerBaseUnit":null}""", (sent().body as TextContent).text)

        // Bahan baru: satuan beli hanya bila nama dan konversi > 0.
        vm.openNew()
        vm.setNewIngredient(vm.state.value.newIngredient.copy(name = "Kopi", purchaseUnitName = "kg", purchaseUnitFactor = "abc"))
        vm.save()
        runCurrent()
        val created = sent().json()
        assertEquals("g", created["baseUnit"]!!.jsonPrimitive.content)
        assertEquals(0, created["purchaseUnits"]!!.jsonArray.size)
        assertEquals(Toast("Bahan baru ditambahkan.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun productStatusFilterActivateAndPermanentDelete() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"status":"ACTIVE","features":{"hpp":true,"inv":true}}""" }
        route("GET /products") {
            """[{"id":"p1","name":"Kopi","category":{"id":"c1","name":"Coffee"},"price":18000,"isActive":true},
               {"id":"p0","name":"Lama","category":{"id":"c1","name":"Coffee"},"price":9000,"isActive":false}]"""
        }
        route("GET /categories") { """[{"id":"c1","name":"Coffee"}]""" }
        route("GET /ingredients") { "[]" }
        route("PATCH /products/p0") { """{"id":"p0","name":"Lama"}""" }
        route("DELETE /products/p0/permanent") { """{"id":"p0","name":"Lama"}""" }
        route("DELETE /products/p1/permanent") { """{"id":"p1","name":"Kopi"}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.categories.state.collect {} }
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        fun sent() = requests.last { it.method != HttpMethod.Get }

        // Bawaan: hanya aktif; hitungan kedua filter tersedia.
        assertEquals(listOf("p1"), vm.visibleProducts().map { it.id })
        assertEquals(1, vm.activeCount())
        assertEquals(1, vm.inactiveCount())
        vm.setView(ProductView.INACTIVE)
        assertEquals(listOf("p0"), vm.visibleProducts().map { it.id })

        // Aktifkan: PATCH isActive true.
        vm.activate(vm.visibleProducts()[0])
        runCurrent()
        assertEquals("""{"isActive":true}""", (sent().body as TextContent).text)
        assertEquals(Toast("Produk Lama diaktifkan.", ToastTone.SUCCESS), shown.last())

        // Hapus permanen: batal tidak memanggil API; konfirmasi memanggil DELETE /permanent (juga untuk menu aktif).
        val before = requests.size
        vm.askPurge(vm.visibleProducts()[0])
        vm.askPurge(null)
        assertEquals(before, requests.size)
        vm.askPurge(vm.visibleProducts()[0])
        vm.purgeProduct()
        runCurrent()
        assertEquals("/api/v1/products/p0/permanent", sent().url.encodedPath)
        assertEquals(HttpMethod.Delete, sent().method)
        assertEquals(Toast("Produk Lama dihapus permanen.", ToastTone.SUCCESS), shown.last())
        assertNull(vm.state.value.purgeProduct)

        vm.setView(ProductView.ACTIVE)
        vm.askPurge(vm.visibleProducts()[0])
        vm.purgeProduct()
        runCurrent()
        assertEquals("/api/v1/products/p1/permanent", sent().url.encodedPath)
    }

    @Test
    fun productFormsSendWebBodies() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent() = requests.last { it.method != HttpMethod.Get }
        fun body() = (sent().body as TextContent).text
        var inventory = true
        route("GET /entitlements") { """{"status":"ACTIVE","features":{"hpp":$inventory,"inv":$inventory,"qr":true}}""" }
        route("GET /products") {
            """[{"id":"p1","name":"Kopi","category":{"id":"c1","name":"Coffee"},"price":18000,"isTracked":true,"isActive":true,
               "publishedChannels":{"POS":true,"QR":false,"WEB":true},"recipe":[{"ingredientId":"i1","quantity":0.5}],"hpp":6000,"marginPercent":66.7},
               {"id":"p0","name":"Lama","isActive":false}]"""
        }
        route("GET /categories") { """[{"id":"c1","name":"Coffee"}]""" }
        route("GET /ingredients") { "[]" }
        route("PATCH /products/p1/channels") { """{"id":"p1"}""" }
        route("POST /categories") { """{"id":"c2","name":"Tea"}""" }
        route("POST /products") { """{"id":"p2","name":"Latte","price":25000,"isTracked":true,"recipe":[]}""" }
        route("PUT /products/p2/recipe") { """{"id":"p2"}""" }
        route("DELETE /products/p1") { """{"id":"p1","name":"Kopi"}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.categories.state.collect {} }
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        // Produk nonaktif (dihapus) disembunyikan.
        assertEquals(listOf("p1"), vm.visibleProducts().map { it.id })
        assertFalse(vm.manualHpp())

        vm.toggleChannel(vm.visibleProducts()[0], "QR", true)
        runCurrent()
        assertEquals("""{"channels":["POS","QR","WEB"]}""", body())
        assertEquals(Toast("Publikasi produk diperbarui.", ToastTone.SUCCESS), shown.last())

        vm.openNew()
        vm.setCategoryName("Tea")
        vm.createCategory()
        runCurrent()
        assertEquals("""{"name":"Tea"}""", body())
        assertEquals("c2", vm.state.value.productForm.categoryId)

        vm.setProductForm(vm.state.value.productForm.copy(name = "Latte", price = "0"))
        assertFalse(vm.canCreate())
        vm.setProductForm(vm.state.value.productForm.copy(price = "25000"))
        vm.createProduct()
        runCurrent()
        val created = sent().json()
        assertEquals(true, created["isTracked"]!!.jsonPrimitive.boolean)
        assertNull(created["costPrice"])
        assertNull(created["stockQty"])
        assertEquals("[\"POS\",\"QR\",\"WEB\"]", created["publishedChannels"].toString())
        assertEquals(Toast("Produk baru dibuat. Lengkapi resepnya.", ToastTone.SUCCESS), shown.last())
        assertEquals("p2", vm.state.value.recipeProduct?.id)

        // Resep: baris tanpa bahan atau qty <= 0 dibuang.
        vm.addRecipeRow()
        vm.updateRecipeRow(0, RecipeRow("i1", "2"))
        vm.addRecipeRow()
        vm.updateRecipeRow(1, RecipeRow("", "5"))
        vm.addRecipeRow()
        vm.updateRecipeRow(2, RecipeRow("i2", "0"))
        vm.saveRecipe()
        runCurrent()
        assertEquals("""{"isTracked":true,"items":[{"ingredientId":"i1","quantity":2.0}]}""", body())

        vm.askDelete(vm.visibleProducts()[0])
        vm.deleteProduct()
        runCurrent()
        assertEquals(Toast("Produk Kopi dinonaktifkan.", ToastTone.SUCCESS), shown.last())

        // Paket tanpa Inventori: HPP manual dan QTY bilangan bulat wajib.
        inventory = false
        route("POST /products") { """{"id":"p3","name":"Teh"}""" }
        route("PATCH /products/p1") { """{"id":"p1"}""" }
        val basic = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { basic.entitlements.state.collect {} }
        backgroundScope.launch { basic.categories.state.collect {} }
        runCurrent()
        assertTrue(basic.manualHpp())
        basic.openNew()
        basic.setProductForm(basic.state.value.productForm.copy(name = "Teh", price = "8000", stockQty = "1.5"))
        assertFalse(basic.canCreate())
        basic.setProductForm(basic.state.value.productForm.copy(stockQty = "3"))
        basic.createProduct()
        runCurrent()
        val manual = sent().json()
        assertEquals(false, manual["isTracked"]!!.jsonPrimitive.boolean)
        assertEquals(3.0, manual["stockQty"]!!.jsonPrimitive.double)
        assertNull(manual["costPrice"])
        assertEquals(Toast("Produk baru dibuat.", ToastTone.SUCCESS), shown.last())
        assertNull(basic.state.value.recipeProduct)

        basic.openEdit(vm.visibleProducts()[0])
        assertEquals("18000", basic.state.value.editForm.price)
        assertFalse(basic.canEdit()) // stockQty kosong
        basic.setEditForm(basic.state.value.editForm.copy(stockQty = "4"))
        basic.saveEdit()
        runCurrent()
        assertEquals("null", sent().json()["costPrice"].toString())
        assertEquals(Toast("Produk disimpan. HPP pesanan lama tidak berubah.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun tablesActionsMatchWeb() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent() = requests.last { it.method != HttpMethod.Get }
        val invalidated = mutableListOf<Set<String>>()
        backgroundScope.launch { invalidations.events.collect { invalidated += it } }
        route("GET /tables") {
            """[{"id":"t1","name":"Meja 01","area":"INDOOR","areaLabel":"Indoor","isActive":true,"status":{"code":"BILL","label":"Minta bill"},
                 "session":{"id":"s1","status":"OPEN"},"currentOrderCount":2,"currentTotal":54000,"unpaidTotal":54000},
                {"id":"t2","name":"Meja 02","area":"OUTDOOR","areaLabel":"Outdoor","isActive":true,"status":{"code":"EMPTY","label":"Kosong"}},
                {"id":"t3","name":"Meja 03","area":"INDOOR","areaLabel":"Indoor","isActive":false,"status":{"code":"INACTIVE","label":"Nonaktif"}},
                {"id":"t4","name":"Meja 04","area":"INDOOR","areaLabel":"Indoor","isActive":true,"status":{"code":"OCCUPIED","label":"Terisi"},"currentOrderCount":1,"currentTotal":18000}]"""
        }
        route("POST /tables") { """{"id":"t5"}""" }
        route("PATCH /tables/t2/toggle") { """{"id":"t2"}""" }
        route("POST /tables/t1/regenerate-qr") { """{"dataUrl":"","url":"","token":""}""" }
        route("POST /tables/t1/serve-requests") { "{}" }
        route("POST /tables/t1/pay") { "[]" }
        route("POST /tables/t1/session/close") { "{}" }
        val vm = TablesViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.tables.state.collect {} }
        runCurrent()
        val tables = vm.tables.value.data!!
        assertEquals(TableCounts(occupied = 2, empty = 1, inactive = 1), tableCounts(tables))
        assertEquals(listOf("Minta bill", "Kosong", "Nonaktif", "Terisi"), tables.map { tablePill(it).label })
        assertEquals(listOf("2 pesanan · Rp54.000", "Siap digunakan", "Meja ditutup", "1 pesanan · Rp18.000"), tables.map { tableDetail(it) })
        vm.setAreaFilter("OUTDOOR")
        assertEquals(listOf("t2"), vm.visibleTables().map { it.id })

        vm.openAdd(true)
        assertFalse(vm.canAdd())
        vm.setForm(vm.state.value.form.copy(name = "Meja 09"))
        vm.add()
        runCurrent()
        assertEquals("""{"name":"Meja 09","area":"INDOOR","isActive":true}""", (sent().body as TextContent).text)
        assertEquals(Toast("Meja ditambahkan.", ToastTone.SUCCESS), shown.last())
        assertEquals(setOf("tables", "dashboard", "orders"), invalidated.last())

        vm.toggle(tables[1]); runCurrent()
        assertEquals(Toast("Status meja diperbarui.", ToastTone.SUCCESS), shown.last())
        vm.regenerate(tables[0]); runCurrent()
        assertEquals(Toast("QR baru dibuat. Kode lama tidak valid lagi.", ToastTone.SUCCESS), shown.last())
        assertTrue("table-qr" in invalidated.flatten())
        vm.serve(tables[0]); runCurrent()
        assertEquals("{}", (sent().body as TextContent).text)
        assertEquals(Toast("Permintaan meja dilayani.", ToastTone.SUCCESS), shown.last())
        vm.pay(tables[0]); runCurrent()
        assertEquals(Toast("Semua pesanan meja dilunasi.", ToastTone.SUCCESS), shown.last())
        vm.closeSession(tables[0]); runCurrent()
        assertEquals(Toast("Sesi meja ditutup.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun websiteTogglesAndSyncMatchWeb() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent() = requests.last { it.method != HttpMethod.Get }
        val invalidated = mutableListOf<Set<String>>()
        backgroundScope.launch { invalidations.events.collect { invalidated += it } }
        route("GET /store") { """{"slug":"kopisore","settings":{"qrEnabled":true,"webEnabled":false}}""" }
        route("GET /channels/sync") {
            """[{"id":"c1","channel":"QR","channelLabel":"QR meja","status":"OK","statusLabel":"Tersinkron"},
                {"id":"c2","channel":"WEB","channelLabel":"Website","status":"FAIL","statusLabel":"Gagal"}]"""
        }
        route("GET /products") { """[{"id":"p1","name":"Kopi","publishedChannels":{"WEB":true}},{"id":"p2","name":"Teh","publishedChannels":{"WEB":false}}]""" }
        route("PATCH /store/settings") { "{}" }
        route("POST /channels/QR/status") { "{}" }
        route("POST /channels/WEB/resync") { "{}" }
        val vm = WebsiteViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.syncs.state.collect {} }
        runCurrent()
        assertEquals(listOf("p1"), vm.webProducts().map { it.id })

        vm.setSetting("qrEnabled", false)
        runCurrent()
        assertEquals("""{"qrEnabled":false}""", (sent().body as TextContent).text)
        assertEquals(Toast("Pengaturan kanal disimpan.", ToastTone.SUCCESS), shown.last())
        assertEquals(setOf("store", "public-store"), invalidated.last())

        val syncs = vm.syncs.value.data!!
        vm.sync(syncs[0])
        runCurrent()
        assertEquals("""{"status":"FAIL"}""", (sent().body as TextContent).text)
        vm.sync(syncs[1])
        runCurrent()
        assertTrue(sent().url.encodedPath.endsWith("/channels/WEB/resync"))
        assertEquals(Toast("Status sinkronisasi diperbarui.", ToastTone.SUCCESS), shown.last())
        assertEquals(setOf("channels"), invalidated.last())
    }

    @Test
    fun billingReadAndPlanSwitchMatchWeb() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent() = requests.last { it.method != HttpMethod.Get }
        val invalidated = mutableListOf<Set<String>>()
        backgroundScope.launch { invalidations.events.collect { invalidated += it } }
        route("POST /billing/notifications/read") { "{}" }
        route("POST /billing/plan") { """{"plan":{"code":"BASIC","name":"Basic"}}""" }
        val vm = BillingViewModel(api, toasts, invalidations, now)
        assertEquals(listOf("USAHA"), planTargets("BASIC"))
        assertEquals(emptyList(), planTargets("TRIAL_X"))
        assertEquals(listOf(BadgeTone.OK, BadgeTone.MUTED, BadgeTone.OUT, BadgeTone.LOW), listOf("PAID", "CANCELLED", "OVERDUE", "UNPAID").map(::invoiceTone))

        vm.markRead()
        runCurrent()
        assertEquals("{}", (sent().body as TextContent).text)
        assertEquals(setOf("billing-notifications"), invalidated.last())

        vm.switchPlan("BASIC")
        runCurrent()
        assertEquals("""{"plan":"BASIC"}""", (sent().body as TextContent).text)
        assertEquals(Toast("Paket diganti ke Basic. Berlaku sekarang.", ToastTone.SUCCESS), shown.last())
        assertEquals(setOf("*"), invalidated.last())
    }

    @Test
    fun settingsDraftsSendWebBodies() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent(path: String? = null) = requests.last { it.method != HttpMethod.Get && (path == null || it.url.encodedPath.endsWith(path)) }
        fun body(path: String? = null) = (sent(path).body as TextContent).text
        route("GET /store") {
            """{"id":"st","name":"Kopi Sore","slug":"kopisore","address":"Jl. A","city":"Bandung","timezone":"WIB",
                "settings":{"taxName":"Pajak","taxRate":10,"serviceRate":0,"rounding":0,"paymentMethods":{"CASH":true,"QRIS":true}},
                "receipt":{"header":"","footer":"","paperWidth":"58"},"hours":[],"holidays":[{"id":"h1","date":"2026-12-25","note":""}]}"""
        }
        route("GET /staff") { """[{"id":"s2","name":"Rina","role":"CASHIER","roleLabel":"Kasir","isActive":true}]""" }
        listOf("PATCH /store", "PUT /store/hours", "PATCH /store/settings", "PATCH /store/receipt", "POST /staff", "POST /staff/s2/pin", "PATCH /staff/s2/status", "POST /store/holidays", "DELETE /store/holidays/h1")
            .forEach { route(it) { "{}" } }
        val owner = StaffDto(id = "o1", name = "Bohomet", role = "OWNER")
        val vm = SettingsViewModel(owner, api, toasts, invalidations, now)
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()
        val draft = vm.state.value
        assertEquals("10", draft.settings.taxRate)
        assertEquals(7, draft.hours.size)
        assertEquals("08:00", draft.hours[6].openTime)

        vm.setHour(0, draft.hours[0].copy(isOpen = false, closeTime = "20:00"))
        vm.copyMonday()
        assertTrue(vm.state.value.hours.all { !it.isOpen && it.closeTime == "20:00" })
        vm.saveHours()
        runCurrent()
        assertEquals("""{"dayOfWeek":6,"isOpen":false,"openTime":"08:00","closeTime":"20:00"}""", Json.parseToJsonElement(body("/store/hours")).jsonArray[6].toString())
        assertEquals(Toast("Jam operasional disimpan.", ToastTone.SUCCESS), shown.last())

        vm.setSettings(vm.state.value.settings.copy(taxName = "PB1", taxRate = "11", serviceRate = "5", rounding = 500))
        vm.saveSettings("taxName", "taxRate", "serviceRate", "rounding")
        runCurrent()
        assertEquals("""{"taxName":"PB1","taxRate":11.0,"serviceRate":5.0,"rounding":500}""", body("/store/settings"))
        vm.toggleSetting("qrEnabled", false)
        runCurrent()
        assertEquals("""{"qrEnabled":false}""", body("/store/settings"))
        vm.setPaymentMethod("QRIS", false)
        runCurrent()
        assertEquals("""{"paymentMethods":{"CASH":true,"QRIS":false}}""", body("/store/settings"))
        assertEquals(Toast("Pengaturan disimpan.", ToastTone.SUCCESS), shown.last())

        // Struk: nama/alamat ke profil dulu, lalu pengaturan struk.
        vm.setReceiptStore("Kopi Sore 2", "Jl. B")
        vm.saveReceipt()
        runCurrent()
        assertEquals("""{"name":"Kopi Sore 2","address":"Jl. B"}""", body("/store"))
        assertTrue(body("/store/receipt").contains("\"paperWidth\":\"58\""))
        assertEquals(Toast("Pengaturan struk disimpan.", ToastTone.SUCCESS), shown.last())

        vm.setHoliday("2026-12-31", "")
        vm.addHoliday()
        runCurrent()
        assertEquals("""{"date":"2026-12-31","note":""}""", body("/store/holidays"))
        vm.deleteHoliday("h1")
        runCurrent()
        assertEquals(Toast("Hari libur dihapus.", ToastTone.SUCCESS), shown.last())

        // Staf: PIN 4 digit; email hanya untuk Manajer yang dibuat Pemilik.
        vm.setStaffForm(StaffForm(name = "Ayu", role = "MANAGER", pin = "12a4", email = " Ayu@Mail.co "))
        assertFalse(vm.canCreateStaff())
        vm.setStaffForm(vm.state.value.staffForm.copy(pin = "1234"))
        vm.createStaff()
        runCurrent()
        assertEquals("""{"name":"Ayu","role":"MANAGER","pin":"1234","email":"ayu@mail.co"}""", body("/staff"))
        assertEquals(StaffForm(), vm.state.value.staffForm)

        val rina = StaffDto(id = "s2", name = "Rina", role = "CASHIER", isActive = true)
        vm.toggleStaff(rina)
        runCurrent()
        assertEquals("""{"isActive":false}""", body("/staff/s2/status"))
        vm.openPin(rina)
        vm.setNewPin("123")
        assertFalse(vm.canSavePin())
        vm.setNewPin("4321")
        vm.savePin()
        runCurrent()
        assertEquals("""{"pin":"4321"}""", body("/staff/s2/pin"))
        assertEquals(Toast("PIN staf diperbarui.", ToastTone.SUCCESS), shown.last())
        assertNull(vm.state.value.pinStaff)
    }

    @Test
    fun financeQuerySendsAsOfOnlyWithBalanceFeature() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        var balance = false
        route("GET /entitlements") { """{"features":{"bal":$balance}}""" }
        route("GET /reports/financial") { """{"meta":{"from":"2026-12-01","to":"2026-12-22","notes":["n1"]},"income":{"netProfit":-1000}}""" }
        fun lastQuery() = requests.last { it.url.encodedPath.endsWith("/reports/financial") }.url.parameters
        val manager = StaffDto(id = "m1", role = "MANAGER", permissions = listOf("view_reports"))
        val vm = FinanceViewModel(manager, api, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        assertTrue(vm.canView)
        assertFalse(FinanceViewModel(StaffDto(role = "CASHIER", permissions = listOf("view_reports")), api, invalidations, now).canView)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        backgroundScope.launch { vm.report.state.collect {} }
        runCurrent()
        assertEquals("2026-12-01", lastQuery()["from"])
        assertNull(lastQuery()["asOf"])
        assertEquals(-1000.0, vm.report.value.data!!.income.netProfit)

        vm.choosePeriod("lastMonth")
        runCurrent()
        assertEquals("2026-11-30", lastQuery()["to"])

        balance = true
        invalidations.invalidate("entitlements")
        runCurrent()
        vm.setTab("balance")
        vm.setAsOf("2026-10-31")
        runCurrent()
        assertEquals("2026-10-31", lastQuery()["asOf"])
        vm.setTab("income")
        runCurrent()
        assertEquals("2026-11-30", lastQuery()["asOf"])
    }

    @Test
    fun expensesCreateConfirmsNegativeCashAndVoids() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent(path: String) = requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }
        val invalidated = mutableListOf<Set<String>>()
        backgroundScope.launch { invalidations.events.collect { invalidated += it } }
        route("GET /entitlements") { """{"features":{"bal":true,"buy":true}}""" }
        route("GET /expenses") {
            """{"items":[{"id":"e1","date":"2026-12-10","category":"GAJI","categoryLabel":"Gaji","amount":500000,"paymentMethodLabel":"Transfer"},
                {"id":"e2","date":"2026-12-20","category":"SEWA","categoryLabel":"Sewa","amount":100000}],
               "totals":[{"category":"GAJI","count":1,"amount":500000},{"category":"SEWA","count":1,"amount":100000}]}"""
        }
        route("GET /reports/financial") { """{"balance":{"assets":{"current":{"cash":30000}}}}""" }
        route("POST /expenses") { """{"id":"e3"}""" }
        route("POST /expenses/e2/void") { """{"id":"e2"}""" }
        val manager = StaffDto(id = "m1", role = "MANAGER", permissions = listOf("manage_expenses"))
        val vm = ExpensesViewModel(manager, api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.entitlements.state.collect {} }
        backgroundScope.launch { vm.expenses.state.collect {} }
        runCurrent()
        assertTrue(vm.canView)
        assertEquals("2026-12-01", requests.last { it.url.encodedPath.endsWith("/expenses") }.url.parameters["from"])
        // Paket dengan Pembelian tidak memakai kategori Belanja bahan.
        assertEquals(listOf("GAJI", "SEWA", "UTILITAS", "PENYUSUTAN", "LAINNYA"), vm.categories())
        assertEquals(600000.0, vm.activeTotal())
        // Manajer tidak bisa void beban lebih dari 7 hari; pemilik bisa.
        val items = vm.expenses.value.data!!.items
        assertFalse(vm.canVoid(items[0]))
        assertTrue(vm.canVoid(items[1]))

        vm.openCreate(true)
        vm.setDraft(vm.state.value.draft.copy(amount = "1.5"))
        vm.create()
        runCurrent()
        assertEquals(Toast("Nominal harus bilangan bulat lebih dari 0.", ToastTone.ERROR), shown.last())

        // Tunai melebihi kas: konfirmasi; batal = toast "Dibatalkan."
        vm.setDraft(vm.state.value.draft.copy(amount = "50000", paymentMethod = "CASH", description = "gaji"))
        vm.create()
        runCurrent()
        assertEquals("Kas tersedia Rp 30.000 lebih kecil dari beban tunai Rp 50.000. Lanjutkan? Kas akan menjadi Rp -20.000.", vm.cashGuard.prompt.value)
        vm.cashGuard.answer(false)
        runCurrent()
        assertEquals(Toast("Dibatalkan.", ToastTone.ERROR), shown.last())
        vm.create()
        runCurrent()
        vm.cashGuard.answer(true)
        runCurrent()
        assertEquals("""{"date":"2026-12-22","category":"GAJI","amount":50000,"paymentMethod":"CASH","description":"gaji"}""", (sent("/expenses").body as TextContent).text)
        assertEquals(Toast("Beban dicatat.", ToastTone.SUCCESS), shown.last())
        assertEquals(setOf("expenses", "reports"), invalidated.last())

        vm.openVoid(items[1])
        vm.setVoidReason("ab")
        assertFalse(vm.canSaveVoid())
        vm.setVoidReason("salah input")
        vm.saveVoid()
        runCurrent()
        assertEquals("""{"reason":"salah input"}""", (sent("/expenses/e2/void").body as TextContent).text)
        assertEquals(Toast("Beban di-void.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun cashCountsActionsFollowRolesAndSendWebBodies() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun body(path: String) = (requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }.body as TextContent).text
        route("GET /cash-counts") {
            """[{"id":"c1","date":"2026-12-20","sourceLabel":"Laci kasir","countedAmount":95000,"systemAmount":100000,"difference":-5000,"status":"DIFF"},
                {"id":"c2","date":"2026-12-21","difference":-5000,"status":"DIFF","adjustmentExpenseId":"e9"},
                {"id":"c3","date":"2026-12-22","difference":0,"status":"MATCH"}]"""
        }
        listOf("POST /cash-counts", "POST /cash-counts/c1/adjustment", "POST /cash-counts/c2/void-adjustment", "POST /cash-counts/c3/void").forEach { route(it) { "{}" } }
        val owner = StaffDto(id = "o1", role = "OWNER", permissions = listOf("view_reports", "manage_cash_counts"))
        val vm = CashCountsViewModel(owner, api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.counts.state.collect {} }
        runCurrent()
        val (c1, c2, c3) = vm.counts.value.data!!
        assertEquals(CountActions(adjust = true, voidAdjustment = false, void = true), vm.actions(c1))
        assertEquals(CountActions(adjust = false, voidAdjustment = true, void = false), vm.actions(c2))
        assertEquals(CountActions(adjust = false, voidAdjustment = false, void = true), vm.actions(c3))
        val manager = CashCountsViewModel(StaffDto(role = "MANAGER", permissions = listOf("view_reports")), api, toasts, invalidations, now)
        assertEquals(CountActions(adjust = false, voidAdjustment = false, void = false), manager.actions(c1))

        vm.openCreate(true)
        vm.setDraft(vm.state.value.draft.copy(countedAmount = "-1"))
        vm.create()
        runCurrent()
        assertEquals(Toast("Nominal kas fisik tidak valid.", ToastTone.ERROR), shown.last())
        vm.setDraft(vm.state.value.draft.copy(countedAmount = "150000", note = "tutup"))
        vm.create()
        runCurrent()
        assertEquals("""{"date":"2026-12-22","source":"LACI_KASIR","countedAmount":150000.0,"note":"tutup"}""", body("/cash-counts"))
        assertEquals(Toast("Kas fisik dicatat.", ToastTone.SUCCESS), shown.last())

        vm.openAdjust(c1); vm.setNote("selisih laci"); vm.saveAdjust(); runCurrent()
        assertEquals("""{"note":"selisih laci"}""", body("/c1/adjustment"))
        assertEquals(Toast("Penyesuaian kas dicatat.", ToastTone.SUCCESS), shown.last())
        vm.openVoid(c2, adjustment = true); vm.setNote("ab"); assertFalse(vm.canSaveNote())
        vm.setNote("salah"); vm.saveVoid(); runCurrent()
        assertEquals("""{"reason":"salah"}""", body("/c2/void-adjustment"))
        assertEquals(Toast("Penyesuaian kas di-void.", ToastTone.SUCCESS), shown.last())
        vm.openVoid(c3, adjustment = false); vm.setNote("dobel"); vm.saveVoid(); runCurrent()
        assertEquals(Toast("Pencocokan kas di-void.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun periodCloseSendsOptionalSkipsAndReopenNeedsPin() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun body(path: String) = (requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }.body as TextContent).text
        route("GET /period-closes") { """[{"id":"p1","yearMonth":"2026-11","isClosed":true}]""" }
        route("POST /period-closes") { "{}" }
        route("POST /period-closes/p1/reopen") { "{}" }
        val vm = PeriodCloseViewModel(StaffDto(role = "OWNER", permissions = listOf("view_reports", "manage_period_close")), api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.closes.state.collect {} }
        runCurrent()
        assertTrue(vm.canWrite)
        assertEquals("2026-12", vm.state.value.yearMonth)
        vm.update { it.copy(open = true, yearMonth = "2026-11", note = "beres") }
        vm.close()
        runCurrent()
        assertEquals("""{"yearMonth":"2026-11","note":"beres"}""", body("/period-closes"))
        assertEquals(Toast("Periode ditutup.", ToastTone.SUCCESS), shown.last())
        vm.update { it.copy(skipReason = "belum hitung", skipPendingReason = "uji") }
        vm.close()
        runCurrent()
        assertEquals("""{"yearMonth":"2026-11","note":"","skipCashCountReason":"belum hitung","skipPendingOrdersReason":"uji"}""", body("/period-closes"))

        vm.update { it.copy(reopenTarget = vm.closes.value.data!![0], reopenReason = "koreksi", reopenPin = "12a3") }
        assertEquals("123", vm.state.value.reopenPin)
        assertFalse(vm.canReopen())
        vm.update { it.copy(reopenPin = "1234") }
        assertTrue(vm.canReopen())
        vm.reopen()
        runCurrent()
        assertEquals("""{"reason":"koreksi","pin":"1234"}""", body("/p1/reopen"))
        assertEquals(Toast("Periode dibuka kembali.", ToastTone.SUCCESS), shown.last())
        assertEquals(null, vm.state.value.reopenTarget)
    }

    @Test
    fun costAuditSelectsFirstIngredientAndFormatsLikeWeb() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /reports/ingredient-cost-audit") {
            """{"ingredients":[{"id":"i1","name":"Susu","baseUnit":"ml","currentCost":20.5,"currentStock":1500,
                  "movements":[{"id":"m1","quantity":1000,"unit":"ml","runningAverage":20.5,"inputUnit":"L","inputQuantity":1,"inputUnitCost":20500,"inputLineTotal":20500},
                               {"id":"m2","quantity":-0.5,"unit":"ml","runningAverage":20.5}]},
                 {"id":"i2","name":"Kopi","baseUnit":"g","minCostPerBaseUnit":100}],
               "anomalies":[{"id":"i2"}],"ingredientsWithoutCostBounds":[],"purchaseSpikes":[{"ingredientId":"i2"}]}"""
        }
        route("GET /reports/hpp-backfill/dry-run") { """{"orders":[],"summary":{"orderCount":0,"note":"Dry-run."}}""" }
        val vm = CostAuditViewModel(StaffDto(role = "MANAGER", permissions = listOf("view_reports")), api, invalidations, now)
        backgroundScope.launch { vm.audit.state.collect {} }
        backgroundScope.launch { vm.backfill.state.collect {} }
        runCurrent()
        val audit = vm.audit.value.data!!
        assertEquals("Susu", vm.selected()?.name)
        assertEquals("1 bahan dengan spike harga atau biaya di luar batas · 0 bahan belum punya batas min/max · 1 spike pembelian.", auditSummary(audit))
        assertEquals("1 L @ Rp 20.500 = Rp 20.500", auditInputLine(audit.ingredients[0].movements[0]))
        assertEquals("-", auditInputLine(audit.ingredients[0].movements[1]))
        assertEquals("Biaya sekarang Rp 21/ml · stok 1500 ml · batas - s/d -", auditIngredientLine(audit.ingredients[0]))
        vm.select("i2")
        assertEquals("Biaya sekarang Rp 0/g · stok 0 g · batas Rp 100 s/d -", auditIngredientLine(vm.selected()!!))
        assertEquals("Dry-run.", vm.backfill.value.data!!.summary.note)
    }

    @Test
    fun fixedAssetsValidateFundingAndSendWebBodies() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun body(path: String) = (requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }.body as TextContent).text
        route("GET /fixed-assets") { """[{"id":"a1","name":"Mesin kopi","cost":12000000}]""" }
        route("GET /loans") { """[{"id":"l1","lender":"Bank A","outstandingPrincipal":5000000}]""" }
        route("GET /reports/financial") { """{"balance":{"assets":{"current":{"cash":99999999}}}}""" }
        route("POST /fixed-assets") { "{}" }
        route("POST /fixed-assets/a1/void") { "{}" }
        val owner = StaffDto(role = "OWNER", permissions = listOf("view_reports", "manage_fixed_assets"))
        val vm = FixedAssetsViewModel(owner, api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.assets.state.collect {} }
        backgroundScope.launch { vm.loans.state.collect {} }
        runCurrent()
        assertTrue(vm.canWrite)
        assertFalse(FixedAssetsViewModel(StaffDto(role = "MANAGER", permissions = listOf("view_reports", "manage_fixed_assets")), api, toasts, invalidations, now).canWrite)
        assertEquals("ACTIVE", requests.last { it.url.encodedPath.endsWith("/loans") }.url.parameters["status"])

        vm.setDraft(vm.state.value.draft.copy(name = "Grinder", cost = "0"))
        vm.create(); runCurrent()
        assertEquals(Toast("Harga perolehan, umur, dan nilai residu tidak valid.", ToastTone.ERROR), shown.last())
        vm.setDraft(vm.state.value.draft.copy(cost = "3000000", fundingSource = "UTANG"))
        vm.create(); runCurrent()
        assertEquals(Toast("Pilih pinjaman untuk sumber dana utang.", ToastTone.ERROR), shown.last())
        vm.setDraft(vm.state.value.draft.copy(loanId = "l1"))
        vm.create(); runCurrent()
        assertEquals("""{"name":"Grinder","acquisitionDate":"2026-12-22","cost":3000000.0,"usefulLifeMonths":12.0,"salvageValue":0.0,"fundingSource":"UTANG","loanId":"l1"}""", body("/fixed-assets"))
        assertEquals(Toast("Aset tetap dicatat.", ToastTone.SUCCESS), shown.last())
        // Ganti sumber dana selain utang mengosongkan pinjaman (seperti web).
        vm.setDraft(vm.state.value.draft.copy(loanId = "l1"))
        vm.setFunding("KAS")
        assertEquals("", vm.state.value.draft.loanId)

        vm.openVoid(vm.assets.value.data!![0]); vm.setVoidReason("salah input"); vm.saveVoid(); runCurrent()
        assertEquals("""{"reason":"salah input"}""", body("/a1/void"))
        assertEquals(Toast("Aset di-void.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun equityTotalsOpeningBalanceAndPriveCashGuard() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun body(path: String) = (requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }.body as TextContent).text
        route("GET /equity") {
            """{"items":[{"id":"q1","type":"SETORAN_TUNAI","amount":1000000},{"id":"q2","type":"PRIVE","amount":200000},
                {"id":"q3","type":"PRIVE","amount":50000,"voidedAt":"2026-12-01T00:00:00Z"}],"openingBalanceValue":750000.6,"openingBalanceApplied":null}"""
        }
        route("GET /reports/financial") { """{"balance":{"assets":{"current":{"cash":10000}}}}""" }
        route("POST /equity") { "{}" }
        route("POST /equity/q1/void") { "{}" }
        val vm = EquityViewModel(StaffDto(role = "OWNER", permissions = listOf("view_reports", "manage_equity")), api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.equity.state.collect {} }
        runCurrent()
        assertEquals(1000000.0 to 200000.0, vm.totals())
        assertTrue(vm.canApplyOpening())

        vm.applyOpening()
        assertEquals(EquityDraft("2026-12-22", "SETORAN_PERSEDIAAN_AWAL", "750001", "LAINNYA", "Offset saldo awal persediaan"), vm.state.value.draft)
        assertTrue(vm.state.value.createOpen)
        vm.create(); runCurrent()
        assertEquals("""{"date":"2026-12-22","type":"SETORAN_PERSEDIAAN_AWAL","amount":750001.0,"paymentMethod":"LAINNYA","description":"Offset saldo awal persediaan"}""", body("/equity"))
        assertEquals(Toast("Entri modal/prive disimpan.", ToastTone.SUCCESS), shown.last())

        vm.setType("PRIVE")
        vm.setDraft(vm.state.value.draft.copy(amount = "0"))
        vm.create(); runCurrent()
        assertEquals(Toast("Nominal harus lebih dari 0.", ToastTone.ERROR), shown.last())
        vm.setDraft(vm.state.value.draft.copy(amount = "20000", paymentMethod = "CASH"))
        vm.create(); runCurrent()
        assertEquals("Kas tersedia Rp 10.000 lebih kecil dari prive tunai Rp 20.000. Lanjutkan? Kas akan menjadi Rp -10.000.", vm.cashGuard.prompt.value)
        vm.cashGuard.answer(false); runCurrent()
        assertEquals(Toast("Dibatalkan.", ToastTone.ERROR), shown.last())

        vm.openVoid(vm.equity.value.data!!.items[0]); vm.setVoidReason("dobel"); vm.saveVoid(); runCurrent()
        assertEquals("""{"reason":"dobel"}""", body("/q1/void"))
        assertEquals(Toast("Entri di-void.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun loansCreatePayScheduleAndVoidMatchWeb() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun body(path: String) = (requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }.body as TextContent).text
        route("GET /loans") {
            """[{"id":"l1","lender":"Bank A","principal":1200,"outstandingPrincipal":1200,"status":"ACTIVE","payments":[],
                 "installments":[{"id":"n1","dueDate":"2027-01-22","principalAmount":600,"interestAmount":12.5,"status":"SCHEDULED"},
                                 {"id":"n2","dueDate":"2027-02-22","principalAmount":600,"interestAmount":6,"status":"SCHEDULED"}]}]"""
        }
        route("GET /reports/financial") { """{"balance":{"assets":{"current":{"cash":100}}}}""" }
        listOf("POST /loans", "POST /loans/l1/payments", "PUT /loans/l1/installments", "POST /loans/l1/void").forEach { route(it) { "{}" } }
        val vm = LoansViewModel(StaffDto(role = "OWNER", permissions = listOf("view_reports", "manage_loans")), api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.loans.state.collect {} }
        runCurrent()
        assertTrue(vm.canWrite)
        val loan = vm.loans.value.data!![0]
        assertTrue(vm.canEditSchedule(loan))

        vm.setDraft(vm.state.value.draft.copy(lender = "Bank B", principal = "abc"))
        vm.create(); runCurrent()
        assertEquals(Toast("Pokok dan tenor harus valid.", ToastTone.ERROR), shown.last())
        vm.setDraft(vm.state.value.draft.copy(principal = "5000000", annualRatePercent = "x", installmentMethod = "ANUITAS", accrueInterest = true))
        vm.create(); runCurrent()
        assertEquals("""{"lender":"Bank B","principal":5000000.0,"disbursementDate":"2026-12-22","annualRatePercent":0.0,"tenorMonths":12.0,"installmentMethod":"ANUITAS","accrueInterest":true}""", body("/loans"))
        assertEquals(Toast("Pinjaman dicatat.", ToastTone.SUCCESS), shown.last())

        // Bayar angsuran: nominal dari jadwal, installmentId ikut; tunai > kas minta konfirmasi.
        vm.payInstallment(loan, loan.installments[0])
        assertEquals(LoanPayment("l1", "n1", "2026-12-22", "600", "12.5", "TRANSFER"), vm.state.value.payment)
        vm.setPayment(vm.state.value.payment!!.copy(method = "CASH"))
        vm.pay(); runCurrent()
        assertEquals("Kas tersedia Rp 100 lebih kecil dari pembayaran pinjaman tunai Rp 613. Lanjutkan? Kas akan menjadi Rp -512.", vm.cashGuard.prompt.value)
        vm.cashGuard.answer(true); runCurrent()
        assertEquals("""{"date":"2026-12-22","principalAmount":600.0,"interestAmount":12.5,"method":"CASH","installmentId":"n1"}""", body("/l1/payments"))
        assertEquals(Toast("Pembayaran pinjaman dicatat.", ToastTone.SUCCESS), shown.last())
        assertEquals(null, vm.state.value.payment)
        vm.payLoan(loan)
        assertEquals(LoanPayment("l1", null, "2026-12-22", "1200", "0", "TRANSFER"), vm.state.value.payment)
        vm.setPayment(vm.state.value.payment!!.copy(principalAmount = "0"))
        assertFalse(vm.canPay())

        vm.editSchedule(loan)
        assertTrue(vm.canSaveSchedule())
        vm.setRow(1, vm.state.value.scheduleRows[1].copy(principalAmount = "500"))
        assertFalse(vm.canSaveSchedule())
        vm.addRow()
        vm.setRow(2, vm.state.value.scheduleRows[2].copy(principalAmount = "100", dueDate = "2027-03-22"))
        assertEquals(1200.0, vm.scheduleTotal())
        vm.removeRow(0); vm.setRow(1, vm.state.value.scheduleRows[1].copy(principalAmount = "700"))
        vm.saveSchedule(); runCurrent()
        assertEquals("""{"installments":[{"dueDate":"2027-02-22","principalAmount":500.0,"interestAmount":6.0},{"dueDate":"2027-03-22","principalAmount":700.0,"interestAmount":0.0}]}""", body("/l1/installments"))
        assertEquals(Toast("Jadwal angsuran diperbarui.", ToastTone.SUCCESS), shown.last())

        vm.openVoid(loan); vm.setVoidReason("batal"); vm.saveVoid(); runCurrent()
        assertEquals("""{"reason":"batal"}""", body("/l1/void"))
        assertEquals(Toast("Pinjaman di-void.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun purchasesValidateConfirmDeviationAndSendWebBodies() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun body(path: String) = (requests.last { it.method != HttpMethod.Get && it.url.encodedPath.endsWith(path) }.body as TextContent).text
        route("GET /purchases") {
            """{"items":[{"id":"p1","status":"PARTIAL","totalAmount":300,"paidAmount":100,"netPaidAmount":100,"remainingAmount":200,"supplier":{"id":"s1","name":"Toko A"}},
                         {"id":"p2","status":"UNPAID","totalAmount":50,"netPaidAmount":0,"remainingAmount":50,"supplier":{"id":"s1","name":"Toko A"}}],
               "summary":{"totalAmount":350,"paidAmount":100,"outstanding":250}}"""
        }
        route("GET /suppliers") { """[{"id":"s1","name":"Toko A"}]""" }
        route("GET /ingredients") { """[{"id":"i1","name":"Susu","baseUnit":"g","costPerBaseUnit":10,"units":[{"name":"kg","conversionFactor":1000}]}]""" }
        route("GET /reports/financial") { """{"balance":{"assets":{"current":{"cash":999999}}}}""" }
        route("POST /suppliers") { """{"id":"s2","name":"Toko B"}""" }
        listOf("POST /purchases", "POST /purchases/p1/payments", "POST /purchases/p1/refunds", "POST /purchases/p2/void").forEach { route(it) { "{}" } }
        val vm = PurchasesViewModel(StaffDto(role = "MANAGER", permissions = listOf("manage_purchases")), api, toasts, invalidations, now) { kotlinx.datetime.LocalDate(2026, 12, 22) }
        backgroundScope.launch { vm.purchases.state.collect {} }
        backgroundScope.launch { vm.suppliers.state.collect {} }
        backgroundScope.launch { vm.ingredients.state.collect {} }
        runCurrent()
        assertTrue(vm.canView)
        val (p1, p2) = vm.purchases.value.data!!.items
        assertEquals(PurchaseActions(pay = true, refund = true, void = false), vm.actions(p1))
        assertEquals(PurchaseActions(pay = true, refund = false, void = true), vm.actions(p2))

        vm.openCreate(true)
        vm.create(); runCurrent()
        assertEquals(Toast("Pilih supplier.", ToastTone.ERROR), shown.last())
        vm.setHeader(supplierId = "s1")
        vm.create(); runCurrent()
        assertEquals(Toast("Lengkapi bahan dan satuan pada setiap item.", ToastTone.ERROR), shown.last())
        val key = vm.state.value.items[0].key
        vm.selectIngredient(key, "i1")
        assertEquals(PurchaseItemDraft(key, "i1", "g", "1", "10"), vm.state.value.items[0])
        vm.updateItem(key) { it.copy(unit = "kg", quantity = "2", unitCost = "40000") }
        assertEquals(80000.0, vm.draftTotal())
        vm.create(); runCurrent()
        assertEquals("Harga satuan menyimpang dari rata-rata bahan (lebih dari 3x atau kurang dari 1/3):\nSusu: Rp 40.000/kg vs rata-rata Rp 10.000/kg (4.00x)\n\nTetap simpan?", vm.confirm.prompt.value)
        vm.confirm.answer(false); runCurrent()
        assertEquals(Toast("Pembelian dibatalkan karena harga menyimpang.", ToastTone.ERROR), shown.last())
        vm.updateItem(key) { it.copy(unitCost = "12000") }
        vm.create(); runCurrent()
        assertEquals("""{"supplierId":"s1","date":"2026-12-22","items":[{"ingredientId":"i1","quantity":2.0,"unit":"kg","unitCost":12000.0}]}""", body("/purchases"))
        assertEquals(Toast("Pembelian dibuat.", ToastTone.SUCCESS), shown.last())
        assertEquals("", vm.state.value.supplierId)

        vm.openPayment(p1)
        assertEquals(PurchasePay("p1", "2026-12-22", "200", "TRANSFER"), vm.state.value.payment)
        vm.savePayment(); runCurrent()
        assertEquals("""{"date":"2026-12-22","amount":200.0,"method":"TRANSFER"}""", body("/p1/payments"))
        assertEquals(Toast("Pembayaran dicatat.", ToastTone.SUCCESS), shown.last())
        vm.openRefund(p1)
        assertEquals("100", vm.state.value.refund!!.amount)
        vm.saveRefund(); runCurrent()
        assertEquals(Toast("Pengembalian dana dicatat.", ToastTone.SUCCESS), shown.last())
        vm.openVoid(p2); vm.setVoidReason("nota batal"); vm.saveVoid(); runCurrent()
        assertEquals("""{"reason":"nota batal"}""", body("/p2/void"))

        vm.openSupplier(true); vm.setSupplierDraft("T", "")
        assertFalse(vm.canSaveSupplier())
        vm.setSupplierDraft("Toko B", "0812"); vm.saveSupplier(); runCurrent()
        assertEquals("""{"name":"Toko B","contact":"0812"}""", body("/suppliers"))
        assertEquals("s2", vm.state.value.supplierId)
        assertEquals(Toast("Supplier ditambahkan.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun financeSubpageLinksOpenNativeFinanceTab() {
        val tabs = mutableListOf<String>()
        val web = mutableListOf<String>()
        val nav = com.ubykasir.pos.ui.shell.ShellNav({ tabs += it }, { web += it }, {}, {})
        nav.go("/app/finance/expenses")
        assertEquals(listOf("fin"), tabs)
        assertEquals("expenses", nav.financePage)
        nav.go("/app/finance/unknown")
        assertEquals(listOf("/app/finance/unknown"), web)
    }

    @Test
    fun pinLoginLocksAfterThreeFailures() = runTest {
        val now = setup()
        route("POST /auth/staff/login", HttpStatusCode.Unauthorized) { """{"success":false,"error":{"code":"UNAUTHORIZED","message":"PIN atau akun tidak valid."}}""" }
        val vm = PinLoginViewModel("kopisore", api, session, now)
        vm.select(PublicStaff("st1", "Rina", "CASHIER", "Kasir"))

        repeat(2) { vm.submit("1111"); advanceUntilIdle() }
        assertEquals("PIN atau akun tidak valid.", vm.state.value.error)
        assertEquals(2, vm.state.value.tries)

        vm.submit("1111")
        advanceUntilIdle()
        assertEquals("Terlalu banyak percobaan. Coba lagi sebentar lagi.", vm.state.value.error)
        assertTrue(vm.isLocked())
        val sent = requests.size
        vm.submit("1234")
        advanceUntilIdle()
        assertEquals(sent, requests.size) // terkunci: tidak ada permintaan

        advanceTimeBy(15_001)
        route("POST /auth/staff/login") { """{"token":"jwt-2","refreshToken":"r","staff":{"id":"st1","name":"Rina","role":"CASHIER"}}""" }
        vm.submit("1234")
        advanceUntilIdle()
        assertEquals("Rina", vm.state.value.signedIn?.name)
        assertEquals("jwt-2", session.token.value)
    }

    @Test
    fun accountLoginValidatesLikeZodAndCodeStep() = runTest {
        setup()
        val vm = AccountLoginViewModel(AccountAuth(engine, session), session)
        vm.onIdentifier(" ab ")
        vm.submit()
        assertEquals("Isi username atau email.", vm.state.value.identifierError)
        assertEquals("Isi password.", vm.state.value.passwordError)
        assertTrue(requests.isEmpty())

        routes["POST /auth/login"] = { HttpStatusCode.OK to """{"success":true,"data":{"sent":true}}""" }
        vm.onIdentifier("Owner@x.id")
        vm.onPassword("rahasia")
        vm.submit()
        advanceTimeBy(100)
        assertEquals("owner@x.id", vm.state.value.sentTo)
        assertEquals(60, vm.state.value.wait)
        advanceTimeBy(10_000)
        assertEquals(50, vm.state.value.wait)

        vm.onCode("12a456")
        vm.verify()
        assertEquals("Kode harus 6 digit angka.", vm.state.value.codeError)
        vm.cancelCode()
    }

    @Test
    fun kitchenBoardAndAdvance() = runTest {
        val now = setup()
        val orders = """[{"orderNo":"POS-1","status":"CONFIRMED"},{"orderNo":"POS-2","status":"PENDING_CONFIRMATION"},{"orderNo":"POS-3","status":"CANCELLED"},{"orderNo":"POS-4","status":"READY"}]"""
        session.signIn("kopisore", "jwt-1")
        var loads = 0
        routes["GET /orders"] = { loads++; HttpStatusCode.OK to """{"success":true,"data":$orders}""" }
        route("PATCH /orders/POS-1/status") { """{"orderNo":"POS-1","status":"PREPARING"}""" }
        val vm = KdsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.orders.state.collect {} }
        runCurrent()

        val board = kdsBoard(vm.orders.value.data!!)
        assertEquals(1, board.pendingCount)
        assertEquals(listOf(listOf("POS-1"), emptyList(), listOf("POS-4")), board.columns.map { (_, list) -> list.map { it.orderNo } })

        vm.advance("POS-1", "PREPARING")
        runCurrent()
        assertEquals("""{"status":"PREPARING","note":""}""", (requests.last { it.method.value == "PATCH" }.body as TextContent).text)
        assertEquals(Toast("Status pesanan diperbarui.", ToastTone.SUCCESS), shown.last())
        assertEquals(2, loads) // invalidasi "orders" memuat ulang antrean
    }

    @Test
    fun ordersFiltersSearchAndSelection() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /orders") { """[{"orderNo":"POS-1","tableName":"Meja 02"},{"orderNo":"POS-2","customerName":"Budi"}]""" }
        val vm = OrdersViewModel(api, invalidations, now)
        backgroundScope.launch { vm.orders.state.collect {} }
        runCurrent()

        vm.setStatus("READY")
        assertNull(vm.orders.value.data) // kunci query baru: kembali ke loading
        runCurrent()
        assertEquals("/api/v1/orders?page=1&limit=100&status=READY", requests.last().url.encodedPathAndQuery)

        vm.setSearch(" budi ")
        val visible = vm.visible(vm.orders.value.data!!.data)
        assertEquals(listOf("POS-2"), visible.map { it.orderNo })
        assertEquals("POS-2", vm.activeNo(visible, isPhone = false))
        assertNull(vm.activeNo(visible, isPhone = true))
        vm.select("POS-1")
        assertEquals("POS-1", vm.activeNo(visible, isPhone = true))
        assertTrue(vm.sheetOpen.value)
    }

    @Test
    fun payingReadyOrderAlsoCompletesIt() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("POST /orders/POS-1/payments") { """{"orderNo":"POS-1","status":"READY","paymentStatus":"PAID"}""" }
        route("PATCH /orders/POS-1/status") { """{"orderNo":"POS-1","status":"COMPLETED","paymentStatus":"PAID"}""" }
        val vm = OrderDetailViewModel("POS-1", api, toasts, invalidations, now)

        var closed = false
        vm.pay("QRIS") { closed = true }
        advanceUntilIdle()

        assertEquals("""{"method":"QRIS"}""", (requests.first { it.method.value == "POST" }.body as TextContent).text)
        assertEquals("""{"status":"COMPLETED","note":""}""", (requests.last().body as TextContent).text)
        assertEquals(Toast("Pembayaran diterima, pesanan ditutup.", ToastTone.SUCCESS), shown.last())
        assertTrue(closed)
    }

    @Test
    fun itemEditRefundMessageAndRules() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val item = OrderItemDto(id = "i1", name = "Latte", unitPrice = 22_000.0, quantity = 2, createdAt = "t0")
        val order = OrderDto(orderNo = "POS-1", paymentStatus = "PAID", paymentMethodLabel = "QRIS", total = 50_000.0, items = listOf(item, item.copy(id = "i2")))
        route("PATCH /orders/POS-1/items/i1") { """{"orderNo":"POS-1","total":28000}""" }
        val vm = OrderDetailViewModel("POS-1", api, toasts, invalidations, now)

        vm.editItem(order, item, 1, " ", " salah input ") {}
        advanceUntilIdle()
        assertEquals("""{"quantity":1,"note":"","reason":"salah input"}""", (requests.last().body as TextContent).text)
        assertEquals("Item diperbarui. Refund Rp22.000 (QRIS).", shown.last().message)

        // Lunas tanpa hak refund: tidak boleh hapus atau mengurangi jumlah.
        val rules = itemEditRules(order, item, 1, "", "alasan", canRefund = false, pending = false)
        assertFalse(rules.canDelete)
        assertFalse(rules.canSave)
        assertEquals("Diantar", statusPill("DINE_IN", "UNPAID", "COMPLETED").label)
    }

    private val latte = ProductDto(
        id = "p1", name = "Latte", price = 20_000.0, isActive = true, publishedChannels = mapOf("POS" to true), stockStatus = "AVAILABLE",
        modifiers = listOf(com.ubykasir.pos.data.ModifierDto("m1", "Oat", 5_000.0), com.ubykasir.pos.data.ModifierDto("m2", "Shot", 3_000.5)),
    )

    @Test
    fun posCartMergesLinesAndComputesTotals() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /store") { """{"settings":{"taxRate":10,"serviceRate":5,"rounding":500,"paymentMethods":{"CASH":true,"QRIS":true,"CARD":false,"UNPAID":true,"COMPLIMENT":false}}}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()

        vm.addLine(latte, listOf("m2", "m1"), 1, "")
        vm.addLine(latte, listOf("m1", "m2"), 2, "")
        vm.addLine(latte, emptyList(), 1, "less sugar")
        val cart = vm.state.value.cart
        assertEquals(2, cart.size)
        assertEquals(3, cart[0].quantity)
        assertEquals(28_000.5, cart[0].unitPrice)
        assertEquals(listOf("CASH", "QRIS", "UNPAID"), vm.availablePaymentMethods())

        // 28.000,5 x 3 + 20.000 = 104.001,5; layanan 5% = 5.200; pajak 10% dari 109.201,5 = 10.920; 120.121,5 dibulatkan 500.
        val totals = vm.totals()
        assertEquals(104_001.5, totals.subtotal)
        assertEquals(5_200.0, totals.serviceAmount)
        assertEquals(10_920.0, totals.taxAmount)
        assertEquals(120_000.0, totals.total)

        vm.changeQuantity(1, -1)
        assertEquals(1, vm.state.value.cart.size)
    }

    @Test
    fun posCartLineNoteEditsClearsAndMerges() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        val plain = latte.copy(modifiers = emptyList())

        // Produk tanpa modifier: satu ketukan masuk keranjang tanpa catatan.
        vm.openProduct(plain)
        assertNull(vm.state.value.selectedProduct)
        vm.openLineNote(0)
        vm.setNoteDraft("  matang  ")
        vm.saveLineNote()
        assertNull(vm.state.value.noteLine)
        assertEquals("matang", vm.state.value.cart.single().note)
        assertEquals("p1||matang", vm.state.value.cart.single().key)

        // Ketukan lagi menambah baris TANPA catatan; catatan beda tidak digabung.
        vm.openProduct(plain)
        vm.openProduct(plain)
        assertEquals(listOf("matang" to 1, "" to 2), vm.state.value.cart.map { it.note to it.quantity })
        vm.setLineNote(1, "setengah")
        assertEquals(listOf("matang" to 1, "setengah" to 2), vm.state.value.cart.map { it.note to it.quantity })

        // Dibuat sama dengan baris lain: digabung, jumlah dijumlah, total item tetap.
        vm.setLineNote(1, " matang")
        assertEquals(listOf("matang" to 3), vm.state.value.cart.map { it.note to it.quantity })
        assertEquals(3, vm.state.value.itemCount)

        // Hanya spasi = kosong; batal tidak mengubah apa pun.
        vm.setLineNote(0, "   ")
        assertEquals("" to "p1||", vm.state.value.cart.single().let { it.note to it.key })
        vm.openLineNote(0)
        vm.setNoteDraft("x")
        vm.closeLineNote()
        assertEquals("", vm.state.value.cart.single().note)

        // Kolom menolak ketikan ke-121.
        vm.setNoteDraft("a".repeat(121))
        assertEquals(MAX_ITEM_NOTE_LENGTH, vm.state.value.noteDraft.length)
        vm.setLineNote(0, "b".repeat(130))
        assertEquals(120, vm.state.value.cart.single().note.length)
        assertEquals(60_000.0, vm.totals().subtotal)
    }

    @Test
    fun posModifierGroupsGateAddMergeAndReachLocalOrder() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"features":{"mod":true}}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        val steak = latte.copy(
            id = "s1", name = "Steak", price = 80_000.0,
            modifierGroups = listOf(
                com.ubykasir.pos.data.ModifierGroupDto("g1", "Saus steak", 1, 1, 1),
                com.ubykasir.pos.data.ModifierGroupDto("g2", "Sambal", 1, 2, 2),
            ),
            modifiers = listOf(
                com.ubykasir.pos.data.ModifierDto("bp", "Black pepper", 0.0, groupId = "g1"),
                com.ubykasir.pos.data.ModifierDto("sp", "SP", 0.0, groupId = "g2", sortOrder = 1),
                com.ubykasir.pos.data.ModifierDto("p", "P", 0.0, groupId = "g2", sortOrder = 2),
                com.ubykasir.pos.data.ModifierDto("up", "Upgrade saus", 7_000.0),
            ),
        )

        // Grup wajib kosong: dialog tetap terbuka, tidak ada baris.
        vm.openProduct(steak)
        vm.addSelectedProduct()
        assertEquals(steak, vm.state.value.selectedProduct)
        assertTrue(vm.state.value.cart.isEmpty())

        // P lalu SP, kemudian SP lalu P: satu baris jumlah 2, Rp174.000.
        listOf(listOf("bp", "p", "sp", "up"), listOf("up", "sp", "p", "bp")).forEach { ids ->
            vm.openProduct(steak)
            ids.forEach(vm::toggleModifier)
            vm.addSelectedProduct()
            assertNull(vm.state.value.selectedProduct)
        }
        val line = vm.state.value.cart.single()
        assertEquals(2, line.quantity)
        assertEquals(174_000.0, vm.totals().subtotal)
        assertEquals(listOf("Saus steak: Black pepper", "Sambal: SP, P", "Upgrade saus"), line.modifierNames)
        // Pesanan lokal (struk offline) membawa nama grup; id pilihan dikirim apa adanya.
        assertEquals(listOf("Saus steak", "Sambal", "Sambal", null), vm.localOrder().items.single().modifiers.map { it.groupName })
        assertEquals(setOf("bp", "p", "sp", "up"), line.modifierIds.toSet())

        // Pilihan menu belum lengkap: tidak bisa dipesan.
        vm.openProduct(steak.copy(modifiersIncomplete = true))
        runCurrent()
        assertEquals("Pilihan menu belum lengkap.", shown.last().message)
        assertNull(vm.state.value.selectedProduct)
    }

    @Test
    fun posOpenPaymentRulesAndMergeIntoOpenOrder() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"features":{"qr":true}}""" }
        route("GET /orders") { """[{"orderNo":"POS-7","type":"DINE_IN","status":"READY","paymentStatus":"UNPAID"}]""" }
        route("POST /orders/POS-7/items") { """{"orderNo":"POS-7"}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        backgroundScope.launch { vm.tableOpenOrders.state.collect {} }
        runCurrent()

        vm.openPayment()
        runCurrent()
        assertEquals("Keranjang masih kosong.", shown.last().message)

        vm.addLine(latte, emptyList(), 1, "")
        vm.openPayment()
        runCurrent()
        assertEquals("Isi nomor meja untuk pesanan dine-in.", shown.last().message)

        vm.setTableLabel("A12")
        advanceTimeBy(400)
        runCurrent()
        assertEquals("tableLabel=A12", requests.last { it.url.encodedPath.endsWith("/orders") }.url.encodedQuery.split("&").first { it.startsWith("tableLabel") })
        assertEquals("POS-7", vm.mergeTarget())
        val event = backgroundScope.launch { assertEquals(PosEvent.OpenOrder("POS-7"), vm.events.first()) }
        vm.openPayment()
        advanceUntilIdle()
        assertEquals("""{"lines":[{"productId":"p1","quantity":1,"modifierIds":[],"note":""}]}""", (requests.last { it.method.value == "POST" }.body as TextContent).text)
        assertEquals("Item ditambahkan ke pesanan POS-7.", shown.last().message)
        assertTrue(vm.state.value.cart.isEmpty())
        assertTrue(event.isCompleted)
    }

    @Test
    fun posDineInSendsTypedTableLabelAndRejectsBlank() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"features":{"qr":true}}""" }
        route("GET /orders") { "[]" }
        route("POST /orders") { """{"order":{"orderNo":"POS-9"},"duplicate":false}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        assertEquals("DINE_IN", vm.state.value.orderType)

        vm.addLine(latte, emptyList(), 1, "")
        vm.setTableLabel("   ")
        vm.openPayment()
        runCurrent()
        assertEquals("Isi nomor meja untuk pesanan dine-in.", shown.last().message)
        assertFalse(vm.state.value.paymentOpen)

        vm.setTableLabel("  A12  ")
        assertEquals("  A12  ".take(16), vm.state.value.tableLabel)
        vm.setTableLabel("12345678901234567890")
        assertEquals(16, vm.state.value.tableLabel.length)
        vm.setTableLabel("  A12  ")
        vm.openPayment()
        assertTrue(vm.state.value.paymentOpen)
        vm.createOrder(isPhone = false)
        advanceUntilIdle()
        val body = requests.last { it.method.value == "POST" }.json()
        assertEquals("A12", body["tableLabel"]!!.jsonPrimitive.content)
        assertFalse("tableId" in body)
        assertEquals("", vm.state.value.tableLabel)

        // Bukan dine-in: nomor meja tidak dikirim.
        vm.addLine(latte, emptyList(), 1, "")
        vm.setOrderType("TAKEAWAY")
        vm.setTableLabel("B3")
        vm.openPayment()
        vm.createOrder(isPhone = false)
        advanceUntilIdle()
        assertFalse("tableLabel" in requests.last { it.method.value == "POST" }.json())
    }

    @Test
    fun posServiceRateCanBeOverriddenPerOrder() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"features":{"qr":false}}""" }
        route("GET /store") { """{"name":"Kopi Sore","settings":{"serviceRate":5,"taxRate":10,"rounding":0,"paymentMethods":{"CASH":true,"COMPLIMENT":true}}}""" }
        route("POST /orders") { """{"order":{"orderNo":"POS-9"},"duplicate":false}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()
        vm.addLine(latte, emptyList(), 2, "")
        val subtotal = vm.totals().subtotal

        // Kosong = tarif toko (5%).
        assertEquals(subtotal * 0.05, vm.totals().serviceAmount, 0.001)
        vm.setServiceRateInput("10")
        assertEquals(subtotal * 0.10, vm.totals().serviceAmount, 0.001)
        vm.setServiceRateInput("0")
        assertEquals(0.0, vm.totals().serviceAmount, 0.001)
        vm.setServiceRateInput("150")
        assertEquals(subtotal * 1.0, vm.totals().serviceAmount, 0.001)
        vm.setServiceRateInput("abc")
        assertEquals(0.0, vm.totals().serviceAmount, 0.001)

        // Komplimen dan Online tidak memakai isian ini.
        vm.setServiceRateInput("10")
        assertTrue(vm.canEditServiceRate())
        vm.setOrderType("ONLINE")
        assertFalse(vm.canEditServiceRate())
        vm.setOrderType("TAKEAWAY")
        assertTrue(vm.canEditServiceRate())
        assertEquals("", vm.state.value.serviceRateInput) // ganti tipe pesanan mengosongkan isian
        vm.setServiceRateInput("10")

        vm.openPayment()
        vm.createOrder(isPhone = false)
        advanceUntilIdle()
        assertEquals(10.0, requests.last { it.method.value == "POST" }.json()["serviceRate"]!!.jsonPrimitive.double)
        assertEquals("", vm.state.value.serviceRateInput)

        // Tanpa isian, serviceRate tidak dikirim (server memakai tarif toko).
        vm.addLine(latte, emptyList(), 1, "")
        vm.openPayment()
        vm.createOrder(isPhone = false)
        advanceUntilIdle()
        assertFalse("serviceRate" in requests.last { it.method.value == "POST" }.json())
    }

    @Test
    fun posLoadsQrisPhotoOnlyWhenQrisIsChosen() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"features":{"qr":false}}""" }
        route("GET /store/qris") { """{"imageUrl":"data:image/png;base64,AAAA"}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        backgroundScope.launch { vm.qris.state.collect {} }
        runCurrent()
        assertTrue(requests.none { it.url.encodedPath.endsWith("/store/qris") })
        assertNull(vm.qris.value.data)

        vm.setPaymentMethod("QRIS")
        runCurrent()
        assertEquals("data:image/png;base64,AAAA", vm.qris.value.data)
        assertEquals(1, requests.count { it.url.encodedPath.endsWith("/store/qris") })

        // Ganti ke tunai: foto tidak ditampilkan dan tidak diminta lagi.
        vm.setPaymentMethod("CASH")
        runCurrent()
        assertEquals(1, requests.count { it.url.encodedPath.endsWith("/store/qris") })
    }

    @Test
    fun settingsQrisPhotoUploadDeleteAndSizeLimit() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        fun sent() = requests.last { it.method != HttpMethod.Get }
        var image: String? = null
        route("GET /store/qris") { """{"imageUrl":${image?.let { "\"$it\"" } ?: "null"}}""" }
        route("POST /store/qris") { image = "data:image/jpeg;base64,AQID"; """{"imageUrl":"$image"}""" }
        route("DELETE /store/qris") { image = null; """{"imageUrl":null}""" }
        val owner = StaffDto(id = "o1", name = "Bohomet", role = "OWNER")
        val vm = SettingsViewModel(owner, api, toasts, invalidations, now)
        backgroundScope.launch { vm.qris.state.collect {} }
        runCurrent()
        assertNull(vm.qris.value.data)

        vm.uploadQris(byteArrayOf(1, 2, 3))
        runCurrent()
        assertEquals("/api/v1/store/qris", sent().url.encodedPath)
        assertEquals("""{"dataUrl":"data:image/jpeg;base64,AQID"}""", (sent().body as TextContent).text)
        assertEquals(Toast("Foto QRIS disimpan.", ToastTone.SUCCESS), shown.last())
        assertEquals("data:image/jpeg;base64,AQID", vm.qris.value.data)

        // Terlalu besar: batas server 700.000 karakter data URL; tidak dikirim.
        val before = requests.size
        vm.uploadQris(ByteArray(600_000))
        runCurrent()
        assertEquals(before, requests.size)
        assertEquals("Ukuran foto QRIS terlalu besar.", shown.last().message)

        vm.deleteQris()
        runCurrent()
        assertEquals(HttpMethod.Delete, sent().method)
        assertEquals(Toast("Foto QRIS dihapus.", ToastTone.SUCCESS), shown.last())
        assertNull(vm.qris.value.data)
    }

    @Test
    fun posCreateOrderResetsAndHandlesTableConflict() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"features":{"qr":false}}""" }
        var conflict = true
        routes["POST /orders"] = {
            if (conflict) HttpStatusCode.Conflict to """{"success":false,"error":{"code":"CONFLICT","message":"Meja ini masih punya open order #POS-7; tambahkan item ke pesanan itu.","details":{"orderNo":"POS-7"}}}"""
            else HttpStatusCode.OK to """{"success":true,"data":{"order":{"orderNo":"POS-9"},"duplicate":false}}"""
        }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        assertEquals("TAKEAWAY", vm.state.value.orderType) // tanpa fitur QR, dine-in tidak tersedia

        vm.addLine(latte, emptyList(), 2, "")
        vm.openPayment()
        assertTrue(vm.state.value.paymentOpen)
        val key = vm.state.value.idempotencyKey
        assertTrue(Regex("^OFF-[0-9A-F]{4}-[0-9a-f-]{36}$").matches(key), key)

        vm.createOrder(isPhone = true)
        advanceUntilIdle()
        assertFalse(vm.state.value.paymentOpen)
        assertTrue(vm.state.value.orderOpen)
        assertEquals(2, vm.state.value.cart.single().quantity)

        conflict = false
        vm.createOrder(isPhone = false)
        advanceUntilIdle()
        val body = requests.last { it.method.value == "POST" }.json()
        assertEquals(key, body["idempotencyKey"]!!.jsonPrimitive.content)
        assertEquals("TAKEAWAY", body["type"]!!.jsonPrimitive.content)
        assertFalse("tableId" in body)
        assertEquals("POS-9", vm.state.value.confirmedOrder?.orderNo)
        assertTrue(vm.state.value.cart.isEmpty())
        assertTrue(vm.state.value.idempotencyKey != key)
        assertEquals("Order berhasil dibuat.", shown.last().message)
    }

    @Test
    fun posConfirmPrintsReceiptAndKitchenTicketsByCategory() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /products") {
            """[{"id":"p1","name":"Latte","category":{"id":"coffee","name":"Coffee"}},{"id":"p2","name":"Croissant","category":{"id":"dessert","name":"Desserts"}}]"""
        }
        route("POST /orders") {
            """{"order":{"orderNo":"POS-9","createdAt":"2026-12-22T10:00:00Z","items":[{"id":"i1","productId":"p1","name":"Latte","quantity":2},{"id":"i2","productId":"p2","name":"Croissant","quantity":1}]}}"""
        }
        route("GET /orders/POS-9/receipt") { """{"order":{"orderNo":"POS-9","createdAt":"2026-12-22T10:00:00Z"},"store":{"name":"Kopi Sore"}}""" }
        val sent = mutableListOf<Pair<String, String>>()
        val printers = object : com.ubykasir.pos.print.Printers {
            override val pairHint = ""
            override suspend fun list() = emptyList<com.ubykasir.pos.print.PrinterDevice>()
            override suspend fun send(id: String, bytes: ByteArray) { sent += id to bytes.decodeToString() }
        }
        val printer = com.ubykasir.pos.print.PrintService(printers, MemoryPreferences(), toasts, this)
        printer.select(com.ubykasir.pos.print.PrinterDevice("KASIR", "Kasir"))
        printer.addKitchen()
        val id = printer.state.value.kitchens.single().id
        printer.updateKitchen(id) { it.copy(name = "Dapur minuman", printer = com.ubykasir.pos.print.PrinterDevice("BAR", "Bar"), categoryIds = listOf("coffee")) }
        val vm = PosViewModel(null, api, toasts, invalidations, now, printer)
        backgroundScope.launch { vm.products.state.collect {} }
        runCurrent()

        vm.addLine(latte, emptyList(), 2, "")
        vm.createOrder(isPhone = false)
        // Bukan advanceUntilIdle: produk dimuat ulang tiap 20 detik sehingga antrean tidak pernah kosong.
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf("KASIR", "BAR"), sent.map { it.first }, shown.map { it.message }.toString())
        assertTrue("Kopi Sore" in sent[0].second)
        assertTrue("2x Latte" in sent[1].second && "Croissant" !in sent[1].second)
        assertEquals("Dicetak ke Kasir, Bar.", shown.last().message)
    }

    @Test
    fun posDiscountAppliesWhileTypingAndIsSent() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /store") { """{"name":"Kopi Sore","settings":{"serviceRate":0,"taxRate":0}}""" }
        route("POST /orders") { """{"order":{"orderNo":"POS-10"},"duplicate":false}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()
        vm.addLine(latte, emptyList(), 1, "")

        // Tanpa tombol: angka yang diketik langsung berlaku (sama dengan web).
        vm.setDiscountInput("10")
        assertEquals(10.0, vm.state.value.discountPercent)
        assertEquals(2_000.0, vm.totals().discountAmount)
        assertEquals(18_000.0, vm.totals().total)
        vm.setDiscountInput("150")
        assertEquals(100.0, vm.state.value.discountPercent)
        vm.normalizeDiscountInput()
        assertEquals("100", vm.state.value.discountInput)
        vm.setDiscountInput("-5")
        assertEquals(0.0, vm.state.value.discountPercent)
        vm.setDiscountInput("")
        assertEquals(0.0, vm.state.value.discountPercent)
        vm.normalizeDiscountInput()
        assertEquals("0", vm.state.value.discountInput)

        vm.setDiscountInput("12.5")
        vm.createOrder(false)
        runCurrent()
        val body = requests.last { it.method == HttpMethod.Post }.json()
        assertEquals("12.5", body["discountPercent"].toString())
        assertEquals(0.0, vm.state.value.discountPercent)
        assertEquals("0", vm.state.value.discountInput)
    }

    @Test
    fun posOnlineServiceFeeReplacesStoreServiceAndIsSent() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /store") { """{"name":"Kopi Sore","settings":{"serviceRate":5,"taxRate":10}}""" }
        route("POST /orders") { """{"order":{"orderNo":"POS-9"},"duplicate":false}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()
        vm.addLine(latte, emptyList(), 1, "")
        assertEquals(23_100.0, vm.totals().total) // takeaway: service toko 5% + pajak
        vm.setOrderType("ONLINE")
        assertEquals(22_000.0, vm.totals().total) // fee kosong = Rp0, service toko tidak dihitung
        vm.setServiceFeeInput("10")
        assertEquals(24_000.0, vm.totals().total) // 20.000 + pajak 2.000 + fee 10% 2.000
        vm.setServiceFeeType("AMOUNT")
        vm.setServiceFeeInput("3000")
        assertEquals(25_000.0, vm.totals().total)
        vm.createOrder(false)
        runCurrent()
        val body = requests.last { it.method == HttpMethod.Post }.json()
        assertEquals("""{"type":"AMOUNT","value":3000.0}""", body["serviceFee"].toString())
        assertEquals("", vm.state.value.serviceFeeInput)
        assertNull(vm.serviceFee()) // reset ke dine-in

        vm.setOrderType("ONLINE")
        vm.setPaymentMethod("COMPLIMENT")
        assertNull(vm.serviceFee())
    }

    // P-011a: ongkir hanya Delivery, Rupiah bulat tegas, tanpa layanan/pajak, dikirim terpisah, diblokir saat komplimen.
    @Test
    fun posDeliveryShippingIsStrictSeparateAndSent() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /store") { """{"name":"Kopi Sore","settings":{"serviceRate":5,"taxRate":10,"paymentMethods":{"CASH":true,"COMPLIMENT":true}}}""" }
        route("POST /orders") { """{"order":{"orderNo":"POS-9","shippingAmount":12500,"total":35600},"duplicate":false}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()
        vm.addLine(latte, emptyList(), 1, "")
        vm.setOrderType("TAKEAWAY")
        vm.setShippingInput("12.500")
        assertEquals(0.0, vm.shippingAmount()) // bukan Delivery: ongkir tidak dihitung
        vm.setOrderType("DELIVERY")
        assertEquals("", vm.state.value.shippingInput) // ganti tipe mengosongkan isian
        assertEquals(23_100.0, vm.totals().total) // kosong = 0
        vm.setShippingInput("12.500")
        assertEquals(12_500.0, vm.shippingAmount())
        assertEquals(35_600.0, vm.totals().total) // 20.000 + layanan 1.000 + pajak 2.100 + ongkir 12.500
        assertEquals(1_000.0, vm.totals().serviceAmount)
        assertEquals(2_100.0, vm.totals().taxAmount)
        assertEquals(12_500.0, vm.localOrder().shippingAmount)
        assertEquals(35_600.0, vm.localOrder().total)

        listOf("12500,5", "12.5", "-1", "abc", "1000000000001").forEach { bad ->
            vm.setShippingInput(bad)
            assertEquals("Ongkir harus Rupiah bulat", vm.shippingError(), bad)
            assertEquals(23_100.0, vm.totals().total, bad) // tidak dibulatkan diam-diam
        }
        val posts = requests.count { it.method == HttpMethod.Post }
        vm.createOrder(false)
        runCurrent()
        assertEquals(posts, requests.count { it.method == HttpMethod.Post }) // diblokir, tidak dikirim
        assertTrue(shown.any { it.message == "Ongkir harus Rupiah bulat" })

        vm.setShippingInput("12500")
        vm.setPaymentMethod("COMPLIMENT")
        assertEquals("Komplimen tidak memakai ongkir", vm.shippingError())
        vm.setPaymentMethod("CASH")
        assertNull(vm.shippingError())
        vm.createOrder(false)
        runCurrent()
        val body = requests.last { it.method == HttpMethod.Post }.json()
        assertEquals("DELIVERY", body["type"]?.jsonPrimitive?.content)
        assertEquals("12500.0", body["shippingAmount"].toString())
        assertEquals("", vm.state.value.shippingInput)
        assertEquals(12_500.0, vm.state.value.confirmedOrder?.shippingAmount)
    }

    @Test
    fun posOfflineQueuesOrderPrintsLocallyAndSyncsWithSameKey() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /products") { """[{"id":"p1","name":"Latte","price":25000,"isActive":true,"publishedChannels":{"POS":true},"category":{"id":"coffee","name":"Coffee"}}]""" }
        route("GET /store") { """{"name":"Kopi Sore","settings":{"serviceRate":5}}""" }
        val prefs = MemoryPreferences()
        val offline = com.ubykasir.pos.data.OfflineStore(prefs, session, api, toasts, invalidations, backgroundScope, retryMs = 600_000)
        val sent = mutableListOf<Pair<String, String>>()
        val printers = object : com.ubykasir.pos.print.Printers {
            override val pairHint = ""
            override suspend fun list() = emptyList<com.ubykasir.pos.print.PrinterDevice>()
            override suspend fun send(id: String, bytes: ByteArray) { sent += id to bytes.decodeToString() }
        }
        val printer = com.ubykasir.pos.print.PrintService(printers, MemoryPreferences(), toasts, this)
        printer.select(com.ubykasir.pos.print.PrinterDevice("KASIR", "Kasir"))
        val vm = PosViewModel(null, api, toasts, invalidations, now, printer, offline)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.store.state.collect {} }
        runCurrent()

        // Internet putus: Kasir tetap memakai produk dan toko terakhir yang tersimpan di perangkat.
        val down: () -> Pair<HttpStatusCode, String> = { throw IllegalStateException("tidak ada koneksi") }
        listOf("GET /products", "GET /store", "POST /orders").forEach { routes[it] = down }
        vm.products.refresh()
        vm.store.refresh()
        runCurrent()
        assertEquals(listOf("Latte"), vm.posProducts().map { it.name })
        assertEquals("Kopi Sore", vm.store.value.data?.name)
        assertTrue(offline.offline.value)

        vm.addLine(latte, emptyList(), 2, "")
        vm.setLineNote(0, " matang ")
        vm.setOrderType("DELIVERY")
        vm.setShippingInput("12.000")
        val key = vm.state.value.idempotencyKey
        val total = vm.totals().total
        vm.createOrder(isPhone = false)
        advanceTimeBy(1_000)
        runCurrent()
        val queued = offline.pending.value.single()
        assertEquals(key.take(8), queued.tempNo)
        assertTrue(queued.tempNo.startsWith("OFF-"))
        assertEquals(key, queued.body.idempotencyKey)
        assertEquals(total, queued.total)
        assertEquals(12_000.0, queued.body.shippingAmount)
        assertEquals(54_000.0, total) // 40.000 + layanan 5% 2.000 + ongkir 12.000, sama dengan hitungan server
        assertEquals(queued.createdAt, queued.body.offlineAt)
        assertEquals("matang", queued.body.lines.single().note)
        assertEquals(queued.tempNo, vm.state.value.confirmedOrder?.orderNo)
        assertTrue(vm.state.value.cart.isEmpty())
        assertTrue(vm.state.value.idempotencyKey != key)
        assertTrue(shown.any { it.message == "Offline: pesanan ${queued.tempNo} disimpan dan dikirim otomatis saat online." })
        assertTrue(sent.any { (id, text) -> id == "KASIR" && queued.tempNo in text && "Kopi Sore" in text && "Latte" in text && "Catatan: matang" in text }, sent.toString())

        // Masih offline: antrean tetap. Online lagi: dikirim dengan kunci dan jam penjualan yang sama, lalu dihapus.
        offline.syncOnce()
        assertEquals(1, offline.pending.value.size)
        route("POST /orders") { """{"order":{"orderNo":"POS-77"},"duplicate":false}""" }
        offline.syncOnce()
        val body = requests.last { it.url.encodedPath.endsWith("/orders") }.json()
        assertEquals(key, body["idempotencyKey"]?.jsonPrimitive?.content)
        assertEquals(queued.createdAt, body["offlineAt"]?.jsonPrimitive?.content)
        assertEquals("12000.0", body["shippingAmount"].toString())
        assertEquals("matang", body["lines"]!!.jsonArray.single().jsonObject["note"]!!.jsonPrimitive.content)
        assertTrue(offline.pending.value.isEmpty())
        runCurrent()
        assertTrue(shown.any { it.message == "1 pesanan offline tersinkron." }, shown.toString())

        // Ditolak server (bukan jaringan): ditandai gagal, tetap tersimpan, dan termuat lagi setelah aplikasi dibuka ulang.
        route("POST /orders", HttpStatusCode.Conflict) { """{"success":false,"error":{"code":"CONFLICT","message":"Produk sudah dihapus."}}""" }
        offline.enqueue(queued.copy(tempNo = "OFF-AAAA"))
        offline.syncOnce()
        assertEquals("Produk sudah dihapus.", offline.pending.value.single().error)
        val reopened = com.ubykasir.pos.data.OfflineStore(prefs, session, api, toasts, invalidations, backgroundScope)
        reopened.syncOnce()
        assertEquals(listOf("OFF-AAAA"), reopened.pending.value.map { it.tempNo })
    }

    @Test
    fun shellOfflineKeepsStoreNameAndPlanTabs() = runTest {
        val now = setup()
        session.signIn("anf", "jwt-1")
        route("GET /store") { """{"name":"anf"}""" }
        route("GET /entitlements") { """{"features":{"inv":false,"qr":true}}""" }
        val offline = com.ubykasir.pos.data.OfflineStore(MemoryPreferences(), session, api, toasts, invalidations, backgroundScope)
        val owner = com.ubykasir.pos.data.StaffDto(id = "st1", name = "Ani", role = "OWNER")
        fun shell() = com.ubykasir.pos.ui.shell.ShellViewModel(owner, api, com.ubykasir.pos.data.AccountAuth(engine, session), invalidations, now, toasts, offline = offline)
        val online = shell()
        backgroundScope.launch { online.store.state.collect {} }
        backgroundScope.launch { online.entitlements.state.collect {} }
        runCurrent()
        val tabs = online.tabs(online.entitlements.value.data?.features)

        val down: () -> Pair<HttpStatusCode, String> = { throw IllegalStateException("tidak ada koneksi") }
        routes["GET /store"] = down
        routes["GET /entitlements"] = down
        val offlineShell = shell()
        backgroundScope.launch { offlineShell.store.state.collect {} }
        backgroundScope.launch { offlineShell.entitlements.state.collect {} }
        runCurrent()
        assertEquals("anf", offlineShell.store.value.data?.name)
        assertEquals(tabs, offlineShell.tabs(offlineShell.entitlements.value.data?.features))
        assertFalse("inv" in tabs)
        assertTrue("tables" in tabs)
    }

    @Test
    fun serviceCallsSoundOnlyForNewCallsAndServe() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        var pending = """[{"id":"r1","tableId":"t1","tableName":"Meja 01","type":"WAITER","typeLabel":"Panggil pelayan","createdAt":"2026-12-22T10:00:00Z"}]"""
        route("GET /service-requests") { pending }
        route("POST /service-requests/r1/serve") { "{}" }
        val owner = com.ubykasir.pos.data.StaffDto(id = "st1", name = "Ani", role = "OWNER")
        val vm = com.ubykasir.pos.ui.shell.ShellViewModel(owner, api, com.ubykasir.pos.data.AccountAuth(engine, session), invalidations, now, toasts)
        assertTrue(vm.watchesServiceCalls(mapOf("qr" to true)))
        assertFalse(vm.watchesServiceCalls(mapOf("qr" to false)))
        val kitchen = com.ubykasir.pos.ui.shell.ShellViewModel(owner.copy(role = "KITCHEN"), api, com.ubykasir.pos.data.AccountAuth(engine, session), invalidations, now, toasts)
        assertFalse(kitchen.watchesServiceCalls(mapOf("qr" to true)))

        backgroundScope.launch { vm.serviceCalls.state.collect {} }
        runCurrent()
        val first = vm.serviceCalls.value.data.orEmpty()
        assertEquals(listOf("Meja 01"), first.map { it.tableName })
        assertTrue(vm.takeNewCalls(first)) // panggilan baru: bunyi
        assertFalse(vm.takeNewCalls(first)) // data sama saat dimuat ulang: tanpa bunyi

        vm.serveCall("r1")
        pending = "[]"
        runCurrent()
        assertTrue(requests.any { it.url.encodedPath.endsWith("/service-requests/r1/serve") })
        assertTrue(vm.serviceCalls.value.data.orEmpty().isEmpty())
        assertEquals("Permintaan meja dilayani.", shown.last().message)

        // Panggilan berikutnya dari meja lain berbunyi lagi; dimuat ulang tiap 10 detik.
        pending = """[{"id":"r2","tableId":"t2","tableName":"Meja 02","type":"BILL","typeLabel":"Minta bill","createdAt":"2026-12-22T10:05:00Z"}]"""
        advanceTimeBy(10_001)
        runCurrent()
        assertTrue(vm.takeNewCalls(vm.serviceCalls.value.data.orEmpty()))
    }

    @Test
    fun pushTokenRegisteredForWatchersAndRemovedForKitchenAndLogout() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("POST /devices/push-token") { "{}" }
        route("POST /devices/push-token/remove") { "{}" }
        val owner = com.ubykasir.pos.data.StaffDto(id = "st1", name = "Ani", role = "OWNER")
        val auth = com.ubykasir.pos.data.AccountAuth(engine, session)
        val vm = com.ubykasir.pos.ui.shell.ShellViewModel(owner, api, auth, invalidations, now, toasts, pushToken = { "fcm-1" to "ANDROID" })
        fun bodies(path: String) = requests.filter { it.url.encodedPath.endsWith(path) }.map { (it.body as io.ktor.http.content.TextContent).text }

        vm.syncPush(watch = true)
        runCurrent()
        assertEquals(listOf("""{"token":"fcm-1","platform":"ANDROID"}"""), bodies("/devices/push-token"))

        // Perangkat yang sama dipakai Dapur: token dilepas agar Dapur tidak menerima panggilan.
        vm.syncPush(watch = false)
        runCurrent()
        assertEquals(listOf("""{"token":"fcm-1"}"""), bodies("/devices/push-token/remove"))

        var loggedOut = false
        vm.logout { loggedOut = true }
        runCurrent()
        assertEquals(2, bodies("/devices/push-token/remove").size)
        assertTrue(loggedOut)

        // Tanpa token (iOS / Firebase tidak tersedia): tidak ada permintaan.
        val none = com.ubykasir.pos.ui.shell.ShellViewModel(owner, api, auth, invalidations, now, toasts, pushToken = { null })
        none.syncPush(watch = true)
        runCurrent()
        assertEquals(1, bodies("/devices/push-token").size)
    }

    @Test
    fun productEditRefreshesListAfterSave() = runTest {
        val now = setup()
        session.signIn("anf", "jwt-1")
        var name = "Lama"
        route("GET /products") { """[{"id":"p1","name":"$name","price":20000,"costPrice":12000,"hpp":12000,"stockQty":100,"isActive":true,"category":{"id":"c1","name":"Paket"}}]""" }
        route("GET /entitlements") { """{"features":{"inv":false,"hpp":false}}""" }
        route("PATCH /products/p1") { name = "Baru"; """{"id":"p1"}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        vm.openEdit(vm.visibleProducts()[0])
        vm.setEditForm(vm.state.value.editForm.copy(name = "Baru"))
        vm.saveEdit()
        runCurrent()
        assertEquals("Baru", vm.visibleProducts()[0].name)
    }

    @Test
    fun productEditOnInventoryPlanSendsOnlyBasicFields() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /products") { """[{"id":"p1","name":"Nasi","price":20000,"isTracked":true,"isActive":true,"category":{"id":"c1","name":"Paket"},"recipe":[{"ingredientId":"i1","ingredientName":"Ayam","quantity":1}]}]""" }
        route("GET /entitlements") { """{"features":{"inv":true,"hpp":true}}""" }
        route("PATCH /products/p1") { """{"id":"p1"}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        assertFalse(vm.manualHpp())
        vm.openEdit(vm.visibleProducts()[0])
        vm.setEditForm(vm.state.value.editForm.copy(name = "Nasi Ayam"))
        assertTrue(vm.canEdit()) // QTY kosong tidak menghalangi di paket Inventory
        vm.saveEdit()
        runCurrent()
        val body = requests.last { it.method == HttpMethod.Patch }.json()
        assertEquals(setOf("name", "description", "categoryId", "extraCategoryIds", "price", "imageUrl"), body.keys)
        assertEquals("Nasi Ayam", body["name"]!!.jsonPrimitive.content)
        assertEquals(Toast("Produk disimpan.", ToastTone.SUCCESS), shown.last())
    }

    private val catsJson = """[{"id":"c1","name":"Kopi","sortOrder":0,"productCount":1},{"id":"c2","name":"Steak","sortOrder":1,"productCount":3},{"id":"c3","name":"Minuman","sortOrder":2,"productCount":0}]"""
    private val catProducts = """[{"id":"a","name":"Latte","price":1,"isActive":true,"category":{"id":"c1","name":"Kopi"}},
        {"id":"b","name":"Sirloin","price":1,"isActive":true,"category":{"id":"c2","name":"Steak"}},
        {"id":"c","name":"Tenderloin","price":1,"isActive":true,"category":{"id":"c2","name":"Steak"}},
        {"id":"d","name":"Steak Lama","price":1,"isActive":false,"category":{"id":"c2","name":"Steak"}}]"""

    private fun TestScope.categoryVm(now: Now): ProductsViewModel {
        route("GET /categories") { catsJson }
        route("GET /products") { catProducts }
        route("GET /entitlements") { """{"features":{"inv":false,"hpp":false}}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.categories.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun categoryManageMoveSendsWholeListInOneCallAndRollsBackOnFailure() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val vm = categoryVm(now)
        route("PUT /categories/order") { """{"ids":["c1","c3","c2"]}""" }
        vm.moveCategory(2, -1)
        runCurrent()
        val puts = requests.filter { it.method == HttpMethod.Put }
        assertEquals(1, puts.size)
        assertEquals(listOf("c1", "c3", "c2"), puts.single().json()["ids"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("Kopi", "Minuman", "Steak"), vm.orderedCategories().map { it.name })
        assertEquals(Toast("Urutan disimpan.", ToastTone.SUCCESS), shown.last())

        route("PUT /categories/order", HttpStatusCode.InternalServerError) { """{"success":false,"error":{"code":"INTERNAL_ERROR","message":"x"}}""" }
        vm.moveCategory(0, 1)
        runCurrent()
        assertEquals(listOf("c3", "c1", "c2"), vm.state.value.orderFailed)
        assertEquals(listOf("Kopi", "Steak", "Minuman"), vm.orderedCategories().map { it.name })
        assertFalse(vm.state.value.orderSaving)
        route("PUT /categories/order") { """{"ids":[]}""" }
        vm.retryOrder()
        runCurrent()
        assertNull(vm.state.value.orderFailed)
        assertEquals(listOf("Minuman", "Kopi", "Steak"), vm.orderedCategories().map { it.name })
    }

    @Test
    fun categoryRenameValidatesAndSendsTrimmedName() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val vm = categoryVm(now)
        val kopi = vm.orderedCategories()[0]
        vm.startRename(kopi)
        vm.setRenameValue("   ")
        vm.saveRename()
        assertEquals("Nama kategori wajib diisi.", vm.state.value.renameError)
        vm.setRenameValue("x".repeat(41))
        vm.saveRename()
        assertEquals("Paling banyak 40 huruf.", vm.state.value.renameError)
        assertTrue(requests.none { it.method == HttpMethod.Patch })
        route("PATCH /categories/c1", HttpStatusCode.Conflict) { """{"success":false,"error":{"code":"CONFLICT","message":"kembar"}}""" }
        vm.setRenameValue("Steak")
        vm.saveRename()
        runCurrent()
        assertEquals("Sudah ada kategori bernama ini. Pakai nama lain.", vm.state.value.renameError)
        assertEquals("Steak", vm.state.value.renameValue)
        route("PATCH /categories/c1") { """{"id":"c1","name":"Espresso"}""" }
        vm.setRenameValue("  Espresso  ")
        vm.saveRename()
        runCurrent()
        assertEquals("Espresso", requests.last { it.method == HttpMethod.Patch }.json()["name"]!!.jsonPrimitive.content)
        assertNull(vm.state.value.renameId)
        assertEquals(Toast("Nama kategori diganti.", ToastTone.SUCCESS), shown.last())
    }

    @Test
    fun categoryDeleteEmptyConfirmsAndBlockedNeverCallsServer() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val vm = categoryVm(now)
        val cats = vm.orderedCategories().associateBy { it.name }
        vm.askDeleteCategory(cats.getValue("Steak"))
        assertEquals("Masih ada 3 menu di kategori ini: 2 aktif dan 1 nonaktif. Pindahkan menunya ke kategori lain, atau hapus menunya, lalu coba lagi.", vm.state.value.blocked!!.text)
        assertNull(vm.state.value.deleteCategory)
        assertTrue(requests.none { it.method == HttpMethod.Delete })
        vm.showCategoryProducts(vm.state.value.blocked!!)
        assertEquals("c2", vm.state.value.categoryFilter)
        assertEquals(ProductView.ACTIVE, vm.state.value.view)
        assertFalse(vm.state.value.manageOpen)

        vm.askDeleteCategory(cats.getValue("Minuman"))
        assertEquals("Minuman", vm.state.value.deleteCategory!!.name)
        vm.dismissDeleteCategory()
        assertTrue(requests.none { it.method == HttpMethod.Delete })
        vm.askDeleteCategory(cats.getValue("Minuman"))
        route("DELETE /categories/c3") { """{"id":"c3"}""" }
        vm.confirmDeleteCategory()
        runCurrent()
        assertEquals(1, requests.count { it.method == HttpMethod.Delete })
        assertEquals(Toast("Kategori Minuman dihapus.", ToastTone.SUCCESS), shown.last())
        assertNull(vm.state.value.deleteCategory)
    }

    @Test
    fun categoryDeleteServerConflictShowsFreshCounts() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val vm = categoryVm(now)
        route("DELETE /categories/c3", HttpStatusCode.Conflict) { """{"success":false,"error":{"code":"CONFLICT","message":"berisi","details":{"total":2,"active":0,"inactive":2}}}""" }
        vm.askDeleteCategory(vm.orderedCategories().first { it.id == "c3" })
        vm.confirmDeleteCategory()
        runCurrent()
        val blocked = vm.state.value.blocked!!
        assertEquals("Masih ada 2 menu nonaktif di kategori ini. Menu nonaktif tetap dihitung; hapus permanen atau pindahkan dulu lewat filter Nonaktif.", blocked.text)
        assertNull(vm.state.value.deleteCategory)
        vm.showCategoryProducts(blocked)
        assertEquals(ProductView.INACTIVE, vm.state.value.view)
    }

    @Test
    fun productsFilterByCategoryKeepsStatusAndHidesEmptyChips() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        val vm = categoryVm(now)
        assertEquals(listOf("Kopi", "Steak"), vm.shownChips().map { it.name })
        assertEquals(3, vm.viewCount())
        vm.setCategoryFilter("c2")
        assertEquals(listOf("Sirloin", "Tenderloin"), vm.visibleProducts().map { it.name })
        assertEquals(3, vm.activeCount())
        vm.setView(ProductView.INACTIVE)
        assertEquals("c2", vm.activeCategoryId())
        assertEquals(listOf("Steak Lama"), vm.visibleProducts().map { it.name })
        assertEquals(listOf("Steak"), vm.shownChips().map { it.name })
        vm.setView(ProductView.ACTIVE)
        vm.setCategoryFilter("c1")
        vm.setView(ProductView.INACTIVE)
        assertEquals(listOf("Kopi", "Steak"), vm.shownChips().map { it.name }.sorted())
        assertTrue(vm.visibleProducts().isEmpty())
        vm.setCategoryFilter("hilang")
        assertNull(vm.activeCategoryId())
        assertEquals(1, vm.visibleProducts().size)
    }

    @Test
    fun productExtraCategoryShowsInBothFiltersAndIsSentOnSave() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /categories") { """[{"id":"c1","name":"Coffee","sortOrder":0,"productCount":2},{"id":"c2","name":"Favorite","sortOrder":1,"productCount":1}]""" }
        route("GET /products") { """[{"id":"p1","name":"Cappuccino","price":20000,"isActive":true,"category":{"id":"c1","name":"Coffee"},"extraCategories":[{"id":"c2","name":"Favorite"}]},
            {"id":"p2","name":"Latte","price":22000,"isActive":true,"category":{"id":"c1","name":"Coffee"}}]""" }
        route("GET /entitlements") { """{"features":{"inv":false,"hpp":false}}""" }
        route("PATCH /products/p1") { """{"id":"p1"}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        backgroundScope.launch { vm.categories.state.collect {} }
        runCurrent()
        assertEquals(1, vm.countIn("c2"))
        assertEquals(2, vm.countIn("c1"))
        vm.setCategoryFilter("c2")
        assertEquals(listOf("Cappuccino"), vm.visibleProducts().map { it.name })
        vm.setCategoryFilter("c1")
        assertEquals(listOf("Cappuccino", "Latte"), vm.visibleProducts().map { it.name })

        val cappuccino = vm.products.state.value.data!!.first { it.id == "p1" }
        vm.openEdit(cappuccino)
        assertEquals(listOf("c2"), vm.state.value.editForm.extraCategoryIds)
        vm.setEditForm(vm.state.value.editForm.copy(extraCategoryIds = emptyList()))
        vm.saveEdit()
        runCurrent()
        val body = requests.last { it.method == HttpMethod.Patch }.json()
        assertEquals("c1", body["categoryId"]!!.jsonPrimitive.content)
        assertEquals(0, body["extraCategoryIds"]!!.jsonArray.size)
    }

    @Test
    fun posChipForExtraCategoryListsTheMenuAndKeepsItInPrimary() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /products") { """[{"id":"a","name":"Latte","price":1,"isActive":true,"stockStatus":"AVAILABLE","publishedChannels":{"POS":true},"category":{"id":"c1","name":"Kopi"},"extraCategories":[{"id":"c9","name":"Favorite"}]},
            {"id":"b","name":"Sirloin","price":1,"isActive":true,"stockStatus":"AVAILABLE","publishedChannels":{"POS":true},"category":{"id":"c2","name":"Steak"}}]""" }
        route("GET /entitlements") { """{"features":{"qr":false}}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        runCurrent()
        assertEquals(listOf("All", "Kopi", "Favorite", "Steak"), vm.categories()) // sortOrder sama: urutan kemunculan
        // Urutan mengikuti Kelola kategori: Favorite (paling atas, hanya tambahan) di kiri setelah All.
        route("GET /products") { """[{"id":"a","name":"Latte","price":1,"isActive":true,"stockStatus":"AVAILABLE","publishedChannels":{"POS":true},"category":{"id":"c1","name":"Kopi","sortOrder":5},"extraCategories":[{"id":"c9","name":"Favorite","sortOrder":-1}]},
            {"id":"b","name":"Sirloin","price":1,"isActive":true,"stockStatus":"AVAILABLE","publishedChannels":{"POS":true},"category":{"id":"c2","name":"Steak","sortOrder":2}}]""" }
        vm.products.refresh()
        runCurrent()
        assertEquals(listOf("All", "Favorite", "Steak", "Kopi"), vm.categories())
        vm.setCategory("Favorite")
        assertEquals(listOf("Latte"), vm.visibleProducts().map { it.name })
        vm.setCategory("Kopi")
        assertEquals(listOf("Latte"), vm.visibleProducts().map { it.name })
    }

    @Test
    fun posCategoryChipThatDisappearsFallsBackToAll() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        var steakName = "Steak"
        route("GET /products") { """[{"id":"a","name":"Latte","price":1,"isActive":true,"stockStatus":"AVAILABLE","publishedChannels":{"POS":true},"category":{"id":"c1","name":"Kopi"}},
            {"id":"b","name":"Sirloin","price":1,"isActive":true,"stockStatus":"AVAILABLE","publishedChannels":{"POS":true},"category":{"id":"c2","name":"$steakName"}}]""" }
        route("GET /entitlements") { """{"features":{"qr":false}}""" }
        val vm = PosViewModel(null, api, toasts, invalidations, now)
        backgroundScope.launch { vm.products.state.collect {} }
        runCurrent()
        vm.setCategory("Steak")
        assertEquals(listOf("Sirloin"), vm.visibleProducts().map { it.name })
        steakName = "Grill"
        vm.products.refresh()
        runCurrent()
        assertEquals("All", vm.activeCategory())
        assertEquals(2, vm.visibleProducts().size)
    }

    @Test
    fun productImageUploadFillsOpenFormAndShowsErrors() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("POST /products/images") { """{"imageUrl":"/api/v1/media/products/t1/a.jpg"}""" }
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        vm.openNew()
        vm.uploadImage(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))
        runCurrent()
        val sent = requests.last { it.url.encodedPath.endsWith("/products/images") }
        assertEquals("image/jpeg", sent.body.contentType.toString())
        assertEquals("/api/v1/media/products/t1/a.jpg", vm.state.value.productForm.imageUrl)
        assertFalse(vm.state.value.imageUploading)
        assertEquals("https://ubykasir.com/api/v1/media/products/t1/a.jpg", com.ubykasir.pos.data.ApiConfig.imageUrl(vm.state.value.productForm.imageUrl))
        assertEquals("https://cdn.example/x.png", com.ubykasir.pos.data.ApiConfig.imageUrl("https://cdn.example/x.png"))

        route("POST /products/images", HttpStatusCode.BadRequest) { """{"success":false,"error":{"code":"BAD_REQUEST","message":"Ukuran gambar maksimal 2 MB."}}""" }
        vm.uploadImage(byteArrayOf(1))
        runCurrent()
        assertEquals("Ukuran gambar maksimal 2 MB.", shown.last().message)
        assertEquals("/api/v1/media/products/t1/a.jpg", vm.state.value.productForm.imageUrl)
    }

    @Test
    fun homeVariantCountsOnboardingAndConfirm() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("POST /orders/POS-5/confirm") { """{"orderNo":"POS-5","status":"CONFIRMED"}""" }
        val vm = HomeViewModel(com.ubykasir.pos.data.StaffDto(id = "st1", name = "Ani", role = "OWNER"), api, session, toasts, invalidations, now)
        runCurrent()
        assertEquals("FOKUS", vm.variant.value)
        session.setHomeView("ANEH")
        runCurrent()
        assertEquals("FOKUS", vm.variant.value) // nilai tak dikenal diabaikan seperti web
        vm.changeVariant("PAPAN")
        runCurrent()
        assertEquals("PAPAN", vm.variant.value)

        val data = com.ubykasir.pos.data.DashboardData(activeOrders = listOf(OrderSummaryDto(orderNo = "A"), OrderSummaryDto(orderNo = "B")))
        assertEquals(mapOf("pesanan" to 2, "meja" to 0, "stok" to 0, "produk" to 0), homeTabCounts(data))
        assertEquals(1, homeTabCounts(data.copy(pendingOrders = listOf(OrderDto(orderNo = "C"))))["pesanan"])

        val menu = listOf(latte.copy(costPrice = 9_000.0))
        assertEquals(listOf(true, true, true, false), onboardingSteps(false, menu, null, 1, 0)!!.map { it.done })
        assertNull(onboardingSteps(false, menu, null, 1, 1))
        assertEquals(listOf(false, true, false, false), onboardingSteps(true, menu, emptyList(), null, null)!!.map { it.done })

        vm.confirm(OrderDto(orderNo = "POS-5"))
        advanceUntilIdle()
        assertEquals(Toast("Pesanan dikonfirmasi. Stok dikonsumsi.", ToastTone.SUCCESS), shown.last())
    }

    private val closingJson = """{"date":"2026-12-21","totalAmount":82000,"transactions":3,"unpaidCount":1,"firstOrderAt":"2026-12-21T01:00:00Z","items":4,"adjustment":-2000,
        "methods":[{"method":"QRIS","label":"QRIS","amount":32000,"items":1,"transactions":1},{"method":"CASH","label":"Tunai","amount":50000,"items":3,"transactions":2}],
        "rows":[{"name":"Latte","category":"Coffee","unitPrice":25000,"imageUrl":"","quantity":2,"subtotal":50000,"cells":{"QRIS":{"amount":0,"quantity":0},"CASH":{"amount":50000,"quantity":2}}},
        {"name":"Americano","category":"Coffee","unitPrice":22000,"imageUrl":"","quantity":1,"subtotal":32000,"cells":{"QRIS":{"amount":32000,"quantity":1},"CASH":{"amount":0,"quantity":0}}},
        {"name":"Croissant","category":"Bakery","unitPrice":0,"imageUrl":"","quantity":1,"subtotal":0,"cells":{"QRIS":{"amount":0,"quantity":0},"CASH":{"amount":0,"quantity":0}}}]}"""

    @Test
    fun reportsClosingEntriesDrawerSaveAndOutlet() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        route("GET /reports/daily-closing") { closingJson }
        route("POST /cash-counts") { """{"id":"cc1"}""" }
        route("PATCH /store/outlet") { """{"name":"Kopi Sore","settings":{"outletClosed":true}}""" }
        val staff = com.ubykasir.pos.data.StaffDto(id = "st1", name = "Sari", role = "MANAGER", permissions = listOf("manage_cash_counts", "toggle_outlet"))
        val vm = com.ubykasir.pos.ui.reports.ReportsViewModel(staff, api, toasts, invalidations, now) { "2026-12-21" }
        assertTrue(vm.canSave && vm.canToggleOutlet)
        assertFalse(vm.canViewPeriod)
        backgroundScope.launch { vm.closing.state.collect {} }
        advanceUntilIdle()
        assertEquals("date=2026-12-21", requests.last().url.encodedQuery)
        val data = vm.closing.value.data!!

        // Satu baris per item per metode yang terjual; item tanpa penjualan tidak muncul.
        val all = com.ubykasir.pos.ui.reports.closingEntries(data, "ALL")
        assertEquals(listOf("Latte/CASH", "Americano/QRIS"), all.map { "${it.name}/${it.method}" })
        assertEquals(listOf("Bakery", "Coffee"), com.ubykasir.pos.ui.reports.receiptGroups(data.rows).map { it.category })
        assertEquals(listOf("Americano", "Latte"), com.ubykasir.pos.ui.reports.receiptGroups(data.rows)[1].rows.map { it.name })

        // Simpan butuh hitung aktual; tunai diharapkan = modal awal + penjualan tunai.
        vm.save()
        advanceUntilIdle()
        assertTrue(requests.none { it.url.encodedPath.endsWith("/cash-counts") })
        vm.setOpening("100000")
        vm.setCounted("149000")
        assertEquals(-1_000.0, vm.drawer(data).difference)
        vm.save()
        advanceUntilIdle()
        val body = requests.last { it.url.encodedPath.endsWith("/cash-counts") }.json()
        assertEquals("2026-12-21", body["date"]!!.jsonPrimitive.content)
        assertEquals("LACI_KASIR", body["source"]!!.jsonPrimitive.content)
        assertEquals(149_000.0, body["countedAmount"]!!.jsonPrimitive.content.toDouble())
        assertEquals("Closing harian · modal awal Rp100.000 · tunai diharapkan Rp150.000", body["note"]!!.jsonPrimitive.content)
        assertEquals(Toast("Closing harian disimpan ke Pencocokan Kas.", ToastTone.SUCCESS), shown.last())

        vm.setConfirmClose(true)
        vm.setOutletOpen(false)
        advanceUntilIdle()
        assertEquals("false", requests.last().json()["open"]!!.jsonPrimitive.content)
        assertFalse(vm.state.value.confirmClose)
        runCurrent()
        assertEquals(Toast("Outlet ditutup. Pemesanan dihentikan.", ToastTone.SUCCESS), shown.last())

        // Ganti tanggal memuat ulang closing tanggal itu.
        vm.setDate("2026-12-20")
        advanceUntilIdle()
        assertEquals("date=2026-12-20", requests.last { it.url.encodedPath.endsWith("/daily-closing") }.url.encodedQuery)
    }

    // P-012 Detail menu (apps/web/components/staff/menu-detail.tsx): body sama dengan web, refetch sebelum PUT, gating.
    private val steakProduct = """{"id":"p1","name":"Steak Ayam Original","price":30000,"isActive":true,"stockStatus":"AVAILABLE","category":{"id":"c1","name":"Steak"},
        "modifiers":[{"id":"m1","name":"Black Pepper","price":0,"groupId":"g1","sortOrder":0},{"id":"m2","name":"Mushroom","price":0,"groupId":"g1","sortOrder":1},
        {"id":"m4","name":"Basreng","price":5000,"groupId":null,"sortOrder":0}],
        "modifierGroups":[{"id":"g1","name":"Saus steak","minSelect":1,"maxSelect":1,"sortOrder":0}]}"""
    private val steakGroups = """[{"id":"g1","name":"Saus steak","minSelect":1,"maxSelect":1,"sortOrder":0,"isActive":true,
        "modifiers":[{"id":"m1","name":"Black Pepper","price":0,"isActive":true,"sortOrder":0},{"id":"m2","name":"Mushroom","price":0,"isActive":true,"sortOrder":1}]},
        {"id":"g2","name":"Level pedas","minSelect":1,"maxSelect":2,"sortOrder":1,"isActive":true,"modifiers":[{"id":"m6","name":"SP","price":0,"isActive":true,"sortOrder":0}]},
        {"id":"g3","name":"Kosong","minSelect":0,"maxSelect":1,"sortOrder":2,"isActive":true,"modifiers":[]}]"""

    private suspend fun TestScope.menuDetail(now: Now, mod: Boolean = true): com.ubykasir.pos.ui.products.MenuDetailViewModel {
        session.signIn("kopisore", "jwt-1")
        route("GET /entitlements") { """{"status":"ACTIVE","features":{"mod":$mod,"hpp":true,"inv":true}}""" }
        if (routes["GET /products/p1"] == null) route("GET /products/p1") { steakProduct }
        if (routes["GET /modifier-groups"] == null) route("GET /modifier-groups") { steakGroups }
        route("GET /products") { """[$steakProduct,{"id":"p2","name":"Steak Crispy","price":32000,"category":{"id":"c1","name":"Steak"},"modifiers":[{"id":"m1","name":"Black Pepper","price":0,"groupId":"g1"}]}]""" }
        val vm = com.ubykasir.pos.ui.products.MenuDetailViewModel("p1", api, toasts, invalidations, now)
        backgroundScope.launch { vm.product.state.collect {} }
        backgroundScope.launch { vm.groups.state.collect {} }
        backgroundScope.launch { vm.allProducts.state.collect {} }
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        return vm
    }

    private fun lastWrite() = requests.last { it.method != HttpMethod.Get }
    private fun writeText(request: HttpRequestData) = (request.body as? TextContent)?.text

    @Test
    fun menuDetailShowsGroupsExtrasUsersAndRuleText() = runTest {
        val vm = menuDetail(setup())
        assertEquals(listOf("g1"), vm.myGroups().map { it.id })
        assertEquals(listOf("m4"), vm.extras().map { it.id })
        assertEquals(listOf("Steak Crispy"), vm.usersOf(vm.myGroups()[0]).map { it.name })
        // Pilihan m2 belum terpasang di Steak Crispy (pemakai grup yang sama).
        assertEquals(listOf("Steak Crispy"), vm.missingIn(vm.myGroups()[0], "m2").map { it.name })
        assertEquals(emptyList(), vm.missingIn(vm.myGroups()[0], "m1").map { it.name })
        assertEquals("Wajib pilih 1", com.ubykasir.pos.ui.pos.groupCaption(com.ubykasir.pos.data.ModifierGroupDto(minSelect = 1, maxSelect = 1)))

        vm.openNewGroup()
        vm.setGroupDraft(vm.state.value.groupDraft.copy(name = " Level pedas ", rule = com.ubykasir.pos.ui.products.GroupRule.MANY, min = "0", max = "2"))
        assertEquals("Di kasir tertulis: \"Level pedas · Opsional, maks 2\"", vm.cashierText())
        // Pratinjau: grup baru tampil hanya setelah ada pilihan bernama, dengan sorotan "Baru".
        assertNull(vm.preview().second.firstOrNull())
        vm.setRow(0, vm.state.value.groupDraft.rows[0].copy(name = "SP", price = "2.000"))
        val (preview, highlight) = vm.preview()
        assertEquals(listOf("Saus steak", "Level pedas"), com.ubykasir.pos.ui.pos.pickerGroups(preview).map { it.first.name })
        assertEquals(2000.0, com.ubykasir.pos.ui.pos.pickerGroups(preview)[1].second.single().price)
        assertEquals(1, highlight.size)
        assertTrue(vm.dirty())
        assertTrue(requests.none { it.method != HttpMethod.Get }) // pratinjau tidak menyimpan apa pun
    }

    @Test
    fun menuDetailGroupCreateSendsWebBodyOnce() = runTest {
        val now = setup()
        route("POST /products/p1/modifier-groups") { "{}" }
        val vm = menuDetail(now)
        vm.openNewGroup()
        vm.setGroupDraft(vm.state.value.groupDraft.copy(name = "Level pedas", rule = com.ubykasir.pos.ui.products.GroupRule.MANY, min = "1", max = "2"))
        vm.setRow(0, vm.state.value.groupDraft.rows[0].copy(name = "SP"))
        vm.addRow()
        vm.setRow(1, vm.state.value.groupDraft.rows[1].copy(name = "PB", price = "12.500"))
        vm.addRow()
        vm.setRow(2, vm.state.value.groupDraft.rows[2].copy(name = "TB"))
        vm.moveRow(2, -1)
        vm.submitGroup()
        runCurrent()
        val posts = requests.filter { it.method == HttpMethod.Post }
        assertEquals(1, posts.size)
        assertEquals("/api/v1/products/p1/modifier-groups", posts[0].url.encodedPath)
        assertEquals("""{"name":"Level pedas","minSelect":1,"maxSelect":2,"options":[{"name":"SP","price":0},{"name":"TB","price":0},{"name":"PB","price":12500}]}""", writeText(posts[0]))
        assertEquals(com.ubykasir.pos.ui.products.Panel.None, vm.state.value.panel)
        assertEquals(Toast("Grup pilihan disimpan.", ToastTone.SUCCESS), shown.last())

        // Wajib pilih satu = min 1 maks 1 walau isian angka berisi lain.
        vm.openNewGroup()
        vm.setGroupDraft(vm.state.value.groupDraft.copy(name = "Saus", min = "5", max = "9"))
        vm.setRow(0, vm.state.value.groupDraft.rows[0].copy(name = "BBQ"))
        vm.submitGroup()
        runCurrent()
        assertEquals("""{"name":"Saus","minSelect":1,"maxSelect":1,"options":[{"name":"BBQ","price":0}]}""", writeText(lastWrite()))
    }

    @Test
    fun menuDetailGroupValidationMatchesSharedSchema() = runTest {
        val many = com.ubykasir.pos.ui.products.GroupRule.MANY
        fun draft(name: String = "Level", min: String = "0", max: String = "1", vararg rows: Pair<String, String> = arrayOf("SP" to "0")) =
            com.ubykasir.pos.ui.products.GroupDraft(name, many, min, max, rows.mapIndexed { i, (n, p) -> com.ubykasir.pos.ui.products.DraftRow(i, n, p) })
        fun check(draft: com.ubykasir.pos.ui.products.GroupDraft) = com.ubykasir.pos.ui.products.validateGroup(draft, withRows = true)

        assertEquals("Nama grup wajib diisi", check(draft(name = "  ")).errors.name)
        assertEquals("Minimal tidak boleh lebih besar dari maksimal", check(draft(min = "2", max = "1", rows = arrayOf("A" to "0", "B" to "0"))).errors.min)
        assertEquals("Paling banyak harus angka bulat 1 sampai 20.", check(draft(max = "0")).errors.max)
        assertEquals("Paling banyak harus angka bulat 1 sampai 20.", check(draft(max = "21")).errors.max)
        assertEquals("Paling sedikit harus angka bulat, 0 atau lebih.", check(draft(min = "-1")).errors.min)
        assertEquals("Minimal pilih 3, tetapi pilihan hanya 2", check(draft(min = "3", max = "3", rows = arrayOf("A" to "0", "B" to "0"))).errors.min)
        assertEquals("Isi minimal 1 pilihan", check(draft(rows = emptyArray())).errors.rows)
        assertEquals("Nama pilihan wajib diisi", check(draft(rows = arrayOf(" " to "0"))).errors.row[0]?.name)
        assertEquals("Nama tambahan sudah dipakai.", check(draft(rows = arrayOf("Sp" to "0", " sp" to "0"))).errors.row[1]?.name)
        val money = "Harga harus Rupiah bulat tanpa koma, desimal, atau minus. Contoh: 12.500"
        listOf("12.5", "-1", "12,5").forEach { assertEquals(money, check(draft(rows = arrayOf("A" to it))).errors.row[0]?.price, it) }
        assertEquals("Harga wajib diisi. Isi 0 bila gratis.", check(draft(rows = arrayOf("A" to ""))).errors.row[0]?.price)
        listOf("12.5", "-1", "12,5", "", " ").forEach { assertNull(check(draft(rows = arrayOf("A" to it))).body, it) }
        assertEquals("""{"name":"Level","minSelect":0,"maxSelect":1,"options":[{"name":"A","price":12500}]}""", check(draft(rows = arrayOf("A" to "12.500"))).body.toString())
        // Ubah aturan: tanpa daftar pilihan, body name/minSelect/maxSelect.
        assertEquals("""{"name":"Level","minSelect":0,"maxSelect":3}""", com.ubykasir.pos.ui.products.validateGroup(draft(max = "3", rows = emptyArray()), withRows = false).body.toString())

        // Isian salah: tidak ada panggilan, isian tetap.
        val vm = menuDetail(setup())
        vm.openNewGroup()
        vm.setGroupDraft(vm.state.value.groupDraft.copy(name = "Level"))
        vm.setRow(0, vm.state.value.groupDraft.rows[0].copy(name = "SP", price = "12,5"))
        vm.submitGroup()
        runCurrent()
        assertTrue(requests.none { it.method != HttpMethod.Get })
        assertEquals("12,5", vm.state.value.groupDraft.rows[0].price)
        assertEquals(money, vm.state.value.groupErrors.row[0]?.price)
    }

    @Test
    fun menuDetailServerErrorKeepsFormInput() = runTest {
        val now = setup()
        routes["POST /products/p1/modifier-groups"] = { HttpStatusCode.Conflict to """{"success":false,"error":{"code":"CONFLICT","message":"Nama grup sudah dipakai"}}""" }
        routes["POST /products/p1/modifier-options"] = { HttpStatusCode.Conflict to """{"success":false,"error":{"code":"CONFLICT","message":"Nama tambahan sudah dipakai."}}""" }
        val vm = menuDetail(now)
        vm.openNewGroup()
        vm.setGroupDraft(vm.state.value.groupDraft.copy(name = "Saus steak"))
        vm.setRow(0, vm.state.value.groupDraft.rows[0].copy(name = "BBQ"))
        vm.submitGroup()
        runCurrent()
        assertEquals("Nama grup sudah dipakai", vm.state.value.groupErrors.name)
        assertEquals("Saus steak", vm.state.value.groupDraft.name)
        assertEquals("BBQ", vm.state.value.groupDraft.rows[0].name)
        assertIs<com.ubykasir.pos.ui.products.Panel.Group>(vm.state.value.panel)
        assertFalse(vm.state.value.saving)

        vm.close()
        vm.openOption("g1")
        vm.setOptionDraft(com.ubykasir.pos.ui.products.OptionDraft("Mushroom", "0"))
        vm.submitOption("g1")
        runCurrent()
        assertEquals("Nama tambahan sudah dipakai.", vm.state.value.optionErrors.server)
        assertEquals("Mushroom", vm.state.value.optionDraft.name)
    }

    @Test
    fun menuDetailOptionAndAttachBodiesMatchWeb() = runTest {
        val now = setup()
        route("POST /products/p1/modifier-options") { "{}" }
        route("POST /products/p1/modifier-groups/g2") { "{}" }
        route("POST /products/p1/modifiers") { "{}" }
        route("PATCH /modifiers/m4") { "{}" }
        route("DELETE /modifiers/m4") { "{}" }
        route("GET /modifiers") { """[{"id":"m4","name":"Basreng","price":5000,"groupId":null},{"id":"m9","name":"Kripik","price":8000,"groupId":null},{"id":"m6","name":"SP","groupId":"g2"},{"id":"m8","name":"Lama","isActive":false}]""" }
        val vm = menuDetail(now)

        vm.openOption("g1")
        assertEquals("0", vm.state.value.optionDraft.price) // harga bawaan 0
        vm.setOptionDraft(com.ubykasir.pos.ui.products.OptionDraft(" Nasi TO ", "5.000"))
        vm.submitOption("g1")
        runCurrent()
        assertEquals("""{"name":"Nasi TO","price":5000,"groupId":"g1"}""", writeText(lastWrite()))
        assertEquals("/api/v1/products/p1/modifier-options", lastWrite().url.encodedPath)

        vm.openOption(null)
        vm.setOptionDraft(com.ubykasir.pos.ui.products.OptionDraft("Kentang", "-1"))
        vm.submitOption(null)
        runCurrent()
        assertEquals("Harga harus Rupiah bulat tanpa koma, desimal, atau minus. Contoh: 12.500", vm.state.value.optionErrors.price)
        vm.setOptionDraft(com.ubykasir.pos.ui.products.OptionDraft("", "6000"))
        vm.submitOption(null)
        assertEquals("Nama pilihan wajib diisi", vm.state.value.optionErrors.name)
        vm.setOptionDraft(com.ubykasir.pos.ui.products.OptionDraft("Kentang", "6000"))
        vm.submitOption(null)
        runCurrent()
        assertEquals("""{"name":"Kentang","price":6000}""", writeText(lastWrite()))

        // Ubah pilihan: PATCH nama dan harga saja; Nonaktifkan = DELETE.
        val basreng = vm.extras().single { it.id == "m4" }
        vm.openOption(null, basreng)
        assertEquals("5000", vm.state.value.optionDraft.price)
        vm.submitOption(null, "m4")
        runCurrent()
        assertEquals("""{"name":"Basreng","price":5000}""", writeText(lastWrite()))
        assertEquals(HttpMethod.Patch, lastWrite().method)
        vm.toggleOptionActive(basreng)
        runCurrent()
        assertEquals(HttpMethod.Delete, lastWrite().method)

        vm.openNewGroup()
        vm.setTab("existing")
        vm.setExistingId("g2")
        vm.attachExistingGroup()
        runCurrent()
        assertEquals("/api/v1/products/p1/modifier-groups/g2", lastWrite().url.encodedPath)
        assertNull(writeText(lastWrite())) // POST tanpa body, sama dengan web

        vm.openExtras()
        backgroundScope.launch { vm.modifiers.state.collect {} }
        runCurrent()
        // Kandidat: tanpa grup, aktif, belum terpasang di menu ini.
        assertEquals(listOf("m9"), vm.extraCandidates().map { it.id })
        vm.toggleExtra("m9", true)
        vm.attachExtras()
        runCurrent()
        assertEquals("/api/v1/products/p1/modifiers", lastWrite().url.encodedPath)
        assertEquals(HttpMethod.Post, lastWrite().method)
        assertEquals("""{"modifierIds":["m9"]}""", writeText(lastWrite()))
    }

    @Test
    fun menuDetailDetachAndReorderRefetchBeforePut() = runTest {
        val now = setup()
        var productReads = 0
        // Pembacaan kedua: staf lain baru memasang m7; detach tidak boleh menghapusnya.
        routes["GET /products/p1"] = {
            productReads++
            HttpStatusCode.OK to """{"success":true,"data":${if (productReads > 1) steakProduct.replace("{\"id\":\"m4\"", "{\"id\":\"m7\",\"name\":\"Baru\"},{\"id\":\"m4\"") else steakProduct}}"""
        }
        var groupReads = 0
        routes["GET /modifier-groups"] = {
            groupReads++
            val latest = if (groupReads > 1) steakGroups.replace("{\"id\":\"m2\"", "{\"id\":\"m3\",\"name\":\"BBQ\",\"price\":0,\"isActive\":true,\"sortOrder\":2},{\"id\":\"m2\"") else steakGroups
            HttpStatusCode.OK to """{"success":true,"data":$latest}"""
        }
        route("PUT /products/p1/modifiers") { "{}" }
        route("PUT /modifier-groups/g1/modifiers") { "{}" }
        val vm = menuDetail(now)
        val readsBefore = productReads

        vm.detachGroup(vm.myGroups()[0])
        runCurrent()
        val put = requests.indexOfLast { it.method == HttpMethod.Put }
        assertEquals(HttpMethod.Get, requests[put - 1].method)
        assertEquals("/api/v1/products/p1", requests[put - 1].url.encodedPath)
        assertTrue(productReads > readsBefore)
        assertEquals("""{"modifierIds":["m7","m4"]}""", writeText(requests[put]))
        assertEquals(Toast("Saus steak dilepas dari menu ini.", ToastTone.SUCCESS), shown.last())

        // Turunkan Black Pepper: anggota terbaru (m3 dari staf lain) ikut, hanya dua yang ditukar.
        vm.moveOption(vm.groups.value.data!!.first { it.id == "g1" }, "m1", "m2")
        runCurrent()
        val reorder = requests.last { it.method == HttpMethod.Put }
        assertEquals("/api/v1/modifier-groups/g1/modifiers", reorder.url.encodedPath)
        assertEquals("/api/v1/modifier-groups", requests[requests.indexOf(reorder) - 1].url.encodedPath)
        assertEquals("""{"modifierIds":["m2","m3","m1"]}""", writeText(reorder))
    }

    @Test
    fun menuDetailGroupMenuActionsAndGroupOrder() = runTest {
        val now = setup()
        route("PATCH /modifier-groups/g1") { "{}" }
        route("PATCH /modifier-groups/g2") { "{}" }
        route("DELETE /modifier-groups/g3") { "{}" }
        val vm = menuDetail(now)
        val saus = vm.myGroups()[0]
        vm.toggleGroupActive(saus)
        runCurrent()
        assertEquals("""{"isActive":false}""", writeText(lastWrite()))
        assertEquals(Toast("Grup dinonaktifkan.", ToastTone.SUCCESS), shown.last())
        // Hapus grup hanya untuk grup kosong.
        assertFalse(vm.canDeleteGroup(saus))
        val empty = vm.groups.value.data!!.first { it.id == "g3" }
        assertTrue(vm.canDeleteGroup(empty))
        vm.deleteGroup(empty)
        runCurrent()
        assertEquals(HttpMethod.Delete, lastWrite().method)
        assertEquals("/api/v1/modifier-groups/g3", lastWrite().url.encodedPath)
        // Ubah aturan: PATCH name/minSelect/maxSelect.
        vm.openRule(saus)
        vm.setGroupDraft(vm.state.value.groupDraft.copy(rule = com.ubykasir.pos.ui.products.GroupRule.MANY, min = "0", max = "2"))
        vm.submitRule(saus)
        runCurrent()
        assertEquals("""{"name":"Saus steak","minSelect":0,"maxSelect":2}""", writeText(lastWrite()))
    }

    @Test
    fun menuDetailGatingNotFoundAndLeaveGuard() = runTest {
        val now = setup()
        routes["GET /products/p1"] = { HttpStatusCode.NotFound to """{"success":false,"error":{"code":"NOT_FOUND","message":"Produk tidak ditemukan"}}""" }
        val vm = menuDetail(now, mod = false)
        assertFalse(vm.modEnabled())
        assertTrue(vm.product.value.data!!.product == null) // "Menu tidak ditemukan"
        val owner = StaffDto(id = "s1", role = "OWNER", permissions = listOf("manage_products"))
        val cashier = StaffDto(id = "s2", role = "CASHIER", permissions = listOf("create_order"))
        assertTrue(vm.allowed(owner))
        assertFalse(vm.allowed(cashier))

        // Penjaga keluar: formulir terbuka meminta konfirmasi; tanpa formulir langsung jalan.
        var left = 0
        vm.requestLeave { left++ }
        assertEquals(1, left)
        vm.openOption(null)
        vm.requestLeave { left++ }
        assertEquals(1, left)
        assertTrue(vm.state.value.leaveAsk)
        vm.cancelLeave()
        assertIs<com.ubykasir.pos.ui.products.Panel.Option>(vm.state.value.panel)
        vm.requestLeave { left++ }
        vm.confirmLeave()
        assertEquals(2, left)
        assertEquals(com.ubykasir.pos.ui.products.Panel.None, vm.state.value.panel)
    }

    @Test
    fun productCellOpensDetailOnlyForExpertManager() = runTest {
        val now = setup()
        session.signIn("kopisore", "jwt-1")
        var mod = true
        route("GET /entitlements") { """{"features":{"mod":$mod,"hpp":true,"inv":true}}""" }
        route("GET /products") { "[]" }
        val owner = StaffDto(id = "s1", role = "OWNER", permissions = listOf("manage_products"))
        val cashier = StaffDto(id = "s2", role = "CASHIER", permissions = listOf("create_order"))
        val vm = ProductsViewModel(api, toasts, invalidations, now)
        backgroundScope.launch { vm.entitlements.state.collect {} }
        runCurrent()
        assertTrue(vm.canOpenDetail(owner))
        assertFalse(vm.canOpenDetail(cashier))
        vm.openDetail(owner, "p1")
        assertEquals("p1", vm.state.value.detailId)
        vm.closeDetail()
        vm.openDetail(cashier, "p1")
        assertNull(vm.state.value.detailId)

        mod = false
        vm.entitlements.refresh()
        runCurrent()
        assertFalse(vm.canOpenDetail(owner))
        vm.openDetail(owner, "p1")
        assertNull(vm.state.value.detailId)
    }

    @Test
    fun menuDetailSaveKeepsPanelOpenedDuringSave() = runTest {
        val now = setup()
        route("POST /products/p1/modifier-options") { "{}" }
        val vm = menuDetail(now)
        vm.openOption("g1")
        vm.setOptionDraft(com.ubykasir.pos.ui.products.OptionDraft("Nasi TO", "5000"))
        vm.submitOption("g1")
        // Selama simpan berjalan pengguna membuka formulir grup baru; selesai simpan tidak boleh menutupnya.
        vm.openNewGroup()
        vm.confirmLeave()
        vm.openNewGroup()
        assertEquals(com.ubykasir.pos.ui.products.Panel.Group("new"), vm.state.value.panel)
        runCurrent()
        assertEquals(Toast("Pilihan ditambahkan.", ToastTone.SUCCESS), shown.last())
        assertEquals(com.ubykasir.pos.ui.products.Panel.Group("new"), vm.state.value.panel)
    }

    @Test
    fun menuDetailDetachUsesLatestMembersAndStopsWhenGroupGone() = runTest {
        val now = setup()
        var groupReads = 0
        // Staf lain menambah m3 ke Saus steak dan memasangnya di menu ini.
        routes["GET /modifier-groups"] = {
            groupReads++
            val latest = if (groupReads > 1) steakGroups.replace("{\"id\":\"m2\"", "{\"id\":\"m3\",\"name\":\"BBQ\",\"price\":0,\"isActive\":true,\"sortOrder\":2},{\"id\":\"m2\"") else steakGroups
            HttpStatusCode.OK to """{"success":true,"data":$latest}"""
        }
        var productReads = 0
        routes["GET /products/p1"] = {
            productReads++
            HttpStatusCode.OK to """{"success":true,"data":${if (productReads > 1) steakProduct.replace("{\"id\":\"m4\"", "{\"id\":\"m3\",\"name\":\"BBQ\",\"groupId\":\"g1\"},{\"id\":\"m4\"") else steakProduct}}"""
        }
        route("PUT /products/p1/modifiers") { "{}" }
        val vm = menuDetail(now)
        vm.detachGroup(vm.myGroups()[0])
        runCurrent()
        assertEquals("""{"modifierIds":["m4"]}""", writeText(requests.last { it.method == HttpMethod.Put }))

        // Grup sudah dihapus di tempat lain: berhenti dengan pesan, tanpa PUT.
        val saus = vm.groups.value.data!!.first { it.id == "g1" }
        routes["GET /modifier-groups"] = { HttpStatusCode.OK to """{"success":true,"data":[]}""" }
        val puts = requests.count { it.method == HttpMethod.Put }
        vm.moveOption(saus, "m1", "m2")
        runCurrent()
        assertEquals(Toast("Grup sudah tidak ada. Muat ulang.", ToastTone.ERROR), shown.last())
        vm.detachGroup(saus)
        runCurrent()
        assertEquals(Toast("Grup sudah tidak ada. Muat ulang.", ToastTone.ERROR), shown.last())
        assertEquals(puts, requests.count { it.method == HttpMethod.Put })
    }

    @Test
    fun menuDetailLegacyDecimalPriceShowsClearMessage() = runTest {
        val now = setup()
        routes["GET /products/p1"] = { HttpStatusCode.OK to """{"success":true,"data":${steakProduct.replace("\"price\":5000", "\"price\":1500.5")}}""" }
        val vm = menuDetail(now)
        val basreng = vm.extras().single()
        vm.openOption(null, basreng)
        assertEquals("1500.5", vm.state.value.optionDraft.price)
        vm.submitOption(null, basreng.id)
        assertEquals("Harga lama berdesimal; bulatkan ke Rupiah, contoh 1.500", vm.state.value.optionErrors.price)
        // Isian lain yang salah tetap memakai pesan umum.
        vm.setOptionDraft(vm.state.value.optionDraft.copy(price = "12,5"))
        vm.submitOption(null, basreng.id)
        assertEquals("Harga harus Rupiah bulat tanpa koma, desimal, atau minus. Contoh: 12.500", vm.state.value.optionErrors.price)
        runCurrent()
        assertTrue(requests.none { it.method != HttpMethod.Get })
    }
}
