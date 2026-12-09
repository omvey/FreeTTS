package com.example.audio

import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class AudioPlayerManager(private val scope: CoroutineScope) {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _activeFilePath = MutableStateFlow<String?>(null)
    val activeFilePath: StateFlow<String?> = _activeFilePath.asStateFlow()

    fun togglePlay(filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return

        if (_activeFilePath.value == filePath && mediaPlayer != null) {
            val mp = mediaPlayer ?: return
            if (mp.isPlaying) {
                mp.pause()
                _isPlaying.value = false
                progressJob?.cancel()
            } else {
                mp.start()
                _isPlaying.value = true
                startProgressUpdates()
            }
            return
        }

        stop()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                setOnCompletionListener {
                    _isPlaying.value = false
                    _currentPositionMs.value = 0L
                    progressJob?.cancel()
                    try {
                        seekTo(0)
                    } catch (_: Exception) {
                    }
                }
            }
            mediaPlayer = mp
            _activeFilePath.value = filePath
            _durationMs.value = mp.duration.toLong().coerceAtLeast(1L)
            _currentPositionMs.value = 0L
            mp.start()
            _isPlaying.value = true
            startProgressUpdates()
        } catch (_: Exception) {
            stop()
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = mediaPlayer ?: return
        val dur = _durationMs.value
        if (dur <= 0L) return
        val targetMs = (dur * fraction.coerceIn(0f, 1f)).toInt()
        try {
            mp.seekTo(targetMs)
            _currentPositionMs.value = targetMs.toLong()
        } catch (_: Exception) {
        }
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive && _isPlaying.value) {
                val mp = mediaPlayer
                if (mp != null && mp.isPlaying) {
                    _currentPositionMs.value = mp.currentPosition.toLong()
                }
                delay(80L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _isPlaying.value = false
        _currentPositionMs.value = 0L
        _activeFilePath.value = null
    }
}
