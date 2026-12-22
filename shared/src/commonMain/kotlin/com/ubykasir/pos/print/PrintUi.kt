package com.ubykasir.pos.print

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.data.CategoryRef
import com.ubykasir.pos.ui.components.ButtonSize
import com.ubykasir.pos.ui.components.ButtonVariant
import com.ubykasir.pos.ui.components.PosInput
import com.ubykasir.pos.ui.components.ErrorState
import com.ubykasir.pos.ui.components.LoadingState
import com.ubykasir.pos.ui.components.PosButton
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.T
import com.ubykasir.pos.ui.theme.Lv
import org.koin.mp.KoinPlatform

@Composable
fun rememberPrintService(): PrintService = remember { KoinPlatform.getKoin().get() }

/** Baris "Printer: <nama> · Ganti" di popup cetak, beserta pemilih printernya. */
@Composable
fun PrinterRow(service: PrintService) {
    val state by service.state.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(12.dp)).background(Lv.soft).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            T("Printer Bluetooth", 10, Lv.muted)
            T(state.selected?.name ?: "Belum dipilih", 12, weight = FontWeight.SemiBold, maxLines = 1)
        }
        T(
            if (state.selected == null) "Pilih" else "Ganti", 12, Lv.action, FontWeight.SemiBold,
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = service::openPicker).padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    if (state.picking && state.pickingFor == null) PrinterPicker(service, state)
}

@Composable
private fun PrinterPicker(service: PrintService, state: PrintService.State) {
    PosModal(
        service::closePicker, title = "Pilih printer", maxWidth = 384.dp,
        footer = {
            PosButton("Tutup", service::closePicker, Modifier.weight(1f), variant = ButtonVariant.GHOST)
            PosButton("Muat ulang", service::refreshDevices, Modifier.weight(1f), enabled = !state.loading)
        },
    ) {
        when {
            state.loading -> LoadingState("Mencari printer...")
            state.error != null -> ErrorState(description = state.error, onRetry = service::refreshDevices)
            state.devices.isNullOrEmpty() -> T(service.pairHint, 12, Lv.muted, modifier = Modifier.padding(vertical = 16.dp))
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val current = state.pickingFor?.let { id -> state.kitchens.find { it.id == id }?.printer } ?: state.selected.takeIf { state.pickingFor == null }
                state.devices.forEach { device ->
                    val active = device.id == current?.id
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) Lv.accent else Lv.soft)
                            .clickable(role = Role.Button) { service.select(device) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        T(device.name, 13, weight = FontWeight.SemiBold, maxLines = 1)
                        T(device.id, 10, Lv.muted, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Printer dapur di Pengaturan > Struk: nama, perangkat Bluetooth, dan kategori yang dicetak. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KitchenPrinterSettings(service: PrintService, categories: List<CategoryRef>) {
    val state by service.state.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T("Saat Konfirmasi Order di Kasir, struk dicetak ke printer kasir dan item (tanpa harga) ke printer dapur sesuai kategori. Tersimpan di perangkat ini.", 11, Lv.muted)
        state.kitchens.forEach { kitchen ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lv.soft).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosInput(kitchen.name, { name -> service.updateKitchen(kitchen.id) { it.copy(name = name.take(30)) } }, Modifier.weight(1f), placeholder = "Nama, mis. Dapur minuman")
                    PosButton("Hapus", { service.removeKitchen(kitchen.id) }, size = ButtonSize.SM, variant = ButtonVariant.GHOST)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(kitchen.printer?.name ?: "Printer belum dipilih", 12, if (kitchen.printer == null) Lv.muted else Lv.ink, FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                    T(
                        if (kitchen.printer == null) "Pilih" else "Ganti", 12, Lv.action, FontWeight.SemiBold,
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { service.openPicker(kitchen.id) }.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (categories.isEmpty()) T("Belum ada kategori produk.", 11, Lv.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { category ->
                        val on = category.id in kitchen.categoryIds
                        T(
                            category.name, 11, if (on) Lv.action else Lv.ink, if (on) FontWeight.SemiBold else FontWeight.Normal,
                            Modifier.clip(CircleShape).background(if (on) Lv.accent else Lv.surface)
                                .toggleable(on, role = Role.Checkbox) { checked ->
                                    service.updateKitchen(kitchen.id) { k -> k.copy(categoryIds = if (checked) k.categoryIds + category.id else k.categoryIds - category.id) }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
        PosButton("+ Printer dapur", service::addKitchen, size = ButtonSize.SM, variant = ButtonVariant.SOFT)
    }
    if (state.picking && state.pickingFor != null) PrinterPicker(service, state)
}
