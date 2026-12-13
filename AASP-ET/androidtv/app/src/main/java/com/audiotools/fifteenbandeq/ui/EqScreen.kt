package com.audiotools.fifteenbandeq.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audiotools.fifteenbandeq.EqUiState
import com.audiotools.fifteenbandeq.EqViewModel
import com.audiotools.fifteenbandeq.audio.Biquad
import com.audiotools.fifteenbandeq.data.EqPreset
import com.audiotools.fifteenbandeq.data.EqPresets
import kotlinx.coroutines.delay

@Composable
fun EqApp(viewModel: EqViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val openFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(viewModel::openMedia)
    }

    val launchPicker: () -> Unit = { openFile.launch(arrayOf("audio/*")) }

    EqTheme {
        EqScreen(
            state = state,
            onOpenFile = launchPicker,
            onPlayPause = {
                if (state.hasMedia) viewModel.togglePlayPause() else launchPicker()
            },
            onReset = viewModel::resetAll,
            onToggleGlobalBypass = viewModel::toggleGlobalBypass,
            onPreset = viewModel::applyPreset,
            onAdjustBand = { band, delta -> viewModel.nudgeBand(band, delta) },
            onSetBandGain = viewModel::setBandGain,
            onToggleBand = viewModel::toggleBandBypass,
            onResetBand = viewModel::resetBand,
            onSeek = viewModel::seekTo,
            onNudgeSeek = viewModel::nudgeSeek
        )
    }
}

@Composable
fun EqScreen(
    state: EqUiState,
    onOpenFile: () -> Unit,
    onPlayPause: () -> Unit,
    onReset: () -> Unit,
    onToggleGlobalBypass: () -> Unit,
    onPreset: (EqPreset) -> Unit,
    onAdjustBand: (Int, Float) -> Unit,
    onSetBandGain: (Int, Float) -> Unit,
    onToggleBand: (Int) -> Unit,
    onResetBand: (Int) -> Unit,
    onSeek: (Long) -> Unit,
    onNudgeSeek: (Long) -> Unit
) {
    val bandRequesters = remember {
        List(Biquad.BAND_COUNT) { FocusRequester() }
    }
    val railRequesters = remember {
        List(4 + EqPresets.all.size) { FocusRequester() }
    }
    val seekRequester = remember { FocusRequester() }
    var lastBand by remember { mutableIntStateOf(7) }

    fun focusBands() {
        runCatching { bandRequesters[lastBand].requestFocus() }
    }

    fun focusRail() {
        runCatching { railRequesters[0].requestFocus() }
    }

    fun focusSeek() {
        runCatching { seekRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        delay(180L)
        runCatching { bandRequesters[7].requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(EqBackgroundTop, EqBackground, EqBackground)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 40.dp, vertical = 18.dp)
        ) {
            Header(state)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LeftRail(
                    state = state,
                    requesters = railRequesters,
                    onOpenFile = onOpenFile,
                    onPlayPause = onPlayPause,
                    onReset = onReset,
                    onToggleGlobalBypass = onToggleGlobalBypass,
                    onPreset = onPreset,
                    onFocusBands = { focusBands() },
                    onFocusSeek = { focusSeek() },
                    modifier = Modifier
                        .width(146.dp)
                        .fillMaxHeight()
                )

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    ResponseGraph(
                        gains = state.gains,
                        bypassed = state.bypassed,
                        globalBypass = state.globalBypass,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    Spacer(Modifier.height(8.dp))
                    BandStrip(
                        state = state,
                        requesters = bandRequesters,
                        onAdjust = onAdjustBand,
                        onSetGain = onSetBandGain,
                        onToggle = onToggleBand,
                        onResetBand = onResetBand,
                        onBandFocused = { band -> lastBand = band },
                        onLeaveLeft = { focusRail() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.7f)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            SeekRow(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                hasMedia = state.hasMedia,
                focusRequester = seekRequester,
                onSeek = onSeek,
                onNudge = onNudgeSeek,
                onTogglePlay = onPlayPause,
                onFocusBands = { focusBands() },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun Header(state: EqUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "15-Band Equalizer",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = EqText
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = "15 peaking bands · Q 1.0 · ←→ band · ↑↓ gain · OK bypass (hold to reset)",
                fontSize = 10.sp,
                color = EqTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = state.mediaTitle,
                fontSize = 11.sp,
                color = if (state.hasMedia) EqText else EqTextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 300.dp)
            )
            Text(
                text = if (state.globalBypass) "EQ bypassed" else "EQ active",
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (state.globalBypass) EqWarn else EqAccent
            )
        }
    }
}
