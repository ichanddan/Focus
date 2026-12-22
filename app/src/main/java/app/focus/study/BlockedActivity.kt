package app.focus.study

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import java.util.Date

class BlockedActivity : ComponentActivity() {
    private val app get() = application as FocusApplication
    private var blocked by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        blocked = intent.getStringExtra(EXTRA).orEmpty()
        setContent {
            val session = app.active
            if (session == null || blocked !in session.packages || app.service == null || session.isOnBreak(app.clock())) {
                LaunchedEffect(Unit) { finish() }
                return@setContent
            }
            val label = remember(blocked) {
                runCatching { packageManager.getApplicationInfo(blocked, 0)
                    .loadLabel(packageManager).toString().take(40) }.getOrDefault("This app")
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
            var left by remember(session) { mutableLongStateOf(session.remaining(app.clock())) }
            LaunchedEffect(session) {
                while (app.active === session) {
                    left = app.checkExpiry()
                    if (left == 0L) break
                    delay((left - 1) % 1000 + 1)
                }
            }
            val end = DateFormat.getTimeFormat(this).format(Date(System.currentTimeMillis() + left))
            MaterialTheme(colorScheme = night) {
                BackHandler { home() }
                Surface(Modifier.fillMaxSize(), color = tone.background) {
                    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                        val minH = maxHeight
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .heightIn(min = minH)
                                .padding(horizontal = 26.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
                        ) {
                            Brand()
                            StatusPill("Study session active")
                            Emblem(Icons.Default.Lock)
                            Text(
                                "$label is blocked",
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                letterSpacing = (-0.9).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Focus blocked this app so you can keep studying.",
                                fontSize = 16.sp,
                                lineHeight = 23.sp,
                                color = tone.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = tone.surface,
                                border = BorderStroke(1.dp, tone.outlineVariant)
                            ) {
                                Column(
                                    Modifier.padding(vertical = 18.dp, horizontal = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        timerText(left),
                                        style = TextStyle(
                                            fontFeatureSettings = "tnum",
                                            fontSize = 44.sp,
                                            lineHeight = 48.sp,
                                            letterSpacing = (-1.5).sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tone.primary,
                                        maxLines = 1
                                    )
                                    Muted("Time left  ·  Unlocks at $end")
                                }
                            }
                            Action("Back to Home") { home() }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        blocked = intent.getStringExtra(EXTRA).orEmpty()
    }

    override fun onResume() {
        super.onResume()
        app.service?.onReminderShown()
    }

    private fun home() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object { const val EXTRA = "blocked_package" }
}
