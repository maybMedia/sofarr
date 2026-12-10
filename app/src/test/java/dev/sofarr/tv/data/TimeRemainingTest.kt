package dev.sofarr.tv.data

import org.junit.Assert.*
import org.junit.Test

class TimeRemainingTest {
    @Test fun `day separator becomes readable units`() {
        assertEquals("42d 38m", formatTimeRemaining("42.00:38:50"))
        assertEquals("1d 2h 3m", formatTimeRemaining("1.02:03:04.1234567"))
    }
    @Test fun `short durations retain useful seconds`() {
        assertEquals("8m 12s", formatTimeRemaining("00:08:12"))
        assertEquals("35s", formatTimeRemaining("00:00:35.900"))
        assertEquals("1h 8m", formatTimeRemaining("01:08:12"))
        assertEquals("Less than 1s", formatTimeRemaining("00:00:00"))
    }
    @Test fun `large hour counts normalize to days`() {
        assertEquals("2d 1h 8m", formatTimeRemaining("49:08:12"))
        assertEquals("42d", formatTimeRemaining("42.00:00:00"))
    }
    @Test fun `unknown and invalid durations do not appear as malformed estimates`() {
        listOf(null, "", "null", "unknown", "-01:00:00", "00:99:00", "1.2.3:04:05", "999999999999999999999.00:00:00").forEach {
            assertNull(formatTimeRemaining(it))
        }
    }
}
