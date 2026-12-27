package io.github.trysac.ktor_websocket_rooms

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Tests of [RateLimiter] with an injected clock. */
class RateLimiterTest {
    @Test
    fun `allows up to the limit then rejects until the window passes`() {
        var now = 0L
        val limiter = RateLimiter(2) { now }
        assertTrue(limiter.allow())
        assertTrue(limiter.allow())
        assertFalse(limiter.allow())
        now = 999
        assertFalse(limiter.allow())
        now = 1000
        assertTrue(limiter.allow())
    }
}

/** Tests of the JSON events. */
class EventsTest {
    @Test
    fun `quote escapes quotes backslashes and control characters`() {
        assertEquals("\"plain\"", Events.quote("plain"))
        assertEquals("\"a\u005C\"b\"", Events.quote("a\"b"))
        assertEquals("\"a\u005C\u005Cb\"", Events.quote("a\u005Cb"))
        assertEquals("\"\u005Cu0001\"", Events.quote("\u0001"))
    }

    @Test
    fun `events have the documented shape`() {
        assertEquals(Msg.joined("ana"), Events.joined("ana"))
        assertEquals(Msg.left("ana"), Events.left("ana"))
        assertEquals(Msg.presence("ana", "bob"), Events.presence(listOf("ana", "bob")))
        assertEquals(Msg.presence(), Events.presence(emptyList()))
    }
}
