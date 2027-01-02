package com.nessunafiore.meisplayer

import android.content.Context
import android.util.Log
import com.nessunafiore.meisplayer.account.AccountRepository
import com.nessunafiore.meisplayer.artists.ArtistPhotos
import com.nessunafiore.meisplayer.data.db.ArtistPhotoDao
import com.nessunafiore.meisplayer.core.security.SecretVault
import com.nessunafiore.meisplayer.data.db.DownloadDao
import com.nessunafiore.meisplayer.data.db.HistoryDao
import com.nessunafiore.meisplayer.data.db.LibraryDao
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.data.db.PlaylistDao
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.search.SearchHistoryStore
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.download.DownloadManager
import com.nessunafiore.meisplayer.download.StreamDownloader
import com.nessunafiore.meisplayer.link.LinkRepository
import com.nessunafiore.meisplayer.link.LinkTrackFinder
import com.nessunafiore.meisplayer.lyrics.LyricsRepository
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.party.PartyHost
import com.nessunafiore.meisplayer.player.AudioCache
import com.nessunafiore.meisplayer.player.EqualizerEngine
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.StreamDataSources
import com.nessunafiore.meisplayer.spotify.SpotifyApi
import com.nessunafiore.meisplayer.spotify.SpotifyAuth
import com.nessunafiore.meisplayer.spotify.SpotifyImporter
import com.nessunafiore.meisplayer.spotify.SpotifyPublic
import com.nessunafiore.meisplayer.streaming.InnerTubeClient
import com.nessunafiore.meisplayer.streaming.PythonBridge
import com.nessunafiore.meisplayer.streaming.Radio
import com.nessunafiore.meisplayer.streaming.StreamResolver
import com.nessunafiore.meisplayer.streaming.JsEngine
import com.nessunafiore.meisplayer.streaming.WebStreamClient
import com.nessunafiore.meisplayer.streaming.WatchPageClient
import com.nessunafiore.meisplayer.streaming.YtMusic
import com.nessunafiore.meisplayer.streaming.audius.AudiusClient
import com.nessunafiore.meisplayer.streaming.method.AudiusMethod
import com.nessunafiore.meisplayer.streaming.method.DirectMethod
import com.nessunafiore.meisplayer.streaming.method.PageMethod
import com.nessunafiore.meisplayer.streaming.method.WebMethod
import com.nessunafiore.meisplayer.streaming.method.YtDlpMethod
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import com.nessunafiore.meisplayer.taste.ExploreRepository
import com.nessunafiore.meisplayer.taste.TasteRepository
import com.nessunafiore.meisplayer.taste.YouTubeHistory
import com.nessunafiore.meisplayer.update.Updater
import com.nessunafiore.meisplayer.wrapped.WrappedDao
import com.nessunafiore.meisplayer.wrapped.WrappedNotice
import com.nessunafiore.meisplayer.wrapped.WrappedRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Raíz de dependencias (el equivalente a los "stores" y servicios del escritorio). Una sola instancia por proceso,
 * compartida por la interfaz y por PlaybackService. Todo lo pesado es perezoso.
 */
class AppGraph private constructor(private val app: Context) {
    /** Un fallo en segundo plano, como quedarse sin espacio, se anota en vez de cerrar la app. */
    private val failures = CoroutineExceptionHandler { _, error -> Log.w("MeisPlayer", "fallo en segundo plano", error) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + failures)

    val settings = SettingsStore(app)
    val searchHistory by lazy { SearchHistoryStore(app) }
    val vault = SecretVault(app)
    private val db = MeisDb(app)
    val http by lazy { InnerTubeClient.defaultHttp().newBuilder().addInterceptor(com.nessunafiore.meisplayer.skin.OfflineGate { settings.value.offline }).build() }

    val innerTube by lazy { InnerTubeClient(vault, http) }
    val python by lazy { PythonBridge(app, vault) }
    val jsEngine by lazy { JsEngine(app, http) }
    val audius by lazy { AudiusClient(http) }
    val yt by lazy { YtMusic(innerTube) { (settings.state.value.language ?: com.nessunafiore.meisplayer.core.i18n.Language.ES).code } }
    /** Fuentes de música en el orden en que se muestran. */
    val catalog by lazy { MusicCatalog(listOf(yt, audius)) }

    private val watchPage by lazy {
        WatchPageClient(http, { vault.get(SecretVault.VISITOR) }) { if (it == null) vault.remove(SecretVault.VISITOR) else vault.put(SecretVault.VISITOR, it) }
    }
    /** Formas de conseguir el audio, de la más rápida a la más pesada. */
    val resolver by lazy {
        StreamResolver(listOf(
            AudiusMethod(audius), PageMethod(watchPage), DirectMethod(innerTube),
            WebMethod(WebStreamClient(innerTube, jsEngine), innerTube), YtDlpMethod(python, http),
        ))
    }
    val artistPhotos by lazy { ArtistPhotos(scope, ArtistPhotoDao(db), yt) }
    /** Al cambiar de cuenta o de canal se olvidan las URL resueltas y se recarga Explorar. */
    val account: AccountRepository by lazy { AccountRepository(scope, vault, innerTube) { resolver.clear(); explore.refresh(force = true) } }
    val historyDao by lazy { HistoryDao(db) }
    val taste by lazy { TasteRepository(scope, historyDao, settings) }
    val wrapped by lazy {
        val dao = WrappedDao(db)
        WrappedRepository(app, scope, dao, library, WrappedNotice(app), com.nessunafiore.meisplayer.wrapped.WrappedCovers(dao::update, LinkTrackFinder(library, yt)::resolveEach))
    }
    val youtubeHistory by lazy { YouTubeHistory(scope, innerTube, settings) }

    /** Canciones cacheadas al 100 % en SimpleCache para la lista dinámica «Sin conexión». */
    fun offlineCachedTracks(): List<com.nessunafiore.meisplayer.model.Track> =
        historyDao.tracksByVideoIds(audioCache.cachedVideoIds())
    val explore: ExploreRepository by lazy { ExploreRepository(scope, yt, settings) { account.state.value.let { if (it.connected) it.profile?.id.orEmpty() else null } } }

    val pins by lazy { com.nessunafiore.meisplayer.data.pins.PinStore(app) }
    val recommendations by lazy { com.nessunafiore.meisplayer.taste.RecommendationRepository(scope, taste, library, radio, yt, settings) }

    val audioCache by lazy { AudioCache(app) }
    val storage by lazy { com.nessunafiore.meisplayer.data.storage.StorageMeter(app, audioCache) }
    private val savedFiles by lazy { com.nessunafiore.meisplayer.download.SavedFiles(app, DownloadDao(db)::fileOf) }
    val dataSources by lazy { StreamDataSources(app, resolver, audioCache, savedFiles) { settings.value.offline } }
    val equalizer = EqualizerEngine(settings)
    val connection = com.nessunafiore.meisplayer.player.ConnectionWatch()
    val suggestions = com.nessunafiore.meisplayer.player.Suggestions()
    val player by lazy { PlayerConnection(app, scope, suggestions) }

    val library by lazy { LibraryRepository(app, scope, LibraryDao(db), PlaylistDao(db)) }
    val downloader by lazy { StreamDownloader(resolver, http) }
    val lyrics by lazy { LyricsRepository(app, http, settings) }
    val downloads by lazy { DownloadManager(app, scope, DownloadDao(db), savedFiles, python, downloader, http, lyrics, settings, library, yt) }

    val radio by lazy { Radio(catalog, library) }

    /** Vínculo con MeisPlayer de PC por la red Wi-Fi. */
    val link: LinkRepository by lazy {
        LinkRepository(
            app, scope, vault, player, LinkTrackFinder(library, yt),
            party = { party.state.value.url },
            lists = com.nessunafiore.meisplayer.link.ListSync(library, LinkTrackFinder(library, yt), DownloadDao(db)::videoOf),
            closed = { settings.value.offline },
            onWrappedSync = { year, quarter, entries ->
                val rows = entries.map { item ->
                    val lt = item.track
                    val vid = lt.videoId ?: lt.audiusId?.let { "${com.nessunafiore.meisplayer.model.Track.AUDIUS_PREFIX}$it" }
                    val id = vid?.let { "pc:$it" } ?: "pc:${lt.title.lowercase()}|${lt.artist.lowercase()}"
                    val track = com.nessunafiore.meisplayer.model.Track(
                        id = id,
                        title = lt.title,
                        artist = lt.artist,
                        album = lt.album.orEmpty(),
                        durationMs = lt.durationMs,
                        coverUrl = lt.coverUrl,
                        videoId = vid,
                    )
                    WrappedDao.Row(track, lt.artist, item.plays, item.durationMs)
                }
                wrapped.syncFromPc(year, quarter, rows)
            },
            onMailbox = { sync.adopt(it) },
            onLost = { sync.parted() },
        )
    }
    val lostTracks by lazy { com.nessunafiore.meisplayer.link.LostTracks(library, LinkTrackFinder(library, yt)::resolveEach) }
    /** Dónde está la música: aquí o en la PC vinculada. */
    val outlet by lazy { com.nessunafiore.meisplayer.link.Outlet(scope, player, link) { party.state.value.url != null || online.state.value.code != null } }
    /** Sync between devices over any network. */
    val sync: com.nessunafiore.meisplayer.sync.SyncEngine by lazy {
        val host = com.nessunafiore.meisplayer.sync.AndroidSyncHost(app, vault, player, library, settings) { link.forget() }
        val data = com.nessunafiore.meisplayer.sync.AndroidSyncData(library, historyDao, settings, DownloadDao(db)::videoOf, db)
        com.nessunafiore.meisplayer.sync.SyncEngine(scope, host, data, com.nessunafiore.meisplayer.sync.SyncClient(http, BuildConfig.SERVER), android.os.Build.MODEL)
            .also { host.start(scope, it) }
    }
    /** Party en casa: los invitados entran desde su navegador. */
    val party by lazy { PartyHost(app, scope, player, catalog) }
    /** Party online: entre personas con MeisPlayer, cada una en su casa. */
    val online by lazy { OnlineParty(scope, http, player, LinkTrackFinder(library, yt), radio) }
    val updater by lazy { Updater(app, scope, http) }

    val spotifyAuth by lazy { SpotifyAuth(app, vault, http) }
    val spotifyApi by lazy { SpotifyApi(spotifyAuth, http) }
    val spotifyImporter by lazy {
        SpotifyImporter(spotifyApi, SpotifyPublic(http), yt, library) { s ->
            downloads.recordMissing(s.title, s.artist, durationMs = s.durationMs)
        }
    }

    /** Solo tiene algo que contar si la app ya estaba instalada y se acaba de actualizar. */
    val news by lazy {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        com.nessunafiore.meisplayer.news.News(settings, updated = info.lastUpdateTime > info.firstInstallTime)
    }
    val localMusic by lazy { com.nessunafiore.meisplayer.skin.LocalMusic({ library.songs.value }, { savedFiles.get(it)?.toString() }, savedFiles::exists) }
    /** Los temas personalizados apagan la party, la vinculación y las descargas; con la vista normal vuelven. */
    val skins by lazy {
        com.nessunafiore.meisplayer.skin.SkinSwitch(
            settings,
            disconnect = { link.pause(); party.stop(); online.leave(); downloads.pause() },
            reconnect = {
                link.resume(); downloads.resumeIfNeeded(); lostTracks.watch(scope); updater.checkDaily()
                if (account.state.value.connected) account.loadProfiles()
            },
        )
    }

    companion object {
        @Volatile private var instance: AppGraph? = null
        fun get(context: Context): AppGraph =
            instance ?: synchronized(this) { instance ?: AppGraph(context.applicationContext).also { instance = it } }
    }
}
