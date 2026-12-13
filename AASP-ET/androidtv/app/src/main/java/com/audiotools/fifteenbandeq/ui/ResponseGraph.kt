package com.audiotools.fifteenbandeq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audiotools.fifteenbandeq.audio.Biquad
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln

private const val GRAPH_SAMPLES = 240
private const val MIN_FREQUENCY = 20.0
private const val MAX_FREQUENCY = 20000.0

@OptIn(ExperimentalTextApi::class)
@Composable
fun ResponseGraph(
    gains: List<Float>,
    bypassed: List<Boolean>,
    globalBypass: Boolean,
    modifier: Modifier = Modifier
) {
    val response = remember(gains, bypassed, globalBypass) {
        val values = DoubleArray(GRAPH_SAMPLES)
        if (!globalBypass) {
            for (index in 0 until GRAPH_SAMPLES) {
                val proportion = index.toDouble() / (GRAPH_SAMPLES - 1)
                val frequency = MIN_FREQUENCY *
                    (MAX_FREQUENCY / MIN_FREQUENCY).let { ratio -> Math.pow(ratio, proportion) }
                values[index] = Biquad.responseDb(gains, bypassed, frequency)
            }
        }
        values
    }

    val maxAbs = response.maxOrNull()?.let { abs(it) } ?: 0.0
    val range = (ceil(maxAbs / 6.0) * 6.0).coerceIn(12.0, 36.0)

    val textMeasurer = rememberTextMeasurer()
    val lineColor = if (globalBypass) EqTextDim else EqAccent

    Box(
        modifier = modifier
            .background(EqPanel, RoundedCornerShape(12.dp))
            .border(1.dp, EqStroke, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val left = 32.dp.toPx()
            val right = size.width - 6.dp.toPx()
            val top = 4.dp.toPx()
            val bottom = size.height - 15.dp.toPx()

            if (right <= left || bottom <= top) return@Canvas

            val plotWidth = right - left
            val plotHeight = bottom - top

            fun yForDb(db: Double): Float =
                top + ((range - db) / (range * 2.0)).toFloat() * plotHeight

            fun xForFrequency(frequency: Double): Float {
                val proportion = ln(frequency / MIN_FREQUENCY) /
                    ln(MAX_FREQUENCY / MIN_FREQUENCY)
                return left + proportion.toFloat() * plotWidth
            }

            val zeroY = yForDb(0.0)

            val horizontalTicks = listOf(-range, -range / 2.0, 0.0, range / 2.0, range)
            for (tick in horizontalTicks) {
                val y = yForDb(tick)
                drawLine(
                    color = if (tick == 0.0) EqTextDim.copy(alpha = 0.75f)
                    else EqStroke.copy(alpha = 0.65f),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = if (tick == 0.0) 1.2.dp.toPx() else 1f
                )

                val label = when {
                    tick > 0.0 -> "+${tick.toInt()}"
                    tick < 0.0 -> tick.toInt().toString()
                    else -> "0"
                }
                val layout = textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = TextStyle(fontSize = 8.sp, color = EqTextDim)
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(0f, y - layout.size.height / 2f)
                )
            }

            val frequencyLines = listOf(
                20.0, 50.0, 100.0, 200.0, 500.0,
                1000.0, 2000.0, 5000.0, 10000.0, 20000.0
            )
            for (frequency in frequencyLines) {
                val x = xForFrequency(frequency)
                drawLine(
                    color = EqStroke.copy(alpha = 0.35f),
                    start = Offset(x, top),
                    end = Offset(x, bottom),
                    strokeWidth = 1f
                )
            }

            val frequencyLabels = listOf(
                20.0 to "20",
                100.0 to "100",
                1000.0 to "1k",
                10000.0 to "10k",
                20000.0 to "20k"
            )
            for ((frequency, label) in frequencyLabels) {
                val x = xForFrequency(frequency).coerceIn(
                    left + 8.dp.toPx(),
                    right - 8.dp.toPx()
                )
                val layout = textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = TextStyle(fontSize = 8.sp, color = EqTextDim)
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x - layout.size.width / 2f, bottom + 2.dp.toPx())
                )
            }

            for (band in 0 until Biquad.BAND_COUNT) {
                val x = xForFrequency(Biquad.FREQUENCIES[band])
                    .coerceIn(left, right)
                val color = if (bypassed.getOrElse(band) { false }) {
                    EqTextDim.copy(alpha = 0.35f)
                } else {
                    EqAccent.copy(alpha = 0.7f)
                }
                drawCircle(
                    color = color,
                    radius = 1.6.dp.toPx(),
                    center = Offset(x, bottom - 2.dp.toPx())
                )
            }

            val curve = Path()
            for (index in 0 until GRAPH_SAMPLES) {
                val x = left + plotWidth * index / (GRAPH_SAMPLES - 1)
                val y = yForDb(response[index])
                if (index == 0) curve.moveTo(x, y) else curve.lineTo(x, y)
            }

            if (!globalBypass) {
                val fill = Path().apply {
                    addPath(curve)
                    lineTo(right, zeroY)
                    lineTo(left, zeroY)
                    close()
                }
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            EqAccent.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        startY = top,
                        endY = bottom
                    )
                )
                drawPath(
                    path = curve,
                    color = EqAccent.copy(alpha = 0.22f),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            drawPath(
                path = curve,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
