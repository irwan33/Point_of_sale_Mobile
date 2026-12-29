package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable

/** Tombol kembali sistem (Android); iOS tanpa tombol kembali sistem. */
@Composable
expect fun SystemBackHandler(onBack: () -> Unit)
