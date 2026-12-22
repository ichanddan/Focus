package app.focus.study

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SessionFile(path: File) {
    private val file = AtomicFile(path)

    fun read(): Session? = runCatching {
        val json = JSONObject(file.readFully().decodeToString())
        val names = json.getJSONArray("packages")
        Session((0 until names.length()).map { names.getString(it) }.toSet(),
            json.getInt("minutes"), ClockReading(json.getLong("wall"),
                json.getLong("elapsed"), json.getInt("boot")))
    }.getOrNull()

    fun write(s: Session): Boolean = runCatching {
        val bytes = JSONObject().put("packages", JSONArray(s.packages))
            .put("minutes", s.minutes).put("wall", s.start.wall)
            .put("boot", s.start.boot).put("elapsed", s.start.elapsed)
            .toString().encodeToByteArray()
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
        check(read() == s)
    }.isSuccess

    fun clear() = file.delete()
}

// UI and accessibility callbacks both run on the app main thread.
class FocusApplication : Application() {
    private lateinit var file: SessionFile
    private val handler = Handler(Looper.getMainLooper())
    private val expiry = Runnable { checkExpiry() }
    val countdown by lazy { Countdown(this) }
    private var boot = 0
    var active by mutableStateOf<Session?>(null)
        private set
    var completed by mutableStateOf(false)
        private set
    var darkOverride by mutableStateOf<Boolean?>(null)
    var welcomed = false
    var service by mutableStateOf<FocusService?>(null)
        private set

    override fun onCreate() {
        super.onCreate()
        boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)
        file = SessionFile(File(noBackupFilesDir, "timer"))
        val saved = file.read()
        val restored = saved?.recover(clock())
        if (restored == null) file.clear() else {
            if (saved != restored) file.write(restored)
            active = restored
            welcomed = true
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
        value?.watch(active?.packages.orEmpty())
        countdown.sync()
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
        active = session
        service?.watch(session.packages)
        checkExpiry()
        countdown.sync()
        return true
    }

    fun acknowledge() { completed = false }

    fun checkExpiry(): Long {
        val session = active ?: return 0
        val left = session.remaining(clock())
        handler.removeCallbacks(expiry)
        if (left > 0) {
            handler.postDelayed(expiry, left)
        } else {
            active = null
            completed = true
            service?.watch(emptySet())
            file.clear()
            countdown.sync()
        }
        return left
    }
}
