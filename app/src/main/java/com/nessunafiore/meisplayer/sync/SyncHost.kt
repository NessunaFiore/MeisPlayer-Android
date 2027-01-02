package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.model.Track

data class SyncUi(
    val linked: Boolean = false,
    val synced: Boolean = false,
    val failed: Boolean = false,
    /** The automatic ones of the day are used up. */
    val spent: Boolean = false,
    /** This phone was removed from the group, or the group changed its key without it. */
    val moved: Boolean = false,
    val offer: ResumeOffer? = null,
    val conflicts: List<ConflictUi> = emptyList(),
)

/** A clash in words: [subject] is the title of a song or the name of a setting; [list] is empty for favorites. */
data class ConflictUi(val key: String, val kind: ConflictKind, val list: String, val subject: String, val options: List<OptionUi>) {
    companion object {
        fun of(shared: SharedState, c: Conflict): ConflictUi {
            val list = shared.lists[c.list]
            val title = list?.items?.get(c.id)?.track?.optString("title")
            return ConflictUi(c.key, c.kind, list?.name.orEmpty(), title ?: c.id, c.options.map { OptionUi(it.value, shared.devices[it.by].orEmpty(), it.at) })
        }
    }
}
data class OptionUi(val value: Any, val device: String, val at: Long)

/** The queue from the current song on. [playing] false when it is paused. */
data class Playing(val tracks: List<Track>, val positionMs: Long, val playing: Boolean)

/** What the engine needs from the phone. */
interface SyncHost {
    /** The group secret and this device's slot, kept encrypted. */
    fun group(): String?
    fun saveGroup(value: String)
    /** What was agreed with the group, as one text. */
    fun load(): String?
    fun store(text: String?)
    /** Nothing may use the internet now. */
    fun closed(): Boolean = false
    /** The new link of the group, if one of [boxes] is for this phone. */
    fun openBox(boxes: Map<String, String>): String?
    /** [boxes] say that the linked computer removed this phone: nothing is left to connect to. */
    fun removed(boxes: Map<String, String>) = Unit
    /** Null until something has been heard since the app started. */
    suspend fun playing(): Playing?
    fun takeOver(tracks: List<Track>, positionMs: Long)
    fun log(message: String)
}
