package com.ubykasir.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.ubykasir.pos.print.BluetoothPermission
import kotlinx.coroutines.CompletableDeferred

class MainActivity : ComponentActivity() {
    private var pendingPermission: CompletableDeferred<Boolean>? = null
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingPermission?.complete(granted)
        pendingPermission = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        BluetoothPermission.request = { permission ->
            pendingPermission?.complete(false)
            CompletableDeferred<Boolean>().also {
                pendingPermission = it
                permissionLauncher.launch(permission)
            }.await()
        }
        setContent { App() }
    }

    override fun onDestroy() {
        BluetoothPermission.request = null
        pendingPermission?.complete(false)
        super.onDestroy()
    }
}
