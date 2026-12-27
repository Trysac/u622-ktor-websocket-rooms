package io.github.trysac.ktor_websocket_rooms

import kotlinx.coroutines.channels.Channel

/** One live connection of a member with its bounded outgoing queue. */
internal class Connection(
    val member: Member,
    val session: MemberSession,
    val queue: Channel<String>,
)

/** Result of an admission attempt: a refusal (code and reason) or the connection that was replaced. */
internal class Admission(
    val refusal: Pair<Short, String>?,
    val replaced: Connection?,
)
