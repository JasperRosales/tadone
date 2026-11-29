package com.tadone.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.tadone.data.ScheduleEvent
import java.time.LocalDate

@Composable
fun EventEditor(
    e: ScheduleEvent, weekStart: LocalDate, modifier: Modifier,
    onSave: (ScheduleEvent) -> Unit, onDelete: () -> Unit, onClose: () -> Unit,
) {
    var title by remember(e) { mutableStateOf(e.title) }
    var location by remember(e) { mutableStateOf(e.location) }
    var weekly by remember(e) { mutableStateOf(e.days != 0 || e.date == null) }
    var days by remember(e) { mutableStateOf(e.days) }
    var date by remember(e) { mutableStateOf(LocalDate.ofEpochDay(e.date ?: weekStart.toEpochDay()).toString()) }
    var start by remember(e) { mutableStateOf(minutesLabel(e.startMin)) }
    var end by remember(e) { mutableStateOf(minutesLabel(e.endMin)) }
    var color by remember(e) { mutableStateOf(e.color) }
    var error by remember(e) { mutableStateOf<String?>(null) }

    fun save() {
        val sm = parseTime(start); val em = parseTime(end)
        val d = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
        error = when {
            title.isBlank() -> "Give it a title."
            sm == null || em == null -> "Times look like 9:00 AM or 14:30."
            em <= sm -> "The end time must be after the start."
            weekly && days == 0 -> "Pick at least one day."
            !weekly && d == null -> "Dates look like 2026-12-01."
            else -> null
        }
        if (error == null) onSave(e.copy(title = title.trim(), location = location.trim(),
            days = if (weekly) days else 0, date = if (weekly) null else d!!.toEpochDay(),
            startMin = sm!!, endMin = em!!, color = color))
    }

    Column(modifier.sheet(28.dp, elevation = 18.dp).padding(20.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (e.id == 0L) "New class" else "Edit class", style = MaterialTheme.typography.headlineSmall, color = Tone.ink, modifier = Modifier.weight(1f))
            IconAction(Icons.Rounded.Close, "Close", onClick = onClose)
        }
        Spacer(Modifier.height(14.dp))
        SectionLabel("Title"); ClayField(title, { title = it }, "e.g. Biology lecture", Modifier.fillMaxWidth(), onDone = ::save)
        Spacer(Modifier.height(14.dp))
        SectionLabel("Room or link"); ClayField(location, { location = it }, "e.g. Room 204", Modifier.fillMaxWidth(),
            leading = { Icon(Icons.Rounded.Place, null, tint = Tone.inkFaint, modifier = Modifier.size(18.dp)) })
        Spacer(Modifier.height(14.dp))
        SectionLabel("Repeats")
        Segmented(listOf("Every week", "One time"), if (weekly) 0 else 1, { weekly = it == 0 }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        if (weekly) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            dayNames.forEachIndexed { i, n -> Pill(n.take(2), days and (1 shl i) != 0) { days = days xor (1 shl i) } }
        } else ClayField(date, { date = it }, "YYYY-MM-DD", Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        Row {
            Column(Modifier.weight(1f)) { SectionLabel("Starts"); ClayField(start, { start = it }, "9:00 AM", Modifier.fillMaxWidth()) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { SectionLabel("Ends"); ClayField(end, { end = it }, "10:30 AM", Modifier.fillMaxWidth()) }
        }
        Spacer(Modifier.height(14.dp))
        SectionLabel("Colour", modifier = Modifier)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventColors.forEachIndexed { i, c ->
                IconLessSwatch(c, color == i, EventColorNames[i]) { color = i }
            }
        }
        error?.let { Spacer(Modifier.height(12.dp)); Text(it, color = Tone.danger, style = MaterialTheme.typography.labelLarge) }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClayButton("Save class", Icons.Rounded.Check, onClick = ::save)
            Spacer(Modifier.weight(1f))
            if (e.id != 0L) QuietButton("Delete", Icons.Rounded.DeleteOutline, Tone.danger, onClick = onDelete)
        }
    }
}

@Composable
private fun IconLessSwatch(c: androidx.compose.ui.graphics.Color, on: Boolean, name: String, pick: () -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.size(32.dp).clay(c, 50.dp, if (on) 6.dp else 1.dp).pressable(pick), contentAlignment = Alignment.Center) {
        if (on) Icon(Icons.Rounded.Check, name, tint = if (c.luminance() > .45f) Palette.Bark else Palette.Cream, modifier = Modifier.size(16.dp))
    }
}
