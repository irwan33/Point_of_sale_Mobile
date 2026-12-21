package com.ubykasir.pos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ubykasir.pos.data.ReceiptResponse
import com.ubykasir.pos.ui.AppViewModel
import com.ubykasir.pos.ui.AuthState
import com.ubykasir.pos.ui.ViewModelScope
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.ToastHost
import com.ubykasir.pos.ui.koinViewModel
import com.ubykasir.pos.ui.login.AccountLoginScreen
import com.ubykasir.pos.ui.login.AccountLoginViewModel
import com.ubykasir.pos.ui.login.PinLoginScreen
import com.ubykasir.pos.ui.login.PinLoginViewModel
import com.ubykasir.pos.ui.login.StoreEntryScreen
import com.ubykasir.pos.ui.login.StoreEntryViewModel
import com.ubykasir.pos.ui.orders.LocalPrintReceipt
import com.ubykasir.pos.ui.shell.LocalStoreSlug
import com.ubykasir.pos.ui.shell.ShellScreen
import com.ubykasir.pos.ui.state.Now
import com.ubykasir.pos.ui.state.Toasts
import com.ubykasir.pos.ui.theme.LavenderTheme
import com.ubykasir.pos.ui.theme.Lv
import org.koin.mp.KoinPlatform

/** Mode login akun: formulir email, atau langsung pemilih usaha (dari "Ganti usaha"). */
private enum class AccountMode { FORM, PICKER }

@Composable
fun App(printReceipt: (ReceiptResponse) -> Unit = {}, printClosing: (com.ubykasir.pos.ui.reports.ClosingPrint) -> Unit = {}) {
    setSingletonImageLoaderFactory { context -> ImageLoader.Builder(context).components { add(KtorNetworkFetcherFactory()) }.build() }
    LavenderTheme {
        CompositionLocalProvider(LocalPrintReceipt provides printReceipt, com.ubykasir.pos.ui.reports.LocalPrintClosing provides printClosing) {
            // Edge-to-edge: keyboard tidak mengecilkan jendela, jadi isi diberi padding setinggi keyboard.
            Box(Modifier.fillMaxSize().background(Lv.canvas).imePadding()) {
                val app = koinViewModel<AppViewModel>("app")
                val state by app.state.collectAsState()
                var account by remember { mutableStateOf<AccountMode?>(null) }
                var accountSession by remember { mutableStateOf(0) }
                val current = state

                if (account != null) {
                    ViewModelScope("account-$accountSession") {
                        val vm = koinViewModel<AccountLoginViewModel>("account")
                        val mode = account
                        LaunchedEffect(vm) {
                            if (mode == AccountMode.PICKER) vm.openPicker((current as? AuthState.SignedIn)?.slug)
                        }
                        AccountLoginScreen(
                            vm,
                            onDone = {
                                account = null
                                accountSession++
                                app.reload()
                            },
                            onBack = {
                                account = null
                                accountSession++
                            },
                        )
                    }
                } else {
                    when (current) {
                        AuthState.Loading -> LoadingState("Memuat...")
                        AuthState.NeedsStore -> ViewModelScope("store") {
                            StoreEntryScreen(koinViewModel<StoreEntryViewModel>("store"), app::onStoreSelected) { account = AccountMode.FORM }
                        }
                        is AuthState.SignedOut -> ViewModelScope("pin-${current.slug}") {
                            PinLoginScreen(
                                koinViewModel<PinLoginViewModel>("pin", current.slug), Now.System,
                                onSignedIn = app::onSignedIn, onChangeStore = app::changeStore, onAccountLogin = { account = AccountMode.FORM },
                            )
                        }
                        is AuthState.SignedIn -> ViewModelScope("session-${current.slug}-${current.staff.id}") {
                            CompositionLocalProvider(LocalStoreSlug provides current.slug) {
                                ShellScreen(current.slug, current.staff, onLogout = app::logout, onSwitchTenant = { account = AccountMode.PICKER })
                            }
                        }
                    }
                }
                ToastHost(remember { KoinPlatform.getKoin().get<Toasts>() })
            }
        }
    }
}
