package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable

/** Bunyi notifikasi sistem (Android: nada notifikasi bawaan; iOS: suara sistem). */
@Composable
expect fun rememberAlertSound(): () -> Unit
