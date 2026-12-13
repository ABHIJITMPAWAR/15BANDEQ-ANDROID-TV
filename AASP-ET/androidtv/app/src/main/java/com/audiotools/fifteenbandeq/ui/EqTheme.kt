package com.audiotools.fifteenbandeq.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EqBackground = Color(0xFF10131B)
val EqBackgroundTop = Color(0xFF1E2638)
val EqPanel = Color(0xFF171C27)
val EqPanelDeep = Color(0xFF111620)
val EqStroke = Color(0xFF30394D)
val EqAccent = Color(0xFF80AAFF)
val EqText = Color(0xFFEEF1F8)
val EqTextMuted = Color(0xFFAAB4C8)
val EqTextDim = Color(0xFF7F8AA0)
val EqWarn = Color(0xFFFFC46B)

@Composable
fun EqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = EqAccent,
            onPrimary = EqBackground,
            background = EqBackground,
            onBackground = EqText,
            surface = EqPanel,
            onSurface = EqText,
            surfaceVariant = EqPanelDeep,
            onSurfaceVariant = EqTextMuted,
            outline = EqStroke,
            error = Color(0xFFFF9A9A)
        ),
        content = content
    )
}
