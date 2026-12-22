package app.focus.study

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SessionFile(private val path: File) {
    private val tmp = File(path.parentFile, "${path.name}.tmp")

    fun read(): Session? = runCatching {
        if (!path.exists()) return null
        val json = JSONObject(path.readBytes().decodeToString())
        val names = json.getJSONArray("packages")
        val breakUsed = json.optBoolean("breakUsed", false)
        val breakMinutes = if (breakUsed) json.optInt("breakMinutes", 0) else 0
        val breakStart = if (breakMinutes > 0 && json.has("breakWall")) {
            ClockReading(json.getLong("breakWall"), json.getLong("breakElapsed"), json.getInt("breakBoot"))
        } else null
        val safeBreakMinutes = if (breakStart != null) breakMinutes else 0
        Session(
            (0 until names.length()).map { names.getString(it) }.toSet(),
            json.getInt("minutes"),
            ClockReading(json.getLong("wall"), json.getLong("elapsed"), json.getInt("boot")),
            breakUsed = breakUsed,
            breakMinutes = safeBreakMinutes,
            breakStart = breakStart
        )
    }.getOrNull()

    fun write(s: Session): Boolean = runCatching {
        val json = JSONObject()
            .put("packages", JSONArray(s.packages))
            .put("minutes", s.minutes)
            .put("wall", s.start.wall)
            .put("boot", s.start.boot)
            .put("elapsed", s.start.elapsed)
            .put("breakUsed", s.breakUsed)
            .put("breakMinutes", s.breakMinutes)
        s.breakStart?.let {
            json.put("breakWall", it.wall)
                .put("breakElapsed", it.elapsed)
                .put("breakBoot", it.boot)
        }
        val bytes = json.toString().encodeToByteArray()
        path.parentFile?.mkdirs()
        try {
            java.io.FileOutputStream(tmp).use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            try {
                java.nio.file.Files.move(
                    tmp.toPath(),
                    path.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(
                    tmp.toPath(),
                    path.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                )
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        check(read() == s)
    }.isSuccess

    fun clear() {
        tmp.delete()
        path.delete()
    }
}

// UI and accessibility callbacks both run on the app main thread.
class FocusApplication : Application() {
    private lateinit var file: SessionFile
    private lateinit var prefsStore: PrefsStore
    private val handler = Handler(Looper.getMainLooper())
    private val expiry = Runnable { checkExpiry() }
    val countdown by lazy { Countdown(this) }
    private var boot = 0
    var active by mutableStateOf<Session?>(null)
        private set
    var prefs by mutableStateOf(FocusPrefs())
        private set
    var completed by mutableStateOf(false)
        private set
    var welcomed: Boolean
        get() = prefs.welcomed
        set(value) {
            if (prefs.welcomed != value) updatePrefs(prefs.copy(welcomed = value))
        }
    var service by mutableStateOf<FocusService?>(null)
        private set

    override fun onCreate() {
        super.onCreate()
        boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)
        file = SessionFile(File(noBackupFilesDir, "timer"))
        prefsStore = PrefsStore(File(noBackupFilesDir, "prefs.json"))
        prefs = prefsStore.read()
        val saved = file.read()
        val restored = saved?.recover(clock())
        if (restored == null) {
            file.clear()
        } else {
            if (saved != restored) file.write(restored)
            active = restored
            if (!prefs.welcomed) updatePrefs(prefs.copy(welcomed = true))
            checkExpiry()
        }
        countdown.sync()
        registerReceiver(object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                if (active != null) {
                    checkExpiry()
                    countdown.sync()
                }
            }
        }, android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_TIME_CHANGED)
            addAction(android.content.Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    fun clock() = ClockReading(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)

    fun attachService(value: FocusService?) {
        service = value
        checkExpiry()
        syncWatch()
        countdown.sync()
    }

    private fun syncWatch() {
        val s = active
        val watching = if (s != null && !s.isOnBreak(clock())) s.packages else emptySet()
        service?.watch(watching)
    }

    private fun updatePrefs(updated: FocusPrefs) {
        prefs = updated
        prefsStore.write(updated)
    }

    fun saveProfile(name: String, packages: Set<String>): Boolean {
        val clean = name.trim().take(24)
        if (clean.isEmpty() || packages.isEmpty()) return false
        val id = System.currentTimeMillis().toString(36)
        val filtered = prefs.profiles.filterNot { it.name.equals(clean, ignoreCase = true) }
        updatePrefs(prefs.copy(profiles = filtered + AppProfile(id, clean, packages.toSet())))
        return true
    }

    fun deleteProfile(id: String) {
        updatePrefs(prefs.copy(profiles = prefs.profiles.filterNot { it.id == id }))
    }

    fun start(names: Set<String>, minutes: Int): Boolean {
        if (service == null || active != null || minutes !in 1..MAX_MINUTES || names.isEmpty()) return false
        val protected = protectedPackages(this)
        if (names.any { it in protected }) return false
        val session = Session(names.toSet(), minutes, clock())
        if (!file.write(session)) {
            file.clear()
            return false
        }
        countdown.clearComplete()
        updatePrefs(prefs.copy(lastSelection = names.toSet()))
        active = session
        syncWatch()
        checkExpiry()
        countdown.sync()
        return true
    }

    fun takeBreak(minutes: Int): Boolean {
        val current = active ?: return false
        val now = clock()
        val updated = current.startBreak(minutes, now) ?: return false
        if (!file.write(updated)) return false
        active = updated
        syncWatch()
        checkExpiry()
        countdown.sync()
        return true
    }

    fun acknowledge() {
        completed = false
        countdown.clearComplete()
    }

    fun checkExpiry(): Long {
        val session = active ?: return 0
        val now = clock()
        val left = session.remaining(now)
        handler.removeCallbacks(expiry)
        if (left > 0) {
            val breakLeft = session.breakRemaining(now)
            if (session.breakStart != null && breakLeft == 0L) {
                // Break just finished: re-lock apps and resume study countdown notification.
                val resumed = session.endBreak()
                file.write(resumed)
                active = resumed
                syncWatch()
                countdown.sync()
                handler.postDelayed(expiry, left)
            } else {
                handler.postDelayed(expiry, if (breakLeft > 0L) breakLeft else left)
            }
        } else {
            active = null
            completed = true
            service?.watch(emptySet())
            file.clear()
            countdown.sync()
            countdown.notifyComplete(session.minutes)
        }
        return left
    }
}
