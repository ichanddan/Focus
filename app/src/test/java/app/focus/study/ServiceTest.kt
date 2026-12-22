package app.focus.study

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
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
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServiceTest {
    private val app get() = RuntimeEnvironment.getApplication() as FocusApplication

    @Test fun denyingNotificationsDoesNotDisableBlockingOrExpiry() {
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        manager.setNotificationsEnabled(false)
        val controller = Robolectric.buildService(FocusService::class.java).create()
        val service = controller.get()
        app.attachService(service)
        assertTrue(app.start(setOf("example.video"), 1))
        service.onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            .apply { packageName = "example.video" })
        assertEquals(listOf(GLOBAL_ACTION_HOME), shadowOf(service).globalActionsPerformed)
        assertNull(manager.getNotification(Countdown.ID))
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.MINUTES)
        assertTrue(app.completed)
        assertNull(manager.getNotification(Countdown.COMPLETE_ID))
        controller.destroy()
    }

    @Test fun wakingAfterDeepSleepResumesBlockingAndExpiresTheSession() {
        val controller = Robolectric.buildService(FocusService::class.java).create()
        app.attachService(controller.get())
        assertTrue(app.start(setOf("example.video"), 10))
        assertTrue(app.takeBreak(2))
        fun wakeAfter(minutes: Long) {
            ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(minutes))
            app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
            shadowOf(Looper.getMainLooper()).idle()
        }
        wakeAfter(3)
        assertNull(app.active!!.breakStart)
        assertTrue(app.active!!.breakUsed)
        assertEquals(7 * MINUTE, app.active!!.remaining(app.clock()))
        wakeAfter(7)
        assertNull(app.active)
        assertTrue(app.completed)
        assertFalse(File(app.noBackupFilesDir, "timer").exists())
        controller.destroy()
    }

    @Test fun savedGroupsSurviveReloadAndCanBeDeletedIndependently() {
        val store = PrefsStore(File(app.noBackupFilesDir, "prefs.json"))
        assertTrue(app.saveProfile("  Study  ", setOf("video")))
        assertTrue(app.saveProfile("Weekend", setOf("game")))
        assertEquals(2, app.prefs.profiles.map { it.id }.distinct().size)
        assertTrue(app.saveProfile("study", setOf("social")))
        assertEquals(2, app.prefs.profiles.size)
        app.deleteProfile(app.prefs.profiles.first { it.name == "Weekend" }.id)
        assertEquals(setOf("social"), store.read().profiles.single().packages)
        assertEquals(app.prefs, store.read())
    }

    @Test fun failedProfileWriteDoesNotReportSuccessOrChangeTheList() {
        val path = File(app.noBackupFilesDir, "prefs.json")
        assertTrue(path.mkdir())
        try {
            assertFalse(app.saveProfile("Study", setOf("video")))
            assertTrue(app.prefs.profiles.isEmpty())
        } finally {
            path.delete()
        }
    }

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
        val expectedEnd = app.active!!.start.wall + 90 * MINUTE
        assertTrue(kotlin.math.abs(notice.`when` - expectedEnd) < 2000L)
        assertNotNull(notice.contentIntent)
        @Suppress("DEPRECATION")
        assertNotNull(notice.contentView)
        @Suppress("DEPRECATION")
        assertNotNull(notice.bigContentView)
        app.attachService(null)
        assertTrue(manager.getNotification(Countdown.ID).extras.getString(Notification.EXTRA_TITLE)!!.contains("off"))
        shadowOf(Looper.getMainLooper()).idleFor(90, TimeUnit.MINUTES)
        assertNull(manager.getNotification(Countdown.ID))
        assertNotNull(manager.getNotification(Countdown.COMPLETE_ID))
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

    @Test fun breakTemporarilyUnlocksThenRelocksAutomatically() {
        shadowOf(app as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        manager.setNotificationsEnabled(true)
        val controller = Robolectric.buildService(FocusService::class.java).create()
        val service = controller.get()
        app.attachService(service)
        val names = setOf("example.video")
        assertTrue(app.start(names, 10))
        val actions = shadowOf(service).globalActionsPerformed
        fun open(id: String) {
            service.onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
                .apply { packageName = id })
        }
        // Locked initially
        open("example.video")
        assertEquals(1, actions.size)
        // Take a 2-minute break
        assertTrue(app.takeBreak(2))
        assertTrue(manager.getNotification(Countdown.ID).extras.getString(Notification.EXTRA_TITLE)!!.contains("Break"))
        // Not blocked during break
        open("example.video")
        assertEquals(1, actions.size)
        // Second break blocked
        assertFalse(app.takeBreak(1))
        // After 2 minutes, break ends automatically and re-locks
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.MINUTES)
        assertFalse(app.active!!.isOnBreak(app.clock()))
        assertTrue(app.active!!.breakUsed)
        assertTrue(manager.getNotification(Countdown.ID).extras.getString(Notification.EXTRA_TITLE)!!.contains("Study"))
        open("example.video")
        assertEquals(2, actions.size)
        // Remaining 8 minutes complete cleanly
        shadowOf(Looper.getMainLooper()).idleFor(8, TimeUnit.MINUTES)
        assertNull(app.active)
        assertTrue(app.completed)
        controller.destroy()
    }

    @Test fun legacySessionJsonWithoutBreakFieldsStillLoads() {
        val path = File(app.noBackupFilesDir, "legacy-test")
        path.writeText("""{"packages":["example.video"],"minutes":15,"wall":1800000000000,"elapsed":5000,"boot":3}""")
        val loaded = SessionFile(path).read()
        assertNotNull(loaded)
        assertFalse(loaded!!.breakUsed)
        assertNull(loaded.breakStart)
        path.delete()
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
