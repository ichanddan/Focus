package app.focus.study

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class FocusService : AccessibilityService() {
    private val app get() = application as FocusApplication
    private var lastNotice = -3000L
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var lastPackage: String? = null
    private val fallback = Runnable {
        val left = app.checkExpiry()
        if (left > 0) Toast.makeText(this, "Focus blocked this app · ${timerText(left)} left",
            Toast.LENGTH_SHORT).show()
    }

    fun onReminderShown() { handler.removeCallbacks(fallback) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        app.attachService(this)
    }

    fun watch(names: Set<String>) {
        // Ask Android to filter events at the source. An empty package filter means *all*.
        val info = serviceInfo ?: return
        info.packageNames = names.ifEmpty { setOf(packageName) }.toTypedArray()
        info.eventTypes = if (names.isEmpty()) 0 else AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val id = event.packageName?.toString() ?: return
        val session = app.active ?: return
        if (id !in session.packages) return
        val left = app.checkExpiry()
        val current = app.active ?: return
        if (left <= 0 || current.isOnBreak(app.clock()) || id in protectedPackages(this)) return
        val now = SystemClock.elapsedRealtime()
        if (id == lastPackage && now - lastNotice < 500) return
        lastNotice = now
        lastPackage = id
        // Leave the restricted task first, even on phones that limit activity launches.
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.removeCallbacks(fallback)
        handler.postDelayed(fallback, 1800)
        runCatching {
            startActivity(Intent(this, BlockedActivity::class.java)
                .putExtra(BlockedActivity.EXTRA, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
        }
    }

    override fun onInterrupt() = Unit

    private fun detach() {
        handler.removeCallbacks(fallback)
        if (app.service === this) app.attachService(null)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        detach()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detach()
        super.onDestroy()
    }
}
