package com.utube.tv.server

import android.content.Context
import com.utube.tv.R
import com.utube.tv.data.AppDatabase
import com.utube.tv.data.AppSettings
import com.utube.tv.data.AppStorage
import com.utube.tv.data.CategoryEntity
import com.utube.tv.data.ProfileEntity
import com.utube.tv.download.DownloadJobState
import com.utube.tv.download.VideoDownloadManager
import io.ktor.http.ContentType
import io.ktor.http.Cookie
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.http.content.streamProvider
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

@Serializable
data class ProfileDto(
    val id: Long,
    val name: String,
    val avatarEmoji: String,
    val hasPhoto: Boolean,
    val dailyLimitMinutes: Int,
    val todayMinutes: Long,
    val weeklyMinutes: List<Long>,
    val weeklyLabels: List<String>
)

@Serializable
data class VideoDto(
    val id: Long,
    val title: String,
    val channelName: String,
    val categoryName: String,
    val ownerProfileId: Long?,
    val durationSec: Long,
    val qualityLabel: String,
    val sizeBytes: Long,
    val hasThumbnail: Boolean
)

@Serializable
data class VideoWatchStatDto(
    val profileId: Long,
    val videoId: Long,
    val title: String,
    val channelName: String,
    val watchCount: Int,
    val watchedSeconds: Long,
    val lastWatchedAt: Long,
    val isDeleted: Boolean,
    val hasThumbnail: Boolean
)

@Serializable
data class StateDto(
    val profiles: List<ProfileDto>,
    val categories: List<String>,
    val videos: List<VideoDto>,
    val jobs: List<DownloadJobState>,
    val autoplayNext: Boolean,
    val selectedTheme: String,
    val alwaysOnServer: Boolean,
    val maxRepeatsPerSession: Int,
    val watchTogetherEnabled: Boolean,
    val watchTogetherAllVideos: Boolean,
    val videoStats: List<VideoWatchStatDto>,
    val usedBytes: Long,
    val freeBytes: Long
)

@Serializable
data class PreviewRequest(val url: String)

@Serializable
data class EnqueueRequest(
    val url: String,
    val title: String,
    val categoryName: String,
    val ownerProfileId: Long? = null,
    val quality: String = "720p"
)

@Serializable
data class VideoUpdateRequest(
    val categoryName: String? = null,
    val ownerProfileId: Long? = null,
    val makeCommon: Boolean = false,
    val title: String? = null
)

@Serializable
data class CreateProfileRequest(
    val name: String,
    val avatarEmoji: String = "🦊",
    val dailyLimitMinutes: Int = 45
)

@Serializable
data class UpdateProfileRequest(
    val name: String? = null,
    val dailyLimitMinutes: Int? = null
)

@Serializable
data class CategoryRequest(val name: String)

@Serializable
data class SettingsRequest(
    val autoplayNext: Boolean? = null,
    val selectedTheme: String? = null,
    val alwaysOnServer: Boolean? = null,
    val maxRepeatsPerSession: Int? = null,
    val watchTogetherEnabled: Boolean? = null,
    val watchTogetherAllVideos: Boolean? = null
)

@Serializable
data class PairRequest(val pin: String)

@Serializable
data class AuthStatusDto(val paired: Boolean, val selectedTheme: String)

@Serializable
data class ErrorDto(val error: String)

class EmbeddedRemoteServer(
    private val appContext: Context,
    private val db: AppDatabase,
    private val storage: AppStorage,
    private val settings: AppSettings,
    private val downloadManager: VideoDownloadManager,
    val port: Int = 8080
) {
    private var engine: ApplicationEngine? = null

    val isRunning: Boolean
        get() = engine != null

    private fun ApplicationCall.isPaired(): Boolean {
        return settings.isValidAuthToken(request.cookies[AUTH_COOKIE])
    }

    @Synchronized
    fun start() {
        if (engine != null) return
        engine = embeddedServer(CIO, port = port, host = "0.0.0.0") {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
            }
            install(StatusPages) {
                exception<Throwable> { call, cause ->
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorDto(cause.message ?: "Unexpected error")
                    )
                }
            }
            intercept(ApplicationCallPipeline.Call) {
                val path = call.request.path()
                if (path.startsWith("/api/") && !path.startsWith("/api/auth/")) {
                    if (!call.isPaired()) {
                        call.respond(HttpStatusCode.Unauthorized, ErrorDto("Pairing required"))
                        finish()
                        return@intercept
                    }
                }
            }
            routing {
                get("/api/auth/status") {
                    call.respond(
                        AuthStatusDto(
                            paired = call.isPaired(),
                            selectedTheme = settings.selectedTheme.value
                        )
                    )
                }

                post("/api/auth/pair") {
                    val req = call.receive<PairRequest>()
                    if (!settings.verifyPin(req.pin)) {
                        return@post call.respond(
                            HttpStatusCode.Unauthorized,
                            ErrorDto("Incorrect PIN — check the 4-digit PIN on your TV.")
                        )
                    }
                    call.response.cookies.append(
                        Cookie(
                            name = AUTH_COOKIE,
                            value = settings.authToken,
                            maxAge = 365 * 24 * 60 * 60,
                            path = "/",
                            httpOnly = true,
                            extensions = mapOf("SameSite" to "Lax")
                        )
                    )
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                post("/api/auth/logout") {
                    call.response.cookies.append(
                        Cookie(
                            name = AUTH_COOKIE,
                            value = "",
                            maxAge = 0,
                            path = "/",
                            httpOnly = true,
                            extensions = mapOf("SameSite" to "Lax")
                        )
                    )
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                get("/") {
                    val html = withContext(Dispatchers.IO) {
                        appContext.assets.open("web/index.html").bufferedReader().use { it.readText() }
                    }
                    call.respondText(html, ContentType.Text.Html)
                }

                get("/share") {
                    val html = withContext(Dispatchers.IO) {
                        appContext.assets.open("web/index.html").bufferedReader().use { it.readText() }
                    }
                    call.respondText(html, ContentType.Text.Html)
                }

                get("/logo.webp") {
                    val bytes = withContext(Dispatchers.IO) {
                        appContext.assets.open("web/logo.webp").use { it.readBytes() }
                    }
                    call.respondBytes(bytes, ContentType("image", "webp"))
                }

                get("/fonts/fredoka.ttf") {
                    val bytes = withContext(Dispatchers.IO) {
                        appContext.resources.openRawResource(R.font.fredoka_bold).use { it.readBytes() }
                    }
                    call.respondBytes(bytes, ContentType("font", "ttf"))
                }

                get("/fonts/nunito.ttf") {
                    val bytes = withContext(Dispatchers.IO) {
                        appContext.resources.openRawResource(R.font.nunito_bold).use { it.readBytes() }
                    }
                    call.respondBytes(bytes, ContentType("font", "ttf"))
                }

                get("/manifest.json") {
                    val manifest = """
                        {
                          "name": "KuttiPetti Remote",
                          "short_name": "KuttiPetti",
                          "description": "Manage KuttiPetti kids TV videos, profiles, and themes.",
                          "start_url": "/",
                          "display": "standalone",
                          "orientation": "portrait",
                          "background_color": "#062016",
                          "theme_color": "#0B4F3B",
                          "icons": [
                            { "src": "/logo.webp", "sizes": "256x256", "type": "image/webp", "purpose": "any maskable" }
                          ],
                          "share_target": {
                            "action": "/share",
                            "method": "GET",
                            "params": {
                              "title": "title",
                              "text": "text",
                              "url": "url"
                            }
                          }
                        }
                    """.trimIndent()
                    call.respondText(manifest, ContentType.Application.Json)
                }

                get("/sw.js") {
                    val sw = """
                        self.addEventListener('install', (e) => self.skipWaiting());
                        self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
                        self.addEventListener('fetch', () => {});
                    """.trimIndent()
                    call.respondText(sw, ContentType.Application.JavaScript)
                }

                get("/api/state") {
                    call.respond(buildStateDto())
                }

                post("/api/preview") {
                    val req = call.receive<PreviewRequest>()
                    val preview = withContext(Dispatchers.IO) {
                        downloadManager.fetchPreview(req.url)
                    }
                    call.respond(preview)
                }

                post("/api/downloads") {
                    val req = call.receive<EnqueueRequest>()
                    val job = downloadManager.enqueue(
                        url = req.url,
                        title = req.title,
                        categoryName = req.categoryName.ifBlank { "Nature" },
                        ownerProfileId = req.ownerProfileId,
                        quality = req.quality
                    )
                    call.respond(HttpStatusCode.Accepted, job)
                }

                get("/api/downloads") {
                    call.respond(downloadManager.jobs.value)
                }

                patch("/api/videos/{id}") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorDto("Invalid ID"))
                    val existing = db.videoDao().getById(id)
                        ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorDto("Video not found"))
                    val req = call.receive<VideoUpdateRequest>()
                    val updatedOwner = if (req.makeCommon) null else (req.ownerProfileId ?: existing.ownerProfileId)
                    val updatedTitle = req.title?.takeIf { it.isNotBlank() } ?: existing.title
                    db.videoDao().update(
                        existing.copy(
                            title = updatedTitle,
                            categoryName = req.categoryName?.takeIf { it.isNotBlank() } ?: existing.categoryName,
                            ownerProfileId = updatedOwner
                        )
                    )
                    if (updatedTitle != existing.title) {
                        db.videoWatchStatsDao().syncVideoTitle(id, updatedTitle)
                    }
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                delete("/api/videos/{id}") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@delete call.respond(HttpStatusCode.BadRequest, ErrorDto("Invalid ID"))
                    val existing = db.videoDao().getById(id)
                    if (existing != null) {
                        runCatching { File(existing.filePath).delete() }
                        val hasStats = db.videoWatchStatsDao().getByVideoId(id).isNotEmpty()
                        if (hasStats) {
                            // Keep thumbnail + stats metadata for 30 days for the Extended Report
                            db.videoWatchStatsDao().markVideoDeleted(id, System.currentTimeMillis())
                        } else {
                            existing.thumbnailPath?.let { runCatching { File(it).delete() } }
                        }
                        db.videoDao().deleteById(id)
                    }
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                get("/api/videos/{id}/thumb") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@get call.respond(HttpStatusCode.BadRequest)
                    val thumbPath = db.videoDao().getById(id)?.thumbnailPath
                        ?: db.videoWatchStatsDao().getByVideoId(id)
                            .firstOrNull { !it.thumbnailPath.isNullOrBlank() }
                            ?.thumbnailPath
                    val file = thumbPath?.let { File(it) }
                    if (file != null && file.exists()) {
                        call.respondFile(file)
                    } else {
                        call.respond(HttpStatusCode.NotFound)
                    }
                }

                post("/api/profiles") {
                    val req = call.receive<CreateProfileRequest>()
                    require(req.name.isNotBlank()) { "Profile name cannot be empty" }
                    val newId = db.profileDao().insert(
                        ProfileEntity(
                            name = req.name.trim(),
                            avatarEmoji = req.avatarEmoji.ifBlank { "🦊" },
                            dailyLimitMinutes = req.dailyLimitMinutes.coerceIn(10, 300)
                        )
                    )
                    call.respond(HttpStatusCode.Created, mapOf("id" to newId))
                }

                patch("/api/profiles/{id}") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@patch call.respond(HttpStatusCode.BadRequest, ErrorDto("Invalid ID"))
                    val existing = db.profileDao().getById(id)
                        ?: return@patch call.respond(HttpStatusCode.NotFound, ErrorDto("Profile not found"))
                    val req = call.receive<UpdateProfileRequest>()
                    db.profileDao().update(
                        existing.copy(
                            name = req.name?.trim()?.takeIf { it.isNotBlank() } ?: existing.name,
                            dailyLimitMinutes = req.dailyLimitMinutes?.coerceIn(10, 300) ?: existing.dailyLimitMinutes
                        )
                    )
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                delete("/api/profiles/{id}") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@delete call.respond(HttpStatusCode.BadRequest, ErrorDto("Invalid ID"))
                    val existing = db.profileDao().getById(id)
                    if (existing != null) {
                        existing.photoPath?.let { runCatching { File(it).delete() } }
                        db.profileDao().delete(existing)
                    }
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                post("/api/profiles/{id}/photo") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@post call.respond(HttpStatusCode.BadRequest, ErrorDto("Invalid ID"))
                    val existing = db.profileDao().getById(id)
                        ?: return@post call.respond(HttpStatusCode.NotFound, ErrorDto("Profile not found"))

                    val multipart = call.receiveMultipart()
                    var savedFile: File? = null
                    multipart.forEachPart { part ->
                        if (part is PartData.FileItem) {
                            val dest = File(storage.profilesDir, "profile_${id}_${System.currentTimeMillis()}.jpg")
                            part.streamProvider().use { input ->
                                dest.outputStream().use { output -> input.copyTo(output) }
                            }
                            savedFile = dest
                        }
                        part.dispose()
                    }
                    val file = savedFile ?: return@post call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorDto("No image file uploaded")
                    )
                    existing.photoPath?.let { old ->
                        if (old != file.absolutePath) runCatching { File(old).delete() }
                    }
                    db.profileDao().update(existing.copy(photoPath = file.absolutePath))
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                get("/api/profiles/{id}/photo") {
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: return@get call.respond(HttpStatusCode.BadRequest)
                    val profile = db.profileDao().getById(id)
                    val file = profile?.photoPath?.let { File(it) }
                    if (file != null && file.exists()) {
                        call.respondBytes(file.readBytes(), ContentType.Image.JPEG)
                    } else {
                        call.respond(HttpStatusCode.NotFound)
                    }
                }

                post("/api/categories") {
                    val req = call.receive<CategoryRequest>()
                    val name = req.name.trim()
                    require(name.isNotBlank()) { "Category name cannot be empty" }
                    val order = db.categoryDao().getAll().size
                    db.categoryDao().insert(CategoryEntity(name = name, sortOrder = order))
                    call.respond(HttpStatusCode.Created, mapOf("ok" to true))
                }

                delete("/api/categories/{name}") {
                    val name = call.parameters["name"] ?: return@delete call.respond(HttpStatusCode.BadRequest)
                    db.categoryDao().deleteByName(name)
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                post("/api/settings") {
                    val req = call.receive<SettingsRequest>()
                    req.autoplayNext?.let { settings.setAutoplayNext(it) }
                    req.selectedTheme?.let { settings.setTheme(it) }
                    req.maxRepeatsPerSession?.let { settings.setMaxRepeatsPerSession(it) }
                    req.watchTogetherEnabled?.let { settings.setWatchTogetherEnabled(it) }
                    req.watchTogetherAllVideos?.let { settings.setWatchTogetherAllVideos(it) }
                    req.alwaysOnServer?.let { enabled ->
                        settings.setAlwaysOnServer(enabled)
                        if (enabled) {
                            RemoteServerService.start(appContext)
                        } else {
                            // Respond first, then stop the background service if turned off
                            call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                            launch(Dispatchers.IO) { RemoteServerService.stop(appContext) }
                            return@post
                        }
                    }
                    call.respond(HttpStatusCode.OK, mapOf("ok" to true))
                }

                post("/api/ytdlp/update") {
                    val result = withContext(Dispatchers.IO) {
                        downloadManager.updateYtDlp()
                    }
                    call.respond(HttpStatusCode.OK, mapOf("status" to result))
                }
            }
        }.start(wait = false)
    }

    @Synchronized
    fun stop() {
        runCatching { engine?.stop(200, 1000) }
        engine = null
    }

    companion object {
        private const val AUTH_COOKIE = "kp_auth"
    }

    private suspend fun buildStateDto(): StateDto {
        val today = LocalDate.now()
        val startDay = today.minusDays(6)
        val dayLabels = (0L..6L).map { offset ->
            val d = startDay.plusDays(offset)
            if (d == today) "Today" else d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        }

        val profiles = db.profileDao().getAll().map { p ->
            val entries = db.watchDailyDao().getSince(p.id, startDay.toEpochDay()).associateBy { it.dayEpoch }
            val weeklyMins = (0L..6L).map { offset ->
                val epoch = startDay.plusDays(offset).toEpochDay()
                (entries[epoch]?.watchedSeconds ?: 0L) / 60L
            }
            ProfileDto(
                id = p.id,
                name = p.name,
                avatarEmoji = p.avatarEmoji,
                hasPhoto = !p.photoPath.isNullOrBlank() && File(p.photoPath).exists(),
                dailyLimitMinutes = p.dailyLimitMinutes,
                todayMinutes = weeklyMins.lastOrNull() ?: 0L,
                weeklyMinutes = weeklyMins,
                weeklyLabels = dayLabels
            )
        }

        val videos = db.videoDao().getAll().map { v ->
            VideoDto(
                id = v.id,
                title = v.title,
                channelName = v.channelName,
                categoryName = v.categoryName,
                ownerProfileId = v.ownerProfileId,
                durationSec = v.durationSec,
                qualityLabel = v.qualityLabel,
                sizeBytes = v.sizeBytes,
                hasThumbnail = !v.thumbnailPath.isNullOrBlank() && File(v.thumbnailPath).exists()
            )
        }

        val videoStats = db.videoWatchStatsDao().getAll().map { s ->
            VideoWatchStatDto(
                profileId = s.profileId,
                videoId = s.videoId,
                title = s.videoTitle,
                channelName = s.channelName,
                watchCount = s.watchCount,
                watchedSeconds = s.watchedSeconds,
                lastWatchedAt = s.lastWatchedAt,
                isDeleted = s.deletedAt != null,
                hasThumbnail = !s.thumbnailPath.isNullOrBlank() && File(s.thumbnailPath).exists()
            )
        }

        return StateDto(
            profiles = profiles,
            categories = db.categoryDao().getAll().map { it.name },
            videos = videos,
            jobs = downloadManager.jobs.value,
            autoplayNext = settings.autoplayNext.value,
            selectedTheme = settings.selectedTheme.value,
            alwaysOnServer = settings.alwaysOnServer.value,
            maxRepeatsPerSession = settings.maxRepeatsPerSession.value,
            watchTogetherEnabled = settings.watchTogetherEnabled.value,
            watchTogetherAllVideos = settings.watchTogetherAllVideos.value,
            videoStats = videoStats,
            usedBytes = storage.totalUsedBytes(),
            freeBytes = storage.usableBytes()
        )
    }
}
