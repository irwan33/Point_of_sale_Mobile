package com.ubykasir.pos

import android.app.Application

class UbyKasirApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startUbyKasir(this)
    }
}
