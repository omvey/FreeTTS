package com.example.data.network

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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

class OpenRouterApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun transcribeAudioIndonesian(
        audioBytes: ByteArray,
        mimeType: String,
        fileName: String,
        useWhisperEndpoint: Boolean
    ): TranscriptResult = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.openRouterApiKey
        require(ApiKeyConfig.isOpenRouterConfigured) {
            "OPENROUTER_API_KEY belum diisi. Masukkan API Key OpenRouter Anda di menu Pengaturan."
        }

        val format = inferAudioFormat(mimeType, fileName)
        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)

        if (useWhisperEndpoint) {
            val whisperAttempt = runCatching {
                callWhisperTranscriptionsEndpoint(apiKey, base64Audio, format)
            }
            if (whisperAttempt.isSuccess) {
                return@withContext whisperAttempt.getOrThrow()
            }
            // Fall back smoothly to OpenRouter multimodal chat if Whisper rejects a specific container format
        }

        callMultimodalChatTranscription(apiKey, base64Audio, format)
    }

    private fun callWhisperTranscriptionsEndpoint(
        apiKey: String,
        base64Audio: String,
        format: String
    ): TranscriptResult {
        val bodyJson = buildJsonObject {
            put("model", "openai/whisper-large-v3")
            put("language", "id")
            put("response_format", "verbose_json")
            putJsonObject("input_audio") {
                put("data", base64Audio)
                put("format", format)
            }
        }.toString()

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/audio/transcriptions")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://kelamsuara.app")
            .header("X-Title", "KelamSuara")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseOpenRouterError(response.code, responseBody))
        }

        val root = json.parseToJsonElement(responseBody).jsonObject
        val text = root["text"]?.jsonPrimitive?.content?.trim().orEmpty()
        val segments = root["segments"]?.jsonArray?.mapNotNull { el ->
            val obj = el.jsonObject
            val segText = obj["text"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (segText.isEmpty()) null else TranscriptSegment(
                startSec = obj["start"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                endSec = obj["end"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                text = segText
            )
        } ?: emptyList()

        if (text.isEmpty() && segments.isEmpty()) {
            throw IllegalStateException("Whisper tidak mengembalikan teks transkrip.")
        }

        val finalText = text.ifEmpty { segments.joinToString(" ") { it.text } }
        return TranscriptResult(
            fullText = finalText,
            srtText = SrtFormatter.buildSrt(segments, finalText),
            segments = segments,
            engineLabel = "OpenRouter · Whisper v3"
        )
    }

    private fun callMultimodalChatTranscription(
        apiKey: String,
        base64Audio: String,
        format: String
    ): TranscriptResult {
        val prompt = """
            Transkripsikan audio bahasa Indonesia ini secara akurat dan verbatim.
            Berikan tanda baca yang rapi dan alami sesuai intonasi pembicara.
            Kembalikan HANYA JSON valid tanpa markdown dengan format:
            {
              "transcript": "seluruh teks hasil transkripsi",
              "segments": [
                {"startSec": 0.0, "endSec": 3.5, "text": "kalimat segmen"}
              ]
            }
        """.trimIndent()

        val bodyJson = buildJsonObject {
            put("model", "google/gemini-2.5-flash")
            put("temperature", 0.1)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject {
                            put("type", "text")
                            put("text", prompt)
                        }
                        addJsonObject {
                            put("type", "input_audio")
                            putJsonObject("input_audio") {
                                put("data", base64Audio)
                                put("format", format)
                            }
                        }
                    }
                }
            }
        }.toString()

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://kelamsuara.app")
            .header("X-Title", "KelamSuara")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseOpenRouterError(response.code, responseBody))
        }

        val root = json.parseToJsonElement(responseBody).jsonObject
        val content = root["choices"]
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")
            ?.jsonObject?.get("content")
            ?.jsonPrimitive?.content
            ?.trim()
            ?: throw IllegalStateException("OpenRouter tidak mengembalikan hasil transkripsi.")

        return parseOpenRouterTranscriptJson(content)
    }

    suspend fun polishDarkPsychologyScript(rawText: String): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.openRouterApiKey
        require(ApiKeyConfig.isOpenRouterConfigured) {
            "OPENROUTER_API_KEY belum diisi. Masukkan API Key OpenRouter Anda di menu Pengaturan."
        }

        val cleanInput = rawText.trim()
        require(cleanInput.isNotEmpty()) { "Tulis atau tempel naskah terlebih dahulu." }

        val systemPrompt = """
            Kamu adalah penulis naskah narasi Dark Psikologi berbahasa Indonesia kelas profesional.
            Ubah dan poles naskah pengguna menjadi monolog bahasa Indonesia yang tajam, misterius, tenang, psikologis, dan memikat untuk dibacakan oleh narator laki-laki bersuara berat.
            Aturan:
            - Pertahankan makna dan pesan inti dari naskah pengguna.
            - Gunakan tanda elipsis (...) dan koma untuk menciptakan jeda dramatis yang natural saat dibacakan TTS.
            - Jangan sertakan judul, tanda kutip pembungkus, emoji, atau instruksi panggung dalam kurung. Kembalikan hanya teks siap baca.
        """.trimIndent()

        val bodyJson = buildJsonObject {
            put("model", "google/gemini-2.5-flash")
            put("temperature", 0.7)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                }
                addJsonObject {
                    put("role", "user")
                    put("content", cleanInput)
                }
            }
        }.toString()

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://kelamsuara.app")
            .header("X-Title", "KelamSuara")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseOpenRouterError(response.code, responseBody))
        }

        val root = json.parseToJsonElement(responseBody).jsonObject
        val polished = root["choices"]
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")
            ?.jsonObject?.get("content")
            ?.jsonPrimitive?.content
            ?.trim()

        if (polished.isNullOrBlank()) {
            throw IllegalStateException("OpenRouter tidak mengembalikan naskah yang dipoles.")
        }
        polished
    }

    private fun parseOpenRouterTranscriptJson(raw: String): TranscriptResult {
        val cleaned = raw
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

            val finalText = transcript.ifEmpty { segments.joinToString(" ") { it.text } }
            TranscriptResult(
                fullText = finalText,
                srtText = SrtFormatter.buildSrt(segments, finalText),
                segments = segments,
                engineLabel = "OpenRouter · Multimodal"
            )
        } catch (_: Exception) {
            TranscriptResult(
                fullText = cleaned,
                srtText = SrtFormatter.buildSrt(emptyList(), cleaned),
                segments = emptyList(),
                engineLabel = "OpenRouter · Multimodal"
            )
        }
    }

    private fun inferAudioFormat(mimeType: String, fileName: String): String {
        val lowerName = fileName.lowercase()
        val lowerMime = mimeType.lowercase()
        return when {
            lowerName.endsWith(".wav") || lowerMime.contains("wav") -> "wav"
            lowerName.endsWith(".mp3") || lowerMime.contains("mpeg") || lowerMime.contains("mp3") -> "mp3"
            lowerName.endsWith(".m4a") || lowerMime.contains("mp4") || lowerMime.contains("m4a") -> "m4a"
            lowerName.endsWith(".ogg") || lowerMime.contains("ogg") -> "ogg"
            lowerName.endsWith(".flac") || lowerMime.contains("flac") -> "flac"
            lowerName.endsWith(".webm") || lowerMime.contains("webm") -> "webm"
            lowerName.endsWith(".aac") || lowerMime.contains("aac") -> "aac"
            else -> "mp3"
        }
    }

    private fun parseOpenRouterError(code: Int, body: String): String {
        return try {
            val errObj = json.parseToJsonElement(body).jsonObject["error"]?.jsonObject
                ?: return "OpenRouter API gagal (HTTP $code)."
            val message = errObj["message"]?.jsonPrimitive?.content ?: "Kesalahan tidak diketahui"
            "OpenRouter API ($code): $message"
        } catch (_: Exception) {
            "OpenRouter API gagal (HTTP $code)."
        }
    }
}
