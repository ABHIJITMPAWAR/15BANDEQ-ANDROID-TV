package com.audiotools.fifteenbandeq.ui

import com.audiotools.fifteenbandeq.audio.Biquad
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun formatGain(gain: Float): String {
    val value = (gain * 2f).roundToInt() / 2f
    val magnitude = String.format(Locale.US, "%.1f", abs(value))
    return when {
        value > 0f -> "+$magnitude"
        value < 0f -> "-$magnitude"
        else -> magnitude
    }
}

internal fun frequencyLabel(band: Int): String {
    val frequency = Biquad.FREQUENCIES[band]
    if (frequency < 1000.0) return frequency.toInt().toString()

    val kilo = frequency / 1000.0
    return if (kilo == kilo.toInt().toDouble()) {
        "${kilo.toInt()}k"
    } else {
        String.format(Locale.US, "%.1fk", kilo)
    }
}

internal fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L)) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
