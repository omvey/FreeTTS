package com.example.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Pitch-preserving WSOLA (Waveform Similarity Overlap-Add) time-stretcher
 * for 16-bit signed little-endian mono PCM audio.
 */
object PcmSpeedProcessor {

    fun adjustSpeed(
        pcmBytes: ByteArray,
        sampleRate: Int,
        speed: Float
    ): ByteArray {
        val clampedSpeed = speed.coerceIn(0.60f, 1.50f)
        if (abs(clampedSpeed - 1.0f) < 0.01f || pcmBytes.size < 4096) {
            return pcmBytes
        }

        val numSamples = pcmBytes.size / 2
        val input = ShortArray(numSamples)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(input)

        val frameLen = ((sampleRate * 0.040f).roundToInt()).coerceAtLeast(256).let {
            if (it % 2 == 0) it else it + 1
        }
        val synHop = frameLen / 2
        val anaHop = (synHop * clampedSpeed).roundToInt().coerceAtLeast(1)
        val searchRadius = frameLen / 4

        val window = FloatArray(frameLen) { i ->
            (0.5 * (1.0 - cos(2.0 * PI * i / (frameLen - 1)))).toFloat()
        }

        val estimatedOutLen = ((numSamples / clampedSpeed).roundToInt() + frameLen * 2)
            .coerceAtLeast(frameLen)
        val outAccum = FloatArray(estimatedOutLen)
        val weightAccum = FloatArray(estimatedOutLen)

        // Copy first frame directly with window
        for (i in 0 until minOf(frameLen, numSamples)) {
            outAccum[i] += input[i].toFloat() * window[i]
            weightAccum[i] += window[i]
        }

        var synPos = synHop
        var nominalAnaPos = anaHop

        while (nominalAnaPos + frameLen < numSamples && synPos + frameLen < estimatedOutLen) {
            val searchStart = (nominalAnaPos - searchRadius).coerceAtLeast(0)
            val searchEnd = (nominalAnaPos + searchRadius).coerceAtMost(numSamples - frameLen)

            var bestOffset = nominalAnaPos.coerceIn(searchStart, searchEnd)
            var bestScore = Double.NEGATIVE_INFINITY

            // Coarse-to-fine similarity check over overlap region (first synHop samples)
            var candidate = searchStart
            while (candidate <= searchEnd) {
                var corr = 0.0
                var energy = 1.0
                var k = 0
                while (k < synHop) {
                    val existingVal = outAccum[synPos + k].toDouble()
                    val candVal = input[candidate + k].toDouble()
                    corr += existingVal * candVal
                    energy += candVal * candVal
                    k += 2
                }
                val normScore = corr / kotlin.math.sqrt(energy)
                if (normScore > bestScore) {
                    bestScore = normScore
                    bestOffset = candidate
                }
                candidate += 2
            }

            for (i in 0 until frameLen) {
                val sample = input[bestOffset + i].toFloat()
                outAccum[synPos + i] += sample * window[i]
                weightAccum[synPos + i] += window[i]
            }

            synPos += synHop
            nominalAnaPos += anaHop
        }

        val finalLength = (synPos + synHop).coerceAtMost(estimatedOutLen)
        val outBytes = ByteArray(finalLength * 2)
        val outBuffer = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until finalLength) {
            val w = weightAccum[i]
            val normalized = if (w > 1e-4f) outAccum[i] / w else outAccum[i]
            val sample = normalized.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            outBuffer.putShort(sample)
        }

        return outBytes
    }

    /**
     * Generates normalized waveform bar amplitudes (0.08f..1.0f) for UI visualization.
     */
    fun computeWaveformBars(pcmBytes: ByteArray, barCount: Int = 44): List<Float> {
        if (pcmBytes.size < 4 || barCount <= 0) {
            return List(barCount.coerceAtLeast(1)) { 0.15f }
        }
        val numSamples = pcmBytes.size / 2
        val samples = ShortArray(numSamples)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

        val step = (numSamples / barCount).coerceAtLeast(1)
        val rawPeaks = FloatArray(barCount)
        var maxPeak = 1f

        for (b in 0 until barCount) {
            val start = b * step
            val end = minOf(start + step, numSamples)
            var peak = 0f
            var i = start
            while (i < end) {
                val v = abs(samples[i].toInt()).toFloat()
                if (v > peak) peak = v
                i += 2
            }
            rawPeaks[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }

        return rawPeaks.map { (it / maxPeak).coerceIn(0.10f, 1.0f) }
    }
}
