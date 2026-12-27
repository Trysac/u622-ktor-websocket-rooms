package io.github.trysac.ktor_websocket_rooms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Writes queued messages to sessions and closes sessions in the background. */
internal class SessionPump(
    private val scope: CoroutineScope,
) {
    fun start(
        conn: Connection,
        onFailure: () -> Unit,
    ) {
        scope.launch {
            val result = runCatching { for (text in conn.queue) conn.session.send(text) }
            if (result.isFailure) {
                onFailure()
            }
        }
    }

    fun closeAsync(
        conn: Connection,
        code: Short,
        reason: String,
    ) {
        scope.launch { runCatching { conn.session.close(code, reason) } }
    }

    fun evict(conns: List<Connection>) {
        conns.forEach { closeAsync(it, CloseCodes.SLOW_CONSUMER, "slow consumer") }
    }
}
