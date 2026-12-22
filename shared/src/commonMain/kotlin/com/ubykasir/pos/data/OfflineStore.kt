package com.ubykasir.pos.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** Pesanan kasir yang dibuat saat offline; `error` terisi bila server menolaknya (bukan karena jaringan). */
@Serializable
data class PendingOrder(val tempNo: String, val body: CreateOrderBody, val total: Double, val createdAt: String, val error: String? = null)

/**
 * Mode offline Kasir (keputusan pemilik 2026-12-23): data Kasir terakhir disimpan per tenant di perangkat, pesanan yang
 * gagal karena jaringan masuk antrean dan dikirim ulang dengan idempotencyKey yang sama sampai server menerimanya.
 */
class OfflineStore(
    private val prefs: DataStore<Preferences>,
    private val session: Session,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    private val scope: CoroutineScope,
    private val retryMs: Long = 15_000,
) {
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline
    private val _pending = MutableStateFlow<List<PendingOrder>>(emptyList())
    val pending: StateFlow<List<PendingOrder>> = _pending

    private val lock = Mutex()
    private val kick = Channel<Unit>(Channel.CONFLATED)
    private var loadedFor: String? = null

    private fun key(slug: String, name: String) = stringPreferencesKey("offline.$slug.$name")

    /** Simpan data yang didapat di luar `cached` (mis. staf hasil login PIN). */
    suspend fun <T> save(name: String, serializer: KSerializer<T>, value: T) {
        val slug = session.tenantSlug.value ?: return
        prefs.edit { it[key(slug, name)] = ApiJson.encodeToString(serializer, value) }
    }

    /** Data dari server bila bisa; bila gagal karena jaringan, data terakhir yang tersimpan (lempar ulang bila belum ada). */
    suspend fun <T> cached(name: String, serializer: KSerializer<T>, fetch: suspend () -> T): T {
        val slug = session.tenantSlug.value ?: return fetch()
        return try {
            fetch().also { value ->
                markOnline()
                val json = ApiJson.encodeToString(serializer, value)
                if (prefs.data.first()[key(slug, name)] != json) prefs.edit { it[key(slug, name)] = json }
            }
        } catch (error: ApiException) {
            if (error.status != 0) throw error
            _offline.value = true
            val saved = prefs.data.first()[key(slug, name)] ?: throw error
            ApiJson.decodeFromString(serializer, saved)
        }
    }

    private fun markOnline() {
        if (_offline.value) {
            _offline.value = false
            kick.trySend(Unit)
        }
    }

    /** Muat antrean tenant aktif (antrean disimpan per tenant). Dipanggil di dalam lock. */
    private suspend fun load(): String? {
        val slug = session.tenantSlug.value
        if (slug != loadedFor) {
            _pending.value = slug?.let { prefs.data.first()[key(it, "queue")] }?.let { ApiJson.decodeFromString(QUEUE, it) }.orEmpty()
            loadedFor = slug
        }
        return slug
    }

    private suspend fun save(slug: String) {
        prefs.edit { it[key(slug, "queue")] = ApiJson.encodeToString(QUEUE, _pending.value) }
    }

    suspend fun enqueue(order: PendingOrder) {
        lock.withLock {
            val slug = load() ?: return
            _pending.update { it + order }
            save(slug)
        }
        _offline.value = true
        kick.trySend(Unit)
    }

    fun retry(tempNo: String) = change { list -> list.map { if (it.tempNo == tempNo) it.copy(error = null) else it } }.also { kick.trySend(Unit) }

    fun discard(tempNo: String) = change { list -> list.filterNot { it.tempNo == tempNo } }

    private fun change(transform: (List<PendingOrder>) -> List<PendingOrder>) {
        scope.launch {
            lock.withLock {
                val slug = load() ?: return@withLock
                _pending.update(transform)
                save(slug)
            }
        }
    }

    /** Kirim antrean berurutan dari yang terlama; berhenti saat jaringan putus, sesi habis, atau server bermasalah (5xx). */
    suspend fun syncOnce() {
        var synced = 0
        lock.withLock {
            val slug = load() ?: return
            if (session.token.value == null) return
            for (order in _pending.value.filter { it.error == null }) {
                if (session.tenantSlug.value != slug) return
                try {
                    api.createOrder(order.body)
                    _pending.update { list -> list.filterNot { it.tempNo == order.tempNo } }
                    save(slug)
                    _offline.value = false
                    synced++
                } catch (error: ApiException) {
                    when {
                        error.status == 0 -> { _offline.value = true; break }
                        error.status == 401 || error.status >= 500 -> break
                        else -> {
                            _pending.update { list -> list.map { if (it.tempNo == order.tempNo) it.copy(error = error.message) else it } }
                            save(slug)
                            toasts.show("Pesanan ${order.tempNo} gagal disinkronkan: ${error.message}", ToastTone.ERROR)
                        }
                    }
                }
            }
        }
        if (synced > 0) {
            toasts.show("$synced pesanan offline tersinkron.", ToastTone.SUCCESS)
            invalidations.invalidate("orders", "dashboard", "products", "tables", "ingredients")
        }
    }

    // shortcut: sinkron hanya selama proses aplikasi hidup (juga di latar belakang); pakai WorkManager bila perlu jalan setelah aplikasi ditutup paksa.
    fun start() {
        scope.launch {
            while (true) {
                withTimeoutOrNull(retryMs) { kick.receive() }
                runCatching { syncOnce() }
            }
        }
    }

    private companion object {
        val QUEUE = ListSerializer(PendingOrder.serializer())
    }
}
