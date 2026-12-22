package com.ubykasir.pos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** `<Input type="number">` selebar kolom. */
@Composable
fun NumberInput(value: String, onChange: (String) -> Unit, placeholder: String = "") =
    PosInput(value, onChange, Modifier.fillMaxWidth(), placeholder = placeholder, keyboardType = KeyboardType.Decimal)

@Composable
fun TextInput(value: String, onChange: (String) -> Unit, placeholder: String = "") = PosInput(value, onChange, Modifier.fillMaxWidth(), placeholder = placeholder)

/** `grid grid-cols-2 gap-2`. `alignBottom`: input tetap sebaris walau label kiri turun baris di layar sempit. */
@Composable
fun TwoColumns(left: @Composable () -> Unit, right: @Composable () -> Unit, alignBottom: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = if (alignBottom) androidx.compose.ui.Alignment.Bottom else androidx.compose.ui.Alignment.Top) {
        Column(Modifier.weight(1f)) { left() }
        Column(Modifier.weight(1f)) { right() }
    }
}

/** Footer modal web: Batal (ghost) dan tombol simpan, masing-masing flex-1. */
@Composable
fun RowScope.ModalActions(onCancel: () -> Unit, onSave: () -> Unit, saveText: String = "Simpan", enabled: Boolean = true, danger: Boolean = false) {
    PosButton("Batal", onCancel, Modifier.weight(1f), variant = ButtonVariant.GHOST)
    PosButton(saveText, onSave, Modifier.weight(1f), variant = if (danger) ButtonVariant.DANGER else ButtonVariant.DARK, enabled = enabled)
}
