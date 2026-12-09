package com.example.data.network

import kotlinx.serialization.Serializable

data class TtsAudioResult(
    val pcmBytes: ByteArray,
    val sampleRate: Int
)

@Serializable
data class TranscriptSegment(
    val startSec: Double,
    val endSec: Double,
    val text: String
)

@Serializable
data class WordTiming(
    val startSec: Double,
    val endSec: Double,
    val word: String
)

data class TranscriptResult(
    val fullText: String,
    val srtText: String,
    val segments: List<TranscriptSegment>,
    val engineLabel: String
)

enum class ModelProvider(val displayName: String) {
    OPENROUTER("OpenRouter"),
    GEMINI("Gemini API")
}

enum class ModelEndpointKind(val badge: String) {
    OPENROUTER_STT("STT Endpoint"),
    OPENROUTER_AUDIO_CHAT("Multimodal Audio"),
    OPENROUTER_TEXT_CHAT("Text / Naskah"),
    GEMINI_TTS("Gemini TTS"),
    GEMINI_AUDIO("Gemini Audio")
}

data class ModelOption(
    val id: String,
    val displayName: String,
    val provider: ModelProvider,
    val endpointKind: ModelEndpointKind,
    val description: String = ""
)

object SrtFormatter {

    const val MAX_WORDS_PER_CUE = 5

    fun buildDetailedMax5WordSrt(
        segments: List<TranscriptSegment>,
        words: List<WordTiming> = emptyList(),
        fallbackText: String = "",
        totalAudioDurationSec: Double? = null
    ): String {
        val rawCues = when {
            words.isNotEmpty() -> buildCuesFromWords(words)
            segments.any { it.text.isNotBlank() } -> buildCuesFromSegments(segments, totalAudioDurationSec)
            fallbackText.isNotBlank() -> buildCuesFromPlainText(fallbackText, totalAudioDurationSec)
            else -> emptyList()
        }

        if (rawCues.isEmpty()) return ""

        val normalized = normalizeCueTimings(rawCues, totalAudioDurationSec)
        return normalized.mapIndexed { idx, cue ->
            "${idx + 1}\n${formatTimestamp(cue.startSec)} --> ${formatTimestamp(cue.endSec)}\n${cue.text}"
        }.joinToString("\n\n")
    }

    private fun buildCuesFromWords(words: List<WordTiming>): List<TranscriptSegment> {
        val validWords = words.filter { it.word.isNotBlank() }
        if (validWords.isEmpty()) return emptyList()

        val cues = mutableListOf<TranscriptSegment>()
        val bucket = mutableListOf<WordTiming>()

        for (w in validWords) {
            // Defensive split if a token contains spaces
            val subTokens = w.word.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (subTokens.size > 1) {
                val dur = (w.endSec - w.startSec).coerceAtLeast(0.15)
                val step = dur / subTokens.size
                subTokens.forEachIndexed { idx, tok ->
                    val wt = WordTiming(
                        startSec = w.startSec + idx * step,
                        endSec = w.startSec + (idx + 1) * step,
                        word = tok
                    )
                    bucket += wt
                    if (shouldFlushBucket(bucket)) {
                        cues += flushBucket(bucket)
                    }
                }
            } else {
                bucket += w.copy(word = w.word.trim())
                if (shouldFlushBucket(bucket)) {
                    cues += flushBucket(bucket)
                }
            }
        }
        if (bucket.isNotEmpty()) {
            cues += flushBucket(bucket)
        }
        return cues
    }

    private fun shouldFlushBucket(bucket: List<WordTiming>): Boolean {
        if (bucket.size >= MAX_WORDS_PER_CUE) return true
        val lastWord = bucket.lastOrNull()?.word.orEmpty()
        return bucket.size >= 2 && (lastWord.endsWith(".") || lastWord.endsWith("!") || lastWord.endsWith("?"))
    }

    private fun flushBucket(bucket: MutableList<WordTiming>): TranscriptSegment {
        val start = bucket.first().startSec
        val end = bucket.last().endSec.coerceAtLeast(start + 0.18)
        val text = bucket.joinToString(" ") { it.word.trim() }
        bucket.clear()
        return TranscriptSegment(start, end, text)
    }

    private fun buildCuesFromSegments(
        segments: List<TranscriptSegment>,
        totalAudioDurationSec: Double?
    ): List<TranscriptSegment> {
        val valid = segments.filter { it.text.isNotBlank() }
        if (valid.isEmpty()) return emptyList()

        val cues = mutableListOf<TranscriptSegment>()
        valid.forEachIndexed { index, seg ->
            val tokens = seg.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return@forEachIndexed

            val segStart = seg.startSec.coerceAtLeast(0.0)
            val fallbackEnd = valid.getOrNull(index + 1)?.startSec
                ?: totalAudioDurationSec
                ?: (segStart + (tokens.size * 0.42).coerceAtLeast(0.8))
            val segEnd = if (seg.endSec > segStart + 0.05) seg.endSec else fallbackEnd.coerceAtLeast(segStart + 0.4)

            if (tokens.size <= MAX_WORDS_PER_CUE) {
                cues += TranscriptSegment(segStart, segEnd, tokens.joinToString(" "))
            } else {
                val chunks = chunkWordsNatural(tokens, MAX_WORDS_PER_CUE)
                val totalWeight = chunks.sumOf { chunk ->
                    chunk.sumOf { it.length.coerceAtLeast(2) }
                }.coerceAtLeast(1).toDouble()
                val segDuration = (segEnd - segStart).coerceAtLeast(0.3 * chunks.size)

                var cursor = segStart
                chunks.forEachIndexed { chunkIdx, chunkWords ->
                    val weight = chunkWords.sumOf { it.length.coerceAtLeast(2) }.toDouble()
                    val chunkDur = if (chunkIdx == chunks.lastIndex) {
                        (segEnd - cursor).coerceAtLeast(0.20)
                    } else {
                        (segDuration * (weight / totalWeight)).coerceAtLeast(0.20)
                    }
                    val end = cursor + chunkDur
                    cues += TranscriptSegment(cursor, end, chunkWords.joinToString(" "))
                    cursor = end
                }
            }
        }
        return cues
    }

    private fun buildCuesFromPlainText(
        text: String,
        totalAudioDurationSec: Double?
    ): List<TranscriptSegment> {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        val chunks = chunkWordsNatural(tokens, MAX_WORDS_PER_CUE)
        val totalDuration = (totalAudioDurationSec ?: (tokens.size * 0.42)).coerceAtLeast(0.5 * chunks.size)
        val totalWeight = chunks.sumOf { chunk ->
            chunk.sumOf { it.length.coerceAtLeast(2) }
        }.coerceAtLeast(1).toDouble()

        val cues = mutableListOf<TranscriptSegment>()
        var cursor = 0.0
        chunks.forEachIndexed { idx, chunkWords ->
            val weight = chunkWords.sumOf { it.length.coerceAtLeast(2) }.toDouble()
            val dur = if (idx == chunks.lastIndex) {
                (totalDuration - cursor).coerceAtLeast(0.20)
            } else {
                (totalDuration * (weight / totalWeight)).coerceAtLeast(0.20)
            }
            val end = cursor + dur
            cues += TranscriptSegment(cursor, end, chunkWords.joinToString(" "))
            cursor = end
        }
        return cues
    }

    private fun chunkWordsNatural(tokens: List<String>, maxWords: Int): List<List<String>> {
        val chunks = mutableListOf<List<String>>()
        val current = mutableListOf<String>()

        for (token in tokens) {
            current += token
            val endsSentence = token.endsWith(".") || token.endsWith("!") || token.endsWith("?")
            val endsClause = token.endsWith(",") || token.endsWith(";") || token.endsWith(":")
            if (current.size >= maxWords || (current.size >= 2 && endsSentence) || (current.size >= 3 && endsClause)) {
                chunks += current.toList()
                current.clear()
            }
        }
        if (current.isNotEmpty()) {
            chunks += current.toList()
        }
        return chunks
    }

    private fun normalizeCueTimings(
        cues: List<TranscriptSegment>,
        totalAudioDurationSec: Double?
    ): List<TranscriptSegment> {
        val result = mutableListOf<TranscriptSegment>()
        var lastEnd = 0.0
        for (cue in cues) {
            val start = maxOf(cue.startSec, lastEnd).coerceAtLeast(0.0)
            var end = cue.endSec.coerceAtLeast(start + 0.18)
            if (totalAudioDurationSec != null && totalAudioDurationSec > 0.5) {
                if (end > totalAudioDurationSec && start < totalAudioDurationSec - 0.15) {
                    end = totalAudioDurationSec
                }
            }
            result += cue.copy(startSec = start, endSec = end)
            lastEnd = end
        }
        return result
    }

    fun extractPlainTextFromSrt(srt: String): String {
        return srt.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.matches(Regex("^\\d+$")) &&
                    !line.contains("-->")
            }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun countCues(srt: String): Int {
        return srt.lines().count { it.contains("-->") }
    }

    private fun formatTimestamp(seconds: Double): String {
        val totalMs = (seconds * 1000.0).toLong().coerceAtLeast(0L)
        val hours = totalMs / 3_600_000L
        val minutes = (totalMs % 3_600_000L) / 60_000L
        val secs = (totalMs % 60_000L) / 1_000L
        val ms = totalMs % 1_000L
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, ms)
    }
}
