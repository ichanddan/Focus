package app.focus.study

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date

// Keep drafts across rotations, without saving the app list to a state bundle.
class SessionDraft : ViewModel() {
    val picked = mutableStateOf<Set<String>>(emptySet())
    private var initialized = false

    fun initialize(lastSelection: Set<String>) {
        if (initialized) return
        initialized = true
        picked.value = lastSelection
    }
}

class MainActivity : ComponentActivity() {
    private val draft by viewModels<SessionDraft>()
    private var refresh by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FocusApplication
        draft.initialize(app.prefs.lastSelection)
        setContent {
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
            MaterialTheme(colorScheme = night) {
                Surface(Modifier.fillMaxSize(), color = tone.background) {
                    FocusScreen(app, refresh, draft)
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
private fun FocusScreen(app: FocusApplication, refresh: Int, draft: SessionDraft) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var page by rememberSaveable {
        mutableStateOf(if (app.welcomed || app.service != null) Page.Home else Page.Welcome)
    }
    var minutes by rememberSaveable { mutableIntStateOf(60) }
    var picked by draft.picked
    var custom by rememberSaveable { mutableStateOf(false) }
    var breakDialog by rememberSaveable { mutableStateOf(false) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    val active = app.active
    val connected = app.service != null
    var requested by rememberSaveable { mutableStateOf(false) }
    var nowWall by remember(refresh) { mutableLongStateOf(System.currentTimeMillis()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        app.countdown.sync()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !requested &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requested = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var left by remember(active) { mutableLongStateOf(active?.remaining(app.clock()) ?: 0L) }
    var breakLeft by remember(active) { mutableLongStateOf(active?.breakRemaining(app.clock()) ?: 0L) }
    LaunchedEffect(active, refresh) {
        if (active != null) {
            while (app.active === active) {
                left = app.checkExpiry()
                val now = app.clock()
                breakLeft = active.breakRemaining(now)
                nowWall = System.currentTimeMillis()
                if (left == 0L) break
                val nextTick = if (breakLeft > 0L) breakLeft else left
                delay((nextTick - 1) % 1000 + 1)
            }
        } else {
            breakLeft = 0L
            while (true) {
                nowWall = System.currentTimeMillis()
                delay(15_000L)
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
    BackHandler(canBack || custom || breakDialog) {
        when {
            breakDialog -> breakDialog = false
            custom -> custom = false
            else -> back()
        }
    }

    val available = apps.orEmpty()
    val eligibleCount = available.count { !it.protected }
    val selected = active?.packages ?: picked
    val chosen = available.filter { it.id in selected }
    val finish = DateFormat.getTimeFormat(context).format(Date(nowWall + (if (active != null) left else minutes * MINUTE)))

    Column(
        Modifier.safeDrawingPadding().imePadding().wrapContentWidth().widthIn(max = 620.dp)
            .fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Unified single top bar
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canBack) {
                IconButton(onClick = back, modifier = Modifier.offset(x = (-8).dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Column(Modifier.weight(1f)) {
                    val headerTitle = when (page) {
                        Page.Pick -> "Choose apps"
                        Page.Review -> "Ready to Focus"
                        Page.Setup -> "Set up blocking"
                        else -> "Focus"
                    }
                    Text(headerTitle, fontSize = 20.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Bold)
                    if (page == Page.Pick && apps != null) {
                        Text("${selected.size} of $eligibleCount eligible selected",
                            fontSize = 12.sp, color = tone.onSurfaceVariant)
                    }
                }
            } else {
                Brand()
                Spacer(Modifier.weight(1f))
            }
        }

        if (active == null && !app.completed && page == Page.Pick) {
            Picker(
                apps = apps,
                selected = selected,
                change = { picked = it },
                done = back,
                profiles = app.prefs.profiles,
                onSaveProfile = app::saveProfile,
                onDeleteProfile = { id ->
                    if (!app.deleteProfile(id)) {
                        Toast.makeText(context, "Couldn’t delete this group. Try again.", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        } else {
            key(page, active, app.completed) {
                when {
                    active != null -> {
                        val onBreak = breakLeft > 0L
                        val breakOptions = active.availableBreakMinutes(app.clock())
                        val breakFinish = DateFormat.getTimeFormat(context).format(Date(nowWall + breakLeft))
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(top = 4.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            when {
                                !connected -> StatusPill("Blocking paused", error = true)
                                onBreak -> StatusPill(
                                    text = "On break  ·  Apps unlocked",
                                    customBg = Amber.copy(alpha = 0.22f),
                                    customFg = Amber
                                )
                                else -> StatusPill("Blocking active  ·  ${selected.size} apps")
                            }
                            if (onBreak) {
                                TimerDial(
                                    label = "BREAK LEFT",
                                    millis = breakLeft,
                                    finish = breakFinish,
                                    fraction = if (active.breakDuration > 0L) breakLeft.toFloat() / active.breakDuration else 0f,
                                    accent = Amber,
                                    endPrefix = "Re-locks at"
                                )
                                Surface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = tone.surface,
                                    border = BorderStroke(1.dp, tone.outlineVariant)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Study timer still running", fontSize = 13.sp, color = tone.onSurfaceVariant)
                                            Text("Ends at $finish", fontSize = 12.sp, color = tone.onSurfaceVariant)
                                        }
                                        Text(timerText(left), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = tone.primary)
                                    }
                                }
                            } else {
                                TimerDial(
                                    label = if (connected) "TIME LEFT" else "TIMER ONLY",
                                    millis = left,
                                    finish = finish,
                                    fraction = left.toFloat() / active.duration,
                                    actionLabel = if (connected && breakOptions.isNotEmpty()) "Take a break" else null,
                                    actionColor = Amber,
                                    onAction = if (connected && breakOptions.isNotEmpty()) ({ breakDialog = true }) else null
                                )
                                if (!connected) {
                                    Surface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = tone.errorContainer,
                                        border = BorderStroke(1.dp, tone.error.copy(alpha = 0.35f))
                                    ) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.Warning, null, tint = tone.error, modifier = Modifier.size(18.dp))
                                                Text("Blocking is off", color = tone.error, fontWeight = FontWeight.Bold)
                                            }
                                            Text("The timer is running, but Focus needs accessibility access to block apps.",
                                                fontSize = 14.sp, lineHeight = 20.sp, color = tone.onBackground)
                                            Action("Restore access") { disclosure = true }
                                        }
                                    }
                                    BatteryTipCard(context)
                                }
                            }
                            if (active.breakEligible && active.breakUsed && !onBreak) {
                                Text("Short break already used for this session", fontSize = 12.sp, color = tone.onSurfaceVariant)
                            }
                            StrictNote(hasBreak = active.breakEligible && !active.breakUsed)
                            SelectedList(chosen, selected, title = if (onBreak) "Paused apps" else "Locked apps")
                        }
                    }

                    app.completed -> {
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val minH = maxHeight
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                                    .heightIn(min = minH).padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
                            ) {
                                Emblem(Icons.Default.Check)
                                Heading("Session complete")
                                Text("Your apps are available again. Take a moment before your next session.",
                                    color = tone.onSurfaceVariant, fontSize = 15.sp, lineHeight = 22.sp,
                                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp))
                                StatusPill("All apps unlocked  ·  No log saved")
                            }
                        }
                        BottomBar {
                            Action("New session") {
                                // Keep last selected apps pre-filled for quick repeat sessions.
                                page = Page.Home
                                app.acknowledge()
                            }
                        }
                    }

                    page == Page.Welcome -> {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(top = 6.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Emblem(Icons.Default.Lock)
                            Heading("Make room for study.")
                            Text("Pick distracting apps and set a strict timer. Focus returns you Home whenever a locked app opens.",
                                color = tone.onSurfaceVariant, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                            FeatureCard(Icons.Default.Lock, "Strict app lock", "No pause or early unlock inside Focus.")
                            FeatureCard(Icons.Default.Notifications, "Live countdown", "Big timer right in your notifications.")
                            FeatureCard(Icons.Default.Check, "Offline & private", "No account, internet, ads or history.")
                        }
                        BottomBar {
                            Action("Get started") {
                                app.welcomed = true
                                page = if (connected) Page.Home else Page.Setup
                            }
                        }
                    }

                    page == Page.Setup -> {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(top = 6.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Muted("Enable Focus once in Android Settings so it can return you Home when a locked app opens.")
                            StepCard("1", "Open Accessibility settings", "Tap the button below and review the disclosure.")
                            StepCard("2", "Choose Focus", "Look under Installed apps or Downloaded apps.")
                            StepCard("3", "Turn on Use Focus", "Return here — Focus connects automatically.")
                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = tone.surfaceVariant) {
                                Text("Sideloaded APK? Android 13+ may ask you to allow Restricted settings in App info first.",
                                    Modifier.padding(14.dp), fontSize = 13.sp, lineHeight = 19.sp, color = tone.onSurfaceVariant)
                            }
                            BatteryTipCard(context)
                        }
                        BottomBar {
                            Action("Set up access") { disclosure = true }
                            TextButton(onClick = { page = Page.Pick }, modifier = Modifier.fillMaxWidth()) {
                                Text("Choose apps first", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    page == Page.Review -> {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(top = 6.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 3-column summary card
                            Surface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = tone.surface,
                                border = BorderStroke(1.dp, tone.outlineVariant)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    SummaryMetric("Duration", lengthText(minutes), Modifier.weight(1f))
                                    Box(Modifier.width(1.dp).height(34.dp).background(tone.outlineVariant))
                                    SummaryMetric("Unlocks", finish, Modifier.weight(1f))
                                    Box(Modifier.width(1.dp).height(34.dp).background(tone.outlineVariant))
                                    SummaryMetric("Locked", "${selected.size}", Modifier.weight(1f))
                                }
                            }
                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = tone.surfaceVariant) {
                                Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Default.Lock, null, Modifier.size(18.dp).padding(top = 2.dp), tint = tone.primary)
                                    Text(
                                        if (minutes > BREAK_ELIGIBLE_MIN)
                                            "Strict mode cannot be ended early. You get 1 short break (${if (minutes >= 30) "1–10" else "1–5"} min) while the study timer keeps running."
                                        else
                                            "Strict mode cannot be paused, edited or ended early in Focus. Android settings can still disable blocking.",
                                        fontSize = 13.sp, lineHeight = 19.sp, color = tone.onSurfaceVariant
                                    )
                                }
                            }
                            SelectedList(chosen, selected, onEdit = { page = Page.Pick })
                            Muted("Still available  ·  Calls, Home, Settings, your keyboard, Focus and essential services.")
                            val allowed = available.filter { !it.protected && it.id !in selected }
                            if (allowed.isNotEmpty()) {
                                var expanded by remember { mutableStateOf(false) }
                                TextButton(onClick = { expanded = !expanded }) {
                                    Text(if (expanded) "Hide available apps" else "View ${allowed.size} other available apps")
                                }
                                if (expanded) {
                                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                                        color = tone.surface, border = BorderStroke(1.dp, tone.outlineVariant)) {
                                        Column { allowed.forEach { AppRow(it) } }
                                    }
                                }
                            }
                        }
                        BottomBar {
                            if (!connected) {
                                Action("Restore access") { disclosure = true }
                                Spacer(Modifier.height(8.dp))
                            }
                            Action("Start Focus", connected && chosen.isNotEmpty() && chosen.size == selected.size) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (app.start(selected, minutes)) {
                                    page = Page.Home
                                } else {
                                    Toast.makeText(context, "Couldn’t start. Check access and your selection.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }

                    else -> {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                .padding(top = 2.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TimerDial("STUDY TIME", minutes * MINUTE, finish)
                            DurationPicker(minutes, { minutes = it }, { custom = true })
                            Surface(
                                onClick = { page = Page.Pick },
                                shape = RoundedCornerShape(22.dp),
                                color = tone.surface,
                                border = BorderStroke(1.dp, tone.outlineVariant)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(44.dp).background(tone.primaryContainer, RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Lock, null, tint = tone.primary)
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text("Apps to lock", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                        Muted(if (selected.isEmpty()) "None selected" else "${selected.size} selected")
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                                        chosen.take(3).forEach { entry ->
                                            entry.icon?.let {
                                                Image(
                                                    it.asImageBitmap(), null,
                                                    Modifier.size(30.dp).background(tone.surface, RoundedCornerShape(9.dp))
                                                        .padding(2.dp).clip(RoundedCornerShape(7.dp))
                                                )
                                            }
                                        }
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Change selection",
                                        tint = tone.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                            if (!connected) {
                                Surface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = tone.errorContainer
                                ) {
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.Warning, null, tint = tone.error, modifier = Modifier.size(18.dp))
                                        Text("Blocking is off — enable accessibility access",
                                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tone.error)
                                    }
                                }
                            }
                            StrictNote(hasBreak = minutes > BREAK_ELIGIBLE_MIN)
                        }
                        BottomBar {
                            if (!connected) {
                                Action("Set up blocking") { page = Page.Setup }
                            } else {
                                Action(if (selected.isEmpty()) "Choose apps" else "Ready to Focus") {
                                    page = if (selected.isEmpty()) Page.Pick else Page.Review
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (custom) {
        CustomEditor(minutes, { custom = false }) { minutes = it; custom = false }
    }

    if (breakDialog && active != null) {
        val opts = active.availableBreakMinutes(app.clock())
        if (opts.isNotEmpty()) {
            BreakDialog(opts, finish, { breakDialog = false }) { chosenMinutes ->
                breakDialog = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (!app.takeBreak(chosenMinutes)) {
                    Toast.makeText(context, "Break isn’t available right now.", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            breakDialog = false
        }
    }

    if (disclosure) AlertDialog(
        onDismissRequest = { disclosure = false },
        title = { Text("Allow accessibility access?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = tone.primaryContainer.copy(alpha = 0.6f)) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Check, null, tint = tone.primary, modifier = Modifier.size(18.dp))
                        Text("Only during a session: checks the opened app’s package name to return you Home and show a reminder.",
                            fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = tone.surfaceVariant) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, null, tint = tone.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Text("Never reads screen contents, messages, typing, activity history or anything online. Turn off anytime in Settings.",
                            fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    disclosure = false
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .onFailure { Toast.makeText(context, "Open Settings → Accessibility → Focus", Toast.LENGTH_LONG).show() }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink)
            ) { Text("Agree & open settings", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = { disclosure = false }) { Text("Not now") } }
    )
}

@Composable
private fun BottomBar(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        HorizontalDivider(color = tone.outlineVariant)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = tone.onSurfaceVariant)
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FeatureCard(icon: ImageVector, title: String, subtitle: String) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = tone.surface,
        border = BorderStroke(1.dp, tone.outlineVariant)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(tone.primaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tone.primary, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 13.sp, color = tone.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StepCard(number: String, title: String, subtitle: String) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = tone.surface,
        border = BorderStroke(1.dp, tone.outlineVariant)
    ) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(28.dp).background(tone.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center) {
                Text(number, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tone.primary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 13.sp, lineHeight = 18.sp, color = tone.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BatteryTipCard(context: android.content.Context) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = tone.surface,
        border = BorderStroke(1.dp, tone.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.battery_tip_title), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.battery_tip_text), fontSize = 13.sp, lineHeight = 18.sp, color = tone.onSurfaceVariant)
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(android.net.Uri.fromParts("package", context.packageName, null))
                            )
                        }
                    }
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) { Text("Open battery settings", fontWeight = FontWeight.Bold) }
        }
    }
}
