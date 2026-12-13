package com.audiotools.fifteenbandeq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audiotools.fifteenbandeq.EqUiState
import com.audiotools.fifteenbandeq.audio.Biquad
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun BandStrip(
    state: EqUiState,
    requesters: List<FocusRequester>,
    onAdjust: (Int, Float) -> Unit,
    onSetGain: (Int, Float) -> Unit,
    onToggle: (Int) -> Unit,
    onResetBand: (Int) -> Unit,
    onBandFocused: (Int) -> Unit,
    onLeaveLeft: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (band in 0 until Biquad.BAND_COUNT) {
            BandColumn(
                index = band,
                gain = state.gains[band],
                bypassed = state.bypassed[band],
                focusRequester = requesters[band],
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onAdjust = { delta -> onAdjust(band, delta) },
                onSet = { target -> onSetGain(band, target) },
                onToggle = { onToggle(band) },
                onReset = { onResetBand(band) },
                onFocus = { onBandFocused(band) },
                onLeft = {
                    if (band > 0) {
                        runCatching { requesters[band - 1].requestFocus() }
                    } else {
                        onLeaveLeft()
                    }
                },
                onRight = {
                    if (band < Biquad.BAND_COUNT - 1) {
                        runCatching { requesters[band + 1].requestFocus() }
                    }
                }
            )
        }
    }
}

@Composable
private fun BandColumn(
    index: Int,
    gain: Float,
    bypassed: Boolean,
    focusRequester: FocusRequester,
    onAdjust: (Float) -> Unit,
    onSet: (Float) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onFocus: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var holdJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    val activeColor = if (bypassed) EqTextDim else EqAccent

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) EqAccent.copy(alpha = 0.10f) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> EqAccent
                    bypassed -> EqStroke.copy(alpha = 0.45f)
                    else -> EqStroke.copy(alpha = 0.7f)
                },
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .onPreviewKeyEvent { event ->
                when {
                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp -> {
                        val step = if (event.nativeKeyEvent.repeatCount > 8) 1.0f else 0.5f
                        onAdjust(step)
                        true
                    }

                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown -> {
                        val step = if (event.nativeKeyEvent.repeatCount > 8) 1.0f else 0.5f
                        onAdjust(-step)
                        true
                    }

                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft -> {
                        onLeft()
                        true
                    }

                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight -> {
                        onRight()
                        true
                    }

                    event.key == Key.DirectionCenter || event.key == Key.Enter -> {
                        if (event.type == KeyEventType.KeyDown) {
                            if (event.nativeKeyEvent.repeatCount == 0) {
                                holdJob?.cancel()
                                holdJob = scope.launch {
                                    delay(650L)
                                    onReset()
                                }
                            }
                        } else if (event.type == KeyEventType.KeyUp) {
                            val job = holdJob
                            holdJob = null
                            if (job != null && job.isActive) {
                                job.cancel()
                                onToggle()
                            }
                        }
                        true
                    }

                    else -> false
                }
            }
            .focusRequester(focusRequester)
            .focusable()
            .padding(horizontal = 2.dp, vertical = 5.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatGain(gain),
                fontSize = 10.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    focused -> EqText
                    bypassed -> EqTextDim
                    else -> activeColor
                },
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            BandSlider(
                gain = gain,
                bypassed = bypassed,
                focused = focused,
                onSetGain = onSet,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = frequencyLabel(index),
                fontSize = 9.sp,
                color = if (bypassed) EqTextDim else EqTextMuted,
                maxLines = 1
            )
            Text(
                text = if (bypassed) "OFF" else "ON",
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (bypassed) EqTextDim else EqAccent.copy(alpha = 0.75f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BandSlider(
    gain: Float,
    bypassed: Boolean,
    focused: Boolean,
    onSetGain: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnSetGain by rememberUpdatedState(onSetGain)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                val top = 6.dp.toPx()
                val bottom = size.height - 6.dp.toPx()
                if (bottom > top) {
                    val fraction = ((bottom - offset.y) / (bottom - top)).coerceIn(0f, 1f)
                    currentOnSetGain(fraction * 24f - 12f)
                }
            }
        }
    ) {
        if (size.height <= 0f) return@Canvas

        val centerX = size.width / 2f
        val trackWidth = 6.dp.toPx()
        val top = 6.dp.toPx()
        val bottom = size.height - 6.dp.toPx()
        if (bottom <= top) return@Canvas

        val usable = bottom - top
        val fraction = ((gain + 12f) / 24f).coerceIn(0f, 1f)
        val thumbY = bottom - fraction * usable
        val zeroY = bottom - 0.5f * usable

        drawRoundRect(
            color = EqPanelDeep,
            topLeft = Offset(centerX - trackWidth / 2f, top),
            size = Size(trackWidth, usable),
            cornerRadius = CornerRadius(trackWidth / 2f)
        )

        val fillColor = if (bypassed) {
            EqTextDim.copy(alpha = 0.35f)
        } else {
            EqAccent.copy(alpha = 0.9f)
        }
        val fillTop = min(zeroY, thumbY)
        val fillBottom = max(zeroY, thumbY)
        if (fillBottom - fillTop > 0.5f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                size = Size(trackWidth, fillBottom - fillTop),
                cornerRadius = CornerRadius(trackWidth / 2f)
            )
        }

        drawLine(
            color = EqStroke,
            start = Offset(centerX - 9.dp.toPx(), zeroY),
            end = Offset(centerX + 9.dp.toPx(), zeroY),
            strokeWidth = 1.dp.toPx()
        )

        for (step in intArrayOf(-12, -6, 6, 12)) {
            val y = bottom - ((step + 12f) / 24f) * usable
            drawLine(
                color = EqStroke.copy(alpha = 0.6f),
                start = Offset(centerX - 4.dp.toPx(), y),
                end = Offset(centerX + 4.dp.toPx(), y),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (focused) {
            drawCircle(
                color = EqAccent.copy(alpha = 0.22f),
                radius = 11.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
        }
        drawCircle(
            color = if (bypassed) EqTextDim else EqAccent,
            radius = if (focused) 7.dp.toPx() else 5.dp.toPx(),
            center = Offset(centerX, thumbY)
        )
    }
}
