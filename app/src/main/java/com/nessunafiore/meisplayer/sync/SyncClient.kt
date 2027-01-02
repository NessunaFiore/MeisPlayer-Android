package com.nessunafiore.meisplayer.sync

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Another device's copy; [data] is null when it is the one already seen. */
class Slot(val device: String, val rev: Long, val data: String?)

/** [mine] is the number of this device's copy; 0 when the server has none. */
class Reply(val mine: Long, val slots: List<Slot>)

/** The server only stores one opaque copy per device. Calls block and throw when it cannot be reached. */
interface Mailbox {
    /** The whole sync in one request: leaves [copy], if there is one, and brings what is not in [seen]. */
    fun exchange(keys: SyncKeys, device: String, seen: Map<String, Long>, copy: String?): Reply
    fun delete(keys: SyncKeys, device: String)
}

/** The server answered, and said no. */
class SyncRefused(val code: Int, private val reason: String = "") : IOException("sync server answered $code") {
    /** Until when to leave it alone: insisting would only use up more. */
    fun restUntil(now: Long): Long? = when {
        // The free requests of the day are used up: they come back at 00:00 UTC.
        code == 429 && OUT_OF_QUOTA in reason -> (now / SyncWatch.DAY + 1) * SyncWatch.DAY
        code == 429 -> now + 2 * SyncWatch.MINUTE
        code >= 500 -> now + 60 * SyncWatch.MINUTE
        else -> null
    }

    private companion object { const val OUT_OF_QUOTA = "1027" }
}

/** [Mailbox] over HTTP: the vault routes of party-server. */
class SyncClient(http: OkHttpClient, private val server: String) : Mailbox {
    // A stalled request would hold up every later round.
    private val http = http.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()

    private fun call(keys: SyncKeys, device: String, change: Request.Builder.() -> Request.Builder): String {
        val request = Request.Builder().url("$server/vaults/${keys.vault}/slots/$device")
            .header("Authorization", "Bearer ${keys.token}").change().build()
        return http.newCall(request).execute().use { response ->
            val text = response.body.string()
            if (!response.isSuccessful && response.code != 404) throw SyncRefused(response.code, text)
            text
        }
    }

    override fun exchange(keys: SyncKeys, device: String, seen: Map<String, Long>, copy: String?): Reply {
        val known = seen.entries.joinToString(",") { "${it.key}:${it.value}" }
        val answer = JSONObject(call(keys, device) { header("X-Seen", known).post(copy.orEmpty().toRequestBody()) })
        val slots = answer.getJSONArray("slots")
        return Reply(answer.getLong("mine"), List(slots.length()) {
            val slot = slots.getJSONObject(it)
            Slot(slot.getString("device"), slot.getLong("rev"), if (slot.has("data")) slot.getString("data") else null)
        })
    }

    override fun delete(keys: SyncKeys, device: String) { call(keys, device) { delete() } }
}
