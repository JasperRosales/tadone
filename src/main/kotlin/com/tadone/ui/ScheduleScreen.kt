package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.Screen
import com.tadone.data.ScheduleEvent
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private const val FIRST_HOUR = 6
private const val LAST_HOUR = 22
private val HOUR_H = 56.dp
val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun ScheduleScreen(s: AppState) {
    val thisWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    var weekStart by remember { mutableStateOf(thisWeek) }
    var editing by remember { mutableStateOf<ScheduleEvent?>(null) }
    val days = (0..6).map { weekStart.plusDays(it.toLong()) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 24.dp)) {
            val fmt = DateTimeFormatter.ofPattern("MMM d")
            val weekly = s.events.count { it.days != 0 }
            ScreenTitle("Schedule", "${weekStart.format(fmt)} to ${weekStart.plusDays(6).format(fmt)}, ${weekStart.year}. $weekly weekly classes.") {
                Row(Modifier.well(50.dp).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconAction(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous week", size = 32) { weekStart = weekStart.minusWeeks(1) }
                    QuietButton("This week", color = if (weekStart == thisWeek) Tone.inkFaint else Tone.ink) { weekStart = thisWeek }
                    IconAction(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next week", size = 32) { weekStart = weekStart.plusWeeks(1) }
                }
                ClayButton("Add class", Icons.Rounded.Add) { editing = ScheduleEvent(title = "", days = 1 shl (today.dayOfWeek.value - 1)) }
            }
            Spacer(Modifier.height(16.dp))

            Column(Modifier.fillMaxSize().sheet(26.dp, elevation = 3.dp).padding(14.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(52.dp))
                    days.forEach { d ->
                        val isToday = d == today
                        val due = s.tasks.filter { t -> !t.done && t.dueAt != null && Instant.ofEpochMilli(t.dueAt).atZone(zone).toLocalDate() == d }
                        Column(Modifier.weight(1f).padding(horizontal = 3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(dayNames[d.dayOfWeek.value - 1], color = if (isToday) Tone.nowDeep else Tone.inkSoft, style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.width(6.dp))
                                Box(Modifier.size(26.dp).background(if (isToday) Tone.now else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                                    Text("${d.dayOfMonth}", color = if (isToday) Tone.onNow else Tone.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            due.take(2).forEach { t ->
                                Row(Modifier.padding(bottom = 3.dp).fillMaxWidth().background(Tone.nowTint, RoundedCornerShape(7.dp))
                                    .pressable { s.selectedId = t.id; s.screen = Screen.Tasks }.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Flag, null, tint = Tone.nowDeep, modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Tone.ink, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (due.size > 2) Text("${due.size - 2} more due", color = Tone.nowDeep, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Tone.line)
                val startScroll = with(LocalDensity.current) { (HOUR_H * (8 - FIRST_HOUR) - 8.dp).roundToPx() }
                Row(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState(startScroll))) {
                    Column(Modifier.width(52.dp)) {
                        (FIRST_HOUR until LAST_HOUR).forEach { h ->
                            Text(minutesLabel(h * 60).replace(":00", ""), color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.height(HOUR_H).padding(top = 4.dp))
                        }
                    }
                    days.forEach { d -> DayColumn(s, d, d == today, Modifier.weight(1f)) { editing = it } }
                }
            }
        }
        AnimatedVisibility(editing != null, enter = slideInHorizontally { it / 3 } + fadeIn(), exit = slideOutHorizontally { it / 3 } + fadeOut()) {
            editing?.let { e ->
                EventEditor(e, weekStart, Modifier.width(380.dp).fillMaxHeight().padding(top = 18.dp, end = 18.dp, bottom = 18.dp),
                    onSave = { s.saveEvent(it); editing = null },
                    onDelete = { s.deleteEvent(e); editing = null },
                    onClose = { editing = null })
            }
        }
    }
}

/** One day of the timeline. Clicking an empty hour starts a new class there. */
@Composable
private fun DayColumn(s: AppState, d: LocalDate, isToday: Boolean, modifier: Modifier, edit: (ScheduleEvent) -> Unit) {
    val hourPx = with(LocalDensity.current) { HOUR_H.toPx() }
    Box(modifier.height(HOUR_H * (LAST_HOUR - FIRST_HOUR)).padding(horizontal = 3.dp)
        .background(if (isToday) Tone.nowTint.copy(Tone.nowTint.alpha * .45f) else Color.Transparent, RoundedCornerShape(10.dp))
        .pointerHoverIcon(PointerIcon.Crosshair)
        .pointerInput(d) {
            detectTapGestures { off ->
                val h = (FIRST_HOUR + (off.y / hourPx).toInt()).coerceIn(FIRST_HOUR, LAST_HOUR - 1)
                edit(ScheduleEvent(title = "", days = 1 shl (d.dayOfWeek.value - 1), startMin = h * 60, endMin = h * 60 + 60))
            }
        }) {
        (FIRST_HOUR until LAST_HOUR).forEach { h -> HorizontalDivider(Modifier.offset(y = HOUR_H * (h - FIRST_HOUR)), color = Tone.line.copy(Tone.line.alpha * .6f)) }
        s.events.filter { it.occursOn(d) }.forEach { e ->
            val top = ((e.startMin - FIRST_HOUR * 60).coerceAtLeast(0)) / 60f
            val len = ((e.endMin - e.startMin).coerceAtLeast(25)) / 60f
            val c = EventColors[e.color.mod(EventColors.size)]
            Row(Modifier.offset(y = HOUR_H * top).fillMaxWidth().height(HOUR_H * len - 3.dp).clip(RoundedCornerShape(10.dp))
                .background(c.copy(if (Tone.dark) .30f else .20f)).hoverTint(10.dp).pressable { edit(e) }) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(c))
                Column(Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
                    Text(e.title, color = Tone.ink, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(minutesLabel(e.startMin) + if (e.location.isNotBlank()) ", ${e.location}" else "",
                        color = Tone.inkSoft, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (isToday) {
            val now = LocalTime.now().let { it.hour * 60 + it.minute }
            if (now in FIRST_HOUR * 60 until LAST_HOUR * 60) Box(Modifier.offset(y = HOUR_H * ((now - FIRST_HOUR * 60) / 60f) - 4.dp).fillMaxWidth().height(8.dp)) {
                Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(2.dp).background(Tone.now))
                Box(Modifier.align(Alignment.CenterStart).size(8.dp).background(Tone.now, CircleShape))
            }
        }
    }
}
