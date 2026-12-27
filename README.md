# ktor-websocket-rooms

Rooms for Ktor WebSockets with presence, message and connection limits, slow client handling and clean shutdown. Every Ktor WebSocket server ends up writing its own map of sessions, and such maps often leak members or block on one slow client. This library keeps that map in one place, with bounded queues per member so a slow client cannot delay the others. Rooms live in one server process.

## Installation

The package is not published yet; install from the repository:

```
git clone https://github.com/Trysac/u622-ktor-websocket-rooms
```

and include the build in your project, or publish it to your local Maven repository. The package is `io.github.trysac:ktor-websocket-rooms`, with the Kotlin package `io.github.trysac.ktor_websocket_rooms`. It requires Kotlin 2, Java 21 or later, and Ktor 3.2 or later.

## Usage

```kotlin
import io.github.trysac.ktor_websocket_rooms.*
import io.ktor.server.application.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*

val hub = RoomHub(RoomConfig(maxMembers = 50))

fun Application.module() {
    install(WebSockets)
    routing { rooms("/ws/{room}", hub) { call -> call.request.queryParameters["user"]?.let { Member(it) } } }
}
```

Members receive a `presence` event on join, the others a `joined` event, and the others a `left` event when a member leaves. Text messages of a member are broadcast to the other members of the room.

## Public API

- `RoomHub(config: RoomConfig = RoomConfig())`: `join(room, member, session)` returns `Boolean` (`MemberSession` or Ktor `WebSocketSession` overloads); `broadcast(room, text, except)` returns the number of queues that accepted the message; `leave(member)` returns `Boolean`; `members(room)` and `roomNames()` return sorted lists; `suspend close()` closes all sessions with 1001 and refuses later joins.
- `Route.rooms(path, hub, identify)` serves the room at `path`, which must contain a `{room}` parameter. `identify` returns a `Member` or `null`; `null` closes the connection with 1008. The Ktor WebSockets plugin must be installed.
- `RoomConfig(maxMembers, maxMessageBytes, messagesPerSecond, queueSize, clock)`: all limits must be between 1 and 1,000,000.
- `Member(id)`: a member identifier, unique inside a room.
- `MemberSession`: the outgoing side of a connection (`send`, `close`); `WebSocketSession.asMemberSession()` adapts a Ktor session.
- `CloseCodes`: the close codes used by the library.

### Errors

- `RoomsException` with code `invalid_config` when a limit is not positive or exceeds 1,000,000.
- `RoomsException` with code `message_too_large` when `broadcast` receives a text longer than `maxMessageBytes` in UTF-8 bytes.

### Limits and options

| Limit | Default | Effect |
|---|---|---|
| `maxMembers` | 100 | the next join to a full room is refused with 1013 |
| `maxMessageBytes` | 65536 | a larger message closes the sender with 1009 |
| `messagesPerSecond` | 100 | more messages from one connection in a one-second window close it with 1008 |
| `queueSize` | 64 | when a member's outgoing queue is full, that member is closed with 4008 |

Room and member names must be non-blank and at most 128 characters; otherwise the join is refused with 1008. Binary frames received by the route close the connection with 1003. A second connection with the same member id replaces the first, which is closed with 4001 without a `left` event.

## Security

See [docs/SECURITY.md](docs/SECURITY.md) for the threat model and the limits of the library.

## How to verify

```
java scripts/Check.java
java scripts/Gradle.java test
```

## License

MIT.
