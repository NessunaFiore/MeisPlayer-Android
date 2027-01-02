package com.nessunafiore.meisplayer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.MeisTheme
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.data.settings.Skin
import com.nessunafiore.meisplayer.feature.shell.MeisRoot
import com.nessunafiore.meisplayer.update.UpdateNotice
import com.nessunafiore.meisplayer.wrapped.WrappedNotice
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph by lazy { AppGraph.get(this) }
    /** Cuántas veces se tocó el aviso de versión nueva. */
    private var updateAsked by mutableIntStateOf(0)
    /** Cuántas veces se tocó la notificación del Wrapped anual. */
    private var wrappedAsked by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        val lang = SettingsStore(newBase).value.language ?: Language.ES
        super.attachBaseContext(Language.wrap(newBase, lang))
    }

    private var shown: Language? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        shown = graph.settings.value.language
        handle(intent)
        if (savedInstanceState == null && !graph.settings.value.offline) graph.sync.launched()
        setContent {
            val settings by graph.settings.state.collectAsState()
            MeisTheme(settings.palette) { MeisRoot(graph, updateAsked, wrappedAsked, onLanguageChanged = { recreate() }) }
        }
    }

    /** Al volver a la app se reintenta enseguida la conexión con la PC y, una vez al día, se busca una versión nueva. */
    override fun onResume() {
        super.onResume()
        // El idioma pudo cambiar en otro equipo.
        if (graph.settings.value.language.let { it != null && it != shown }) { shown = graph.settings.value.language; return recreate() }
        graph.wrapped.refresh()
        if (graph.settings.value.offline) return
        graph.link.wakeUp()
        graph.sync.opened()
        graph.lostTracks.watch(graph.scope)
        graph.updater.checkDaily()
    }

    override fun onStop() {
        super.onStop()
        graph.sync.closing()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Aviso de versión nueva, Wrapped anual, o regreso de Spotify: meisplayer://spotify-callback?code=... */
    private fun handle(intent: Intent?) {
        if (intent?.action == UpdateNotice.ACTION_OPEN) {
            // Al recrear la pantalla llega el mismo intent: solo cuenta una vez.
            intent.action = Intent.ACTION_MAIN
            graph.skins.wear(Skin.NONE)
            updateAsked++
        }
        if (intent?.action == WrappedNotice.ACTION_OPEN) {
            intent.action = Intent.ACTION_MAIN
            graph.skins.wear(Skin.NONE)
            wrappedAsked++
        }
        val data = intent?.data ?: return
        if (data.scheme == "meisplayer") lifecycleScope.launch {
            val text = if (graph.spotifyAuth.handleCallback(data)) R.string.spotify_connected else R.string.spotify_connectFailed
            android.widget.Toast.makeText(this@MainActivity, text, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}
