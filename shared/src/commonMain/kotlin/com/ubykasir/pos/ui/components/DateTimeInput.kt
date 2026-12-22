package com.ubykasir.pos.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.ubykasir.pos.core.format.parsePickerDate
import com.ubykasir.pos.core.format.parsePickerTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Pemilih tanggal/jam bawaan sistem: DatePickerDialog/TimePickerDialog di Android, UIDatePicker di iOS. */
interface NativePicker {
    fun pickDate(initial: LocalDate, max: LocalDate?, onPick: (LocalDate) -> Unit)
    fun pickTime(hour: Int, minute: Int, onPick: (hour: Int, minute: Int) -> Unit)
}

@Composable
expect fun rememberNativePicker(): NativePicker

fun todayLocal(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

/** Tampilan kolom input; ketukan membuka pemilih sistem (keyboard tidak muncul). */
@Composable
private fun PickerField(value: String, placeholder: String, enabled: Boolean, label: String, modifier: Modifier, onOpen: () -> Unit) {
    Box(modifier) {
        PosInput(value, {}, Modifier.fillMaxWidth(), placeholder = placeholder, enabled = enabled)
        if (enabled) Box(Modifier.matchParentSize().clickable(role = Role.Button, onClickLabel = label, onClick = onOpen))
    }
}

/** `<input type="date">`: nilai YYYY-MM-DD; `max` sama dengan atribut max di web. */
@Composable
fun DateInput(value: String, onChange: (String) -> Unit, max: LocalDate? = null, modifier: Modifier = Modifier.fillMaxWidth(), placeholder: String = "Pilih tanggal") {
    val picker = rememberNativePicker()
    // Tampilan "1 Des 2026"; nilai yang disimpan tetap YYYY-MM-DD.
    PickerField(com.ubykasir.pos.core.format.formatDisplayDate(value), placeholder, true, "Pilih tanggal", modifier) {
        picker.pickDate(parsePickerDate(value) ?: todayLocal(), max) { onChange(it.toString()) }
    }
}

/** `<input type="time">`: nilai HH:MM, 24 jam. */
@Composable
fun TimeInput(value: String, onChange: (String) -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), placeholder: String = "") {
    val picker = rememberNativePicker()
    PickerField(value, placeholder, enabled, "Pilih jam", modifier) {
        val (hour, minute) = parsePickerTime(value) ?: (8 to 0)
        picker.pickTime(hour, minute) { h, m -> onChange(com.ubykasir.pos.core.format.pickerTime(h, m)) }
    }
}
