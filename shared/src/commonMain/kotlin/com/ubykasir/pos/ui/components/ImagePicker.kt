package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable

/** Pemilih foto bawaan perangkat; hasilnya JPEG yang sudah dikecilkan (sisi terpanjang 1024 px). */
@Composable
expect fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit
