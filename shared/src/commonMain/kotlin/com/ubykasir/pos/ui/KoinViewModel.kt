package com.ubykasir.pos.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform

/** ViewModel dari Koin, disimpan di ViewModelStore terdekat dengan kunci tertentu. */
@Composable
inline fun <reified T : ViewModel> koinViewModel(key: String? = null, vararg params: Any?): T =
    viewModel(key = key) { KoinPlatform.getKoin().get<T> { parametersOf(*params) } }

/** Lingkup ViewModel sendiri (mis. satu sesi login): semua ViewModel di dalamnya dibersihkan saat lingkup hilang. */
@Composable
fun ViewModelScope(key: Any, content: @Composable () -> Unit) {
    val owner = remember(key) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}
