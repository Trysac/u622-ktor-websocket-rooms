package io.github.trysac.ktor_websocket_rooms

import io.ktor.server.application.ApplicationCall
import io.ktor.server.routing.Route
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText

/**
 * Serves rooms at [path], which must contain a `{room}` parameter. [identify] returns the member of the
 * call or null; null closes the connection with 1008. The WebSockets plugin must be installed.
 * Text messages of a member are broadcast to the other members of the room.
 */
public fun Route.rooms(
    path: String,
    hub: RoomHub,
    identify: suspend (ApplicationCall) -> Member?,
) {
    webSocket(path) {
        val member = identify(call)
        val room = call.parameters["room"]
        if (member == null || room == null) {
            close(CloseReason(CloseCodes.POLICY_VIOLATION, "unauthorized"))
        } else if (hub.join(room, member, this)) {
            try {
                serve(hub, room, member)
            } finally {
                hub.disconnect(member, asMemberSession())
            }
        }
    }
}

private const val UNSUPPORTED_DATA: Short = 1003

private suspend fun DefaultWebSocketServerSession.serve(
    hub: RoomHub,
    room: String,
    member: Member,
) {
    val limiter = RateLimiter(hub.config.messagesPerSecond, hub.config.clock)
    for (frame in incoming) {
        if (frame !is Frame.Text && frame !is Frame.Binary) continue
        val problem = check(hub, room, member, frame, limiter)
        if (problem != null) {
            close(problem)
            return
        }
    }
}

private fun check(
    hub: RoomHub,
    room: String,
    member: Member,
    frame: Frame,
    limiter: RateLimiter,
): CloseReason? =
    when {
        !limiter.allow() -> {
            CloseReason(CloseCodes.POLICY_VIOLATION, "rate limit exceeded")
        }

        frame !is Frame.Text -> {
            CloseReason(UNSUPPORTED_DATA, "binary frames are not supported")
        }

        frame.data.size > hub.config.maxMessageBytes -> {
            CloseReason(CloseCodes.MESSAGE_TOO_BIG, "message too big")
        }

        else -> {
            try {
                hub.broadcast(room, frame.readText(), member)
                null
            } catch (_: RoomsException) {
                CloseReason(CloseCodes.MESSAGE_TOO_BIG, "message too big")
            }
        }
    }
