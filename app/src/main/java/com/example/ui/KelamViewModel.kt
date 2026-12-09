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
import com.example.data.local.ApiKeyPreferences
import com.example.data.local.HistoryEntity
import com.example.data.local.KelamDatabase
import com.example.data.network.ApiKeyConfig
import com.example.data.network.GeminiApiClient
import com.example.data.network.OpenRouterApiClient
import com.example.data.network.TranscribeEngine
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
    val script: String
)

data class KelamUiState(
    val scriptText: String = "",
    val selectedSpeed: Float = 0.85f,
    val isGeneratingTts: Boolean = false,
    val isPolishingScript: Boolean = false,
    val generatedMp3Path: String? = null,
    val generatedDurationMs: Long = 0L,
    val waveformBars: List<Float> = List(42) { 0.18f },
    val ttsError: String? = null,
    val selectedEngine: TranscribeEngine = if (ApiKeyConfig.isOpenRouterConfigured) {
        TranscribeEngine.OPENROUTER_WHISPER
    } else {
        TranscribeEngine.GEMINI_DIRECT
    },
    val stagedAudioName: String? = null,
    val stagedAudioMime: String = "audio/wav",
    val stagedAudioSizeKb: Int = 0,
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
            }
        }
    }

    val historyItems: StateFlow<List<HistoryEntity>> = historyDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val presets = listOf(
        DarkPsychPreset(
            title = "Kekuatan Diam",
            script = "Jangan pernah menjelaskan dirimu kepada orang yang sudah memutuskan untuk salah paham. Dalam psikologi gelap... keheningan adalah senjata paling tajam. Ketika kamu berhenti membela diri, mereka kehilangan kendali atas emosimu... dan mulai mempertanyakan diri mereka sendiri."
        ),
        DarkPsychPreset(
            title = "Efek Cermin",
            script = "Manusia secara tidak sadar mencintai dirinya sendiri di dalam diri orang lain. Jika kamu ingin membuat seseorang merasa terikat tanpa menyadarinya... tiru ritme napasnya, ulangi tiga kata terakhirnya dengan tenang, dan biarkan tatapanmu bertahan dua detik lebih lama."
        ),
        DarkPsychPreset(
            title = "Ilusi Pilihan",
            script = "Orang tidak suka merasa dipaksa, tapi mereka sangat mudah diarahkan ketika merasa memilih sendiri. Berikan dua opsi yang keduanya menguntungkanmu... maka pikiran mereka akan sibuk memilih, dan lupa mempertanyakan tujuan sebenarnya."
        )
    )

    fun updateScriptText(text: String) {
        _uiState.update { it.copy(scriptText = text, ttsError = null) }
    }

    fun updateSpeed(speed: Float) {
        val rounded = ((speed * 20f).toInt() / 20f).coerceIn(0.65f, 1.40f)
        _uiState.update { it.copy(selectedSpeed = rounded) }
    }

    fun applyPreset(preset: DarkPsychPreset) {
        _uiState.update { it.copy(scriptText = preset.script, ttsError = null) }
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
        viewModelScope.launch {
            _uiState.update { it.copy(isPolishingScript = true, ttsError = null) }
            runCatching {
                openRouterClient.polishDarkPsychologyScript(current)
            }.onSuccess { polished ->
                _uiState.update {
                    it.copy(
                        scriptText = polished,
                        isPolishingScript = false,
                        snackbarMessage = "Naskah berhasil dipoles dengan gaya Dark Psikologi."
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
        val speed = _uiState.value.selectedSpeed

        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTts = true, ttsError = null) }
            runCatching {
                val ttsResult = geminiClient.synthesizeDarkPsychologyTts(text, speed)
                withContext(Dispatchers.Default) {
                    val stretchedPcm = PcmSpeedProcessor.adjustSpeed(
                        pcmBytes = ttsResult.pcmBytes,
                        sampleRate = ttsResult.sampleRate,
                        speed = speed
                    )
                    val bars = PcmSpeedProcessor.computeWaveformBars(stretchedPcm, barCount = 42)
                    val durationMs = WavUtils.calculateDurationMs(
                        pcmByteCount = stretchedPcm.size,
                        sampleRate = ttsResult.sampleRate
                    )

                    val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                    val fileName = "kelamsuara_${System.currentTimeMillis()}.mp3"
                    val mp3File = File(audioDir, fileName)

                    Mp3Encoder.encodePcmToMp3(
                        pcmBytes = stretchedPcm,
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
                        engineUsed = "Gemini TTS · Arka (${String.format("%.2fx", speed)})",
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

    fun selectTranscribeEngine(engine: TranscribeEngine) {
        _uiState.update { it.copy(selectedEngine = engine, transcriptError = null) }
    }

    fun loadPickedAudioUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ExportHelper.readAudioUri(appContext, uri)
                }
            }.onSuccess { (bytes, mime, name) ->
                if (bytes.size > 18 * 1024 * 1024) {
                    _uiState.update {
                        it.copy(transcriptError = "Ukuran file audio melebihi batas 18 MB.")
                    }
                    return@onSuccess
                }
                stagedAudioBytes = bytes
                _uiState.update {
                    it.copy(
                        stagedAudioName = name,
                        stagedAudioMime = mime,
                        stagedAudioSizeKb = (bytes.size / 1024).coerceAtLeast(1),
                        hasStagedAudio = true,
                        transcriptError = null,
                        snackbarMessage = "Audio siap ditranskripsi: $name"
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
                _uiState.update {
                    it.copy(
                        stagedAudioName = "Rekaman_Mikrofon.wav",
                        stagedAudioMime = "audio/wav",
                        stagedAudioSizeKb = (wavBytes.size / 1024).coerceAtLeast(1),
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
        val fileName = state.stagedAudioName ?: "audio.wav"
        val mimeType = state.stagedAudioMime

        viewModelScope.launch {
            _uiState.update { it.copy(isTranscribing = true, transcriptError = null) }
            runCatching {
                when (state.selectedEngine) {
                    TranscribeEngine.OPENROUTER_WHISPER -> openRouterClient.transcribeAudioIndonesian(
                        audioBytes = bytes,
                        mimeType = mimeType,
                        fileName = fileName,
                        useWhisperEndpoint = true
                    )
                    TranscribeEngine.OPENROUTER_MULTIMODAL -> openRouterClient.transcribeAudioIndonesian(
                        audioBytes = bytes,
                        mimeType = mimeType,
                        fileName = fileName,
                        useWhisperEndpoint = false
                    )
                    TranscribeEngine.GEMINI_DIRECT -> geminiClient.transcribeAudioIndonesian(
                        audioBytes = bytes,
                        mimeType = mimeType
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
                        snackbarMessage = "Transkripsi bahasa Indonesia selesai."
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

    fun updateTranscriptText(newText: String) {
        _uiState.update { it.copy(transcriptText = newText) }
    }

    fun sendTranscriptToTts() {
        val text = _uiState.value.transcriptText.trim()
        if (text.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    scriptText = text,
                    snackbarMessage = "Teks transkrip dikirim ke Studio TTS."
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
