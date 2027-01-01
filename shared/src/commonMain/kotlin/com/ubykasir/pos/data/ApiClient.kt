package com.ubykasir.pos.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer

object ApiConfig {
    /** Domain produksi (keputusan pemilik no. 9: hanya produksi). */
    const val BASE_DOMAIN = "ubykasir.com"
    const val CENTRAL_BASE_URL = "https://$BASE_DOMAIN/api/v1"

    fun tenantBaseUrl(slug: String) = "https://$slug.$BASE_DOMAIN/api/v1"

    /** Gambar yang diunggah disimpan server sebagai path relatif (/api/v1/media/...); domain utama menyajikannya. */
    fun imageUrl(url: String) = if (url.startsWith("/")) "https://$BASE_DOMAIN$url" else url
}

/** Sama dengan ApiError di apps/web/lib/api.ts. */
class ApiException(
    val code: String,
    override val message: String,
    val status: Int,
    val details: JsonElement? = null,
) : Exception(message)

data class ApiResult<T>(val data: T, val meta: PaginationMeta?)

@PublishedApi
internal val ApiJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true // nilai default (mis. channel "POS") tetap dikirim seperti di web
    explicitNulls = false // field null tidak dikirim, sama dengan JSON.stringify yang membuang undefined
    coerceInputValues = true
}

/** Klien API tenant: envelope `{ success, data, meta, error }`, Bearer token, error seperti apiFetchResult di web. */
class ApiClient(engine: HttpClientEngine, private val session: Session) {
    @PublishedApi
    internal val http = HttpClient(engine) { expectSuccess = false }

    /** Unduh berkas publik (gambar toko) tanpa token; status bukan 2xx dianggap gagal. */
    suspend fun bytes(url: String): ByteArray {
        val response = http.get(url)
        if (!response.status.isSuccess()) throw ApiException("MEDIA_ERROR", "Gambar tidak bisa diunduh (${response.status.value}).", response.status.value)
        return response.readRawBytes()
    }

    suspend fun <T> request(
        method: HttpMethod,
        path: String,
        serializer: KSerializer<T>,
        body: String? = null,
        authenticated: Boolean = true,
        slug: String? = null,
        token: String? = null,
        jpeg: ByteArray? = null,
    ): ApiResult<T> {
        val tenantSlug = slug ?: session.tenantSlug.value
            ?: throw ApiException("NO_TENANT", "Toko belum dipilih.", 0)
        val bearer = if (authenticated) token ?: session.token.value else null

        val response = try {
            http.request(ApiConfig.tenantBaseUrl(tenantSlug) + path) {
                this.method = method
                if (bearer != null) header(HttpHeaders.Authorization, "Bearer $bearer")
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
                if (jpeg != null) {
                    contentType(ContentType.Image.JPEG)
                    setBody(jpeg)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            throw ApiException("NETWORK_ERROR", "Tidak dapat terhubung ke server. Pastikan API sedang berjalan.", 0)
        }

        val status = response.status.value
        val envelope = runCatching { ApiJson.parseToJsonElement(response.bodyAsText()).jsonObject }.getOrNull()
        val success = (envelope?.get("success") as? JsonPrimitive)?.booleanOrNull == true

        if (!response.status.isSuccess() || !success) {
            val error = envelope?.get("error") as? JsonObject
            throw ApiException(
                code = error?.get("code")?.jsonPrimitive?.contentOrNull ?: "REQUEST_FAILED",
                message = error?.get("message")?.jsonPrimitive?.contentOrNull ?: "Permintaan gagal ($status).",
                status = status,
                details = error?.get("details"),
            )
        }

        val data = envelope["data"] ?: kotlinx.serialization.json.JsonNull
        val meta = envelope["meta"]?.let { runCatching { ApiJson.decodeFromJsonElement(PaginationMeta.serializer(), it) }.getOrNull() }
        return ApiResult(ApiJson.decodeFromJsonElement(serializer, data), meta)
    }

    suspend inline fun <reified T> get(path: String, authenticated: Boolean = true, slug: String? = null): T =
        request(HttpMethod.Get, path, serializer<T>(), authenticated = authenticated, slug = slug).data

    suspend inline fun <reified T> getResult(path: String): ApiResult<T> = request(HttpMethod.Get, path, serializer<T>())

    suspend inline fun <reified T, reified B> send(
        method: HttpMethod,
        path: String,
        body: B,
        authenticated: Boolean = true,
        slug: String? = null,
    ): T = request(method, path, serializer<T>(), ApiJson.encodeToString(serializer<B>(), body), authenticated, slug).data

    /** POST tanpa body (confirm, serve, logout), sama dengan web. */
    suspend inline fun <reified T> post(path: String): T = request(HttpMethod.Post, path, serializer<T>()).data
}

/** Pesan error untuk ditampilkan, sama dengan getApiErrorMessage di web. */
fun apiErrorMessage(error: Throwable): String = error.message ?: "Terjadi kesalahan. Coba lagi."

/** buildQuery di web: lewati nilai null atau kosong. */
fun buildQuery(vararg params: Pair<String, Any?>): String {
    val parts = params.mapNotNull { (key, value) ->
        val text = value?.toString()
        if (text.isNullOrEmpty()) null else "${encodeQuery(key)}=${encodeQuery(text)}"
    }
    return if (parts.isEmpty()) "" else "?" + parts.joinToString("&")
}

// URLSearchParams: spasi menjadi '+', karakter selain [A-Za-z0-9*-._] di-percent-encode (UTF-8).
private fun encodeQuery(value: String): String = buildString {
    value.encodeToByteArray().forEach { byte ->
        val c = byte.toInt().toChar()
        when {
            c.isLetterOrDigit() && c.code < 128 || c in "*-._" -> append(c)
            c == ' ' -> append('+')
            else -> append('%').append((byte.toInt() and 0xff).toString(16).uppercase().padStart(2, '0'))
        }
    }
}
