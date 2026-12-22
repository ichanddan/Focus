package app.focus.study

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import android.text.format.DateFormat
import android.widget.RemoteViews
import java.util.Date

class Countdown(private val app: FocusApplication) {
    private val manager = app.getSystemService(NotificationManager::class.java)
    init {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Study countdown",
            NotificationManager.IMPORTANCE_LOW).apply {
            description = "Live time left until your selected apps unlock"
            setShowBadge(false)
        })
        manager.createNotificationChannel(NotificationChannel(COMPLETE_CHANNEL, "Session complete",
            NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Alerts you when a strict study session ends"
            enableVibration(true)
        })
    }

    fun enabled() = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun notifyComplete(minutes: Int) {
        if (!manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(COMPLETE_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val open = PendingIntent.getActivity(app, 1, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(app, COMPLETE_CHANNEL)
            .setSmallIcon(R.drawable.ic_countdown)
            .setColor(app.getColor(R.color.icon_green))
            .setContentTitle(app.getString(R.string.notif_complete_title))
            .setContentText(app.getString(R.string.notif_complete_text, minutes))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(COMPLETE_ID, notification)
        } catch (_: SecurityException) {
            // Permission may be revoked concurrently.
        }
    }

    fun clearComplete() = manager.cancel(COMPLETE_ID)

    fun sync() {
        val now = app.clock()
        val session = app.active
        val left = session?.remaining(now) ?: 0L
        if (left == 0L || session == null || !enabled()) {
            manager.cancel(ID)
            FocusWidget.refreshAll(app)
            return
        }
        val active = app.service != null
        val breakLeft = session.breakRemaining(now)
        val onBreak = active && breakLeft > 0L
        val end = now.wall + left
        val breakEnd = now.wall + breakLeft
        val endTime = DateFormat.getTimeFormat(app).format(Date(end))
        val breakEndTime = DateFormat.getTimeFormat(app).format(Date(breakEnd))
        val lockedCount = session.packages.size
        val appsLabel = if (lockedCount == 1) "1 app locked" else "$lockedCount apps locked"

        val title = when {
            !active -> "Timer only · Blocking is off"
            onBreak -> "Break time"
            else -> "Study session"
        }
        val viewTitle = when {
            !active -> "Blocking is off"
            onBreak -> "Break time"
            else -> "Study session"
        }
        val subtitle = when {
            !active -> "Open Focus to restore access"
            onBreak -> "Re-locks $breakEndTime · Ends $endTime"
            else -> "$appsLabel · Unlocks at $endTime"
        }
        val label = when {
            !active -> "timer only"
            onBreak -> "break"
            else -> "left"
        }
        val timerColorRes = when {
            !active -> R.color.countdown_error
            onBreak -> R.color.countdown_break
            else -> R.color.countdown_green
        }
        val labelColorRes = when {
            !active -> R.color.countdown_error
            onBreak -> R.color.countdown_break
            else -> R.color.countdown_muted
        }
        val displayedLeft = if (onBreak) breakLeft else left
        val displayedEnd = if (onBreak) breakEnd else end

        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        // Android renders the large right-aligned countdown natively, even when asleep.
        val views = RemoteViews(app.packageName, R.layout.notification_countdown).apply {
            setTextViewText(R.id.countdown_title, viewTitle)
            setTextViewText(R.id.countdown_subtitle, subtitle)
            setTextViewText(R.id.countdown_label, label)
            setTextColor(R.id.countdown_timer, app.getColor(timerColorRes))
            setTextColor(R.id.countdown_label, app.getColor(labelColorRes))
            setChronometerCountDown(R.id.countdown_timer, true)
            setChronometer(R.id.countdown_timer, SystemClock.elapsedRealtime() + displayedLeft, null, true)
        }

        val notification = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_countdown)
            .setColor(app.getColor(if (onBreak) R.color.countdown_break else R.color.icon_green))
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(displayedEnd)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(left)
            .build()
        try {
            manager.notify(ID, notification)
        } catch (_: SecurityException) {
            // The user can revoke permission between the check and notify().
        }
        FocusWidget.refreshAll(app)
    }

    companion object {
        const val CHANNEL = "study_countdown"
        const val COMPLETE_CHANNEL = "study_complete"
        const val ID = 25
        const val COMPLETE_ID = 26
    }
}
