package com.notch.nplayer.playback

import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Servicio de reproducción en primer plano (Media3).
 * Notificación de reproducción estándar + cola + controles de sistema.
 *
 * El ecualizador de 10 bandas ([PeakingEqProcessor]) se inyecta en el
 * AudioSink vía [EqRenderersFactory]; BassBoost/Virtualizer se anclan al
 * audioSessionId que reporta [AnalyticsListener.onAudioSessionId].
 */
@AndroidEntryPoint
class PlaybackService : MediaLibraryService() {

    @Inject lateinit var eqManager: EqualizerManager
    @Inject lateinit var eqProcessor: PeakingEqProcessor
    @Inject lateinit var karaokeProcessor: KaraokeProcessor

    private var mediaLibrarySession: MediaLibraryService.MediaLibrarySession? = null
    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setRenderersFactory(EqRenderersFactory(this, eqProcessor, karaokeProcessor))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player = it }

        // Anclar BassBoost/Virtualizer al audioSession del reproductor
        exoPlayer.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int,
            ) {
                eqManager.attach(audioSessionId)
            }
        })

        mediaLibrarySession = MediaLibraryService.MediaLibrarySession.Builder(
            this,
            exoPlayer,
            object : MediaLibraryService.MediaLibrarySession.Callback {},
        ).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? =
        mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val exo = player
        if (exo == null || !exo.playWhenReady || exo.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaLibrarySession?.run {
            player.release()
            release()
        }
        mediaLibrarySession = null
        player = null
        eqManager.release()
        super.onDestroy()
    }
}
