package com.ubykasir.pos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.ui.state.Toast
import com.ubykasir.pos.ui.state.ToastTone
import com.ubykasir.pos.ui.state.Toasts
import com.ubykasir.pos.ui.theme.Lv
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** ToastProvider web: kapsul di bawah tengah, hilang setelah 2,6 detik. */
@Composable
fun ToastHost(toasts: Toasts) {
    val items = remember { mutableStateListOf<Pair<Long, Toast>>() }
    LaunchedEffect(toasts) {
        var counter = 0L
        toasts.events.collect { toast ->
            val id = ++counter
            items += id to toast
            launch {
                delay(2_600)
                items.removeAll { it.first == id }
            }
        }
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 20.dp), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth(0.9f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (_, toast) ->
                val bg = when (toast.tone) {
                    ToastTone.SUCCESS -> Lv.ok
                    ToastTone.ERROR -> Lv.out
                    ToastTone.DEFAULT -> Lv.action
                }
                Box(Modifier.liftShadow(CircleShape).clip(CircleShape).background(bg).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    T(toast.message, 11, Color.White, FontWeight.Medium)
                }
            }
        }
    }
}
