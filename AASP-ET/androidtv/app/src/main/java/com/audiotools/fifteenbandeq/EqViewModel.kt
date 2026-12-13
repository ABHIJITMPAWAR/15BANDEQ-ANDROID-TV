package com.audiotools.fifteenbandeq

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.audiotools.fifteenbandeq.audio.Biquad
import com.audiotools.fifteenbandeq.audio.EqAudioProcessor
import com.audiotools.fifteenbandeq.audio.EqSettings
import com.audiotools.fifteenbandeq.data.EqPreset
import com.audiotools.fifteenbandeq.data.EqPresets
import com.audiotools.fifteenbandeq.data.EqRepository
import com.audiotools.fifteenbandeq.data.PersistedEq
import com.audiotools.fifteenbandeq.player.EqRenderersFactory
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class EqUiState(
    val gains: List<Float> = List(Biquad.BAND_COUNT) { 0f },
    val bypassed: List<Boolean> = List(Biquad.BAND_COUNT) { false },
    val globalBypass: Boolean = false,
    val presetId: String? = "flat",
    val isPlaying: Boolean = false,
    val hasMedia: Boolean = false,
    val mediaTitle: String = "No track loaded",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val settings: EqSettings
        get() = EqSettings(gains = gains, bypassed = bypassed, globalBypass = globalBypass)
}

@androidx.annotation.OptIn(UnstableApi::class)
class EqViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val repository = EqRepository(application)
    private val _state = MutableStateFlow(EqUiState())
    val state: StateFlow<EqUiState> = _state.asStateFlow()

    val eqProcessor = EqAudioProcessor()
    private val player: ExoPlayer

    init {
        val audioAttributes = androidx.media3.common.AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val exoPlayer = ExoPlayer.Builder(
            application,
            EqRenderersFactory(application, eqProcessor)
        )
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exoPlayer

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = exoPlayer.durationOrZero()) }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val title = mediaItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
                    ?: mediaItem?.mediaId?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                    ?: "No track loaded"
                _state.update {
                    it.copy(
                        hasMedia = mediaItem != null,
                        mediaTitle = title,
                        positionMs = 0L
                    )
                }
            }
        })

        eqProcessor.updateSettings(EqSettings())
        observePersistence()
        startPositionTicker()
    }

    fun openMedia(uri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val title = uri.lastPathSegment?.let { runCatching { Uri.decode(it) }.getOrDefault(it) }
            ?: "Track"

        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()

        _state.update { it.copy(hasMedia = true, mediaTitle = title) }
    }

    fun togglePlayPause() {
        if (player.mediaItemCount == 0) return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        if (player.mediaItemCount == 0) return
        player.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun nudgeSeek(deltaMs: Long) {
        if (player.mediaItemCount == 0) return
        val duration = player.durationOrZero()
        if (duration <= 0L) return
        val target = (player.currentPosition + deltaMs).coerceIn(0L, duration)
        player.seekTo(target)
    }

    fun setBandGain(band: Int, gain: Float) {
        if (band !in 0 until Biquad.BAND_COUNT) return
        val quantized = ((gain * 2f).roundToInt() / 2f).coerceIn(-12f, 12f)

        updateSettingsState { current ->
            val gains = current.gains.toMutableList()
            gains[band] = quantized
            val bypassed = current.bypassed.toMutableList()
            if (bypassed[band]) bypassed[band] = false
            current.copy(
                gains = gains.toList(),
                bypassed = bypassed.toList(),
                presetId = computePresetId(gains, bypassed)
            )
        }
    }

    fun nudgeBand(band: Int, delta: Float) {
        if (band !in 0 until Biquad.BAND_COUNT) return
        setBandGain(band, _state.value.gains[band] + delta)
    }

    fun resetBand(band: Int) {
        setBandGain(band, 0f)
    }

    fun toggleBandBypass(band: Int) {
        if (band !in 0 until Biquad.BAND_COUNT) return
        updateSettingsState { current ->
            val bypassed = current.bypassed.toMutableList()
            bypassed[band] = !bypassed[band]
            current.copy(
                bypassed = bypassed.toList(),
                presetId = computePresetId(current.gains, bypassed)
            )
        }
    }

    fun toggleGlobalBypass() {
        updateSettingsState { current ->
            current.copy(globalBypass = !current.globalBypass)
        }
    }

    fun applyPreset(preset: EqPreset) {
        updateSettingsState { current ->
            current.copy(
                gains = preset.gains,
                bypassed = List(Biquad.BAND_COUNT) { false },
                presetId = preset.id
            )
        }
    }

    fun resetAll() {
        updateSettingsState { current ->
            current.copy(
                gains = List(Biquad.BAND_COUNT) { 0f },
                bypassed = List(Biquad.BAND_COUNT) { false },
                globalBypass = false,
                presetId = "flat"
            )
        }
    }

    private fun updateSettingsState(transform: (EqUiState) -> EqUiState) {
        val updated = transform(_state.value)
        _state.value = updated
        eqProcessor.updateSettings(updated.settings)
    }

    private fun computePresetId(
        gains: List<Float>,
        bypassed: List<Boolean>
    ): String? {
        if (bypassed.any { it }) return null
        return EqPresets.all.firstOrNull { preset -> preset.gains == gains }?.id
    }

    @OptIn(FlowPreview::class)
    private fun observePersistence() {
        viewModelScope.launch {
            val saved = runCatching { repository.load() }.getOrNull()
            if (saved != null) {
                _state.update {
                    it.copy(
                        gains = saved.settings.gains,
                        bypassed = saved.settings.bypassed,
                        globalBypass = saved.settings.globalBypass,
                        presetId = saved.presetId
                    )
                }
                eqProcessor.updateSettings(saved.settings)
            }

            _state
                .map { PersistedEq(it.settings, it.presetId) }
                .distinctUntilChanged()
                .debounce(300L)
                .collect { repository.save(it) }
        }
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (isActive) {
                if (player.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = player.durationOrZero()
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private fun ExoPlayer.durationOrZero(): Long {
        val value = duration
        return if (value > 0L && value != C.TIME_UNSET) value else 0L
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
