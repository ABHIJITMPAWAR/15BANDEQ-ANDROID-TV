package com.audiotools.fifteenbandeq.player

import android.content.Context
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.audiotools.fifteenbandeq.audio.EqAudioProcessor

/**
 * Wires the EQ into ExoPlayer's audio sink.
 *
 * Media3 skips custom AudioProcessors when float output is enabled, so we deliberately
 * keep 16-bit output and let the processor do the filtering.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class EqRenderersFactory(
    context: Context,
    private val eqProcessor: EqAudioProcessor
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf<AudioProcessor>(eqProcessor))
            .build()
    }
}
