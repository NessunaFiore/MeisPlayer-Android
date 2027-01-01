package com.nessunafiore.meisplayer.link

/** Desde dónde se sigue aquí lo que quedó en pausa en la PC. */
data class Wanted(
    /** Canciones que se saltan. */
    val skip: Int = 0,
    /** Desde el principio de la canción. */
    val restart: Boolean = false,
    val at: Long = System.currentTimeMillis(),
) {
    /** La respuesta aún puede llegar. */
    fun waiting(now: Long = System.currentTimeMillis()) = now - at < ANSWER_MS

    /** Lo que llega, ajustado a lo que se pidió: siempre suena. */
    fun of(m: Message.Transfer) =
        Message.Transfer(m.tracks.drop(skip.coerceAtMost((m.tracks.size - 1).coerceAtLeast(0))), if (restart) 0 else m.positionMs, true)

    companion object {
        private const val ANSWER_MS = 15_000L

        /** Nulo si la orden no hace sonar nada. */
        fun by(action: Action, value: Double?) = when (action) {
            Action.PLAY -> Wanted()
            Action.PREVIOUS -> Wanted(restart = true)
            Action.NEXT -> Wanted(1, true)
            Action.JUMP -> Wanted((value ?: 0.0).toInt().coerceAtLeast(0) + 1, true)
            else -> null
        }
    }
}
