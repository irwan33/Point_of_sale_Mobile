package com.ubykasir.pos.ui.state

import kotlin.time.Clock

/** Waktu sekarang dalam milidetik; bisa diganti di tes. */
fun interface Now {
    fun millis(): Long

    companion object {
        val System = Now { Clock.System.now().toEpochMilliseconds() }
    }
}
