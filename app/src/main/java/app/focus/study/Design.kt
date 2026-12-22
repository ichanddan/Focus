package app.focus.study

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Green = Color(0xFF34C363)
val Ink = Color(0xFF071F12)
val pale = lightColorScheme(
    primary = Color(0xFF0A7536), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF8E5), onPrimaryContainer = Color(0xFF095D2C),
    background = Color(0xFFF6F9F6), onBackground = Color(0xFF101D16),
    surface = Color.White, onSurface = Color(0xFF101D16), surfaceContainerHigh = Color.White,
    surfaceVariant = Color(0xFFE8EFE9), onSurfaceVariant = Color(0xFF54635A),
    outline = Color(0xFF75847C), outlineVariant = Color(0xFFDCE6DE)
)
val night = darkColorScheme(
    primary = Green, onPrimary = Ink,
    primaryContainer = Color(0xFF143C23), onPrimaryContainer = Color(0xFF8BF2A4),
    background = Color(0xFF0A100D), onBackground = Color(0xFFF4FCF6),
    surface = Color(0xFF161F19), onSurface = Color(0xFFF4FCF6), surfaceContainerHigh = Color(0xFF1B2B20),
    surfaceVariant = Color(0xFF202D24), onSurfaceVariant = Color(0xFFADBCB1),
    outline = Color(0xFF90A69A), outlineVariant = Color(0xFF26392C)
)
val tone: ColorScheme @Composable get() = MaterialTheme.colorScheme

@Composable
fun Heading(title: String) {
    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp,
        letterSpacing = (-0.9).sp)
}

@Composable
fun Action(label: String, enabled: Boolean = true, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().heightIn(min = 58.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink),
        shape = RoundedCornerShape(20.dp)) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
fun Muted(text: String) {
    Text(text, color = tone.onSurfaceVariant, fontSize = 15.sp, lineHeight = 22.sp)
}

@Composable
fun ThemeButton(dark: Boolean, toggle: () -> Unit) {
    val ink = tone.onBackground
    IconButton(onClick = toggle, modifier = Modifier.background(tone.surfaceVariant, CircleShape)) {
        Canvas(Modifier.size(23.dp).semanticsForTheme(dark)) {
            val r = size.minDimension / 2
            if (dark) {
                drawCircle(ink, r * .48f)
                repeat(8) {
                    val a = Math.PI * it / 4
                    val d = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat())
                    drawLine(ink, center + d * (r * .72f), center + d * r, 2.dp.toPx())
                }
            } else {
                val moon = Path().apply {
                    moveTo(r * 1.2f, .1f * r)
                    cubicTo(-.4f*r,0f, -.15f*r,2.45f*r, 1.55f*r,1.78f*r)
                    lineTo(1.96f*r,1.41f*r)
                    cubicTo(r,1.6f*r, .56f*r,.6f*r,1.2f*r,.1f*r)
                }
                drawPath(moon, ink)
            }
        }
    }
}

private fun Modifier.semanticsForTheme(dark: Boolean) =
    semantics { contentDescription = if (dark) "Use light theme" else "Use dark theme" }


@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.mark), null,
            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Green))
        Spacer(Modifier.width(10.dp))
        Text("Focus", fontSize = 26.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Emblem(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(192.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(192.dp)) {
            val r = size.minDimension / 2
            drawCircle(Green.copy(alpha=.055f))
            drawCircle(Green.copy(alpha=.11f), r*.8f)
            drawCircle(Green.copy(alpha=.21f), r*.6f)
            drawCircle(Green, r*.46f)
            repeat(4) {
                val a = it * Math.PI/2 - .5
                val p = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r*.87f)
                drawCircle(Green, (if (it % 2 == 0) 4 else 2).dp.toPx(), p)
            }
        }
        Icon(icon, null, Modifier.size(42.dp), tint = Ink)
    }
}

@Composable
fun TimerDial(label: String, millis: Long, finish: String, fraction: Float = 1f) {
    val track = tone.outlineVariant
    val text = timerText(millis)
    val sweep = fraction.coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max = 308.dp).fillMaxWidth().aspectRatio(1f),
            contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val r = size.minDimension / 2
                val pathRadius = r * .93f
                val bounds = Size(pathRadius * 2, pathRadius * 2)
                val inset = Offset(r - pathRadius, r - pathRadius)
                val width = r*.054f
                drawCircle(Brush.radialGradient(listOf(Color.Transparent, Green.copy(alpha=.095f)), radius=r),
                    radius = pathRadius)
                drawCircle(track, pathRadius, style = Stroke(width))
                drawArc(Green, -90f, sweep * 360f, false, inset, bounds,
                    style = Stroke(width, cap = StrokeCap.Round))
                repeat(60) { tick ->
                    val angle = tick * Math.PI / 30 - Math.PI/2
                    val d = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    val major = tick % 5 == 0
                    drawLine(if (major) Green else Green.copy(.38f),
                        center + d * (r * if (major) .75f else .79f), center + d * (r * .82f),
                        if (major) 2.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                }
                val angle = sweep * 2 * Math.PI - Math.PI/2
                val tip = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * pathRadius
                drawCircle(Green, width*1.18f, tip)
                drawCircle(Color.White, width*.55f, tip)
            }
            val density = LocalDensity.current
            val size = with(density) { (maxWidth / if (text.length > 5) 7.6f else 5.05f).toSp() }
            val small = with(density) { (maxWidth / 24f).toSp() }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = small * .9f, lineHeight = small * 1.4f,
                    color = tone.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text(text, style = TextStyle(fontFeatureSettings = "tnum", fontSize = size,
                    lineHeight = size * 1.28f, letterSpacing = size * -.052f,
                    fontWeight = FontWeight.Bold), maxLines = 1)
                Text("Ends at $finish", color = tone.onSurfaceVariant,
                    fontSize = small * 1.1f, lineHeight = small * 1.6f, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun StrictNote() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Default.Lock, null, Modifier.size(18.dp), tint = tone.primary)
        Text("Strict mode  ·  No pausing or early unlock", color = tone.onSurfaceVariant,
            fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
