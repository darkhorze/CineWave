package com.cinewave.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinewave.player.data.model.AspectRatioMode
import com.cinewave.player.data.model.DecoderPreference
import com.cinewave.player.data.model.OrientationMode
import com.cinewave.player.data.model.TrackInfo
import com.cinewave.player.player.PlayerPlaybackState
import com.cinewave.player.ui.theme.CineColors
import com.cinewave.player.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracksAndDecoderSheet(
    state: PlayerPlaybackState,
    onSelectVideoDecoder: (DecoderPreference) -> Unit,
    onSelectAudioDecoder: (DecoderPreference) -> Unit,
    onSelectAudioTrack: (TrackInfo) -> Unit,
    onSelectVideoTrack: (TrackInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CineColors.Surface,
        contentColor = CineColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, null, tint = CineColors.Cyan)
                Spacer(Modifier.width(8.dp))
                Text("Tracks & Decoder Engine", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            // Stream summary card
            val activeVideo = state.videoTracks.firstOrNull { it.isSelected }
            val activeAudio = state.audioTracks.firstOrNull { it.isSelected }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E111A))
                    .border(1.dp, CineColors.GlassStroke, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("LIVE STREAM INFO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CineColors.Cyan)
                Text(
                    "Video: ${activeVideo?.codecShortLabel ?: "—"}  •  ${state.videoWidth}x${state.videoHeight}" +
                        (activeVideo?.frameRate?.takeIf { it > 0f }?.let { " @ ${String.format("%.1f", it)} fps" } ?: "") +
                        "  •  Engine: ${state.activeVideoDecoderLabel}",
                    fontSize = 12.sp,
                    color = CineColors.TextPrimary
                )
                Text(
                    "Audio: ${activeAudio?.codecShortLabel ?: "—"}  •  ${activeAudio?.channelLayoutLabel.orEmpty()}" +
                        (activeAudio?.sampleRate?.takeIf { it > 0 }?.let { " @ ${it / 1000} kHz" } ?: "") +
                        "  •  Engine: ${state.activeAudioDecoderLabel}",
                    fontSize = 12.sp,
                    color = CineColors.TextPrimary
                )
                activeVideo?.bitrate?.takeIf { it > 0 }?.let {
                    Text("Video Bitrate: ${FormatUtils.formatBitrate(it)}", fontSize = 11.sp, color = CineColors.TextSecondary)
                }
            }

            Text("Video Decoder Mode", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecoderPreference.entries.forEach { pref ->
                    FilterChip(
                        selected = state.requestedVideoDecoder == pref,
                        onClick = { onSelectVideoDecoder(pref) },
                        label = { Text(pref.shortLabel, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CineColors.CyanSoft,
                            selectedLabelColor = CineColors.Cyan
                        )
                    )
                }
            }

            Text("Audio Decoder Mode", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecoderPreference.entries.forEach { pref ->
                    FilterChip(
                        selected = state.requestedAudioDecoder == pref,
                        onClick = { onSelectAudioDecoder(pref) },
                        label = { Text(pref.shortLabel, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CineColors.AmberSoft,
                            selectedLabelColor = CineColors.Amber
                        )
                    )
                }
            }

            if (state.audioTracks.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Audiotrack, null, tint = CineColors.Amber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Audio Tracks (${state.audioTracks.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                state.audioTracks.forEach { track ->
                    TrackRow(track = track, accent = CineColors.Amber, onClick = { onSelectAudioTrack(track) })
                }
            }

            if (state.videoTracks.size > 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Videocam, null, tint = CineColors.Cyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Video Tracks (${state.videoTracks.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                state.videoTracks.forEach { track ->
                    TrackRow(track = track, accent = CineColors.Cyan, onClick = { onSelectVideoTrack(track) })
                }
            }
        }
    }
}

@Composable
private fun TrackRow(track: TrackInfo, accent: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (track.isSelected) accent.copy(alpha = 0.16f) else CineColors.SurfaceHigh)
            .border(1.dp, if (track.isSelected) accent else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(track.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            val details = listOfNotNull(
                track.codecShortLabel.ifBlank { null },
                track.channelLayoutLabel.ifBlank { null },
                track.sampleRate.takeIf { it > 0 }?.let { "${it / 1000} kHz" },
                track.bitrate.takeIf { it > 0 }?.let { FormatUtils.formatBitrate(it) }
            ).joinToString(" • ")
            if (details.isNotEmpty()) {
                Text(details, fontSize = 11.sp, color = CineColors.TextSecondary)
            }
        }
        if (track.isSelected) Icon(Icons.Rounded.CheckCircle, null, tint = accent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerMoreMenuSheet(
    playbackSpeed: Float,
    aspectRatioMode: AspectRatioMode,
    orientationMode: OrientationMode,
    isCurrentlyLandscape: Boolean,
    abLoopStartMs: Long?,
    abLoopEndMs: Long?,
    sleepTimerRemainingMin: Int?,
    isMirrored: Boolean,
    onSpeedChanged: (Float) -> Unit,
    onAspectChanged: (AspectRatioMode) -> Unit,
    onOrientationModeChanged: (OrientationMode) -> Unit,
    onToggleMirror: () -> Unit,
    onRotateScreen: () -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onEnterPip: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CineColors.Surface,
        contentColor = CineColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Playback & Customization", fontSize = 18.sp, fontWeight = FontWeight.Bold)

            // Speed
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Speed, null, tint = CineColors.Cyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Playback Speed: ${String.format("%.2fx", playbackSpeed)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                    val sel = kotlin.math.abs(playbackSpeed - spd) < 0.02f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) CineColors.Cyan else CineColors.SurfaceHigh)
                            .clickable { onSpeedChanged(spd) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${if (spd % 1f == 0f) spd.toInt() else spd}x",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) CineColors.Obsidian else CineColors.TextPrimary
                        )
                    }
                }
            }

            // Screen Orientation (Sensor / Video / System / Landscape / Portrait)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ScreenRotation, null, tint = CineColors.Cyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Screen Orientation", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    if (isCurrentlyLandscape) "Now: Landscape" else "Now: Portrait",
                    fontSize = 11.sp,
                    color = CineColors.Cyan
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OrientationMode.entries.forEach { mode ->
                    val sel = orientationMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) CineColors.Cyan else CineColors.SurfaceHigh)
                            .clickable { onOrientationModeChanged(mode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            mode.shortLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) CineColors.Obsidian else CineColors.TextPrimary
                        )
                    }
                }
            }
            Text(
                orientationMode.description,
                fontSize = 10.sp,
                color = CineColors.TextMuted,
                lineHeight = 14.sp
            )

            // Aspect Ratio
            Text("Aspect Ratio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AspectRatioMode.entries.forEach { mode ->
                    val sel = aspectRatioMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) CineColors.Amber else CineColors.SurfaceHigh)
                            .clickable { onAspectChanged(mode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            mode.shortLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (sel) CineColors.Obsidian else CineColors.TextPrimary
                        )
                    }
                }
            }

            // Quick display actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPill("Flip L/P", false, Modifier.weight(1f)) { onRotateScreen(); onDismiss() }
                ActionPill(if (isMirrored) "Mirrored ✓" else "Mirror Flip", isMirrored, Modifier.weight(1f)) { onToggleMirror() }
                ActionPill("PiP Window", false, Modifier.weight(1f)) { onEnterPip(); onDismiss() }
            }

            // A-B Repeat Loop
            Text(
                "A-B Repeat Loop" + if (abLoopStartMs != null) " (${FormatUtils.formatDuration(abLoopStartMs)} → ${abLoopEndMs?.let { FormatUtils.formatDuration(it) } ?: "..."})" else "",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = CineColors.TextSecondary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPill("Set A", abLoopStartMs != null, Modifier.weight(1f), onSetLoopA)
                ActionPill("Set B", abLoopEndMs != null, Modifier.weight(1f), onSetLoopB)
                ActionPill("Clear", false, Modifier.weight(1f), onClearLoop)
            }

            // Sleep Timer
            Text(
                "Sleep Timer" + (sleepTimerRemainingMin?.let { " ($it min left)" } ?: ""),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = CineColors.TextSecondary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to "Off", 15 to "15m", 30 to "30m", 60 to "60m", 90 to "90m").forEach { (mins, lbl) ->
                    ActionPill(lbl, sleepTimerRemainingMin == mins && mins != null, Modifier.weight(1f)) {
                        onSetSleepTimer(mins)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) CineColors.CyanSoft else CineColors.SurfaceHigh)
            .border(1.dp, if (active) CineColors.Cyan else Color(0x18FFFFFF), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) CineColors.Cyan else CineColors.TextPrimary
        )
    }
}
