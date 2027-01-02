package com.nessunafiore.meisplayer.sync

/**
 * Decides when to sync: on opening, on pausing and when something changed. Never just because time
 * passed. Same rules as sync/watch.rs on the desktop.
 */
class SyncWatch {
    private var lists: String? = null
    private var playing = false
    private var changed: Long? = null
    private var paused: Long? = null
    private var last: Long? = null
    /** How many times in a row the wait doubled. */
    private var streak = 0
    private val gap get() = minOf(AFTER_CHANGE shl streak, AT_MOST)

    private var failing = false
    /** Requests made today. */
    var spent = 0
    /** Pausing is often leaving: at once, unless the day has already had many. */
    private val afterPause get() = when { spent < 12 -> AFTER_CHANGE; spent < 20 -> 2 * MINUTE; else -> AT_MOST }

    private fun rested(gap: Long) = last?.let { it + gap } ?: Long.MIN_VALUE

    val synced get() = last != null

    /** When the next sync is due, if anything asks for one. */
    val due: Long? get() = listOfNotNull(changed, paused).minOrNull()

    /** [lists] is the fingerprint of what is synced here. Returns whether it is time. */
    @Synchronized
    fun look(now: Long, lists: String, playing: Boolean): Boolean {
        if (this.lists != null && this.lists != lists) changed = maxOf(now + QUIET, rested(gap))
        this.lists = lists
        if (playing) paused = null
        else if (this.playing) paused = maxOf(now + PAUSED, rested(afterPause))
        this.playing = playing
        return due.let { it != null && it <= now }
    }

    /** The app is in front again: something may have changed elsewhere. */
    @Synchronized
    fun opened(now: Long) = last != null && rested(AFTER_OPEN) <= now

    /** The user opens the app: the others may have left something while it was closed. */
    @Synchronized
    fun started(now: Long) = rested(AFTER_START) <= now

    /** The app starts: what the last sync left, possibly before it was closed. */
    @Synchronized
    fun restore(last: Long, lists: String) {
        if (this.last != null || last == 0L) return
        this.last = last
        this.lists = lists
    }

    /** Something changed here while the sync was on its way: it goes in the next one. */
    @Synchronized
    fun missed(now: Long) { changed = now + gap }

    /** It did not get there: a few more tries, each one later than the last. */
    @Synchronized
    fun failed(now: Long, lists: String) {
        val tries = if (failing) streak + 1 else 0
        done(now, lists)
        failing = true
        streak = minOf(tries, TRIES)
        changed = if (tries < TRIES) now + gap else null
    }

    @Synchronized
    fun merged(now: Long, lists: String) {
        done(now, lists)
        if (failing) { failing = false; streak = 0 }
    }

    /** What a sync just left here is not a change of the user. */
    @Synchronized
    fun done(now: Long, lists: String) {
        streak = if (last.let { it != null && now - it < 2 * gap }) minOf(streak + 1, 5) else 0
        this.lists = lists
        last = now
        changed = null
        paused = null
    }

    companion object {
        const val SECOND = 1_000L
        const val MINUTE = 60 * SECOND
        const val DAY = 24 * 60 * MINUTE
        private const val QUIET = 5 * SECOND
        private const val PAUSED = 2 * SECOND
        /** It starts short, so that closing right away loses nothing, and doubles while the changes do not stop. */
        private const val AFTER_CHANGE = 15 * SECOND
        private const val AT_MOST = 5 * MINUTE
        private const val AFTER_START = 15 * SECOND
        private const val TRIES = 6
        private const val AFTER_OPEN = 5 * MINUTE

        /** Requests in a day, and how many more when the user asks or the app closes. */
        const val DAILY = 30
        const val EXTRA = 30

        /** Counts one request. False when today's allowance is used up. */
        fun spend(local: SyncLocal, now: Long, asked: Boolean): Boolean {
            if (now < local.rest) return false
            val day = now / DAY
            if (local.day != day) { local.day = day; local.spent = 0 }
            if (local.spent >= if (asked) DAILY + EXTRA else DAILY) return false
            local.spent++
            return true
        }
    }
}
