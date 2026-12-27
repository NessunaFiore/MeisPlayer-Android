package com.nessunafiore.meisplayer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.MeisTheme
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.feature.shell.MeisRoot
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph by lazy { AppGraph.get(this) }

    override fun attachBaseContext(newBase: Context) {
        val lang = SettingsStore(newBase).value.language ?: Language.ES
        super.attachBaseContext(Language.wrap(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val settings by graph.settings.state.collectAsState()
            MeisTheme(settings.palette) { MeisRoot(graph, onLanguageChanged = { recreate() }) }
        }
    }

    /** Al volver a la app se reintenta enseguida la conexión con la PC. */
    override fun onResume() {
        super.onResume()
        graph.link.wakeUp()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Regreso de Spotify: meisplayer://spotify-callback?code=... */
    private fun handle(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "meisplayer") lifecycleScope.launch {
            val text = if (graph.spotifyAuth.handleCallback(data)) R.string.spotify_connected else R.string.spotify_connectFailed
            android.widget.Toast.makeText(this@MainActivity, text, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}
