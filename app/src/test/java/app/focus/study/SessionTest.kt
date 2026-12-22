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

    @Test fun breakRulesOnlyAllowSessionsOverFiveMinutesAndOneBreak() {
        val five = Session(setOf("test.video"), 5, start)
        assertFalse(five.breakEligible)
        assertTrue(five.availableBreakMinutes(start).isEmpty())
        assertNull(five.startBreak(1, start))

        val ten = Session(setOf("test.video"), 10, start)
        assertTrue(ten.breakEligible)
        assertEquals(listOf(1, 2, 5), ten.availableBreakMinutes(start))
        // Cannot pick break longer than or equal to remaining time
        val late = start.copy(elapsed = start.elapsed + 8 * MINUTE)
        assertEquals(listOf(1), ten.availableBreakMinutes(late))
        assertNull(ten.startBreak(2, late))

        val sixty = Session(setOf("test.video"), 60, start)
        assertEquals(listOf(1, 2, 5, 10), sixty.availableBreakMinutes(start))
        val onBreak = sixty.startBreak(5, start.copy(elapsed = start.elapsed + MINUTE))!!
        assertTrue(onBreak.breakUsed)
        assertTrue(onBreak.isOnBreak(start.copy(elapsed = start.elapsed + 2 * MINUTE)))
        assertEquals(4 * MINUTE, onBreak.breakRemaining(start.copy(elapsed = start.elapsed + 2 * MINUTE)))
        // Main study timer keeps running
        assertEquals(58 * MINUTE, onBreak.remaining(start.copy(elapsed = start.elapsed + 2 * MINUTE)))
        // Second break is forbidden
        assertTrue(onBreak.availableBreakMinutes(start.copy(elapsed = start.elapsed + 10 * MINUTE)).isEmpty())
        assertNull(onBreak.startBreak(1, start.copy(elapsed = start.elapsed + 10 * MINUTE)))
        // Break ends automatically after 5 min while study continues
        assertFalse(onBreak.isOnBreak(start.copy(elapsed = start.elapsed + 6 * MINUTE)))
        assertEquals(54 * MINUTE, onBreak.remaining(start.copy(elapsed = start.elapsed + 6 * MINUTE)))
    }

    @Test fun breakRecoversAcrossRebootAndClearsAfterExpiry() {
        val sixty = Session(setOf("test.video"), 60, start)
        val breakAt = ClockReading(start.wall + 5 * MINUTE, start.elapsed + 5 * MINUTE, start.boot)
        val onBreak = sixty.startBreak(10, breakAt)!!
        // Reboot 4 min into the 10-min break
        val reboot = ClockReading(start.wall + 9 * MINUTE, 1000L, 8)
        val restored = onBreak.recover(reboot)!!
        assertTrue(restored.isOnBreak(reboot))
        assertEquals(6 * MINUTE, restored.breakRemaining(reboot))
        assertEquals(51 * MINUTE, restored.remaining(reboot))
        // Reboot after break ended but before session ends
        val afterBreak = ClockReading(start.wall + 20 * MINUTE, 1000L, 9)
        val resumed = onBreak.recover(afterBreak)!!
        assertTrue(resumed.breakUsed)
        assertFalse(resumed.isOnBreak(afterBreak))
        assertNull(resumed.breakStart)
        assertEquals(40 * MINUTE, resumed.remaining(afterBreak))
    }
}
