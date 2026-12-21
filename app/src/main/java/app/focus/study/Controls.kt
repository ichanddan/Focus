package app.focus.study

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TimerArt(dark: Boolean, label: String, millis: Long) {
    Landscape(dark, Modifier.fillMaxWidth().heightIn(min = 240.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val value = timerText(millis)
                val scale = if (value.length > 5) 5.5f else 4.3f
                val size = with(androidx.compose.ui.platform.LocalDensity.current) {
                    (maxWidth / scale).toSp().value.coerceAtMost(76f).sp
                }
                Text(value, fontSize = size, lineHeight = size * 1.24f, maxLines = 1,
                    letterSpacing = (-2).sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun DurationPicker(minutes: Int, select: (Int) -> Unit, custom: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Duration", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = custom) { Text("Custom") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(25, 45, 60, 90).forEach { m ->
                val picked = minutes == m
                Surface(onClick = { select(m) }, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(15.dp), color = if (picked) tone.primary else tone.surfaceVariant) {
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        Text("$m min", fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun CustomEditor(initial: Int, dismiss: () -> Unit, accept: (Int) -> Unit) {
    var hours by rememberSaveable { mutableStateOf((initial / 60).toString()) }
    var mins by rememberSaveable { mutableStateOf((initial % 60).toString()) }
    val total = customDuration(hours, mins)
    Surface(shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Custom duration", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("Hours", "Minutes").forEachIndexed { index, label ->
                        OutlinedTextField(if (index == 0) hours else mins, { input ->
                            if (input.length <= 2 && input.all(Char::isDigit)) {
                                if (index == 0) hours = input else mins = input
                            }
                        }, Modifier.weight(1f), singleLine = true, label = { Text(label) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                }
                Text("Choose 1 minute to 24 hours.", color = if (total == null) tone.error else tone.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = dismiss) { Text("Cancel") }
                    Button(onClick = { total?.let(accept) }, enabled = total != null) { Text("Set duration") }
                }
        }
    }
}

@Composable
fun AppRow(app: AppEntry, selected: Boolean? = null, toggle: () -> Unit = {}) {
    val selectable = selected != null && !app.protected
    Row(Modifier.fillMaxWidth().then(if (selectable) Modifier.clickable(onClick = toggle) else Modifier)
        .padding(vertical = 10.dp, horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (app.icon != null) Image(app.icon.asImageBitmap(), null, Modifier.size(40.dp))
        else Icon(Icons.Default.Star, null, Modifier.size(40.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(app.label, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            if (app.protected) Muted("Always available")
        }
        if (selectable) Checkbox(checked = selected == true, onCheckedChange = null)
    }
}

@Composable
fun SelectedList(chosen: List<AppEntry>, selected: Set<String>) {
    Column {
        Text("Selected apps (${selected.size})", fontWeight = FontWeight.SemiBold)
        var expanded by remember { mutableStateOf(false) }
        chosen.take(if (expanded) chosen.size else 4).forEach { AppRow(it) }
        if (chosen.size > 4) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Show fewer apps" else "Show all ${chosen.size} selected apps")
            }
        }
        val missing = selected - chosen.map { it.id }.toSet()
        missing.forEach { Muted(it) }
    }
}

@Composable
fun ColumnScope.Picker(apps: List<AppEntry>?, selected: Set<String>, change: (Set<String>) -> Unit, done: () -> Unit) {
    var search by remember { mutableStateOf("") }
    val eligible = remember(apps) { apps.orEmpty().filterNot { it.protected }.map { it.id }.toSet() }
    val visible = remember(apps, search) { apps.orEmpty().filter { it.label.contains(search.trim(), true) } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading("Choose apps")
        Muted("Calls, Home, Settings and essential services stay available.")
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(17.dp), placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (search.isNotEmpty()) IconButton({ search = "" }) { Icon(Icons.Default.Close, "Clear search") }
            })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ change(eligible) }, enabled = eligible.isNotEmpty()) { Text("Select all (${eligible.size})") }
            TextButton({ change(emptySet()) }, enabled = selected.isNotEmpty()) { Text("Clear all") }
        }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        when {
            apps == null -> item { CircularProgressIndicator() }
            visible.isEmpty() -> item { Muted("No matching apps") }
            else -> items(visible, key = { it.id }) { entry ->
                val checked = entry.id in selected
                AppRow(entry, checked) {
                    change(if (checked) selected - entry.id else selected + entry.id)
                }
            }
        }
    }
    Box(Modifier.padding(vertical = 12.dp)) {
        Action("Done  ·  ${selected.size} selected", click = done)
    }
}
