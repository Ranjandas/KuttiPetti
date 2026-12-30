package com.utube.tv.download

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.PowerManager
import android.util.Log
import com.utube.tv.data.AppDatabase
import com.utube.tv.data.AppStorage
import com.utube.tv.data.VideoEntity
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
data class UrlPreviewItem(
    val url: String,
    val title: String,
    val channelName: String,
    val durationSec: Long,
    val thumbnailUrl: String? = null
)

@Serializable
data class UrlPreviewResponse(
    val isPlaylist: Boolean,
    val title: String,
    val channelName: String,
    val items: List<UrlPreviewItem>
)

@Serializable
data class DownloadJobState(
    val id: String,
    val title: String,
    val url: String,
    val categoryName: String,
    val ownerProfileId: Long? = null,
    val quality: String,
    val status: String, // "queued" | "downloading" | "muxing" | "done" | "error"
    val progress: Int = 0,
    val phase: String = "Queued",
    val error: String? = null
)

class VideoDownloadManager(
    private val context: Context,
    private val db: AppDatabase,
    private val storage: AppStorage
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val semaphore = Semaphore(2)
    private val initMutex = Mutex()
    @Volatile
    private var initialized = false

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _jobs = MutableStateFlow<List<DownloadJobState>>(emptyList())
    val jobs: StateFlow<List<DownloadJobState>> = _jobs.asStateFlow()

    private suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (!initialized) {
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                initialized = true
            }
        }
    }

    fun updateYtDlp(): String {
        val status = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        val ver = runCatching { YoutubeDL.getInstance().versionName(context) }.getOrNull() ?: "latest"
        return "${status?.name ?: "DONE"} ($ver)"
    }

    fun currentYtDlpVersion(): String {
        return runCatching { YoutubeDL.getInstance().versionName(context) }.getOrNull() ?: "bundled"
    }

    fun fetchPreview(url: String): UrlPreviewResponse {
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("http")) { "Please enter a valid YouTube URL" }

        // Ensure yt-dlp is ready synchronously for playlists or metadata
        runCatching {
            YoutubeDL.getInstance().init(context)
            FFmpeg.getInstance().init(context)
            initialized = true
        }

        val isPlaylistUrl = cleanUrl.contains("list=") && !cleanUrl.contains("/watch?")
        return if (isPlaylistUrl) {
            fetchPlaylistPreviewViaYtDlp(cleanUrl)
        } else {
            // Fast path: oEmbed returns title, channel, and thumbnail in <0.5s with zero bot checks!
            fetchOEmbedPreview(cleanUrl) ?: fetchSingleVideoPreviewViaYtDlp(cleanUrl)
        }
    }

    private fun fetchOEmbedPreview(url: String): UrlPreviewResponse? {
        return try {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val obj = json.parseToJsonElement(body).jsonObject
                val title = obj["title"]?.jsonPrimitive?.content ?: return null
                val author = obj["author_name"]?.jsonPrimitive?.content ?: "YouTube"
                val thumb = obj["thumbnail_url"]?.jsonPrimitive?.content
                UrlPreviewResponse(
                    isPlaylist = false,
                    title = title,
                    channelName = author,
                    items = listOf(
                        UrlPreviewItem(
                            url = url,
                            title = title,
                            channelName = author,
                            durationSec = 0L,
                            thumbnailUrl = thumb
                        )
                    )
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchSingleVideoPreviewViaYtDlp(url: String): UrlPreviewResponse {
        val info = YoutubeDL.getInstance().getInfo(url)
        return UrlPreviewResponse(
            isPlaylist = false,
            title = info.title ?: "Untitled Video",
            channelName = info.uploader ?: "YouTube",
            items = listOf(
                UrlPreviewItem(
                    url = url,
                    title = info.title ?: "Untitled Video",
                    channelName = info.uploader ?: "YouTube",
                    durationSec = info.duration.toLong().coerceAtLeast(0L),
                    thumbnailUrl = info.thumbnail
                )
            )
        )
    }

    private fun fetchPlaylistPreviewViaYtDlp(url: String): UrlPreviewResponse {
        val req = YoutubeDLRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
        }
        val resp = YoutubeDL.getInstance().execute(req)
        val obj = json.parseToJsonElement(resp.out).jsonObject
        val plTitle = obj["title"]?.jsonPrimitive?.content ?: "Playlist"
        val plAuthor = obj["uploader"]?.jsonPrimitive?.content ?: "YouTube"
        val entries = obj["entries"]?.jsonArray.orEmpty().mapNotNull { el ->
            val e = el.jsonObject
            val id = e["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val itemUrl = e["url"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") }
                ?: "https://www.youtube.com/watch?v=$id"
            UrlPreviewItem(
                url = itemUrl,
                title = e["title"]?.jsonPrimitive?.content ?: "Untitled Video",
                channelName = e["uploader"]?.jsonPrimitive?.content ?: plAuthor,
                durationSec = e["duration"]?.jsonPrimitive?.longOrNull ?: 0L,
                thumbnailUrl = null
            )
        }
        return UrlPreviewResponse(
            isPlaylist = true,
            title = plTitle,
            channelName = plAuthor,
            items = entries
        )
    }

    fun enqueue(
        url: String,
        title: String,
        categoryName: String,
        ownerProfileId: Long?,
        quality: String
    ): DownloadJobState {
        val job = DownloadJobState(
            id = UUID.randomUUID().toString(),
            title = title,
            url = url,
            categoryName = categoryName,
            ownerProfileId = ownerProfileId,
            quality = quality,
            status = "queued",
            progress = 0,
            phase = "Queued"
        )
        _jobs.update { listOf(job) + it.take(39) }
        scope.launch {
            semaphore.withPermit {
                runDownloadJob(job)
            }
        }
        return job
    }

    private data class OEmbedMeta(
        val title: String,
        val channelName: String,
        val thumbPath: String?
    )

    private fun buildDownloadRequest(
        url: String,
        formatSelector: String,
        isBestHdr: Boolean,
        outTemplate: String,
        fastYoutubePath: Boolean
    ): YoutubeDLRequest = YoutubeDLRequest(url).apply {
        addOption("-f", formatSelector)
        addOption("--merge-output-format", if (isBestHdr) "mkv" else "mp4")
        if (fastYoutubePath) {
            addOption(
                "--extractor-args",
                "youtube:player_client=android_vr;player_skip=webpage,configs,initial_data"
            )
            addOption("--no-check-formats")
        }
        addOption("--concurrent-fragments", "16")
        addOption("--http-chunk-size", "10M")
        addOption("--buffer-size", "1M")
        addOption("--socket-timeout", "15")
        addOption("--no-playlist")
        addOption("--no-mtime")
        addOption("--no-update")
        addOption("--retries", "3")
        addOption("--fragment-retries", "3")
        addOption("--newline")
        addOption("-o", outTemplate)
    }

    private fun extractDurationSec(file: File): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000L).coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { mmr.release() }
        }
    }

    private suspend fun runDownloadJob(job: DownloadJobState) = coroutineScope {
        val outTemplate = File(storage.videosDir, "${job.id}.%(ext)s").absolutePath
        val expectedMp4 = File(storage.videosDir, "${job.id}.mp4")

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KuttiPetti:DownloadLock")
            ?.apply { setReferenceCounted(false) }

        try {
            runCatching { wakeLock?.acquire(30 * 60 * 1000L) }
            updateJob(job.id) { copy(status = "downloading", progress = 2, phase = "Connecting to YouTube...") }
            ensureInitialized()

            // Truly parallel oEmbed + thumbnail fetch alongside yt-dlp (zero startup delay)
            val metaDeferred = async(Dispatchers.IO) {
                var thumbPath: String? = null
                var channelName = "YouTube"
                var resolvedTitle = job.title
                runCatching {
                    val oembed = fetchOEmbedPreview(job.url)?.items?.firstOrNull()
                    if (oembed != null) {
                        if (oembed.title.isNotBlank()) resolvedTitle = oembed.title
                        if (oembed.channelName.isNotBlank()) channelName = oembed.channelName
                        oembed.thumbnailUrl?.let { tUrl ->
                            val dest = File(storage.thumbnailsDir, "${job.id}.jpg")
                            downloadSimple(tUrl, dest)
                            if (dest.exists()) thumbPath = dest.absolutePath
                        }
                    }
                }
                OEmbedMeta(resolvedTitle, channelName, thumbPath)
            }

            val maxHeight = when (job.quality.lowercase()) {
                "4k", "best" -> 2160
                "1080p" -> 1080
                "720p" -> 720
                "480p" -> 480
                else -> 1080
            }

            // For 4K/HDR, prefer best HDR/VP9/AV1/4K stream for OLED vibrancy;
            // for 1080p/720p/480p, prefer universal H.264/MP4 + M4A/AAC.
            val isBestHdr = job.quality.lowercase() in setOf("4k", "best")
            val formatSelector = if (isBestHdr) {
                "bestvideo[height<=$maxHeight][dynamic_range^=HDR]+bestaudio[ext=m4a]/" +
                    "bestvideo[height<=$maxHeight]+bestaudio[ext=m4a]/" +
                    "bestvideo[height<=$maxHeight]+bestaudio/" +
                    "best[height<=$maxHeight]"
            } else {
                "bestvideo[height<=$maxHeight][vcodec^=avc1]+bestaudio[ext=m4a]/" +
                    "bestvideo[height<=$maxHeight][ext=mp4]+bestaudio[ext=m4a]/" +
                    "best[height<=$maxHeight][ext=mp4]/" +
                    "best[height<=$maxHeight]"
            }

            val onProgressLine: (Float, Long, String) -> Unit = { progress, etaInSeconds, line ->
                val pct = progress.toInt().coerceIn(0, 99)
                val speedMatch = Regex("""at\s+([0-9.]+\s*[KMG]i?B/s)""").find(line)?.groupValues?.get(1)
                val phase = when {
                    line.contains("Merger", ignoreCase = true) || line.contains("ffmpeg", ignoreCase = true) ->
                        "Merging video + audio (ffmpeg)..."
                    speedMatch != null && etaInSeconds > 0 -> "$speedMatch · ${etaInSeconds}s left"
                    speedMatch != null -> "Downloading at $speedMatch..."
                    etaInSeconds > 0 -> "Downloading (${etaInSeconds}s left)..."
                    line.contains("[youtube]", ignoreCase = true) -> "Fetching stream info..."
                    line.contains("[info]", ignoreCase = true) -> "Starting download..."
                    else -> "Downloading with yt-dlp..."
                }
                updateJob(job.id) {
                    copy(
                        status = if (phase.startsWith("Merging")) "muxing" else "downloading",
                        progress = if (pct > 0) pct else this.progress,
                        phase = phase
                    )
                }
            }

            val isYouTubeUrl = job.url.contains("youtube.com", ignoreCase = true) ||
                job.url.contains("youtu.be", ignoreCase = true)

            if (isYouTubeUrl) {
                try {
                    val fastReq = buildDownloadRequest(job.url, formatSelector, isBestHdr, outTemplate, fastYoutubePath = true)
                    YoutubeDL.getInstance().execute(fastReq, job.id, onProgressLine)
                } catch (fastErr: Exception) {
                    Log.w("KuttiPettiDL", "Fast-path yt-dlp failed for ${job.url}, retrying default clients: ${fastErr.message}")
                    storage.videosDir.listFiles()
                        ?.filter { it.name.startsWith("${job.id}.") }
                        ?.forEach { runCatching { it.delete() } }
                    updateJob(job.id) { copy(phase = "Retrying with fallback client...") }
                    val fallbackReq = buildDownloadRequest(job.url, formatSelector, isBestHdr, outTemplate, fastYoutubePath = false)
                    YoutubeDL.getInstance().execute(fallbackReq, job.id, onProgressLine)
                }
            } else {
                val req = buildDownloadRequest(job.url, formatSelector, isBestHdr, outTemplate, fastYoutubePath = false)
                YoutubeDL.getInstance().execute(req, job.id, onProgressLine)
            }

            val meta = metaDeferred.await()

            val finalFile = if (expectedMp4.exists()) expectedMp4
            else storage.videosDir.listFiles()?.firstOrNull { it.nameWithoutExtension == job.id && it.isFile }
                ?: error("Downloaded file not found")

            val durationSec = extractDurationSec(finalFile)
            val resolvedQuality = when (job.quality.lowercase()) {
                "4k", "best" -> "4K/HDR"
                else -> job.quality
            }

            db.videoDao().insert(
                VideoEntity(
                    title = meta.title,
                    channelName = meta.channelName,
                    categoryName = job.categoryName,
                    ownerProfileId = job.ownerProfileId,
                    sourceUrl = job.url,
                    filePath = finalFile.absolutePath,
                    thumbnailPath = meta.thumbPath,
                    durationSec = durationSec,
                    qualityLabel = resolvedQuality,
                    sizeBytes = finalFile.length()
                )
            )

            updateJob(job.id) { copy(status = "done", progress = 100, phase = "Saved to TV library!") }
        } catch (e: Exception) {
            Log.e("KuttiPettiDL", "yt-dlp failed for ${job.url}", e)
            expectedMp4.delete()
            updateJob(job.id) {
                copy(
                    status = "error",
                    phase = "Failed",
                    error = e.message?.lines()?.lastOrNull { it.isNotBlank() } ?: "Download failed"
                )
            }
        } finally {
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
        }
    }

    private fun downloadSimple(url: String, dest: File) {
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val body = resp.body ?: return
            body.byteStream().use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
        }
    }

    private fun updateJob(id: String, transform: DownloadJobState.() -> DownloadJobState) {
        _jobs.update { list -> list.map { if (it.id == id) it.transform() else it } }
    }
}
