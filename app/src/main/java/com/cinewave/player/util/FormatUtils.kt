package com.cinewave.player.util

import java.util.Locale

object FormatUtils {
    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000L
        val seconds = totalSeconds % 60L
        val minutes = (totalSeconds / 60L) % 60L
        val hours = totalSeconds / 3600L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSignedDelay(ms: Long): String {
        return when {
            ms > 0L -> "+${ms} ms"
            ms < 0L -> "$ms ms"
            else -> "0 ms"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatBitrate(bps: Int): String {
        if (bps <= 0) return ""
        return when {
            bps >= 1_000_000 -> String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
            bps >= 1_000 -> String.format(Locale.US, "%d kbps", bps / 1_000)
            else -> "$bps bps"
        }
    }

    fun sanitizeFileName(raw: String, fallback: String = "subtitle.srt"): String {
        val cleaned = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._()\\- ]"), "_")
            .trim()
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") fallback else cleaned.take(120)
    }

    fun guessSubtitleMimeType(fileNameOrUri: String): String {
        val lower = fileNameOrUri.lowercase(Locale.US)
        return when {
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> "text/x-ssa"
            lower.endsWith(".vtt") -> "text/vtt"
            lower.endsWith(".ttml") || lower.endsWith(".xml") || lower.endsWith(".dfxp") -> "application/ttml+xml"
            lower.endsWith(".srt") -> "application/x-subrip"
            else -> "application/x-subrip"
        }
    }

    fun cleanSearchQueryFromFilename(fileName: String): String {
        return fileName
            .substringBeforeLast('.')
            .replace(Regex("[._\\-]+"), " ")
            .replace(Regex("\\b(1080p|2160p|720p|480p|4k|uhd|hdr|hdr10|dv|bluray|bdrip|webrip|web-dl|webdl|h264|h265|x264|x265|hevc|av1|aac|ac3|eac3|dts|dtshd|dts-hd|truehd|atmos|remux|10bit|8bit|proper|repack)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\[.*?\\]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
