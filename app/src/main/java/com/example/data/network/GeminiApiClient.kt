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

class GeminiApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun synthesizeDarkPsychologyTts(
        text: String,
        speed: Float
    ): TtsAudioResult = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.geminiApiKey
        require(ApiKeyConfig.isGeminiConfigured) {
            "GEMINI_API_KEY belum diisi. Masukkan API Key Gemini Anda di menu Pengaturan."
        }

        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "Teks tidak boleh kosong." }

        val pacingCue = when {
            speed <= 0.80f -> "Gunakan tempo yang sangat lambat, berat, dan penuh penekanan psikologis."
            speed < 0.95f -> "Gunakan tempo agak lambat, tenang, dan menghipnotis khas dokumenter dark psikologi."
            speed <= 1.08f -> "Gunakan tempo narasi yang tenang, tegas, dan berwibawa."
            else -> "Gunakan tempo yang lebih tajam dan intens namun tetap berwibawa dan jelas."
        }

        val prompt = """
            Bacakan naskah bahasa Indonesia berikut dengan suara laki-laki yang dalam, berat, tenang, misterius, dan sangat natural untuk konten dark psikologi.
            $pacingCue
            Berikan jeda singkat yang dramatis pada tanda koma, titik, dan elipsis (...).
            Hanya bacakan naskah di bawah ini secara persis tanpa menambah kalimat pembuka atau penutup:

            $cleanText
        """.trimIndent()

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

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent")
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
            ?: throw IllegalStateException("Data audio tidak ditemukan pada respons Gemini TTS.")

        val pcmBytes = Base64.decode(encoded, Base64.DEFAULT)
        val rateMatch = Regex("rate=(\\d+)").find(mimeType)
        val sampleRate = rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000

        TtsAudioResult(
            pcmBytes = pcmBytes,
            sampleRate = sampleRate
        )
    }

    suspend fun transcribeAudioIndonesian(
        audioBytes: ByteArray,
        mimeType: String
    ): TranscriptResult = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.geminiApiKey
        require(ApiKeyConfig.isGeminiConfigured) {
            "GEMINI_API_KEY belum diisi. Masukkan API Key Gemini Anda di menu Pengaturan."
        }

        val base64Data = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val normalizedMime = if (mimeType.startsWith("audio/")) mimeType else "audio/mpeg"

        val instruction = """
            Transkripsikan seluruh ucapan bahasa Indonesia dalam audio ini dengan akurasi setinggi mungkin.
            Pertahankan kata asli yang diucapkan (verbatim), perbaiki ejaan sesuai KBBI/EYD bila wajar tanpa mengubah kata, dan berikan tanda baca yang rapi.
            Kembalikan HANYA JSON valid dengan struktur:
            {
              "transcript": "teks transkripsi lengkap",
              "segments": [
                {"startSec": 0.0, "endSec": 4.2, "text": "kalimat segmen pertama"}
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
                put("temperature", 0.1)
                put("responseMimeType", "application/json")
            }
        }.toString()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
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
            ?: throw IllegalStateException("Gemini tidak mengembalikan hasil transkripsi.")

        parseTranscriptJsonPayload(rawText, "Gemini · Flash Audio")
    }

    internal fun parseTranscriptJsonPayload(rawText: String, engineLabel: String): TranscriptResult {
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
            TranscriptResult(
                fullText = finalText,
                srtText = SrtFormatter.buildSrt(segments, finalText),
                segments = segments,
                engineLabel = engineLabel
            )
        } catch (_: Exception) {
            TranscriptResult(
                fullText = cleaned,
                srtText = SrtFormatter.buildSrt(emptyList(), cleaned),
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
