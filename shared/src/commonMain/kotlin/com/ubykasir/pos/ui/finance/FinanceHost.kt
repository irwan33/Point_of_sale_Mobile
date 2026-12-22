package com.ubykasir.pos.ui.finance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.koinViewModel
import com.ubykasir.pos.ui.shell.ShellNav

/** Subhalaman Finance yang sudah native; sisanya masih dibuka di peramban (/app/finance/<nama>). */
val NATIVE_FINANCE_PAGES = setOf("expenses", "cash-counts", "period-close", "audit", "assets", "equity", "loans", "purchases")

/** Tab Finance: laporan atau salah satu subhalamannya (web: /app/finance/<nama>). */
@Composable
fun FinanceHost(staff: StaffDto, nav: ShellNav) {
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(nav.financePage) { nav.financePage?.let { page = it; nav.financePage = null } }
    val back = { page = null }
    when (page) {
        "expenses" -> ExpensesScreen(koinViewModel<ExpensesViewModel>("fin-expenses", staff), back)
        "cash-counts" -> CashCountsScreen(koinViewModel<CashCountsViewModel>("fin-cash", staff), back)
        "period-close" -> PeriodCloseScreen(koinViewModel<PeriodCloseViewModel>("fin-close", staff), back)
        "audit" -> CostAuditScreen(koinViewModel<CostAuditViewModel>("fin-audit", staff), back)
        "assets" -> FixedAssetsScreen(koinViewModel<FixedAssetsViewModel>("fin-assets", staff), back)
        "equity" -> EquityScreen(koinViewModel<EquityViewModel>("fin-equity", staff), back)
        "loans" -> LoansScreen(koinViewModel<LoansViewModel>("fin-loans", staff), back)
        "purchases" -> PurchasesScreen(koinViewModel<PurchasesViewModel>("fin-purchases", staff), back)
        else -> FinanceScreen(koinViewModel<FinanceViewModel>("fin", staff), nav) { sub ->
            if (sub in NATIVE_FINANCE_PAGES) page = sub else nav.go("/app/finance/$sub")
        }
    }
}
