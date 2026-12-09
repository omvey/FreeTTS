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
import okhttp3.MultipartBody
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

    suspend fun fetchAvailableAudioModels(): List<ModelOption> = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.openRouterApiKey
        require(ApiKeyConfig.isOpenRouterConfigured) {
            "OPENROUTER_API_KEY belum diisi. Masukkan API Key OpenRouter Anda di menu Pengaturan."
        }

        val discovered = linkedMapOf<String, ModelOption>()

        // 1. Dedicated STT models endpoint
        runCatching {
            val sttReq = Request.Builder()
                .url("https://openrouter.ai/api/v1/audio/transcriptions/models")
                .header("Authorization", "Bearer $apiKey")
                .header("HTTP-Referer", "https://kelamsuara.app")
                .header("X-Title", "KelamSuara")
                .get()
                .build()
            client.newCall(sttReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: emptyList()
                    for (el in data) {
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                        if (id.isEmpty()) continue
                        val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
                        val desc = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
                        discovered["STT:$id"] = ModelOption(
                            id = id,
                            displayName = name,
                            provider = ModelProvider.OPENROUTER,
                            endpointKind = ModelEndpointKind.OPENROUTER_STT,
                            description = desc
                        )
                    }
                }
            }
        }

        // 2. Multimodal chat models that accept audio input_modalities
        val modelsReq = Request.Builder()
            .url("https://openrouter.ai/api/v1/models")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://kelamsuara.app")
            .header("X-Title", "KelamSuara")
            .get()
            .build()

        client.newCall(modelsReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (discovered.isEmpty()) {
                    throw IllegalStateException(parseOpenRouterError(resp.code, body))
                }
            } else {
                val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: emptyList()
                for (el in data) {
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (id.isEmpty()) continue
                    val arch = obj["architecture"]?.jsonObject
                    val inputModalities = arch?.get("input_modalities")?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.content.lowercase() }
                        ?: emptyList()
                    val outputModalities = arch?.get("output_modalities")?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.content.lowercase() }
                        ?: emptyList()

                    val supportsAudioIn = inputModalities.contains("audio")
                    val isTranscriptionOut = outputModalities.contains("transcription")

                    if (isTranscriptionOut) {
                        val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
                        discovered["STT:$id"] = ModelOption(
                            id = id,
                            displayName = name,
                            provider = ModelProvider.OPENROUTER,
                            endpointKind = ModelEndpointKind.OPENROUTER_STT,
                            description = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
                        )
                    } else if (supportsAudioIn && outputModalities.contains("text")) {
                        val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
                        discovered["CHAT:$id"] = ModelOption(
                            id = id,
                            displayName = name,
                            provider = ModelProvider.OPENROUTER,
                            endpointKind = ModelEndpointKind.OPENROUTER_AUDIO_CHAT,
                            description = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
                        )
                    }
                }
            }
        }

        discovered.values.toList()
    }

    suspend fun fetchAvailableTextModels(): List<ModelOption> = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.openRouterApiKey
        require(ApiKeyConfig.isOpenRouterConfigured) {
            "OPENROUTER_API_KEY belum diisi. Masukkan API Key OpenRouter Anda di menu Pengaturan."
        }

        val req = Request.Builder()
            .url("https://openrouter.ai/api/v1/models")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://kelamsuara.app")
            .header("X-Title", "KelamSuara")
            .get()
            .build()

        val resp = client.newCall(req).execute()
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
            throw IllegalStateException(parseOpenRouterError(resp.code, body))
        }

        val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: emptyList()
        val result = mutableListOf<ModelOption>()
        for (el in data) {
            val obj = el.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (id.isEmpty()) continue
            val arch = obj["architecture"]?.jsonObject
            val outputModalities = arch?.get("output_modalities")?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.content.lowercase() }
                ?: listOf("text")
            if (!outputModalities.contains("text")) continue

            val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
            result += ModelOption(
                id = id,
                displayName = name,
                provider = ModelProvider.OPENROUTER,
                endpointKind = ModelEndpointKind.OPENROUTER_TEXT_CHAT,
                description = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
            )
        }
        result
    }

    suspend fun transcribeAudioIndonesian(
        audioBytes: ByteArray,
        mimeType: String,
        fileName: String,
        model: ModelOption
    ): TranscriptResult = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.openRouterApiKey
        require(ApiKeyConfig.isOpenRouterConfigured) {
            "OPENROUTER_API_KEY belum diisi. Masukkan API Key OpenRouter Anda di menu Pengaturan."
        }

        val format = inferAudioFormat(mimeType, fileName)

        when (model.endpointKind) {
            ModelEndpointKind.OPENROUTER_STT -> {
                val multipartAttempt = runCatching {
                    callSttMultipart(apiKey, audioBytes, format, model.id)
                }
                if (multipartAttempt.isSuccess) {
                    return@withContext multipartAttempt.getOrThrow()
                }
                val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
                callSttJson(apiKey, base64Audio, format, model.id)
            }
            else -> {
                val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
                callMultimodalChatTranscription(apiKey, base64Audio, format, model.id)
            }
        }
    }

    private fun callSttMultipart(
        apiKey: String,
        audioBytes: ByteArray,
        format: String,
        modelId: String
    ): TranscriptResult {
        val partMediaType = when (format) {
            "wav" -> "audio/wav"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "webm" -> "audio/webm"
            else -> "audio/mpeg"
        }.toMediaType()

        val multipartBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", modelId)
            .addFormDataPart("language", "id")
            .addFormDataPart(
                "file",
                "audio.$format",
                audioBytes.toRequestBody(partMediaType)
            )
            .build()

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/audio/transcriptions")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://kelamsuara.app")
            .header("X-Title", "KelamSuara")
            .post(multipartBody)
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IllegalStateException(parseOpenRouterError(response.code, responseBody))
        }

        return parseSttResponse(responseBody, modelId)
    }

    private fun callSttJson(
        apiKey: String,
        base64Audio: String,
        format: String,
        modelId: String
    ): TranscriptResult {
        val bodyJson = buildJsonObject {
            put("model", modelId)
            put("language", "id")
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

        return parseSttResponse(responseBody, modelId)
    }

    private fun parseSttResponse(responseBody: String, modelId: String): TranscriptResult {
        val trimmed = responseBody.trim()
        if (!trimmed.startsWith("{")) {
            return TranscriptResult(
                fullText = trimmed,
                srtText = SrtFormatter.buildSrt(emptyList(), trimmed),
                segments = emptyList(),
                engineLabel = "OpenRouter · $modelId"
            )
        }

        val root = json.parseToJsonElement(trimmed).jsonObject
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

        val finalText = text.ifEmpty { segments.joinToString(" ") { it.text } }
        if (finalText.isEmpty()) {
            throw IllegalStateException("Model $modelId tidak mengembalikan teks transkrip.")
        }

        return TranscriptResult(
            fullText = finalText,
            srtText = SrtFormatter.buildSrt(segments, finalText),
            segments = segments,
            engineLabel = "OpenRouter · $modelId"
        )
    }

    private fun callMultimodalChatTranscription(
        apiKey: String,
        base64Audio: String,
        format: String,
        modelId: String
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
            put("model", modelId)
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
            ?: throw IllegalStateException("Model $modelId tidak mengembalikan hasil transkripsi.")

        return parseOpenRouterTranscriptJson(content, modelId)
    }

    suspend fun polishDarkPsychologyScript(
        rawText: String,
        modelId: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = ApiKeyConfig.openRouterApiKey
        require(ApiKeyConfig.isOpenRouterConfigured) {
            "OPENROUTER_API_KEY belum diisi. Masukkan API Key OpenRouter Anda di menu Pengaturan."
        }
        require(modelId.isNotBlank()) {
            "Pilih model OpenRouter untuk memoles naskah terlebih dahulu."
        }

        val cleanInput = rawText.trim()
        require(cleanInput.isNotEmpty()) { "Tulis atau tempel naskah terlebih dahulu." }

        val systemPrompt = """
            Kamu adalah penulis naskah narasi Dark Psikologi berbahasa Indonesia kelas profesional.
            Ubah dan poles naskah pengguna menjadi monolog bahasa Indonesia yang analitis, tajam, tenang, sedikit misterius, tanpa drama berlebihan, dan pas dibacakan oleh narator laki-laki awal 30-an bersuara dalam.
            Aturan:
            - Pertahankan makna dan pesan inti dari naskah pengguna.
            - Gunakan tanda elipsis (...) dan koma secara halus untuk micro-pause sebelum kata kunci penting.
            - Jangan sertakan judul, tanda kutip pembungkus, emoji, atau instruksi panggung dalam kurung. Kembalikan hanya teks siap baca.
        """.trimIndent()

        val bodyJson = buildJsonObject {
            put("model", modelId)
            put("temperature", 0.65)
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
            throw IllegalStateException("Model $modelId tidak mengembalikan naskah yang dipoles.")
        }
        polished
    }

    private fun parseOpenRouterTranscriptJson(raw: String, modelId: String): TranscriptResult {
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
                engineLabel = "OpenRouter · $modelId"
            )
        } catch (_: Exception) {
            TranscriptResult(
                fullText = cleaned,
                srtText = SrtFormatter.buildSrt(emptyList(), cleaned),
                segments = emptyList(),
                engineLabel = "OpenRouter · $modelId"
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
