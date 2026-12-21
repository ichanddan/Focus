package app.focus.study

import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    private val start = ClockReading(1_800_000_000_000, 100000L, 7)
    private val s = Session(setOf("test.video"), 25, start)

    @Test fun durationLimits() {
        assertEquals(1, customDuration("", "01"))
        assertEquals(1440, customDuration("24", "00"))
        assertEquals(1439, customDuration("23", "59"))
        for ((h, m) in listOf("0" to "", "24" to "01", "25" to "0", "1" to "60", "-1" to "5"))
            assertNull(customDuration(h,m))
        assertThrows(IllegalArgumentException::class.java) { s.copy(minutes = 1441) }
        assertThrows(IllegalArgumentException::class.java) { s.copy(packages = emptySet()) }
    }

    @Test fun strictExpiryAndClockChanges() {
        assertEquals(25 * MINUTE, s.remaining(start.copy(wall = 1L)))
        assertEquals(24 * MINUTE, s.remaining(start.copy(wall = Long.MAX_VALUE, elapsed = start.elapsed + MINUTE)))
        assertEquals(1L, s.remaining(start.copy(elapsed = start.elapsed + s.duration - 1)))
        assertNull(s.recover(start.copy(elapsed = start.elapsed + s.duration)))
        assertNull(s.recover(start.copy(elapsed = start.elapsed - 1)))
    }

    @Test fun rebootReanchorsRemainingTime() {
        val reboot = ClockReading(start.wall + 18 * MINUTE, 2000, 8)
        val restored = s.recover(reboot)!!
        assertEquals(7 * MINUTE, restored.remaining(reboot))
        assertEquals(6 * MINUTE, restored.remaining(reboot.copy(wall = 1, elapsed = 62000)))
        assertNull(s.recover(reboot.copy(wall = start.wall + s.duration)))
        assertNull(s.recover(reboot.copy(wall = start.wall - 1)))
    }

    @Test fun timerRounding() {
        assertEquals("24:00:00", timerText(MAX_MINUTES * MINUTE))
        assertEquals("01:00:00", timerText(60 * MINUTE))
        assertEquals("00:01", timerText(1))
        assertEquals("00:00", timerText(0))
    }
}
