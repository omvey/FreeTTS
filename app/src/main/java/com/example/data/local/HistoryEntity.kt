package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "studio_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String, // "TTS" or "TRANSCRIPT"
    val title: String,
    val contentText: String,
    val srtContent: String? = null,
    val audioFilePath: String? = null,
    val speed: Float = 1.0f,
    val engineUsed: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)
