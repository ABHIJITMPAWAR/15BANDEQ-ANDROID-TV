package com.audiotools.fifteenbandeq.audio

/** Immutable snapshot of the 15-band state handed to the audio engine. */
data class EqSettings(
    val gains: List<Float> = List(Biquad.BAND_COUNT) { 0f },
    val bypassed: List<Boolean> = List(Biquad.BAND_COUNT) { false },
    val globalBypass: Boolean = false
)
