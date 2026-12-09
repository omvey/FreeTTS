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

    private data class FrameStats(
        val startSample: Int,
        val endSample: Int,
        val peak: Int,
        val rms: Double,
        val avgDiff: Double,
        val zcr: Double
    )

    /**
     * Removes trailing neural-TTS end-of-sequence static/crackle ("kresek") bursts and excess
     * dead air, while preserving natural speech tail and applying micro fades.
     */
    fun cleanTtsPcmTail(pcmBytes: ByteArray, sampleRate: Int): ByteArray {
        val alignedLen = pcmBytes.size and -2
        if (alignedLen < 64) return pcmBytes

        val numSamples = alignedLen / 2
        val samples = ShortArray(numSamples)
        ByteBuffer.wrap(pcmBytes, 0, alignedLen).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

        var cutSampleCount = numSamples

        if (numSamples > sampleRate / 2) {
            val frameLen = (sampleRate / 100).coerceAtLeast(160) // 10ms frames
            val scanStartSample = (numSamples - (sampleRate * 1.6f).roundToInt()).coerceAtLeast(0)
            val frames = ArrayList<FrameStats>()
            var pos = scanStartSample
            while (pos + frameLen <= numSamples) {
                var peak = 0
                var sumSq = 0.0
                var sumDiff = 0.0
                var zeroCrossings = 0
                var prev = samples[pos].toInt()
                for (i in pos until pos + frameLen) {
                    val v = samples[i].toInt()
                    val av = abs(v)
                    if (av > peak) peak = av
                    sumSq += v.toDouble() * v.toDouble()
                    if (i > pos) {
                        sumDiff += abs(v - prev).toDouble()
                        if ((v >= 0) != (prev >= 0)) zeroCrossings++
                    }
                    prev = v
                }
                frames += FrameStats(
                    startSample = pos,
                    endSample = pos + frameLen,
                    peak = peak,
                    rms = kotlin.math.sqrt(sumSq / frameLen),
                    avgDiff = sumDiff / (frameLen - 1).coerceAtLeast(1),
                    zcr = zeroCrossings.toDouble() / frameLen
                )
                pos += frameLen
            }

            if (frames.size >= 12) {
                // Rule 1: Detect quiet silence run (>= 60ms) followed by static/crackle burst in the final 0.8s
                val searchBurstFrom = (frames.size - 80).coerceAtLeast(6)
                var burstCutFrame: Int? = null
                for (i in searchBurstFrom until frames.size) {
                    val f = frames[i]
                    val isStaticBurst = f.avgDiff > 2200.0 ||
                        (f.peak > 8000 && f.zcr > 0.22) ||
                        (f.avgDiff > 1600.0 && f.peak > 6000)
                    if (isStaticBurst) {
                        // Look backward for preceding quiet gap (>= 60ms / 6 frames)
                        var quietCount = 0
                        var quietStartIdx = i
                        var j = i - 1
                        while (j >= 0 && frames[j].rms < 320.0 && frames[j].peak < 1300) {
                            quietCount++
                            quietStartIdx = j
                            j--
                        }
                        if (quietCount >= 6) {
                            // Keep up to 40ms of clean trailing room tone after speech ends
                            burstCutFrame = minOf(i, quietStartIdx + 4)
                            break
                        }
                    }
                }

                // Rule 2: Extreme high-frequency digital clipping right at the very end (final 250ms)
                if (burstCutFrame == null) {
                    val tailStart = (frames.size - 25).coerceAtLeast(0)
                    for (i in tailStart until frames.size) {
                        val f = frames[i]
                        if (f.avgDiff > 4500.0 && f.peak > 16000) {
                            burstCutFrame = i
                            break
                        }
                    }
                }

                val limitFrame = burstCutFrame ?: frames.size
                // Trim excess trailing silence beyond 120ms after the last audible speech frame
                var lastAudibleFrame = -1
                for (i in (limitFrame - 1) downTo 0) {
                    if (frames[i].rms >= 180.0 || frames[i].peak >= 700) {
                        lastAudibleFrame = i
                        break
                    }
                }
                val finalFrameCount = if (lastAudibleFrame >= 0) {
                    minOf(limitFrame, lastAudibleFrame + 12)
                } else {
                    limitFrame
                }
                if (finalFrameCount in 1 until frames.size) {
                    cutSampleCount = frames[finalFrameCount - 1].endSample
                }
            }
        }

        // Apply clean 12ms fade-in and 25ms fade-out
        val fadeInSamples = minOf((sampleRate * 0.012f).roundToInt(), cutSampleCount / 4)
        for (i in 0 until fadeInSamples) {
            val gain = i.toFloat() / fadeInSamples.coerceAtLeast(1)
            samples[i] = (samples[i] * gain).roundToInt().toShort()
        }
        val fadeOutSamples = minOf((sampleRate * 0.025f).roundToInt(), cutSampleCount / 4)
        val fadeOutStart = cutSampleCount - fadeOutSamples
        for (i in 0 until fadeOutSamples) {
            val gain = 1.0f - (i + 1).toFloat() / fadeOutSamples.coerceAtLeast(1)
            val idx = fadeOutStart + i
            samples[idx] = (samples[idx] * gain).roundToInt().toShort()
        }

        val outBytes = ByteArray(cutSampleCount * 2)
        ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples, 0, cutSampleCount)
        return outBytes
    }

    /**
     * Applies a micro tail fade-out after time-stretching and appends 60ms of zero silence
     * so LAME flushes the final MP3 frame cleanly at exact zero amplitude.
     */
    fun finalizePcmForMp3(pcmBytes: ByteArray, sampleRate: Int): ByteArray {
        val alignedLen = pcmBytes.size and -2
        if (alignedLen <= 0) return pcmBytes

        val numSamples = alignedLen / 2
        val samples = ShortArray(numSamples)
        ByteBuffer.wrap(pcmBytes, 0, alignedLen).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

        val fadeOutSamples = minOf((sampleRate * 0.018f).roundToInt(), numSamples / 4)
        val fadeOutStart = numSamples - fadeOutSamples
        for (i in 0 until fadeOutSamples) {
            val gain = 1.0f - (i + 1).toFloat() / fadeOutSamples.coerceAtLeast(1)
            val idx = fadeOutStart + i
            samples[idx] = (samples[idx] * gain).roundToInt().toShort()
        }

        val padSamples = (sampleRate * 0.060f).roundToInt().coerceAtLeast(576)
        val outBytes = ByteArray((numSamples + padSamples) * 2)
        ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
        return outBytes
    }
}
