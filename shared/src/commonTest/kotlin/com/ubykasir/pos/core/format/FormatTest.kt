package com.ubykasir.pos.core.format

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class FormatTest {
    @Test
    fun datesMatchIntlIdId() {
        FormatFixtures.dates.forEach { (zone, iso, dateTime, time, date) ->
            val timeZone = TimeZone.of(zone)
            assertEquals(dateTime, formatDateTime(iso, timeZone), "formatDateTime $iso $zone")
            assertEquals(time, formatTime(iso, timeZone), "formatTime $iso $zone")
            assertEquals(date, formatDate(iso, timeZone), "formatDate $iso $zone")
        }
    }

    @Test
    fun reportDatesMatchIntlIdId() {
        FormatFixtures.longDates.forEach { (date, text) -> assertEquals(text, formatLongDate(date), date) }
        FormatFixtures.stamps.forEach { (zone, iso, text) -> assertEquals(text, formatStamp(iso, TimeZone.of(zone)), "$zone $iso") }
    }

    @Test
    fun indonesianSortMatchesLocaleCompare() {
        assertEquals(FormatFixtures.sortedId, FormatFixtures.sortInput.sortedWith(IdCollator))
    }

    @Test
    fun initialsMatchWeb() {
        FormatFixtures.initials.forEach { (name, expected) -> assertEquals(expected, initials(name), "initials('$name')") }
    }

    // Batas jam greeting() di format.ts: <11 pagi, <15 siang, <18 sore, selebihnya malam.
    @Test
    fun greetingBoundaries() {
        assertEquals(
            listOf("Selamat pagi", "Selamat pagi", "Selamat siang", "Selamat siang", "Selamat sore", "Selamat sore", "Selamat malam", "Selamat malam"),
            listOf(0, 10, 11, 14, 15, 17, 18, 23).map(::greeting),
        )
    }

    @Test
    fun trialDaysLeftRoundsUpAndNeverNegative() {
        val now = kotlin.time.Instant.parse("2026-12-21T00:00:00Z")
        assertEquals(1, trialDaysLeft("2026-12-21T00:00:01Z", now))
        assertEquals(14, trialDaysLeft("2027-01-04T00:00:00Z", now))
        assertEquals(0, trialDaysLeft("2026-12-20T00:00:00Z", now))
    }

    @Test
    fun countdownFormatsMinutesAndSeconds() {
        val now = kotlin.time.Instant.parse("2026-12-21T00:00:00Z")
        assertEquals("", formatCountdown(null, now))
        assertEquals("2:05", formatCountdown("2026-12-21T00:02:05Z", now))
        assertEquals("0:00", formatCountdown("2026-12-20T23:00:00Z", now))
        // Math.round(1.5 detik) = 2
        assertEquals("0:02", formatCountdown("2026-12-21T00:00:01.500Z", now))
    }

    @Test
    fun financePeriodsAndDisplayDate() {
        val today = kotlinx.datetime.LocalDate(2026, 12, 22)
        assertEquals("2026-12-01" to "2026-12-22", financePeriodRange("thisMonth", today))
        assertEquals("2026-11-01" to "2026-11-30", financePeriodRange("lastMonth", today))
        assertEquals("2026-01-01" to "2026-12-22", financePeriodRange("thisYear", today))
        assertEquals("2026-12-01" to "2026-12-31", financePeriodRange("lastMonth", kotlinx.datetime.LocalDate(2027, 1, 5)))
        assertEquals("5 Des 2026", formatDisplayDate("2026-12-05"))
        assertEquals("abc", formatDisplayDate("abc"))
    }

    @Test
    fun pickerValuesRoundTrip() {
        assertEquals(kotlinx.datetime.LocalDate(2026, 12, 5), parsePickerDate("2026-12-05"))
        assertEquals(null, parsePickerDate("2026-13-40"))
        assertEquals(null, parsePickerDate(""))
        assertEquals(8 to 5, parsePickerTime("08:05"))
        assertEquals(null, parsePickerTime("8am"))
        assertEquals("08:05", pickerTime(8, 5))
        assertEquals("2026-01-09", pickerDate(2026, 1, 9))
    }
}
