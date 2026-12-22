package com.ubykasir.pos.ui.components

import android.media.RingtoneManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberAlertSound(): () -> Unit {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        {
            // Nada notifikasi bawaan perangkat; mengikuti volume notifikasi dan mode senyap.
            runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
        }
    }
}
