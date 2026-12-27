package io.github.trysac.ktor_websocket_rooms

import io.ktor.websocket.WebSocketSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Rooms of WebSocket members inside one server process.
 *
 * Broadcasts never wait for a client: every member has a bounded queue and a member whose queue is
 * full is closed with 4008. A room without members is removed.
 */
public class RoomHub(
    /** The limits applied by this hub. */
    public val config: RoomConfig = RoomConfig(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val registry = RoomRegistry(config)
    private val pump = SessionPump(scope)

    /**
     * Adds [member] to [room]. The member first receives a `presence` event, the others a `joined` event.
     * A second connection with the same id replaces the first, which is closed with 4001 without a `left`
     * event. Returns false, after closing [session] with 1013, 1008 or 1001, when the join is refused.
     */
    public suspend fun join(
        room: String,
        member: Member,
        session: MemberSession,
    ): Boolean {
        val conn = Connection(member, session, Channel<String>(config.queueSize))
        val evicted = ArrayList<Connection>()
        val admission = registry.admit(room, conn, evicted)
        pump.evict(evicted)
        val refusal = admission.refusal
        if (refusal != null) {
            runCatching { session.close(refusal.first, refusal.second) }
            return false
        }
        admission.replaced?.let { old ->
            runCatching { old.session.close(CloseCodes.REPLACED, "replaced by a newer connection") }
        }
        pump.start(conn) { drop(room, conn) }
        return true
    }

    /** Same as [join] for a Ktor [WebSocketSession]. */
    public suspend fun join(
        room: String,
        member: Member,
        session: WebSocketSession,
    ): Boolean = join(room, member, session.asMemberSession())

    /**
     * Queues [text] for every member of [room] except [except]; returns how many queues accepted it.
     * Never waits for a slow client.
     *
     * @throws RoomsException with code `message_too_large` when [text] exceeds `maxMessageBytes`
     */
    public fun broadcast(
        room: String,
        text: String,
        except: Member? = null,
    ): Int {
        if (text.encodeToByteArray().size > config.maxMessageBytes) {
            throw RoomsException("message_too_large", "message exceeds maxMessageBytes")
        }
        val evicted = ArrayList<Connection>()
        val delivered = registry.broadcast(room, text, except?.id, evicted)
        pump.evict(evicted)
        return delivered
    }

    /** Removes [member] from every room, sends one `left` event and closes its session; false if absent. */
    public fun leave(member: Member): Boolean {
        val gone = detach(member, null)
        gone.forEach { pump.closeAsync(it, CloseCodes.NORMAL, "left") }
        return gone.isNotEmpty()
    }

    internal fun disconnect(
        member: Member,
        session: MemberSession,
    ): Boolean = detach(member, session).isNotEmpty()

    /** The members of [room] sorted by id; empty when the room does not exist. */
    public fun members(room: String): List<Member> = registry.members(room)

    /** The names of the existing rooms, sorted. */
    public fun roomNames(): List<String> = registry.roomNames()

    /** Closes every session with 1001 and refuses later joins. Safe to call twice. */
    public suspend fun close() {
        val all = registry.shutdown()
        coroutineScope {
            all.forEach { conn ->
                launch { runCatching { conn.session.close(CloseCodes.GOING_AWAY, "server shutting down") } }
            }
        }
        scope.cancel()
    }

    private fun detach(
        member: Member,
        only: MemberSession?,
    ): List<Connection> =
        registry
            .connectionsOf(member)
            .filter { only == null || it.second.session == only }
            .filter { drop(it.first, it.second) }
            .map { it.second }

    private fun drop(
        room: String,
        conn: Connection,
    ): Boolean {
        val evicted = ArrayList<Connection>()
        val removed = registry.remove(room, conn, evicted)
        pump.evict(evicted)
        return removed
    }
}
