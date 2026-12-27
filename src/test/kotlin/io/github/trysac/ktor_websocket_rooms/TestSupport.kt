package io.github.trysac.ktor_websocket_rooms

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/** A session that records what it receives; [gate] blocks sends, [failing] makes them fail. */
class FakeSession(
    private val gate: CompletableDeferred<Unit>? = null,
    private val failing: Boolean = false,
) : MemberSession {
    val sent = CopyOnWriteArrayList<String>()
    val closed = CompletableDeferred<Pair<Short, String>>()

    override suspend fun send(text: String) {
        if (failing) throw IOException("connection lost")
        gate?.await()
        sent.add(text)
    }

    override suspend fun close(
        code: Short,
        reason: String,
    ) {
        closed.complete(code to reason)
    }

    suspend fun code(): Short = withTimeout(5000) { closed.await().first }
}

suspend fun awaitTrue(condition: () -> Boolean) {
    withTimeout(5000) {
        while (!condition()) delay(5)
    }
}

object Msg {
    fun joined(id: String): String = """{"type":"joined","member":"$id"}"""

    fun left(id: String): String = """{"type":"left","member":"$id"}"""

    fun presence(vararg ids: String): String {
        val items = ids.joinToString(",") { "\"" + it + "\"" }
        return """{"type":"presence","members":[$items]}"""
    }
}
