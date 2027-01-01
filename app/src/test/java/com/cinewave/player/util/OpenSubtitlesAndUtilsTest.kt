package com.cinewave.player.util

import com.cinewave.player.data.repository.OpenSubtitlesHashCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class OpenSubtitlesAndUtilsTest {

    @Test
    fun formatDurationHandlesSecondsMinutesAndHours() {
        assertEquals("00:00", FormatUtils.formatDuration(0L))
        assertEquals("00:09", FormatUtils.formatDuration(9_000L))
        assertEquals("03:45", FormatUtils.formatDuration(225_000L))
        assertEquals("1:02:05", FormatUtils.formatDuration(3_725_000L))
    }

    @Test
    fun cleanSearchQueryStripsReleaseTags() {
        val cleaned = FormatUtils.cleanSearchQueryFromFilename("Interstellar.2014.2160p.UHD.BluRay.HEVC.TrueHD.Atmos.x265.mkv")
        assertEquals("Interstellar 2014", cleaned)
    }

    @Test
    fun sanitizeFileNamePreventsPathTraversal() {
        assertEquals("movie.srt", FormatUtils.sanitizeFileName("../../etc/passwd/movie.srt"))
        assertEquals("sub_en.ass", FormatUtils.sanitizeFileName("sub:en.ass"))
        assertEquals("fallback.srt", FormatUtils.sanitizeFileName("..", "fallback.srt"))
    }

    @Test
    fun guessSubtitleMimeTypeMatchesFormats() {
        assertEquals("text/x-ssa", FormatUtils.guessSubtitleMimeType("anime.ass"))
        assertEquals("text/x-ssa", FormatUtils.guessSubtitleMimeType("anime.SSA"))
        assertEquals("text/vtt", FormatUtils.guessSubtitleMimeType("talk.vtt"))
        assertEquals("application/x-subrip", FormatUtils.guessSubtitleMimeType("film.srt"))
        assertEquals("application/ttml+xml", FormatUtils.guessSubtitleMimeType("doc.ttml"))
    }

    @Test
    fun openSubtitlesHashRejectsTinyFilesAndComputesDeterministic16HexHash() {
        val tiny = File.createTempFile("tiny", ".mp4")
        tiny.writeBytes(ByteArray(1024))
        try {
            RandomAccessFile(tiny, "r").channel.use { ch ->
                assertNull(OpenSubtitlesHashCalculator.computeFromChannel(ch))
            }
        } finally {
            tiny.delete()
        }

        val sample = File.createTempFile("sample", ".mkv")
        val size = 200_000
        val data = ByteArray(size) { i -> (i * 31 % 256).toByte() }
        sample.writeBytes(data)
        try {
            val h1 = RandomAccessFile(sample, "r").channel.use { OpenSubtitlesHashCalculator.computeFromChannel(it) }
            val h2 = RandomAccessFile(sample, "r").channel.use { OpenSubtitlesHashCalculator.computeFromChannel(it) }
            assertNotNull(h1)
            assertEquals(16, h1!!.length)
            assertEquals(h1, h2)
        } finally {
            sample.delete()
        }
    }
}
