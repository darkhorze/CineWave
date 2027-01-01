package com.cinewave.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinewave.player.data.model.OnlineSubtitleItem
import com.cinewave.player.data.model.SUPPORTED_SUBTITLE_LANGUAGES
import com.cinewave.player.data.model.SubtitleEdgeStyle
import com.cinewave.player.data.model.SubtitleSettings
import com.cinewave.player.data.model.TrackInfo
import com.cinewave.player.ui.theme.CineColors
import com.cinewave.player.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSheet(
    subtitleTracks: List<TrackInfo>,
    subtitlesDisabled: Boolean,
    subtitleSettings: SubtitleSettings,
    initialSearchQuery: String,
    apiKey: String,
    onlineResults: List<OnlineSubtitleItem>,
    isSearching: Boolean,
    downloadingId: Long?,
    onlineStatusMessage: String?,
    onSelectTrack: (TrackInfo) -> Unit,
    onDisableSubtitles: () -> Unit,
    onPickLocalSubtitle: () -> Unit,
    onSubtitleSettingsChanged: (SubtitleSettings) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onSearchOnline: (query: String, languageCode: String, useHash: Boolean) -> Unit,
    onDownloadSubtitle: (OnlineSubtitleItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Tracks", "Download", "Style & Sync")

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ClosedCaption, null, tint = CineColors.Cyan, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Subtitles & Online Download", fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                            color = CineColors.Cyan
                        )
                    }
                }
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, fontSize = 12.sp, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> TracksTab(
                        subtitleTracks = subtitleTracks,
                        subtitlesDisabled = subtitlesDisabled,
                        onSelectTrack = onSelectTrack,
                        onDisableSubtitles = onDisableSubtitles,
                        onPickLocalSubtitle = onPickLocalSubtitle,
                        onOpenDownloadTab = { selectedTab = 1 }
                    )
                    1 -> OnlineDownloadTab(
                        initialQuery = initialSearchQuery,
                        preferredLang = subtitleSettings.preferredLanguageCode,
                        apiKey = apiKey,
                        results = onlineResults,
                        isSearching = isSearching,
                        downloadingId = downloadingId,
                        statusMessage = onlineStatusMessage,
                        onSaveApiKey = onSaveApiKey,
                        onLanguageSelected = { onSubtitleSettingsChanged(subtitleSettings.copy(preferredLanguageCode = it)) },
                        onSearch = onSearchOnline,
                        onDownload = onDownloadSubtitle
                    )
                    2 -> StyleSyncTab(subtitleSettings, onSubtitleSettingsChanged)
                }
            }
        }
    }
}

@Composable
private fun TracksTab(
    subtitleTracks: List<TrackInfo>,
    subtitlesDisabled: Boolean,
    onSelectTrack: (TrackInfo) -> Unit,
    onDisableSubtitles: () -> Unit,
    onPickLocalSubtitle: () -> Unit,
    onOpenDownloadTab: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onPickLocalSubtitle,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Load File", fontSize = 12.sp)
        }
        Button(
            onClick = onOpenDownloadTab,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Cyan, contentColor = CineColors.Obsidian)
        ) {
            Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Download", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    // Off option
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (subtitlesDisabled) CineColors.CyanSoft else CineColors.SurfaceHigh)
            .border(1.dp, if (subtitlesDisabled) CineColors.Cyan else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable { onDisableSubtitles() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.SubtitlesOff, null, tint = if (subtitlesDisabled) CineColors.Cyan else CineColors.TextSecondary)
        Spacer(Modifier.width(10.dp))
        Text("Off / Disable Subtitles", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (subtitlesDisabled) Icon(Icons.Rounded.CheckCircle, null, tint = CineColors.Cyan)
    }

    if (subtitleTracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CineColors.SurfaceHigh)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "No embedded subtitles in this video.\nUse \"Load File\" (.srt/.ass/.vtt) or \"Download\" online.",
                fontSize = 12.sp,
                color = CineColors.TextSecondary
            )
        }
    } else {
        subtitleTracks.forEach { track ->
            val selected = !subtitlesDisabled && track.isSelected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) CineColors.CyanSoft else CineColors.SurfaceHigh)
                    .border(1.dp, if (selected) CineColors.Cyan else Color.Transparent, RoundedCornerShape(12.dp))
                    .clickable { onSelectTrack(track) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
                    Text(
                        listOfNotNull(track.codecShortLabel.ifBlank { null }, track.language?.uppercase()).joinToString(" • "),
                        fontSize = 11.sp,
                        color = CineColors.TextSecondary
                    )
                }
                if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = CineColors.Cyan)
            }
        }
    }
}

@Composable
private fun OnlineDownloadTab(
    initialQuery: String,
    preferredLang: String,
    apiKey: String,
    results: List<OnlineSubtitleItem>,
    isSearching: Boolean,
    downloadingId: Long?,
    statusMessage: String?,
    onSaveApiKey: (String) -> Unit,
    onLanguageSelected: (String) -> Unit,
    onSearch: (query: String, lang: String, useHash: Boolean) -> Unit,
    onDownload: (OnlineSubtitleItem) -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var keyDraft by remember(apiKey) { mutableStateOf(apiKey) }
    var showKeyInput by remember { mutableStateOf(apiKey.isBlank()) }

    if (showKeyInput) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1A1712))
                .border(1.dp, CineColors.Amber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Key, null, tint = CineColors.Amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("OpenSubtitles.com API Key", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CineColors.Amber)
            }
            Text(
                "Create a free API consumer key at opensubtitles.com to enable online subtitle search & download.",
                fontSize = 11.sp,
                color = CineColors.TextSecondary
            )
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                placeholder = { Text("Paste API key", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CineColors.Amber,
                    unfocusedBorderColor = Color(0x44FFFFFF)
                )
            )
            Button(
                onClick = {
                    onSaveApiKey(keyDraft.trim())
                    if (keyDraft.isNotBlank()) showKeyInput = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Amber, contentColor = CineColors.Obsidian),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Save Key", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Movie / Episode Title", fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        trailingIcon = {
            if (isSearching) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CineColors.Cyan)
            } else {
                IconButton(onClick = { onSearch(query, preferredLang, true) }) {
                    Icon(Icons.Rounded.Search, "Search", tint = CineColors.Cyan)
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CineColors.Cyan,
            unfocusedBorderColor = Color(0x33FFFFFF)
        )
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SUPPORTED_SUBTITLE_LANGUAGES.forEach { lang ->
            FilterChip(
                selected = preferredLang == lang.code,
                onClick = { onLanguageSelected(lang.code) },
                label = { Text(lang.name, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CineColors.CyanSoft,
                    selectedLabelColor = CineColors.Cyan
                )
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onSearch(query, preferredLang, true) },
            enabled = !isSearching,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Cyan, contentColor = CineColors.Obsidian),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Hash + Title Search", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = { showKeyInput = !showKeyInput },
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Rounded.Key, null, modifier = Modifier.size(16.dp))
        }
    }

    if (!statusMessage.isNullOrBlank()) {
        Text(statusMessage, fontSize = 11.sp, color = CineColors.Amber, lineHeight = 15.sp)
    }

    results.forEach { item ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CineColors.SurfaceHigh)
                .clickable(enabled = downloadingId == null) { onDownload(item) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        item.releaseName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.hashMatched) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CineColors.Emerald.copy(alpha = 0.2f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("SYNC", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = CineColors.Emerald)
                        }
                    }
                    if (item.isTrusted) {
                        Icon(Icons.Rounded.Verified, null, tint = CineColors.Cyan, modifier = Modifier.size(13.dp))
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    listOfNotNull(
                        item.format,
                        item.language.uppercase(),
                        "↓ ${item.downloadCount}",
                        if (item.ratings > 0) "★ ${String.format("%.1f", item.ratings)}" else null,
                        if (item.hearingImpaired) "HI" else null
                    ).joinToString(" • "),
                    fontSize = 10.sp,
                    color = CineColors.TextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            if (downloadingId == item.fileId) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = CineColors.Cyan)
            } else {
                Icon(Icons.Rounded.CloudDownload, "Download subtitle", tint = CineColors.Cyan)
            }
        }
    }
}

@Composable
private fun StyleSyncTab(
    settings: SubtitleSettings,
    onSettingsChanged: (SubtitleSettings) -> Unit
) {
    // Timing Delay Stepper
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CineColors.SurfaceHigh)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Subtitle Sync Delay", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(FormatUtils.formatSignedDelay(settings.delayMs), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CineColors.Cyan)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-500L to "-500ms", -100L to "-100ms", 0L to "Reset", 100L to "+100ms", 500L to "+500ms").forEach { (delta, lbl) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF232736))
                        .clickable {
                            val next = if (delta == 0L) 0L else (settings.delayMs + delta).coerceIn(-10_000L, 10_000L)
                            onSettingsChanged(settings.copy(delayMs = next))
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
                }
            }
        }
    }

    // Font Size
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Text Size", fontSize = 12.sp, color = CineColors.TextSecondary)
        Text("${settings.fontSizeSp.toInt()} sp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CineColors.Cyan)
    }
    Slider(
        value = ((settings.fontSizeSp - 12f) / 28f).coerceIn(0f, 1f),
        onValueChange = { onSettingsChanged(settings.copy(fontSizeSp = 12f + it * 28f)) },
        colors = SliderDefaults.colors(thumbColor = CineColors.Cyan, activeTrackColor = CineColors.Cyan)
    )

    // Color swatches
    Text("Text Color", fontSize = 12.sp, color = CineColors.TextSecondary)
    val palette = listOf(0xFFFFFFFFL, 0xFFFFEB3BL, 0xFF00E5FFL, 0xFF69F0AEL, 0xFFFFAB40L)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        palette.forEach { hex ->
            val selected = settings.textColorHex == hex
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(if (selected) 2.5.dp else 1.dp, if (selected) CineColors.Cyan else Color(0x44FFFFFF), CircleShape)
                    .clickable { onSettingsChanged(settings.copy(textColorHex = hex)) }
            )
        }
    }

    // Edge style
    Text("Edge Style", fontSize = 12.sp, color = CineColors.TextSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SubtitleEdgeStyle.entries.forEach { style ->
            FilterChip(
                selected = settings.edgeStyle == style,
                onClick = { onSettingsChanged(settings.copy(edgeStyle = style)) },
                label = { Text(style.displayName, fontSize = 11.sp) }
            )
        }
    }

    // Background opacity & Position
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Background Box Opacity", fontSize = 12.sp, color = CineColors.TextSecondary)
        Text("${(settings.backgroundOpacity * 100).toInt()}%", fontSize = 12.sp, color = CineColors.Cyan)
    }
    Slider(
        value = settings.backgroundOpacity,
        onValueChange = { onSettingsChanged(settings.copy(backgroundOpacity = it)) },
        colors = SliderDefaults.colors(thumbColor = CineColors.Cyan, activeTrackColor = CineColors.Cyan)
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Bottom Margin", fontSize = 12.sp, color = CineColors.TextSecondary)
        Text("${(settings.bottomPaddingFraction * 100).toInt()}%", fontSize = 12.sp, color = CineColors.Cyan)
    }
    Slider(
        value = (settings.bottomPaddingFraction / 0.30f).coerceIn(0f, 1f),
        onValueChange = { onSettingsChanged(settings.copy(bottomPaddingFraction = it * 0.30f)) },
        colors = SliderDefaults.colors(thumbColor = CineColors.Cyan, activeTrackColor = CineColors.Cyan)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CineColors.SurfaceHigh)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Use Embedded ASS/SSA Styles", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("libass preserves karaoke, fonts & positioning", fontSize = 10.sp, color = CineColors.TextSecondary)
        }
        Switch(
            checked = settings.applyEmbeddedStyles,
            onCheckedChange = { onSettingsChanged(settings.copy(applyEmbeddedStyles = it)) },
            colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Cyan, checkedThumbColor = CineColors.Obsidian)
        )
    }
}
