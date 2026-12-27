# Project record

## Objective

Add rooms to Ktor WebSockets with presence, message and connection limits, slow client handling and clean shutdown, so that a server does not need its own session map and a single slow client cannot block the others.

## Scope

- In scope: `RoomHub`, `RoomConfig`, `Member`, `rooms`, `CloseCodes`, presence and joined/left events, member, message-size and rate limits, bounded per-member queues, replacement of duplicate connections, and clean shutdown inside one server process.
- Out of scope: rooms shared between servers, storing messages and authentication itself.

## Timeline

| Date | Event                                                 |
| ---- | ----------------------------------------------------- |
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric                  | Value               |
| ----------------------- | ------------------- |
| Tokens (input / output) | 229892 / 63740      |
| Hours (human)           | pending measurement |
| Cost (USD)              | 0.4605              |
