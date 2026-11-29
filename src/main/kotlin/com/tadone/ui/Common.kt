package com.tadone.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** Primary action: a raised clay pill. Amber by default (amber means "do this now"). */
@Composable
fun ClayButton(
    text: String, icon: ImageVector? = null, color: Color = Tone.now, fg: Color = Tone.onNow,
    modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit,
) {
    Row(
        modifier.alpha(if (enabled) 1f else .45f).clay(color, 50.dp, if (enabled) 5.dp else 0.dp)
            .then(if (enabled) Modifier.pressable(onClick) else Modifier).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Secondary action: flat, outlined, tints on hover. */
@Composable
fun SoftButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = Tone.ink, onClick: () -> Unit) {
    Row(
        modifier.alpha(if (enabled) 1f else .45f).background(Tone.raised, RoundedCornerShape(50)).border(1.dp, Tone.line, RoundedCornerShape(50))
            .hoverTint(50.dp).then(if (enabled) Modifier.pressable(onClick) else Modifier).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, color = tint, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Text-only action. */
@Composable
fun QuietButton(text: String, icon: ImageVector? = null, color: Color = Tone.inkSoft, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.hoverTint(50.dp).pressable(onClick).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** Round icon button with a hover disc and a tooltip. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconAction(icon: ImageVector, label: String, tint: Color = Tone.inkSoft, size: Int = 36, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TooltipArea(
        tooltip = {
            Text(label, color = Tone.onBark, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.background(Tone.bark, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
        },
        delayMillis = 550, tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(4.dp, 18.dp)), modifier = modifier,
    ) {
        Box(Modifier.size(size.dp).hoverTint(50.dp).pressable(onClick), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = tint, modifier = Modifier.size((size * .55f).dp))
        }
    }
}

/** Text input in a soft well; the edge turns amber while focused. */
@Composable
fun ClayField(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, secret: Boolean = false, minLines: Int = 1, onDone: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
    focus: FocusRequester? = null, textStyle: TextStyle? = null, radius: Int = 14,
) {
    var focused by remember { mutableStateOf(false) }
    val edge by animateColorAsState(if (focused) Tone.now.copy(.85f) else Tone.line)
    val style = (textStyle ?: MaterialTheme.typography.bodyMedium).copy(color = Tone.ink)
    Row(modifier.well(radius.dp, edge).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
        leading?.let { it(); Spacer(Modifier.width(10.dp)) }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = Tone.inkFaint, style = style.copy(color = Tone.inkFaint), maxLines = if (singleLine) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value, onChange,
                singleLine = singleLine, minLines = minLines, textStyle = style,
                cursorBrush = SolidColor(Tone.now),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
                modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent {
                        if (onDone != null && it.type == KeyEventType.KeyDown && it.key == Key.Enter && !it.isShiftPressed) { onDone(); true } else false
                    },
            )
        }
        trailing?.let { Spacer(Modifier.width(8.dp)); it() }
    }
}

/** Equal-width segmented control with a sliding thumb. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, thumb: Color = Tone.raised, thumbInk: Color = Tone.ink) {
    BoxWithConstraints(modifier.well(50.dp).padding(3.dp)) {
        val w = maxWidth / options.size.coerceAtLeast(1)
        val x by animateDpAsState(w * selected, spring(.8f, 500f))
        Box(Modifier.offset(x = x).width(w).height(32.dp).clay(thumb, 50.dp, 3.dp))
        Row(Modifier.fillMaxWidth().height(32.dp)) {
            options.forEachIndexed { i, label ->
                val c by animateColorAsState(if (i == selected) thumbInk else Tone.inkSoft)
                Box(Modifier.weight(1f).fillMaxHeight().pressable { onSelect(i) }, contentAlignment = Alignment.Center) {
                    Text(label, color = c, style = MaterialTheme.typography.labelLarge, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Selectable pill used for filters and quick picks. */
@Composable
fun Pill(text: String, selected: Boolean, count: Int? = null, icon: ImageVector? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Tone.ink else Color.Transparent)
    val fg by animateColorAsState(if (selected) Tone.canvas else Tone.inkSoft)
    Row(
        Modifier.background(bg, RoundedCornerShape(50)).border(1.dp, if (selected) Color.Transparent else Tone.line, RoundedCornerShape(50))
            .hoverTint(50.dp).pressable(onClick).padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge)
        if (count != null) { Spacer(Modifier.width(7.dp)); Text("$count", color = if (!selected) Tone.inkFaint else if (Tone.dark) Palette.Amber.darken(.25f) else Tone.now, style = MaterialTheme.typography.labelLarge) }
    }
}

/** Small tinted label. */
@Composable
fun Tag(text: String, tint: Color, ink: Color = tint, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(modifier.background(tint.copy(alpha = if (Tone.dark) .22f else .15f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(4.dp)) }
        Text(text, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SectionLabel(text: String, count: Int? = null, modifier: Modifier = Modifier) {
    Row(modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Tone.inkSoft)
        if (count != null) { Spacer(Modifier.width(6.dp)); Text("$count", style = MaterialTheme.typography.labelLarge, color = Tone.inkFaint) }
    }
}

/** Big screen title with a one-line subtitle and actions on the right. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmall, color = Tone.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = Tone.inkSoft, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/** Empty screens point at the next thing to do. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, tint: Color = Tone.now, action: (@Composable () -> Unit)? = null) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).graphicsLayer { rotationZ = -6f }.clay(tint, 20.dp, 10.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (tint == Tone.now) Tone.onNow else Palette.Cream, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = Tone.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Tone.inkSoft, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 360.dp))
        if (action != null) { Spacer(Modifier.height(14.dp)); action() }
    }
}

/** Keyboard shortcut hint, e.g. KeyCap("Ctrl K"). */
@Composable
fun KeyCap(text: String, ink: Color = Tone.inkFaint) {
    Text(text, color = ink, style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.border(1.dp, ink.copy(.5f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
fun Dot(color: Color, size: Int = 8) = Box(Modifier.size(size.dp).background(color, CircleShape))

@Composable
fun Bold(text: String, color: Color = Tone.ink, style: TextStyle = MaterialTheme.typography.titleSmall, maxLines: Int = 1, modifier: Modifier = Modifier) =
    Text(text, color = color, style = style, fontWeight = FontWeight.SemiBold, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)

/** Runs [action] on Enter (without Shift). */
fun Modifier.onEnter(action: () -> Unit) = this.onPreviewKeyEvent {
    if (it.type == KeyEventType.KeyDown && it.key == Key.Enter && !it.isShiftPressed) { action(); true } else false
}
