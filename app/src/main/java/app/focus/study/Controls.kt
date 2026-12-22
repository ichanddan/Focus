package app.focus.study

import android.text.format.DateFormat
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs

private val HOME_PRESETS = listOf(2, 5, 60)

@Composable
fun DurationPicker(minutes: Int, select: (Int) -> Unit, custom: () -> Unit) {
    val isCustom = minutes !in HOME_PRESETS
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Duration", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = custom) {
                Icon(Icons.Default.Edit, null, Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isCustom) "Custom (${lengthText(minutes)})" else "Custom", fontWeight = FontWeight.SemiBold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HOME_PRESETS.forEach { m ->
                val picked = minutes == m
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        select(m)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = if (picked) Green else tone.surface,
                    contentColor = if (picked) Ink else tone.onSurface,
                    border = if (picked) null else BorderStroke(1.dp, tone.outlineVariant)
                ) {
                    Box(Modifier.heightIn(min = 50.dp), contentAlignment = Alignment.Center) {
                        Text("$m min", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomEditor(initial: Int, dismiss: () -> Unit, accept: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clamped = initial.coerceIn(1, 12 * 60 + 59)
    var hours by rememberSaveable { mutableIntStateOf(clamped / 60) }
    var mins by rememberSaveable { mutableIntStateOf(clamped % 60) }
    val hoursItems = remember { (0..12).map { it.toString() } }
    val minsItems = remember { (0..59).map { "%02d".format(it) } }
    val hoursState = rememberLazyListState(initialFirstVisibleItemIndex = hours)
    val minsState = rememberLazyListState(initialFirstVisibleItemIndex = mins)
    var suppressHoursSync by remember { mutableStateOf(false) }
    var suppressMinsSync by remember { mutableStateOf(false) }
    var hoursScrollJob by remember { mutableStateOf<Job?>(null) }
    var minsScrollJob by remember { mutableStateOf<Job?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val total = hours * 60 + mins
    val valid = total >= 1
    val finishText = if (valid) {
        DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() + total * MINUTE))
    } else "—"

    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = tone.surface,
        contentColor = tone.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = tone.onSurfaceVariant.copy(alpha = 0.4f)) }
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Custom duration", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (valid) "Unlocks around $finishText" else "Choose at least 1 minute",
                        fontSize = 12.sp,
                        color = if (valid) tone.onSurfaceVariant else tone.error
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (valid) tone.primaryContainer else tone.errorContainer
                ) {
                    Text(
                        if (valid) lengthText(total) else "0 min",
                        Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        color = if (valid) tone.primary else tone.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Quick preset chips that smoothly spin the wheels
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15 to "15m", 60 to "1h", 90 to "1.5h", 120 to "2h", 180 to "3h").forEach { (preset, lbl) ->
                    val active = total == preset
                    Surface(
                        onClick = {
                            val h = preset / 60
                            val m = preset % 60
                            hours = h
                            mins = m
                            hoursScrollJob?.cancel()
                            minsScrollJob?.cancel()
                            suppressHoursSync = true
                            suppressMinsSync = true
                            hoursScrollJob = scope.launch {
                                try {
                                    hoursState.animateScrollToItem(h)
                                } finally {
                                    suppressHoursSync = false
                                }
                            }
                            minsScrollJob = scope.launch {
                                try {
                                    minsState.animateScrollToItem(m)
                                } finally {
                                    suppressMinsSync = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        color = if (active) tone.primaryContainer else tone.surfaceVariant
                    ) {
                        Box(Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Text(
                                lbl,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) tone.primary else tone.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // iOS-style 3D Wheel / Drum Picker
            val itemHeight = 44.dp
            Box(Modifier.fillMaxWidth().height(itemHeight * 5), contentAlignment = Alignment.Center) {
                Surface(
                    Modifier.fillMaxWidth().height(itemHeight),
                    shape = RoundedCornerShape(16.dp),
                    color = Green.copy(alpha = 0.13f),
                    border = BorderStroke(1.5.dp, tone.primary.copy(alpha = 0.38f))
                ) {}
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        WheelColumn(
                            items = hoursItems,
                            state = hoursState,
                            selectedIndex = hours,
                            suppressSync = suppressHoursSync,
                            onSelectedChange = { hours = it },
                            modifier = Modifier.weight(1f)
                        )
                        Text("hr", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tone.primary,
                            modifier = Modifier.width(34.dp).padding(end = 6.dp))
                    }
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        WheelColumn(
                            items = minsItems,
                            state = minsState,
                            selectedIndex = mins,
                            suppressSync = suppressMinsSync,
                            onSelectedChange = { mins = it },
                            modifier = Modifier.weight(1f)
                        )
                        Text("min", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tone.primary,
                            modifier = Modifier.width(36.dp).padding(end = 4.dp))
                    }
                }
            }

            Text(
                if (valid) "Scroll either wheel or tap a quick time" else "Minimum duration is 1 minute",
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = if (valid) tone.onSurfaceVariant else tone.error
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = dismiss,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = tone.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = tone.onSurface)
                    }
                }
                Button(
                    onClick = { if (valid) accept(total) },
                    enabled = valid,
                    modifier = Modifier.weight(1.4f).heightIn(min = 50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Set duration", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun WheelColumn(
    items: List<String>,
    state: LazyListState,
    selectedIndex: Int,
    suppressSync: Boolean,
    onSelectedChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 44.dp
    val density = LocalDensity.current
    val itemHeightPx = with(density) { itemHeight.toPx() }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val isDragged by state.interactionSource.collectIsDraggedAsState()
    var userScrolling by remember { mutableStateOf(false) }

    val centeredIndex by remember(state, items.size) {
        derivedStateOf {
            val info = state.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo
                .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                ?.index
                ?.coerceIn(0, items.lastIndex)
                ?: selectedIndex
        }
    }

    LaunchedEffect(isDragged) {
        if (isDragged) userScrolling = true
    }

    val currentOnSelectedChange by rememberUpdatedState(onSelectedChange)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentSuppressSync by rememberUpdatedState(suppressSync)
    LaunchedEffect(state, items.size) {
        snapshotFlow { Triple(state.isScrollInProgress, centeredIndex, userScrolling) }
            .distinctUntilChanged()
            .collect { (scrolling, idx, fromUser) ->
                if (fromUser && !currentSuppressSync) {
                    if (idx != currentSelectedIndex) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnSelectedChange(idx)
                    }
                    if (!scrolling && !isDragged) userScrolling = false
                }
            }
    }

    val activeColor = tone.onSurface
    val idleColor = tone.onSurfaceVariant

    LazyColumn(
        state = state,
        flingBehavior = fling,
        contentPadding = PaddingValues(vertical = itemHeight * 2),
        modifier = modifier.height(itemHeight * 5)
    ) {
        itemsIndexed(items) { index, label ->
            val isSelected = index == centeredIndex
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        userScrolling = false
                        if (index != currentSelectedIndex) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnSelectedChange(index)
                        }
                        scope.launch { state.animateScrollToItem(index) }
                    }
                    .graphicsLayer {
                        val info = state.layoutInfo
                        val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                        val dist = if (itemInfo != null && itemHeightPx > 0f) {
                            ((itemInfo.offset + itemInfo.size / 2f) - viewportCenter) / itemHeightPx
                        } else 0f
                        val absDist = abs(dist)
                        rotationX = (dist * -24f).coerceIn(-68f, 68f)
                        val s = (1f - absDist * 0.11f).coerceAtLeast(0.72f)
                        scaleX = s
                        scaleY = s
                        alpha = (1f - absDist * 0.34f).coerceAtLeast(0.18f)
                        cameraDistance = 12f * density.density
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        fontSize = 24.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) activeColor else idleColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AppRow(app: AppEntry, selected: Boolean? = null, toggle: () -> Unit = {}) {
    val selectable = selected != null && !app.protected
    val rowBg = if (selectable && selected == true) tone.primaryContainer.copy(alpha = 0.42f) else Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .background(rowBg)
            .then(if (selectable) Modifier.clickable(onClick = toggle) else Modifier)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (app.icon != null) {
            Image(app.icon.asImageBitmap(), null, Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)))
        } else {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(tone.surfaceVariant),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Star, null, Modifier.size(22.dp), tint = tone.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(app.label, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            when {
                app.protected -> Text("Always available", fontSize = 12.sp, color = tone.onSurfaceVariant)
                selectable && selected == true -> Text("Locked during session", fontSize = 12.sp, color = tone.primary)
            }
        }
        when {
            app.protected && selected != null -> Surface(shape = CircleShape, color = tone.surfaceVariant) {
                Text("Safe", Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tone.onSurfaceVariant)
            }
            selectable -> Checkbox(
                checked = selected == true,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(checkedColor = Green, checkmarkColor = Ink)
            )
        }
    }
}

@Composable
fun SelectedList(chosen: List<AppEntry>, selected: Set<String>, title: String = "Selected apps", onEdit: (() -> Unit)? = null) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = tone.surface,
        border = BorderStroke(1.dp, tone.outlineVariant)
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$title (${selected.size})", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                if (onEdit != null) {
                    TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text("Edit", fontWeight = FontWeight.Bold)
                    }
                }
            }
            var expanded by remember { mutableStateOf(false) }
            val shown = chosen.take(if (expanded) chosen.size else 4)
            shown.forEachIndexed { idx, entry ->
                AppRow(entry)
                if (idx < shown.lastIndex) HorizontalDivider(color = tone.outlineVariant, modifier = Modifier.padding(horizontal = 12.dp))
            }
            if (chosen.size > 4) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.padding(horizontal = 6.dp)) {
                    Text(if (expanded) "Show fewer apps" else "Show all ${chosen.size} selected apps", fontWeight = FontWeight.SemiBold)
                }
            }
            val missing = selected - chosen.map { it.id }.toSet()
            missing.forEach {
                Text(it, Modifier.padding(horizontal = 14.dp, vertical = 4.dp), fontSize = 13.sp, color = tone.onSurfaceVariant)
            }
        }
    }
}

private enum class PickerFilter { All, Selected, Safe }

@Composable
fun ColumnScope.Picker(
    apps: List<AppEntry>?,
    selected: Set<String>,
    change: (Set<String>) -> Unit,
    done: () -> Unit,
    profiles: List<AppProfile> = emptyList(),
    onSaveProfile: ((String, Set<String>) -> Boolean)? = null,
    onDeleteProfile: ((String) -> Unit)? = null
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PickerFilter.All) }
    var saveDialog by remember { mutableStateOf(false) }
    val eligible = remember(apps) { apps.orEmpty().filterNot { it.protected }.map { it.id }.toSet() }
    val safeCount = remember(apps) { apps.orEmpty().count { it.protected } }
    val visible = remember(apps, search, filter, selected) {
        val q = search.trim()
        apps.orEmpty().filter { entry ->
            val matchText = q.isEmpty() || entry.label.contains(q, true)
            val matchTab = when (filter) {
                PickerFilter.All -> true
                PickerFilter.Selected -> entry.id in selected
                PickerFilter.Safe -> entry.protected
            }
            matchText && matchTab
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(17.dp),
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (search.isNotEmpty()) IconButton({ search = "" }) { Icon(Icons.Default.Close, "Clear search") }
            }
        )
        if (profiles.isNotEmpty() || (onSaveProfile != null && selected.isNotEmpty())) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                profiles.forEach { profile ->
                    val validIds = profile.packages.intersect(eligible)
                    val active = validIds.isNotEmpty() && selected == validIds
                    Surface(
                        onClick = { change(validIds) },
                        shape = CircleShape,
                        color = if (active) tone.primaryContainer else tone.surface,
                        border = BorderStroke(1.dp, if (active) Green else tone.outlineVariant)
                    ) {
                        Row(
                            Modifier.padding(start = 11.dp, end = if (onDeleteProfile != null) 6.dp else 11.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                "${profile.name} (${validIds.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) tone.primary else tone.onSurface
                            )
                            if (onDeleteProfile != null) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Delete ${profile.name}",
                                    modifier = Modifier.size(14.dp).clickable { onDeleteProfile(profile.id) },
                                    tint = tone.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (onSaveProfile != null && selected.isNotEmpty()) {
                    Surface(
                        onClick = { saveDialog = true },
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, tone.primary.copy(alpha = 0.6f))
                    ) {
                        Text(
                            "+ Save group",
                            Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = tone.primary
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(PickerFilter.All, "All (${apps.orEmpty().size})", true),
                Triple(PickerFilter.Selected, "Selected (${selected.size})", true),
                Triple(PickerFilter.Safe, "Safe ($safeCount)", true)
            ).forEach { (tab, label, _) ->
                val active = filter == tab
                Surface(
                    onClick = { filter = tab },
                    shape = CircleShape,
                    color = if (active) tone.primaryContainer else tone.surfaceVariant
                ) {
                    Text(
                        label,
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) tone.primary else tone.onSurfaceVariant
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton({ change(eligible) }, enabled = eligible.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                Text("Select all (${eligible.size})", fontWeight = FontWeight.Bold)
            }
            TextButton({ change(emptySet()) }, enabled = selected.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                Text("Clear all")
            }
        }
    }

    Surface(
        Modifier.weight(1f).fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = tone.surface,
        border = BorderStroke(1.dp, tone.outlineVariant)
    ) {
        when {
            apps == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Green)
            }
            visible.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Muted(if (filter == PickerFilter.Selected && selected.isEmpty()) "No apps selected yet" else "No matching apps")
            }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(visible, key = { _, it -> it.id }) { idx, entry ->
                    val checked = entry.id in selected
                    AppRow(entry, checked) {
                        change(if (checked) selected - entry.id else selected + entry.id)
                    }
                    if (idx < visible.lastIndex) {
                        HorizontalDivider(color = tone.outlineVariant, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp)) {
        HorizontalDivider(color = tone.outlineVariant)
        Spacer(Modifier.height(10.dp))
        Action("Done  ·  ${selected.size} selected", click = done)
    }

    if (saveDialog && onSaveProfile != null) {
        var name by remember { mutableStateOf("") }
        var saveFailed by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text("Save app group", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save ${selected.size} selected apps for quick one-tap reuse (stored locally).",
                        fontSize = 13.sp, color = tone.onSurfaceVariant)
                    OutlinedTextField(
                        name,
                        {
                            if (it.length <= 24) {
                                name = it
                                saveFailed = false
                            }
                        },
                        isError = saveFailed,
                        singleLine = true,
                        placeholder = { Text("e.g. Social, Exam Mode") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (saveFailed) Text("Couldn’t save this group. Try again.", color = tone.error)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        saveFailed = !onSaveProfile(name.trim(), selected)
                        if (!saveFailed) saveDialog = false
                    },
                    enabled = name.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { saveDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun BreakDialog(
    options: List<Int>,
    studyEndsAt: String,
    dismiss: () -> Unit,
    confirm: (Int) -> Unit
) {
    var chosen by rememberSaveable(options) { mutableIntStateOf(options.first()) }
    val context = LocalContext.current
    val relockAt = DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() + chosen * MINUTE))

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).widthIn(max = 520.dp),
            shape = RoundedCornerShape(26.dp),
            color = tone.surface,
            border = BorderStroke(1.dp, tone.outlineVariant)
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Take a short break", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = Amber.copy(alpha = 0.16f)) {
                        Text("1 break left", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Amber)
                    }
                }
                Text("Selected apps will unlock temporarily and re-lock automatically. Your main study timer keeps running until $studyEndsAt.",
                    fontSize = 13.sp, lineHeight = 19.sp, color = tone.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { m ->
                        val active = chosen == m
                        Surface(
                            onClick = { chosen = m },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) Amber.copy(alpha = 0.25f) else tone.surfaceVariant,
                            border = if (active) BorderStroke(1.5.dp, Amber) else null
                        ) {
                            Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text("$m min", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = if (active) Amber else tone.onSurface)
                            }
                        }
                    }
                }
                Text("Re-locks automatically at $relockAt", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Amber)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = dismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { confirm(chosen) },
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Start break", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
