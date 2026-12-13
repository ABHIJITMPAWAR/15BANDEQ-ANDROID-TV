package com.audiotools.fifteenbandeq.data

import com.audiotools.fifteenbandeq.audio.Biquad

data class EqPreset(
    val id: String,
    val name: String,
    val gains: List<Float>
)

object EqPresets {
    val flat = EqPreset(
        id = "flat",
        name = "Flat",
        gains = List(Biquad.BAND_COUNT) { 0f }
    )

    val bass = EqPreset(
        id = "bass",
        name = "Bass boost",
        gains = listOf(
            6.0f, 5.5f, 5.0f, 4.0f, 3.0f,
            1.5f, 0.0f, 0.0f, 0.0f, 0.0f,
            0.0f, 0.0f, 0.0f, 0.5f, 0.5f
        )
    )

    val vocal = EqPreset(
        id = "vocal",
        name = "Vocal",
        gains = listOf(
            -2.0f, -1.5f, -1.0f, 0.0f, 1.0f,
            2.0f, 3.0f, 3.0f, 2.5f, 2.0f,
            1.0f, 1.0f, 0.5f, 0.0f, 0.0f
        )
    )

    val treble = EqPreset(
        id = "treble",
        name = "Treble",
        gains = listOf(
            0.0f, 0.0f, 0.0f, 0.0f, 0.0f,
            0.0f, 0.5f, 1.0f, 2.0f, 3.0f,
            4.0f, 5.0f, 5.5f, 6.0f, 6.0f
        )
    )

    val loudness = EqPreset(
        id = "loudness",
        name = "Loudness",
        gains = listOf(
            5.0f, 4.5f, 4.0f, 2.0f, 0.0f,
            -1.0f, -1.5f, -1.0f, 0.0f, 1.0f,
            2.0f, 3.0f, 3.5f, 4.0f, 4.5f
        )
    )

    val all: List<EqPreset> = listOf(flat, bass, vocal, treble, loudness)

    fun byId(id: String?): EqPreset? = all.firstOrNull { it.id == id }
}
