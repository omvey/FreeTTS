package com.example

import com.example.audio.Mp3Encoder
import com.example.audio.PcmSpeedProcessor
import com.example.data.VoiceStylePreset
import com.example.data.network.SrtFormatter
import com.example.data.network.TranscriptSegment
import com.example.data.network.WordTiming
import org.junit.Assert.assertEquals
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
    fun `srt formatter splits long segments into max 5 words preserving full script`() {
        val longText = "Banyak orang berpikir bahwa kekuasaan selalu datang dari suara paling keras di dalam ruangan padahal sebenarnya keheningan yang terencana jauh lebih mematikan"
        val srt = SrtFormatter.buildDetailedMax5WordSrt(
            segments = listOf(
                TranscriptSegment(0.0, 12.0, longText)
            ),
            totalAudioDurationSec = 12.0
        )

        val blocks = srt.split("\n\n").filter { it.isNotBlank() }
        assertTrue("Long script should split into multiple cues", blocks.size >= 5)

        blocks.forEach { block ->
            val lines = block.lines()
            assertEquals("Each SRT block must have 3 lines", 3, lines.size)
            assertTrue("Timestamp line must contain -->", lines[1].contains("-->"))
            val wordCount = lines[2].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
            assertTrue("Each cue must have <= 5 words, got $wordCount: '${lines[2]}'", wordCount in 1..5)
        }

        val reconstructed = SrtFormatter.extractPlainTextFromSrt(srt)
        assertEquals(longText, reconstructed)
        assertTrue("SRT must start at 00:00:00,000", srt.contains("00:00:00,000 -->"))
        assertTrue("SRT must end accurately at 00:00:12,000", srt.contains("--> 00:00:12,000"))
    }

    @Test
    fun `srt formatter groups word timings into accurate max 5 word cues`() {
        val words = listOf(
            WordTiming(0.10, 0.45, "Jangan"),
            WordTiming(0.46, 0.80, "pernah"),
            WordTiming(0.81, 1.25, "tunjukkan"),
            WordTiming(1.26, 1.70, "kelemahan"),
            WordTiming(1.71, 2.15, "aslimu"),
            WordTiming(2.40, 2.85, "di"),
            WordTiming(2.86, 3.30, "depan"),
            WordTiming(3.31, 3.85, "lawan.")
        )

        val srt = SrtFormatter.buildDetailedMax5WordSrt(
            segments = emptyList(),
            words = words,
            totalAudioDurationSec = 4.0
        )

        assertEquals(2, SrtFormatter.countCues(srt))
        assertTrue(srt.contains("00:00:00,100 --> 00:00:02,150\nJangan pernah tunjukkan kelemahan aslimu"))
        assertTrue(srt.contains("00:00:02,400 --> 00:00:03,850\ndi depan lawan."))
        assertEquals(
            "Jangan pernah tunjukkan kelemahan aslimu di depan lawan.",
            SrtFormatter.extractPlainTextFromSrt(srt)
        )
    }

    @Test
    fun `pcm tail cleaner strips trailing eos crackle burst before mp3 export`() {
        val sampleRate = 24000
        val speechSamples = sampleRate * 2 // 2s clean speech tone
        val silenceGapSamples = (sampleRate * 0.35).toInt() // 350ms quiet room tone
        val crackleSamples = (sampleRate * 0.18).toInt() // 180ms full-scale EOS static
        val totalSamples = speechSamples + silenceGapSamples + crackleSamples

        val buf = ByteBuffer.allocate(totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val s: Short = when {
                i < speechSamples -> (sin(2.0 * PI * 180.0 * i / sampleRate) * 14000.0).toInt().toShort()
                i < speechSamples + silenceGapSamples -> ((i % 7) - 3).toShort()
                else -> if (i % 2 == 0) 32000 else -31500
            }
            buf.putShort(s)
        }

        val cleaned = PcmSpeedProcessor.cleanTtsPcmTail(buf.array(), sampleRate)
        val finalized = PcmSpeedProcessor.finalizePcmForMp3(cleaned, sampleRate)

        val outCount = finalized.size / 2
        assertTrue("Cleaned audio must be shorter than burst-corrupted input", outCount < totalSamples - crackleSamples)
        assertTrue("Cleaned audio must keep the 2s speech intact", outCount >= speechSamples)

        val outShorts = ShortArray(outCount)
        ByteBuffer.wrap(finalized).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(outShorts)
        val tailMax = outShorts.takeLast(sampleRate / 10).maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Trailing 100ms must have zero crackle spike, got peak=$tailMax", tailMax < 50)
    }

    @Test
    fun `voice style presets include social media styles without stray colons`() {
        val labels = VoiceStylePreset.entries.map { it.label }.toSet()
        assertTrue(labels.containsAll(setOf("Akrab", "Hangat", "Misterius", "Informatif")))
        VoiceStylePreset.entries.forEach { preset ->
            assertTrue("Directive must not contain colons: ${preset.id}", !preset.geminiStyleDirective.contains(":"))
            assertTrue("Directive must not be blank: ${preset.id}", preset.geminiStyleDirective.isNotBlank())
        }
    }

    private fun createTempDirCompat(prefix: String): File {
        return java.nio.file.Files.createTempDirectory(prefix).toFile()
    }
}
