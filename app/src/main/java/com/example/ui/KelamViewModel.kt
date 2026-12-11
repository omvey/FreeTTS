package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlayerManager
import com.example.audio.AudioRecorderHelper
import com.example.audio.ExportHelper
import com.example.audio.Mp3Encoder
import com.example.audio.PcmSpeedProcessor
import com.example.audio.WavUtils
import com.example.data.VoiceStylePreset
import com.example.data.local.ApiKeyPreferences
import com.example.data.local.HistoryEntity
import com.example.data.local.KelamDatabase
import com.example.data.network.ApiKeyConfig
import com.example.data.network.GeminiApiClient
import com.example.data.network.ModelOption
import com.example.data.network.ModelProvider
import com.example.data.network.OpenRouterApiClient
import com.example.data.network.SrtFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class HistoryFilter(val label: String) {
    ALL("Semua"),
    TTS("Audio TTS"),
    TRANSCRIPT("Transkrip")
}

data class DarkPsychPreset(
    val title: String,
    val script: String,
    val voicePreset: VoiceStylePreset = VoiceStylePreset.default()
)

data class KelamUiState(
    val scriptText: String = "",
    val selectedSpeed: Float = 1.0f,
    val selectedVoicePreset: VoiceStylePreset = VoiceStylePreset.default(),
    val availableTtsModels: List<ModelOption> = emptyList(),
    val selectedTtsModel: ModelOption? = null,
    val isLoadingTtsModels: Boolean = false,
    val availablePolishModels: List<ModelOption> = emptyList(),
    val selectedPolishModel: ModelOption? = null,
    val isLoadingPolishModels: Boolean = false,
    val isGeneratingTts: Boolean = false,
    val isPolishingScript: Boolean = false,
    val generatedMp3Path: String? = null,
    val generatedDurationMs: Long = 0L,
    val waveformBars: List<Float> = List(42) { 0.18f },
    val ttsError: String? = null,
    val selectedTranscribeProvider: ModelProvider = ModelProvider.OPENROUTER,
    val availableOpenRouterAudioModels: List<ModelOption> = emptyList(),
    val availableGeminiAudioModels: List<ModelOption> = emptyList(),
    val selectedTranscribeModel: ModelOption? = null,
    val isLoadingTranscribeModels: Boolean = false,
    val stagedAudioName: String? = null,
    val stagedAudioMime: String = "audio/wav",
    val stagedAudioSizeKb: Int = 0,
    val stagedAudioDurationSec: Double? = null,
    val hasStagedAudio: Boolean = false,
    val isTranscribing: Boolean = false,
    val transcriptText: String = "",
    val transcriptSrt: String = "",
    val transcriptEngineUsed: String = "",
    val transcriptError: String? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val savedGeminiKey: String = "",
    val savedOpenRouterKey: String = "",
    val isGeminiConfigured: Boolean = ApiKeyConfig.isGeminiConfigured,
    val isOpenRouterConfigured: Boolean = ApiKeyConfig.isOpenRouterConfigured,
    val snackbarMessage: String? = null
)

class KelamViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val historyDao = KelamDatabase.getInstance(appContext).historyDao()
    private val apiKeyPrefs = ApiKeyPreferences(appContext)
    private val geminiClient = GeminiApiClient()
    private val openRouterClient = OpenRouterApiClient()

    val playerManager = AudioPlayerManager(viewModelScope)
    val recorderHelper = AudioRecorderHelper()

    private var stagedAudioBytes: ByteArray? = null

    private val _uiState = MutableStateFlow(KelamUiState())
    val uiState: StateFlow<KelamUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            apiKeyPrefs.keysFlow.collect { stored ->
                _uiState.update {
                    it.copy(
                        savedGeminiKey = stored.geminiKey,
                        savedOpenRouterKey = stored.openRouterKey,
                        isGeminiConfigured = ApiKeyConfig.isGeminiConfigured,
                        isOpenRouterConfigured = ApiKeyConfig.isOpenRouterConfigured
                    )
                }
                if (ApiKeyConfig.isGeminiConfigured && _uiState.value.availableTtsModels.isEmpty()) {
                    loadGeminiModels(silentOnEmpty = true)
                }
                if (ApiKeyConfig.isOpenRouterConfigured && _uiState.value.availableOpenRouterAudioModels.isEmpty()) {
                    loadOpenRouterAudioModels(silentOnEmpty = true)
                }
            }
        }
    }

    val historyItems: StateFlow<List<HistoryEntity>> = historyDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val voicePresets: List<VoiceStylePreset> = VoiceStylePreset.entries

    val presets = listOf(
        DarkPsychPreset(
            title = "Sosmed · Akrab",
            voicePreset = VoiceStylePreset.AKRAB,
            script = "Pernah nggak sih kamu ngerasa udah ngomong baik-baik, tapi orang lain tetap salah tangkap? Sebenarnya, cara kita ngasih jeda sebelum menjawab itu jauh lebih berpengaruh dari panjangnya penjelasan. Coba deh mulai hari ini... dengerin dulu dua detik sebelum membalas."
        ),
        DarkPsychPreset(
            title = "Sosmed · Hangat",
            voicePreset = VoiceStylePreset.HANGAT,
            script = "Kalau hari ini langkahmu terasa lebih lambat dari orang lain... nggak apa-apa. Tidak semua proses harus terlihat ramai untuk tetap bermakna. Kadang, ketenangan yang sedang kamu jaga hari ini justru sedang menyiapkan versi dirimu yang jauh lebih kuat."
        ),
        DarkPsychPreset(
            title = "Sosmed · Misterius",
            voicePreset = VoiceStylePreset.MISTERIUS,
            script = "Jangan pernah menjelaskan dirimu kepada orang yang sudah memutuskan untuk salah paham. Dalam psikologi gelap... keheningan adalah instrumen kendali yang paling tajam. Saat kamu berhenti membela diri, mereka kehilangan akses atas emosimu."
        ),
        DarkPsychPreset(
            title = "Sosmed · Informatif",
            voicePreset = VoiceStylePreset.INFORMATIF,
            script = "Tahukah kamu kenapa otak manusia lebih mudah mengingat informasi dalam kelompok kecil? Dalam psikologi kognitif, teknik ini disebut chunking. Dengan memecah pesan menjadi tiga poin singkat, audiens akan jauh lebih fokus dan tidak cepat lelah menyimak."
        ),
        DarkPsychPreset(
            title = "Ilusi Pilihan",
            voicePreset = VoiceStylePreset.ANALITIS,
            script = "Orang selalu menolak merasa dipaksa, tetapi mereka sangat mudah diarahkan saat merasa memegang kendali. Berikan dua opsi yang sama-sama menguntungkan posisimu... maka pikiran analitis mereka akan sibuk membandingkan, dan lupa menanyakan motif aslimu."
        )
    )

    fun updateScriptText(text: String) {
        _uiState.update { it.copy(scriptText = text, ttsError = null) }
    }

    fun updateSpeed(speed: Float) {
        val rounded = ((speed * 20f).toInt() / 20f).coerceIn(0.65f, 1.40f)
        _uiState.update { it.copy(selectedSpeed = rounded) }
    }

    fun selectVoicePreset(preset: VoiceStylePreset) {
        _uiState.update { it.copy(selectedVoicePreset = preset, ttsError = null) }
    }

    fun applyPreset(preset: DarkPsychPreset) {
        _uiState.update {
            it.copy(
                scriptText = preset.script,
                selectedVoicePreset = preset.voicePreset,
                ttsError = null
            )
        }
    }

    fun selectTtsModel(model: ModelOption) {
        _uiState.update { it.copy(selectedTtsModel = model, ttsError = null) }
    }

    fun selectPolishModel(model: ModelOption) {
        _uiState.update { it.copy(selectedPolishModel = model, ttsError = null) }
    }

    fun selectTranscribeProvider(provider: ModelProvider) {
        _uiState.update { state ->
            val currentSel = state.selectedTranscribeModel
            val keepSelection = if (currentSel?.provider == provider) currentSel else null
            state.copy(
                selectedTranscribeProvider = provider,
                selectedTranscribeModel = keepSelection,
                transcriptError = null
            )
        }
        when (provider) {
            ModelProvider.OPENROUTER -> {
                if (_uiState.value.availableOpenRouterAudioModels.isEmpty() && ApiKeyConfig.isOpenRouterConfigured) {
                    loadOpenRouterAudioModels(silentOnEmpty = false)
                }
            }
            ModelProvider.GEMINI -> {
                if (_uiState.value.availableGeminiAudioModels.isEmpty() && ApiKeyConfig.isGeminiConfigured) {
                    loadGeminiModels(silentOnEmpty = false)
                }
            }
        }
    }

    fun selectTranscribeModel(model: ModelOption) {
        _uiState.update { it.copy(selectedTranscribeModel = model, transcriptError = null) }
    }

    fun loadGeminiModels(silentOnEmpty: Boolean = false) {
        if (!ApiKeyConfig.isGeminiConfigured) {
            if (!silentOnEmpty) {
                _uiState.update {
                    it.copy(
                        ttsError = "GEMINI_API_KEY belum diisi. Atur di Pengaturan terlebih dahulu.",
                        transcriptError = "GEMINI_API_KEY belum diisi. Atur di Pengaturan terlebih dahulu."
                    )
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingTtsModels = true,
                    isLoadingTranscribeModels = it.selectedTranscribeProvider == ModelProvider.GEMINI
                )
            }
            runCatching {
                geminiClient.fetchAvailableModels()
            }.onSuccess { catalog ->
                _uiState.update { state ->
                    val validTts = state.selectedTtsModel?.takeIf { sel ->
                        catalog.ttsModels.any { it.id == sel.id }
                    }
                    val validAudio = if (state.selectedTranscribeModel?.provider == ModelProvider.GEMINI) {
                        state.selectedTranscribeModel.takeIf { sel ->
                            catalog.audioTranscribeModels.any { it.id == sel.id }
                        }
                    } else state.selectedTranscribeModel

                    state.copy(
                        availableTtsModels = catalog.ttsModels,
                        availableGeminiAudioModels = catalog.audioTranscribeModels,
                        selectedTtsModel = validTts,
                        selectedTranscribeModel = validAudio,
                        isLoadingTtsModels = false,
                        isLoadingTranscribeModels = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingTtsModels = false,
                        isLoadingTranscribeModels = false,
                        ttsError = if (silentOnEmpty) it.ttsError else (err.message ?: "Gagal memuat daftar model Gemini.")
                    )
                }
            }
        }
    }

    fun loadOpenRouterAudioModels(silentOnEmpty: Boolean = false) {
        if (!ApiKeyConfig.isOpenRouterConfigured) {
            if (!silentOnEmpty) {
                _uiState.update {
                    it.copy(transcriptError = "OPENROUTER_API_KEY belum diisi. Atur di Pengaturan terlebih dahulu.")
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTranscribeModels = true, transcriptError = null) }
            runCatching {
                openRouterClient.fetchAvailableAudioModels()
            }.onSuccess { models ->
                _uiState.update { state ->
                    val validSelection = if (state.selectedTranscribeModel?.provider == ModelProvider.OPENROUTER) {
                        state.selectedTranscribeModel.takeIf { sel ->
                            models.any { it.id == sel.id && it.endpointKind == sel.endpointKind }
                        }
                    } else state.selectedTranscribeModel

                    state.copy(
                        availableOpenRouterAudioModels = models,
                        selectedTranscribeModel = validSelection,
                        isLoadingTranscribeModels = false,
                        transcriptError = if (models.isEmpty() && !silentOnEmpty) {
                            "Tidak ada model audio OpenRouter yang ditemukan."
                        } else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingTranscribeModels = false,
                        transcriptError = if (silentOnEmpty) it.transcriptError else (err.message ?: "Gagal memuat daftar model OpenRouter.")
                    )
                }
            }
        }
    }

    fun loadOpenRouterPolishModels() {
        if (!ApiKeyConfig.isOpenRouterConfigured) {
            _uiState.update {
                it.copy(ttsError = "OPENROUTER_API_KEY belum diisi. Atur di Pengaturan terlebih dahulu.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPolishModels = true, ttsError = null) }
            runCatching {
                openRouterClient.fetchAvailableTextModels()
            }.onSuccess { models ->
                _uiState.update { state ->
                    val validSel = state.selectedPolishModel?.takeIf { sel ->
                        models.any { it.id == sel.id }
                    }
                    state.copy(
                        availablePolishModels = models,
                        selectedPolishModel = validSel,
                        isLoadingPolishModels = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingPolishModels = false,
                        ttsError = err.message ?: "Gagal memuat daftar model OpenRouter."
                    )
                }
            }
        }
    }

    fun clearTtsError() {
        _uiState.update { it.copy(ttsError = null) }
    }

    fun clearTranscriptError() {
        _uiState.update { it.copy(transcriptError = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun saveApiKeys(geminiKey: String, openRouterKey: String) {
        viewModelScope.launch {
            apiKeyPrefs.saveKeys(geminiKey, openRouterKey)
            _uiState.update {
                it.copy(
                    savedGeminiKey = geminiKey.trim(),
                    savedOpenRouterKey = openRouterKey.trim(),
                    isGeminiConfigured = ApiKeyConfig.isGeminiConfigured,
                    isOpenRouterConfigured = ApiKeyConfig.isOpenRouterConfigured,
                    ttsError = null,
                    transcriptError = null,
                    snackbarMessage = "API Key berhasil disimpan di perangkat."
                )
            }
            if (ApiKeyConfig.isGeminiConfigured) loadGeminiModels(silentOnEmpty = true)
            if (ApiKeyConfig.isOpenRouterConfigured) loadOpenRouterAudioModels(silentOnEmpty = true)
        }
    }

    fun clearSavedApiKeys() {
        viewModelScope.launch {
            apiKeyPrefs.clearKeys()
            _uiState.update {
                it.copy(
                    savedGeminiKey = "",
                    savedOpenRouterKey = "",
                    isGeminiConfigured = ApiKeyConfig.isGeminiConfigured,
                    isOpenRouterConfigured = ApiKeyConfig.isOpenRouterConfigured,
                    snackbarMessage = "API Key manual dihapus."
                )
            }
        }
    }

    fun polishScriptWithOpenRouter() {
        val current = _uiState.value.scriptText.trim()
        if (current.isEmpty()) {
            _uiState.update { it.copy(ttsError = "Tulis ide atau naskah terlebih dahulu sebelum dipoles.") }
            return
        }
        val model = _uiState.value.selectedPolishModel
        if (model == null) {
            _uiState.update { it.copy(ttsError = "Pilih model OpenRouter untuk Poles Gaya terlebih dahulu.") }
            return
        }
        val voicePreset = _uiState.value.selectedVoicePreset
        viewModelScope.launch {
            _uiState.update { it.copy(isPolishingScript = true, ttsError = null) }
            runCatching {
                openRouterClient.polishDarkPsychologyScript(current, model.id, voicePreset)
            }.onSuccess { polished ->
                _uiState.update {
                    it.copy(
                        scriptText = polished,
                        isPolishingScript = false,
                        snackbarMessage = "Naskah dipoles gaya ${voicePreset.label} via ${model.displayName}."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPolishingScript = false,
                        ttsError = err.message ?: "Gagal memoles naskah via OpenRouter."
                    )
                }
            }
        }
    }

    fun generateSpeech() {
        val text = _uiState.value.scriptText.trim()
        if (text.isEmpty()) {
            _uiState.update { it.copy(ttsError = "Masukkan teks bahasa Indonesia terlebih dahulu.") }
            return
        }
        val model = _uiState.value.selectedTtsModel
        if (model == null) {
            _uiState.update { it.copy(ttsError = "Pilih model TTS Gemini yang tersedia terlebih dahulu.") }
            return
        }
        val speed = _uiState.value.selectedSpeed
        val voicePreset = _uiState.value.selectedVoicePreset

        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTts = true, ttsError = null) }
            runCatching {
                val ttsResult = geminiClient.synthesizeDarkPsychologyTts(text, model.id, speed, voicePreset)
                withContext(Dispatchers.Default) {
                    val cleanedPcm = PcmSpeedProcessor.cleanTtsPcmTail(
                        pcmBytes = ttsResult.pcmBytes,
                        sampleRate = ttsResult.sampleRate
                    )
                    val stretchedPcm = PcmSpeedProcessor.adjustSpeed(
                        pcmBytes = cleanedPcm,
                        sampleRate = ttsResult.sampleRate,
                        speed = speed
                    )
                    val finalPcm = PcmSpeedProcessor.finalizePcmForMp3(
                        pcmBytes = stretchedPcm,
                        sampleRate = ttsResult.sampleRate
                    )
                    val bars = PcmSpeedProcessor.computeWaveformBars(finalPcm, barCount = 42)
                    val durationMs = WavUtils.calculateDurationMs(
                        pcmByteCount = finalPcm.size,
                        sampleRate = ttsResult.sampleRate
                    )

                    val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                    val fileName = "kelamsuara_${System.currentTimeMillis()}.mp3"
                    val mp3File = File(audioDir, fileName)

                    Mp3Encoder.encodePcmToMp3(
                        pcmBytes = finalPcm,
                        sampleRate = ttsResult.sampleRate,
                        outputMp3File = mp3File,
                        tempDir = appContext.cacheDir
                    )

                    Triple(mp3File.absolutePath, durationMs, bars)
                }
            }.onSuccess { (mp3Path, durationMs, bars) ->
                val titleSnippet = text.replace(Regex("\\s+"), " ").take(48)
                historyDao.insert(
                    HistoryEntity(
                        type = "TTS",
                        title = titleSnippet,
                        contentText = text,
                        audioFilePath = mp3Path,
                        speed = speed,
                        engineUsed = "${model.id} · Arka · ${voicePreset.label} (${String.format("%.2fx", speed)})",
                        durationMs = durationMs
                    )
                )
                _uiState.update {
                    it.copy(
                        isGeneratingTts = false,
                        generatedMp3Path = mp3Path,
                        generatedDurationMs = durationMs,
                        waveformBars = bars,
                        snackbarMessage = "Audio MP3 berhasil dibuat."
                    )
                }
                playerManager.togglePlay(mp3Path)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingTts = false,
                        ttsError = err.message ?: "Gagal menghasilkan suara."
                    )
                }
            }
        }
    }

    fun loadPickedAudioUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ExportHelper.readAudioUri(appContext, uri)
                }
            }.onSuccess { picked ->
                if (picked.bytes.size > 18 * 1024 * 1024) {
                    _uiState.update {
                        it.copy(transcriptError = "Ukuran file audio melebihi batas 18 MB.")
                    }
                    return@onSuccess
                }
                stagedAudioBytes = picked.bytes
                _uiState.update {
                    it.copy(
                        stagedAudioName = picked.fileName,
                        stagedAudioMime = picked.mimeType,
                        stagedAudioSizeKb = (picked.bytes.size / 1024).coerceAtLeast(1),
                        stagedAudioDurationSec = picked.durationSec,
                        hasStagedAudio = true,
                        transcriptError = null,
                        snackbarMessage = "Audio siap ditranskripsi: ${picked.fileName}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(transcriptError = err.message ?: "Gagal membaca file audio.")
                }
            }
        }
    }

    fun startVoiceRecording() {
        runCatching {
            recorderHelper.startRecording(viewModelScope)
        }.onFailure { err ->
            _uiState.update {
                it.copy(transcriptError = err.message ?: "Gagal memulai perekaman mikrofon.")
            }
        }
    }

    fun stopVoiceRecording() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val recFile = File(appContext.cacheDir, "recorded_${System.currentTimeMillis()}.wav")
                    recorderHelper.stopAndSaveWav(recFile)
                    val bytes = recFile.readBytes()
                    recFile.delete()
                    bytes
                }
            }.onSuccess { wavBytes ->
                if (wavBytes.size <= 44) {
                    _uiState.update { it.copy(transcriptError = "Rekaman suara terlalu singkat atau kosong.") }
                    return@onSuccess
                }
                stagedAudioBytes = wavBytes
                val recordedDurSec = WavUtils.calculateDurationMs(
                    pcmByteCount = (wavBytes.size - 44).coerceAtLeast(0),
                    sampleRate = AudioRecorderHelper.SAMPLE_RATE
                ) / 1000.0
                _uiState.update {
                    it.copy(
                        stagedAudioName = "Rekaman_Mikrofon.wav",
                        stagedAudioMime = "audio/wav",
                        stagedAudioSizeKb = (wavBytes.size / 1024).coerceAtLeast(1),
                        stagedAudioDurationSec = recordedDurSec,
                        hasStagedAudio = true,
                        transcriptError = null,
                        snackbarMessage = "Rekaman selesai dan siap ditranskripsi."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(transcriptError = err.message ?: "Gagal menyimpan rekaman audio.")
                }
            }
        }
    }

    fun transcribeAudio() {
        val bytes = stagedAudioBytes
        if (bytes == null || bytes.isEmpty()) {
            _uiState.update { it.copy(transcriptError = "Pilih file audio atau rekam suara terlebih dahulu.") }
            return
        }
        val state = _uiState.value
        val selectedModel = state.selectedTranscribeModel
        if (selectedModel == null) {
            _uiState.update { it.copy(transcriptError = "Pilih model transkripsi yang tersedia terlebih dahulu.") }
            return
        }

        val fileName = state.stagedAudioName ?: "audio.wav"
        val mimeType = state.stagedAudioMime

        viewModelScope.launch {
            _uiState.update { it.copy(isTranscribing = true, transcriptError = null) }
            runCatching {
                when (selectedModel.provider) {
                    ModelProvider.OPENROUTER -> openRouterClient.transcribeAudioIndonesian(
                        audioBytes = bytes,
                        mimeType = mimeType,
                        fileName = fileName,
                        model = selectedModel,
                        totalAudioDurationSec = state.stagedAudioDurationSec
                    )
                    ModelProvider.GEMINI -> geminiClient.transcribeAudioIndonesian(
                        audioBytes = bytes,
                        mimeType = mimeType,
                        fileName = fileName,
                        modelId = selectedModel.id,
                        totalAudioDurationSec = state.stagedAudioDurationSec
                    )
                }
            }.onSuccess { result ->
                historyDao.insert(
                    HistoryEntity(
                        type = "TRANSCRIPT",
                        title = fileName,
                        contentText = result.fullText,
                        srtContent = result.srtText,
                        engineUsed = result.engineLabel
                    )
                )
                _uiState.update {
                    it.copy(
                        isTranscribing = false,
                        transcriptText = result.fullText,
                        transcriptSrt = result.srtText,
                        transcriptEngineUsed = result.engineLabel,
                        snackbarMessage = "SRT detail bahasa Indonesia selesai dibuat."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTranscribing = false,
                        transcriptError = err.message ?: "Gagal melakukan transkripsi audio."
                    )
                }
            }
        }
    }

    fun updateTranscriptSrt(newSrt: String) {
        _uiState.update {
            it.copy(
                transcriptSrt = newSrt,
                transcriptText = SrtFormatter.extractPlainTextFromSrt(newSrt)
            )
        }
    }

    fun sendTranscriptToTts() {
        val plain = SrtFormatter.extractPlainTextFromSrt(_uiState.value.transcriptSrt)
            .ifEmpty { _uiState.value.transcriptText.trim() }
        if (plain.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    scriptText = plain,
                    snackbarMessage = "Naskah dari SRT dikirim ke Studio TTS."
                )
            }
        }
    }

    fun exportCurrentMp3ToUri(uri: Uri, overridePath: String? = null) {
        val path = overridePath ?: _uiState.value.generatedMp3Path
        if (path == null) {
            showMessage("Belum ada file MP3 untuk diekspor.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = ExportHelper.writeFileToUri(appContext, File(path), uri)
            withContext(Dispatchers.Main) {
                result.onSuccess {
                    showMessage("File MP3 berhasil disimpan.")
                }.onFailure { err ->
                    showMessage(err.message ?: "Gagal mengekspor MP3.")
                }
            }
        }
    }

    fun exportTextToUri(uri: Uri, content: String, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = ExportHelper.writeTextToUri(appContext, content, uri)
            withContext(Dispatchers.Main) {
                result.onSuccess {
                    showMessage("$label berhasil diunduh.")
                }.onFailure { err ->
                    showMessage(err.message ?: "Gagal mengunduh $label.")
                }
            }
        }
    }

    fun updateHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun loadHistoryAudioIntoPlayer(item: HistoryEntity) {
        val path = item.audioFilePath ?: return
        if (!File(path).exists()) {
            showMessage("File audio lokal sudah tidak tersedia.")
            return
        }
        playerManager.togglePlay(path)
    }

    fun deleteHistoryItem(item: HistoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            item.audioFilePath?.let { path ->
                val f = File(path)
                if (f.exists()) f.delete()
            }
            historyDao.deleteById(item.id)
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.stop()
        recorderHelper.release()
    }
}
