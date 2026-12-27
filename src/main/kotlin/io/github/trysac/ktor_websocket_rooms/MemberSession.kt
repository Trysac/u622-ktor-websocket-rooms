package io.github.trysac.ktor_websocket_rooms

/** The minimal outgoing side of a member's connection; implemented for Ktor by [asMemberSession]. */
public interface MemberSession {
    /** Sends one text message to the member. */
    public suspend fun send(text: String)

    /** Closes the connection with a WebSocket close [code] and [reason]. */
    public suspend fun close(
        code: Short,
        reason: String,
    )
}
