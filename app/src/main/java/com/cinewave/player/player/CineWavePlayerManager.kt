package com.cinewave.player.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.MediaSession
import com.cinewave.player.audio.AudioOutputMonitor
import com.cinewave.player.audio.CinemaDspAudioProcessor
import com.cinewave.player.data.model.AudioOutputRouting
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.DecoderPreference
import com.cinewave.player.data.model.SubtitleSettings
import com.cinewave.player.data.model.TrackInfo
import com.cinewave.player.util.FormatUtils
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.withFfmpegSubtitles
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerPlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val videoTracks: List<TrackInfo> = emptyList(),
    val audioTracks: List<TrackInfo> = emptyList(),
    val subtitleTracks: List<TrackInfo> = emptyList(),
    val subtitlesDisabled: Boolean = false,
    val requestedVideoDecoder: DecoderPreference = DecoderPreference.AUTO,
    val requestedAudioDecoder: DecoderPreference = DecoderPreference.AUTO,
    val activeVideoDecoderLabel: String = "AUTO",
    val activeAudioDecoderLabel: String = "AUTO",
    val activeOutputBadge: String? = null,
    val loadedSidecarUris: List<Uri> = emptyList(),
    val errorMessage: String? = null,
    val infoBanner: String? = null,
    val isEnded: Boolean = false,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null
)

@OptIn(UnstableApi::class)
private class CineWaveRenderersFactory(
    context: Context,
    private val dspAudioProcessor: CinemaDspAudioProcessor,
    private val enableFloatPcm: () -> Boolean
) : NextRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setAudioProcessors(arrayOf(dspAudioProcessor))
            .setEnableFloatOutput(enableFloatOutput || enableFloatPcm())
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
    }
}

@OptIn(UnstableApi::class)
class CineWavePlayerManager(private val context: Context) {

    val dspProcessor = CinemaDspAudioProcessor()
    @Volatile
    private var preferFloatPcmOutput = true
    private val trackSelector = DefaultTrackSelector(context)
    private val decoderManager = DecoderManager()
    private val dataSourceFactory = DefaultDataSource.Factory(context)

    private val renderersFactory = CineWaveRenderersFactory(context, dspProcessor) { preferFloatPcmOutput }
        .setDecoderManager(decoderManager)
        .setEnableAudioFloatOutput(true)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

    private val mediaSourceFactory = DefaultMediaSourceFactory(context, FfmpegSubtitleExtractorsFactory())
        .setDataSourceFactory(dataSourceFactory)
        .withFfmpegSubtitles(dataSourceFactory)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setRenderersFactory(renderersFactory)
        .setMediaSourceFactory(mediaSourceFactory)
        .setTrackSelector(trackSelector)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val mediaSession: MediaSession = MediaSession.Builder(context, player).build()

    private val _state = MutableStateFlow(PlayerPlaybackState())
    val state: StateFlow<PlayerPlaybackState> = _state.asStateFlow()

    private var currentVideoUri: Uri? = null
    private var currentTitle: String = ""
    private var loadedSidecars = mutableListOf<Uri>()
    private var currentTracks: Tracks = Tracks.EMPTY
    private var fallbackAttempted = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateState { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateState {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    durationMs = player.duration.coerceAtLeast(0L),
                    activeVideoDecoderLabel = decoderModeLabel(decoderManager.activeVideoMode),
                    activeAudioDecoderLabel = decoderModeLabel(decoderManager.activeAudioMode)
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            updateState {
                it.copy(
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height,
                    activeVideoDecoderLabel = decoderModeLabel(decoderManager.activeVideoMode)
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            currentTracks = tracks
            refreshTrackLists()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            updateState { it.copy(playbackSpeed = playbackParameters.speed) }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!fallbackAttempted && (decoderManager.videoMode != DecoderMode.FFMPEG || decoderManager.audioMode != DecoderMode.FFMPEG)) {
                fallbackAttempted = true
                val pos = player.currentPosition.coerceAtLeast(0L)
                decoderManager.selectVideoDecoder(DecoderMode.FFMPEG)
                decoderManager.selectAudioDecoder(DecoderMode.FFMPEG)
                player.prepare()
                if (pos > 0L) player.seekTo(pos)
                player.play()
                updateState {
                    it.copy(
                        requestedVideoDecoder = DecoderPreference.FFMPEG,
                        requestedAudioDecoder = DecoderPreference.FFMPEG,
                        infoBanner = "Switched to FFmpeg software decoder for compatibility",
                        errorMessage = null
                    )
                }
            } else {
                updateState {
                    it.copy(
                        errorMessage = "Playback error (${error.errorCodeName}): ${error.localizedMessage ?: "Unsupported stream or unreadable file"}"
                    )
                }
            }
        }
    }

    init {
        decoderManager.attach(player)
        player.addListener(listener)
    }

    fun openMedia(
        uri: Uri,
        title: String,
        startPositionMs: Long = 0L,
        initialSidecars: List<Uri> = emptyList(),
        videoDecoderPref: DecoderPreference = DecoderPreference.AUTO,
        audioDecoderPref: DecoderPreference = DecoderPreference.AUTO
    ) {
        currentVideoUri = uri
        currentTitle = title
        fallbackAttempted = false
        loadedSidecars = initialSidecars.distinct().toMutableList()

        decoderManager.selectVideoDecoder(toDecoderMode(videoDecoderPref))
        decoderManager.selectAudioDecoder(toDecoderMode(audioDecoderPref))

        val item = buildMediaItem(uri, title, loadedSidecars)
        player.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.play()

        updateState {
            it.copy(
                errorMessage = null,
                infoBanner = null,
                isEnded = false,
                abLoopStartMs = null,
                abLoopEndMs = null,
                requestedVideoDecoder = videoDecoderPref,
                requestedAudioDecoder = audioDecoderPref,
                loadedSidecarUris = loadedSidecars.toList()
            )
        }
    }

    fun attachSidecarSubtitle(subtitleUri: Uri, label: String? = null) {
        val videoUri = currentVideoUri ?: return
        if (loadedSidecars.none { it == subtitleUri }) {
            loadedSidecars.add(subtitleUri)
        }
        val position = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady

        val item = buildMediaItem(videoUri, currentTitle, loadedSidecars, defaultSubtitleUri = subtitleUri, defaultLabel = label)
        player.setMediaItem(item, position)
        player.prepare()
        player.playWhenReady = wasPlaying

        // Ensure subtitles are enabled when user explicitly attaches one
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()

        updateState {
            it.copy(
                loadedSidecarUris = loadedSidecars.toList(),
                subtitlesDisabled = false,
                infoBanner = "Subtitle loaded: ${label ?: subtitleUri.lastPathSegment?.substringAfterLast('/') ?: "External"}"
            )
        }
    }

    private fun buildMediaItem(
        videoUri: Uri,
        title: String,
        sidecars: List<Uri>,
        defaultSubtitleUri: Uri? = null,
        defaultLabel: String? = null
    ): MediaItem {
        val subtitleConfigs = sidecars.map { subUri ->
            val name = subUri.lastPathSegment?.substringAfterLast('/') ?: "Subtitle"
            val mime = FormatUtils.guessSubtitleMimeType(name)
            val isDefault = defaultSubtitleUri != null && subUri == defaultSubtitleUri
            MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLanguage("und")
                .setLabel(if (isDefault && !defaultLabel.isNullOrBlank()) defaultLabel else name)
                .setSelectionFlags(if (isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        return MediaItem.Builder()
            .setUri(videoUri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
            .setSubtitleConfigurations(subtitleConfigs)
            .build()
    }

    fun applyAudioSettings(settings: AudioSettings) {
        preferFloatPcmOutput = settings.dacFloatOutputEnabled
        dspProcessor.updateSettings(settings)
    }

    fun applyAudioOutputRouting(
        settings: AudioSettings,
        audioMonitor: AudioOutputMonitor,
        announceChange: Boolean = false
    ) {
        val targetDevice = audioMonitor.findPreferredDevice(settings.audioOutputRouting)
        runCatching { player.setPreferredAudioDevice(targetDevice) }

        val isUsbTarget = targetDevice != null && AudioOutputMonitor.isUsbDacType(targetDevice.type)
        val wantsBitPerfect = settings.dacBitPerfectMode || (settings.dacAutoBypassOnConnect && isUsbTarget)
        val bitPerfectAccepted = if (isUsbTarget && wantsBitPerfect) {
            audioMonitor.applyBitPerfectMixer(targetDevice, true)
        } else {
            audioMonitor.applyBitPerfectMixer(targetDevice, false)
            false
        }

        val effectiveSettings = if (settings.dacAutoBypassOnConnect && isUsbTarget && !settings.dacBitPerfectMode) {
            settings.copy(dacBitPerfectMode = true)
        } else {
            settings
        }
        dspProcessor.updateSettings(effectiveSettings)

        val badge = when {
            isUsbTarget && bitPerfectAccepted -> "DAC • BIT"
            isUsbTarget && effectiveSettings.dacBitPerfectMode -> "DAC • DIRECT"
            isUsbTarget -> "USB DAC"
            else -> null
        }

        val previousBadge = _state.value.activeOutputBadge
        val banner = if (announceChange && badge != previousBadge) {
            val devName = targetDevice?.productName?.toString()?.trim().orEmpty()
                .ifBlank { settings.audioOutputRouting.displayName }
            when {
                isUsbTarget && bitPerfectAccepted -> "USB DAC active (Bit-Perfect): $devName"
                isUsbTarget && effectiveSettings.dacBitPerfectMode -> "USB DAC direct bypass: $devName"
                isUsbTarget -> "Routed to USB DAC: $devName"
                targetDevice != null -> "Audio output: $devName"
                else -> "Audio output: System default"
            }
        } else {
            _state.value.infoBanner
        }

        updateState { it.copy(activeOutputBadge = badge, infoBanner = banner) }
    }

    fun applySubtitleTiming(settings: SubtitleSettings) {
        runCatching {
            player.subtitleDelayMilliseconds = settings.delayMs
            player.subtitleSpeed = settings.speedMultiplier.coerceIn(0.8f, 1.25f)
        }
    }

    fun selectVideoDecoder(pref: DecoderPreference) {
        decoderManager.selectVideoDecoder(toDecoderMode(pref))
        updateState {
            it.copy(
                requestedVideoDecoder = pref,
                activeVideoDecoderLabel = decoderModeLabel(decoderManager.activeVideoMode),
                infoBanner = "Video decoder: ${pref.shortLabel}"
            )
        }
    }

    fun selectAudioDecoder(pref: DecoderPreference) {
        decoderManager.selectAudioDecoder(toDecoderMode(pref))
        updateState {
            it.copy(
                requestedAudioDecoder = pref,
                activeAudioDecoderLabel = decoderModeLabel(decoderManager.activeAudioMode),
                infoBanner = "Audio decoder: ${pref.shortLabel}"
            )
        }
    }

    fun selectTrack(trackType: Int, track: TrackInfo) {
        val group = currentTracks.groups.getOrNull(track.groupIndex) ?: return
        val params = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex)))
            .build()
        trackSelector.parameters = params
        refreshTrackLists()
    }

    fun disableSubtitles() {
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        updateState { it.copy(subtitlesDisabled = true) }
        refreshTrackLists()
    }

    fun enableSubtitles() {
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        updateState { it.copy(subtitlesDisabled = false) }
        refreshTrackLists()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        player.setPlaybackParameters(PlaybackParameters(clamped, 1.0f))
        updateState { it.copy(playbackSpeed = clamped) }
    }

    fun setAbLoopPoint(isStart: Boolean) {
        val pos = player.currentPosition.coerceAtLeast(0L)
        updateState { current ->
            if (isStart) {
                current.copy(abLoopStartMs = pos, abLoopEndMs = null, infoBanner = "Loop A set at ${FormatUtils.formatDuration(pos)}")
            } else {
                val start = current.abLoopStartMs
                if (start != null && pos > start + 500L) {
                    current.copy(abLoopEndMs = pos, infoBanner = "A-B Loop active: ${FormatUtils.formatDuration(start)} → ${FormatUtils.formatDuration(pos)}")
                } else {
                    current.copy(infoBanner = "Set point B after point A")
                }
            }
        }
    }

    fun clearAbLoop() {
        updateState { it.copy(abLoopStartMs = null, abLoopEndMs = null, infoBanner = "A-B Loop cleared") }
    }

    fun clearBanner() {
        updateState { it.copy(infoBanner = null) }
    }

    fun clearError() {
        updateState { it.copy(errorMessage = null) }
    }

    fun retryPlayback() {
        fallbackAttempted = false
        val pos = player.currentPosition.coerceAtLeast(0L)
        player.prepare()
        if (pos > 0L) player.seekTo(pos)
        player.play()
        updateState { it.copy(errorMessage = null) }
    }

    fun pollProgress() {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(0L)
        val buf = player.bufferedPosition.coerceAtLeast(0L)
        val s = _state.value

        // Enforce A-B loop repeat cleanly
        if (s.abLoopStartMs != null && s.abLoopEndMs != null && pos >= s.abLoopEndMs) {
            player.seekTo(s.abLoopStartMs)
        }

        updateState {
            it.copy(
                currentPositionMs = pos,
                bufferedPositionMs = buf,
                durationMs = dur,
                activeVideoDecoderLabel = decoderModeLabel(decoderManager.activeVideoMode),
                activeAudioDecoderLabel = decoderModeLabel(decoderManager.activeAudioMode)
            )
        }
    }

    private fun refreshTrackLists() {
        val videoList = mutableListOf<TrackInfo>()
        val audioList = mutableListOf<TrackInfo>()
        val subList = mutableListOf<TrackInfo>()

        currentTracks.groups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val format = group.getTrackFormat(tIdx)
                val info = TrackInfo(
                    groupIndex = gIdx,
                    trackIndex = tIdx,
                    id = format.id ?: "${gIdx}_$tIdx",
                    label = format.label?.takeIf { it.isNotBlank() }
                        ?: buildFallbackLabel(group.type, format.language, format.sampleMimeType, format.channelCount, format.width, format.height, tIdx),
                    language = format.language,
                    mimeType = format.sampleMimeType,
                    codecs = format.codecs,
                    width = format.width.coerceAtLeast(0),
                    height = format.height.coerceAtLeast(0),
                    frameRate = if (format.frameRate > 0f) format.frameRate else 0f,
                    bitrate = format.bitrate.coerceAtLeast(0),
                    channelCount = format.channelCount.coerceAtLeast(0),
                    sampleRate = format.sampleRate.coerceAtLeast(0),
                    isSelected = group.isTrackSelected(tIdx),
                    isSupported = group.isTrackSupported(tIdx)
                )
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> videoList += info
                    C.TRACK_TYPE_AUDIO -> audioList += info
                    C.TRACK_TYPE_TEXT -> subList += info
                }
            }
        }

        updateState {
            it.copy(
                videoTracks = videoList,
                audioTracks = audioList,
                subtitleTracks = subList,
                subtitlesDisabled = trackSelector.parameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
            )
        }
    }

    private fun buildFallbackLabel(
        type: Int,
        lang: String?,
        mime: String?,
        channels: Int,
        width: Int,
        height: Int,
        index: Int
    ): String {
        val langPart = lang?.takeIf { it != "und" && it.isNotBlank() }?.uppercase()
        val codecPart = mime?.substringAfter('/')?.uppercase().orEmpty()
        return when (type) {
            C.TRACK_TYPE_VIDEO -> {
                val res = if (width > 0 && height > 0) "${width}x${height}" else "Track ${index + 1}"
                if (codecPart.isNotEmpty()) "$res · $codecPart" else res
            }
            C.TRACK_TYPE_AUDIO -> {
                val ch = when (channels) {
                    1 -> "Mono"; 2 -> "Stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> if (channels > 0) "${channels}ch" else ""
                }
                listOfNotNull(langPart ?: "Audio ${index + 1}", codecPart.ifBlank { null }, ch.ifBlank { null }).joinToString(" · ")
            }
            C.TRACK_TYPE_TEXT -> listOfNotNull(langPart ?: "Subtitle ${index + 1}", codecPart.ifBlank { null }).joinToString(" · ")
            else -> "Track ${index + 1}"
        }
    }

    private fun toDecoderMode(pref: DecoderPreference): DecoderMode = when (pref) {
        DecoderPreference.AUTO -> DecoderMode.AUTO
        DecoderPreference.HARDWARE -> DecoderMode.HARDWARE
        DecoderPreference.SOFTWARE -> DecoderMode.SOFTWARE
        DecoderPreference.FFMPEG -> DecoderMode.FFMPEG
    }

    private fun decoderModeLabel(mode: DecoderMode?): String = when (mode) {
        DecoderMode.HARDWARE -> "HW"
        DecoderMode.SOFTWARE -> "SW"
        DecoderMode.FFMPEG -> "FFmpeg"
        DecoderMode.AUTO, null -> "AUTO"
        else -> "SYS"
    }

    private fun updateState(transform: (PlayerPlaybackState) -> PlayerPlaybackState) {
        _state.value = transform(_state.value)
    }

    fun release() {
        player.removeListener(listener)
        runCatching { decoderManager.detach() }
        runCatching { mediaSession.release() }
        player.release()
    }
}
