package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.ListInfo
import com.nessunafiore.meisplayer.link.ListSync
import com.nessunafiore.meisplayer.link.Message
import com.nessunafiore.meisplayer.model.Track
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ListSyncTest {
    private fun track(id: String) = Track(id, id, "Ana", "", 1000)

    /** Mismos textos que el test del escritorio (link/protocol.rs). */
    @Test fun speaksLikeTheComputer() {
        val patch = "{\"type\":\"listPatch\",\"token\":3,\"id\":0,\"name\":\"Viaje\",\"source\":null,\"drop\":[\"k\"],\"add\":[],\"order\":[\"+0\"],\"last\":true}"
        assertEquals(Message.ListPatch(3, 0, "Viaje", null, listOf("k"), emptyList(), listOf("+0"), true), Message.fromJson(JSONObject(patch)))
        val index = Message.ListIndex(true, listOf(ListInfo(1, "favorites", true, null, "a"))).toJson()
        assertEquals(JSONObject("{\"type\":\"listIndex\",\"first\":true,\"lists\":[{\"id\":1,\"name\":\"favorites\",\"favorites\":true,\"source\":null,\"digest\":\"a\"}]}").toString(), JSONObject(index.toString()).toString())
        val applied = Message.ListApplied(3, 9, "a", "b", listOf("k", null, "")).toJson()
        assertEquals(JSONObject("{\"type\":\"listApplied\",\"token\":3,\"id\":9,\"before\":\"a\",\"digest\":\"b\",\"keys\":[\"k\",null,\"\"]}").toString(), JSONObject(applied.toString()).toString())
        assertEquals(Message.ListWant(listOf(4, 5)), Message.fromJson(JSONObject("{\"type\":\"listWant\",\"ids\":[4,5]}")))
        assertEquals(Message.ListDrop(4), Message.fromJson(JSONObject("{\"type\":\"listDrop\",\"id\":4}")))
    }

    @Test fun removesAddsAndOrders() {
        val now = listOf("a", "mía", "b", "c").map(::track)
        // "+1" no se encontró y «mía» aún no la conoce el PC.
        val after = ListSync.arrange(now, listOf("b"), listOf(track("d"), null), listOf("+0", "c", "+1", "a"))
        assertEquals(listOf("d", "c", "a", "mía"), after.map { it.id })
    }

    @Test fun aSongAlreadyThereIsNotRepeated() {
        val after = ListSync.arrange(listOf(track("a")), emptyList(), listOf(track("a"), track("b")), listOf("+0", "+1"))
        assertEquals(listOf("a", "b"), after.map { it.id })
    }

    @Test fun anyChangeIsNoticed() {
        val one = ListSync.digest("A", listOf("a", "b"))
        assertEquals(one, ListSync.digest("A", listOf("a", "b")))
        assertNotEquals(one, ListSync.digest("A", listOf("b", "a")))
        assertNotEquals(one, ListSync.digest("B", listOf("a", "b")))
    }
}
