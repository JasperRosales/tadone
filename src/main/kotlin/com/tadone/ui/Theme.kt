package com.tadone.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

// colorhunt.co/palette/ce7f20eedfc7607938533416
object Palette {
    val Amber = Color(0xFFCE7F20)
    val Cream = Color(0xFFEEDFC7)
    val Olive = Color(0xFF607938)
    val Bark = Color(0xFF533416)
    /** Warm red for overdue and errors, mixed from amber so it sits inside the palette. */
    val Rust = Color(0xFFB3401E)
}

fun Color.lighten(f: Float) = lerp(this, Color.White, f)
fun Color.darken(f: Float) = lerp(this, Color.Black, f)
fun mix(a: Color, b: Color, f: Float) = lerp(a, b, f)

enum class ThemeMode { Day, Night, Auto }

/**
 * Semantic colours. Every colour comes from the four palette colours, and each one has a job:
 * amber = now and act, olive = done and progress, bark = structure and ink, cream = paper.
 * Reading [dark] (snapshot state) makes the whole UI recompose when the theme flips.
 */
object Tone {
    var dark by mutableStateOf(false)
    private fun pick(day: Color, night: Color) = if (dark) night else day

    // surfaces, from back to front
    val canvas get() = pick(mix(Palette.Cream, Color.White, .32f), mix(Palette.Bark, Color.Black, .52f))
    val sheet get() = pick(mix(Palette.Cream, Color.White, .72f), mix(Palette.Bark, Color.Black, .36f))
    val raised get() = pick(mix(Palette.Cream, Color.White, .86f), mix(Palette.Bark, Color.Black, .24f))
    /** Wells: inputs, tracks, segmented controls. */
    val sunk get() = pick(mix(Palette.Cream, Color.White, .12f), mix(Palette.Bark, Color.Black, .64f))
    val line get() = pick(Palette.Bark.copy(.13f), Palette.Cream.copy(.10f))
    val hover get() = pick(Palette.Bark.copy(.05f), Palette.Cream.copy(.06f))
    val scrim get() = pick(mix(Palette.Bark, Color.Black, .5f).copy(.30f), Color.Black.copy(.5f))
    val shadow get() = pick(Palette.Bark, Color.Black)

    // ink
    val ink get() = pick(mix(Palette.Bark, Color.Black, .38f), mix(Palette.Cream, Color.White, .2f))
    val inkSoft get() = pick(Palette.Bark.copy(.80f), Palette.Cream.copy(.74f))
    val inkFaint get() = pick(Palette.Bark.copy(.52f), Palette.Cream.copy(.46f))

    // amber: the present moment, primary actions, things due soon
    val now get() = pick(Palette.Amber, Palette.Amber.lighten(.1f))
    val nowDeep get() = pick(Palette.Amber.darken(.22f), Palette.Amber.lighten(.25f))
    val onNow get() = mix(Palette.Bark, Color.Black, .55f)
    val nowTint get() = pick(Palette.Amber.copy(.15f), Palette.Amber.copy(.17f))

    // olive: done, progress, calm
    val leaf get() = pick(Palette.Olive, Palette.Olive.lighten(.34f))
    val onLeaf get() = pick(Color.White, mix(Palette.Bark, Color.Black, .6f))
    val leafTint get() = pick(Palette.Olive.copy(.14f), Palette.Olive.lighten(.3f).copy(.15f))
    /** Deep olive for the Today panel. */
    val grove get() = pick(Palette.Olive.darken(.38f), Palette.Olive.darken(.55f))

    // bark: structure (navigation rail, dark chips)
    val bark get() = pick(Palette.Bark, mix(Palette.Bark, Color.Black, .2f))
    val onBark get() = Palette.Cream

    val danger get() = pick(Palette.Rust, Palette.Rust.lighten(.3f))
    val dangerTint get() = pick(Palette.Rust.copy(.12f), Palette.Rust.copy(.2f))
}

/** Six schedule colours, all mixed from the palette. */
val EventColors: List<Color> get() = listOf(
    Palette.Amber, Palette.Olive, mix(Palette.Amber, Palette.Bark, .5f),
    if (Tone.dark) Palette.Bark.lighten(.3f) else Palette.Bark, Palette.Amber.lighten(.38f), Palette.Olive.darken(.32f),
)
val EventColorNames = listOf("Amber", "Olive", "Clay", "Bark", "Honey", "Moss")

/** Bricolage Grotesque (SIL OFL): text cut at 14pt optical size, display cut at 96pt. */
val TextFace = FontFamily(
    Font("fonts/Bricolage-Text-Regular.ttf", FontWeight.Normal),
    Font("fonts/Bricolage-Text-Medium.ttf", FontWeight.Medium),
    Font("fonts/Bricolage-Text-SemiBold.ttf", FontWeight.SemiBold),
    Font("fonts/Bricolage-Text-Bold.ttf", FontWeight.Bold),
)
val DisplayFace = FontFamily(
    Font("fonts/Bricolage-Display-Bold.ttf", FontWeight.Bold),
    Font("fonts/Bricolage-Display-ExtraBold.ttf", FontWeight.ExtraBold),
)

private val type = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFace, fontWeight = FontWeight.ExtraBold, fontSize = 46.sp, lineHeight = 48.sp, letterSpacing = (-1.6).sp),
    displaySmall = TextStyle(fontFamily = DisplayFace, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1.1).sp),
    headlineMedium = TextStyle(fontFamily = DisplayFace, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-.8).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFace, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 28.sp, letterSpacing = (-.5).sp),
    titleLarge = TextStyle(fontFamily = DisplayFace, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-.3).sp),
    titleMedium = TextStyle(fontFamily = TextFace, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = TextFace, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = TextFace, fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = TextFace, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = TextFace, fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = TextFace, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontFamily = TextFace, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = TextFace, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = .2.sp),
)

@Composable
fun TadoneTheme(content: @Composable () -> Unit) {
    val dark = Tone.dark
    val scheme = remember(dark) {
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = Tone.now, onPrimary = Tone.onNow,
            secondary = Tone.leaf, onSecondary = Tone.onLeaf,
            tertiary = Tone.bark, onTertiary = Tone.onBark,
            background = Tone.canvas, onBackground = Tone.ink,
            surface = Tone.sheet, onSurface = Tone.ink,
            surfaceVariant = Tone.sunk, onSurfaceVariant = Tone.inkSoft,
            outline = Tone.line, outlineVariant = Tone.line, error = Tone.danger,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = type) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides Tone.ink,
            androidx.compose.material3.LocalTextStyle provides type.bodyMedium,
            content = content,
        )
    }
}
