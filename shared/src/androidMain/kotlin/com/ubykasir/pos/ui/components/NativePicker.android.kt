package com.ubykasir.pos.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus

@Composable
actual fun rememberNativePicker(): NativePicker {
    val context = LocalContext.current
    return remember(context) {
        object : NativePicker {
            override fun pickDate(initial: LocalDate, max: LocalDate?, onPick: (LocalDate) -> Unit) {
                val dialog = DatePickerDialog(context, { _, year, month, day -> onPick(LocalDate(year, month + 1, day)) }, initial.year, initial.month.number - 1, initial.day)
                // maxDate dalam milidetik: akhir hari `max` di zona perangkat.
                max?.let { dialog.datePicker.maxDate = it.plus(DatePeriod(days = 1)).atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds() - 1 }
                dialog.show()
            }

            override fun pickTime(hour: Int, minute: Int, onPick: (Int, Int) -> Unit) {
                TimePickerDialog(context, { _, h, m -> onPick(h, m) }, hour, minute, true).show()
            }
        }
    }
}
