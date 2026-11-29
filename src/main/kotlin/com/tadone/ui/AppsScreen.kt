package com.tadone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tadone.*
import com.tadone.data.AppInfo
import com.tadone.data.Apps
import com.tadone.data.Db
import com.tadone.data.Keys

@Composable
fun AppsScreen(s: AppState) {
    LaunchedEffect(Unit) { s.refreshConnections() }
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("All") }
    val groups = listOf("All", "Connected") + Apps.all.map { it.group }.distinct()
    val conns = s.connections
    val shown = Apps.all.filter { a ->
        (query.isBlank() || a.name.contains(query, true) || a.blurb.contains(query, true)) &&
            when (group) { "All" -> true; "Connected" -> conns?.containsKey(a.slug) == true; else -> a.group == group }
    }

    Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 24.dp)) {
        ScreenTitle("Apps", if (conns == null) "Loading your connections…" else "${conns.size} connected. Connect the tools you use for school.") {
            SoftButton("Refresh", Icons.Rounded.Sync) { s.refreshConnections() }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClayField(query, { query = it }, "Search apps", Modifier.width(300.dp), leading = { Icon(Icons.Rounded.Search, null, tint = Tone.inkFaint, modifier = Modifier.size(18.dp)) })
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEach { g -> Pill(g, g == group, if (g == "Connected") conns?.size else null) { group = g } }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (Db.get(Keys.COMPOSIO_KEY).isBlank()) {
            EmptyState(Icons.Rounded.Apps, "Sign in to connect apps", "You're using Tadone offline. Signing in links Classroom, Drive, Docs and more.", Modifier.fillMaxWidth()) {
                ClayButton("Sign in", Icons.AutoMirrored.Rounded.Login) { s.signOut() }
            }
            return@Column
        }
        LazyVerticalGrid(GridCells.Adaptive(260.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 110.dp, top = 2.dp, start = 2.dp, end = 2.dp)) {
            items(shown, key = { it.slug }) { a -> AppCard(s, a, conns?.containsKey(a.slug)) }
        }
    }
}

@Composable
private fun AppCard(s: AppState, a: AppInfo, connected: Boolean?) {
    val brand = Color(a.color)
    val busyHere = a.slug in s.connecting
    Column(Modifier.fillMaxWidth().height(158.dp).sheet(22.dp, if (connected == true) Tone.raised else Tone.sheet, if (connected == true) 4.dp else 1.dp,
        if (connected == true) Tone.leaf.copy(.6f) else Tone.line).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clay(brand, 13.dp, 3.dp), contentAlignment = Alignment.Center) {
                Text(a.name.split(" ").last().take(1), color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.name, color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                Text(a.group, color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall)
            }
            if (connected == true) Icon(Icons.Rounded.CheckCircle, "Connected", tint = Tone.leaf, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(a.blurb, color = Tone.inkSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                busyHere -> {
                    ThinkingDots(); Spacer(Modifier.width(8.dp))
                    Text("Finish in your browser…", color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    QuietButton("Cancel", color = Tone.nowDeep) { s.cancelConnect(a.slug) }
                }
                connected == true -> {
                    Text("Connected", color = Tone.leaf, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    QuietButton("Disconnect") { s.disconnectApp(a.slug) }
                }
                else -> SoftButton("Connect", Icons.Rounded.Link, enabled = connected != null) { s.connectApp(a.slug) }
            }
        }
    }
}
