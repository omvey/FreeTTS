package com.example.data.network

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class GeminiModelCatalog(
    val ttsModels: List<ModelOption>,
    val audioTranscribeModels: List<ModelOption>
)

class GeminiApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchAvailableModels(): GeminiModelCatalog = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.geminiApiKey
        require(ApiKeyConfig.isGeminiConfigured) {
            "GEMINI_API_KEY belum diisi. Masukkan API Key Gemini Anda di menu Pengaturan."
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
            .header("x-goog-api-key", apiKey)
            .get()
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseGeminiError(response.code, responseBody))
        }

        val root = json.parseToJsonElement(responseBody).jsonObject
        val rawModels = root["models"]?.jsonArray ?: emptyList()

        val ttsList = mutableListOf<ModelOption>()
        val transcribeList = mutableListOf<ModelOption>()

        for (el in rawModels) {
            val obj = el.jsonObject
            val fullName = obj["name"]?.jsonPrimitive?.content ?: continue
            val id = fullName.removePrefix("models/").trim()
            val displayName = obj["displayName"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
            val description = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
            val methods = obj["supportedGenerationMethods"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.content }
                ?: emptyList()

            if (!methods.contains("generateContent")) continue

            val lower = id.lowercase()
            if (lower.contains("tts")) {
                ttsList += ModelOption(
                    id = id,
                    displayName = displayName,
                    provider = ModelProvider.GEMINI,
                    endpointKind = ModelEndpointKind.GEMINI_TTS,
                    description = description
                )
            } else if (
                lower.startsWith("gemini-") &&
                !lower.contains("embedding") &&
                !lower.contains("imagen") &&
                !lower.contains("veo") &&
                !lower.contains("image") &&
                !lower.contains("robotics") &&
                !lower.contains("computer-use")
            ) {
                transcribeList += ModelOption(
                    id = id,
                    displayName = displayName,
                    provider = ModelProvider.GEMINI,
                    endpointKind = ModelEndpointKind.GEMINI_AUDIO,
                    description = description
                )
            }
        }

        GeminiModelCatalog(
            ttsModels = ttsList.sortedByDescending { it.id },
            audioTranscribeModels = transcribeList.sortedByDescending { it.id }
        )
    }

    suspend fun synthesizeDarkPsychologyTts(
        text: String,
        modelId: String,
        speed: Float
    ): TtsAudioResult = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.geminiApiKey
        require(ApiKeyConfig.isGeminiConfigured) {
            "GEMINI_API_KEY belum diisi. Masukkan API Key Gemini Anda di menu Pengaturan."
        }
        require(modelId.isNotBlank()) {
            "Pilih model TTS Gemini yang tersedia terlebih dahulu."
        }

        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "Teks tidak boleh kosong." }

        val paceDetail = when {
            speed <= 0.80f -> "deliberate slow pacing"
            speed < 0.95f -> "measured unhurried pacing"
            speed <= 1.08f -> "steady medium-fast pacing"
            else -> "brisk crisp pacing"
        }

        val prompt =
            "Read aloud in a calm, deep, authoritative early-30s Indonesian male close-mic dry studio voice, crisp articulation, slightly mysterious analytical tone, $paceDetail, confident downward inflections, subtle micro-pauses before key words, zero theatrical exaggeration: $cleanText"

        val bodyJson = buildJsonObject {
            putJsonArray("contents") {
                addJsonObject {
                    putJsonArray("parts") {
                        addJsonObject {
                            put("text", prompt)
                        }
                    }
                }
            }
            putJsonObject("generationConfig") {
                putJsonArray("responseModalities") {
                    add("AUDIO")
                }
                putJsonObject("speechConfig") {
                    putJsonObject("voiceConfig") {
                        putJsonObject("prebuiltVoiceConfig") {
                            put("voiceName", "Charon")
                        }
                    }
                }
            }
        }.toString()

        val safeModel = modelId.removePrefix("models/").trim()
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseGeminiError(response.code, responseBody))
        }

        val root = json.parseToJsonElement(responseBody).jsonObject
        val parts = root["candidates"]
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")
            ?.jsonObject?.get("parts")
            ?.jsonArray
            ?: throw IllegalStateException("Respons audio Gemini tidak memiliki data audio.")

        var base64Audio: String? = null
        var mimeType = "audio/L16;codec=pcm;rate=24000"

        for (part in parts) {
            val inlineData = part.jsonObject["inlineData"]?.jsonObject ?: continue
            val data = inlineData["data"]?.jsonPrimitive?.content
            if (!data.isNullOrBlank()) {
                base64Audio = data
                mimeType = inlineData["mimeType"]?.jsonPrimitive?.content ?: mimeType
                break
            }
        }

        val encoded = base64Audio
            ?: throw IllegalStateException("Data audio tidak ditemukan pada respons model $safeModel.")

        val decodedBytes = Base64.decode(encoded, Base64.DEFAULT)
        val (pcmBytes, wavSampleRate) = extractRawPcm(decodedBytes)
        val rateMatch = Regex("rate=(\\d+)").find(mimeType)
        val sampleRate = wavSampleRate ?: rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000

        TtsAudioResult(
            pcmBytes = pcmBytes,
            sampleRate = sampleRate
        )
    }

    private fun extractRawPcm(rawBytes: ByteArray): Pair<ByteArray, Int?> {
        if (rawBytes.size >= 44 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()
        ) {
            var sampleRate: Int? = null
            var offset = 12
            while (offset + 8 <= rawBytes.size) {
                val chunkId = String(rawBytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = (rawBytes[offset + 4].toInt() and 0xFF) or
                    ((rawBytes[offset + 5].toInt() and 0xFF) shl 8) or
                    ((rawBytes[offset + 6].toInt() and 0xFF) shl 16) or
                    ((rawBytes[offset + 7].toInt() and 0xFF) shl 24)
                val dataOffset = offset + 8
                if (chunkId == "fmt " && dataOffset + 8 <= rawBytes.size) {
                    sampleRate = (rawBytes[dataOffset + 4].toInt() and 0xFF) or
                        ((rawBytes[dataOffset + 5].toInt() and 0xFF) shl 8) or
                        ((rawBytes[dataOffset + 6].toInt() and 0xFF) shl 16) or
                        ((rawBytes[dataOffset + 7].toInt() and 0xFF) shl 24)
                } else if (chunkId == "data" && chunkSize > 0) {
                    val end = minOf(rawBytes.size, dataOffset + chunkSize)
                    val evenLen = (end - dataOffset) and -2
                    return rawBytes.copyOfRange(dataOffset, dataOffset + evenLen) to sampleRate
                }
                if (chunkSize <= 0) break
                offset = dataOffset + chunkSize + (chunkSize and 1)
            }
        }
        val evenLen = rawBytes.size and -2
        val aligned = if (evenLen == rawBytes.size) rawBytes else rawBytes.copyOf(evenLen)
        return aligned to null
    }

    suspend fun transcribeAudioIndonesian(
        audioBytes: ByteArray,
        mimeType: String,
        fileName: String,
        modelId: String,
        totalAudioDurationSec: Double? = null
    ): TranscriptResult = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.geminiApiKey
        require(ApiKeyConfig.isGeminiConfigured) {
            "GEMINI_API_KEY belum diisi. Masukkan API Key Gemini Anda di menu Pengaturan."
        }
        require(modelId.isNotBlank()) {
            "Pilih model transkripsi Gemini yang tersedia terlebih dahulu."
        }

        val base64Data = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val normalizedMime = normalizeAudioMime(mimeType, fileName)
        val durationHint = totalAudioDurationSec?.let {
            "Total durasi file audio adalah ${String.format("%.2f", it)} detik. Pastikan timestamp endSec akurat hingga akhir ucapan."
        }.orEmpty()

        val instruction = """
            Transkripsikan SELURUH ucapan bahasa Indonesia dalam audio ini secara penuh, lengkap, dan verbatim dari awal sampai akhir tanpa meringkas atau melewati satu kata pun.
            Ini adalah satu naskah utuh yang harus ditulis semua dari awal hingga akhir menjadi segmen SRT yang sangat detail.
            Aturan WAJIB:
            1. Setiap segmen pada array "segments" MAKSIMAL 5 KATA (boleh 2 sampai 5 kata, DILARANG lebih dari 5 kata per segmen).
            2. Berikan timestamp "startSec" dan "endSec" (dalam detik desimal, presisi 2 angka di belakang koma, contoh 1.45) yang AKURAT sesuai momen suara diucapkan.
            3. $durationHint
            4. Kembalikan HANYA JSON valid dengan format:
            {
              "segments": [
                {"startSec": 0.12, "endSec": 1.68, "text": "Jangan pernah menjelaskan dirimu"},
                {"startSec": 1.72, "endSec": 3.10, "text": "kepada orang yang salah."}
              ]
            }
        """.trimIndent()

        val bodyJson = buildJsonObject {
            putJsonArray("contents") {
                addJsonObject {
                    putJsonArray("parts") {
                        addJsonObject {
                            put("text", instruction)
                        }
                        addJsonObject {
                            putJsonObject("inlineData") {
                                put("mimeType", normalizedMime)
                                put("data", base64Data)
                            }
                        }
                    }
                }
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.05)
                put("maxOutputTokens", 8192)
                put("responseMimeType", "application/json")
            }
        }.toString()

        val safeModel = modelId.removePrefix("models/").trim()
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseGeminiError(response.code, responseBody))
        }

        val root = json.parseToJsonElement(responseBody).jsonObject
        val rawText = root["candidates"]
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")
            ?.jsonObject?.get("parts")
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("text")
            ?.jsonPrimitive?.content
            ?.trim()
            ?: throw IllegalStateException("Model $safeModel tidak mengembalikan hasil transkripsi.")

        parseTranscriptJsonPayload(rawText, "Gemini · $safeModel", totalAudioDurationSec)
    }

    private fun normalizeAudioMime(mimeType: String, fileName: String): String {
        val lowerName = fileName.lowercase()
        val lowerMime = mimeType.lowercase()
        return when {
            lowerName.endsWith(".wav") || lowerMime.contains("wav") -> "audio/wav"
            lowerName.endsWith(".mp3") || lowerMime.contains("mpeg") || lowerMime.contains("mp3") -> "audio/mp3"
            lowerName.endsWith(".m4a") || lowerMime.contains("mp4") || lowerMime.contains("m4a") -> "audio/mp4"
            lowerName.endsWith(".ogg") || lowerMime.contains("ogg") -> "audio/ogg"
            lowerName.endsWith(".flac") || lowerMime.contains("flac") -> "audio/flac"
            lowerName.endsWith(".aac") || lowerMime.contains("aac") -> "audio/aac"
            lowerName.endsWith(".webm") || lowerMime.contains("webm") -> "audio/webm"
            mimeType.startsWith("audio/") -> mimeType
            else -> "audio/mp3"
        }
    }

    internal fun parseTranscriptJsonPayload(
        rawText: String,
        engineLabel: String,
        totalAudioDurationSec: Double?
    ): TranscriptResult {
        val cleaned = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        return try {
            val obj = json.parseToJsonElement(cleaned).jsonObject
            val transcript = obj["transcript"]?.jsonPrimitive?.content?.trim().orEmpty()
            val segments = obj["segments"]?.jsonArray?.mapNotNull { el ->
                val segObj = el.jsonObject
                val segText = segObj["text"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (segText.isEmpty()) null else TranscriptSegment(
                    startSec = segObj["startSec"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    endSec = segObj["endSec"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    text = segText
                )
            } ?: emptyList()

            val finalText = transcript.ifEmpty {
                segments.joinToString(" ") { it.text }
            }
            val srt = SrtFormatter.buildDetailedMax5WordSrt(
                segments = segments,
                fallbackText = finalText,
                totalAudioDurationSec = totalAudioDurationSec
            )
            TranscriptResult(
                fullText = SrtFormatter.extractPlainTextFromSrt(srt).ifEmpty { finalText },
                srtText = srt,
                segments = segments,
                engineLabel = engineLabel
            )
        } catch (_: Exception) {
            val srt = SrtFormatter.buildDetailedMax5WordSrt(
                segments = emptyList(),
                fallbackText = cleaned,
                totalAudioDurationSec = totalAudioDurationSec
            )
            TranscriptResult(
                fullText = SrtFormatter.extractPlainTextFromSrt(srt).ifEmpty { cleaned },
                srtText = srt,
                segments = emptyList(),
                engineLabel = engineLabel
            )
        }
    }

    private fun parseGeminiError(code: Int, body: String): String {
        return try {
            val errObj: JsonObject = json.parseToJsonElement(body).jsonObject["error"]?.jsonObject
                ?: return "Gemini API gagal (HTTP $code)."
            val message = errObj["message"]?.jsonPrimitive?.content ?: "Kesalahan tidak diketahui"
            "Gemini API ($code): $message"
        } catch (_: Exception) {
            "Gemini API gagal (HTTP $code)."
        }
    }
}
