package app.focus.study

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import java.util.Date

class FocusWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateOne(context, manager, it) }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FocusWidget::class.java))
            if (ids.isNotEmpty()) ids.forEach { updateOne(context, manager, it) }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val app = context.applicationContext as? FocusApplication
            val now = app?.clock()
            val session = app?.active
            val left = if (session != null && now != null) session.remaining(now) else 0L
            val breakLeft = if (session != null && now != null) session.breakRemaining(now) else 0L
            val connected = app?.service != null
            val onBreak = connected && breakLeft > 0L

            val views = RemoteViews(context.packageName, R.layout.widget_focus)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)

            if (session != null && left > 0L && now != null) {
                val endMs = now.wall + if (onBreak) breakLeft else left
                val time = DateFormat.getTimeFormat(context).format(Date(endMs))
                val appsCount = session.packages.size
                val status = when {
                    !connected -> context.getString(R.string.widget_paused)
                    onBreak -> context.getString(R.string.widget_break)
                    else -> context.getString(R.string.widget_active)
                }
                val sub = when {
                    !connected -> context.getString(R.string.widget_tap_restore)
                    onBreak -> context.getString(R.string.widget_relocks, time)
                    else -> context.resources.getQuantityString(R.plurals.widget_apps_until, appsCount, appsCount, time)
                }
                val colorRes = when {
                    !connected -> R.color.countdown_error
                    onBreak -> R.color.countdown_break
                    else -> R.color.countdown_green
                }
                views.setTextViewText(R.id.widget_title, status)
                views.setTextColor(R.id.widget_title, context.getColor(colorRes))
                views.setTextViewText(R.id.widget_subtitle, sub)
                views.setViewVisibility(R.id.widget_timer, View.VISIBLE)
                views.setViewVisibility(R.id.widget_cta, View.GONE)
                views.setTextColor(R.id.widget_timer, context.getColor(colorRes))
                views.setChronometerCountDown(R.id.widget_timer, true)
                views.setChronometer(
                    R.id.widget_timer,
                    SystemClock.elapsedRealtime() + if (onBreak) breakLeft else left,
                    null,
                    true
                )
            } else {
                val readyCount = app?.prefs?.lastSelection?.size ?: 0
                views.setTextViewText(R.id.widget_title, context.getString(R.string.app_name))
                views.setTextColor(R.id.widget_title, context.getColor(R.color.countdown_title))
                views.setTextViewText(
                    R.id.widget_subtitle,
                    if (readyCount > 0) context.resources.getQuantityString(R.plurals.widget_ready_count, readyCount, readyCount)
                    else context.getString(R.string.widget_ready_empty)
                )
                views.setViewVisibility(R.id.widget_timer, View.GONE)
                views.setViewVisibility(R.id.widget_cta, View.VISIBLE)
            }
            manager.updateAppWidget(id, views)
        }
    }
}
