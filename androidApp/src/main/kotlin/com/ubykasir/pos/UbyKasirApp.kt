package com.ubykasir.pos

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class UbyKasirApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startUbyKasir(this)
        // Channel yang dipakai server (android.notification.channel_id) untuk push panggilan pelayan.
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("service_calls", "Panggilan pelayan", NotificationManager.IMPORTANCE_HIGH),
        )
    }
}
