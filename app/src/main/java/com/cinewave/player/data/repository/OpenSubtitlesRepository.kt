package com.cinewave.player.data.repository

import android.content.Context
import android.net.Uri
import com.cinewave.player.BuildConfig
import com.cinewave.player.data.model.OnlineSubtitleItem
import com.cinewave.player.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Pure JVM implementation of the OpenSubtitles 64-bit movie hash algorithm:
 * fileSize + sum(little-endian uint64 chunks of first 64 KB and last 64 KB), mod 2^64.
 */
object OpenSubtitlesHashCalculator {
    private const val HASH_CHUNK_BYTES = 64 * 1024L

    fun computeFromChannel(channel: FileChannel): String? {
        val fileSize = channel.size()
        if (fileSize < HASH_CHUNK_BYTES * 2) return null

        var hash = fileSize
        val chunkSize = HASH_CHUNK_BYTES.toInt()
        val head = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        channel.position(0L)
        readFully(channel, head)
        head.flip()
        while (head.remaining() >= 8) {
            hash += head.long
        }

        val tail = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        channel.position(fileSize - HASH_CHUNK_BYTES)
        readFully(channel, tail)
        tail.flip()
        while (tail.remaining() >= 8) {
            hash += tail.long
        }

        return String.format(Locale.US, "%016x", hash)
    }

    private fun readFully(channel: FileChannel, buffer: ByteBuffer) {
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer)
            if (read == -1) break
        }
    }
}

sealed interface SubtitleApiResult<out T> {
    data class Success<T>(val value: T) : SubtitleApiResult<T>
    data class MissingApiKey(val message: String) : SubtitleApiResult<Nothing>
    data class RateLimited(val retryAfterSec: Int?, val message: String) : SubtitleApiResult<Nothing>
    data class Error(val message: String) : SubtitleApiResult<Nothing>
}

class OpenSubtitlesRepository(private val context: Context) {

    private val baseUrl = "https://api.opensubtitles.com/api/v1"
    private val userAgent = "CineWavePlayer v${BuildConfig.VERSION_NAME}"
    private val maxSubtitleBytes = 10 * 1024 * 1024L // 10 MB safety limit

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun computeMovieHash(videoUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openFileDescriptor(videoUri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).channel.use { channel ->
                    OpenSubtitlesHashCalculator.computeFromChannel(channel)
                }
            }
        }.getOrNull()
    }

    suspend fun login(apiKey: String, username: String, password: String): SubtitleApiResult<String> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isEmpty()) {
                return@withContext SubtitleApiResult.MissingApiKey("Enter an OpenSubtitles API key first.")
            }
            val bodyJson = """{"username":${jsonString(username.trim())},"password":${jsonString(password)}}"""
            val request = Request.Builder()
                .url("$baseUrl/login")
                .header("Api-Key", key)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()

            executeCall(request) { body ->
                val obj = json.parseToJsonElement(body).jsonObject
                val token = obj["token"]?.jsonPrimitive?.content.orEmpty()
                if (token.isNotBlank()) SubtitleApiResult.Success(token)
                else SubtitleApiResult.Error("Login succeeded without a session token.")
            }
        }

    suspend fun searchSubtitles(
        apiKey: String,
        jwtToken: String?,
        query: String,
        languageCode: String,
        movieHash: String? = null
    ): SubtitleApiResult<List<OnlineSubtitleItem>> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return@withContext SubtitleApiResult.MissingApiKey(
                "Add your free OpenSubtitles.com API key in Settings (or below) to search & download subtitles online."
            )
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty() && movieHash.isNullOrBlank()) {
            return@withContext SubtitleApiResult.Error("Enter a movie/episode title or open a local file to hash-match.")
        }

        val urlBuilder = "$baseUrl/subtitles".toHttpUrl().newBuilder()
        if (cleanQuery.isNotEmpty()) urlBuilder.addQueryParameter("query", cleanQuery)
        if (!movieHash.isNullOrBlank()) urlBuilder.addQueryParameter("moviehash", movieHash)
        if (languageCode.isNotBlank()) urlBuilder.addQueryParameter("languages", languageCode)
        urlBuilder.addQueryParameter("order_by", "download_count")
        urlBuilder.addQueryParameter("order_direction", "desc")

        val reqBuilder = Request.Builder()
            .url(urlBuilder.build())
            .header("Api-Key", key)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
        if (!jwtToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $jwtToken")
        }

        executeCall(reqBuilder.build()) { body ->
            val root = json.parseToJsonElement(body).jsonObject
            val dataArray = root["data"]?.jsonArray ?: return@executeCall SubtitleApiResult.Success(emptyList())
            val items = dataArray.mapNotNull { element ->
                val obj = element.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val attrs = obj["attributes"]?.jsonObject ?: return@mapNotNull null
                val files = attrs["files"]?.jsonArray
                val firstFile = files?.firstOrNull()?.jsonObject
                val fileId = firstFile?.get("file_id")?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                val fileName = firstFile["file_name"]?.jsonPrimitive?.content ?: "subtitle_$fileId.srt"
                val format = fileName.substringAfterLast('.', "srt").uppercase(Locale.US)
                SubtitleItemParser.fromAttributes(id, fileId, fileName, format, attrs)
            }
            SubtitleApiResult.Success(items)
        }
    }

    suspend fun downloadSubtitle(
        apiKey: String,
        jwtToken: String?,
        item: OnlineSubtitleItem
    ): SubtitleApiResult<Uri> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) {
            return@withContext SubtitleApiResult.MissingApiKey("OpenSubtitles API key is required to download subtitles.")
        }

        val payload = """{"file_id":${item.fileId},"sub_format":"${item.format.lowercase(Locale.US).ifBlank { "srt" }}"}"""
        val reqBuilder = Request.Builder()
            .url("$baseUrl/download")
            .header("Api-Key", key)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
        if (!jwtToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $jwtToken")
        }

        val linkResult = executeCall(reqBuilder.build()) { body ->
            val obj = json.parseToJsonElement(body).jsonObject
            val link = obj["link"]?.jsonPrimitive?.content
            val serverFileName = obj["file_name"]?.jsonPrimitive?.content ?: item.fileName
            if (link.isNullOrBlank()) {
                val msg = obj["message"]?.jsonPrimitive?.content ?: "No download link returned."
                SubtitleApiResult.Error(msg)
            } else {
                SubtitleApiResult.Success(link to serverFileName)
            }
        }

        val (downloadUrl, serverName) = when (linkResult) {
            is SubtitleApiResult.Success -> linkResult.value
            is SubtitleApiResult.MissingApiKey -> return@withContext linkResult
            is SubtitleApiResult.RateLimited -> return@withContext linkResult
            is SubtitleApiResult.Error -> return@withContext linkResult
        }

        // Fetch subtitle payload safely with size cap
        runCatching {
            val fileReq = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", userAgent)
                .get()
                .build()
            httpClient.newCall(fileReq).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SubtitleApiResult.Error("Subtitle download failed (HTTP ${response.code}).")
                }
                val contentLength = response.body?.contentLength() ?: -1L
                if (contentLength > maxSubtitleBytes) {
                    return@withContext SubtitleApiResult.Error("Subtitle file exceeds 10 MB limit.")
                }
                val bytes = response.body?.byteStream()?.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        total += n
                        if (total > maxSubtitleBytes) {
                            return@withContext SubtitleApiResult.Error("Subtitle file exceeds 10 MB limit.")
                        }
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                } ?: return@withContext SubtitleApiResult.Error("Empty subtitle response.")

                val dir = File(context.filesDir, "subtitles").apply { mkdirs() }
                val safeName = FormatUtils.sanitizeFileName(serverName, "sub_${item.fileId}.srt")
                val targetFile = File(dir, safeName)
                targetFile.writeBytes(bytes)
                SubtitleApiResult.Success(Uri.fromFile(targetFile))
            }
        }.getOrElse { ex ->
            SubtitleApiResult.Error("Download failed: ${ex.message ?: "Network error"}")
        }
    }

    private fun <T> executeCall(
        request: Request,
        parser: (String) -> SubtitleApiResult<T>
    ): SubtitleApiResult<T> {
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when (response.code) {
                    in 200..299 -> parser(body)
                    401, 403 -> SubtitleApiResult.MissingApiKey(
                        "Invalid or unauthorized OpenSubtitles API key / login (HTTP ${response.code})."
                    )
                    429 -> {
                        val retryAfter = response.header("Retry-After")?.toIntOrNull()
                        SubtitleApiResult.RateLimited(
                            retryAfterSec = retryAfter,
                            message = "OpenSubtitles rate limit reached${retryAfter?.let { " — retry in ${it}s" } ?: ""}."
                        )
                    }
                    else -> {
                        val msg = runCatching {
                            json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content
                        }.getOrNull() ?: "Server error (HTTP ${response.code})"
                        SubtitleApiResult.Error(msg)
                    }
                }
            }
        }.getOrElse { ex ->
            SubtitleApiResult.Error("Network error: ${ex.localizedMessage ?: "Unable to reach OpenSubtitles"}")
        }
    }

    private fun jsonString(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        return "\"$escaped\""
    }
}

private object SubtitleItemParser {
    fun fromAttributes(
        id: String,
        fileId: Long,
        fileName: String,
        format: String,
        attrs: JsonObject
    ): OnlineSubtitleItem {
        return OnlineSubtitleItem(
            id = id,
            fileId = fileId,
            fileName = fileName,
            releaseName = attrs["release"]?.jsonPrimitive?.content ?: fileName,
            language = attrs["language"]?.jsonPrimitive?.content ?: "en",
            format = format,
            downloadCount = attrs["download_count"]?.jsonPrimitive?.intOrNull ?: 0,
            ratings = attrs["ratings"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            hearingImpaired = attrs["hearing_impaired"]?.jsonPrimitive?.booleanOrNull ?: false,
            isTrusted = attrs["from_trusted"]?.jsonPrimitive?.booleanOrNull ?: false,
            hashMatched = attrs["moviehash_match"]?.jsonPrimitive?.booleanOrNull ?: false,
            fps = attrs["fps"]?.jsonPrimitive?.doubleOrNull ?: 0.0
        )
    }
}
