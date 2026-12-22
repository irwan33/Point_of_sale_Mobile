package com.ubykasir.pos

import androidx.compose.ui.window.ComposeUIViewController
import com.ubykasir.pos.data.KeychainSecureStore
import com.ubykasir.pos.data.httpEngine
import com.ubykasir.pos.data.preferencesPath
import com.ubykasir.pos.di.PlatformDeps
import com.ubykasir.pos.di.appModule
import com.ubykasir.pos.print.IosPrinters
import org.koin.core.context.startKoin
import org.koin.mp.KoinPlatformTools
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    if (KoinPlatformTools.defaultContext().getOrNull() == null) {
        startKoin { modules(appModule(PlatformDeps(httpEngine(), KeychainSecureStore(), preferencesPath(), IosPrinters()))) }
    }
    return ComposeUIViewController { App() }
}
