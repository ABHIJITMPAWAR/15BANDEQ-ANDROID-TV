package com.audiotools.fifteenbandeq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A Media3 AudioProcessor that applies the 15 peaking biquads to 16-bit (or float) PCM.
 *
 * Parameter updates arrive on the UI thread. Coefficients are rebuilt off the audio thread
 * and published through an AtomicReference, so the real-time path never blocks.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class EqAudioProcessor : AudioProcessor {

    private class Coefficients(
        val b0: DoubleArray,
        val b1: DoubleArray,
        val b2: DoubleArray,
        val a1: DoubleArray,
        val a2: DoubleArray,
        val active: BooleanArray,
        val passthrough: Boolean
    )

    private val settingsRef = AtomicReference(EqSettings())
    private val coefficientsRef = AtomicReference(flatCoefficients())

    @Volatile
    private var sampleRate = 0

    private var pendingFormat = AudioProcessor.AudioFormat.NOT_SET
    private var outputFormat = AudioProcessor.AudioFormat.NOT_SET

    private var encoding = C.ENCODING_INVALID
    private var channelCount = 0

    private var z1State: Array<DoubleArray> = emptyArray()
    private var z2State: Array<DoubleArray> = emptyArray()

    private var shortScratch = ShortArray(0)
    private var floatScratch = FloatArray(0)

    private var outputBuffer: ByteBuffer =
        ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())

    private var ended = false

    /** Called from the UI thread whenever a slider, bypass or preset changes. */
    fun updateSettings(settings: EqSettings) {
        settingsRef.set(settings)
        val rate = sampleRate
        if (rate > 0) coefficientsRef.set(buildCoefficients(settings, rate))
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Accept anything: formats we cannot filter (e.g. 24-bit PCM) are passed through untouched.
        pendingFormat = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean =
        pendingFormat != AudioProcessor.AudioFormat.NOT_SET ||
            outputFormat != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        ensureOutputCapacity(byteCount)
        outputBuffer.clear()

        if (byteCount == 0) {
            outputBuffer.flip()
            return
        }

        if (channelCount <= 0) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_FLOAT -> 4
            else -> 0
        }
        if (bytesPerSample == 0 || byteCount % (channelCount * bytesPerSample) != 0) {
            // Unsupported or partial frames: copy through untouched so playback keeps working.
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val coefficients = coefficientsRef.get()

        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val sampleCount = byteCount / 2
                if (shortScratch.size < sampleCount) shortScratch = ShortArray(sampleCount)
                inputBuffer.asShortBuffer().get(shortScratch, 0, sampleCount)
                inputBuffer.position(inputBuffer.position() + sampleCount * 2)
                processShorts(shortScratch, sampleCount, coefficients)
                outputBuffer.asShortBuffer().put(shortScratch, 0, sampleCount)
            }

            C.ENCODING_PCM_FLOAT -> {
                val sampleCount = byteCount / 4
                if (floatScratch.size < sampleCount) floatScratch = FloatArray(sampleCount)
                inputBuffer.asFloatBuffer().get(floatScratch, 0, sampleCount)
                inputBuffer.position(inputBuffer.position() + sampleCount * 4)
                processFloats(floatScratch, sampleCount, coefficients)
                outputBuffer.asFloatBuffer().put(floatScratch, 0, sampleCount)
            }

            else -> {
                outputBuffer.put(inputBuffer)
            }
        }

        outputBuffer.position(byteCount)
        outputBuffer.flip()
    }

    override fun queueEndOfStream() {
        ended = true
    }

    override fun getOutput(): ByteBuffer = outputBuffer

    override fun isEnded(): Boolean = ended

    override fun flush() {
        outputFormat = pendingFormat
        ended = false
        outputBuffer.clear()

        if (outputFormat == AudioProcessor.AudioFormat.NOT_SET) {
            encoding = C.ENCODING_INVALID
            channelCount = 0
            sampleRate = 0
            z1State = emptyArray()
            z2State = emptyArray()
            return
        }

        encoding = outputFormat.encoding
        channelCount = outputFormat.channelCount.coerceAtLeast(1)
        sampleRate = outputFormat.sampleRate

        z1State = Array(channelCount) { DoubleArray(Biquad.BAND_COUNT) }
        z2State = Array(channelCount) { DoubleArray(Biquad.BAND_COUNT) }

        coefficientsRef.set(buildCoefficients(settingsRef.get(), sampleRate))
    }

    override fun reset() {
        pendingFormat = AudioProcessor.AudioFormat.NOT_SET
        outputFormat = AudioProcessor.AudioFormat.NOT_SET
        encoding = C.ENCODING_INVALID
        channelCount = 0
        sampleRate = 0
        z1State = emptyArray()
        z2State = emptyArray()
        outputBuffer.clear()
        ended = false
    }

    private fun ensureOutputCapacity(byteCount: Int) {
        if (outputBuffer.capacity() < byteCount) {
            outputBuffer = ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder())
        }
    }

    private fun processShorts(samples: ShortArray, sampleCount: Int, coefficients: Coefficients) {
        if (coefficients.passthrough) return

        val channels = channelCount
        val frames = sampleCount / channels

        for (frame in 0 until frames) {
            val base = frame * channels
            for (channel in 0 until channels) {
                val z1 = z1State[channel]
                val z2 = z2State[channel]
                var value = samples[base + channel] / 32768.0

                for (band in 0 until Biquad.BAND_COUNT) {
                    if (!coefficients.active[band]) continue
                    val output = coefficients.b0[band] * value + z1[band]
                    z1[band] = coefficients.b1[band] * value -
                        coefficients.a1[band] * output + z2[band]
                    z2[band] = coefficients.b2[band] * value -
                        coefficients.a2[band] * output
                    value = output
                }

                samples[base + channel] =
                    (value * 32768.0).roundToInt().coerceIn(-32768, 32767).toShort()
            }
        }
    }

    private fun processFloats(samples: FloatArray, sampleCount: Int, coefficients: Coefficients) {
        if (coefficients.passthrough) return

        val channels = channelCount
        val frames = sampleCount / channels

        for (frame in 0 until frames) {
            val base = frame * channels
            for (channel in 0 until channels) {
                val z1 = z1State[channel]
                val z2 = z2State[channel]
                var value = samples[base + channel].toDouble()

                for (band in 0 until Biquad.BAND_COUNT) {
                    if (!coefficients.active[band]) continue
                    val output = coefficients.b0[band] * value + z1[band]
                    z1[band] = coefficients.b1[band] * value -
                        coefficients.a1[band] * output + z2[band]
                    z2[band] = coefficients.b2[band] * value -
                        coefficients.a2[band] * output
                    value = output
                }

                samples[base + channel] = value.toFloat().coerceIn(-1f, 1f)
            }
        }
    }

    private fun buildCoefficients(settings: EqSettings, rate: Int): Coefficients {
        val b0 = DoubleArray(Biquad.BAND_COUNT) { 1.0 }
        val b1 = DoubleArray(Biquad.BAND_COUNT)
        val b2 = DoubleArray(Biquad.BAND_COUNT)
        val a1 = DoubleArray(Biquad.BAND_COUNT)
        val a2 = DoubleArray(Biquad.BAND_COUNT)
        val active = BooleanArray(Biquad.BAND_COUNT)
        var anyActive = false

        if (!settings.globalBypass && rate > 0) {
            for (band in 0 until Biquad.BAND_COUNT) {
                val gain = settings.gains.getOrElse(band) { 0f }.toDouble()
                val bypassed = settings.bypassed.getOrElse(band) { false }
                if (bypassed || abs(gain) < 1e-4) continue

                val coefficients = Biquad.peaking(gain, Biquad.FREQUENCIES[band], rate.toDouble())
                b0[band] = coefficients.b0
                b1[band] = coefficients.b1
                b2[band] = coefficients.b2
                a1[band] = coefficients.a1
                a2[band] = coefficients.a2
                active[band] = true
                anyActive = true
            }
        }

        return Coefficients(
            b0 = b0,
            b1 = b1,
            b2 = b2,
            a1 = a1,
            a2 = a2,
            active = active,
            passthrough = settings.globalBypass || !anyActive
        )
    }

    private fun flatCoefficients(): Coefficients = Coefficients(
        b0 = DoubleArray(Biquad.BAND_COUNT) { 1.0 },
        b1 = DoubleArray(Biquad.BAND_COUNT),
        b2 = DoubleArray(Biquad.BAND_COUNT),
        a1 = DoubleArray(Biquad.BAND_COUNT),
        a2 = DoubleArray(Biquad.BAND_COUNT),
        active = BooleanArray(Biquad.BAND_COUNT),
        passthrough = true
    )
}
