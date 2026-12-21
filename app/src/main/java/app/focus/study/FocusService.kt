package app.focus.study

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class FocusService : AccessibilityService() {
    private val app get() = application as FocusApplication
    private var lastNotice = -3000L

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
        if (left <= 0 || id in protectedPackages(this)) return
        val sentHome = performGlobalAction(GLOBAL_ACTION_HOME)
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotice >= 2000) {
            lastNotice = now
            val label = runCatching {
                packageManager.getApplicationInfo(id, 0).loadLabel(packageManager).toString().take(30)
            }.getOrDefault("App")
            val message = if (sentHome) "$label locked  ·  ${timerText(left)} left"
                          else "Focus couldn’t return to Home"
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onInterrupt() = Unit

    private fun detach() {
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
