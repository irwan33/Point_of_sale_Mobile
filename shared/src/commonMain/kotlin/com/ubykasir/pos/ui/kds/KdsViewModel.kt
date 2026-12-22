package com.ubykasir.pos.ui.kds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.OrderSummaryDto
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

data class KdsColumn(val status: String, val title: String, val action: String, val target: String)

// kds/page.tsx COLUMNS
val KDS_COLUMNS = listOf(
    KdsColumn("CONFIRMED", "Baru", "Mulai proses", "PREPARING"),
    KdsColumn("PREPARING", "Diproses", "Tandai siap", "READY"),
    KdsColumn("READY", "Siap diantar", "Selesaikan", "COMPLETED"),
)

data class KdsBoard(val pendingCount: Int, val columns: List<Pair<KdsColumn, List<OrderSummaryDto>>>)

fun kdsBoard(orders: List<OrderSummaryDto>): KdsBoard {
    val active = orders.filter { it.status != "CANCELLED" }
    return KdsBoard(
        pendingCount = active.count { it.status == "PENDING_CONFIRMATION" },
        columns = KDS_COLUMNS.map { column -> column to active.filter { it.status == column.status } },
    )
}

class KdsViewModel(
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
) : ViewModel() {
    val orders = Query(viewModelScope, intervalMs = 10_000, now = now::millis, keys = setOf("orders"), invalidations = invalidations) {
        api.kitchenOrders()
    }

    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending

    fun advance(orderNo: String, target: String) {
        _pending.value = true
        viewModelScope.launch {
            try {
                api.updateStatus(orderNo, target)
                toasts.show("Status pesanan diperbarui.", ToastTone.SUCCESS)
                invalidations.invalidate("orders", "dashboard")
            } catch (error: Exception) {
                toasts.show(apiErrorMessage(error), ToastTone.ERROR)
            } finally {
                _pending.value = false
            }
        }
    }
}
