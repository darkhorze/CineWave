package com.cinewave.player.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.VideoFolder
import com.cinewave.player.data.model.VideoItem
import com.cinewave.player.ui.theme.CineColors
import com.cinewave.player.util.FormatUtils

@Composable
fun LibraryScreen(
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    recentUris: List<String>,
    audioSettings: AudioSettings,
    hasStoragePermission: Boolean,
    isLoading: Boolean,
    loadThumbnail: suspend (VideoItem) -> Bitmap?,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onPickSingleFile: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var openedFolder by remember { mutableStateOf<VideoFolder?>(null) }

    val tabs = listOf("All Videos", "Folders", "Recent", "Unwatched")

    val filteredVideos = remember(videos, searchQuery, selectedTab, recentUris, openedFolder) {
        val base = when {
            openedFolder != null -> openedFolder!!.videos
            selectedTab == 2 -> recentUris.mapNotNull { uri -> videos.find { it.uriString == uri } }
            selectedTab == 3 -> videos.filter { !it.isWatched }
            else -> videos
        }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.fileName.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    val continueWatching = remember(videos, recentUris) {
        recentUris.mapNotNull { uri -> videos.find { it.uriString == uri && it.lastPositionMs > 1_500L && !it.isWatched } }
            .ifEmpty { videos.filter { it.lastPositionMs > 1_500L && !it.isWatched } }
            .take(8)
    }

    Scaffold(
        containerColor = CineColors.Obsidian,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onPickSingleFile,
                containerColor = CineColors.Cyan,
                contentColor = CineColors.Obsidian,
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = "Open file")
                    Spacer(Modifier.width(8.dp))
                    Text("Open File", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(listOf(CineColors.Cyan, Color(0xFF007799)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = CineColors.Obsidian, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("CineWave", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = CineColors.TextPrimary)
                        val badge = audioSettings.activeBadge
                        Text(
                            if (badge != null) "FFmpeg All-Codec • DSP: $badge" else "FFmpeg + dav1d • All Codecs",
                            fontSize = 10.sp,
                            color = if (badge != null) CineColors.Amber else CineColors.Cyan
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" }) {
                        Icon(Icons.Rounded.Search, "Search", tint = CineColors.TextPrimary)
                    }
                    IconButton(onClick = { isGridView = !isGridView }) {
                        Icon(
                            if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                            "Toggle layout",
                            tint = CineColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onAddFolder) {
                        Icon(Icons.Rounded.CreateNewFolder, "Add folder", tint = CineColors.TextPrimary)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, "Settings", tint = CineColors.TextPrimary)
                    }
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search movies, folders, formats (mkv, avi)...", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CineColors.Cyan,
                        unfocusedBorderColor = Color(0x28FFFFFF),
                        focusedContainerColor = CineColors.Surface,
                        unfocusedContainerColor = CineColors.Surface
                    )
                )
            }

            // Filter tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (openedFolder != null) {
                    FilterChip(
                        selected = true,
                        onClick = { openedFolder = null },
                        label = { Text("← ${openedFolder!!.name}", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CineColors.AmberSoft,
                            selectedLabelColor = CineColors.Amber
                        )
                    )
                } else {
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CineColors.CyanSoft,
                                selectedLabelColor = CineColors.Cyan
                            )
                        )
                    }
                }
            }

            // Permission Banner if not granted yet
            if (!hasStoragePermission) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF131926))
                        .border(1.dp, CineColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VideoLibrary, null, tint = CineColors.Cyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Access Your Local Videos", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Grant video access to scan all local movies, or tap \"Open File\" / \"Add Folder\" to play MKV, AVI, FLV, WMV, TS, AV1 & HEVC files via the system picker.",
                        fontSize = 12.sp,
                        color = CineColors.TextSecondary,
                        lineHeight = 16.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRequestPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Cyan, contentColor = CineColors.Obsidian),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Allow Access", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onAddFolder, shape = RoundedCornerShape(10.dp)) {
                            Text("Pick Folder", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Content
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CineColors.Cyan)
                    }
                }
                openedFolder == null && selectedTab == 1 -> {
                    if (folders.isEmpty()) {
                        EmptyLibraryState(onPickSingleFile, onAddFolder, onRefresh)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(folders, key = { it.path }) { folder ->
                                FolderCard(folder = folder, onClick = { openedFolder = folder })
                            }
                        }
                    }
                }
                filteredVideos.isEmpty() -> {
                    EmptyLibraryState(onPickSingleFile, onAddFolder, onRefresh)
                }
                isGridView -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredVideos, key = { it.id }) { item ->
                            VideoGridCard(item, loadThumbnail) { onOpenVideo(item) }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 6.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (openedFolder == null && selectedTab == 0 && searchQuery.isBlank() && continueWatching.isNotEmpty()) {
                            item {
                                Text(
                                    "Continue Watching",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(continueWatching, key = { "cw_${it.id}" }) { item ->
                                        ContinueWatchingCard(item, loadThumbnail) { onOpenVideo(item) }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "All Videos (${filteredVideos.size})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }
                        }
                        items(filteredVideos, key = { it.id }) { item ->
                            VideoListCard(
                                item = item,
                                loadThumbnail = loadThumbnail,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onClick = { onOpenVideo(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: VideoItem,
    loadThumbnail: suspend (VideoItem) -> Bitmap?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.Surface)
            .border(1.dp, CineColors.GlassStroke, RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        VideoThumbnailBox(
            item = item,
            loadThumbnail = loadThumbnail,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )
        Column(modifier = Modifier.padding(10.dp)) {
            Text(item.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "Resume at ${FormatUtils.formatDuration(item.lastPositionMs)}",
                fontSize = 10.sp,
                color = CineColors.Cyan
            )
        }
    }
}

@Composable
private fun VideoListCard(
    item: VideoItem,
    loadThumbnail: suspend (VideoItem) -> Bitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.Surface)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoThumbnailBox(
            item = item,
            loadThumbnail = loadThumbnail,
            modifier = Modifier
                .width(128.dp)
                .height(74.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = CineColors.TextPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.extension.isNotBlank()) {
                    MetaBadge(item.extension, CineColors.Cyan)
                }
                if (item.resolutionLabel.isNotBlank()) {
                    MetaBadge(item.resolutionLabel, CineColors.Amber)
                }
                Text(FormatUtils.formatFileSize(item.sizeBytes), fontSize = 11.sp, color = CineColors.TextSecondary)
            }
            Text(item.folderName, fontSize = 10.sp, color = CineColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VideoGridCard(
    item: VideoItem,
    loadThumbnail: suspend (VideoItem) -> Bitmap?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.Surface)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        VideoThumbnailBox(
            item = item,
            loadThumbnail = loadThumbnail,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
        )
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.extension.isNotBlank()) MetaBadge(item.extension, CineColors.Cyan)
                if (item.resolutionLabel.isNotBlank()) MetaBadge(item.resolutionLabel, CineColors.Amber)
                Text(FormatUtils.formatFileSize(item.sizeBytes), fontSize = 10.sp, color = CineColors.TextMuted)
            }
        }
    }
}

@Composable
private fun VideoThumbnailBox(
    item: VideoItem,
    loadThumbnail: suspend (VideoItem) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(item.uriString) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uriString) {
        bitmap = loadThumbnail(item)
    }

    Box(modifier = modifier.background(Color(0xFF1A1E2B))) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Rounded.Movie,
                null,
                tint = Color(0x44FFFFFF),
                modifier = Modifier
                    .size(30.dp)
                    .align(Alignment.Center)
            )
        }

        // Bottom gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
        )

        if (item.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(FormatUtils.formatDuration(item.durationMs), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }

        if (item.progressFraction > 0.01f) {
            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter),
                color = CineColors.Cyan,
                trackColor = Color(0x55FFFFFF)
            )
        }
    }
}

@Composable
private fun FolderCard(folder: VideoFolder, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.Surface)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CineColors.AmberSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Folder, null, tint = CineColors.Amber)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(folder.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${folder.count} video${if (folder.count == 1) "" else "s"} • ${FormatUtils.formatFileSize(folder.totalSizeBytes)}",
                fontSize = 12.sp,
                color = CineColors.TextSecondary
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(
    onPickSingleFile: () -> Unit,
    onAddFolder: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(CineColors.SurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.SurroundSound, null, tint = CineColors.Cyan, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("No local videos found yet", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Open any local file (MKV, MP4, AVI, FLV, WMV, TS, WebM, MOV, RMVB) with FFmpeg software decoding and real-time Virtual 7.1, 3D, Dolby & DTS-style DSP.",
            fontSize = 12.sp,
            color = CineColors.TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onPickSingleFile,
                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Cyan, contentColor = CineColors.Obsidian),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.FileOpen, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Video", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onAddFolder, shape = RoundedCornerShape(12.dp)) {
                Text("Add Folder")
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = CineColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun MetaBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
