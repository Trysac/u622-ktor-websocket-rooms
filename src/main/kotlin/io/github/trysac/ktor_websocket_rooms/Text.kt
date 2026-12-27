package io.github.trysac.ktor_websocket_rooms

/** WebSocket close codes used by this library. */
public object CloseCodes {
    /** Normal closure, used when a member is removed with `leave`. */
    public const val NORMAL: Short = 1000

    /** The hub is shutting down. */
    public const val GOING_AWAY: Short = 1001

    /** Policy violation: unidentified client, invalid name or rate limit exceeded. */
    public const val POLICY_VIOLATION: Short = 1008

    /** A message was larger than `maxMessageBytes`. */
    public const val MESSAGE_TOO_BIG: Short = 1009

    /** The room is full (`maxMembers`). */
    public const val TRY_AGAIN_LATER: Short = 1013

    /** The member connected again and this connection was replaced. */
    public const val REPLACED: Short = 4001

    /** The member's queue was full (slow client). */
    public const val SLOW_CONSUMER: Short = 4008
}

/**
 * A member of a room.
 *
 * @property id the stable identifier of the member, unique inside a room
 */
public data class Member(
    val id: String,
)
