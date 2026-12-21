package com.ubykasir.pos.core.format

import com.ubykasir.pos.core.money.jsRound
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.ceil
import kotlin.math.max
import kotlin.time.Clock
import kotlin.time.Instant

// Port apps/web/lib/format.ts. Intl id-ID di web memakai zona waktu perangkat, jadi bawaannya juga zona perangkat.
// Dites terhadap FormatFixtures (keluaran format.ts asli di Node untuk tiga zona waktu).

private val SHORT_MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
private val LONG_MONTHS = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember",
)
// Urutan ISO: Senin = 1 ... Minggu = 7.
private val WEEKDAYS = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

private fun two(value: Int) = value.toString().padStart(2, '0')

private fun local(iso: String, zone: TimeZone) = Instant.parse(iso).toLocalDateTime(zone)

/** "21 Des, 14.30" */
fun formatDateTime(iso: String, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val time = local(iso, zone)
    return "${two(time.day)} ${SHORT_MONTHS[time.month.ordinal]}, ${two(time.hour)}.${two(time.minute)}"
}

/** "14.30" */
fun formatTime(iso: String, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val time = local(iso, zone)
    return "${two(time.hour)}.${two(time.minute)}"
}

/** "Senin, 21 Desember" */
fun formatDate(iso: String, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val time = local(iso, zone)
    return "${WEEKDAYS[time.dayOfWeek.ordinal]}, ${time.day} ${LONG_MONTHS[time.month.ordinal]}"
}

fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).take(2).joinToString("") { it.firstOrNull()?.toString() ?: "" }.uppercase().ifEmpty { "KS" }

fun greeting(hour: Int): String = when {
    hour < 11 -> "Selamat pagi"
    hour < 15 -> "Selamat siang"
    hour < 18 -> "Selamat sore"
    else -> "Selamat malam"
}

/** Sisa hari trial dibulatkan ke atas, minimal 0. */
fun trialDaysLeft(endsAt: String, now: Instant = Clock.System.now()): Int =
    max(0.0, ceil((Instant.parse(endsAt) - now).inWholeMilliseconds / 86_400_000.0)).toInt()

/** "m:ss" sisa waktu reservasi. */
fun formatCountdown(target: String?, now: Instant = Clock.System.now()): String {
    if (target == null) return ""
    val remaining = max(0L, (Instant.parse(target) - now).inWholeMilliseconds)
    val seconds = jsRound(remaining / 1000.0).toLong()
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
