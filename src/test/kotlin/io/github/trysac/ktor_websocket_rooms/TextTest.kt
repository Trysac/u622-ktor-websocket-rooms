package io.github.trysac.ktor_websocket_rooms

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Hub level tests with fake sessions. */
class RoomHubTest {
    @Test
    fun `room operations keep the member list`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val ana = Member("ana")
            val bob = Member("bob")
            assertTrue(hub.join("r", bob, FakeSession()))
            assertTrue(hub.join("r", ana, FakeSession()))
            assertEquals(listOf(ana, bob), hub.members("r"))
            assertEquals(emptyList<Member>(), hub.members("none"))
            assertTrue(hub.leave(ana))
            assertFalse(hub.leave(ana))
            assertEquals(listOf(bob), hub.members("r"))
            hub.close()
        }

    @Test
    fun `presence is sorted and joined goes to the others`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val zed = FakeSession()
            val amy = FakeSession()
            hub.join("r", Member("zed"), zed)
            awaitTrue { zed.sent.size == 1 }
            assertEquals(Msg.presence("zed"), zed.sent[0])
            hub.join("r", Member("amy"), amy)
            awaitTrue { amy.sent.size == 1 && zed.sent.size == 2 }
            assertEquals(Msg.presence("amy", "zed"), amy.sent[0])
            assertEquals(Msg.joined("amy"), zed.sent[1])
            hub.close()
        }

    @Test
    fun `a lost connection produces one left event`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val ana = FakeSession()
            hub.join("r", Member("ana"), ana)
            hub.join("r", Member("bob"), FakeSession(failing = true))
            awaitTrue { ana.sent.contains(Msg.left("bob")) }
            delay(100)
            assertEquals(1, ana.sent.count { it == Msg.left("bob") })
            assertFalse(hub.leave(Member("bob")))
            hub.close()
        }

    @Test
    fun `a second connection replaces the first without a left event`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val observer = FakeSession()
            val first = FakeSession()
            val second = FakeSession()
            val ana = Member("ana")
            hub.join("r", Member("o"), observer)
            hub.join("r", ana, first)
            hub.join("r", ana, second)
            assertEquals(4001.toShort(), first.code())
            assertEquals(listOf(ana, Member("o")), hub.members("r"))
            assertFalse(hub.disconnect(ana, first))
            delay(100)
            assertTrue(observer.sent.none { it.contains("left") })
            assertTrue(hub.disconnect(ana, second))
            hub.close()
        }

    @Test
    fun `maxMembers refuses the next join with 1013`() =
        runBlocking {
            val hub = RoomHub(RoomConfig(maxMembers = 2))
            assertTrue(hub.join("r", Member("a"), FakeSession()))
            assertTrue(hub.join("r", Member("b"), FakeSession()))
            val refused = FakeSession()
            assertFalse(hub.join("r", Member("c"), refused))
            assertEquals(1013.toShort(), refused.code())
            assertTrue(hub.join("r", Member("b"), FakeSession()))
            assertEquals(2, hub.members("r").size)
            hub.close()
        }

    @Test
    fun `invalid names are refused with 1008`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val blank = FakeSession()
            assertFalse(hub.join("r", Member(""), blank))
            assertEquals(1008.toShort(), blank.code())
            val long = FakeSession()
            assertFalse(hub.join("x".repeat(129), Member("a"), long))
            assertEquals(1008.toShort(), long.code())
            assertTrue(hub.roomNames().isEmpty())
            hub.close()
        }

    @Test
    fun `a full queue closes only that member with 4008`() =
        runBlocking {
            val hub = RoomHub(RoomConfig(queueSize = 3))
            val gate = CompletableDeferred<Unit>()
            val slow = FakeSession(gate)
            val fast = FakeSession()
            hub.join("r", Member("slow"), slow)
            hub.join("r", Member("fast"), fast)
            repeat(8) {
                hub.broadcast("r", "m$it")
                delay(10)
            }
            assertEquals(4008.toShort(), slow.code())
            awaitTrue { fast.sent.count { it.startsWith("m") } == 8 }
            assertTrue(fast.sent.contains(Msg.left("slow")))
            assertEquals(listOf(Member("fast")), hub.members("r"))
            gate.complete(Unit)
            hub.close()
        }

    @Test
    fun `messages of one sender keep their order`() =
        runBlocking {
            val hub = RoomHub(RoomConfig(queueSize = 2000, maxMembers = 100))
            val sessions = (0 until 20).associate { Member("c$it") to FakeSession() }
            sessions.forEach { (member, session) -> hub.join("r", member, session) }
            withContext(Dispatchers.Default) {
                sessions.keys
                    .map { member ->
                        async { repeat(50) { j -> hub.broadcast("r", "${member.id}:$j", member) } }
                    }.awaitAll()
            }

            fun texts(session: FakeSession) = session.sent.filter { !it.startsWith("{") }
            awaitTrue { sessions.values.all { texts(it).size == 950 } }
            for (session in sessions.values) {
                val bySender = texts(session).groupBy { it.substringBefore(':') }
                assertEquals(19, bySender.size)
                bySender.forEach { (sender, messages) ->
                    assertEquals((0 until 50).map { "$sender:$it" }, messages)
                }
            }
            hub.close()
        }

    @Test
    fun `an empty room is removed and close sends 1001`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val ana = FakeSession()
            val bob = FakeSession()
            hub.join("r", Member("ana"), ana)
            hub.join("q", Member("bob"), bob)
            assertTrue(hub.leave(Member("ana")))
            assertEquals(1000.toShort(), ana.code())
            assertEquals(listOf("q"), hub.roomNames())
            hub.close()
            assertEquals(1001.toShort(), bob.code())
            val late = FakeSession()
            assertFalse(hub.join("q", Member("c"), late))
            assertEquals(1001.toShort(), late.code())
            hub.close()
        }

    @Test
    fun `broadcast counts deliveries and honours except`() =
        runBlocking {
            val hub = RoomHub(RoomConfig(maxMessageBytes = 4))
            val ana = Member("ana")
            listOf("ana", "bob", "cy").forEach { hub.join("r", Member(it), FakeSession()) }
            assertEquals(2, hub.broadcast("r", "hi", ana))
            assertEquals(3, hub.broadcast("r", "hi"))
            assertEquals(0, hub.broadcast("nowhere", "hi"))
            val error = assertThrows<RoomsException> { hub.broadcast("r", "hello") }
            assertEquals("message_too_large", error.code)
            hub.close()
        }

    @Test
    fun `member ids are escaped in events`() =
        runBlocking {
            val hub = RoomHub(RoomConfig())
            val session = FakeSession()
            hub.join("r", Member("a\"b"), session)
            awaitTrue { session.sent.isNotEmpty() }
            val expected = "{\"type\":\"presence\",\"members\":[\"a\u005C\"b\"]}"
            assertEquals(expected, session.sent[0])
            hub.close()
        }
}

/** Tests of [RoomConfig]. */
class RoomConfigTest {
    @Test
    fun `defaults match the specification`() {
        val config = RoomConfig()
        assertEquals(100, config.maxMembers)
        assertEquals(65536, config.maxMessageBytes)
    }

    @Test
    fun `non positive limits are rejected`() {
        val invalid =
            listOf(
                { RoomConfig(maxMembers = 0) },
                { RoomConfig(maxMessageBytes = -1) },
                { RoomConfig(messagesPerSecond = 0) },
                { RoomConfig(queueSize = 0) },
            )
        for (build in invalid) {
            assertEquals("invalid_config", assertThrows<RoomsException> { build() }.code)
        }
    }
}
