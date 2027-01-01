package com.cinewave.player.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.cinewave.player.audio.AudioCapabilityReport
import com.cinewave.player.data.model.AspectRatioMode
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.DecoderPreference
import com.cinewave.player.data.model.DecoderSettings
import com.cinewave.player.data.model.OnlineSubtitleItem
import com.cinewave.player.data.model.OrientationMode
import com.cinewave.player.data.model.SubtitleEdgeStyle
import com.cinewave.player.data.model.SubtitleSettings
import com.cinewave.player.data.model.VideoItem
import com.cinewave.player.player.CineWavePlayerManager
import com.cinewave.player.ui.components.AudioSettingsSheet
import com.cinewave.player.ui.components.PlayerMoreMenuSheet
import com.cinewave.player.ui.components.SubtitleSheet
import com.cinewave.player.ui.components.TracksAndDecoderSheet
import com.cinewave.player.ui.theme.CineColors
import com.cinewave.player.util.DetectedOrientation
import com.cinewave.player.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class HudOverlayType { NONE, BRIGHTNESS, VOLUME, SEEK }
private enum class ActiveSheet { NONE, AUDIO, SUBTITLES, TRACKS, MORE }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    video: VideoItem,
    playerManager: CineWavePlayerManager,
    audioSettings: AudioSettings,
    subtitleSettings: SubtitleSettings,
    decoderSettings: DecoderSettings,
    capabilities: AudioCapabilityReport,
    onlineSubtitles: List<OnlineSubtitleItem>,
    isSearchingSubtitles: Boolean,
    downloadingSubtitleId: Long?,
    subtitleSearchStatus: String?,
    isInPipMode: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    orientationMode: OrientationMode,
    sensorSuggestedOrientation: DetectedOrientation?,
    onOrientationModeChanged: (OrientationMode) -> Unit,
    onApplyOrientation: (OrientationMode, Int, Int) -> Unit,
    onAudioSettingsChanged: (AudioSettings) -> Unit,
    onSubtitleSettingsChanged: (SubtitleSettings) -> Unit,
    onSaveOpenSubtitlesKey: (String) -> Unit,
    onSearchSubtitlesOnline: (videoUri: Uri, query: String, languageCode: String, useHash: Boolean) -> Unit,
    onDownloadOnlineSubtitle: (OnlineSubtitleItem) -> Unit,
    onPickLocalSubtitle: () -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onRotateScreen: () -> Unit,
    onEnterPip: () -> Unit,
    onSaveProgress: (uriString: String, positionMs: Long, durationMs: Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val playbackState by playerManager.state.collectAsState()
    val scope = rememberCoroutineScope()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isCurrentlyLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var aspectMode by remember { mutableStateOf(decoderSettings.defaultAspectRatio) }
    var isMirrored by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var userScrubbing by remember { mutableStateOf(false) }
    var scrubTargetMs by remember { mutableLongStateOf(0L) }

    // Gesture HUD state
    var hudType by remember { mutableStateOf(HudOverlayType.NONE) }
    var hudLevel by remember { mutableFloatStateOf(0f) }
    var hudText by remember { mutableStateOf("") }
    var fastSpeedActive by remember { mutableStateOf(false) }
    var speedBeforeHold by remember { mutableFloatStateOf(1.0f) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }

    // Sleep timer state
    var sleepTimerEndMs by remember { mutableStateOf<Long?>(null) }
    var sleepTimerRemainingMin by remember { mutableStateOf<Int?>(null) }

    // Track brightness
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current < 0f) 0.55f else current)
    }

    // Apply live DSP settings, subtitle timing, and orientation rules
    LaunchedEffect(audioSettings) {
        playerManager.applyAudioSettings(audioSettings)
    }
    LaunchedEffect(subtitleSettings.delayMs, subtitleSettings.speedMultiplier) {
        playerManager.applySubtitleTiming(subtitleSettings)
    }
    LaunchedEffect(orientationMode, playbackState.videoWidth, playbackState.videoHeight) {
        onApplyOrientation(orientationMode, playbackState.videoWidth, playbackState.videoHeight)
    }

    // Keep progress & sleep timer ticking
    LaunchedEffect(video.uriString) {
        while (true) {
            playerManager.pollProgress()
            val end = sleepTimerEndMs
            if (end != null) {
                val remMs = end - System.currentTimeMillis()
                if (remMs <= 0L) {
                    playerManager.player.pause()
                    sleepTimerEndMs = null
                    sleepTimerRemainingMin = null
                } else {
                    sleepTimerRemainingMin = ((remMs + 59_999L) / 60_000L).toInt()
                }
            }
            delay(350L)
        }
    }

    // Auto-save resume progress periodically and on exit
    DisposableEffect(video.uriString) {
        onDispose {
            val pos = playerManager.player.currentPosition.coerceAtLeast(0L)
            val dur = playerManager.player.duration.coerceAtLeast(0L)
            onSaveProgress(video.uriString, pos, dur)
            playerManager.player.pause()
        }
    }

    // Auto-hide controls after 4s of inactivity while playing
    LaunchedEffect(controlsVisible, playbackState.isPlaying, activeSheet, userScrubbing) {
        if (controlsVisible && playbackState.isPlaying && activeSheet == ActiveSheet.NONE && !userScrubbing) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Auto-clear info banners
    LaunchedEffect(playbackState.infoBanner) {
        if (playbackState.infoBanner != null) {
            delay(2800L)
            playerManager.clearBanner()
        }
    }
    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(700L)
            doubleTapFeedback = null
        }
    }
    LaunchedEffect(hudType) {
        if (hudType != HudOverlayType.NONE) {
            delay(950L)
            hudType = HudOverlayType.NONE
        }
    }

    // Auto-play next on end
    LaunchedEffect(playbackState.isEnded) {
        if (playbackState.isEnded && decoderSettings.autoPlayNextVideo && hasNext) {
            delay(800L)
            onPlayNext()
        }
    }

    val maxMusicVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video Surface via Media3 PlayerView
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    player = playerManager.player
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setBackgroundColor(AndroidColor.BLACK)
                }
            },
            update = { view ->
                if (view.player !== playerManager.player) {
                    view.player = playerManager.player
                }
                view.resizeMode = when (aspectMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.RATIO_16_9, AspectRatioMode.RATIO_4_3, AspectRatioMode.RATIO_21_9 ->
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                view.subtitleView?.apply {
                    val edgeType = when (subtitleSettings.edgeStyle) {
                        SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                        SubtitleEdgeStyle.DROP_SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                        SubtitleEdgeStyle.RAISED -> CaptionStyleCompat.EDGE_TYPE_RAISED
                        SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
                    }
                    val bgAlpha = (subtitleSettings.backgroundOpacity.coerceIn(0f, 1f) * 255).toInt()
                    val bgColor = AndroidColor.argb(bgAlpha, 0, 0, 0)
                    setStyle(
                        CaptionStyleCompat(
                            subtitleSettings.textColorHex.toInt(),
                            bgColor,
                            AndroidColor.TRANSPARENT,
                            edgeType,
                            AndroidColor.BLACK,
                            if (subtitleSettings.isBold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                        )
                    )
                    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSettings.fontSizeSp)
                    setBottomPaddingFraction(subtitleSettings.bottomPaddingFraction)
                    setApplyEmbeddedStyles(subtitleSettings.applyEmbeddedStyles)
                    setApplyEmbeddedFontSizes(subtitleSettings.applyEmbeddedStyles)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = if (isMirrored) -1f else 1f
                    // Apply custom aspect scale hint when 16:9 / 4:3 / 21:9 selected
                    if (aspectMode == AspectRatioMode.RATIO_21_9 && playbackState.videoHeight > 0 && playbackState.videoWidth > 0) {
                        val videoRatio = playbackState.videoWidth.toFloat() / playbackState.videoHeight
                        val target = 21f / 9f
                        scaleY = (videoRatio / target).coerceIn(0.6f, 1.4f)
                    } else if (aspectMode == AspectRatioMode.RATIO_4_3 && playbackState.videoHeight > 0 && playbackState.videoWidth > 0) {
                        val videoRatio = playbackState.videoWidth.toFloat() / playbackState.videoHeight
                        val target = 4f / 3f
                        scaleX = (if (isMirrored) -1f else 1f) * (target / videoRatio).coerceIn(0.6f, 1.5f)
                    }
                }
        )

        // Gesture Detector Layer (disabled in PiP mode)
        if (!isInPipMode) {
            var dragMode by remember { mutableStateOf(HudOverlayType.NONE) }
            var dragStartPos by remember { mutableLongStateOf(0L) }
            var dragAccumX by remember { mutableFloatStateOf(0f) }
            var dragAccumY by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, decoderSettings.swipeGesturesEnabled, decoderSettings.doubleTapSeekSeconds, decoderSettings.longPressFastSpeed) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val skipMs = decoderSettings.doubleTapSeekSeconds * 1000L
                                val isLeft = offset.x < size.width * 0.45f
                                val isRight = offset.x > size.width * 0.55f
                                if (isLeft) {
                                    val target = (playerManager.player.currentPosition - skipMs).coerceAtLeast(0L)
                                    playerManager.player.seekTo(target)
                                    doubleTapFeedback = "-${decoderSettings.doubleTapSeekSeconds}s"
                                } else if (isRight) {
                                    val dur = playerManager.player.duration.coerceAtLeast(0L)
                                    val target = (playerManager.player.currentPosition + skipMs).let {
                                        if (dur > 0L) it.coerceAtMost(dur) else it
                                    }
                                    playerManager.player.seekTo(target)
                                    doubleTapFeedback = "+${decoderSettings.doubleTapSeekSeconds}s"
                                } else {
                                    if (playerManager.player.isPlaying) playerManager.player.pause()
                                    else playerManager.player.play()
                                }
                            },
                            onLongPress = {
                                if (!isLocked && decoderSettings.longPressFastSpeed) {
                                    speedBeforeHold = playbackState.playbackSpeed
                                    fastSpeedActive = true
                                    playerManager.setPlaybackSpeed(2.0f)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (fastSpeedActive) {
                                    fastSpeedActive = false
                                    playerManager.setPlaybackSpeed(speedBeforeHold)
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, decoderSettings.swipeGesturesEnabled) {
                        if (isLocked || !decoderSettings.swipeGesturesEnabled) return@pointerInput
                        detectDragGestures(
                            onDragStart = { start ->
                                dragMode = HudOverlayType.NONE
                                dragAccumX = 0f
                                dragAccumY = 0f
                                dragStartPos = playerManager.player.currentPosition.coerceAtLeast(0L)
                                if (start.x < size.width * 0.35f) {
                                    dragMode = HudOverlayType.BRIGHTNESS
                                } else if (start.x > size.width * 0.65f) {
                                    dragMode = HudOverlayType.VOLUME
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y

                                if (abs(dragAccumX) > abs(dragAccumY) * 1.4f && abs(dragAccumX) > 18f) {
                                    val dur = playerManager.player.duration.coerceAtLeast(0L)
                                    if (dur > 0L) {
                                        val deltaMs = ((dragAccumX / size.width.toFloat()) * minOf(dur, 180_000L)).toLong()
                                        val target = (dragStartPos + deltaMs).coerceIn(0L, dur)
                                        scrubTargetMs = target
                                        userScrubbing = true
                                        hudType = HudOverlayType.SEEK
                                        hudLevel = target.toFloat() / dur
                                        val sign = if (deltaMs >= 0) "+" else "-"
                                        hudText = "${FormatUtils.formatDuration(target)}  ($sign${FormatUtils.formatDuration(abs(deltaMs))})"
                                    }
                                } else if (dragMode == HudOverlayType.BRIGHTNESS && abs(dragAmount.y) > 0.5f) {
                                    val next = (brightnessLevel - dragAmount.y / (size.height * 0.65f)).coerceIn(0.03f, 1.0f)
                                    brightnessLevel = next
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = next
                                        win.attributes = lp
                                    }
                                    hudType = HudOverlayType.BRIGHTNESS
                                    hudLevel = next
                                    hudText = "${(next * 100).toInt()}%"
                                } else if (dragMode == HudOverlayType.VOLUME && abs(dragAmount.y) > 0.5f) {
                                    // Total range: 0..200% (0..100% system volume, 100..200% DSP preamp boost!)
                                    val currentSysFrac = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxMusicVol
                                    val currentBoostFrac = (audioSettings.volumeBoostPercent - 100) / 100f
                                    val combined = (currentSysFrac + currentBoostFrac) / 2f
                                    val nextCombined = (combined - dragAmount.y / (size.height * 0.65f)).coerceIn(0f, 1f)
                                    val totalPct = (nextCombined * 200f).toInt()
                                    val newSys = ((totalPct.coerceAtMost(100) / 100f) * maxMusicVol).toInt().coerceIn(0, maxMusicVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newSys, 0)
                                    val newBoost = if (totalPct > 100) totalPct.coerceIn(100, 200) else 100
                                    if (newBoost != audioSettings.volumeBoostPercent) {
                                        onAudioSettingsChanged(audioSettings.copy(volumeBoostPercent = newBoost))
                                    }
                                    hudType = HudOverlayType.VOLUME
                                    hudLevel = nextCombined
                                    hudText = if (newBoost > 100) "$totalPct% BOOST" else "$totalPct%"
                                }
                            },
                            onDragEnd = {
                                if (userScrubbing) {
                                    playerManager.player.seekTo(scrubTargetMs)
                                    userScrubbing = false
                                }
                            },
                            onDragCancel = { userScrubbing = false }
                        )
                    }
            )
        }

        // Buffering indicator
        if (playbackState.isBuffering && !isInPipMode) {
            CircularProgressIndicator(
                color = CineColors.Cyan,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
            )
        }

        // 2x Hold badge
        if (fastSpeedActive && !isInPipMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xCC000000))
                    .border(1.dp, CineColors.Cyan, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FastForward, null, tint = CineColors.Cyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("2.0x Speed", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        // Double tap skip ripple pill
        doubleTapFeedback?.let { label ->
            val isLeft = label.startsWith("-")
            Box(
                modifier = Modifier
                    .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 42.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000))
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        if (isLeft) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                        null,
                        tint = CineColors.Cyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Gesture HUD Pill (Brightness / Volume / Seek)
        AnimatedVisibility(
            visible = hudType != HudOverlayType.NONE && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xD90E1118))
                    .border(1.dp, CineColors.GlassStroke, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val icon = when (hudType) {
                    HudOverlayType.BRIGHTNESS -> Icons.Rounded.BrightnessMedium
                    HudOverlayType.VOLUME -> Icons.Rounded.VolumeUp
                    HudOverlayType.SEEK -> Icons.Rounded.FastForward
                    HudOverlayType.NONE -> Icons.Rounded.VolumeUp
                }
                val accent = if (hudType == HudOverlayType.VOLUME && hudLevel > 0.52f) CineColors.Amber else CineColors.Cyan
                Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(6.dp))
                Text(hudText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x44FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hudLevel.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent)
                    )
                }
            }
        }

        // Transient Info Banner
        AnimatedVisibility(
            visible = playbackState.infoBanner != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xDD111520))
                    .border(1.dp, CineColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(playbackState.infoBanner.orEmpty(), fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Medium)
            }
        }

        // Playback Error Overlay
        playbackState.errorMessage?.let { errMsg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(CineColors.Surface)
                        .border(1.dp, CineColors.Crimson.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Unable to Play Track", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CineColors.Crimson)
                    Text(errMsg, fontSize = 12.sp, color = CineColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                playerManager.selectVideoDecoder(DecoderPreference.FFMPEG)
                                playerManager.selectAudioDecoder(DecoderPreference.FFMPEG)
                                playerManager.retryPlayback()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Cyan, contentColor = CineColors.Obsidian)
                        ) { Text("Force FFmpeg", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.SurfaceHigh, contentColor = Color.White)
                        ) { Text("Back") }
                    }
                }
            }
        }

        // Main Player HUD Controls
        AnimatedVisibility(
            visible = controlsVisible && !isInPipMode && playbackState.errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (isLocked) {
                Box(modifier = Modifier.fillMaxSize()) {
                    IconButton(
                        onClick = { isLocked = false },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 24.dp)
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA0E1118))
                            .border(1.dp, CineColors.Cyan, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Lock, "Unlock controls", tint = CineColors.Cyan)
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Gradient Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(Brush.verticalGradient(listOf(Color(0xDD000000), Color.Transparent)))
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                video.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val activeVid = playbackState.videoTracks.firstOrNull { it.isSelected }
                            val activeAud = playbackState.audioTracks.firstOrNull { it.isSelected }
                            val summary = listOfNotNull(
                                activeVid?.codecShortLabel?.takeIf { it.isNotBlank() },
                                activeAud?.codecShortLabel?.takeIf { it.isNotBlank() },
                                playbackState.activeVideoDecoderLabel
                            ).joinToString(" • ")
                            Text(summary.ifBlank { video.extension }, fontSize = 10.sp, color = CineColors.Cyan)
                        }

                        // Live USB DAC Pill
                        playbackState.activeOutputBadge?.let { dacBadge ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CineColors.Emerald.copy(alpha = 0.2f))
                                    .border(1.dp, CineColors.Emerald.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                                    .clickable { activeSheet = ActiveSheet.AUDIO }
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Text(dacBadge, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = CineColors.Emerald)
                            }
                            Spacer(Modifier.width(4.dp))
                        }

                        // Active DSP Pill
                        audioSettings.activeBadge?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CineColors.AmberSoft)
                                    .border(1.dp, CineColors.Amber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .clickable { activeSheet = ActiveSheet.AUDIO }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(badge, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = CineColors.Amber)
                            }
                            Spacer(Modifier.width(4.dp))
                        }

                        IconButton(onClick = onRotateScreen) {
                            Icon(Icons.Rounded.ScreenRotation, "Rotate orientation", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Rounded.LockOpen, "Lock", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onEnterPip) {
                            Icon(Icons.Rounded.PictureInPictureAlt, "PiP", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.TRACKS }) {
                            Icon(Icons.Rounded.Memory, "Decoder & Tracks", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    // Center Playback Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (hasPrevious) {
                            IconButton(
                                onClick = onPlayPrevious,
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0x66000000))
                            ) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White) }
                        }
                        IconButton(
                            onClick = {
                                val target = (playerManager.player.currentPosition - 10_000L).coerceAtLeast(0L)
                                playerManager.player.seekTo(target)
                            },
                            modifier = Modifier.size(50.dp).clip(CircleShape).background(Color(0x66000000))
                        ) { Icon(Icons.Rounded.Replay10, "Back 10s", tint = Color.White, modifier = Modifier.size(28.dp)) }

                        IconButton(
                            onClick = {
                                if (playerManager.player.isPlaying) playerManager.player.pause()
                                else playerManager.player.play()
                            },
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(CineColors.Cyan)
                        ) {
                            Icon(
                                if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (playbackState.isPlaying) "Pause" else "Play",
                                tint = CineColors.Obsidian,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val dur = playerManager.player.duration.coerceAtLeast(0L)
                                val target = (playerManager.player.currentPosition + 10_000L).let {
                                    if (dur > 0L) it.coerceAtMost(dur) else it
                                }
                                playerManager.player.seekTo(target)
                            },
                            modifier = Modifier.size(50.dp).clip(CircleShape).background(Color(0x66000000))
                        ) { Icon(Icons.Rounded.Forward10, "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp)) }

                        if (hasNext) {
                            IconButton(
                                onClick = onPlayNext,
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0x66000000))
                            ) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White) }
                        }
                    }

                    // Bottom Gradient Control Deck
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        val displayPos = if (userScrubbing) scrubTargetMs else playbackState.currentPositionMs
                        val dur = playbackState.durationMs.coerceAtLeast(1L)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                FormatUtils.formatDuration(displayPos),
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Slider(
                                value = (displayPos.toFloat() / dur).coerceIn(0f, 1f),
                                onValueChange = { frac ->
                                    userScrubbing = true
                                    scrubTargetMs = (frac * dur).toLong()
                                },
                                onValueChangeFinished = {
                                    playerManager.player.seekTo(scrubTargetMs)
                                    userScrubbing = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = CineColors.Cyan,
                                    activeTrackColor = CineColors.Cyan,
                                    inactiveTrackColor = Color(0x55FFFFFF)
                                )
                            )
                            Text(
                                if (showRemainingTime && playbackState.durationMs > 0L) {
                                    "-${FormatUtils.formatDuration((playbackState.durationMs - displayPos).coerceAtLeast(0L))}"
                                } else {
                                    FormatUtils.formatDuration(playbackState.durationMs)
                                },
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { showRemainingTime = !showRemainingTime }
                            )
                        }

                        // Action Bar Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomActionButton(
                                icon = Icons.Rounded.SurroundSound,
                                label = "Audio DSP",
                                highlighted = audioSettings.activeBadge != null,
                                accent = CineColors.Amber
                            ) { activeSheet = ActiveSheet.AUDIO }

                            BottomActionButton(
                                icon = Icons.Rounded.ClosedCaption,
                                label = "Subtitles",
                                highlighted = !playbackState.subtitlesDisabled && playbackState.subtitleTracks.any { it.isSelected }
                            ) { activeSheet = ActiveSheet.SUBTITLES }

                            BottomActionButton(
                                icon = Icons.Rounded.Speed,
                                label = "${if (playbackState.playbackSpeed % 1f == 0f) playbackState.playbackSpeed.toInt() else playbackState.playbackSpeed}x",
                                highlighted = abs(playbackState.playbackSpeed - 1f) > 0.05f
                            ) {
                                val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                val nextIdx = (speeds.indexOfFirst { abs(it - playbackState.playbackSpeed) < 0.05f } + 1) % speeds.size
                                playerManager.setPlaybackSpeed(speeds[nextIdx])
                            }

                            BottomActionButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = aspectMode.shortLabel,
                                highlighted = aspectMode != AspectRatioMode.FIT
                            ) {
                                val all = AspectRatioMode.entries
                                aspectMode = all[(all.indexOf(aspectMode) + 1) % all.size]
                            }

                            BottomActionButton(
                                icon = Icons.Rounded.MoreVert,
                                label = "More",
                                highlighted = playbackState.abLoopStartMs != null || sleepTimerRemainingMin != null
                            ) { activeSheet = ActiveSheet.MORE }
                        }
                    }
                }
            }
        }

        // Floating Sensor Tilt-to-Rotate Suggestion (shown when locked & phone tilts)
        val shouldSuggestRotate = !isInPipMode && !isLocked && sensorSuggestedOrientation != null &&
            ((sensorSuggestedOrientation == DetectedOrientation.LANDSCAPE && !isCurrentlyLandscape) ||
                (sensorSuggestedOrientation == DetectedOrientation.PORTRAIT && isCurrentlyLandscape))
        AnimatedVisibility(
            visible = shouldSuggestRotate,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 92.dp)
        ) {
            val targetMode = if (sensorSuggestedOrientation == DetectedOrientation.LANDSCAPE) {
                OrientationMode.LANDSCAPE
            } else {
                OrientationMode.PORTRAIT
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xDD111520))
                    .border(1.dp, CineColors.Cyan, RoundedCornerShape(24.dp))
                    .clickable { onOrientationModeChanged(targetMode) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ScreenRotation, null, tint = CineColors.Cyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (targetMode == OrientationMode.LANDSCAPE) "Rotate to Landscape" else "Rotate to Portrait",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Modal Sheets
        when (activeSheet) {
            ActiveSheet.AUDIO -> AudioSettingsSheet(
                settings = audioSettings,
                capabilities = capabilities,
                onSettingsChanged = onAudioSettingsChanged,
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.SUBTITLES -> SubtitleSheet(
                subtitleTracks = playbackState.subtitleTracks,
                subtitlesDisabled = playbackState.subtitlesDisabled,
                subtitleSettings = subtitleSettings,
                initialSearchQuery = FormatUtils.cleanSearchQueryFromFilename(video.fileName),
                apiKey = decoderSettings.openSubtitlesApiKey,
                onlineResults = onlineSubtitles,
                isSearching = isSearchingSubtitles,
                downloadingId = downloadingSubtitleId,
                onlineStatusMessage = subtitleSearchStatus,
                onSelectTrack = {
                    playerManager.selectTrack(C.TRACK_TYPE_TEXT, it)
                    activeSheet = ActiveSheet.NONE
                },
                onDisableSubtitles = {
                    playerManager.disableSubtitles()
                    activeSheet = ActiveSheet.NONE
                },
                onPickLocalSubtitle = {
                    onPickLocalSubtitle()
                    activeSheet = ActiveSheet.NONE
                },
                onSubtitleSettingsChanged = onSubtitleSettingsChanged,
                onSaveApiKey = onSaveOpenSubtitlesKey,
                onSearchOnline = { query, lang, useHash ->
                    onSearchSubtitlesOnline(Uri.parse(video.uriString), query, lang, useHash)
                },
                onDownloadSubtitle = { item ->
                    onDownloadOnlineSubtitle(item)
                },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.TRACKS -> TracksAndDecoderSheet(
                state = playbackState,
                onSelectVideoDecoder = { playerManager.selectVideoDecoder(it) },
                onSelectAudioDecoder = { playerManager.selectAudioDecoder(it) },
                onSelectAudioTrack = { playerManager.selectTrack(C.TRACK_TYPE_AUDIO, it) },
                onSelectVideoTrack = { playerManager.selectTrack(C.TRACK_TYPE_VIDEO, it) },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.MORE -> PlayerMoreMenuSheet(
                playbackSpeed = playbackState.playbackSpeed,
                aspectRatioMode = aspectMode,
                orientationMode = orientationMode,
                isCurrentlyLandscape = isCurrentlyLandscape,
                abLoopStartMs = playbackState.abLoopStartMs,
                abLoopEndMs = playbackState.abLoopEndMs,
                sleepTimerRemainingMin = sleepTimerRemainingMin,
                isMirrored = isMirrored,
                onSpeedChanged = { playerManager.setPlaybackSpeed(it) },
                onAspectChanged = { aspectMode = it },
                onOrientationModeChanged = onOrientationModeChanged,
                onToggleMirror = { isMirrored = !isMirrored },
                onRotateScreen = onRotateScreen,
                onSetLoopA = { playerManager.setAbLoopPoint(true) },
                onSetLoopB = { playerManager.setAbLoopPoint(false) },
                onClearLoop = { playerManager.clearAbLoop() },
                onSetSleepTimer = { mins ->
                    if (mins == null) {
                        sleepTimerEndMs = null
                        sleepTimerRemainingMin = null
                    } else {
                        sleepTimerEndMs = System.currentTimeMillis() + mins * 60_000L
                        sleepTimerRemainingMin = mins
                    }
                },
                onEnterPip = onEnterPip,
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.NONE -> Unit
        }
    }
}

@Composable
private fun BottomActionButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    accent: Color = CineColors.Cyan,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (highlighted) accent else Color.White,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 10.sp,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            color = if (highlighted) accent else CineColors.TextSecondary
        )
    }
}
