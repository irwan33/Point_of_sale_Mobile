package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable
import platform.AudioToolbox.AudioServicesPlaySystemSound

/** 1007 = suara sistem "Tri-tone" iOS. */
@Composable
actual fun rememberAlertSound(): () -> Unit = { AudioServicesPlaySystemSound(1007u) }
