package com.ubykasir.pos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.model.Domain
import com.ubykasir.pos.data.StaffDto
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs

/** feature-notice.tsx: fitur tidak ada di paket; Pemilik mendapat tautan Upgrade paket ke halaman Tagihan web. */
@Composable
fun FeatureNotice(staff: StaffDto, feature: String, compact: Boolean = false) {
    val text = "Fitur ${Domain.FEATURE_LABELS[feature]} tersedia di paket yang lebih tinggi."
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val store = com.ubykasir.pos.ui.shell.LocalStoreSlug.current
    fun upgrade() = uri.openUri(com.ubykasir.pos.ui.shell.webUrl(store, "/app/billing"))
    if (compact) {
        Text(
            buildAnnotatedString {
                append(text)
                if (staff.role == "OWNER") {
                    append(" ")
                    pushStyle(SpanStyle(color = Lv.ink, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline))
                    append("Upgrade paket")
                    pop()
                }
            },
            Modifier.padding(bottom = 8.dp).then(if (staff.role == "OWNER") Modifier.clickable { upgrade() } else Modifier),
            Lv.muted, fontSize = fs(10), lineHeight = fs(10) * 1.375f,
        )
    } else {
        val shape = RoundedCornerShape(8.dp)
        Row(
            Modifier.padding(bottom = 12.dp).fillMaxWidth().clip(shape).background(Lv.soft).border(1.dp, Lv.line, shape).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            T(text, 10, Lv.muted, modifier = Modifier.weight(1f))
            if (staff.role == "OWNER") PosButton("Upgrade paket", ::upgrade, size = ButtonSize.SM, variant = ButtonVariant.GHOST)
        }
    }
}

