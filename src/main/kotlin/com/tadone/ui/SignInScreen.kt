package com.tadone.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tadone.*
import java.io.File

/** First screen for a signed-out user: one sign-in gets the Composio keys so apps work right away. */
@Composable
fun SignInScreen(s: AppState) {
    val hasCli = remember { File(System.getProperty("user.home"), ".composio/user_data.json").isFile }
    Row(Modifier.fillMaxSize().padding(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Column(Modifier.widthIn(max = 420.dp).padding(end = 56.dp)) {
            TadoneLockup(64.dp, 50.sp, Tone.ink)
            Spacer(Modifier.height(14.dp))
            Text("Your school week in one calm place: tasks, classes, notes and a study helper that knows all of it.",
                style = MaterialTheme.typography.bodyLarge, color = Tone.inkSoft)
            Spacer(Modifier.height(22.dp))
            Feature(Icons.Rounded.WbSunny, Tone.now, "See today at a glance", "Progress, next class and the next deadline.")
            Feature(Icons.Rounded.School, Tone.leaf, "Google Classroom built in", "Sync coursework, upload files and turn in.")
            Feature(Icons.Rounded.Quiz, mix(Palette.Amber, Palette.Bark, .5f), "Notes that quiz you", "Import slides or PDFs and practise.")
        }
        Tilt3D(maxDeg = 3f) {
            Column(Modifier.width(400.dp).clay(Tone.sheet, 30.dp, 20.dp).padding(horizontal = 30.dp, vertical = 30.dp)) {
                Text("Sign in", style = MaterialTheme.typography.headlineMedium, color = Tone.ink)
                Spacer(Modifier.height(4.dp))
                Text("One sign-in connects Classroom, Drive, Docs and your other apps.", color = Tone.inkSoft, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(22.dp))
                if (s.signingIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ThinkingDots()
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Finish signing in in your browser", color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                            Text("Tadone continues on its own.", color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    SoftButton("Cancel", Icons.Rounded.Close) { s.cancelSignIn() }
                } else {
                    ClayButton("Sign in with Google, GitHub or email", Icons.AutoMirrored.Rounded.Login, modifier = Modifier.fillMaxWidth()) { s.signIn(false) }
                    if (hasCli) {
                        Spacer(Modifier.height(10.dp))
                        SoftButton("Use this computer's Composio login", Icons.Rounded.Terminal, Modifier.fillMaxWidth()) { s.signIn(true) }
                    }
                    Spacer(Modifier.height(14.dp))
                    QuietButton("Continue offline", Icons.Rounded.CloudOff, modifier = Modifier.align(Alignment.CenterHorizontally)) { s.useOffline() }
                }
                Spacer(Modifier.height(16.dp))
                Text("Accounts are powered by Composio. Your tasks stay on this computer.",
                    color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, tint: Color, title: String, body: String) {
    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clay(tint, 12.dp, 4.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (tint == Tone.now) Tone.onNow else Palette.Cream, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = Tone.ink, style = MaterialTheme.typography.titleSmall)
            Text(body, color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium)
        }
    }
}
