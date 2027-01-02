package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.SyncEngine
import com.nessunafiore.meisplayer.sync.SyncWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Ordinary use in a random order: in the end every phone has the same, and nothing is missing. */
class SyncRandomTest {
    private class World(count: Int) {
        val server = MemoryMailbox()
        var clock = 1_000_000L
        val phones = List(count) { FakePhone() }
        val engines = phones.mapIndexed { i, phone ->
            SyncEngine(CoroutineScope(Dispatchers.Unconfined), phone, phone, server, "d$i", Dispatchers.Unconfined) { clock.also { clock += 1_000 } }
        }
        val out = BooleanArray(count)
        val link: String
        val added = mutableListOf<String>()
        val removed = mutableSetOf<String>()
        val log = mutableListOf<String>()

        init {
            engines[0].create()
            link = engines[0].link()!!
            for (engine in engines.drop(1)) engine.join(link)
            everyone(2)
        }

        fun everyone(times: Int) = repeat(times) { for (i in phones.indices) sync(i) }

        // A day each time: this is not about the allowance.
        fun sync(i: Int) = runBlocking { clock += SyncWatch.DAY; if (!out[i]) engines[i].sync() }

        fun back(i: Int) { if (out[i]) { out[i] = false; engines[i].join(link) } }

        /** [calm]: nobody leaves, and a list is deleted only once everyone has seen what it had. */
        fun act(random: Random, calm: Boolean) {
            val i = random.nextInt(phones.size)
            val kind = random.nextInt(100)
            if (calm && kind in 19..24) everyone(4)
            val phone = phones[i]
            val all = phone.lists().filterNot { it.favorites }
            val pick = if (all.isEmpty()) null else all[random.nextInt(all.size)]
            val name = NAMES[random.nextInt(NAMES.size)]
            log += "d$i $kind $name"
            when {
                kind <= 11 -> phone.createList(name, null)
                kind in 53..93 -> sync(i)
                kind in 94..96 -> if (!calm && !out[i]) { engines[i].leave(); out[i] = true }
                kind > 96 -> back(i)
                pick == null -> Unit
                kind <= 18 -> phone.renameList(pick.id, name)
                kind <= 24 -> {
                    phone.deleteList(pick.id)
                    removed += pick.tracks.map { it.id }
                    if (calm) everyone(4)
                }
                kind <= 46 -> {
                    val song = Track.stream("s${added.size}", "t${added.size}", "A", "", 200_000, null)
                    added += song.id
                    phone.setTracks(pick.id, pick.tracks + song)
                }
                pick.tracks.isNotEmpty() -> {
                    val gone = pick.tracks[random.nextInt(pick.tracks.size)]
                    removed += gone.id
                    phone.setTracks(pick.id, pick.tracks - gone)
                }
            }
        }
    }

    private fun run(seed: Int, count: Int, calm: Boolean) {
        val random = Random(seed * 7919L + 1)
        val world = World(count)
        repeat(8 + seed % 40) { world.act(random, calm) }
        for (i in 0 until count) world.back(i)
        world.everyone(4)
        val views = world.phones.map { phone -> phone.lists().map { l -> l.name + l.tracks.map { it.id }.sorted() }.sorted() }
        for (view in views) assertEquals("seed $seed of $count: ${world.log}", views[0], view)
        if (calm) {
            val here = world.phones[0].lists().flatMap { l -> l.tracks.map { it.id } }.toSet()
            val lost = world.added.filter { it !in world.removed && it !in here }
            assertTrue("seed $seed of $count: $lost ${world.log}", lost.isEmpty())
        }
    }

    private val seeds = System.getenv("MEIS_SEEDS")?.toInt() ?: 60

    @Test
    fun everyPhoneEndsUpWithTheSame() = repeat(seeds) { run(it, 2 + it % 2, false) }

    @Test
    fun noSongGoesMissing() = repeat(seeds) { run(it, 2 + it % 2, true) }

    private companion object { val NAMES = listOf("Rock", "Gym", "Road") }
}
