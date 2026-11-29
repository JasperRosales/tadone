package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.tadone.AppState

/**
 * "Ask Tadone" as a floating button in the bottom-right corner that expands into a mini chat.
 * It floats over every screen, so you can ask about a task, note or class without leaving it. Ctrl+J toggles it.
 */
@Composable
fun AssistantBubble(s: AppState, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { s.loadChat(null) }
    val thinking = s.isThinking(null)

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        val panelH = (maxHeight - 96.dp).coerceIn(300.dp, 580.dp)
        Column(horizontalAlignment = Alignment.End) {
            AnimatedVisibility(
                s.assistantOpen,
                enter = scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = .7f, transformOrigin = TransformOrigin(1f, 1f)) + fadeIn(tween(160)),
                exit = scaleOut(tween(160), targetScale = .7f, transformOrigin = TransformOrigin(1f, 1f)) + fadeOut(tween(120)),
            ) {
                Column(Modifier.padding(bottom = 14.dp).width(390.dp).height(panelH).clay(Tone.sheet, 26.dp, 24.dp)) {
                    Row(Modifier.fillMaxWidth().background(Tone.bark, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clay(Palette.Amber, 11.dp, 4.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Palette.Cream, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Ask Tadone", color = Palette.Cream, style = MaterialTheme.typography.titleSmall)
                            Text(if (thinking) "Thinking…" else "Knows your tasks and schedule", color = Palette.Cream.copy(.62f), style = MaterialTheme.typography.labelSmall)
                        }
                        IconAction(Icons.Rounded.Refresh, "New chat", Palette.Cream.copy(.8f)) { s.clearChat(null) }
                        IconAction(Icons.Rounded.KeyboardArrowDown, "Minimise (Esc)", Palette.Cream) { s.assistantOpen = false }
                    }
                    ChatPanel(
                        s.chatFor(null), thinking, { s.ask(null, it) },
                        listOf("What should I do first?", "Plan my week", "What's overdue?", "Help me focus"),
                        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                        empty = "Hi, I'm Tadone. Ask me to prioritise your work, plan your week, or explain something tricky.",
                    )
                }
            }
            val pulse by rememberInfiniteTransition().animateFloat(1f, if (thinking) 1.07f else 1f,
                infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse))
            val lift by animateFloatAsState(if (s.assistantOpen) .92f else 1f, spring(.5f, 400f))
            Box(
                Modifier.size(58.dp).graphicsLayer { scaleX = pulse * lift; scaleY = pulse * lift }
                    .clay(if (s.assistantOpen) Tone.bark else Palette.Amber, 50.dp, 14.dp)
                    .pressable { s.assistantOpen = !s.assistantOpen; if (s.assistantOpen) s.assistantUnread = false },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(s.assistantOpen, transitionSpec = { (fadeIn() + scaleIn(initialScale = .6f)) togetherWith (fadeOut() + scaleOut(targetScale = .6f)) }) { open ->
                    Icon(if (open) Icons.Rounded.Close else Icons.Rounded.AutoAwesome, if (open) "Close Ask Tadone" else "Ask Tadone (Ctrl+J)",
                        tint = Palette.Cream, modifier = Modifier.size(26.dp))
                }
                if (s.assistantUnread && !s.assistantOpen)
                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(13.dp).background(Palette.Rust, RoundedCornerShape(50)))
            }
        }
    }
}
