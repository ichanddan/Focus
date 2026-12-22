package app.focus.study

import android.Manifest
import android.os.Build
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date

// Keep drafts across rotations, without saving the app list to a state bundle.
class SessionDraft : ViewModel() {
    val picked = mutableStateOf<Set<String>>(emptySet())
}

class MainActivity : ComponentActivity() {
    private val draft by viewModels<SessionDraft>()
    private var refresh by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FocusApplication
        setContent {
            val dark = app.darkOverride ?: isSystemInDarkTheme()
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            MaterialTheme(colorScheme = if (dark) night else pale) {
                Surface(Modifier.fillMaxSize(), color = tone.background) {
                    FocusScreen(app, dark, refresh, draft)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as FocusApplication
        app.checkExpiry()
        if (app.active != null) app.countdown.sync()
        refresh++
    }
}

private enum class Page { Welcome, Setup, Home, Pick, Review }

@Composable
private fun FocusScreen(app: FocusApplication, dark: Boolean, refresh: Int, draft: SessionDraft) {
    val context = LocalContext.current
    var page by rememberSaveable {
        mutableStateOf(if (app.welcomed || app.service != null) Page.Home else Page.Welcome)
    }
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var picked by draft.picked
    var custom by rememberSaveable { mutableStateOf(false) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    val active = app.active
    val connected = app.service != null
    var notifications by remember(refresh) { mutableStateOf(app.countdown.enabled()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications = app.countdown.enabled()
        app.countdown.sync()
    }
    fun enableCountdown() {
        if (Build.VERSION.SDK_INT >= 33 && !requested &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requested = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }.onFailure { Toast.makeText(context, "Open Focus notification settings", Toast.LENGTH_SHORT).show() }
        }
    }
    var left by remember(active) { mutableLongStateOf(active?.remaining(app.clock()) ?: 0L) }
    LaunchedEffect(active, refresh) {
        if (active != null) {
            while (app.active === active) {
                left = app.checkExpiry()
                if (left == 0L) break
                delay((left - 1) % 1000 + 1)
            }
        }
    }
    val showApps = page in listOf(Page.Home, Page.Pick, Page.Review) || active != null
    LaunchedEffect(refresh, showApps) {
        if (showApps) {
            val entries = withContext(Dispatchers.IO) { loadApps(app) }
            apps = entries
            val eligible = entries.filterNot { it.protected }.map { it.id }.toSet()
            picked = picked.intersect(eligible)
            if (picked.isEmpty() && page == Page.Review) page = Page.Home
        }
    }
    LaunchedEffect(connected) {
        if (connected && page == Page.Setup) page = Page.Home
    }
    val back = {
        page = when (page) {
            Page.Pick, Page.Review, Page.Setup -> Page.Home
            else -> page
        }
    }
    val canBack = active == null && !app.completed && page in listOf(Page.Pick, Page.Review, Page.Setup)
    BackHandler(canBack || custom) { if (custom) custom = false else back() }
    val available = apps.orEmpty()
    val selected = active?.packages ?: picked
    val chosen = available.filter { it.id in selected }
    val finish = DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() +
        (if (active != null) left else minutes * MINUTE)))
    Column(Modifier.safeDrawingPadding().imePadding().wrapContentWidth().widthIn(max = 620.dp).fillMaxSize()
        .padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canBack) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            } else {
                Brand()
            }
            if (canBack) Text("Focus", fontSize = 23.sp, letterSpacing = (-.8).sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (page == Page.Home && !app.completed) {
                IconButton(onClick = {
                    if (notifications) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                    } else enableCountdown()
                }) {
                    BadgedBox(badge = { if (!notifications) Badge(containerColor = Green) }) {
                        Icon(Icons.Default.Notifications, "Countdown notifications", tint = tone.onBackground)
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            ThemeButton(dark) { app.darkOverride = !dark }
        }
        if (active == null && !app.completed && page == Page.Pick) {
            Picker(apps, selected, { picked = it }, back)
        } else {
            key(page, active, app.completed) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(top = 4.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when {
                        active != null -> {
                            TimerDial(if (connected) "TIME LEFT" else "TIMER ONLY", left, finish, left.toFloat()/active.duration)
                            if (!connected) {
                                Text("Blocking is off", color = tone.error, fontWeight = FontWeight.Bold)
                                Muted("The timer is running, but Focus needs accessibility access to block apps.")
                                Action("Restore access") { disclosure = true }
                            }
                            if (!notifications) CountdownRow { enableCountdown() }
                            StrictNote()
                            SelectedList(chosen, selected)
                        }
                        app.completed -> {
                            Emblem(Icons.Default.Check)
                            Heading("Session complete")
                            Muted("Your apps are available again. Take a moment before your next session.")
                            Action("New session") {
                                picked = emptySet()
                                page = Page.Home
                                app.acknowledge()
                            }
                        }
                        page == Page.Welcome -> {
                            Emblem(Icons.Default.Lock)
                            Heading("Make room for study.")
                            Muted("Pick your distractions and set a timer. Focus sends you Home and shows a reminder when a locked app opens. You might briefly see the app.")
                            Muted("No account, internet or history. Only your active timer and selected app IDs are stored privately on this phone until the session ends.")
                            Action("Get started") {
                                app.welcomed = true
                                page = if (connected) Page.Home else Page.Setup
                            }
                        }
                        page == Page.Setup -> {
                            Heading("Set up blocking")
                            Muted("1. Open Accessibility settings.\n\n2. Look under Installed apps or Downloaded apps and choose Focus.\n\n3. Turn on Use Focus and come back here.")
                            Action("Set up access") { disclosure = true }
                            TextButton(onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Choose apps first") }
                        }
                        page == Page.Review -> {
                            Heading("Ready to lock?")
                            Text("${lengthText(minutes)}  ·  Until $finish", fontSize = 21.sp, fontWeight = FontWeight.Medium)
                            Muted("Strict mode cannot be paused, edited or ended early in Focus. Android settings can still disable blocking.")
                            if (!notifications) CountdownRow { enableCountdown() }
                            else Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Notifications, null, tint = tone.primary)
                                Spacer(Modifier.width(8.dp))
                                Muted("Live countdown in notifications")
                            }
                            SelectedList(chosen, selected)
                            Muted("Still available  ·  Calls, Home, Settings, your keyboard, Focus and other essential services.")
                            val allowed = available.filter { !it.protected && it.id !in selected }
                            if (allowed.isNotEmpty()) {
                                var expanded by remember { mutableStateOf(false) }
                                TextButton(onClick = { expanded = !expanded }) {
                                    Text(if (expanded) "Hide available apps" else "View ${allowed.size} other available apps")
                                }
                                if (expanded) allowed.forEach { AppRow(it) }
                            }
                            if (!connected) Action("Restore access") { disclosure = true }
                            Action("Start strict session", connected && chosen.isNotEmpty() && chosen.size == selected.size) {
                                if (app.start(selected, minutes)) {
                                    picked = emptySet()
                                    page = Page.Home
                                } else Toast.makeText(context, "Couldn’t start. Check access and your selection.", Toast.LENGTH_LONG).show()
                            }
                            TextButton(onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Go back") }
                        }
                        else -> {
                            TimerDial("STUDY TIME", minutes * MINUTE, finish)
                            if (custom) {
                                CustomEditor(minutes, { custom = false }) { minutes = it; custom = false }
                                return@Column
                            }
                            DurationPicker(minutes, { minutes = it }, { custom = true })
                            Surface(onClick = { page = Page.Pick }, shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, tone.outlineVariant)) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(46.dp).background(tone.primaryContainer, RoundedCornerShape(15.dp)),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Lock, null, tint = tone.primary)
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text("Apps to lock", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                        Muted(if (selected.isEmpty()) "None selected" else "${selected.size} selected")
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) {
                                        chosen.take(3).forEach { entry ->
                                            entry.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp)
                                                .background(tone.surface, CircleShape).padding(2.dp)) }
                                        }
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Change selection", tint = tone.onSurfaceVariant)
                                }
                            }
                            StrictNote()
                            if (!connected) {
                                Text("Blocking is off", color = tone.error)
                                Action("Set up blocking") { page = Page.Setup }
                            } else {
                                Action(if (selected.isEmpty()) "Choose apps" else "Review session") {
                                    if (selected.isEmpty()) page = Page.Pick else {
                                        page = Page.Review
                                        if (Build.VERSION.SDK_INT >= 33 && !notifications && !requested) enableCountdown()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (disclosure) AlertDialog(
        onDismissRequest = { disclosure = false },
        title = { Text("Allow accessibility access?") },
        text = { Text("During a session, Focus uses Android’s Accessibility Service to detect the package name of a selected app when it opens and show a study reminder after returning you Home.\n\nFocus does not read your screen, messages or typing. It keeps no activity log and sends nothing off your phone. You can turn this access off in Settings at any time.") },
        confirmButton = {
            TextButton(onClick = {
                disclosure = false
                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    .onFailure { Toast.makeText(context, "Open Settings → Accessibility → Focus", Toast.LENGTH_LONG).show() }
            }) { Text("Agree & open settings") }
        },
        dismissButton = { TextButton(onClick = { disclosure = false }) { Text("Not now") } }
    )
}

@Composable
fun CountdownRow(enable: () -> Unit) {
    Surface(onClick = enable, color = tone.surface, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Notifications, null, tint = tone.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Countdown is off", fontWeight = FontWeight.SemiBold)
                Muted("Show time left in notifications")
            }
            Text("Enable", color = tone.primary, fontWeight = FontWeight.Bold)
        }
    }
}
