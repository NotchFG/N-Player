package com.notch.nplayer.playback

import android.content.Context
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * [RenderersFactory] que inserta el [PeakingEqProcessor] de 10 bandas en la
 * cadena de audio de `DefaultAudioSink`.
 *
 * `setAudioProcessors()` envuelve nuestros procesadores en un
 * `DefaultAudioProcessorChain`, que los coloca **antes** de
 * SilenceSkippingAudioProcessor y SonicAudioProcessor — así el ecualizador
 * actúa primero y la velocidad de reproducción sigue funcionando.
 *
 * Nota: en Media3 1.2.1 `ExoPlayer.Builder` no expone `setAudioSink`, por lo
 * que la única vía de inyección es sobreescribir `buildAudioSink` de
 * [DefaultRenderersFactory].
 */
class EqRenderersFactory(
    context: Context,
    private val eqProcessor: PeakingEqProcessor,
    private val karaokeProcessor: KaraokeProcessor,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setAudioProcessors(arrayOf<AudioProcessor>(eqProcessor, karaokeProcessor))
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .build()
}
