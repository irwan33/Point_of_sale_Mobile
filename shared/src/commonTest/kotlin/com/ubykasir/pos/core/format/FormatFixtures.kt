// DIBUAT OTOMATIS oleh tools/fixtures/generate.mjs dari repo POS commit 13497b5. Jangan diedit manual.
package com.ubykasir.pos.core.format

internal object FormatFixtures {
    // zona, waktu ISO, formatDateTime, formatTime, formatDate
    val dates: List<List<String>> = listOf(
        listOf("Asia/Jakarta", "2026-12-21T07:30:00.000Z", "21 Des, 14.30", "14.30", "Senin, 21 Desember"),
        listOf("Asia/Jakarta", "2026-12-17T15:53:00Z", "17 Des, 22.53", "22.53", "Kamis, 17 Desember"),
        listOf("Asia/Jakarta", "2026-01-01T00:00:00Z", "01 Jan, 07.00", "07.00", "Kamis, 1 Januari"),
        listOf("Asia/Jakarta", "2026-12-31T16:59:59Z", "31 Des, 23.59", "23.59", "Kamis, 31 Desember"),
        listOf("Asia/Jakarta", "2026-12-31T17:00:00Z", "01 Jan, 00.00", "00.00", "Jumat, 1 Januari"),
        listOf("Asia/Jakarta", "2026-02-28T23:05:09Z", "01 Mar, 06.05", "06.05", "Minggu, 1 Maret"),
        listOf("Asia/Jakarta", "2026-03-09T03:04:05Z", "09 Mar, 10.04", "10.04", "Senin, 9 Maret"),
        listOf("Asia/Jakarta", "2026-05-15T12:00:00Z", "15 Mei, 19.00", "19.00", "Jumat, 15 Mei"),
        listOf("Asia/Jakarta", "2026-08-17T17:45:00Z", "18 Agu, 00.45", "00.45", "Selasa, 18 Agustus"),
        listOf("Asia/Jakarta", "2026-10-05T09:09:00Z", "05 Okt, 16.09", "16.09", "Senin, 5 Oktober"),
        listOf("Asia/Jakarta", "2026-06-30T23:59:59.999Z", "01 Jul, 06.59", "06.59", "Rabu, 1 Juli"),
        listOf("Asia/Jakarta", "2026-11-11T11:11:11Z", "11 Nov, 18.11", "18.11", "Rabu, 11 November"),
        listOf("Asia/Makassar", "2026-12-21T07:30:00.000Z", "21 Des, 15.30", "15.30", "Senin, 21 Desember"),
        listOf("Asia/Makassar", "2026-12-17T15:53:00Z", "17 Des, 23.53", "23.53", "Kamis, 17 Desember"),
        listOf("Asia/Makassar", "2026-01-01T00:00:00Z", "01 Jan, 08.00", "08.00", "Kamis, 1 Januari"),
        listOf("Asia/Makassar", "2026-12-31T16:59:59Z", "01 Jan, 00.59", "00.59", "Jumat, 1 Januari"),
        listOf("Asia/Makassar", "2026-12-31T17:00:00Z", "01 Jan, 01.00", "01.00", "Jumat, 1 Januari"),
        listOf("Asia/Makassar", "2026-02-28T23:05:09Z", "01 Mar, 07.05", "07.05", "Minggu, 1 Maret"),
        listOf("Asia/Makassar", "2026-03-09T03:04:05Z", "09 Mar, 11.04", "11.04", "Senin, 9 Maret"),
        listOf("Asia/Makassar", "2026-05-15T12:00:00Z", "15 Mei, 20.00", "20.00", "Jumat, 15 Mei"),
        listOf("Asia/Makassar", "2026-08-17T17:45:00Z", "18 Agu, 01.45", "01.45", "Selasa, 18 Agustus"),
        listOf("Asia/Makassar", "2026-10-05T09:09:00Z", "05 Okt, 17.09", "17.09", "Senin, 5 Oktober"),
        listOf("Asia/Makassar", "2026-06-30T23:59:59.999Z", "01 Jul, 07.59", "07.59", "Rabu, 1 Juli"),
        listOf("Asia/Makassar", "2026-11-11T11:11:11Z", "11 Nov, 19.11", "19.11", "Rabu, 11 November"),
        listOf("UTC", "2026-12-21T07:30:00.000Z", "21 Des, 07.30", "07.30", "Senin, 21 Desember"),
        listOf("UTC", "2026-12-17T15:53:00Z", "17 Des, 15.53", "15.53", "Kamis, 17 Desember"),
        listOf("UTC", "2026-01-01T00:00:00Z", "01 Jan, 00.00", "00.00", "Kamis, 1 Januari"),
        listOf("UTC", "2026-12-31T16:59:59Z", "31 Des, 16.59", "16.59", "Kamis, 31 Desember"),
        listOf("UTC", "2026-12-31T17:00:00Z", "31 Des, 17.00", "17.00", "Kamis, 31 Desember"),
        listOf("UTC", "2026-02-28T23:05:09Z", "28 Feb, 23.05", "23.05", "Sabtu, 28 Februari"),
        listOf("UTC", "2026-03-09T03:04:05Z", "09 Mar, 03.04", "03.04", "Senin, 9 Maret"),
        listOf("UTC", "2026-05-15T12:00:00Z", "15 Mei, 12.00", "12.00", "Jumat, 15 Mei"),
        listOf("UTC", "2026-08-17T17:45:00Z", "17 Agu, 17.45", "17.45", "Senin, 17 Agustus"),
        listOf("UTC", "2026-10-05T09:09:00Z", "05 Okt, 09.09", "09.09", "Senin, 5 Oktober"),
        listOf("UTC", "2026-06-30T23:59:59.999Z", "30 Jun, 23.59", "23.59", "Selasa, 30 Juni"),
        listOf("UTC", "2026-11-11T11:11:11Z", "11 Nov, 11.11", "11.11", "Rabu, 11 November"),
    )
    val initials: List<Pair<String, String>> = listOf(
        "Kopi Sore" to "KS",
        "kopi" to "K",
        "  Warung   Makan Bu Sri " to "WM",
        "" to "KS",
        "   " to "KS",
        "élan vital" to "ÉV",
        "a b c" to "AB",
    )
}
