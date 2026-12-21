package app.focus.study

import java.util.Locale

const val MAX_MINUTES = 24 * 60
const val MINUTE = 60_000L

data class ClockReading(val wall: Long, val elapsed: Long, val boot: Int)

data class Session(val packages: Set<String>, val minutes: Int, val start: ClockReading) {
    init {
        require(minutes in 1..MAX_MINUTES)
        require(packages.isNotEmpty() && packages.none { it.isBlank() })
        require(start.wall > 0 && start.elapsed > -minutes * MINUTE && start.boot >= 0)
    }

    val duration = minutes * MINUTE

    fun remaining(now: ClockReading): Long {
        // elapsedRealtime includes deep sleep and ignores manual wall clock changes.
        val spent = if (start.boot == now.boot) now.elapsed - start.elapsed
                    else now.wall - start.wall
        return if (spent in 0 until duration) duration - spent else 0
    }

    // Anchor a recovered timer to the new boot once, so clock edits cannot extend it.
    fun recover(now: ClockReading): Session? {
        val left = remaining(now)
        if (left == 0L) return null
        if (start.boot == now.boot) return this
        // After reboot the implied elapsed start may be before boot.
        val anchor = now.elapsed - (duration - left)
        return copy(start = now.copy(elapsed = anchor, wall = start.wall))
    }
}

fun timerText(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0) + 999) / 1000
    val mmss = String.format(Locale.ROOT, "%02d:%02d", seconds / 60 % 60, seconds % 60)
    return if (seconds < 3600) mmss else "%02d:".format(Locale.ROOT, seconds / 3600) + mmss
}

fun lengthText(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} hr"
    else -> "${minutes / 60} hr ${minutes % 60} min"
}

fun customDuration(hours: String, minutes: String): Int? {
    val h = hours.ifEmpty { "0" }.toIntOrNull() ?: return null
    val m = minutes.ifEmpty { "0" }.toIntOrNull() ?: return null
    return if (h in 0..24 && m in 0..59) (60 * h + m).takeIf { it in 1..MAX_MINUTES } else null
}
