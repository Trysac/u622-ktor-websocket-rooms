# Stack

## Used

| Tool | Why |
|---|---|
| Kotlin 2 on the JVM (Java 21 or later) | Language and target of the library. |
| Kotlin standard library | The only runtime dependency besides the libraries below. |
| Ktor server (`ktor-server-core`, `ktor-server-websockets`) 3.2 or later, below 4 | WebSocket routing and sessions. |
| kotlinx.coroutines (`kotlinx-coroutines-core`) 1.10 or later, below 2 | Channels, the per-member writer coroutines and the shutdown scope. |
| Ktor test host (`ktor-server-test-host`), Ktor client WebSockets, kotlinx.coroutines test | Development-only: `testApplication` and real WebSocket clients in the tests. |
| JUnit 5 | Test framework used by the test classes. |
