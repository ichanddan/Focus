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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val pale = lightColorScheme(
    primary = Color(0xFF105344), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EFCC), onPrimaryContainer = Color(0xFF153F31),
    background = Color(0xFFF7F8F2), onBackground = Color(0xFF142F29),
    surface = Color.White, onSurface = Color(0xFF142F29),
    surfaceVariant = Color(0xFFE8EEE5), onSurfaceVariant = Color(0xFF50645B),
    outline = Color(0xFF75847C), outlineVariant = Color(0xFFDCE3DA)
)
val night = darkColorScheme(
    primary = Color(0xFFCDF591), onPrimary = Color(0xFF103528),
    primaryContainer = Color(0xFF284F40), onPrimaryContainer = Color(0xFFDCF9AF),
    background = Color(0xFF0E1917), onBackground = Color(0xFFF3F7ED),
    surface = Color(0xFF192924), onSurface = Color(0xFFF3F7ED),
    surfaceVariant = Color(0xFF243832), onSurfaceVariant = Color(0xFFB2C5BA),
    outline = Color(0xFF90A69A), outlineVariant = Color(0xFF344942)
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
        shape = RoundedCornerShape(19.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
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

private fun DrawScope.pine(x: Float, y: Float, h: Float, color: Color) {
    drawRect(color, Offset(x - h*.025f, y - h*.6f), Size(h*.05f,h*.6f))
    for (i in 0..2) {
        val w = h * (.14f + .035f*i)
        val top = y - h + i*h*.19f
        drawPath(Path().apply {
            moveTo(x,top)
            lineTo(x+w,top+h*.43f)
            lineTo(x-w,top+h*.43f)
            close()
        }, color)
    }
}

// A layered forest drawn in device-independent proportions, with room for the timer.
@Composable
fun Landscape(dark: Boolean, modifier: Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier.clip(RoundedCornerShape(30.dp))
        .background(if (dark) Color(0xFF1E3938) else Color(0xFFDFEEDC))) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val far = if (dark) Color(0xFF315451) else Color(0xFFB3D5B1)
            val mid = if (dark) Color(0xFF24605A) else Color(0xFF6EA78D)
            val near = if (dark) Color(0xFF133D39) else Color(0xFF337565)
            val front = if (dark) Color(0xFF0B2827) else Color(0xFF114D42)
            val sun = if (dark) Color(0xFFFFF4CE) else Color(0xFFFFBD55)
            val pos = Offset(.77f*w, .675f*h)
            drawCircle(sun.copy(alpha=.17f), .17f*h, pos)
            drawCircle(sun, .121f*h, pos)
            if (dark) {
                listOf(.08f to .33f, .18f to .19f, .86f to .13f, .92f to .46f, .12f to .53f).forEach {
                    drawCircle(sun, 1.2.dp.toPx(), Offset(it.first*w, it.second*h))
                }
            }
            fun ridge(color: Color, left: Float, a: Float, b: Float, right: Float) {
                drawPath(Path().apply {
                    moveTo(0f,h*left)
                    cubicTo(.32f*w,h*a,.66f*w,h*b,w,h*right)
                    lineTo(w,h)
                    lineTo(0f,h)
                    close()
                }, color)
            }
            ridge(far,.52f,.58f,1.04f,.53f)
            ridge(mid,.81f,.73f,.61f,.8f)
            for (i in 0..38) {
                val x = i / 38f
                pine(x*w, (.74f+.12f*x)*h, (.055f+(i*7%9)*.009f)*h, mid)
            }
            ridge(near,.64f,.89f,.9f,.61f)
            for (i in 0..22) {
                val x = i / 22f
                pine(x*w, (.71f+.18f*kotlin.math.sin(Math.PI*x).toFloat())*h,
                    (.09f+(i*3%7)*.02f)*h, near)
            }
            ridge(front,.82f,.91f,1.08f,.73f)
            listOf(.025f to .27f,.095f to .4f,.15f to .23f,.89f to .24f,.965f to .38f).forEach {
                pine(w*it.first, .92f*h, h*it.second, front)
            }
        }
        content()
    }
}
