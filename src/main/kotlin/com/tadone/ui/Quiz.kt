package com.tadone.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.ai.Quiz
import com.tadone.ai.QuizQuestion
import com.tadone.data.Note

@Composable
fun QuizBar(s: AppState, noteId: Long, count: Int, setCount: (Int) -> Unit, onQuick: () -> Unit, onSmart: () -> Unit) {
    val busy = noteId in s.quizzing
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ClayButton("Quick quiz", Icons.Rounded.Bolt, Tone.leaf, Tone.onLeaf, onClick = onQuick)
        ClayButton(if (busy) "Writing…" else "Smart quiz", Icons.Rounded.AutoAwesome, enabled = !busy, onClick = onSmart)
        Spacer(Modifier.width(6.dp))
        Text("Questions", color = Tone.inkSoft, style = MaterialTheme.typography.labelLarge)
        Segmented(listOf("5", "10", "15"), listOf(5, 10, 15).indexOf(count).coerceAtLeast(0), { setCount(listOf(5, 10, 15)[it]) }, Modifier.width(150.dp))
    }
}

@Composable
fun QuizPanel(s: AppState, n: Note, count: Int, setCount: (Int) -> Unit, onQuick: () -> Unit, onSmart: () -> Unit) {
    val questions = remember(n.quiz) { Quiz.parse(n.quiz) }
    var picks by remember(n.quiz) { mutableStateOf(mapOf<Int, Int>()) }
    var checked by remember(n.quiz) { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        QuizBar(s, n.id, count, setCount, onQuick, onSmart)
        Spacer(Modifier.height(6.dp))
        Text("Quick quiz is built on this computer from your headings, bullets and definitions. Smart quiz asks Gemini (one request).",
            color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(14.dp))
        when {
            n.id in s.quizzing && questions.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
                ThinkingDots(); Spacer(Modifier.width(10.dp))
                Text("Tadone is reading your notes and writing questions…", color = Tone.inkSoft)
            }
            questions.isEmpty() -> EmptyState(Icons.Rounded.Quiz, "No quiz yet", "Write or import notes, then pick Quick quiz or Smart quiz.", Modifier.fillMaxWidth())
            else -> {
                val score = questions.indices.count { picks[it] == questions[it].answer }
                if (checked) {
                    val good = score * 2 >= questions.size
                    Row(Modifier.fillMaxWidth().clay(if (good) Tone.grove else mix(Palette.Amber, Palette.Bark, .55f), 22.dp, 8.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(score.toFloat() / questions.size, 58.dp, 6.dp, Palette.Amber, Palette.Cream.copy(.15f)) {
                            Text("${score * 100 / questions.size}%", color = Palette.Cream, style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("$score of ${questions.size} correct", color = Palette.Cream, style = MaterialTheme.typography.titleLarge)
                            Text(if (good) "Solid. Retake later to make it stick." else "Review the explanations below, then try again.",
                                color = Palette.Cream.copy(.72f), style = MaterialTheme.typography.bodyMedium)
                        }
                        SoftButton("Retake", Icons.Rounded.Replay) { picks = emptyMap(); checked = false }
                    }
                    Spacer(Modifier.height(12.dp))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(6.dp).background(Tone.sunk, RoundedCornerShape(50))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(picks.size.toFloat() / questions.size).background(Tone.now, RoundedCornerShape(50)))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("${picks.size} of ${questions.size} answered", color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    questions.forEachIndexed { qi, q -> QuestionCard(qi, q, picks[qi], checked) { if (!checked) picks = picks + (qi to it) } }
                    if (!checked) ClayButton("Check answers", Icons.Rounded.Check, enabled = picks.size == questions.size) { checked = true }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun QuestionCard(index: Int, q: QuizQuestion, pick: Int?, checked: Boolean, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).sheet(20.dp, Tone.raised, 1.dp).padding(16.dp)) {
        Row {
            Text("${index + 1}", color = Tone.nowDeep, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(28.dp))
            Text(q.question, color = Tone.ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        q.choices.forEachIndexed { ci, choice ->
            val isPick = pick == ci
            val isAnswer = ci == q.answer
            val target = when {
                checked && isAnswer -> Tone.leaf
                checked && isPick -> Tone.danger
                isPick -> Tone.now
                else -> Color.Transparent
            }
            val edge by animateColorAsState(if (target == Color.Transparent) Tone.line else target)
            val fill by animateColorAsState(if (target == Color.Transparent) Color.Transparent else target.copy(.14f))
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).background(fill, RoundedCornerShape(14.dp)).border(1.dp, edge, RoundedCornerShape(14.dp))
                .hoverTint(14.dp).pressable { onPick(ci) }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).background(if (target == Color.Transparent) Tone.sunk else target, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${'A' + ci}", color = if (target == Color.Transparent) Tone.inkSoft else if (target == Tone.now) Tone.onNow else Palette.Cream, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.width(10.dp))
                Text(choice, color = Tone.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (checked && isAnswer) Icon(Icons.Rounded.Check, "Correct", tint = Tone.leaf, modifier = Modifier.size(18.dp))
                if (checked && isPick && !isAnswer) Icon(Icons.Rounded.Close, "Your answer", tint = Tone.danger, modifier = Modifier.size(18.dp))
            }
        }
        if (checked && q.explanation.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(q.explanation, color = Tone.inkSoft, style = MaterialTheme.typography.bodySmall)
        }
    }
}
