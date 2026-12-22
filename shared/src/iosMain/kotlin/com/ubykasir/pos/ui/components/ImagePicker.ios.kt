package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable

// shortcut: pemilih foto iOS (PHPickerViewController) belum ada, pasang saat proyek Xcode dibuat.
@Composable
actual fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit = {}
