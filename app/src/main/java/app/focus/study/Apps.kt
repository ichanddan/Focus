package app.focus.study

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.net.toUri
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.graphics.drawable.toBitmap

data class AppEntry(val id: String, val label: String, val icon: Bitmap?, val protected: Boolean)

@Suppress("DEPRECATION")
fun protectedPackages(context: Context): Set<String> = buildSet {
    add(context.packageName)
    addAll(listOf("android", "com.android.systemui", "com.android.settings", "com.android.phone",
        "com.android.emergency", "com.android.server.telecom", "com.android.incallui",
        "com.google.android.permissioncontroller", "com.android.permissioncontroller"))
    val pm = context.packageManager
    listOf(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        Intent(Settings.ACTION_SETTINGS),
        Intent(Intent.ACTION_DIAL, "tel:".toUri())
    ).forEach { intent ->
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).forEach {
            add(it.activityInfo.packageName)
        }
    }
    context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
    Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.let(ComponentName::unflattenFromString)?.packageName?.let(::add)
}

@Suppress("DEPRECATION")
fun loadApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val protected = protectedPackages(context)
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val size = (context.resources.displayMetrics.density * 40).toInt().coerceIn(40, 144)
    return pm.queryIntentActivities(intent, 0)
        .distinctBy { it.activityInfo.packageName }
        .map { info ->
            val id = info.activityInfo.packageName
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(id)
            val icon = runCatching { info.loadIcon(pm).mutate().toBitmap(size, size) }.getOrNull()
            AppEntry(id, label, icon, id in protected)
        }.sortedWith(compareBy<AppEntry> { it.protected }.thenBy { it.label.lowercase() })
}
