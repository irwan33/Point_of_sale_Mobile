package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable

@Composable
actual fun SystemBackHandler(onBack: () -> Unit) = androidx.activity.compose.BackHandler(onBack = onBack)
