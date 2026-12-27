package io.github.trysac.ktor_websocket_rooms

import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets
import io.ktor.server.websocket.WebSockets as ServerWebSockets

/** Tests that start the real framework with testApplication and real WebSocket clients. */
class RoomsRouteTest {
    private fun ApplicationTestBuilder.setup(hub: RoomHub) {
        application {
            install(ServerWebSockets)
            routing {
                rooms("/ws/{room}", hub) { call -> call.request.queryParameters["u"]?.let { Member(it) } }
                rooms("/bare", hub) { Member("nobody") }
            }
        }
    }

    private fun ApplicationTestBuilder.wsClient() = createClient { install(ClientWebSockets) }

    private suspend fun DefaultClientWebSocketSession.text(): String =
        withTimeout(5000) { (incoming.receive() as Frame.Text).readText() }

    private suspend fun DefaultClientWebSocketSession.closeCode(): Short? =
        withTimeout(5000) {
            var open = true
            while (open) open = incoming.receiveCatching().isSuccess
            closeReason.await()?.code
        }

    @Test
    fun `identify returning null closes with 1008`() =
        testApplication {
            setup(RoomHub(RoomConfig()))
            wsClient().webSocket("/ws/lobby") { assertEquals(1008.toShort(), closeCode()) }
            wsClient().webSocket("/bare") { assertEquals(1008.toShort(), closeCode()) }
        }

    @Test
    fun `join and leave events reach the others once`() =
        testApplication {
            val hub = RoomHub(RoomConfig())
            setup(hub)
            val client = wsClient()
            client.webSocket("/ws/lobby?u=ana") {
                val ana = this
                assertEquals(Msg.presence("ana"), text())
                client.webSocket("/ws/lobby?u=bob") {
                    assertEquals(Msg.presence("ana", "bob"), text())
                    assertEquals(Msg.joined("bob"), ana.text())
                }
                assertEquals(Msg.left("bob"), text())
                assertNull(withTimeoutOrNull(300) { incoming.receive() })
            }
        }

    @Test
    fun `route rooms with identify lambda sends literal events`() =
        testApplication {
            setup(RoomHub(RoomConfig()))
            // route.rooms("/ws/{room}", hub) { call -> identify }
            val client = wsClient()
            client.webSocket("/ws/lit?u=ana") {
                val ana = this
                assertEquals("""{"type":"presence","members":["ana"]}""", text())
                client.webSocket("/ws/lit?u=bob") {
                    text()
                    assertEquals("""{"type":"joined","member":"bob"}""", ana.text())
                }
            }
            val ana = "ana"
            assertEquals("""{"type":"joined","member":"ana"}""", Msg.joined(ana))
            assertEquals("""{"type":"presence","members":[...]}""", Msg.presence("...").replace("\"...\"", "..."))
        }

    @Test
    fun `a message above maxMessageBytes closes with 1009`() =
        testApplication {
            setup(RoomHub(RoomConfig(maxMessageBytes = 10)))
            wsClient().webSocket("/ws/r?u=ana") {
                text()
                send("12345678901")
                assertEquals(1009.toShort(), closeCode())
            }
        }

    @Test
    fun `too many messages close only that client with 1008`() =
        testApplication {
            val hub = RoomHub(RoomConfig(messagesPerSecond = 2, clock = { 0L }))
            setup(hub)
            val client = wsClient()
            client.webSocket("/ws/r?u=bob") {
                val bob = this
                assertEquals(Msg.presence("bob"), text())
                client.webSocket("/ws/r?u=ana") {
                    assertEquals(Msg.presence("ana", "bob"), text())
                    assertEquals(Msg.joined("ana"), bob.text())
                    send("a")
                    send("b")
                    send("c")
                    assertEquals(1008.toShort(), closeCode())
                }
                assertEquals("a", text())
                assertEquals("b", text())
                assertEquals(Msg.left("ana"), text())
                assertEquals(listOf(Member("bob")), hub.members("r"))
            }
        }

    @Test
    fun `closing the hub closes sessions with 1001`() =
        testApplication {
            val hub = RoomHub(RoomConfig())
            setup(hub)
            wsClient().webSocket("/ws/r?u=ana") {
                text()
                hub.close()
                assertEquals(1001.toShort(), closeCode())
            }
        }
}
