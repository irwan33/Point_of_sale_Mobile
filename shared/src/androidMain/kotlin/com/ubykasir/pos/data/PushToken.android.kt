package com.ubykasir.pos.data

import android.Manifest
import android.os.Build
import com.google.firebase.messaging.FirebaseMessaging
import com.ubykasir.pos.print.BluetoothPermission
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

actual suspend fun devicePushToken(): Pair<String, String>? {
    // Peminta izin runtime milik MainActivity (dipakai juga untuk Bluetooth); dialog hanya muncul sekali.
    if (Build.VERSION.SDK_INT >= 33) BluetoothPermission.request?.invoke(Manifest.permission.POST_NOTIFICATIONS)
    val token = suspendCancellableCoroutine<String?> { cont ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task -> cont.resume(if (task.isSuccessful) task.result else null) }
    }
    return token?.let { it to "ANDROID" }
}
