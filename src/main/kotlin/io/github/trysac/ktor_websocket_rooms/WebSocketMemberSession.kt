package io.github.trysac.ktor_websocket_rooms

import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close

/** Adapts a Ktor [WebSocketSession] to a [MemberSession]. */
public fun WebSocketSession.asMemberSession(): MemberSession = WebSocketMemberSession(this)

internal data class WebSocketMemberSession(
    private val ws: WebSocketSession,
) : MemberSession {
    override suspend fun send(text: String) {
        ws.send(Frame.Text(text))
    }

    override suspend fun close(
        code: Short,
        reason: String,
    ) {
        ws.close(CloseReason(code, reason))
    }
}
