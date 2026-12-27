package io.github.trysac.ktor_websocket_rooms

/** JSON events sent to members. */
internal object Events {
    private const val QUOTE = '\u0022'
    private const val BACKSLASH = '\u005C'
    private const val SPACE = ' '
    private const val HEX = 16
    private const val UNICODE_WIDTH = 4

    fun joined(id: String): String = """{"type":"joined","member":${quote(id)}}"""

    fun left(id: String): String = """{"type":"left","member":${quote(id)}}"""

    fun presence(ids: List<String>): String =
        ids.joinToString(",", prefix = """{"type":"presence","members":[""", postfix = "]}") { quote(it) }

    fun quote(text: String): String =
        buildString {
            append(QUOTE)
            for (c in text) {
                when {
                    c == QUOTE || c == BACKSLASH -> append(BACKSLASH).append(c)
                    c < SPACE -> append(BACKSLASH).append('u').append(c.code.toString(HEX).padStart(UNICODE_WIDTH, '0'))
                    else -> append(c)
                }
            }
            append(QUOTE)
        }
}
