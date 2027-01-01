package com.cinewave.player.data.model

import kotlinx.serialization.Serializable

data class VideoItem(
    val id: String,
    val uriString: String,
    val title: String,
    val fileName: String,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val dateModifiedSec: Long,
    val lastPositionMs: Long = 0L,
    val isFromSaf: Boolean = false
) {
    val extension: String
        get() = fileName.substringAfterLast('.', "").uppercase()

    val resolutionLabel: String
        get() {
            val maxDim = maxOf(width, height)
            return when {
                maxDim >= 3800 -> "4K"
                maxDim >= 2500 -> "2K"
                maxDim >= 1900 -> "1080p"
                maxDim >= 1200 -> "720p"
                maxDim >= 800 -> "480p"
                maxDim > 0 -> "${minOf(width, height)}p"
                else -> ""
            }
        }

    val progressFraction: Float
        get() = if (durationMs > 0L) (lastPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val isWatched: Boolean
        get() = durationMs > 0L && lastPositionMs >= durationMs * 0.92f
}

data class VideoFolder(
    val name: String,
    val path: String,
    val videos: List<VideoItem>
) {
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes }
    val count: Int get() = videos.size
}

@Serializable
data class TrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val id: String,
    val label: String,
    val language: String?,
    val mimeType: String?,
    val codecs: String?,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val bitrate: Int = 0,
    val channelCount: Int = 0,
    val sampleRate: Int = 0,
    val isSelected: Boolean = false,
    val isSupported: Boolean = true
) {
    val channelLayoutLabel: String
        get() = when (channelCount) {
            1 -> "1.0 Mono"
            2 -> "2.0 Stereo"
            3 -> "2.1"
            4 -> "4.0 Quad"
            5 -> "5.0"
            6 -> "5.1 Surround"
            7 -> "6.1"
            8 -> "7.1 Surround"
            else -> if (channelCount > 0) "${channelCount}ch" else ""
        }

    val codecShortLabel: String
        get() {
            val mime = mimeType?.lowercase().orEmpty()
            return when {
                mime.contains("hevc") -> "HEVC"
                mime.contains("avc") -> "H.264"
                mime.contains("av01") -> "AV1"
                mime.contains("vp9") || mime.contains("x-vnd.on2.vp9") -> "VP9"
                mime.contains("vp8") || mime.contains("x-vnd.on2.vp8") -> "VP8"
                mime.contains("mp4v") -> "MPEG-4"
                mime.contains("mpeg2") -> "MPEG-2"
                mime.contains("eac3-joc") -> "E-AC-3 JOC"
                mime.contains("eac3") -> "E-AC-3"
                mime.contains("ac3") -> "AC-3"
                mime.contains("ac4") -> "AC-4"
                mime.contains("truehd") -> "TrueHD"
                mime.contains("dts-hd") || mime.contains("dtshd") -> "DTS-HD"
                mime.contains("dts") -> "DTS"
                mime.contains("opus") -> "Opus"
                mime.contains("vorbis") -> "Vorbis"
                mime.contains("flac") -> "FLAC"
                mime.contains("alac") -> "ALAC"
                mime.contains("mp4a") -> "AAC"
                mime.contains("mpeg") -> "MP3"
                mime.contains("raw") -> "PCM"
                mime.contains("x-ssa") -> "ASS/SSA"
                mime.contains("subrip") -> "SRT"
                mime.contains("vtt") -> "WebVTT"
                mime.contains("pgs") -> "PGS"
                mime.contains("vobsub") -> "VobSub"
                mime.contains("dvb") -> "DVB"
                mime.contains("ttml") -> "TTML"
                else -> codecs?.uppercase() ?: mime.substringAfter('/').uppercase()
            }
        }
}
