package com.nessunafiore.meisplayer.streaming.source

import com.nessunafiore.meisplayer.model.Track

/** Reúne las fuentes de música, en el orden en que se muestran: el resto de la app no necesita saber cuál responde. */
class MusicCatalog(private val sources: List<MusicSource>) {
    val enabled: List<MusicSource> get() = sources.filter { it.enabled }

    suspend fun similarTo(track: Track): List<Track> = enabled.firstOrNull { it.handles(track) }?.similarTo(track).orEmpty()

    suspend fun collection(id: String, title: String): MusicCollection = sources.first { it.opens(id) }.collection(id, title)
}
