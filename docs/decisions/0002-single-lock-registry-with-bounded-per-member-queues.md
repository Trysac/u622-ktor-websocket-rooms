# Single-lock registry with bounded per-member queues

Status: accepted (generated, pending human review)

## Context

Chat and game servers on Ktor keep a map of sessions that leaks members or blocks every broadcast on one slow client. Events must be ordered and a lost connection must produce exactly one left event.

## Decision

All room state lives in one RoomRegistry guarded by one lock. Broadcasts only enqueue into a bounded Channel per member with trySend, and a writer coroutine per member sends. A full queue evicts the member with 4008. Removal compares connection identity so it is idempotent and a replaced connection cannot remove its replacement. The hub works on a small MemberSession interface with a Ktor adapter, so limits can be tested without sockets.

## Consequences

Broadcasts never wait and keep one global order per room, at the cost of a single lock per hub, which is fine for one process. Rooms cannot be shared between servers. Messages that sit in a queue are dropped when the hub closes.
