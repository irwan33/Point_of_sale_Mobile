package com.ubykasir.pos.core.format

import com.ubykasir.pos.core.money.jsRound
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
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

/** Tanggal closing "Senin, 21 Des 2026" dari "2026-12-21" (reports/page.tsx, longDate). */
fun formatLongDate(date: String): String {
    val day = LocalDate.parse(date)
    return "${WEEKDAYS[day.dayOfWeek.ordinal]}, ${day.day} ${SHORT_MONTHS[day.month.ordinal]} ${day.year}"
}

/** Cap waktu struk tutup kasir "21 Des 2026, 14:30" (closing-receipt.tsx, stamp). */
fun formatStamp(iso: String, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val time = local(iso, zone)
    return "${two(time.day)} ${SHORT_MONTHS[time.month.ordinal]} ${time.year}, ${two(time.hour)}:${two(time.minute)}"
}

/**
 * Urutan `localeCompare(..., 'id')` (ICU): huruf dasar dulu (spasi < tanda baca < angka < huruf), lalu tanpa aksen
 * sebelum beraksen, lalu huruf kecil sebelum kapital.
 * shortcut: aksen hanya huruf Latin umum di ACCENTS; tambahkan bila nama produk memakai huruf lain.
 */
object IdCollator : Comparator<String> {
    private const val ACCENTED = "àáâãäåāăąçćčďèéêëēėęěìíîïīįñńňòóôõöøōŕřśšťùúûüūůýÿźžż"
    private const val BASES = "aaaaaaaaacccdeeeeeeeeiiiiiinnnoooooooorrsstuuuuuuyyzzz"

    private fun base(c: Char): Char = c.lowercaseChar().let { lower -> ACCENTED.indexOf(lower).let { if (it < 0) lower else BASES[it] } }
    private fun rank(c: Char): Int = when {
        c.isWhitespace() -> 0
        c.isDigit() -> 2
        c.isLetter() -> 3
        else -> 1
    }
    private fun <T : Comparable<T>> compareSeq(a: List<T>, b: List<T>): Int {
        for (i in 0 until minOf(a.size, b.size)) a[i].compareTo(b[i]).let { if (it != 0) return it }
        return a.size - b.size
    }

    override fun compare(a: String, b: String): Int {
        val primary = compareSeq(a.map { rank(it) * 0x10000 + base(it).code }, b.map { rank(it) * 0x10000 + base(it).code })
        if (primary != 0) return primary
        val accents = compareSeq(a.map { base(it) != it.lowercaseChar() }, b.map { base(it) != it.lowercaseChar() })
        if (accents != 0) return accents
        return compareSeq(a.map { it.isUpperCase() }, b.map { it.isUpperCase() })
    }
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

/** periodRange Finance web: bulan ini, bulan lalu, tahun ini (sampai hari ini). */
fun financePeriodRange(period: String, today: kotlinx.datetime.LocalDate): Pair<String, String> {
    val firstOfMonth = kotlinx.datetime.LocalDate(today.year, today.month, 1)
    return when (period) {
        "lastMonth" -> {
            val start = firstOfMonth.minus(1, kotlinx.datetime.DateTimeUnit.MONTH)
            start.toString() to firstOfMonth.minus(1, kotlinx.datetime.DateTimeUnit.DAY).toString()
        }
        "thisYear" -> kotlinx.datetime.LocalDate(today.year, 1, 1).toString() to today.toString()
        else -> firstOfMonth.toString() to today.toString()
    }
}

/** formatDisplayDate Finance web: "5 Des 2026"; tanggal tidak valid dikembalikan apa adanya. */
fun formatDisplayDate(value: String): String {
    val date = runCatching { kotlinx.datetime.LocalDate.parse(value) }.getOrNull() ?: return value
    return "${date.day} ${SHORT_MONTHS[date.month.ordinal]} ${date.year}"
}

/** Nilai kolom tanggal (`<input type="date">`): YYYY-MM-DD, null bila tidak valid. */
fun parsePickerDate(value: String): kotlinx.datetime.LocalDate? = runCatching { kotlinx.datetime.LocalDate.parse(value) }.getOrNull()

/** Nilai kolom jam (`<input type="time">`): HH:MM, null bila tidak valid. */
fun parsePickerTime(value: String): Pair<Int, Int>? {
    val match = Regex("^(\\d{2}):(\\d{2})$").find(value) ?: return null
    val (hour, minute) = match.destructured
    return (hour.toInt() to minute.toInt()).takeIf { it.first < 24 && it.second < 60 }
}

fun pickerTime(hour: Int, minute: Int) = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
fun pickerDate(year: Int, month: Int, day: Int) = kotlinx.datetime.LocalDate(year, month, day).toString()
