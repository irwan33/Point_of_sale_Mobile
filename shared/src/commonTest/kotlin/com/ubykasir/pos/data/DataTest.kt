package com.ubykasir.pos.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataTest {
    private class MemorySecureStore : SecureStore {
        val values = mutableMapOf<String, String>()
        override fun get(key: String) = values[key]
        override fun put(key: String, value: String?) {
            if (value == null) values.remove(key) else values[key] = value
        }
    }

    private val secure = MemorySecureStore()
    private val prefsPath = (FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "ubykasir-test-${Random.nextLong()}.preferences_pb").toString()
    private val prefs = createPreferences(prefsPath)
    private val session = Session(secure, prefs)
    private val requests = mutableListOf<HttpRequestData>()

    private fun engine(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        MockEngine { request -> requests += request; handler(request) }

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK, vararg headers: Pair<String, String>) =
        respond(body, status, headersOf(*(headers.map { it.first to listOf(it.second) } + (HttpHeaders.ContentType to listOf("application/json"))).toTypedArray()))

    private fun HttpRequestData.jsonBody(): JsonObject = Json.parseToJsonElement((body as TextContent).text).jsonObject

    @Test
    fun successEnvelopeIsDecodedWithBearerOnTenantHost() = runTest {
        session.signIn("kopisore", "jwt-1")
        val api = PosApi(ApiClient(engine { json("""{"success":true,"data":{"id":"s1","name":"Kopi Sore","unknown":1,"settings":{"taxRate":11.5}}}""") }, session))

        val store = api.store()

        assertEquals("Kopi Sore", store.name)
        assertEquals(11.5, store.settings.taxRate)
        assertEquals("https://kopisore.ubykasir.com/api/v1/store", requests.single().url.toString())
        assertEquals("Bearer jwt-1", requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun errorsMatchWebApiError() = runTest {
        session.signIn("kopisore", "jwt-1")
        var reply: suspend MockRequestHandleScope.() -> HttpResponseData = {
            json("""{"success":false,"error":{"code":"CONFLICT","message":"Meja ini masih punya open order #POS-1","details":{"orderNo":"POS-1"}}}""", HttpStatusCode.Conflict)
        }
        val api = PosApi(ApiClient(engine { reply() }, session))

        val conflict = assertFailsWith<ApiException> { api.order("POS-1") }
        assertEquals("CONFLICT", conflict.code)
        assertEquals(409, conflict.status)
        assertEquals("Meja ini masih punya open order #POS-1", conflict.message)
        assertEquals("POS-1", conflict.details!!.jsonObject["orderNo"]!!.jsonPrimitive.content)

        reply = { respond("<html>Bad gateway</html>", HttpStatusCode.BadGateway) }
        val gateway = assertFailsWith<ApiException> { api.order("POS-1") }
        assertEquals("REQUEST_FAILED", gateway.code)
        assertEquals("Permintaan gagal (502).", gateway.message)

        // HTTP 200 tetapi success=false tetap dianggap gagal, sama dengan web.
        reply = { json("""{"success":false}""") }
        assertEquals("Permintaan gagal (200).", assertFailsWith<ApiException> { api.order("POS-1") }.message)

        reply = { throw IllegalStateException("offline") }
        val network = assertFailsWith<ApiException> { api.order("POS-1") }
        assertEquals("NETWORK_ERROR", network.code)
        assertEquals("Tidak dapat terhubung ke server. Pastikan API sedang berjalan.", network.message)
        assertEquals(0, network.status)
    }

    @Test
    fun requestBodiesAndQueriesMatchWeb() = runTest {
        session.signIn("kopisore", "jwt-1")
        val api = PosApi(
            ApiClient(
                engine { request ->
                    if (request.method.value == "GET" && request.url.encodedPath == "/api/v1/orders") {
                        json("""{"success":true,"data":[{"orderNo":"POS-9"}],"meta":{"page":1,"limit":100,"total":9,"totalPages":1}}""")
                    } else {
                        json("""{"success":true,"data":{"order":{"orderNo":"POS-9"},"duplicate":false,"orderNo":"POS-9"}}""")
                    }
                },
                session,
            ),
        )

        api.createOrder(
            CreateOrderBody(
                idempotencyKey = "pos_1", type = "TAKEAWAY", note = "", discountPercent = 0.0, paymentMethod = "CASH",
                lines = listOf(OrderLineBody("p1", 2, listOf("m1"), "")),
            ),
        )
        val create = requests.last().jsonBody()
        // tableId/onlinePlatform/complimentReason undefined di web tidak ikut terkirim; shippingAmount selalu dikirim (web: `shippingAmount ?? 0`).
        assertEquals(
            setOf("idempotencyKey", "channel", "type", "note", "discountPercent", "shippingAmount", "paymentMethod", "lines"),
            create.keys,
        )
        assertEquals("POS", create["channel"]!!.jsonPrimitive.content)

        api.cancel("POS-9", reason = "")
        assertEquals("""{"reason":"Dibatalkan staf","returnStock":false}""", (requests.last().body as TextContent).text)

        api.updateStatus("POS-9", "READY")
        assertEquals("""{"status":"READY","note":""}""", (requests.last().body as TextContent).text)
        assertEquals("PATCH", requests.last().method.value)

        val result = api.orders(status = "READY", channel = "")
        assertEquals("/api/v1/orders?page=1&limit=100&status=READY", requests.last().url.encodedPathAndQuery)
        assertEquals(9, result.meta!!.total)

        api.confirm("POS-9")
        assertEquals("POST", requests.last().method.value)
        assertEquals("/api/v1/orders/POS-9/confirm", requests.last().url.encodedPath)
    }

    @Test
    fun catalogListsReadEveryPageNotOnlyTheFirst100() = runTest {
        session.signIn("kopisore", "jwt-1")
        val api = PosApi(ApiClient(engine { request ->
            val page = request.url.parameters["page"]?.toInt() ?: 1
            val items = (if (page == 1) 1..100 else 101..130).joinToString(",") { """{"id":"c$it","name":"Kat $it"}""" }
            json("""{"success":true,"data":[$items],"meta":{"page":$page,"limit":100,"total":130,"totalPages":2}}""")
        }, session))

        val categories = api.categories()

        assertEquals(130, categories.size)
        assertEquals("c130", categories.last().id)
        assertEquals(listOf("/api/v1/categories?page=1&limit=100", "/api/v1/categories?page=2&limit=100"), requests.map { it.url.encodedPathAndQuery })
    }

    @Test
    fun productListsKeepTheirFilterWhilePaging() = runTest {
        session.signIn("kopisore", "jwt-1")
        val api = PosApi(ApiClient(engine { json("""{"success":true,"data":[],"meta":{"page":1,"limit":100,"total":0,"totalPages":1}}""") }, session))

        api.products()
        api.manageProducts()

        assertEquals(
            listOf("/api/v1/products?includeInactive=false&page=1&limit=100", "/api/v1/products?includeInactive=true&page=1&limit=100"),
            requests.map { it.url.encodedPathAndQuery },
        )
    }

    @Test
    fun publicEndpointsSendNoToken() = runTest {
        session.signIn("lama", "jwt-1")
        val api = PosApi(ApiClient(engine { json("""{"success":true,"data":[{"id":"s1","name":"Rina","role":"CASHIER","roleLabel":"Kasir"}]}""") }, session))

        val staff = api.publicStaff("kopisore")

        assertEquals("Rina", staff.single().name)
        assertEquals("https://kopisore.ubykasir.com/api/v1/public/staff", requests.single().url.toString())
        assertNull(requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun sessionPersistsTokenSecurelyAndSignOutKeepsStore() = runTest {
        session.signIn("kopisore", "jwt-1")
        assertEquals("jwt-1", secure.values["pos.token"])

        // Satu DataStore per file (aturan DataStore); Session baru membaca ulang seperti saat aplikasi dibuka lagi.
        val reloaded = Session(secure, prefs)
        reloaded.load()
        assertEquals("kopisore", reloaded.tenantSlug.value)
        assertEquals("jwt-1", reloaded.token.value)

        reloaded.signOut()
        assertNull(reloaded.token.value)
        assertFalse("pos.token" in secure.values)
        assertEquals("kopisore", reloaded.tenantSlug.value)
    }

    @Test
    fun accountLoginFlowEndsWithTenantSessionToken() = runTest {
        val auth = AccountAuth(
            engine { request ->
                when (request.url.encodedPath) {
                    "/api/v1/auth/login" -> json("""{"success":true,"data":{"sent":true}}""", HttpStatusCode.OK, HttpHeaders.SetCookie to "auth_challenge=c1; Path=/; HttpOnly")
                    "/api/v1/auth/login/verify" -> json("""{"success":true,"data":{"redirectUrl":"https://ubykasir.com/pilih-tenant"}}""", HttpStatusCode.OK, HttpHeaders.SetCookie to "tenant_picker=p1; Path=/; HttpOnly")
                    "/api/v1/auth/tenants" -> json("""{"success":true,"data":{"email":"o@x.id","tenants":[{"slug":"kopisore","name":"Kopi Sore","logoUrl":null,"outlets":1,"roles":[{"staffId":"st1","role":"OWNER"}]}]}}""")
                    "/api/v1/auth/select-tenant" -> json("""{"success":true,"data":{"redirectUrl":"https://kopisore.ubykasir.com/api/v1/auth/handoff?code=h1"}}""")
                    "/api/v1/auth/handoff" -> respond("", HttpStatusCode.Found, headersOf(HttpHeaders.SetCookie, listOf("tenant_session=jwt-owner; Path=/; HttpOnly", "tenant_refresh=r1; Path=/; HttpOnly")))
                    else -> error("tak terduga ${request.url}")
                }
            },
            session,
        )

        val login = auth.login("  Owner@X.id ", "rahasia")
        assertEquals(AccountLoginResult.CodeSent("owner@x.id"), login)
        assertEquals("""{"email":"owner@x.id","password":"rahasia"}""", (requests.last().body as TextContent).text)

        auth.verify("owner@x.id", "123456")
        assertTrue(requests.last().headers[HttpHeaders.Cookie].orEmpty().contains("auth_challenge=c1"))

        val tenants = auth.tenants()
        assertEquals("st1", tenants.tenants.single().roles.single().staffId)
        assertTrue(requests.last().headers[HttpHeaders.Cookie].orEmpty().contains("tenant_picker=p1"))

        auth.selectTenant("kopisore", "st1", "1234")
        assertEquals("""{"tenant":"kopisore","staffId":"st1","pin":"1234"}""", (requests[requests.size - 2].body as TextContent).text)
        assertEquals("https://kopisore.ubykasir.com/api/v1/auth/handoff?code=h1", requests.last().url.toString())
        assertEquals("jwt-owner", session.token.value)
        assertEquals("kopisore", session.tenantSlug.value)
    }

    @Test
    fun handoffToOtherHostIsRefused() = runTest {
        val auth = AccountAuth(
            engine { request ->
                when (request.url.host) {
                    "ubykasir.com" -> json("""{"success":true,"data":{"redirectUrl":"https://evil.example/api/v1/auth/handoff?code=h1"}}""")
                    else -> error("tidak boleh menghubungi ${request.url.host}")
                }
            },
            session,
        )

        val error = assertFailsWith<ApiException> { auth.selectTenant("kopisore", "st1", "1234") }

        assertEquals("INVALID_REDIRECT", error.code)
        assertTrue(requests.none { it.url.host == "evil.example" })
        assertNull(session.token.value)
    }

    @Test
    fun usernameLoginAndRateLimitMessages() = runTest {
        val auth = AccountAuth(
            engine { request ->
                when (request.url.encodedPath) {
                    "/api/v1/auth/password/login" -> json("""{"success":true,"data":{"redirectUrl":"https://ubykasir.com/pilih-tenant"}}""")
                    else -> json("""{"success":false}""", HttpStatusCode.TooManyRequests)
                }
            },
            session,
        )

        assertIs<AccountLoginResult.PickerReady>(auth.login(" pemilik ", "rahasia"))
        assertEquals("""{"identifier":"pemilik","password":"rahasia"}""", (requests.last().body as TextContent).text)

        val limited = assertFailsWith<ApiException> { auth.verify("o@x.id", "000000") }
        assertEquals("Terlalu banyak percobaan. Tunggu sebentar, lalu coba lagi.", limited.message)
    }

    @Test
    fun buildQuerySkipsEmptyValuesLikeUrlSearchParams() {
        assertEquals("", buildQuery("a" to null, "b" to ""))
        assertEquals("?q=kopi+susu&x=%26%3D%C3%A9&n=5", buildQuery("q" to "kopi susu", "x" to "&=é", "n" to 5))
    }
}

class AppModuleTest {
    @kotlin.test.Test
    fun moduleResolvesEveryViewModel() {
        val secure = object : SecureStore {
            override fun get(key: String): String? = null
            override fun put(key: String, value: String?) {}
        }
        val printers = object : com.ubykasir.pos.print.Printers {
            override val pairHint = ""
            override suspend fun list() = emptyList<com.ubykasir.pos.print.PrinterDevice>()
            override suspend fun send(id: String, bytes: ByteArray) {}
        }
        val path = (okio.FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "di-${kotlin.random.Random.nextLong()}.preferences_pb").toString()
        val koin = org.koin.core.context.startKoin {
            modules(com.ubykasir.pos.di.appModule(com.ubykasir.pos.di.PlatformDeps(io.ktor.client.engine.mock.MockEngine { error("tanpa jaringan") }, secure, path, printers)))
        }.koin
        try {
            koin.verifyResolvable()
        } finally {
            org.koin.core.context.stopKoin()
        }
    }

    private fun org.koin.core.Koin.verifyResolvable() {
        val staff = StaffDto(id = "s", role = "OWNER")
        get<com.ubykasir.pos.ui.login.AccountLoginViewModel> { org.koin.core.parameter.parametersOf(true) }
        get<com.ubykasir.pos.ui.login.PinLoginViewModel> { org.koin.core.parameter.parametersOf("kopisore") }
        get<com.ubykasir.pos.ui.shell.ShellViewModel> { org.koin.core.parameter.parametersOf(staff) }
        get<com.ubykasir.pos.ui.home.HomeViewModel> { org.koin.core.parameter.parametersOf(staff) }
        get<com.ubykasir.pos.ui.orders.OrdersViewModel>()
        get<com.ubykasir.pos.ui.orders.OrderDetailViewModel> { org.koin.core.parameter.parametersOf("POS-1") }
        get<com.ubykasir.pos.ui.kds.KdsViewModel>()
        get<com.ubykasir.pos.ui.reports.ReportsViewModel> { org.koin.core.parameter.parametersOf(staff) }
        get<com.ubykasir.pos.print.PrintService>()
    }
}
