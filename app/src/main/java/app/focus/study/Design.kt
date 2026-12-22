package app.focus.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

val Green = Color(0xFF34C363)
val Amber = Color(0xFFFBBF24)
val Ink = Color(0xFF071F12)
val night = darkColorScheme(
    primary = Green, onPrimary = Ink,
    primaryContainer = Color(0xFF143C23), onPrimaryContainer = Color(0xFF8BF2A4),
    error = Color(0xFFFF8A80), errorContainer = Color(0xFF321817),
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
    Button(click, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink),
        shape = RoundedCornerShape(18.dp)) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun Muted(text: String) {
    Text(text, color = tone.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun StatusPill(
    text: String,
    error: Boolean = false,
    modifier: Modifier = Modifier,
    customBg: Color? = null,
    customFg: Color? = null
) {
    val bg = customBg ?: if (error) tone.errorContainer else tone.primaryContainer
    val fg = customFg ?: if (error) tone.error else tone.primary
    Surface(modifier, shape = CircleShape, color = bg) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(Modifier.size(7.dp).background(fg, CircleShape))
            Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.mark), null,
            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Green))
        Spacer(Modifier.width(10.dp))
        Text("Focus", fontSize = 24.sp, letterSpacing = (-0.9).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Emblem(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(176.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(176.dp)) {
            val r = size.minDimension / 2
            drawCircle(Green.copy(alpha = .055f))
            drawCircle(Green.copy(alpha = .11f), r * .8f)
            drawCircle(Green.copy(alpha = .21f), r * .6f)
            drawCircle(Green, r * .46f)
            repeat(4) {
                val a = it * Math.PI / 2 - .5
                val p = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * .87f)
                drawCircle(Green, (if (it % 2 == 0) 4 else 2).dp.toPx(), p)
            }
        }
        Icon(icon, null, Modifier.size(40.dp), tint = Ink)
    }
}

@Composable
fun TimerDial(
    label: String,
    millis: Long,
    finish: String,
    fraction: Float = 1f,
    accent: Color = Green,
    endPrefix: String = "Ends at",
    actionLabel: String? = null,
    actionColor: Color = accent,
    onAction: (() -> Unit)? = null
) {
    val track = tone.outlineVariant
    val text = timerText(millis)
    val sweep by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320),
        label = "dialSweep"
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max = 276.dp).fillMaxWidth().aspectRatio(1f),
            contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val r = size.minDimension / 2
                val pathRadius = r * .93f
                val bounds = Size(pathRadius * 2, pathRadius * 2)
                val inset = Offset(r - pathRadius, r - pathRadius)
                val width = r * .054f
                drawCircle(Brush.radialGradient(listOf(Color.Transparent, accent.copy(alpha = .095f)), radius = r),
                    radius = pathRadius)
                drawCircle(track, pathRadius, style = Stroke(width))
                drawArc(accent, -90f, sweep * 360f, false, inset, bounds,
                    style = Stroke(width, cap = StrokeCap.Round))
                repeat(60) { tick ->
                    val angle = tick * Math.PI / 30 - Math.PI / 2
                    val d = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    val major = tick % 5 == 0
                    drawLine(if (major) accent else accent.copy(.38f),
                        center + d * (r * if (major) .75f else .79f), center + d * (r * .82f),
                        if (major) 2.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                }
                val angle = sweep * 2 * Math.PI - Math.PI / 2
                val tip = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * pathRadius
                drawCircle(accent, width * 1.18f, tip)
                drawCircle(Color.White, width * .55f, tip)
            }
            val density = LocalDensity.current
            val size = with(density) { (maxWidth / if (text.length > 5) 7.4f else 5.0f).toSp() }
            val small = with(density) { (maxWidth / 23f).toSp() }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = small * .9f, lineHeight = small * 1.4f,
                    color = if (accent == Green) tone.primary else accent,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text(text, style = TextStyle(fontFeatureSettings = "tnum", fontSize = size,
                    lineHeight = size * 1.24f, letterSpacing = size * -.048f,
                    fontWeight = FontWeight.Bold), maxLines = 1)
                Text("$endPrefix $finish", color = tone.onSurfaceVariant,
                    fontSize = small * 1.1f, lineHeight = small * 1.6f, fontWeight = FontWeight.Medium)
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        onClick = onAction,
                        shape = CircleShape,
                        color = actionColor.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, actionColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            actionLabel,
                            Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            color = actionColor,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StrictNote(hasBreak: Boolean = false) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        Icon(Icons.Default.Lock, null, Modifier.size(16.dp), tint = tone.primary)
        Text(
            if (hasBreak) "Strict mode  ·  1 short break available"
            else "Strict mode  ·  No pausing or early unlock",
            color = tone.onSurfaceVariant,
            fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp
        )
    }
}
