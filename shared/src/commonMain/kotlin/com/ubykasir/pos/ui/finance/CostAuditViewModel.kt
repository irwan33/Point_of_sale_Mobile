package com.ubykasir.pos.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.core.money.jsNumberString
import com.ubykasir.pos.data.AuditMovement
import com.ubykasir.pos.data.CostMismatch
import com.ubykasir.pos.data.IngredientCostAudit
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

fun auditSummary(a: IngredientCostAudit) =
    "${a.anomalies.size} bahan dengan spike harga atau biaya di luar batas · ${a.ingredientsWithoutCostBounds.size} bahan belum punya batas min/max · ${a.purchaseSpikes.size} spike pembelian."

fun auditIngredientLine(i: CostMismatch) =
    "Biaya sekarang ${absMoney(i.currentCost)}/${i.baseUnit} · stok ${jsNumberString(i.currentStock)} ${i.baseUnit} · batas " +
        "${i.minCostPerBaseUnit?.let(::absMoney) ?: "-"} s/d ${i.maxCostPerBaseUnit?.let(::absMoney) ?: "-"}"

fun auditInputLine(m: AuditMovement) = if (m.inputUnit.isNullOrEmpty()) "-"
else "${m.inputQuantity?.let(::jsNumberString)} ${m.inputUnit} @ ${absMoney(m.inputUnitCost ?: 0.0)} = ${absMoney(m.inputLineTotal ?: 0.0)}"

/** Audit Biaya Bahan web (apps/web/app/app/finance/audit/page.tsx): hanya baca. */
class CostAuditViewModel(staff: StaffDto, private val api: PosApi, invalidations: Invalidations, now: Now = Now.System) : ViewModel() {
    val canView = staff.role in setOf("OWNER", "MANAGER") && "view_reports" in staff.permissions
    val audit = Query(viewModelScope, now = now::millis, keys = setOf("reports"), invalidations = invalidations) { api.ingredientCostAudit() }
    val backfill = Query(viewModelScope, now = now::millis, keys = setOf("reports"), invalidations = invalidations) { api.hppBackfillDryRun() }

    private val _ingredientId = MutableStateFlow("")
    val ingredientId: StateFlow<String> = _ingredientId
    fun select(id: String) { _ingredientId.value = id }
    fun selected(): CostMismatch? = audit.value.data?.ingredients?.let { list -> list.find { it.id == _ingredientId.value } ?: list.firstOrNull() }
}
