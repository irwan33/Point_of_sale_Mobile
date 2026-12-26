package com.ubykasir.pos.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.ubykasir.pos.core.format.initials
import com.ubykasir.pos.ui.theme.Lv
import com.ubykasir.pos.ui.theme.fs

// Bayangan Tailwind web: shadow-soft dan shadow-lift.
fun Modifier.softShadow(shape: Shape) = dropShadow(shape, Shadow(radius = 30.dp, color = Color(0x384C3EA0), spread = (-14).dp, offset = DpOffset(0.dp, 10.dp)))
fun Modifier.liftShadow(shape: Shape) = dropShadow(shape, Shadow(radius = 18.dp, color = Color(0x8C7464D8), spread = (-8).dp, offset = DpOffset(0.dp, 8.dp)))

@Composable
fun T(
    text: String,
    size: Int = 11,
    color: Color = Lv.ink,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    lineHeight: Float = 1.4f,
    textDecoration: androidx.compose.ui.text.style.TextDecoration? = null,
) {
    val sizeSp = fs(size)
    Text(
        text, modifier = modifier, color = color, fontSize = sizeSp, fontWeight = weight, textAlign = align,
        maxLines = maxLines, overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        letterSpacing = letterSpacing, lineHeight = sizeSp * lineHeight, textDecoration = textDecoration,
    )
}

/** ACCENT = tombol hijau halaman auth (ACCENT_BUTTON di code-step.tsx). */
enum class ButtonVariant { DEFAULT, DARK, DANGER, GHOST, SOFT, SUCCESS, ACCENT }
enum class ButtonSize(val height: Dp, val padding: Dp, val text: Int) { SM(30.dp, 12.dp, 10), MD(38.dp, 16.dp, 11), ICON(30.dp, 0.dp, 12) }

/** packages/ui Button: rounded-full, gradasi ungu untuk `dark`, abu-abu saat nonaktif. */
@Composable
fun PosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.DEFAULT,
    size: ButtonSize = ButtonSize.MD,
    enabled: Boolean = true,
    height: Dp = size.height,
    textSize: Int = size.text,
    textColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val shape = CircleShape
    val (background, content, border) = when {
        !enabled && variant == ButtonVariant.ACCENT -> Triple<Brush, Color, Color?>(SolidColor(Color(0xFFE2E2E2)), Color(0xFF9A9A9A), null)
        !enabled -> Triple(SolidColor(Color(0xFFEBE8F5)), Color(0xFFA5A1BB), null)
        variant == ButtonVariant.ACCENT -> Triple(SolidColor(Lv.authGreen), Color.White, null)
        variant == ButtonVariant.DEFAULT -> Triple(SolidColor(Lv.surface), Lv.actionText, Lv.line)
        variant == ButtonVariant.DARK -> Triple(Lv.actionGradient, Color.White, null)
        variant == ButtonVariant.DANGER -> Triple(SolidColor(Lv.surface), Lv.out, Lv.line)
        variant == ButtonVariant.GHOST -> Triple(SolidColor(Color.Transparent), Lv.muted, null)
        variant == ButtonVariant.SOFT -> Triple(SolidColor(Color(0xFFD9D3FB)), Lv.actionText, null)
        else -> Triple(SolidColor(Color(0xFF127A5C)), Color.White, null)
    }
    val shadow = when {
        !enabled -> Modifier
        variant == ButtonVariant.DARK || variant == ButtonVariant.ACCENT -> Modifier.liftShadow(shape)
        variant == ButtonVariant.DEFAULT || variant == ButtonVariant.DANGER -> Modifier.softShadow(shape)
        else -> Modifier
    }
    Row(
        modifier
            .then(shadow)
            .heightIn(min = height)
            .clip(shape)
            .background(background)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = size.padding),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        T(text, textSize, if (enabled) textColor ?: content else content, FontWeight.SemiBold, maxLines = 1)
    }
}

enum class BadgeTone(val bg: Color, val fg: Color, val border: Color?) {
    DEFAULT(Lv.surface, Lv.muted, Lv.line),
    OK(Color(0xFFE3F4EA), Lv.ok, null),
    LOW(Color(0xFFFDF0D6), Lv.low, null),
    OUT(Color(0xFFFBE4E9), Lv.out, null),
    DARK(Lv.action, Color.White, null),
    MUTED(Lv.accent, Color(0xFF5B4FB8), null),
}

@Composable
fun Badge(text: String, tone: BadgeTone = BadgeTone.DEFAULT, modifier: Modifier = Modifier, maxLines: Int = 1) {
    Box(
        modifier
            .clip(CircleShape)
            .background(tone.bg)
            .then(if (tone.border != null) Modifier.border(1.dp, tone.border, CircleShape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) { T(text, 9, tone.fg, FontWeight.Bold, maxLines = maxLines, lineHeight = 1f) }
}

private val CardShape = RoundedCornerShape(16.dp)

@Composable
fun PosCard(modifier: Modifier = Modifier, padding: Dp = 0.dp, shape: Shape = CardShape, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.softShadow(shape).clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape).padding(padding),
        content = content,
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    PosCard(modifier, padding = 14.dp) {
        if (title != null || description != null || action != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    title?.let { T(it, 12, weight = FontWeight.Bold) }
                    description?.let { T(it, 10, Lv.muted, modifier = Modifier.padding(top = 2.dp)) }
                }
                action?.invoke()
            }
        }
        content()
    }
}

@Composable
fun Field(label: String? = null, hint: String? = null, error: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        label?.let { T(it, 10, Lv.muted, FontWeight.SemiBold, Modifier.padding(bottom = 4.dp)) }
        content()
        if (!error.isNullOrEmpty()) T(error, 10, Lv.out, modifier = Modifier.padding(top = 4.dp))
        else hint?.let { T(it, 10, Lv.faint, modifier = Modifier.padding(top = 4.dp)) }
    }
}

/** Input/Select/Textarea dasar: min-h 38, rounded-xl, garis aksi dan cincin saat fokus. */
@Composable
fun PosInput(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    height: Dp = 38.dp,
    textSize: Int = 11,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    isError: Boolean = false,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    borderColor: Color? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    label: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = singleLine,
        interactionSource = interaction,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = TextStyle(color = Lv.ink, fontSize = fs(textSize), letterSpacing = letterSpacing),
        cursorBrush = SolidColor(Lv.action),
        modifier = modifier
            .fillMaxWidth()
            .then(if (focused) Modifier.border(4.dp, Color(0xFFE4DFFB), RoundedCornerShape(14.dp)).padding(2.dp) else Modifier.padding(2.dp))
            .defaultMinSize(minHeight = height)
            .semantics { if (label != null) contentDescription = label },
        decorationBox = { inner ->
            Row(
                Modifier
                    .clip(shape)
                    .background(if (enabled) Lv.surface else Lv.soft)
                    .border(1.dp, borderColor ?: if (focused) Lv.action else if (isError) Lv.out else Lv.line, shape)
                    .heightIn(min = height - 4.dp)
                    .padding(start = 12.dp, end = if (trailing != null) 0.dp else 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) T(placeholder, textSize, Lv.faint, maxLines = 1, letterSpacing = letterSpacing)
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}

/** password-input.tsx: tombol tampilkan/sembunyikan. */
@Composable
fun PasswordInput(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, height: Dp = 38.dp, isError: Boolean = false, label: String = "Password") {
    var visible by remember { mutableStateOf(false) }
    PosInput(
        value, onChange, modifier, height = height, isError = isError, keyboardType = KeyboardType.Password, label = label,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            Box(
                Modifier.width(40.dp).clickable(role = Role.Button) { visible = !visible }
                    .semantics { contentDescription = if (visible) "Sembunyikan password" else "Tampilkan password" },
                contentAlignment = Alignment.Center,
            ) { LineIcon(if (visible) LineIcons.eyeOff else LineIcons.eye, Lv.muted) }
        },
    )
}

@Composable
fun Spinner(size: Dp = 16.dp) {
    val rotation by rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart))
    Canvas(Modifier.size(size).rotate(rotation).semantics { contentDescription = "Memuat" }) {
        val stroke = Stroke(2.dp.toPx())
        drawArc(Lv.line, 0f, 360f, false, style = stroke)
        drawArc(Lv.action, -90f, 90f, false, style = stroke)
    }
}

@Composable
fun LoadingState(label: String = "Memuat data...") {
    Row(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Spinner()
        T(label, 11, Lv.muted)
    }
}

@Composable
fun ErrorState(title: String = "Gagal memuat data", description: String? = null, onRetry: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color(0xFFFDF3F5)).border(1.dp, Color(0xFFF3D3DA), shape).padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        T(title, 12, Lv.out, FontWeight.Bold, align = TextAlign.Center)
        description?.let { T(it, 11, Color(0xFF8C5A5A), modifier = Modifier.padding(top = 4.dp), align = TextAlign.Center) }
        if (onRetry != null) PosButton("Coba lagi", onRetry, Modifier.padding(top = 12.dp), size = ButtonSize.SM)
    }
}

@Composable
fun EmptyState(title: String? = null, description: String? = null, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        title?.let { T(it, 12, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp), align = TextAlign.Center) }
        description?.let { T(it, 11, Lv.muted, align = TextAlign.Center, lineHeight = 1.625f) }
        action?.let { Box(Modifier.padding(top = 12.dp)) { it() } }
    }
}

const val PIN_LENGTH = 4
private val PIN_KEYS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")

/** pin-pad.tsx: titik PIN dan papan angka; PIN hanya di state pemanggil. */
@Composable
fun PinPad(value: String, onChange: (String) -> Unit, onComplete: (String) -> Unit, enabled: Boolean = true) {
    fun press(key: String) {
        if (!enabled) return
        if (key == "⌫") {
            onChange(value.dropLast(1))
            return
        }
        if (value.length >= PIN_LENGTH) return
        val next = value + key
        onChange(next)
        if (next.length == PIN_LENGTH) onComplete(next)
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.padding(bottom = 12.dp).semantics { contentDescription = "${value.length} dari $PIN_LENGTH digit PIN" },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(PIN_LENGTH) { index ->
                val filled = index < value.length
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (filled) Lv.action else Color.Transparent).border(1.dp, if (filled) Lv.action else Color(0xFFBBBBBB), CircleShape))
            }
        }
        Column(Modifier.widthIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PIN_KEYS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val shape = RoundedCornerShape(12.dp)
                            Box(
                                Modifier.weight(1f).height(50.dp).softShadow(shape).clip(shape).background(Lv.surface)
                                    .border(1.dp, Lv.line, shape)
                                    .clickable(enabled = enabled, role = Role.Button) { press(key) }
                                    .then(if (key == "⌫") Modifier.semantics { contentDescription = "Hapus digit" } else Modifier),
                                contentAlignment = Alignment.Center,
                            ) { T(key, 16, if (enabled) Lv.ink else Lv.ink.copy(alpha = 0.4f), FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
    }
}

/** Logo bulat/kotak: gambar bila ada, selain itu inisial di atas gradasi ungu. */
@Composable
fun LogoMark(name: String, logoUrl: String?, size: Dp, shape: Shape, textSize: Int, gradient: Brush = Lv.actionGradient, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).liftShadow(shape).clip(shape).background(gradient),
        contentAlignment = Alignment.Center,
    ) {
        if (!logoUrl.isNullOrEmpty()) {
            AsyncImage(logoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            T(initials(name), textSize, Color.White, FontWeight.Bold)
        }
    }
}

/** Modal packages/ui: kartu putih rounded-24 di tengah, atau lembar dari bawah di ponsel. */
@Composable
fun PosModal(
    onClose: () -> Unit,
    title: String? = null,
    description: String? = null,
    maxWidth: Dp = 448.dp,
    bottomSheet: Boolean = false,
    closeOnBackdrop: Boolean = true,
    padding: PaddingValues = PaddingValues(20.dp),
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = closeOnBackdrop)) {
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, enabled = closeOnBackdrop, onClick = onClose)
                .padding(if (bottomSheet) 0.dp else 16.dp),
            contentAlignment = if (bottomSheet) Alignment.BottomCenter else Alignment.Center,
        ) {
            val shape = if (bottomSheet) RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) else RoundedCornerShape(24.dp)
            Column(
                Modifier.widthIn(max = maxWidth).fillMaxWidth()
                    .dropShadow(shape, Shadow(radius = 60.dp, color = Color(0x593C2E8C), spread = (-20).dp, offset = DpOffset(0.dp, 24.dp)))
                    .clip(shape).background(Lv.surface).border(1.dp, Lv.line, shape)
                    .clickable(interactionSource = null, indication = null) {}
                    .verticalScroll(rememberScrollState())
                    .padding(padding),
            ) {
                if (bottomSheet) Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp).size(48.dp, 6.dp).clip(CircleShape).background(Lv.line))
                if (title != null || description != null) {
                    Column(Modifier.padding(bottom = 16.dp)) {
                        title?.let { T(it, 17, weight = FontWeight.Bold) }
                        description?.let { T(it, 11, Lv.muted, modifier = Modifier.padding(top = 4.dp), lineHeight = 1.625f) }
                    }
                }
                content()
                footer?.let { Row(Modifier.padding(top = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = it) }
            }
        }
    }
}

data class TabItem(val value: String, val label: String, val count: Int? = null)

/** Tabs packages/ui varian pill (kapsul putih) dan underline. */
@Composable
fun PillTabs(items: List<TabItem>, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.softShadow(CircleShape).clip(CircleShape).background(Lv.surface).horizontalScroll(rememberScrollState()).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            val active = item.value == value
            Row(
                Modifier.clip(CircleShape).background(if (active) Lv.actionGradient else SolidColor(Color.Transparent))
                    .clickable(role = Role.Tab) { onChange(item.value) }.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T(item.label, 11, if (active) Color.White else Lv.muted, if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                item.count?.let { T(" $it", 9, if (active) Color.White.copy(alpha = 0.7f) else Lv.muted.copy(alpha = 0.7f)) }
            }
        }
    }
}

@Composable
fun UnderlineTabs(items: List<TabItem>, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items.forEach { item ->
                val active = item.value == value
                Column(Modifier.clickable(role = Role.Tab) { onChange(item.value) }) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(item.label, 11, if (active) Lv.ink else Lv.muted, if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                        if ((item.count ?: 0) > 0) {
                            Box(Modifier.clip(CircleShape).background(Lv.out).padding(horizontal = 6.dp, vertical = 2.dp)) { T("${item.count}", 9, Color.White, FontWeight.Bold) }
                        }
                    }
                    Box(Modifier.matchParentWidth().height(2.dp).background(if (active) Lv.action else Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lv.line))
    }
}

private fun Modifier.matchParentWidth() = this.then(Modifier.fillMaxWidth())

/** Switch packages/ui: 30x17, ungu saat aktif. `label` tampil di kanan; `ariaLabel` (aria-label web) hanya untuk pembaca layar. */
@Composable
fun PosSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String? = null, enabled: Boolean = true, ariaLabel: String? = null) {
    Row(
        Modifier.clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }.semantics { (ariaLabel ?: label)?.let { contentDescription = it } },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp, 17.dp).clip(CircleShape).background((if (checked) Lv.action else Color(0xFFDCD6F2)).copy(alpha = if (enabled) 1f else 0.4f)).padding(2.dp), contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(13.dp).clip(CircleShape).background(Color.White))
        }
        label?.let { T(it, 11) }
    }
}

/** Pembungkus konten yang bisa digulir dengan padding halaman shell. */
@Composable
fun ScrollPage(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(12.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}


/** `<Select>` web: kotak input dengan daftar pilihan (nilai to label). */
@Composable
fun SelectField(value: String, onChange: (String) -> Unit, options: List<Pair<String, String>>, modifier: Modifier = Modifier, height: Dp = 38.dp, label: String? = null) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(2.dp).heightIn(min = height - 4.dp).clip(shape).background(Lv.surface).border(1.dp, if (open) Lv.action else Lv.line, shape)
                .clickable(role = Role.DropdownList) { open = true }.padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics { label?.let { contentDescription = it } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            T(options.firstOrNull { it.first == value }?.second ?: value, 11, modifier = Modifier.weight(1f), maxLines = 1)
            T("▾", 11, Lv.muted, modifier = Modifier.padding(start = 6.dp))
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = Lv.surface) {
            options.forEach { (optionValue, optionLabel) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { T(optionLabel, 11, if (optionValue == value) Lv.action else Lv.ink, if (optionValue == value) FontWeight.SemiBold else FontWeight.Normal) },
                    onClick = {
                        open = false
                        onChange(optionValue)
                    },
                )
            }
        }
    }
}

/** PageHeader packages/ui: judul 26px, deskripsi 13px, aksi di kanan. */
@Composable
fun PageHeader(title: String, description: String? = null, modifier: Modifier = Modifier, actions: (@Composable RowScope.() -> Unit)? = null) {
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.padding(end = 12.dp)) {
            T(title, 26, weight = FontWeight.Bold, letterSpacing = androidx.compose.ui.unit.TextUnit(-0.025f, androidx.compose.ui.unit.TextUnitType.Em))
            description?.let { T(it, 13, Lv.muted, modifier = Modifier.padding(top = 2.dp)) }
        }
        actions?.let { androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically, content = it) }
    }
}

/** Table/Th/Td @pos/ui dengan sel bebas (tombol, badge). `right` meratakan kolom ke kanan. */
@Composable
// widths: lebar tetap per kolom (null = pakai weight), untuk kolom tombol yang tidak boleh terpotong di layar sempit.
fun DataTable(headers: List<Pair<String, Boolean>>, weights: List<Float>, rows: Int, widths: List<Dp?> = emptyList(), cell: @Composable (row: Int, column: Int) -> Unit) {
    fun RowScope.size(index: Int) = widths.getOrNull(index)?.let { Modifier.width(it) } ?: Modifier.weight(weights[index])
    val line = Modifier.drawBehind { drawLine(Lv.line, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx()) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().then(line)) {
            headers.forEachIndexed { index, (label, right) ->
                T(label, 10, Lv.muted, FontWeight.SemiBold, size(index).padding(8.dp), align = if (right) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start, maxLines = 1)
            }
        }
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth().then(line), verticalAlignment = Alignment.CenterVertically) {
                headers.forEachIndexed { index, (_, right) ->
                    Box(size(index).padding(8.dp), contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart) { cell(row, index) }
                }
            }
        }
    }
}
