package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tadone.data.ChatMsg

/** Chat thread + composer, used both inline on a task and in the floating assistant. */
@Composable
fun ChatPanel(
    messages: List<ChatMsg>, thinking: Boolean, onSend: (String) -> Unit,
    suggestions: List<String>, modifier: Modifier = Modifier, empty: String,
) {
    var input by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(messages.size, thinking) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.size - 1 + (if (thinking) 1 else 0)) }
    fun send(text: String) { if (text.isNotBlank()) { onSend(text); input = "" } }
    Column(modifier) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (messages.isEmpty() && !thinking) item {
                Row(Modifier.padding(4.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Tone.now, modifier = Modifier.size(18.dp).padding(top = 1.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(empty, color = Tone.inkSoft, style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(messages, key = { it.id }) { m -> Bubble(m) }
            if (thinking) item { Box(Modifier.sheet(18.dp, Tone.raised, 1.dp).padding(14.dp)) { ThinkingDots() } }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestions.forEach { s -> Pill(s, false) { send(s) } }
        }
        ClayField(input, { input = it }, "Ask Tadone anything…", Modifier.fillMaxWidth(), onDone = { send(input) }, radius = 18,
            trailing = {
                androidx.compose.foundation.layout.Box(Modifier.size(34.dp).clay(Tone.now, 50.dp, 4.dp).pressable { send(input) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = Tone.onNow, modifier = Modifier.size(17.dp))
                }
            })
    }
}

@Composable
private fun Bubble(m: ChatMsg) {
    val mine = m.role == "user"
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(shown, enter = fadeIn() + slideInVertically { it / 4 }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
            SelectionContainer {
                if (mine) Text(m.content, color = Tone.onNow, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.widthIn(max = 460.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).clay(Tone.now, 18.dp, 2.dp).padding(horizontal = 14.dp, vertical = 10.dp))
                else MarkdownText(m.content, Modifier.widthIn(max = 520.dp).sheet(18.dp, Tone.raised, 1.dp).padding(horizontal = 14.dp, vertical = 11.dp))
            }
        }
    }
}
