package app.sparebirds.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.sparebirds.core.Fmt
import app.sparebirds.design.SlotCategory
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.theme.SlotIcons
import app.sparebirds.ui.theme.SpareBirdsFonts
import app.sparebirds.ui.theme.Tint

// ---------------------------------------------------------------- shared modifiers

/** The mockup's soft card shadow (`--shadow`). */
fun Modifier.cardShadow(shape: Shape, elevation: Dp = 6.dp): Modifier =
    shadow(elevation, shape, clip = false, ambientColor = C.ink.copy(alpha = 0.10f), spotColor = C.ink.copy(alpha = 0.22f))

/** Inset 1px line like `box-shadow: inset 0 0 0 1px`. */
fun Modifier.borderInset(width: Dp, color: Color, radius: Dp): Modifier = border(width, color, RoundedCornerShape(radius))

fun Modifier.card(radius: Dp = 16.dp, padding: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return cardShadow(shape).background(C.surface, shape).clip(shape).padding(padding)
}

// ---------------------------------------------------------------- text helpers

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, size: Float = 13f, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, color = C.ink3, fontSize = size.sp, lineHeight = (size * 1.35f).sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** `.m-h3` / `.m-box h5`: small caps section label. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            Modifier.weight(1f),
            color = C.ink3,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.04.em, fontSize = 12.5.sp),
        )
        trailing?.invoke()
    }
}

@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Float = 14f, color: Color = C.board) {
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = size.sp, textDecoration = TextDecoration.Underline)
    }
}

// ---------------------------------------------------------------- buttons

enum class BtnStyle { Primary, Yellow, Ghost, OnBoard, Danger }

@Composable
fun SlotButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.Primary,
    icon: ImageVector? = null,
    small: Boolean = false,
    height: Dp = if (small) 36.dp else 50.dp,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val (bg, fg) = when (style) {
        BtnStyle.Primary -> C.board to Color.White
        BtnStyle.Yellow -> C.yellow to C.yellowInk
        BtnStyle.Ghost -> C.surface to C.ink
        BtnStyle.OnBoard -> Color.Transparent to Color.White
        BtnStyle.Danger -> C.surface to C.bad
    }
    val shape = RoundedCornerShape(if (small) 8.dp else 10.dp)
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = height)
            .clip(shape)
            .background(if (enabled) bg else bg.copy(alpha = 0.5f), shape)
            .then(
                when (style) {
                    BtnStyle.Ghost, BtnStyle.Danger -> Modifier.border(1.dp, C.line2, shape)
                    BtnStyle.OnBoard -> Modifier.border(1.5.dp, Color.White.copy(alpha = 0.45f), shape)
                    else -> Modifier
                }
            )
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (small) 14.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp)
            else if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = fg)
            Text(text, color = if (enabled) fg else fg.copy(alpha = 0.8f), fontWeight = FontWeight.SemiBold, fontSize = if (small) 14.sp else 16.sp, maxLines = 1)
        }
    }
}

/** Round icon button (Explore swipe actions, close, back) with a 48dp target. */
@Composable
fun IconTap(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = C.ink, size: Dp = 22.dp) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(size), tint = tint) }
}

// ---------------------------------------------------------------- chips, segments, tags

@Composable
fun SlotChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, dot: Color? = null, height: Dp = 34.dp) {
    val shape = RoundedCornerShape(999.dp)
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .height(height)
                .clip(shape)
                .background(if (selected) C.board else C.surface, shape)
                .then(if (selected) Modifier else Modifier.border(1.dp, C.line2, shape))
                .selectable(selected = selected, role = Role.Checkbox, onClick = onClick)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dot != null) {
                Box(
                    Modifier.size(9.dp)
                        .then(if (selected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(3.dp)) else Modifier)
                        .background(dot, RoundedCornerShape(3.dp))
                )
            }
            Text(text, color = if (selected) Color.White else C.ink2, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1)
        }
    }
}

/** `.seg`: a segmented control. Badges render as the small count pills. */
@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badges: List<Int?>? = null,
    height: Dp = 40.dp,
    groupLabel: String? = null,
) {
    Row(
        modifier
            .background(Tint.segTrack, RoundedCornerShape(10.dp))
            .padding(3.dp)
            .then(if (groupLabel != null) Modifier.semantics { contentDescription = groupLabel } else Modifier),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val bg by animateColorAsState(if (on) C.surface else Color.Transparent, label = "seg")
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = height)
                    .then(if (on) Modifier.shadow(1.5.dp, RoundedCornerShape(8.dp), spotColor = C.ink.copy(alpha = 0.3f)) else Modifier)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = if (on) C.board else C.ink2, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                badges?.getOrNull(i)?.let { n ->
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.heightIn(min = 19.dp).widthIn(min = 20.dp)
                            .background(if (on) C.board else Tint.segBadge, RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("$n", fontSize = 12.sp, lineHeight = 12.sp, color = if (on) Color.White else C.ink2, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

enum class TagKind { Ok, Warn, Muted, Biz, Bad }

@Composable
fun Tag(text: String, kind: TagKind, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val (bg, fg) = when (kind) {
        TagKind.Ok -> C.okBg to C.ok
        TagKind.Warn -> C.warnBg to C.warn
        TagKind.Muted -> Tint.muted to C.ink2
        TagKind.Biz -> C.bizBg to C.board
        TagKind.Bad -> Color(0xFFFDE8E6) to C.bad
    }
    Row(
        modifier.background(bg, RoundedCornerShape(999.dp)).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(14.dp), tint = fg)
        Text(text, color = fg, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ---------------------------------------------------------------- avatar

private val avatarPalette = listOf(SlotCategory.EVENTS, SlotCategory.TUITION, SlotCategory.REMOTE, SlotCategory.PROMO)

@Composable
fun Avatar(name: String, seed: String?, modifier: Modifier = Modifier, square: Boolean = false, size: Dp = 36.dp, ring: Color? = null) {
    val cat = avatarPalette[((seed ?: name).hashCode() and 0x7fffffff) % avatarPalette.size]
    val shape = if (square) RoundedCornerShape(size / 4) else CircleShape
    Box(
        modifier
            .size(size)
            .then(if (ring != null) Modifier.border(3.dp, ring, shape).padding(3.dp) else Modifier)
            .background(cat.fill, shape)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Text(Fmt.initials(name), color = cat.text, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp, lineHeight = (size.value * 0.38f).sp)
    }
}

// ---------------------------------------------------------------- toggles

/** `.toggle` switch (42×24 visual inside a 48dp target). */
@Composable
fun SlotSwitch(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val track by animateColorAsState(if (checked) C.ok else C.line2, label = "track")
    val x by animateDpAsState(if (checked) 18.dp else 0.dp, label = "knob")
    Box(
        modifier
            .size(48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(42.dp, 24.dp).background(track, RoundedCornerShape(999.dp))) {
            Box(
                Modifier.padding(3.dp).offset { IntOffset(x.roundToPx(), 0) }.size(18.dp)
                    .shadow(1.dp, CircleShape).background(Color.White, CircleShape)
            )
        }
    }
}

/** `.check` card: the "I'm a business" checkbox. */
@Composable
fun CheckCard(checked: Boolean, title: String, subtitle: String, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (checked) Tint.checkOn else C.surface, shape)
            .border(if (checked) 2.dp else 1.dp, if (checked) C.board else C.line2, shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
            .padding(if (compact) 12.dp else 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.padding(top = 1.dp).size(22.dp)
                .background(if (checked) C.board else Color.Transparent, RoundedCornerShape(6.dp))
                .then(if (checked) Modifier else Modifier.border(2.dp, C.line2, RoundedCornerShape(6.dp))),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(SlotIcons.checkBold, null, Modifier.size(15.dp), tint = Color.White) }
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, color = C.ink)
            Text(subtitle, color = C.ink3, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

// ---------------------------------------------------------------- inputs

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(bottom = 6.dp), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.ink)
}

/** `.input`: 46dp field with a 1px line that turns board-blue with a soft ring on focus. */
@Composable
fun SlotTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    singleLine: Boolean = true,
    minHeight: Dp = 46.dp,
    error: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) FieldLabel(label)
        val shape = RoundedCornerShape(10.dp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(fontFamily = SpareBirdsFonts.hind, fontSize = 16.sp, color = C.ink),
            cursorBrush = SolidColor(C.board),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .border(3.dp, if (focused) FocusRing else Color.Transparent, RoundedCornerShape(12.dp)).padding(2.dp)
                .heightIn(min = minHeight)
                .background(C.surface, shape)
                .border(1.dp, if (error != null) C.bad else if (focused) C.board else C.line2, shape)
                .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
            decorationBox = { inner ->
                Row(Modifier.heightIn(min = minHeight).padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 12.dp), verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
                    if (prefix != null) Text(prefix, color = C.ink, fontSize = 16.sp, modifier = Modifier.padding(end = 2.dp))
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, color = C.ink3, fontSize = 16.sp)
                        inner()
                    }
                }
            },
        )
        if (error != null) Text(error, color = C.bad, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

private val FocusRing = Color(0x2E2756D0)

/** Read-only field that opens a picker (date / time). */
@Composable
fun PickerField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        FieldLabel(label)
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape).background(C.surface, shape).border(1.dp, C.line2, shape)
                .clickable(role = Role.Button, onClickLabel = "Change $label", onClick = onClick)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Text(value, fontSize = 16.sp, color = C.ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** `.phonein`: +91 prefix with the national number. */
@Composable
fun PhoneInput(digits: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "Your mobile number") {
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .border(3.dp, Color(0x242756D0), RoundedCornerShape(12.dp))
            .padding(2.dp)
            .height(50.dp)
            .clip(shape)
            .background(C.surface)
            .border(1.5.dp, if (focused) C.board else C.board.copy(alpha = 0.85f), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.fillMaxHeight().background(Color(0xFFF3F5FA)).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text("+91", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.ink)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(C.line))
        BasicTextField(
            value = Fmt.phoneDisplay(digits),
            onValueChange = { v -> onChange(v.filter(Char::isDigit).take(10)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            textStyle = TextStyle(fontFamily = SpareBirdsFonts.hind, fontWeight = FontWeight.Medium, fontSize = 16.sp, letterSpacing = 0.02.em, color = C.ink),
            cursorBrush = SolidColor(C.board),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp).onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = "Mobile number" },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (digits.isEmpty()) Text(placeholder, color = C.ink3, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                    inner()
                }
            },
        )
    }
}


/** `.stepper`: − n + */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, min: Int, max: Int, label: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.height(48.dp).clip(shape).background(C.surface).border(1.dp, C.line2, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clickable(enabled = value > min, role = Role.Button) { onChange(value - 1) }.semantics { contentDescription = "Fewer $label" }, contentAlignment = Alignment.Center) {
            Text("−", fontSize = 20.sp, color = C.board)
        }
        Text("$value", Modifier.widthIn(min = 30.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Box(Modifier.size(48.dp).clickable(enabled = value < max, role = Role.Button) { onChange(value + 1) }.semantics { contentDescription = "More $label" }, contentAlignment = Alignment.Center) {
            Text("+", fontSize = 20.sp, color = C.board)
        }
    }
}

// ---------------------------------------------------------------- containers

@Composable
fun MBox(modifier: Modifier = Modifier, padding: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().card(16.dp, padding), content = content)
}

@Composable
fun Notice(text: String, modifier: Modifier = Modifier, info: Boolean = true, icon: ImageVector = SlotIcons.alert, action: Pair<String, () -> Unit>? = null) {
    val fg = if (info) C.board else C.warn
    Row(
        modifier.fillMaxWidth().background(if (info) Tint.info else C.warnBg, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = fg)
        Text(text, Modifier.weight(1f), color = fg, fontSize = 14.sp, lineHeight = 19.sp)
        if (action != null) LinkText(action.first, action.second, color = fg)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, icon: ImageVector = SlotIcons.cal, action: Pair<String, () -> Unit>? = null) {
    Column(modifier.fillMaxWidth().card(16.dp, 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).background(Tint.info, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = C.board)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, color = C.ink2, fontSize = 14.5.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            SlotButton(action.first, action.second, small = true)
        }
    }
}

@Composable
fun OrDivider(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).height(1.dp).background(C.line))
        Text("or", color = C.ink3, fontSize = 13.sp)
        Box(Modifier.weight(1f).height(1.dp).background(C.line))
    }
}

/** Four-colour ring, drawn rather than shipped as a bitmap. */
@Composable
fun GoogleMark(modifier: Modifier = Modifier) {
    val colors = listOf(Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853), Color(0xFF4285F4))
    Canvas(modifier.size(18.dp)) {
        val stroke = size.minDimension * 0.25f
        val inset = stroke / 2
        colors.forEachIndexed { i, c ->
            drawArc(c, startAngle = -90f + i * 90f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
        }
    }
}

@Composable
fun GoogleButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(shape).background(C.surface).border(1.dp, C.line2, shape)
            .clickable(enabled = !loading, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else GoogleMark()
        Spacer(Modifier.width(10.dp))
        Text("Continue with Google", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.ink)
    }
}

/** `.meta` row: icon + text in secondary ink. */
@Composable
fun MetaItem(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = C.ink3)
        Text(text, color = C.ink2, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** `.setrow` settings line. */
@Composable
fun SettingRow(icon: ImageVector, title: String, value: String? = null, onClick: (() -> Unit)? = null, divider: Boolean = true, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = C.ink3)
            Text(title, Modifier.weight(1f), fontSize = 15.sp, color = C.ink)
            if (value != null) Text(value, color = C.ink3, fontSize = 14.sp, maxLines = 1)
            if (trailing != null) trailing() else if (onClick != null) Icon(SlotIcons.chev, null, Modifier.size(16.dp), tint = C.ink3)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}

@Composable
fun ProvideInk(color: Color, content: @Composable () -> Unit) = CompositionLocalProvider(LocalContentColor provides color, content = content)
