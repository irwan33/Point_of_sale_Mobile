package com.ubykasir.pos.ui.state

import com.ubykasir.pos.data.apiErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QueryState<T>(
    val data: T? = null,
    val error: String? = null,
    val fetching: Boolean = false,
) {
    /** Belum ada data dan sedang/akan memuat (LoadingState di web). */
    val isLoading: Boolean get() = data == null && error == null
    val isError: Boolean get() = error != null
}

/**
 * Padanan useQuery React Query dengan pengaturan web (app/providers.tsx): data segar 10 detik, gagal diulang sekali
 * setelah 1 detik, tidak memuat ulang saat fokus. Polling (refetchInterval) hanya berjalan selama ada pengamat,
 * sehingga berhenti saat layar/aplikasi di latar belakang seperti tab tersembunyi di peramban.
 * Saat gagal, data lama tetap ada dan error diisi (perilaku React Query v5).
 */
class Query<T>(
    scope: CoroutineScope,
    private val intervalMs: Long? = null,
    private val staleMs: Long = 10_000,
    private val now: () -> Long,
    keys: Set<String> = emptySet(),
    invalidations: Invalidations? = null,
    private val fetch: suspend () -> T,
) {
    private val values = MutableStateFlow(QueryState<T>())
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private var fetchedAt: Long? = null

    val state: StateFlow<QueryState<T>> = channelFlow {
        launch { values.collect { send(it) } }
        val ticks = flow {
            val age = fetchedAt?.let { now() - it }
            if (age == null || age >= staleMs) emit(Unit)
            if (intervalMs != null) {
                while (true) {
                    delay(intervalMs)
                    emit(Unit)
                }
            }
        }
        merge(ticks, refreshes).conflate().collect { load() }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), QueryState())

    init {
        if (invalidations != null && keys.isNotEmpty()) {
            scope.launch { invalidations.events.collect { invalidated -> if ("*" in invalidated || invalidated.any { it in keys }) refresh() } }
        }
    }

    val value: QueryState<T> get() = values.value

    /** Nilai terakhir tanpa memicu pemuatan (untuk ViewModel yang bereaksi pada data query lain). */
    val current: StateFlow<QueryState<T>> get() = values

    /** invalidateQueries/refetch: muat ulang bila sedang diamati; bila tidak, saat diamati lagi data dianggap basi. */
    fun refresh() {
        fetchedAt = null
        refreshes.tryEmit(Unit)
    }

    /** Kunci query berubah (mis. filter): data lama dibuang sehingga layar kembali ke LoadingState. */
    fun reset() {
        values.value = QueryState()
        refresh()
    }

    private suspend fun load() {
        values.value = values.value.copy(fetching = true)
        values.value = try {
            val data = fetchWithRetry()
            fetchedAt = now()
            QueryState(data = data)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            values.value.copy(error = apiErrorMessage(error), fetching = false)
        }
    }

    private suspend fun fetchWithRetry(): T = try {
        fetch()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        delay(RETRY_DELAY_MS)
        fetch()
    }

    private companion object {
        const val RETRY_DELAY_MS = 1_000L
    }
}

/** invalidateQueries di web: kunci yang dibatalkan dimuat ulang oleh setiap Query yang memakainya. */
/** `invalidateQueries()` tanpa kunci di web = kunci "*" (semua query dimuat ulang). */
class Invalidations {
    private val _events = MutableSharedFlow<Set<String>>(extraBufferCapacity = 16)
    val events = _events

    fun invalidate(vararg keys: String) {
        _events.tryEmit(keys.toSet())
    }
}

enum class ToastTone { DEFAULT, SUCCESS, ERROR }

data class Toast(val message: String, val tone: ToastTone = ToastTone.DEFAULT)

/** useToast di web: satu antrean toast untuk seluruh aplikasi. */
class Toasts {
    private val _events = MutableSharedFlow<Toast>(extraBufferCapacity = 16)
    val events = _events

    fun show(message: String, tone: ToastTone = ToastTone.DEFAULT) {
        _events.tryEmit(Toast(message, tone))
    }
}
