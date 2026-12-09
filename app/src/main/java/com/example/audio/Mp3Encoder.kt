package com.example.audio

import de.sciss.jump3r.lowlevel.LameEncoder
import java.io.File
import java.io.FileOutputStream
import javax.sound.sampled.AudioFormat

/**
 * Encodes 16-bit mono PCM audio into a standard MP3 file using pure-Java LAME (jump3r).
 */
object Mp3Encoder {

    fun encodePcmToMp3(
        pcmBytes: ByteArray,
        sampleRate: Int,
        outputMp3File: File,
        @Suppress("UNUSED_PARAMETER") tempDir: File
    ) {
        outputMp3File.parentFile?.mkdirs()

        val sourceFormat = AudioFormat(
            sampleRate.toFloat(),
            16,
            1,
            true,
            false
        )

        val encoder = LameEncoder(
            sourceFormat,
            128,
            LameEncoder.CHANNEL_MODE_MONO,
            LameEncoder.QUALITY_HIGH,
            false
        )

        try {
            val pcmChunkSize = encoder.pcmBufferSize.coerceAtLeast(4096)
            val mp3Buffer = ByteArray(encoder.getMP3BufferSize().coerceAtLeast(pcmChunkSize * 2 + 7200))

            val safeByteLength = pcmBytes.size and -2
            FileOutputStream(outputMp3File).use { fos ->
                var offset = 0
                while (offset < safeByteLength) {
                    val bytesToEncode = minOf(pcmChunkSize, safeByteLength - offset) and -2
                    if (bytesToEncode <= 0) break
                    val encoded = encoder.encodeBuffer(pcmBytes, offset, bytesToEncode, mp3Buffer)
                    if (encoded > 0) {
                        fos.write(mp3Buffer, 0, encoded)
                    }
                    offset += bytesToEncode
                }

                val flushed = encoder.encodeFinish(mp3Buffer)
                if (flushed > 0) {
                    fos.write(mp3Buffer, 0, flushed)
                }
            }

            if (!outputMp3File.exists() || outputMp3File.length() == 0L) {
                throw IllegalStateException("Gagal menghasilkan file MP3.")
            }
        } finally {
            encoder.close()
        }
    }
}
