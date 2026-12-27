package io.github.trysac.ktor_websocket_rooms

/** Room state; every access is guarded by one lock so event order is the same for every member. */
internal class RoomRegistry(
    private val config: RoomConfig,
) {
    private val lock = Any()
    private val rooms = HashMap<String, LinkedHashMap<String, Connection>>()
    private var closed = false

    fun admit(
        room: String,
        conn: Connection,
        evicted: MutableList<Connection>,
    ): Admission =
        synchronized(lock) {
            val refusal = refusalFor(room, conn.member)
            if (refusal != null) {
                return@synchronized Admission(refusal, null)
            }
            val members = rooms.getOrPut(room) { LinkedHashMap() }
            val replaced = members.put(conn.member.id, conn)
            replaced?.queue?.close()
            conn.queue.trySend(Events.presence(members.keys.sorted()))
            if (replaced == null) {
                fanOutLocked(room, Events.joined(conn.member.id), conn.member.id, evicted)
            }
            Admission(null, replaced)
        }

    fun remove(
        room: String,
        conn: Connection,
        evicted: MutableList<Connection>,
    ): Boolean =
        synchronized(lock) {
            val removed = detachLocked(room, conn)
            if (removed) {
                fanOutLocked(room, Events.left(conn.member.id), conn.member.id, evicted)
            }
            removed
        }

    fun broadcast(
        room: String,
        text: String,
        except: String?,
        evicted: MutableList<Connection>,
    ): Int = synchronized(lock) { fanOutLocked(room, text, except, evicted) }

    fun connectionsOf(member: Member): List<Pair<String, Connection>> =
        synchronized(lock) { rooms.mapNotNull { (name, room) -> room[member.id]?.let { name to it } } }

    fun members(room: String): List<Member> =
        synchronized(lock) { rooms[room]?.keys?.sorted()?.map { Member(it) } ?: emptyList() }

    fun roomNames(): List<String> = synchronized(lock) { rooms.keys.sorted() }

    fun shutdown(): List<Connection> =
        synchronized(lock) {
            closed = true
            val all = rooms.values.flatMap { it.values }
            rooms.clear()
            all.forEach { it.queue.close() }
            all
        }

    private fun refusalFor(
        room: String,
        member: Member,
    ): Pair<Short, String>? {
        val current = rooms[room]
        return when {
            closed -> {
                CloseCodes.GOING_AWAY to "server shutting down"
            }

            listOf(room, member.id).any { it.isBlank() || it.length > MAX_NAME_LENGTH } -> {
                CloseCodes.POLICY_VIOLATION to "invalid room or member name"
            }

            current != null && member.id !in current && current.size >= config.maxMembers -> {
                CloseCodes.TRY_AGAIN_LATER to "room is full"
            }

            else -> {
                null
            }
        }
    }

    private fun detachLocked(
        room: String,
        conn: Connection,
    ): Boolean =
        rooms[room]?.takeIf { it[conn.member.id] === conn }?.let { members ->
            members.remove(conn.member.id)
            if (members.isEmpty()) {
                rooms.remove(room)
            }
            conn.queue.close()
            true
        } ?: false

    private fun fanOutLocked(
        room: String,
        text: String,
        except: String?,
        evicted: MutableList<Connection>,
    ): Int {
        val targets = rooms[room]?.values?.filter { it.member.id != except } ?: return 0
        val slow = ArrayList<Connection>()
        var delivered = 0
        for (conn in targets) {
            if (conn.queue.trySend(text).isSuccess) delivered++ else slow.add(conn)
        }
        for (conn in slow) {
            if (detachLocked(room, conn)) {
                evicted.add(conn)
                fanOutLocked(room, Events.left(conn.member.id), conn.member.id, evicted)
            }
        }
        return delivered
    }

    private companion object {
        const val MAX_NAME_LENGTH = 128
    }
}
