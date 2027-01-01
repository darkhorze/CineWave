package com.cinewave.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Usb
import com.cinewave.player.audio.AudioCapabilityReport
import com.cinewave.player.data.model.AudioEffectProfile
import com.cinewave.player.data.model.AudioOutputRouting
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.ChannelMode
import com.cinewave.player.data.model.DolbyEffectMode
import com.cinewave.player.data.model.DtsEffectMode
import com.cinewave.player.data.model.EqPreset
import com.cinewave.player.ui.theme.CineColors
import com.cinewave.player.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsSheet(
    settings: AudioSettings,
    capabilities: AudioCapabilityReport,
    onSettingsChanged: (AudioSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Profiles", "3D / 7.1", "Dolby/DTS", "EQ", "DAC")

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
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (capabilities.usbDacConnected) Icons.Rounded.Usb else Icons.Rounded.SurroundSound,
                        null,
                        tint = if (capabilities.usbDacConnected) CineColors.Emerald else CineColors.Cyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Audio DSP & DAC Output", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${capabilities.connectedOutputName} • ${capabilities.maxSampleRateHz / 1000} kHz" +
                                if (capabilities.bitPerfectActive) " • Bit-Perfect" else if (capabilities.spatializerAvailable) " • Spatializer" else "",
                            fontSize = 11.sp,
                            color = if (capabilities.usbDacConnected) CineColors.Emerald else CineColors.TextSecondary
                        )
                    }
                }
                IconButton(onClick = { onSettingsChanged(AudioSettings()) }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Audio", tint = CineColors.TextSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = CineColors.Cyan,
                indicator = { positions ->
                    if (selectedTab < positions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                            color = if (selectedTab == 4) CineColors.Emerald else CineColors.Cyan
                        )
                    }
                }
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                title,
                                fontSize = 11.sp,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> ProfilesTab(settings, capabilities, onSettingsChanged)
                    1 -> SpatialTab(settings, capabilities, onSettingsChanged)
                    2 -> DolbyDtsTab(settings, capabilities, onSettingsChanged)
                    3 -> EqOutputTab(settings, onSettingsChanged)
                    4 -> DacOutputTab(settings, capabilities, onSettingsChanged)
                }
            }
        }
    }
}

@Composable
private fun ProfilesTab(
    settings: AudioSettings,
    capabilities: AudioCapabilityReport,
    onSettingsChanged: (AudioSettings) -> Unit
) {
    SurroundStageVisualizer(settings = settings)

    Text("Cinema & Surround Presets", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextSecondary)

    val profiles = AudioEffectProfile.entries.filter { it != AudioEffectProfile.CUSTOM }
    profiles.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { profile ->
                val selected = settings.effectProfile == profile
                val accent = when {
                    profile.name.startsWith("DTS") -> CineColors.DtsViolet
                    profile.name.startsWith("DOLBY") -> CineColors.Amber
                    else -> CineColors.Cyan
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) accent.copy(alpha = 0.16f) else CineColors.SurfaceHigh)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else Color(0x18FFFFFF),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSettingsChanged(settings.applyProfile(profile)) }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            profile.displayName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else CineColors.TextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = if (selected) 0.35f else 0.16f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(profile.badge, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = accent)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(profile.description, fontSize = 10.sp, lineHeight = 13.sp, color = CineColors.TextSecondary, maxLines = 2)
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }

    DspNoteBanner(
        hwDolby = capabilities.hardwareDolbyPresent,
        hwDts = capabilities.hardwareDtsPresent
    )
}

@Composable
private fun SpatialTab(
    settings: AudioSettings,
    capabilities: AudioCapabilityReport,
    onSettingsChanged: (AudioSettings) -> Unit
) {
    SurroundStageVisualizer(settings = settings)

    DspSwitchRow(
        title = "Virtual 7.1 Surround",
        subtitle = "8-speaker binaural ITD/ILD matrix with head-shadow filtering",
        checked = settings.virtual71Enabled,
        accent = CineColors.Cyan,
        onCheckedChange = {
            onSettingsChanged(settings.copy(virtual71Enabled = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
    )

    if (settings.virtual71Enabled) {
        DspSlider("Room Size", settings.virtual71RoomSize, "${(settings.virtual71RoomSize * 100).toInt()}%") {
            onSettingsChanged(settings.copy(virtual71RoomSize = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        DspSlider("Front Stage Width", settings.virtual71FrontWidth, "${(settings.virtual71FrontWidth * 100).toInt()}%") {
            onSettingsChanged(settings.copy(virtual71FrontWidth = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        DspSlider("Center Voice Boost", settings.virtual71CenterBoost, "${(settings.virtual71CenterBoost * 100).toInt()}%") {
            onSettingsChanged(settings.copy(virtual71CenterBoost = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        DspSlider("Side & Rear Surround Gain", settings.virtual71RearGain, "${(settings.virtual71RearGain * 100).toInt()}%") {
            onSettingsChanged(settings.copy(virtual71RearGain = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        DspSlider("LFE Subwoofer Level", settings.virtual71LfeGain, "${(settings.virtual71LfeGain * 100).toInt()}%") {
            onSettingsChanged(settings.copy(virtual71LfeGain = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
    }

    DspSwitchRow(
        title = "3D Surround Expansion",
        subtitle = "Haas early reflections + Mid/Side acoustic field widening",
        checked = settings.surround3dEnabled,
        accent = CineColors.Cyan,
        onCheckedChange = {
            onSettingsChanged(settings.copy(surround3dEnabled = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
    )

    if (settings.surround3dEnabled) {
        DspSlider("3D Immersion Depth", settings.surround3dDepth, "${(settings.surround3dDepth * 100).toInt()}%") {
            onSettingsChanged(settings.copy(surround3dDepth = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
    }

    DspSwitchRow(
        title = "Android Hardware Spatializer",
        subtitle = if (capabilities.spatializerSupported) {
            if (capabilities.spatializerEnabled) "Active on this device${if (capabilities.headTrackerAvailable) " + Head Tracking" else ""}"
            else "Supported by device — enable in system Sound settings"
        } else "Not reported on this device (using built-in PCM DSP)",
        checked = settings.useHardwareSpatializer,
        accent = CineColors.Emerald,
        onCheckedChange = { onSettingsChanged(settings.copy(useHardwareSpatializer = it)) }
    )
}

@Composable
private fun DolbyDtsTab(
    settings: AudioSettings,
    capabilities: AudioCapabilityReport,
    onSettingsChanged: (AudioSettings) -> Unit
) {
    // Dolby-style section
    SectionHeader("Dolby-Style Cinema Engine", CineColors.Amber, Icons.Rounded.SpatialAudio)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DolbyEffectMode.entries.forEach { mode ->
            val selected = settings.dolbyEffectMode == mode
            FilterChip(
                selected = selected,
                onClick = { onSettingsChanged(settings.copy(dolbyEffectMode = mode, effectProfile = AudioEffectProfile.CUSTOM)) },
                label = { Text(mode.displayName, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CineColors.AmberSoft,
                    selectedLabelColor = CineColors.Amber
                )
            )
        }
    }

    if (settings.dolbyEffectMode != DolbyEffectMode.OFF) {
        DspSlider("Dialog Enhancer (1.2–3.8 kHz)", settings.dolbyDialogEnhancer, "${(settings.dolbyDialogEnhancer * 100).toInt()}%", accent = CineColors.Amber) {
            onSettingsChanged(settings.copy(dolbyDialogEnhancer = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        DspSwitchRow(
            title = "Intelligent Cinema EQ",
            subtitle = "Dynamic tonal balance curve tailored to selected mode",
            checked = settings.dolbyIntelligentEq,
            accent = CineColors.Amber,
            onCheckedChange = { onSettingsChanged(settings.copy(dolbyIntelligentEq = it, effectProfile = AudioEffectProfile.CUSTOM)) }
        )
        DspSwitchRow(
            title = "Volume Leveler / Night DRC",
            subtitle = "Compresses loud explosions & lifts quiet dialogue",
            checked = settings.dolbyVolumeLeveler,
            accent = CineColors.Amber,
            onCheckedChange = { onSettingsChanged(settings.copy(dolbyVolumeLeveler = it, effectProfile = AudioEffectProfile.CUSTOM)) }
        )
    }

    Spacer(Modifier.height(6.dp))

    // DTS / DTS:X style section
    SectionHeader("DTS / DTS:X-Style Engine", CineColors.DtsViolet, Icons.Rounded.Headphones)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DtsEffectMode.entries.forEach { mode ->
            val selected = settings.dtsEffectMode == mode
            FilterChip(
                selected = selected,
                onClick = { onSettingsChanged(settings.copy(dtsEffectMode = mode, effectProfile = AudioEffectProfile.CUSTOM)) },
                label = { Text(mode.displayName, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CineColors.DtsViolet.copy(alpha = 0.22f),
                    selectedLabelColor = CineColors.DtsViolet
                )
            )
        }
    }

    if (settings.dtsEffectMode != DtsEffectMode.OFF) {
        DspSlider("TruBass Punch (72 Hz)", settings.dtsTruBass, "${(settings.dtsTruBass * 100).toInt()}%", accent = CineColors.DtsViolet) {
            onSettingsChanged(settings.copy(dtsTruBass = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        DspSlider("Definition & Transients", settings.dtsDefinition, "${(settings.dtsDefinition * 100).toInt()}%", accent = CineColors.DtsViolet) {
            onSettingsChanged(settings.copy(dtsDefinition = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
        if (settings.dtsEffectMode == DtsEffectMode.X_IMMERSIVE || settings.dtsEffectMode == DtsEffectMode.HEADPHONE_X) {
            DspSlider("Height Virtualizer (Overhead)", settings.dtsHeightVirtualizer, "${(settings.dtsHeightVirtualizer * 100).toInt()}%", accent = CineColors.DtsViolet) {
                onSettingsChanged(settings.copy(dtsHeightVirtualizer = it, effectProfile = AudioEffectProfile.CUSTOM))
            }
        }
    }

    DspNoteBanner(
        hwDolby = capabilities.hardwareDolbyPresent,
        hwDts = capabilities.hardwareDtsPresent
    )
}

@Composable
private fun EqOutputTab(
    settings: AudioSettings,
    onSettingsChanged: (AudioSettings) -> Unit
) {
    DspSwitchRow(
        title = "10-Band Graphic Equalizer",
        subtitle = "Drag curve nodes directly to sculpt frequency response",
        checked = settings.eqEnabled,
        accent = CineColors.Cyan,
        onCheckedChange = { onSettingsChanged(settings.copy(eqEnabled = it, effectProfile = AudioEffectProfile.CUSTOM)) }
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { preset ->
            val selected = settings.eqPreset == preset && settings.eqEnabled
            FilterChip(
                selected = selected,
                onClick = {
                    onSettingsChanged(
                        settings.copy(
                            eqEnabled = true,
                            eqPreset = preset,
                            eqBandsDb = preset.gainsDb,
                            effectProfile = AudioEffectProfile.CUSTOM
                        )
                    )
                },
                label = { Text(preset.displayName, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CineColors.CyanSoft,
                    selectedLabelColor = CineColors.Cyan
                )
            )
        }
    }

    EqualizerCurve(
        bandsDb = settings.eqBandsDb,
        enabled = settings.eqEnabled,
        onBandChanged = { idx, gainDb ->
            val updated = settings.eqBandsDb.toMutableList()
            while (updated.size < 10) updated.add(0f)
            updated[idx] = gainDb
            onSettingsChanged(
                settings.copy(
                    eqEnabled = true,
                    eqPreset = EqPreset.CUSTOM,
                    eqBandsDb = updated,
                    effectProfile = AudioEffectProfile.CUSTOM
                )
            )
        }
    )

    DspSlider("Bass Boost", settings.bassBoost, "${(settings.bassBoost * 100).toInt()}%") {
        onSettingsChanged(settings.copy(bassBoost = it, effectProfile = AudioEffectProfile.CUSTOM))
    }
    DspSlider("Treble Clarity", settings.trebleClarity, "${(settings.trebleClarity * 100).toInt()}%") {
        onSettingsChanged(settings.copy(trebleClarity = it, effectProfile = AudioEffectProfile.CUSTOM))
    }
    DspSlider(
        title = "Volume Boost (Soft-Limited Preamp)",
        value = ((settings.volumeBoostPercent - 100) / 100f).coerceIn(0f, 1f),
        label = "${settings.volumeBoostPercent}%",
        accent = if (settings.volumeBoostPercent > 150) CineColors.Amber else CineColors.Cyan
    ) { frac ->
        val pct = (100 + (frac * 100).toInt()).coerceIn(100, 200)
        onSettingsChanged(settings.copy(volumeBoostPercent = pct))
    }

    SectionHeader("Channel Mode", CineColors.Cyan, Icons.Rounded.Tune)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChannelMode.entries.forEach { mode ->
            FilterChip(
                selected = settings.channelMode == mode,
                onClick = { onSettingsChanged(settings.copy(channelMode = mode)) },
                label = { Text(mode.displayName, fontSize = 11.sp) }
            )
        }
    }

    DspSlider(
        title = "Stereo Balance (L / R)",
        value = (settings.stereoBalance + 1f) / 2f,
        label = when {
            settings.stereoBalance < -0.05f -> "L ${(-settings.stereoBalance * 100).toInt()}%"
            settings.stereoBalance > 0.05f -> "R ${(settings.stereoBalance * 100).toInt()}%"
            else -> "Center"
        }
    ) { frac ->
        onSettingsChanged(settings.copy(stereoBalance = (frac * 2f - 1f).coerceIn(-1f, 1f)))
    }

    DspSlider(
        title = "Audio Sync Delay",
        value = (settings.audioDelayMs / 2000f).coerceIn(0f, 1f),
        label = FormatUtils.formatSignedDelay(settings.audioDelayMs)
    ) { frac ->
        val ms = ((frac * 2000f).toLong() / 25L) * 25L
        onSettingsChanged(settings.copy(audioDelayMs = ms))
    }

    DspSwitchRow(
        title = "Loudness Normalization",
        subtitle = "Smooths sudden spikes across quiet & loud scenes",
        checked = settings.normalizeAudio,
        accent = CineColors.Emerald,
        onCheckedChange = { onSettingsChanged(settings.copy(normalizeAudio = it)) }
    )
}

@Composable
private fun DspSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CineColors.SurfaceHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = CineColors.TextSecondary, lineHeight = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CineColors.Obsidian,
                checkedTrackColor = accent
            )
        )
    }
}

@Composable
private fun DspSlider(
    title: String,
    value: Float,
    label: String,
    accent: Color = CineColors.Cyan,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontSize = 12.sp, color = CineColors.TextSecondary)
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF282D3B)
            )
        )
    }
}

@Composable
private fun SectionHeader(title: String, accent: Color, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent)
    }
}

@Composable
private fun DspNoteBanner(hwDolby: Boolean, hwDts: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF141722))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(
            "* Dolby & DTS presets apply real-time PCM cinema DSP (dialog enhancement, intelligent EQ, DRC leveling, TruBass & height virtualization). " +
                "AC-3 / E-AC-3 / DTS / TrueHD audio tracks decode natively via FFmpeg. " +
                "Device codecs: Dolby HW=${if (hwDolby) "Yes" else "FFmpeg"}, DTS HW=${if (hwDts) "Yes" else "FFmpeg"}.",
            fontSize = 10.sp,
            lineHeight = 14.sp,
            color = CineColors.TextMuted
        )
    }
}

@Composable
private fun DacOutputTab(
    settings: AudioSettings,
    capabilities: AudioCapabilityReport,
    onSettingsChanged: (AudioSettings) -> Unit
) {
    // Live DAC status hero card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (capabilities.usbDacConnected) Color(0xFF0E211C) else Color(0xFF141722))
            .border(
                width = 1.dp,
                color = if (capabilities.usbDacConnected) CineColors.Emerald.copy(alpha = 0.6f) else Color(0x28FFFFFF),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (capabilities.usbDacConnected) Icons.Rounded.Usb else Icons.Rounded.Headphones,
                    null,
                    tint = if (capabilities.usbDacConnected) CineColors.Emerald else CineColors.Cyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (capabilities.usbDacConnected) (capabilities.usbDacName ?: "USB DAC Connected")
                    else "No USB DAC Detected",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = CineColors.TextPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (capabilities.bitPerfectActive) CineColors.Emerald.copy(alpha = 0.25f)
                        else if (capabilities.usbDacConnected) CineColors.CyanSoft
                        else Color(0x22FFFFFF)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    when {
                        capabilities.bitPerfectActive -> "BIT-PERFECT"
                        capabilities.usbDacConnected -> "CONNECTED"
                        else -> "STANDBY"
                    },
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (capabilities.bitPerfectActive) CineColors.Emerald
                    else if (capabilities.usbDacConnected) CineColors.Cyan
                    else CineColors.TextMuted
                )
            }
        }
        Text(
            "Active: ${capabilities.connectedOutputName} • Max ${capabilities.maxSampleRateHz / 1000} kHz • ${capabilities.supportedEncodingsLabel}",
            fontSize = 11.sp,
            color = CineColors.TextSecondary
        )
        Text(
            if (capabilities.bitPerfectSupported) "Android 14+ Bit-Perfect USB mixer is supported by this DAC."
            else "Plug in any USB-C / OTG DAC dongle for automatic Hi-Res detection & routing.",
            fontSize = 10.sp,
            color = CineColors.TextMuted
        )
    }

    SectionHeader("Audio Output Routing", CineColors.Emerald, Icons.Rounded.Headphones)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AudioOutputRouting.entries.forEach { routing ->
            val selected = settings.audioOutputRouting == routing
            FilterChip(
                selected = selected,
                onClick = { onSettingsChanged(settings.copy(audioOutputRouting = routing)) },
                label = { Text(routing.displayName, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CineColors.Emerald.copy(alpha = 0.2f),
                    selectedLabelColor = CineColors.Emerald
                )
            )
        }
    }

    DspSwitchRow(
        title = "32-Bit Float Hi-Res Pipeline",
        subtitle = "Keeps 24/32-bit FLAC, ALAC, TrueHD & DTS in floating point (no 16-bit truncation)",
        checked = settings.dacFloatOutputEnabled,
        accent = CineColors.Emerald,
        onCheckedChange = { onSettingsChanged(settings.copy(dacFloatOutputEnabled = it)) }
    )

    DspSwitchRow(
        title = "Bit-Perfect Direct Bypass",
        subtitle = "Bypasses EQ, 3D, Dolby, DTS, DRC & volume limiter; requests Android 14+ USB Bit-Perfect mixer",
        checked = settings.dacBitPerfectMode,
        accent = CineColors.Amber,
        onCheckedChange = { onSettingsChanged(settings.copy(dacBitPerfectMode = it)) }
    )

    DspSwitchRow(
        title = "Auto-Bypass When DAC Plugs In",
        subtitle = "Automatically switches to pure Bit-Perfect bypass upon USB DAC connection",
        checked = settings.dacAutoBypassOnConnect,
        accent = CineColors.Cyan,
        onCheckedChange = { onSettingsChanged(settings.copy(dacAutoBypassOnConnect = it)) }
    )

    DspSwitchRow(
        title = "Audiophile Headphone Crossfeed",
        subtitle = "Subtle 700 Hz Meier-style stereo blend for open-back & studio DAC headphones (no reverb)",
        checked = settings.dacHeadphoneCrossfeed,
        accent = CineColors.Cyan,
        onCheckedChange = {
            onSettingsChanged(settings.copy(dacHeadphoneCrossfeed = it, effectProfile = AudioEffectProfile.CUSTOM))
        }
    )

    if (settings.dacHeadphoneCrossfeed && !settings.dacBitPerfectMode) {
        DspSlider(
            title = "Crossfeed Natural Blend",
            value = settings.dacCrossfeedLevel,
            label = "${(settings.dacCrossfeedLevel * 100).toInt()}%",
            accent = CineColors.Cyan
        ) { onSettingsChanged(settings.copy(dacCrossfeedLevel = it)) }
    }

    if (capabilities.connectedDevices.isNotEmpty()) {
        Text("Detected Output Devices", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextSecondary)
        capabilities.connectedDevices.forEach { dev ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CineColors.SurfaceHigh)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(dev.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
                    Text(
                        "${dev.typeLabel} • ${dev.maxSampleRateHz / 1000} kHz • ${dev.supportedEncodingsLabel} • ${dev.maxChannels}ch",
                        fontSize = 10.sp,
                        color = CineColors.TextMuted
                    )
                }
                if (dev.isUsbDac) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(CineColors.Emerald.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (dev.bitPerfectSupported) "USB • BP" else "USB DAC",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CineColors.Emerald
                        )
                    }
                }
            }
        }
    }
}
