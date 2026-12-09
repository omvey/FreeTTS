package com.example

import com.example.audio.Mp3Encoder
import com.example.audio.PcmSpeedProcessor
import com.example.data.network.SrtFormatter
import com.example.data.network.TranscriptSegment
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class AudioPipelineTest {

    @Test
    fun `speed processor and mp3 encoder produce valid mp3 output`() {
        val sampleRate = 24000
        val totalSamples = sampleRate // 1 second of 220Hz tone
        val pcmBuffer = ByteBuffer.allocate(totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val sample = (sin(2.0 * PI * 220.0 * i / sampleRate) * 12000.0).toInt().toShort()
            pcmBuffer.putShort(sample)
        }
        val pcmBytes = pcmBuffer.array()

        val slowedPcm = PcmSpeedProcessor.adjustSpeed(pcmBytes, sampleRate, 0.85f)
        assertTrue("Slowed PCM should be longer than original", slowedPcm.size > pcmBytes.size)

        val tempDir = createTempDirCompat("kelamsuara_test")
        val mp3File = File(tempDir, "test_out.mp3")
        try {
            Mp3Encoder.encodePcmToMp3(slowedPcm, sampleRate, mp3File, tempDir)
            assertTrue("MP3 file must exist", mp3File.exists())
            assertTrue("MP3 file must be non-empty", mp3File.length() > 1000L)

            val header = mp3File.inputStream().use { ins ->
                ByteArray(3).also { ins.read(it) }
            }
            val isMp3Sync = (header[0].toInt() and 0xFF) == 0xFF &&
                ((header[1].toInt() and 0xE0) == 0xE0)
            val isId3 = String(header, Charsets.US_ASCII) == "ID3"
            assertTrue("Output must have valid MP3 frame sync or ID3 tag", isMp3Sync || isId3)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `srt formatter outputs valid subtitle blocks`() {
        val srt = SrtFormatter.buildSrt(
            segments = listOf(
                TranscriptSegment(0.0, 2.5, "Keheningan adalah senjata."),
                TranscriptSegment(2.5, 5.2, "Amati reaksi mereka.")
            ),
            fallbackText = ""
        )
        assertTrue(srt.contains("00:00:00,000 --> 00:00:02,500"))
        assertTrue(srt.contains("00:00:02,500 --> 00:00:05,200"))
    }

    private fun createTempDirCompat(prefix: String): File {
        return java.nio.file.Files.createTempDirectory(prefix).toFile()
    }
}
