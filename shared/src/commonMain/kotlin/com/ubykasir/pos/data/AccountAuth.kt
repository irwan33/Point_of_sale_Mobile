package com.ubykasir.pos.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.parseServerSetCookieHeader
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface AccountLoginResult {
    /** Kode verifikasi dikirim ke email (account-login.tsx: setSentTo). */
    data class CodeSent(val email: String) : AccountLoginResult

    /** Server langsung memberi redirectUrl: lanjut ke pemilih usaha. */
    data object PickerReady : AccountLoginResult
}

/**
 * Login akun pemilik/manajer lewat domain pusat, tanpa mengubah server: alurnya sama dengan web (cookie challenge,
 * cookie pemilih usaha, lalu handoff ke subdomain tenant). Handoff menjawab 302 dengan cookie `tenant_session`
 * berisi JWT staf yang sama dengan login PIN, jadi token itu yang disimpan.
 */
class AccountAuth(engine: HttpClientEngine, private val session: Session) {
    private val http = HttpClient(engine) {
        expectSuccess = false
        followRedirects = false
        install(HttpCookies) { storage = AcceptAllCookiesStorage() }
    }

    suspend fun login(identifier: String, password: String): AccountLoginResult {
        val email = identifier.trim().lowercase()
        val response = if (email.contains('@')) {
            postCentral("/auth/login", LoginBody(email, password))
        } else {
            postCentral("/auth/password/login", PasswordLoginBody(identifier.trim(), password))
        }
        val body = response.envelope("Masuk gagal. Coba lagi.")
        return if (body.redirectUrl() != null) AccountLoginResult.PickerReady else AccountLoginResult.CodeSent(email)
    }

    /** Langkah 2: kode LOGIN 6 digit. Berhasil bila server memberi redirectUrl ke pemilih usaha. */
    suspend fun verify(email: String, code: String) {
        val body = postCentral("/auth/login/verify", VerifyBody(email, code)).envelope("Kode salah, kedaluwarsa, atau sudah dipakai.")
        if (body.redirectUrl() == null) throw ApiException("REQUEST_FAILED", "Kode salah, kedaluwarsa, atau sudah dipakai.", 200)
    }

    suspend fun resendCode(email: String, purpose: String = "LOGIN") {
        postCentral("/auth/code/resend", ResendBody(email, purpose)).envelope("Gagal mengirim ulang kode.")
    }

    suspend fun tenants(): TenantsResponse {
        val response = call { http.get(ApiConfig.CENTRAL_BASE_URL + "/auth/tenants") { header(HttpHeaders.Accept, "application/json") } }
        val data = response.envelope("Sesi pemilih usaha kedaluwarsa.")["data"] ?: JsonObject(emptyMap())
        return ApiJson.decodeFromJsonElement(TenantsResponse.serializer(), data)
    }

    /** Langkah terakhir: usaha + peran + PIN, lalu tukar kode handoff menjadi token sesi tenant. */
    suspend fun selectTenant(slug: String, staffId: String, pin: String) {
        val body = postCentral("/auth/select-tenant", SelectTenantBody(slug, staffId, pin)).envelope("Masuk gagal. Coba lagi.")
        val redirectUrl = body.redirectUrl() ?: throw ApiException("REQUEST_FAILED", "Masuk gagal. Coba lagi.", 200)
        val token = exchangeHandoff(slug, redirectUrl)
        session.signIn(slug, token)
    }

    /** "Ganti usaha": URL dari /auth/switch dibuka di domain pusat agar cookie pemilih usaha terpasang. */
    suspend fun resume(redirectUrl: String) {
        val url = Url(redirectUrl)
        if (url.protocol.name != "https" || url.host != ApiConfig.BASE_DOMAIN) {
            throw ApiException("INVALID_REDIRECT", "Alamat ganti usaha tidak valid.", 0)
        }
        call { http.get(url) }
    }

    private suspend fun exchangeHandoff(slug: String, redirectUrl: String): String {
        val url = Url(redirectUrl)
        // Cookie sesi hanya boleh diambil dari subdomain tenant yang dipilih, lewat https.
        if (url.protocol.name != "https" || url.host != "$slug.${ApiConfig.BASE_DOMAIN}" || url.encodedPath != "/api/v1/auth/handoff") {
            throw ApiException("INVALID_REDIRECT", "Alamat handoff tidak valid.", 0)
        }
        val response = call { http.get(url) }
        val token = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
            .map { parseServerSetCookieHeader(it) }
            .firstOrNull { it.name == "tenant_session" && it.value.isNotEmpty() }
            ?.value
        return token ?: throw ApiException("HANDOFF_FAILED", "Masuk gagal. Coba lagi.", response.status.value)
    }

    private suspend inline fun <reified B> postCentral(path: String, body: B): HttpResponse = call {
        http.post(ApiConfig.CENTRAL_BASE_URL + path) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Accept, "application/json")
            setBody(ApiJson.encodeToString(kotlinx.serialization.serializer<B>(), body))
        }
    }

    private suspend fun call(block: suspend () -> HttpResponse): HttpResponse = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        throw ApiException("NETWORK_ERROR", "Tidak dapat menghubungi server. Coba lagi.", 0)
    }

    /** errorText di code-step.tsx: 429 punya pesan sendiri, selain itu pesan server atau fallback. */
    private suspend fun HttpResponse.envelope(fallback: String): JsonObject {
        val body = runCatching { ApiJson.parseToJsonElement(bodyAsText()).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        if (!status.isSuccess()) {
            val error = body["error"] as? JsonObject
            val message = error?.get("message")?.jsonPrimitive?.contentOrNull
                ?: if (status.value == 429) "Terlalu banyak percobaan. Tunggu sebentar, lalu coba lagi." else fallback
            throw ApiException(error?.get("code")?.jsonPrimitive?.contentOrNull ?: "REQUEST_FAILED", message, status.value)
        }
        return body
    }

    private fun JsonObject.redirectUrl(): String? =
        ((this["data"] as? JsonObject)?.get("redirectUrl") as? JsonPrimitive)?.takeIf { it.isString }?.content
}

@Serializable private data class LoginBody(val email: String, val password: String)
@Serializable private data class PasswordLoginBody(val identifier: String, val password: String)
@Serializable private data class VerifyBody(val email: String, val code: String)
@Serializable private data class ResendBody(val email: String, val purpose: String)
@Serializable private data class SelectTenantBody(val tenant: String, val staffId: String, val pin: String)
