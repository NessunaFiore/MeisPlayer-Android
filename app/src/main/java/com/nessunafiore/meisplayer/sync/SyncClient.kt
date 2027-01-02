package com.nessunafiore.meisplayer.sync

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** [SlotStore] over HTTP: the vault routes of party-server. */
class SyncClient(http: OkHttpClient, private val server: String) : SlotStore {
    // A stalled request would hold up every later round.
    private val http = http.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()

    private fun call(keys: SyncKeys, device: String, change: Request.Builder.() -> Request.Builder, missing: String? = null): String {
        val slot = if (device.isEmpty()) "" else "/$device"
        val request = Request.Builder().url("$server/vaults/${keys.vault}/slots$slot")
            .header("Authorization", "Bearer ${keys.token}").change().build()
        return http.newCall(request).execute().use { response ->
            if (response.code == 404 && missing != null) return missing
            if (!response.isSuccessful) throw SyncRefused(response.code)
            response.body.string()
        }
    }

    /** A group nobody wrote to yet has no devices. */
    override fun devices(keys: SyncKeys): List<Slot> {
        val text = call(keys, "", { get() }, missing = "")
        if (text.isEmpty()) return emptyList()
        val slots = org.json.JSONObject(text).getJSONArray("slots")
        return List(slots.length()) {
            val slot = slots.getJSONObject(it)
            // The revision restarts if a slot is removed and made again; the date does not.
            val rev = slot.optLong("rev")
            Slot(slot.getString("device"), if (rev > 0) "$rev@${slot.optLong("updated")}" else "")
        }
    }

    override fun get(keys: SyncKeys, device: String) = call(keys, device, { get() }, missing = "").ifEmpty { null }

    override fun put(keys: SyncKeys, device: String, sealed: String) {
        call(keys, device, { put(sealed.toRequestBody()) })
    }

    override fun delete(keys: SyncKeys, device: String) {
        call(keys, device, { delete() }, missing = "")
    }
}
