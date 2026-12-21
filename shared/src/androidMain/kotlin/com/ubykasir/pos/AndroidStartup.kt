package com.ubykasir.pos

import android.content.Context
import com.ubykasir.pos.data.AndroidSecureStore
import com.ubykasir.pos.data.httpEngine
import com.ubykasir.pos.data.preferencesPath
import com.ubykasir.pos.di.PlatformDeps
import com.ubykasir.pos.di.appModule
import com.ubykasir.pos.print.AndroidPrinters
import org.koin.core.context.startKoin

/** Dipanggil sekali dari Application.onCreate. */
fun startUbyKasir(context: Context) {
    val app = context.applicationContext
    startKoin { modules(appModule(PlatformDeps(httpEngine(), AndroidSecureStore(app), preferencesPath(app), AndroidPrinters(app)))) }
}
