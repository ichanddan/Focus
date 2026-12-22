package app.focus.study

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.app.Notification
import android.app.NotificationManager
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServiceTest {
    private val app get() = RuntimeEnvironment.getApplication() as FocusApplication

    @Test fun systemCountdownTracksSessionAndClearsAtExpiry() {
        shadowOf(app as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        manager.setNotificationsEnabled(true)
        val controller = Robolectric.buildService(FocusService::class.java).create()
        app.attachService(controller.get())
        assertTrue(app.start(setOf("example.video"), 90))
        val notice = manager.getNotification(Countdown.ID)
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(90 * MINUTE, notice.timeoutAfter)
        assertEquals(app.active!!.start.wall + 90 * MINUTE, notice.`when`)
        assertNotNull(notice.contentIntent)
        app.attachService(null)
        assertTrue(manager.getNotification(Countdown.ID).extras.getString(Notification.EXTRA_TITLE)!!.contains("off"))
        shadowOf(Looper.getMainLooper()).idleFor(90, TimeUnit.MINUTES)
        assertNull(manager.getNotification(Countdown.ID))
        controller.destroy()
    }

    @Test fun serviceEnforcesSelectionThenExpiresAndClearsStorage() {
        val names = setOf("example.video")
        val file = SessionFile(File(app.noBackupFilesDir, "timer"))
        assertFalse(app.start(names, 1))
        val controller = Robolectric.buildService(FocusService::class.java).create()
        val service = controller.get()
        app.attachService(service)
        assertFalse(app.start(setOf(app.packageName), 1))
        assertFalse(app.start(setOf("com.android.settings"), 1))
        assertFalse(app.start(names, 1441))
        assertTrue(app.start(names, 1))
        assertFalse(app.start(setOf("example.other"), 24))
        assertEquals(names, file.read()?.packages)
        val actions = shadowOf(service).globalActionsPerformed
        fun open(id: String) {
            service.onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
                .apply { packageName = id })
        }
        open("example.notes")
        assertTrue(actions.isEmpty())
        open("example.video")
        assertEquals(listOf(GLOBAL_ACTION_HOME), actions)
        val intent = shadowOf(app as android.app.Application).nextStartedActivity
        assertEquals(BlockedActivity::class.java.name, intent.component?.className)
        assertEquals("example.video", intent.getStringExtra(BlockedActivity.EXTRA))
        app.attachService(null)
        assertNotNull(app.active)
        app.attachService(service)
        shadowOf(Looper.getMainLooper()).idleFor(60, TimeUnit.SECONDS)
        assertNull(app.active)
        assertTrue(app.completed)
        assertNull(file.read())
        open("example.video")
        assertEquals(1, actions.size)
        controller.destroy()
        assertNull(app.service)
    }

    @Test fun malformedDataAndMissingFileFailOpen() {
        val path = File(app.noBackupFilesDir, "broken-test")
        val store = SessionFile(path)
        assertNull(store.read())
        path.writeText("{bad json")
        assertNull(store.read())
        store.clear()
        assertFalse(path.exists())
    }
}
