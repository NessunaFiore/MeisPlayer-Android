package com.nessunafiore.meisplayer.streaming

/** Resumen corto de por qué falló cada método, para mostrarlo en el aviso. Nunca incluye direcciones, cookies ni tokens. */
class StreamTrace {
    private val steps = LinkedHashMap<String, String>()

    fun add(step: String, error: Throwable) { steps[step] = describe(error) }

    override fun toString() = steps.entries.joinToString(" · ") { "${it.key}: ${it.value}" }

    companion object {
        fun describe(error: Throwable): String {
            if (error is StreamException) return error.kind.name
            val name = error.javaClass.simpleName
            val text = error.message.orEmpty().lineSequence().firstOrNull().orEmpty()
                .replace(Regex("https?://\\S+"), "").replace(Regex("\\S{25,}"), "…").trim().take(60)
            return if (text.isEmpty()) name else "$name $text"
        }
    }
}
