# Security notes

## Threat model

`io.github.trysac:ktor-websocket-rooms` is a library without its own network listener. It runs inside the caller's Ktor server and handles WebSocket frames that clients send.

### Defended

- **Oversized messages**: `broadcast` rejects texts above `maxMessageBytes` in UTF-8 bytes with `message_too_large`; the route closes the sender with 1009 when a frame's data is larger than the limit or the broadcast is rejected.
- **Flooding**: each connection is limited to `messagesPerSecond` in a fixed one-second window; the excess closes only that connection with 1008.
- **Slow or stalled clients**: each member has a bounded queue of `queueSize`; a full queue closes that member with 4008 and does not delay the other members.
- **Room size**: a join to a room with `maxMembers` members is refused with 1013.
- **Invalid names**: blank room or member names, and names longer than 128 characters, are refused with 1008.
- **Event injection through identifiers**: member ids in JSON events are escaped (quotes, backslashes and control characters below U+0020).
- **Stale or lost connections**: a lost connection is removed once and produces one `left` event; a replaced connection cannot remove its replacement.
- **Binary frames**: binary frames received by the route close the connection with 1003 and are not relayed.

### Not defended

- **Identity**: the library does not authenticate anyone. The `identify` function is the caller's responsibility, and a member id is trusted as given. Anyone who knows the id of a member can open a connection that replaces that member's connection (4001).
- **Rate limiting granularity**: the limit applies per connection, not per client address or per user; a client can open several connections to multiply its allowance.
- **Number of rooms**: the library does not cap how many rooms exist. Memory per room is bounded by `maxMembers` and `queueSize`, but the number of rooms is not.
- **Message content**: texts are relayed without inspection; the library does not sanitize or persist them.
- **Transport security**: the library does not configure TLS, origin checks or cookies; these belong to the Ktor server.
- **Denial of service at the server level**: the library does not limit total connections or bandwidth of the process.
- **Clock**: the rate limit uses the clock given in `RoomConfig`; a clock that does not advance disables the window.

## Supply chain

The library depends only on the Kotlin standard library, Ktor and kotlinx.coroutines, within the version ranges named in the project specification.

## Reporting

To report a vulnerability, see [SECURITY.md](../SECURITY.md).
