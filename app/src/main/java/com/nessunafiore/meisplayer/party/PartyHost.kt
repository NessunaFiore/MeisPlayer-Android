package com.nessunafiore.meisplayer.party

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import com.nessunafiore.meisplayer.streaming.source.SourceId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

data class PartyState(
    /** Dirección de la página; null si no hay party. */
    val url: String? = null,
    val guests: List<String> = emptyList(),
    /** Id de la canción y quién la pidió. */
    val by: Map<String, String> = emptyMap(),
)

class NoNetwork : Exception("sin red local")

/**
 * Party local: los invitados de la misma red abren una página que sirve este teléfono, sin servidores externos.
 * La dirección lleva una clave al azar que cambia en cada party; sin ella no se obtiene nada.
 */
class PartyHost(private val context: Context, private val scope: CoroutineScope, private val player: PlayerConnection, private val catalog: MusicCatalog) {
    private class Open(val token: String, val url: String, val room: PartyRoom) { var server: PartyServer? = null; var sweeper: Job? = null }

    private val _state = MutableStateFlow(PartyState())
    val state: StateFlow<PartyState> = _state.asStateFlow()
    @Volatile private var open: Open? = null
    private val page by lazy { context.assets.open("party/page.html").use { it.readBytes() } }
    private val hostName by lazy {
        (if (Build.VERSION.SDK_INT >= 25) Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) else null) ?: Build.MODEL ?: "Android"
    }

    suspend fun start() = withContext(Dispatchers.IO) {
        synchronized(this@PartyHost) {
            if (open != null) return@withContext
            val ip = address() ?: throw NoNetwork()
            val token = SecureRandom().let { r -> String(CharArray(10) { ALPHABET[r.nextInt(ALPHABET.length)] }) }
            val server = PartyServer(::answer)
            val party = Open(token, "http://$ip:${server.port}/p/$token", PartyRoom())
            party.server = server
            party.sweeper = scope.launch { while (true) { delay(5_000); if (party.room.sweep()) publish() } }
            open = party
        }
        // En aleatorio, mover canciones no cambiaría lo que suena.
        player.setShuffle(false)
        publish()
    }

    fun stop() {
        synchronized(this) { open?.run { server?.close(); sweeper?.cancel() }; open = null }
        publish()
    }

    private fun publish() { _state.value = open?.let { PartyState(it.url, it.room.names(), it.room.askedBy()) } ?: PartyState() }

    private fun answer(r: Request): Response {
        val party = open ?: return Response.GONE
        val parts = r.path.trim('/').split('/', limit = 4)
        if (parts.getOrNull(0) != "p" || parts.getOrNull(1) != party.token) return Response.GONE
        val what = parts.getOrNull(2)
        if (r.post) {
            val o = runCatching { JSONObject(r.body) }.getOrNull() ?: return Response(400)
            return runBlocking { change(party, what, o) }
        }
        return when (what) {
            null -> Response(200, "text/html; charset=utf-8", page, mapOf("Content-Security-Policy" to RULES, "Referrer-Policy" to "no-referrer"))
            "state" -> { if (party.room.greet(r.query["guest"].orEmpty(), r.query["name"].orEmpty())) publish(); Response.json(now(party, r.query["rev"]).toString()) }
            "search" -> search(party, r.query["q"].orEmpty().trim().take(100))
            "cover" -> cover(parts.getOrNull(3).orEmpty())
            else -> Response.GONE
        }
    }

    private suspend fun change(party: Open, what: String?, o: JSONObject): Response {
        val id = o.optString("id")
        val refusal = when (what) {
            "add" -> {
                val track = party.room.found(id) ?: return Response.text(409, Refusal.MISSING.id)
                val theirs = party.room.askedBy()
                player.edit { PartyQueue.add(it, track, theirs.keys).also { no -> if (no == null) party.room.asked(track.id, o.optString("name")) } }
            }
            "move" -> player.edit { PartyQueue.move(it, id, if (o.isNull("before")) null else o.optString("before")) }
            "remove" -> player.edit { PartyQueue.remove(it, id) }
            else -> return Response.GONE
        }
        publish()
        return refusal?.let { Response.text(409, it.id) } ?: Response(204)
    }

    private fun song(t: Track, id: String, by: String? = null) = JSONObject().put("id", id).put("title", t.title).put("artist", t.artist).put("by", by ?: JSONObject.NULL)
        .put("cover", when { t.coverUrl == null -> JSONObject.NULL; t.coverUrl.startsWith("https://") -> t.coverUrl; else -> "/cover/" + Uri.encode(t.id) })

    private fun now(party: Open, known: String?): JSONObject {
        val ui = player.ui.value
        val by = party.room.askedBy()
        val next = ui.next.take(SHOWN).mapNotNull(ui.queue::getOrNull)
        val ids = PartyQueue.ids(next.map { it.id })
        val rev = (ids to by).hashCode()
        return JSONObject().put("host", hostName).put("current", ui.current?.let { song(it, it.id, by[it.id]) } ?: JSONObject.NULL)
            .put("playing", ui.isPlaying).put("position", player.position.value).put("duration", ui.durationMs).put("rev", rev)
            .put("queue", if (known == rev.toString()) JSONObject.NULL else JSONArray(next.mapIndexed { i, t -> song(t, ids[i], by[t.id]) }))
    }

    /** Todas las fuentes a la vez; YouTube Music primero. Falla solo si ninguna contesta. */
    private fun search(party: Open, query: String): Response {
        if (query.isEmpty()) return Response.json("[]")
        val found = runBlocking {
            coroutineScope {
                catalog.enabled.sortedBy { it.id != SourceId.YOUTUBE }
                    .map { s -> async(Dispatchers.IO) { runCatching { withTimeout(10_000) { s.search(query) } }.getOrNull()?.take(15) } }.awaitAll()
            }
        }
        if (found.all { it == null }) return Response(502)
        val tracks = found.filterNotNull().flatten().distinctBy { it.id }
        party.room.remember(tracks)
        return Response.json(JSONArray(tracks.map { song(it, it.id) }).toString())
    }

    /** Solo portadas de lo que hay en la cola. */
    private fun cover(trackId: String): Response {
        val url = player.ui.value.queue.firstOrNull { it.id == trackId }?.coverUrl?.takeIf { it.startsWith("content://") || it.startsWith("file://") } ?: return Response.GONE
        val bytes = runCatching { context.contentResolver.openInputStream(Uri.parse(url))?.use { it.readBytes() } }.getOrNull() ?: return Response.GONE
        return Response(200, "image/jpeg", bytes)
    }

    companion object {
        private const val SHOWN = 100
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val RULES = "default-src 'none'; img-src 'self' https: data:; connect-src 'self'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"

        /** Dirección en la red Wi-Fi o en la zona con cobertura del propio teléfono; nunca la de datos móviles. */
        fun address(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isPointToPoint && !it.name.startsWith("rmnet") && !it.name.startsWith("tun") }
                .sortedBy { n -> listOf("wlan", "swlan", "ap", "eth").indexOfFirst(n.name::startsWith).let { if (it < 0) 9 else it } }
                .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
    }
}
