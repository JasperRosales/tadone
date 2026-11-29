package com.tadone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import com.tadone.ui.*
import org.jetbrains.skia.EncodedImageFormat
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * ./gradlew icons — regenerates every logo file from LogoGeometry:
 * src/main/resources/tadone.png (window, tray, Linux), packaging/tadone.ico (Windows installer),
 * packaging/tadone-512.png and packaging/tadone-logo.svg, plus a review sheet in /tmp/tadone-shots.
 */
fun main() {
    fun png(w: Int, h: Int = w, content: @Composable () -> Unit): ByteArray =
        ImageComposeScene(w, h, Density(1f), content = { TadoneTheme { content() } }).use { sc ->
            sc.render(0); sc.render(16_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
        }
    /** Small icons fill the frame for crispness; larger ones keep a little breathing room. */
    fun icon(px: Int) = png(px) {
        val pad = if (px <= 32) 0 else (px * .03f).toInt()
        Box(Modifier.fillMaxSize().padding(pad.dp)) { TadoneLogo((px - pad * 2).dp) }
    }

    File("src/main/resources/tadone.png").writeBytes(icon(256))
    File("packaging").mkdirs()
    File("packaging/tadone-512.png").writeBytes(icon(512))
    val sizes = listOf(16, 20, 24, 32, 40, 48, 64, 128, 256)
    File("packaging/tadone.ico").writeBytes(ico(sizes.map { it to icon(it) }))
    File("packaging/tadone-logo.svg").writeText(svg())

    File("/tmp/tadone-shots").mkdirs()
    File("/tmp/tadone-shots/logo-sheet.png").writeBytes(png(1180, 640) { Sheet() })
    println("Wrote tadone.png, tadone.ico (${sizes.joinToString()}), tadone-512.png, tadone-logo.svg and /tmp/tadone-shots/logo-sheet.png")
    System.exit(0)
}

@Composable
private fun Sheet() {
    val cream = mix(Palette.Cream, Color.White, .32f)
    val bark = Palette.Bark.darken(.3f)
    Row(Modifier.fillMaxSize().background(cream)) {
        Box(Modifier.width(560.dp).fillMaxHeight(), contentAlignment = Alignment.Center) { TadoneLogo(380.dp) }
        Column(Modifier.fillMaxHeight().weight(1f).padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            TadoneLockup(64.dp, 52.sp, Palette.Bark.darken(.4f))
            Box(Modifier.fillMaxWidth().background(bark, RoundedCornerShape(16.dp)).padding(20.dp)) { TadoneLockup(64.dp, 52.sp, Palette.Cream) }
            Text("Actual pixels", color = Palette.Bark)
            listOf(cream to Palette.Bark, bark to Palette.Cream).forEach { (bg, _) ->
                Row(Modifier.background(bg, RoundedCornerShape(12.dp)).padding(14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    listOf(16, 20, 24, 32, 48, 64, 96).forEach { TadoneLogo(it.dp) }
                    TadoneMark(48.dp, if (bg == bark) Palette.Amber else Palette.Bark)
                }
            }
        }
    }
}

/** ICO with PNG-compressed entries (Windows Vista and later). */
private fun ico(images: List<Pair<Int, ByteArray>>): ByteArray {
    val out = ByteArrayOutputStream()
    fun u16(v: Int) { out.write(v and 0xFF); out.write(v shr 8 and 0xFF) }
    fun u32(v: Int) { u16(v and 0xFFFF); u16(v ushr 16) }
    u16(0); u16(1); u16(images.size)
    var offset = 6 + 16 * images.size
    images.forEach { (px, data) ->
        out.write(if (px >= 256) 0 else px); out.write(if (px >= 256) 0 else px)
        out.write(0); out.write(0); u16(1); u16(32); u32(data.size); u32(offset)
        offset += data.size
    }
    images.forEach { out.write(it.second) }
    return out.toByteArray()
}

private fun svg(): String {
    val s = 512f
    val tile = LogoGeometry.tile().joinToString(" ") { "%.2f,%.2f".format(it.x * s, it.y * s) }
    val (stroke, bar) = LogoGeometry.svgPaths(s)
    val w = "%.2f".format(LogoGeometry.STROKE * s)
    return """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">
          <title>Tadone</title>
          <defs>
            <linearGradient id="t" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0" stop-color="#D48B35"/><stop offset="1" stop-color="#BD7520"/>
            </linearGradient>
          </defs>
          <polygon points="$tile" fill="url(#t)"/>
          <g fill="none" stroke="#EEDFC7" stroke-width="$w" stroke-linecap="round" stroke-linejoin="round">
            <path d="$stroke"/>
            <path d="$bar"/>
          </g>
        </svg>
    """.trimIndent() + "\n"
}
