package com.ubykasir.pos.ui.website

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.ChannelSync
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Halaman Website web (apps/web/app/app/website/page.tsx). */
class WebsiteViewModel(
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
) : ViewModel() {
    val store = Query(viewModelScope, staleMs = 20_000, now = now::millis, keys = setOf("store"), invalidations = invalidations) { api.store() }
    val syncs = Query(viewModelScope, now = now::millis, keys = setOf("channels"), invalidations = invalidations) { api.channelSyncs() }
    val products = Query(viewModelScope, now = now::millis, keys = setOf("products"), invalidations = invalidations) { api.products() }

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    fun webProducts() = products.value.data.orEmpty().filter { it.publishedChannels["WEB"] == true }

    fun setSetting(key: String, value: Boolean) = viewModelScope.launch {
        try {
            api.updateStoreSettings(buildJsonObject { put(key, value) })
            toasts.show("Pengaturan kanal disimpan.", ToastTone.SUCCESS)
            invalidations.invalidate("store", "public-store")
        } catch (error: Exception) {
            toasts.show(apiErrorMessage(error), ToastTone.ERROR)
        }
    }

    /** Kanal OK: simulasikan gagal; kanal gagal: coba ulang sinkronisasi. */
    fun sync(sync: ChannelSync) {
        if (_syncing.value) return
        _syncing.value = true
        viewModelScope.launch {
            try {
                if (sync.status == "OK") api.setChannelStatus(sync.channel, buildJsonObject { put("status", "FAIL") }) else api.resyncChannel(sync.channel)
                toasts.show("Status sinkronisasi diperbarui.", ToastTone.SUCCESS)
                invalidations.invalidate("channels")
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _syncing.value = false
            }
        }
    }
}
