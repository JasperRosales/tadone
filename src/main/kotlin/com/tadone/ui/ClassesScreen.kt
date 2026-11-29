package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.Screen
import com.tadone.data.*

private fun open(url: String?) { if (!url.isNullOrBlank()) runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) } }

/** Each class gets a stable colour from the palette so it's recognisable everywhere. */
private fun courseColor(id: String): Color = EventColors[(id.hashCode() and 0x7fffffff) % EventColors.size]

@Composable
fun ClassesScreen(s: AppState) {
    // Lazy: only asks Composio for the course list if nothing is cached yet.
    LaunchedEffect(Unit) { s.loadCourses() }
    val selected = s.courses.firstOrNull { it.id == s.selectedCourseId }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(330.dp).fillMaxHeight().padding(start = 28.dp, top = 24.dp, bottom = 24.dp)) {
            ScreenTitle("Classes", "Saved on this computer") {
                if (s.loadingCourses) ThinkingDots() else IconAction(Icons.Rounded.Refresh, "Refresh class list") { s.loadCourses(force = true) }
            }
            Spacer(Modifier.height(14.dp))
            when {
                Db.get(Keys.COMPOSIO_KEY).isBlank() -> EmptyState(Icons.Rounded.School, "Classroom isn't connected", "Sign in, then connect Google Classroom in Apps to see your classes.", tint = Tone.leaf) {
                    SoftButton("Open Apps", Icons.Rounded.Apps) { s.screen = Screen.Apps }
                }
                s.courses.isEmpty() && !s.loadingCourses -> EmptyState(Icons.Rounded.School, "No classes loaded yet", "Load them once; after that they open offline.", tint = Tone.leaf) {
                    ClayButton("Load my classes", Icons.Rounded.School, Tone.leaf, Tone.onLeaf) { s.loadCourses(force = true) }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(2.dp, 2.dp, 2.dp, 30.dp)) {
                items(s.courses, key = { it.id }) { c -> CourseRow(c, c.id == s.selectedCourseId, c.id in s.loadingModules) { s.openCourse(c.id) } }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().padding(18.dp)) {
            if (selected == null) EmptyState(Icons.Rounded.School, "Pick a class", "Modules are fetched the first time you open a class, then kept offline.", Modifier.align(Alignment.Center), tint = Tone.leaf)
            else CourseModules(s, selected, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun CourseRow(c: Course, selected: Boolean, loading: Boolean, onClick: () -> Unit) {
    val color = courseColor(c.id)
    Row(Modifier.fillMaxWidth().sheet(16.dp, if (selected) Tone.raised else Tone.sheet, if (selected) 6.dp else 1.dp, if (selected) color else Tone.line)
        .hoverTint(16.dp).pressable(onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clay(color, 12.dp, 3.dp), contentAlignment = Alignment.Center) {
            Text(c.name.trim().take(1).uppercase(), color = if (color.luminance() > .45f) Palette.Bark else Palette.Cream, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, color = Tone.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOf(c.section, c.room).filter { it.isNotBlank() }.joinToString(", ")
            if (sub.isNotBlank()) Text(sub, color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(when { loading -> "Loading modules…"; c.modulesFetchedAt == null -> "Not opened yet"; else -> "Saved ${agoLabel(c.modulesFetchedAt)}" },
                color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private data class Module(val id: String?, val name: String, val items: List<CourseItem>)

@Composable
private fun CourseModules(s: AppState, c: Course, modifier: Modifier) {
    val loading = c.id in s.loadingModules
    val modules = remember(s.courseTopics, s.courseItems) {
        val byTopic = s.courseItems.groupBy { it.topicId }
        s.courseTopics.map { Module(it.id, it.name, byTopic[it.id].orEmpty()) } +
            listOfNotNull(byTopic[null]?.let { Module(null, "Not in a module", it) }) +
            // items pointing at a topic we didn't get back
            byTopic.filterKeys { k -> k != null && s.courseTopics.none { it.id == k } }.values.flatten()
                .takeIf { it.isNotEmpty() }?.let { listOf(Module("?", "Other", it)) }.orEmpty()
    }
    var collapsed by remember(c.id) { mutableStateOf(setOf<String?>()) }
    var expandedItem by remember(c.id) { mutableStateOf<String?>(null) }
    val color = courseColor(c.id)

    Column(modifier.sheet(28.dp, elevation = 6.dp).padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).height(44.dp).background(color, RoundedCornerShape(50)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.headlineMedium, color = Tone.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (loading) "Fetching modules from Classroom…"
                    else "${modules.count { it.id != null && it.id != "?" }} modules, ${s.courseItems.size} items, updated ${agoLabel(c.modulesFetchedAt)}",
                    color = Tone.inkSoft, style = MaterialTheme.typography.labelLarge)
            }
            if (c.link != null) IconAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open in Classroom") { open(c.link) }
            SoftButton(if (loading) "Refreshing…" else "Refresh", Icons.Rounded.Sync, enabled = !loading) { s.openCourse(c.id, force = true) }
        }
        Spacer(Modifier.height(14.dp))
        if (loading && s.courseItems.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            ThinkingDots(); Spacer(Modifier.width(10.dp)); Text("Reading topics, classwork and materials…", color = Tone.inkSoft)
        } else if (modules.isEmpty()) Text("This class has no classwork yet.", color = Tone.inkFaint)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            modules.forEach { m ->
                val open = m.id !in collapsed
                item(key = "m-${m.id}") {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp).hoverTint(10.dp).pressable { collapsed = if (open) collapsed + m.id else collapsed - m.id }
                        .padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (open) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight, null, tint = Tone.now)
                        Spacer(Modifier.width(6.dp))
                        Text(m.name, color = Tone.ink, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Text("${m.items.size}", color = Tone.inkFaint, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (open) items(m.items, key = { "i-${it.id}" }) { i ->
                    ItemCard(s, i, expandedItem == i.id) { expandedItem = if (expandedItem == i.id) null else i.id }
                }
            }
        }
    }
}

private fun kindIcon(kind: String): ImageVector = when (kind) {
    "material" -> Icons.Rounded.Book
    "question" -> Icons.AutoMirrored.Rounded.HelpOutline
    else -> Icons.AutoMirrored.Rounded.Assignment
}

private fun attachmentIcon(a: Attachment): ImageVector = when (a.kind) {
    "video" -> Icons.Rounded.PlayCircle; "form" -> Icons.Rounded.Checklist; "drive" -> Icons.Rounded.Description; else -> Icons.Rounded.Link
}

@Composable
private fun ItemCard(s: AppState, i: CourseItem, expanded: Boolean, onToggle: () -> Unit) {
    val tint = if (i.kind == "material") Tone.leaf else Tone.now
    Column(Modifier.fillMaxWidth().padding(start = 8.dp).sheet(16.dp, if (expanded) Tone.raised else Tone.sheet, if (expanded) 5.dp else 0.dp)
        .hoverTint(16.dp).pressable(onToggle).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).background(tint.copy(.16f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(kindIcon(i.kind), null, tint = if (i.kind == "material") Tone.leaf else Tone.nowDeep, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(i.title, color = Tone.ink, style = MaterialTheme.typography.titleSmall, maxLines = if (expanded) 4 else 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(when (i.kind) { "material" -> "Material"; "question" -> "Question"; else -> "Assignment" }, color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium)
                    dueLabel(i.dueAt)?.let { (txt, col) -> Text(txt, color = col, style = MaterialTheme.typography.labelMedium) }
                    if (i.materials.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AttachFile, null, tint = Tone.inkFaint, modifier = Modifier.size(13.dp))
                        Text("${i.materials.size}", color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Tone.inkFaint)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 12.dp, start = 44.dp)) {
                if (i.description.isNotBlank()) {
                    SelectionContainer { Text(i.description, color = Tone.inkSoft, style = MaterialTheme.typography.bodyMedium) }
                    Spacer(Modifier.height(10.dp))
                }
                i.materials.forEach { a ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).well(12.dp).hoverTint(12.dp).pressable { open(a.url) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(attachmentIcon(a), null, tint = Tone.nowDeep, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(a.title.ifBlank { a.url }, color = Tone.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = Tone.inkFaint, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (i.link != null) ClayButton("Open in Classroom", Icons.AutoMirrored.Rounded.OpenInNew, Tone.leaf, Tone.onLeaf) { open(i.link) }
                    SoftButton("Save to Notes", Icons.Rounded.EditNote) { s.itemToNote(i) }
                }
            }
        }
    }
}
