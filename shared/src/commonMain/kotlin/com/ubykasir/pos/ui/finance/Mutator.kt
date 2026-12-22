package com.ubykasir.pos.ui.finance

import com.ubykasir.pos.data.apiErrorMessage
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Satu mutasi berjalan sekaligus (isPending di web); galat apa pun jadi toast error. */
class Mutator(private val scope: CoroutineScope, private val toasts: Toasts) {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    fun run(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        scope.launch {
            try {
                block()
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _busy.value = false
            }
        }
    }
}
