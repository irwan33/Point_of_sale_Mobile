package com.ubykasir.pos.di

import com.ubykasir.pos.data.AccountAuth
import com.ubykasir.pos.data.ApiClient
import com.ubykasir.pos.data.OfflineStore
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.SecureStore
import com.ubykasir.pos.data.Session
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.data.createPreferences
import com.ubykasir.pos.ui.AppViewModel
import com.ubykasir.pos.ui.home.HomeViewModel
import com.ubykasir.pos.ui.kds.KdsViewModel
import com.ubykasir.pos.ui.login.AccountLoginViewModel
import com.ubykasir.pos.ui.login.PinLoginViewModel
import com.ubykasir.pos.ui.orders.OrderDetailViewModel
import com.ubykasir.pos.ui.orders.OrdersViewModel
import com.ubykasir.pos.ui.pos.PosViewModel
import com.ubykasir.pos.ui.shell.ShellViewModel
import com.ubykasir.pos.ui.state.Invalidations
import com.ubykasir.pos.ui.state.Toasts
import io.ktor.client.engine.HttpClientEngine
import org.koin.dsl.module

/** Bagian yang berbeda per platform: mesin HTTP, penyimpanan token aman, lokasi berkas preferensi. */
class PlatformDeps(val engine: HttpClientEngine, val secureStore: SecureStore, val preferencesPath: String, val printers: com.ubykasir.pos.print.Printers)

fun appModule(platform: PlatformDeps) = module {
    // Satu DataStore per berkas: dipakai bersama sesi dan pilihan printer.
    single { createPreferences(platform.preferencesPath) }
    single { Session(platform.secureStore, get()) }
    single {
        com.ubykasir.pos.print.PrintService(
            platform.printers, get(), get(),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default),
        )
    }
    single { PosApi(ApiClient(platform.engine, get())) }
    single { AccountAuth(platform.engine, get()) }
    single { Toasts() }
    single { Invalidations() }
    single {
        OfflineStore(
            get(), get(), get(), get(), get(),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default),
        ).also { it.start() }
    }

    factory { AppViewModel(get(), get(), get()) }
    factory { (slug: String) -> PinLoginViewModel(slug, get(), get()) }
    factory { (setup: Boolean) -> AccountLoginViewModel(get(), get(), setup) }
    factory { (staff: StaffDto) -> ShellViewModel(staff, get(), get(), get(), toasts = get(), offline = get()) }
    factory { (staff: StaffDto) -> HomeViewModel(staff, get(), get(), get(), get()) }
    factory { (addTo: String?) -> PosViewModel(addTo, get(), get(), get(), printer = get(), offline = get()) }
    factory { OrdersViewModel(get(), get()) }
    factory { (orderNo: String) -> OrderDetailViewModel(orderNo, get(), get(), get()) }
    factory { KdsViewModel(get(), get(), get()) }
    factory { com.ubykasir.pos.ui.inventory.InventoryViewModel(get(), get(), get()) }
    factory { com.ubykasir.pos.ui.products.ProductsViewModel(get(), get(), get()) }
    factory { (productId: String) -> com.ubykasir.pos.ui.products.MenuDetailViewModel(productId, get(), get(), get()) }
    factory { com.ubykasir.pos.ui.tables.TablesViewModel(get(), get(), get()) }
    factory { com.ubykasir.pos.ui.website.WebsiteViewModel(get(), get(), get()) }
    factory { com.ubykasir.pos.ui.billing.BillingViewModel(get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.settings.SettingsViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.FinanceViewModel(staff, get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.ExpensesViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.CashCountsViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.PeriodCloseViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.CostAuditViewModel(staff, get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.FixedAssetsViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.EquityViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.LoansViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.finance.PurchasesViewModel(staff, get(), get(), get()) }
    factory { (staff: StaffDto) -> com.ubykasir.pos.ui.reports.ReportsViewModel(staff, get(), get(), get()) }
}
