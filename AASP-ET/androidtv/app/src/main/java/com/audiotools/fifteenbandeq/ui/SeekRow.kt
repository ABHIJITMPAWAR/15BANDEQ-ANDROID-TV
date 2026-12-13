package com.audiotools.fifteenbandeq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SeekRow(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    hasMedia: Boolean,
    focusRequester: FocusRequester,
    onSeek: (Long) -> Unit,
    onNudge: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onFocusBands: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatTime(positionMs),
            fontSize = 10.sp,
            color = EqTextMuted,
            modifier = Modifier.width(48.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (focused) EqAccent.copy(alpha = 0.08f) else Color.Transparent)
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) EqAccent.copy(alpha = 0.6f) else Color.Transparent,
                    shape = RoundedCornerShape(6.dp)
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.DirectionLeft -> {
                                onNudge(-5000L)
                                true
                            }

                            Key.DirectionRight -> {
                                onNudge(5000L)
                                true
                            }

                            Key.DirectionUp -> {
                                onFocusBands()
                                true
                            }

                            else -> false
                        }
                    } else if (event.type == KeyEventType.KeyUp) {
                        when (event.key) {
                            Key.DirectionCenter, Key.Enter -> {
                                onTogglePlay()
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusRequester(focusRequester)
                .focusable()
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L) {
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onSeek((durationMs * fraction).toLong())
                        }
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                val left = 0f
                val right = size.width
                val centerY = size.height / 2f
                val fraction = if (durationMs > 0L) {
                    (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val progressX = left + (right - left) * fraction

                drawLine(
                    color = EqStroke,
                    start = Offset(left, centerY),
                    end = Offset(right, centerY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (hasMedia && progressX > left) {
                    drawLine(
                        color = EqAccent,
                        start = Offset(left, centerY),
                        end = Offset(progressX, centerY),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = if (hasMedia) EqAccent else EqTextDim,
                    radius = if (focused) 6.dp.toPx() else 4.dp.toPx(),
                    center = Offset(progressX, centerY)
                )
            }
        }

        Text(
            text = formatTime(durationMs),
            fontSize = 10.sp,
            color = EqTextMuted,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp)
        )
    }
}
