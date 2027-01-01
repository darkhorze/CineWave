package com.cinewave.player.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Size
import androidx.documentfile.provider.DocumentFile
import com.cinewave.player.data.model.VideoFolder
import com.cinewave.player.data.model.VideoItem
import io.github.anilbeesetti.nextlib.mediainfo.MediaThumbnailRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class LocalVideoRepository(private val context: Context) {

    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v",
        "3gp", "3g2", "ts", "m2ts", "mts", "vob", "ogv", "mpg",
        "mpeg", "divx", "xvid", "rmvb", "rm", "asf", "f4v", "mxf"
    )

    private val subtitleExtensions = setOf("srt", "ass", "ssa", "vtt", "ttml", "dfxp")

    suspend fun loadAllVideos(
        resumePositions: Map<String, Long>,
        safFolderUris: Set<String>
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, VideoItem>()
        queryMediaStore(resumePositions).forEach { result[it.uriString] = it }
        safFolderUris.forEach { treeUri ->
            querySafFolder(Uri.parse(treeUri), resumePositions).forEach { item ->
                if (!result.containsKey(item.uriString)) {
                    result[item.uriString] = item
                }
            }
        }
        result.values.sortedByDescending { it.dateModifiedSec }
    }

    private fun queryMediaStore(resumePositions: Map<String, Long>): List<VideoItem> {
        val videos = mutableListOf<VideoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val uriStr = contentUri.toString()
                    val fileName = cursor.getString(nameCol) ?: "video_$id.mp4"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: fileName.substringBeforeLast('.')
                    val rawPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath.trimEnd('/').ifBlank { "Device Storage" }
                    } else {
                        File(rawPath).parent.orEmpty().ifBlank { "Device Storage" }
                    }
                    val folderName = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: folderPath.substringAfterLast('/').ifBlank { "Videos" }

                    videos += VideoItem(
                        id = "ms_$id",
                        uriString = uriStr,
                        title = title,
                        fileName = fileName,
                        folderName = folderName,
                        folderPath = folderPath,
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                        width = cursor.getInt(widthCol).coerceAtLeast(0),
                        height = cursor.getInt(heightCol).coerceAtLeast(0),
                        mimeType = cursor.getString(mimeCol) ?: "video/*",
                        dateModifiedSec = cursor.getLong(dateCol),
                        lastPositionMs = resumePositions[uriStr] ?: 0L,
                        isFromSaf = false
                    )
                }
            }
        }
        return videos
    }

    private fun querySafFolder(treeUri: Uri, resumePositions: Map<String, Long>): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
            val folderLabel = root.name ?: "Added Folder"
            collectSafFiles(root, folderLabel, treeUri.toString(), resumePositions, list, depth = 0)
        }
        return list
    }

    private fun collectSafFiles(
        dir: DocumentFile,
        folderName: String,
        folderPath: String,
        resumePositions: Map<String, Long>,
        out: MutableList<VideoItem>,
        depth: Int
    ) {
        if (depth > 3 || out.size > 500) return
        val files = dir.listFiles()
        for (doc in files) {
            if (doc.isDirectory) {
                collectSafFiles(
                    doc,
                    doc.name ?: folderName,
                    "$folderPath/${doc.name.orEmpty()}",
                    resumePositions,
                    out,
                    depth + 1
                )
            } else if (doc.isFile) {
                val name = doc.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                val mime = doc.type.orEmpty()
                if (ext in videoExtensions || mime.startsWith("video/")) {
                    val uriStr = doc.uri.toString()
                    out += VideoItem(
                        id = "saf_${uriStr.hashCode()}",
                        uriString = uriStr,
                        title = name.substringBeforeLast('.'),
                        fileName = name,
                        folderName = folderName,
                        folderPath = folderPath,
                        durationMs = 0L,
                        sizeBytes = doc.length().coerceAtLeast(0L),
                        width = 0,
                        height = 0,
                        mimeType = mime.ifBlank { "video/*" },
                        dateModifiedSec = doc.lastModified() / 1000L,
                        lastPositionMs = resumePositions[uriStr] ?: 0L,
                        isFromSaf = true
                    )
                }
            }
        }
    }

    fun groupByFolder(videos: List<VideoItem>): List<VideoFolder> {
        return videos
            .groupBy { it.folderPath to it.folderName }
            .map { (key, list) -> VideoFolder(name = key.second, path = key.first, videos = list) }
            .sortedBy { it.name.lowercase(Locale.US) }
    }

    fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "file") {
            return File(uri.path.orEmpty()).name.ifBlank { "Local Video" }
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Local Video"
    }

    fun resolveFileSize(uri: Uri): Long {
        if (uri.scheme == "file") {
            return File(uri.path.orEmpty()).length()
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
                }
        }.getOrNull() ?: 0L
    }

    suspend fun findLocalSidecarSubtitles(videoUri: Uri, fileName: String, safFolders: Set<String>): List<Uri> =
        withContext(Dispatchers.IO) {
            val baseName = fileName.substringBeforeLast('.').lowercase(Locale.US)
            val found = mutableListOf<Uri>()
            if (videoUri.scheme == "file") {
                val parent = File(videoUri.path.orEmpty()).parentFile
                parent?.listFiles()?.forEach { file ->
                    val ext = file.extension.lowercase(Locale.US)
                    if (ext in subtitleExtensions && file.nameWithoutExtension.lowercase(Locale.US).startsWith(baseName)) {
                        found += Uri.fromFile(file)
                    }
                }
            }
            for (treeStr in safFolders) {
                runCatching {
                    val dir = DocumentFile.fromTreeUri(context, Uri.parse(treeStr)) ?: return@runCatching
                    dir.listFiles().forEach { doc ->
                        val docName = doc.name ?: return@forEach
                        val ext = docName.substringAfterLast('.', "").lowercase(Locale.US)
                        val docBase = docName.substringBeforeLast('.').lowercase(Locale.US)
                        if (doc.isFile && ext in subtitleExtensions && docBase.startsWith(baseName)) {
                            found += doc.uri
                        }
                    }
                }
            }
            found.distinct()
        }

    suspend fun loadThumbnail(item: VideoItem): Bitmap? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(item.uriString)
        // Fast path on API 29+ via ContentResolver for MediaStore items
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !item.isFromSaf && uri.scheme == "content") {
            val fast = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(480, 270), null)
            }.getOrNull()
            if (fast != null) return@withContext fast
        }
        // Fallback 1: MediaMetadataRetriever
        val platformThumb = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val targetUs = if (item.durationMs > 10_000L) (item.durationMs / 4L) * 1000L else 1_000_000L
                retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
        if (platformThumb != null) return@withContext platformThumb

        // Fallback 2: NextLib FFmpeg thumbnail retriever for MKV/AVI/FLV/WMV/AV1 containers
        runCatching {
            val fd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching null
            fd.use { pfd ->
                val retriever = MediaThumbnailRetriever()
                try {
                    retriever.setDataSource(pfd)
                    val duration = retriever.durationMillis
                    val posMs = if (duration > 10_000L) duration / 4L else 1_000L
                    retriever.getFrameAtTime(posMs)
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }.getOrNull()
    }
}
