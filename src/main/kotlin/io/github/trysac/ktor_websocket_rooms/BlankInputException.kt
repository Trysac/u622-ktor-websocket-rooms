package io.github.trysac.ktor_websocket_rooms

/**
 * Base error of this library.
 *
 * @property code stable machine-readable error code
 */
public class RoomsException(
    public val code: String,
    message: String,
) : IllegalArgumentException(message)

/**
 * Limits of a [RoomHub].
 *
 * @property maxMembers members accepted per room; the next join is refused with 1013
 * @property maxMessageBytes largest accepted message in bytes; larger ones close with 1009
 * @property messagesPerSecond messages one client may send per second; more closes it with 1008
 * @property queueSize outgoing messages buffered per member; when full the member is closed with 4008
 * @property clock time source in milliseconds, injectable for tests
 * @throws RoomsException with code `invalid_config` when a limit is not positive
 */
public data class RoomConfig(
    val maxMembers: Int = DEFAULT_MAX_MEMBERS,
    val maxMessageBytes: Int = DEFAULT_MAX_MESSAGE_BYTES,
    val messagesPerSecond: Int = DEFAULT_MESSAGES_PER_SECOND,
    val queueSize: Int = DEFAULT_QUEUE_SIZE,
    val clock: () -> Long = System::currentTimeMillis,
) {
    init {
        val limits =
            mapOf(
                "maxMembers" to maxMembers,
                "maxMessageBytes" to maxMessageBytes,
                "messagesPerSecond" to messagesPerSecond,
                "queueSize" to queueSize,
            )
        for ((name, value) in limits) {
            if (value < 1 || value > MAX_LIMIT) {
                throw RoomsException("invalid_config", "$name must be between 1 and $MAX_LIMIT")
            }
        }
    }

    private companion object {
        const val DEFAULT_MAX_MEMBERS = 100
        const val DEFAULT_MAX_MESSAGE_BYTES = 65_536
        const val DEFAULT_MESSAGES_PER_SECOND = 100
        const val DEFAULT_QUEUE_SIZE = 64
        const val MAX_LIMIT = 1_000_000
    }
}
