package app.focus.study

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.text.format.DateFormat
import java.util.Date

class Countdown(private val app: FocusApplication) {
    private val manager = app.getSystemService(NotificationManager::class.java)
    init {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Study countdown",
            NotificationManager.IMPORTANCE_LOW).apply {
            description = "Live time left until your selected apps unlock"
            setShowBadge(false)
        })
    }

    fun enabled() = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun sync() {
        val now = app.clock()
        val session = app.active
        val left = session?.remaining(now) ?: 0L
        if (left == 0L || session == null || !enabled()) {
            manager.cancel(ID)
            return
        }
        val end = now.wall + left
        val time = DateFormat.getTimeFormat(app).format(Date(end))
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        // Android renders the seconds, including when the app process is asleep.
        val notification = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_countdown)
            .setColor(app.getColor(R.color.icon_green))
            .setContentTitle(if (app.service != null) "Study session" else "Timer only · Blocking is off")
            .setContentText(if (app.service != null) "Apps unlock at $time" else "Open Focus to restore access")
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(end)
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
    }

    companion object {
        const val CHANNEL = "study_countdown"
        const val ID = 25
    }
}
