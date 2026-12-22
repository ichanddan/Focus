package app.focus.study

import java.util.Locale

const val MAX_MINUTES = 24 * 60
const val MINUTE = 60_000L
const val BREAK_ELIGIBLE_MIN = 5

data class ClockReading(val wall: Long, val elapsed: Long, val boot: Int)

data class Session(
    val packages: Set<String>,
    val minutes: Int,
    val start: ClockReading,
    val breakUsed: Boolean = false,
    val breakMinutes: Int = 0,
    val breakStart: ClockReading? = null
) {
    init {
        require(minutes in 1..MAX_MINUTES)
        require(packages.isNotEmpty() && packages.none { it.isBlank() })
        require(start.wall > 0 && start.elapsed > -minutes * MINUTE && start.boot >= 0)
        require(breakMinutes >= 0)
        if (breakMinutes > 0) {
            require(breakUsed && breakStart != null)
        }
    }

    val duration = minutes * MINUTE
    val breakDuration = breakMinutes * MINUTE
    val breakEligible get() = minutes > BREAK_ELIGIBLE_MIN

    fun remaining(now: ClockReading): Long {
        // elapsedRealtime includes deep sleep and ignores manual wall clock changes.
        val spent = if (start.boot == now.boot) now.elapsed - start.elapsed
                    else now.wall - start.wall
        return if (spent in 0 until duration) duration - spent else 0
    }

    fun breakRemaining(now: ClockReading): Long {
        val bs = breakStart ?: return 0L
        if (breakMinutes <= 0) return 0L
        val left = remaining(now)
        if (left == 0L) return 0L
        val spent = if (bs.boot == now.boot) now.elapsed - bs.elapsed
                    else now.wall - bs.wall
        if (spent !in 0 until breakDuration) return 0L
        return minOf(breakDuration - spent, left)
    }

    fun isOnBreak(now: ClockReading): Boolean = breakRemaining(now) > 0L

    fun availableBreakMinutes(now: ClockReading): List<Int> {
        if (!breakEligible || breakUsed || isOnBreak(now)) return emptyList()
        val left = remaining(now)
        val candidates = if (minutes >= 30) listOf(1, 2, 5, 10) else listOf(1, 2, 5)
        return candidates.filter { it * MINUTE < left }
    }

    fun startBreak(chosenMinutes: Int, now: ClockReading): Session? {
        if (chosenMinutes !in availableBreakMinutes(now)) return null
        return copy(breakUsed = true, breakMinutes = chosenMinutes, breakStart = now)
    }

    fun endBreak(): Session =
        if (breakStart == null && breakMinutes == 0) this
        else copy(breakMinutes = 0, breakStart = null)

    // Anchor a recovered timer (and active break) to the new boot once, so clock edits cannot extend it.
    fun recover(now: ClockReading): Session? {
        val left = remaining(now)
        if (left == 0L) return null
        val anchoredSession = if (start.boot == now.boot) this else {
            val anchor = now.elapsed - (duration - left)
            copy(start = now.copy(elapsed = anchor, wall = start.wall))
        }
        val bs = anchoredSession.breakStart ?: return anchoredSession
        val bLeft = anchoredSession.breakRemaining(now)
        if (bLeft == 0L) return anchoredSession.endBreak()
        if (bs.boot == now.boot) return anchoredSession
        val breakAnchor = now.elapsed - (anchoredSession.breakDuration - bLeft)
        return anchoredSession.copy(breakStart = now.copy(elapsed = breakAnchor, wall = bs.wall))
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
