package com.audiotools.fifteenbandeq.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * RBJ peaking-biquad maths shared by the playback engine and the response graph.
 * Mirrors the JUCE plugin's makePeakFilter() with Q = 1.0.
 */
object Biquad {
    const val BAND_COUNT = 15
    const val Q = 1.0

    val FREQUENCIES = doubleArrayOf(
        25.0, 40.0, 63.0, 100.0, 160.0,
        250.0, 400.0, 630.0, 1000.0, 1600.0,
        2500.0, 4000.0, 6300.0, 10000.0, 16000.0
    )

    data class Coefficients(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    ) {
        companion object {
            val IDENTITY = Coefficients(1.0, 0.0, 0.0, 0.0, 0.0)
        }
    }

    fun peaking(gainDb: Double, centreHz: Double, sampleRate: Double): Coefficients {
        if (abs(gainDb) < 1e-6 || sampleRate <= 0.0) return Coefficients.IDENTITY

        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * centreHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * Q)
        val a0 = 1.0 + alpha / a

        return Coefficients(
            b0 = (1.0 + alpha * a) / a0,
            b1 = (-2.0 * cosW0) / a0,
            b2 = (1.0 - alpha * a) / a0,
            a1 = (-2.0 * cosW0) / a0,
            a2 = (1.0 - alpha / a) / a0
        )
    }

    fun magnitudeAt(coeffs: Coefficients, frequency: Double, sampleRate: Double): Double {
        if (sampleRate <= 0.0) return 1.0

        val w = 2.0 * PI * frequency / sampleRate
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        val numRe = coeffs.b0 + coeffs.b1 * cosW + coeffs.b2 * cos2W
        val numIm = -(coeffs.b1 * sinW + coeffs.b2 * sin2W)
        val denRe = 1.0 + coeffs.a1 * cosW + coeffs.a2 * cos2W
        val denIm = -(coeffs.a1 * sinW + coeffs.a2 * sin2W)

        val num = sqrt(numRe * numRe + numIm * numIm)
        val den = sqrt(denRe * denRe + denIm * denIm)
        return if (den < 1e-12) 1.0 else num / den
    }

    /** Combined response of all enabled bands at [frequency], in dB. */
    fun responseDb(
        gains: List<Float>,
        bypassed: List<Boolean>,
        frequency: Double,
        sampleRate: Double = 48000.0
    ): Double {
        var db = 0.0
        for (band in 0 until BAND_COUNT) {
            val gain = gains.getOrElse(band) { 0f }.toDouble()
            if (abs(gain) < 1e-6 || bypassed.getOrElse(band) { false }) continue
            val coeffs = peaking(gain, FREQUENCIES[band], sampleRate)
            db += 20.0 * log10(magnitudeAt(coeffs, frequency, sampleRate).coerceAtLeast(1e-9))
        }
        return db
    }
}
