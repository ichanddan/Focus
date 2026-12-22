package app.focus.study

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
            if (session == null || blocked !in session.packages || app.service == null) {
                LaunchedEffect(Unit) { finish() }
                return@setContent
            }
            val label = remember(blocked) {
                runCatching { packageManager.getApplicationInfo(blocked, 0)
                    .loadLabel(packageManager).toString().take(40) }.getOrDefault("This app")
            }
            val dark = app.darkOverride ?: isSystemInDarkTheme()
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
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
            MaterialTheme(colorScheme = if (dark) night else pale) {
                BackHandler { home() }
                Surface(Modifier.fillMaxSize(), color = tone.background) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                        .padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
                        Brand()
                        Emblem(Icons.Default.Lock)
                        Text("$label is blocked", fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-1).sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("Focus blocked this app so you can keep studying.", fontSize = 17.sp,
                            lineHeight = 24.sp, color = tone.onSurfaceVariant, textAlign = TextAlign.Center)
                        Text(timerText(left), fontSize = 46.sp, lineHeight = 50.sp,
                            fontWeight = FontWeight.Bold, color = tone.primary)
                        Muted("Time left  ·  Unlocks at $end")
                        Action("Back to Home") { home() }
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
