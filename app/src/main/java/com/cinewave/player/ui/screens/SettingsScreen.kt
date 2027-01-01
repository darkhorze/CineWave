package com.cinewave.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinewave.player.audio.AudioCapabilityReport
import com.cinewave.player.audio.CodecEntry
import com.cinewave.player.data.model.AudioEffectProfile
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.DecoderPreference
import com.cinewave.player.data.model.DecoderSettings
import com.cinewave.player.data.model.OrientationMode
import com.cinewave.player.ui.theme.CineColors

@Composable
fun SettingsScreen(
    audioSettings: AudioSettings,
    decoderSettings: DecoderSettings,
    capabilities: AudioCapabilityReport,
    codecs: List<CodecEntry>,
    onAudioSettingsChanged: (AudioSettings) -> Unit,
    onDecoderSettingsChanged: (DecoderSettings) -> Unit,
    onOpenSubtitlesLogin: (apiKey: String, user: String, pass: String) -> Unit,
    loginStatus: String?,
    onBack: () -> Unit
) {
    var apiKeyDraft by remember(decoderSettings.openSubtitlesApiKey) { mutableStateOf(decoderSettings.openSubtitlesApiKey) }
    var usernameDraft by remember(decoderSettings.openSubtitlesUsername) { mutableStateOf(decoderSettings.openSubtitlesUsername) }
    var passwordDraft by remember { mutableStateOf("") }
    var codecFilter by remember { mutableStateOf("All") }

    Scaffold(containerColor = CineColors.Obsidian) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = CineColors.TextPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Text("Settings & Codec Lab", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Default Audio DSP Profile
                SettingsSection("Default Audio & Surround Engine", Icons.Rounded.SurroundSound, CineColors.Cyan) {
                    Text(
                        "Output: ${capabilities.connectedOutputName} • Max ${capabilities.maxSampleRateHz / 1000} kHz (${capabilities.supportedEncodingsLabel}) • Spatializer: ${if (capabilities.spatializerSupported) "Supported" else "PCM DSP"}",
                        fontSize = 11.sp,
                        color = if (capabilities.usbDacConnected) CineColors.Emerald else CineColors.TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    AudioEffectProfile.entries.filter { it != AudioEffectProfile.CUSTOM }.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { profile ->
                                val sel = audioSettings.effectProfile == profile
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) CineColors.CyanSoft else CineColors.SurfaceHigh)
                                        .border(1.dp, if (sel) CineColors.Cyan else Color.Transparent, RoundedCornerShape(10.dp))
                                        .clickable { onAudioSettingsChanged(audioSettings.applyProfile(profile)) }
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        profile.displayName,
                                        fontSize = 12.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) CineColors.Cyan else CineColors.TextPrimary
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    SettingToggle(
                        "USB DAC 32-bit float Hi-Res output",
                        "Preserve precision for 24/32-bit FLAC, ALAC, TrueHD & DTS",
                        audioSettings.dacFloatOutputEnabled
                    ) { onAudioSettingsChanged(audioSettings.copy(dacFloatOutputEnabled = it)) }
                    SettingToggle(
                        "Auto bit-perfect bypass on DAC plug-in",
                        if (capabilities.bitPerfectSupported) "USB DAC supports Android 14+ Bit-Perfect mixer"
                        else "Bypasses EQ/DSP when a USB-C DAC is connected",
                        audioSettings.dacAutoBypassOnConnect
                    ) { onAudioSettingsChanged(audioSettings.copy(dacAutoBypassOnConnect = it)) }
                }

                // Default Decoders & Gestures
                SettingsSection("Playback & Decoder Engine", Icons.Rounded.Memory, CineColors.Amber) {
                    Text("Default Video Decoder", fontSize = 12.sp, color = CineColors.TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DecoderPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = decoderSettings.videoDecoderMode == pref,
                                onClick = { onDecoderSettingsChanged(decoderSettings.copy(videoDecoderMode = pref)) },
                                label = { Text(pref.shortLabel, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Default Audio Decoder", fontSize = 12.sp, color = CineColors.TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DecoderPreference.entries.forEach { pref ->
                            FilterChip(
                                selected = decoderSettings.audioDecoderMode == pref,
                                onClick = { onDecoderSettingsChanged(decoderSettings.copy(audioDecoderMode = pref)) },
                                label = { Text(pref.shortLabel, fontSize = 11.sp) }
                            )
                        }
                    }
                    SettingToggle("Auto-resume playback", "Remember exact position for every local file", decoderSettings.autoResumePlayback) {
                        onDecoderSettingsChanged(decoderSettings.copy(autoResumePlayback = it))
                    }
                    Text("Default Screen Orientation", fontSize = 12.sp, color = CineColors.TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OrientationMode.entries.forEach { mode ->
                            FilterChip(
                                selected = decoderSettings.defaultOrientationMode == mode,
                                onClick = {
                                    onDecoderSettingsChanged(
                                        decoderSettings.copy(
                                            defaultOrientationMode = mode,
                                            autoRotateLandscape = mode != OrientationMode.PORTRAIT
                                        )
                                    )
                                },
                                label = { Text(mode.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text(
                        decoderSettings.defaultOrientationMode.description,
                        fontSize = 10.sp,
                        color = CineColors.TextMuted,
                        lineHeight = 14.sp
                    )
                    SettingToggle("Touch swipe gestures", "Brightness, volume boost & horizontal seek scrub", decoderSettings.swipeGesturesEnabled) {
                        onDecoderSettingsChanged(decoderSettings.copy(swipeGesturesEnabled = it))
                    }
                    SettingToggle("Hold-to-2x speed boost", "Long press the video canvas for 2x playback", decoderSettings.longPressFastSpeed) {
                        onDecoderSettingsChanged(decoderSettings.copy(longPressFastSpeed = it))
                    }
                }

                // OpenSubtitles Account
                SettingsSection("OpenSubtitles.com Integration", Icons.Rounded.Key, CineColors.Emerald) {
                    Text(
                        "Enter a free API key from opensubtitles.com to search by file hash or movie title and download SRT/ASS/VTT subtitles straight into playback.",
                        fontSize = 11.sp,
                        color = CineColors.TextSecondary,
                        lineHeight = 16.sp
                    )
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("API Key (required)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CineColors.Emerald)
                    )
                    OutlinedTextField(
                        value = usernameDraft,
                        onValueChange = { usernameDraft = it },
                        label = { Text("Username (optional for higher quota)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passwordDraft,
                        onValueChange = { passwordDraft = it },
                        label = { Text("Password (optional)", fontSize = 12.sp) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                onDecoderSettingsChanged(
                                    decoderSettings.copy(
                                        openSubtitlesApiKey = apiKeyDraft.trim(),
                                        openSubtitlesUsername = usernameDraft.trim()
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Cyan, contentColor = CineColors.Obsidian),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Save Key", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                        Button(
                            onClick = { onOpenSubtitlesLogin(apiKeyDraft.trim(), usernameDraft.trim(), passwordDraft) },
                            enabled = apiKeyDraft.isNotBlank() && usernameDraft.isNotBlank() && passwordDraft.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Emerald, contentColor = CineColors.Obsidian),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    }
                    if (!loginStatus.isNullOrBlank()) {
                        Text(loginStatus, fontSize = 11.sp, color = CineColors.Amber)
                    } else if (decoderSettings.openSubtitlesJwtToken.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = CineColors.Emerald, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Signed in to OpenSubtitles", fontSize = 11.sp, color = CineColors.Emerald)
                        }
                    }
                }

                // Supported Codecs Lab
                SettingsSection("Codec & Hardware Inspector (${codecs.size})", Icons.Rounded.SpatialAudio, CineColors.DtsViolet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All", "FFmpeg", "Video", "Audio", "Subtitle").forEach { f ->
                            FilterChip(
                                selected = codecFilter == f,
                                onClick = { codecFilter = f },
                                label = { Text(f, fontSize = 11.sp) }
                            )
                        }
                    }
                    val visible = codecs.filter {
                        when (codecFilter) {
                            "FFmpeg" -> it.engine == "FFmpeg" || it.engine == "dav1d" || it.engine == "libass"
                            "Video" -> it.category == "Video"
                            "Audio" -> it.category == "Audio"
                            "Subtitle" -> it.category == "Subtitle"
                            else -> true
                        }
                    }.take(40)

                    visible.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CineColors.SurfaceHigh)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
                                Text(entry.mimeType, fontSize = 10.sp, color = CineColors.TextMuted)
                            }
                            val tagColor = when (entry.engine) {
                                "Hardware" -> CineColors.Emerald
                                "FFmpeg", "dav1d", "libass" -> CineColors.Cyan
                                else -> CineColors.Amber
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(tagColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(entry.engine, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = tagColor)
                            }
                        }
                    }
                }

                // Open source notices
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineColors.Surface)
                        .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Open-Source Engine Licenses", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "CineWave uses AndroidX Media3 (Apache 2.0) and NextLib Media3 Extensions (GPL-3.0) bundling FFmpeg (LGPLv3+), dav1d (BSD-2-Clause), and libass. " +
                            "Dolby & DTS modes are custom real-time PCM cinema DSP profiles designed for broad headphone and speaker compatibility.",
                        fontSize = 11.sp,
                        color = CineColors.TextMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CineColors.Surface)
            .border(1.dp, CineColors.GlassStroke, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CineColors.TextPrimary)
        }
        content()
    }
}

@Composable
private fun SettingToggle(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = CineColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Cyan, checkedThumbColor = CineColors.Obsidian)
        )
    }
}
