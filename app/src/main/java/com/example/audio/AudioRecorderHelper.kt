package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

class AudioRecorderHelper {
    companion object {
        const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val pcmStream = ByteArrayOutputStream()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(scope: CoroutineScope) {
        if (_isRecording.value) return

        val minBufSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
            .coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            minBufSize * 2
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("Mikrofon tidak dapat diinisialisasi.")
        }

        pcmStream.reset()
        audioRecord = recorder
        recorder.startRecording()
        _isRecording.value = true
        val startTime = System.currentTimeMillis()

        recordingJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(minBufSize)
            while (isActive && _isRecording.value) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    synchronized(pcmStream) {
                        pcmStream.write(buffer, 0, read)
                    }
                    var peak = 0
                    var i = 0
                    while (i + 1 < read) {
                        val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
                        val absVal = abs(sample.toShort().toInt())
                        if (absVal > peak) peak = absVal
                        i += 2
                    }
                    _amplitude.value = (peak / 32767f).coerceIn(0.05f, 1f)
                    _elapsedMs.value = System.currentTimeMillis() - startTime
                }
            }
        }
    }

    fun stopAndSaveWav(outputWavFile: File): File {
        _isRecording.value = false
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        recordingJob?.cancel()
        recordingJob = null
        _amplitude.value = 0f

        val bytes = synchronized(pcmStream) { pcmStream.toByteArray() }
        WavUtils.writeWavFile(
            pcmBytes = bytes,
            sampleRate = SAMPLE_RATE,
            channels = 1,
            bitsPerSample = 16,
            targetFile = outputWavFile
        )
        return outputWavFile
    }

    fun release() {
        _isRecording.value = false
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        recordingJob?.cancel()
    }
}
