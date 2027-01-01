package com.cinewave.player.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class SubtitleEdgeStyle(val displayName: String) {
    OUTLINE("Outline"),
    DROP_SHADOW("Shadow"),
    RAISED("Raised"),
    NONE("None")
}

@Serializable
data class SubtitleSettings(
    val fontSizeSp: Float = 20f,
    val textColorHex: Long = 0xFFFFFFFFL,
    val backgroundColorHex: Long = 0xFF000000L,
    val backgroundOpacity: Float = 0.45f,
    val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.OUTLINE,
    val bottomPaddingFraction: Float = 0.08f,
    val isBold: Boolean = true,
    val applyEmbeddedStyles: Boolean = true,
    val delayMs: Long = 0L,
    val speedMultiplier: Float = 1.0f,
    val preferredLanguageCode: String = "en"
)

@Serializable
enum class DecoderPreference(val displayName: String, val shortLabel: String, val description: String) {
    AUTO("Auto (Smart Fallback)", "AUTO", "Hardware first, auto-fallback to FFmpeg software"),
    HARDWARE("Hardware (MediaCodec)", "HW", "Best battery & 4K HDR efficiency"),
    SOFTWARE("Android Software", "SW", "Platform software decoders only"),
    FFMPEG("FFmpeg + dav1d", "FFmpeg", "Broadest codec support (AC3, DTS, TrueHD, AV1, HEVC)")
}

@Serializable
enum class AspectRatioMode(val displayName: String, val shortLabel: String) {
    FIT("Fit Screen", "FIT"),
    ZOOM("Fill / Crop", "ZOOM"),
    STRETCH("Stretch", "FILL"),
    RATIO_16_9("16:9", "16:9"),
    RATIO_4_3("4:3", "4:3"),
    RATIO_21_9("21:9 Cinema", "21:9")
}

@Serializable
enum class OrientationMode(val displayName: String, val shortLabel: String, val description: String) {
    AUTO_SENSOR("Auto (Sensor)", "AUTO", "Detects portrait & landscape via device sensor even if system auto-rotate is off"),
    AUTO_VIDEO("Auto by Video", "VIDEO", "Matches video aspect ratio (wide → landscape, vertical → portrait)"),
    AUTO_SYSTEM("System Auto", "SYS", "Follows Android system auto-rotate setting"),
    LANDSCAPE("Landscape", "LAND", "Locked landscape (flips 180° with sensor)"),
    PORTRAIT("Portrait", "PORT", "Locked portrait (flips 180° with sensor)")
}

@Serializable
data class DecoderSettings(
    val videoDecoderMode: DecoderPreference = DecoderPreference.AUTO,
    val audioDecoderMode: DecoderPreference = DecoderPreference.AUTO,
    val preferFfmpegExtractorFallback: Boolean = true,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val autoResumePlayback: Boolean = true,
    val autoPlayNextVideo: Boolean = true,
    val doubleTapSeekSeconds: Int = 10,
    val swipeGesturesEnabled: Boolean = true,
    val longPressFastSpeed: Boolean = true,
    val autoRotateLandscape: Boolean = true,
    val defaultOrientationMode: OrientationMode = OrientationMode.AUTO_SENSOR,
    val backgroundAudioPlay: Boolean = false,
    val openSubtitlesApiKey: String = "",
    val openSubtitlesUsername: String = "",
    val openSubtitlesJwtToken: String = ""
)

data class OnlineSubtitleItem(
    val id: String,
    val fileId: Long,
    val fileName: String,
    val releaseName: String,
    val language: String,
    val format: String,
    val downloadCount: Int,
    val ratings: Double,
    val hearingImpaired: Boolean,
    val isTrusted: Boolean,
    val hashMatched: Boolean,
    val fps: Double
)

data class SubtitleLanguageOption(
    val code: String,
    val name: String
)

val SUPPORTED_SUBTITLE_LANGUAGES = listOf(
    SubtitleLanguageOption("en", "English"),
    SubtitleLanguageOption("ar", "Arabic"),
    SubtitleLanguageOption("es", "Spanish"),
    SubtitleLanguageOption("fr", "French"),
    SubtitleLanguageOption("de", "German"),
    SubtitleLanguageOption("it", "Italian"),
    SubtitleLanguageOption("pt-pt", "Portuguese"),
    SubtitleLanguageOption("ru", "Russian"),
    SubtitleLanguageOption("hi", "Hindi"),
    SubtitleLanguageOption("ja", "Japanese"),
    SubtitleLanguageOption("ko", "Korean"),
    SubtitleLanguageOption("zh-cn", "Chinese"),
    SubtitleLanguageOption("tr", "Turkish"),
    SubtitleLanguageOption("id", "Indonesian"),
    SubtitleLanguageOption("nl", "Dutch")
)
