package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumber
import com.ubykasir.pos.data.FixedAsset
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock

val FIXED_ASSET_FUNDING_SOURCES = listOf("KAS" to "Kas", "UTANG" to "Utang", "SETORAN_PEMILIK" to "Setoran pemilik")

data class AssetDraft(
    val name: String = "",
    val acquisitionDate: String,
    val cost: String = "",
    val usefulLifeMonths: String = "12",
    val salvageValue: String = "0",
    val fundingSource: String = "KAS",
    val loanId: String = "",
)

data class FixedAssetsState(val createOpen: Boolean = false, val draft: AssetDraft, val voidTarget: FixedAsset? = null, val voidReason: String = "")

/** Aset Tetap web (apps/web/app/app/finance/assets/page.tsx). */
class FixedAssetsViewModel(
    staff: StaffDto,
    private val api: PosApi,
    private val toasts: Toasts,
    private val invalidations: Invalidations,
    now: Now = Now.System,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions
    val canWrite = staff.role == "OWNER" && "manage_fixed_assets" in staff.permissions
    val mutator = Mutator(viewModelScope, toasts)
    val cashGuard = CashGuard(api, today)

    private val _state = MutableStateFlow(FixedAssetsState(draft = AssetDraft(acquisitionDate = today().toString())))
    val state: StateFlow<FixedAssetsState> = _state
    val assets = Query(viewModelScope, now = now::millis, keys = setOf("fixed-assets"), invalidations = invalidations) { api.fixedAssets() }
    val loans = Query(viewModelScope, now = now::millis, keys = setOf("loans"), invalidations = invalidations) { api.loans("?limit=100&status=ACTIVE") }

    fun openCreate(open: Boolean) = _state.update { it.copy(createOpen = open) }
    fun setDraft(draft: AssetDraft) = _state.update { it.copy(draft = draft) }
    fun setFunding(source: String) = _state.update { it.copy(draft = it.draft.copy(fundingSource = source, loanId = if (source == "UTANG") it.draft.loanId else "")) }
    fun openVoid(asset: FixedAsset?) = _state.update { it.copy(voidTarget = asset, voidReason = "") }
    fun setVoidReason(reason: String) = _state.update { it.copy(voidReason = reason) }
    fun canSaveVoid() = _state.value.voidReason.trim().length >= 3

    private fun done(message: String) {
        toasts.show(message, ToastTone.SUCCESS)
        invalidations.invalidate("fixed-assets", "reports", "equity")
    }

    fun create() {
        val d = _state.value.draft
        mutator.run {
            val cost = jsNumber(d.cost)
            val life = jsNumber(d.usefulLifeMonths)
            val salvage = jsNumber(d.salvageValue)
            // !(x > 0) juga menolak NaN, sama seperti web; salvage NaN lolos di web dan ditolak server.
            if (!(cost > 0) || !(life > 0) || salvage < 0) throw IllegalArgumentException("Harga perolehan, umur, dan nilai residu tidak valid.")
            if (d.fundingSource == "UTANG" && d.loanId.isEmpty()) throw IllegalArgumentException("Pilih pinjaman untuk sumber dana utang.")
            if (d.fundingSource == "KAS" && !cashGuard.confirm(cost, "pembelian aset tunai", true)) throw IllegalStateException("Dibatalkan.")
            api.createFixedAsset(buildJsonObject {
                put("name", d.name); put("acquisitionDate", d.acquisitionDate); put("cost", cost); put("usefulLifeMonths", life)
                put("salvageValue", salvage); put("fundingSource", d.fundingSource)
                if (d.fundingSource == "UTANG") put("loanId", d.loanId)
            })
            _state.update { it.copy(createOpen = false, draft = AssetDraft(acquisitionDate = today().toString())) }
            done("Aset tetap dicatat.")
        }
    }

    fun saveVoid() {
        val s = _state.value
        val target = s.voidTarget ?: return
        if (!canSaveVoid()) return
        mutator.run {
            api.voidFixedAsset(target.id, buildJsonObject { put("reason", s.voidReason) })
            _state.update { it.copy(voidTarget = null, voidReason = "") }
            done("Aset di-void.")
        }
    }
}
