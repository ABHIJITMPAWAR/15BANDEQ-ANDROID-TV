package com.audiotools.fifteenbandeq.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audiotools.fifteenbandeq.EqUiState
import com.audiotools.fifteenbandeq.data.EqPreset
import com.audiotools.fifteenbandeq.data.EqPresets

@Composable
internal fun TvButton(
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onRight: (() -> Unit)? = null,
    onDown: (() -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val background by animateColorAsState(
        targetValue = when {
            focused -> EqAccent.copy(alpha = 0.20f)
            active -> EqAccent.copy(alpha = 0.10f)
            else -> EqPanel
        },
        label = "tvButtonBackground"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> EqAccent
            active -> EqAccent.copy(alpha = 0.45f)
            else -> EqStroke
        },
        label = "tvButtonBorder"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionRight -> {
                            onRight?.invoke()
                            onRight != null
                        }

                        Key.DirectionDown -> {
                            onDown?.invoke()
                            onDown != null
                        }

                        else -> false
                    }
                } else if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter -> {
                            onClick()
                            true
                        }

                        else -> false
                    }
                } else {
                    false
                }
            }
            .focusRequester(focusRequester)
            .focusable(),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (active) {
                Box(
                    Modifier
                        .width(5.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(EqAccent)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (focused || active) FontWeight.SemiBold else FontWeight.Medium,
                color = when {
                    focused -> EqText
                    active -> EqAccent
                    else -> EqTextMuted
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun LeftRail(
    state: EqUiState,
    requesters: List<FocusRequester>,
    onOpenFile: () -> Unit,
    onPlayPause: () -> Unit,
    onReset: () -> Unit,
    onToggleGlobalBypass: () -> Unit,
    onPreset: (EqPreset) -> Unit,
    onFocusBands: () -> Unit,
    onFocusSeek: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TvButton(
            label = "Open file",
            onClick = onOpenFile,
            focusRequester = requesters[0],
            modifier = Modifier.weight(1f),
            onRight = onFocusBands
        )
        TvButton(
            label = if (state.isPlaying) "Pause" else "Play",
            onClick = onPlayPause,
            focusRequester = requesters[1],
            modifier = Modifier.weight(1f),
            onRight = onFocusBands
        )
        TvButton(
            label = "Reset EQ",
            onClick = onReset,
            focusRequester = requesters[2],
            modifier = Modifier.weight(1f),
            onRight = onFocusBands
        )
        TvButton(
            label = if (state.globalBypass) "EQ: bypassed" else "EQ: active",
            onClick = onToggleGlobalBypass,
            focusRequester = requesters[3],
            modifier = Modifier.weight(1f),
            active = state.globalBypass,
            onRight = onFocusBands
        )

        Spacer(Modifier.height(1.dp))
        Text(
            text = "PRESETS",
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = EqTextDim,
            modifier = Modifier.padding(start = 2.dp, top = 1.dp, bottom = 2.dp)
        )

        EqPresets.all.forEachIndexed { index, preset ->
            TvButton(
                label = preset.name,
                onClick = { onPreset(preset) },
                focusRequester = requesters[4 + index],
                modifier = Modifier.weight(1f),
                active = state.presetId == preset.id,
                onRight = onFocusBands,
                onDown = if (index == EqPresets.all.lastIndex) onFocusSeek else null
            )
        }
    }
}
