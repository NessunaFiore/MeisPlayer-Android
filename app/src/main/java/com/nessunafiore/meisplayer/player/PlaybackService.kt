package com.nessunafiore.meisplayer.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.MainActivity
import com.nessunafiore.meisplayer.taste.ListenRecorder

/**
 * Servicio de reproducción: ExoPlayer + MediaSession. Media3 genera la notificación multimedia
 * (controles, portada, pantalla de bloqueo, Bluetooth y teclas), que es el "mini reproductor" fuera de la app.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var persistence: QueuePersistence
    private var recorder: ListenRecorder? = null
    private var afterStart: AfterStart? = null

    override fun onCreate() {
        super.onCreate()
        val graph = AppGraph.get(this)
        persistence = QueuePersistence(this)
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(graph.dataSources.factory()).setLoadErrorHandlingPolicy(graph.connection.policy()))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.setShuffleOrder(QueueShuffleOrder { player.currentMediaItemIndex })

        graph.equalizer.attach(player.audioSessionId)
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) = graph.equalizer.attach(audioSessionId)
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = persistence.save(player)
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (!isPlaying) persistence.save(player) }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = persistence.save(player)
        })

        player.addListener(graph.connection.listener(player) { graph.online.active })
        recorder = ListenRecorder(player, graph.scope) { graph.taste.record(it); graph.youtubeHistory.mark(it) }.also(player::addListener)
        afterStart = AfterStart(player, graph.scope, AutoQueue(player, graph.radio, graph.suggestions) { graph.online.active }).also(player::addListener)

        persistence.restore()?.let { (items, index, pos) ->
            player.setMediaItems(items, index, pos)
            player.prepare()
        }

        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player).setSessionActivity(open).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        recorder?.stop(); afterStart?.stop()
        session?.run {
            persistence.save(player)
            AppGraph.get(this@PlaybackService).equalizer.release()
            player.release(); release()
        }
        session = null
        super.onDestroy()
    }
}
