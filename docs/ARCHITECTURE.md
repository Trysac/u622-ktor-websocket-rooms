# Architecture

`ktor-websocket-rooms` adds rooms to Ktor WebSockets inside one server process. It uses only the Kotlin standard library, Ktor and kotlinx.coroutines.

## Components

| Component | Role |
|---|---|
| `RoomHub` | Public entry point: `join`, `broadcast`, `leave`, `disconnect` (internal), `members`, `roomNames`, `close`. |
| `RoomRegistry` | All room state behind one lock: admission, removal, fan-out, shutdown. |
| `SessionPump` | Starts one writer coroutine per member that drains its bounded queue into the session, and closes sessions in the background. |
| `rooms(path, hub, identify)` | Ktor route: identification, message size and rate checks, broadcast of text frames. |
| `RateLimiter` | Fixed one-second window per connection, with an injectable clock. |
| `Events` | Builds the JSON events `joined`, `left` and `presence` and escapes strings. |
| `RoomConfig`, `Member`, `CloseCodes`, `MemberSession` | Limits, identity, close codes and the outgoing session abstraction. |

## Behaviour

- A broadcast only enqueues each message with a non-suspending `trySend` under the registry lock. A slow client therefore never delays the others, and members see the messages of one sender in the same order.
- A member whose queue is full is removed, the others receive a `left` event, and the member is closed with 4008.
- Removal compares the connection object. A lost connection yields one `left` event, and a replaced connection never removes its replacement.
- A second connection with the same id replaces the first, which is closed with 4001 without a `left` event.
- A room without members is removed. `close()` closes all sessions with 1001 and refuses later joins.
- Presence is sent sorted by member id to a joining member; `joined` and `left` go to the other members.

## Limits

Defaults: `maxMembers` 100, `maxMessageBytes` 65536, `messagesPerSecond` 100, `queueSize` 64. Room and member names are at most 128 characters. Out of scope: rooms shared between servers, storing messages and authentication itself.
