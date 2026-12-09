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
    fun buildSrt(segments: List<TranscriptSegment>, fallbackText: String): String {
        val valid = segments.filter { it.text.isNotBlank() }
        if (valid.isEmpty()) {
            val sentences = fallbackText
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(fallbackText.trim()) }
                .filter { it.isNotEmpty() }

            if (sentences.isEmpty()) return ""
            var cursor = 0.0
            return sentences.mapIndexed { idx, line ->
                val estDuration = (line.split(Regex("\\s+")).size * 0.48).coerceAtLeast(1.8)
                val start = cursor
                val end = cursor + estDuration
                cursor = end
                "${idx + 1}\n${formatTimestamp(start)} --> ${formatTimestamp(end)}\n$line"
            }.joinToString("\n\n")
        }

        return valid.mapIndexed { idx, seg ->
            val start = seg.startSec.coerceAtLeast(0.0)
            val end = seg.endSec.coerceAtLeast(start + 0.5)
            "${idx + 1}\n${formatTimestamp(start)} --> ${formatTimestamp(end)}\n${seg.text.trim()}"
        }.joinToString("\n\n")
    }

    private fun formatTimestamp(seconds: Double): String {
        val totalMs = (seconds * 1000.0).toLong().coerceAtLeast(0L)
        val hours = totalMs / 3_600_000L
        val minutes = (totalMs % 3_600_000L) / 60_000L
        val secs = (totalMs % 60_000L) / 1_000L
        val ms = totalMs % 1_000L
        return String.format("%02d:%02d:%02d,%03d", hours, minutes, secs, ms)
    }
}
