package io.github.trysac.ktor_websocket_rooms

/** Fixed one-second window limiter for one connection; not thread safe, used by one reader loop. */
internal class RateLimiter(
    private val limit: Int,
    private val clock: () -> Long,
) {
    private var windowStart = clock()
    private var count = 0

    fun allow(): Boolean {
        val now = clock()
        if (now - windowStart >= WINDOW_MILLIS) {
            windowStart = now
            count = 0
        }
        count++
        return count <= limit
    }

    private companion object {
        const val WINDOW_MILLIS = 1000L
    }
}
