# Testing

## Running

```sh
java scripts/Gradle.java test   # JUnit 5 tests
java scripts/Check.java         # the gates
```

## Test files

All tests are in `src/test/kotlin/io/github/trysac/ktor_websocket_rooms/`.

- `RoomsRouteTest.kt`: starts the framework with `testApplication` and real Ktor WebSocket clients. Covers the 1008 close when `identify` returns `null`, join and leave events reaching the other member, the literal JSON events, the 1009 close for a message above `maxMessageBytes`, the 1008 close of only the client that exceeds `messagesPerSecond`, and the 1001 close when the hub is closed.
- `TestSupport.kt`: helpers shared by the tests. `FakeSession` records sent texts and closes, can block sends through a gate, or fail sends; `awaitTrue` polls a condition with a timeout; `Msg` builds the expected JSON events.
- `TextPropertiesTest.kt`: contains `RateLimiterTest` (window behaviour with an injected clock) and `EventsTest` (string escaping and the shape of the events). Despite its name, it has no property-based tests.
- `TextTest.kt`: contains `RoomHubTest` and `RoomConfigTest`. `RoomHubTest` uses fake sessions and covers member listing and leave, presence ordering and `joined` delivery, a lost connection producing one `left` event, replacement with 4001, `maxMembers` refusal with 1013, invalid names with 1008, a full queue closing only that member with 4008, the order of messages from 20 senders with 50 messages each, empty room removal and shutdown with 1001, broadcast counts and `except`, and escaping of member ids. `RoomConfigTest` covers defaults and rejection of non-positive limits with `invalid_config`.

## Policy

- Tests must not use the network or a remote service. Time-dependent behaviour is tested with an injected clock or with bounded waits.
- Tests assert returned values, close codes and thrown exceptions with their codes.
