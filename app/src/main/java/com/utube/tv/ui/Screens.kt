package com.utube.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.utube.tv.BuildConfig
import com.utube.tv.R
import com.utube.tv.UTubeApp
import com.utube.tv.data.ProfileEntity
import com.utube.tv.data.VideoEntity
import com.utube.tv.server.RemoteServerService
import com.utube.tv.util.NetworkUtils
import com.utube.tv.util.QrCodeUtils
import com.utube.tv.util.ReleaseInfo
import com.utube.tv.util.TimeUtils
import com.utube.tv.util.UpdateChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

@Composable
fun ProfileAvatar(profile: ProfileEntity, size: Dp) {
    val photoFile = remember(profile.photoPath) {
        profile.photoPath?.let { File(it) }?.takeIf { it.exists() }
    }
    if (photoFile != null) {
        AsyncImage(
            model = photoFile,
            contentDescription = profile.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(Color(0xFFFBBF24), Color(0xFF10B981)))
                )
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
        ) {
            Text(text = profile.avatarEmoji, fontSize = (size.value * 0.48f).sp)
        }
    }
}

@Composable
fun ProfilePickerScreen(
    app: UTubeApp,
    profiles: List<ProfileEntity>,
    todayMinutesMap: Map<Long, Long>,
    onSelectProfile: (ProfileEntity) -> Unit,
    onSelectTogether: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenParentQr: () -> Unit
) {
    var parallaxX by remember { mutableFloatStateOf(0f) }
    var focusedAction by remember { mutableStateOf<String?>(null) }
    var holdingParent by remember { mutableStateOf(false) }
    val selectedThemeId by app.settings.selectedTheme.collectAsState()
    val watchTogetherEnabled by app.settings.watchTogetherEnabled.collectAsState()
    val currentTheme = remember(selectedThemeId) { ParallaxTheme.fromId(selectedThemeId) }
    val showTogetherCard = watchTogetherEnabled && profiles.size >= 2
    val totalCards = profiles.size + if (showTogetherCard) 1 else 0

    Box(modifier = Modifier.fillMaxSize()) {
        EnchantedForestParallaxStage(targetOffsetX = parallaxX, theme = currentTheme, showBottomScrim = true)

        // Subtle Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UTubeBrandLogo(iconSize = 44.dp, fontSize = 28.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val themes = ParallaxTheme.entries
                val nextTheme = themes[(themes.indexOf(currentTheme) + 1) % themes.size]
                GlassIconCircle(
                    icon = currentTheme.emoji,
                    onFocusChanged = { focused ->
                        if (focused) focusedAction = "theme"
                        else if (focusedAction == "theme") focusedAction = null
                    },
                    onClick = { app.settings.setTheme(nextTheme.id) }
                )
                GlassIconCircle(
                    icon = "🦉",
                    onFocusChanged = { focused ->
                        if (focused) focusedAction = "report"
                        else if (focusedAction == "report") focusedAction = null
                    },
                    onClick = onOpenReport
                )
                ParentGateCircle(
                    onFocusChanged = { focused ->
                        if (focused) focusedAction = "parent"
                        else if (focusedAction == "parent") focusedAction = null
                    },
                    onHoldingChanged = { holdingParent = it },
                    onTriggered = onOpenParentQr
                )
            }
        }

        val actionCaption = when {
            holdingParent -> "🔓 Keep holding..."
            focusedAction == "theme" -> "${currentTheme.displayName} · Switch Theme"
            focusedAction == "report" -> "Watch Report"
            focusedAction == "parent" -> "Hold OK for Parent"
            else -> null
        }
        if (actionCaption != null) {
            ActionFocusCaption(
                text = actionCaption,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 74.dp, end = 36.dp)
            )
        }

        // Bottom-anchored profile selection so the sunlit forest clearing stays open above
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Who's watching today?",
                style = TextStyle(
                    fontFamily = FredokaFont,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFFBEB),
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.72f),
                        offset = Offset(0f, 3f),
                        blurRadius = 10f
                    )
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                profiles.forEachIndexed { idx, profile ->
                    val watched = todayMinutesMap[profile.id] ?: 0L
                    val goal = profile.dailyLimitMinutes.toLong().coerceAtLeast(1L)
                    val over = watched > goal
                    var focused by remember { mutableStateOf(false) }

                    Surface(
                        color = Color.Black.copy(alpha = if (focused) 0.70f else 0.48f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            width = if (focused) 3.dp else 1.5.dp,
                            color = if (focused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.30f)
                        ),
                        modifier = Modifier
                            .width(196.dp)
                            .onFocusChanged {
                                focused = it.isFocused
                                if (it.isFocused && totalCards > 1) {
                                    parallaxX = (idx.toFloat() / (totalCards - 1) - 0.5f) * 1.4f
                                }
                            }
                            .focusable()
                            .clickable { onSelectProfile(profile) }
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileAvatar(profile, size = 84.dp)
                            Text(profile.name, color = Color.White, fontSize = 20.sp, fontFamily = FredokaFont, fontWeight = FontWeight.Bold)
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Today", fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
                                    Text(
                                        "${TimeUtils.formatMinutes(watched)} / ${goal}m",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (over) Color(0xFFFCD34D) else Color(0xFF6EE7B7)
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (watched.toFloat() / goal.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                                    color = if (over) Color(0xFFFBBF24) else Color(0xFF34D399),
                                    trackColor = Color.White.copy(alpha = 0.22f)
                                )
                            }
                        }
                    }
                }

                if (showTogetherCard) {
                    var focused by remember { mutableStateOf(false) }
                    val togetherIdx = profiles.size
                    val previewProfiles = profiles.take(3)
                    Surface(
                        color = Color.Black.copy(alpha = if (focused) 0.72f else 0.50f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            width = if (focused) 3.dp else 1.5.dp,
                            color = if (focused) Color(0xFFFDE047) else Color(0xFF34D399).copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .width(196.dp)
                            .onFocusChanged {
                                focused = it.isFocused
                                if (it.isFocused && totalCards > 1) {
                                    parallaxX = (togetherIdx.toFloat() / (totalCards - 1) - 0.5f) * 1.4f
                                }
                            }
                            .focusable()
                            .clickable { onSelectTogether() }
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.height(84.dp).fillMaxWidth()
                            ) {
                                val avatarSize = if (previewProfiles.size == 2) 56.dp else 46.dp
                                val step = if (previewProfiles.size == 2) 34.dp else 28.dp
                                val startOffset = -step * (previewProfiles.size - 1) / 2f
                                previewProfiles.forEachIndexed { i, p ->
                                    Box(modifier = Modifier.offset(x = startOffset + step * i)) {
                                        ProfileAvatar(p, size = avatarSize)
                                    }
                                }
                            }
                            Text("Together", color = Color.White, fontSize = 20.sp, fontFamily = FredokaFont, fontWeight = FontWeight.Bold)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "All ${profiles.size} kids",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6EE7B7)
                                )
                                Text(
                                    text = "Counts for each kid",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    app: UTubeApp,
    activeProfiles: List<ProfileEntity>,
    isTogether: Boolean,
    categories: List<String>,
    videos: List<VideoEntity>,
    todayMinutes: Long,
    onSwitchProfile: () -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onOpenReport: () -> Unit,
    onOpenParentQr: () -> Unit
) {
    val primaryProfile = activeProfiles.first()
    val activeProfileIds = remember(activeProfiles) { activeProfiles.map { it.id } }
    val profileNameMap = remember(activeProfiles) { activeProfiles.associate { it.id to it.name } }

    var selectedCategory by remember { mutableStateOf("All") }
    var parallaxX by remember { mutableFloatStateOf(0f) }
    var focusedAction by remember { mutableStateOf<String?>(null) }
    var holdingParent by remember { mutableStateOf(false) }
    val selectedThemeId by app.settings.selectedTheme.collectAsState()
    val maxRepeats by app.settings.maxRepeatsPerSession.collectAsState()
    val sessionPlayCounts by app.sessionPlayCounts.collectAsState()
    val currentTheme = remember(selectedThemeId) { ParallaxTheme.fromId(selectedThemeId) }

    LaunchedEffect(Unit) {
        app.ensureSessionRepeatDayCurrent()
    }

    val categoryFiltered = remember(videos, selectedCategory) {
        if (selectedCategory == "All") videos
        else videos.filter { it.categoryName.equals(selectedCategory, ignoreCase = true) }
    }
    val filtered = remember(categoryFiltered, maxRepeats, sessionPlayCounts, activeProfileIds) {
        if (maxRepeats <= 0) categoryFiltered
        else categoryFiltered.filter { video ->
            activeProfileIds.none { pid -> (sessionPlayCounts[pid to video.id] ?: 0) >= maxRepeats }
        }
    }
    val hiddenByRepeatCount = (categoryFiltered.size - filtered.size).coerceAtLeast(0)
    val allTabs = remember(categories) { listOf("All") + categories }

    val firstVideoFocusRequester = remember { FocusRequester() }
    var hasRequestedInitialVideoFocus by remember(activeProfileIds, isTogether) { mutableStateOf(false) }
    LaunchedEffect(filtered.isNotEmpty(), hasRequestedInitialVideoFocus) {
        if (filtered.isNotEmpty() && !hasRequestedInitialVideoFocus) {
            hasRequestedInitialVideoFocus = true
            delay(50)
            runCatching { firstVideoFocusRequester.requestFocus() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        EnchantedForestParallaxStage(targetOffsetX = parallaxX, theme = currentTheme, showBottomScrim = true)

        Column(modifier = Modifier.fillMaxSize()) {
            // Slim Glass Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    UTubeBrandLogo(iconSize = 32.dp, fontSize = 18.sp)

                    // Profile switch pill
                    Surface(
                        color = Color.Black.copy(alpha = 0.50f),
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (isTogether) Color(0xFF34D399).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.30f)
                        ),
                        modifier = Modifier.clickable { onSwitchProfile() }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isTogether) {
                                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                                    activeProfiles.take(3).forEach { p ->
                                        ProfileAvatar(p, size = 26.dp)
                                    }
                                }
                                Text("Together", color = Color(0xFF6EE7B7), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            } else {
                                ProfileAvatar(primaryProfile, size = 30.dp)
                                Text(primaryProfile.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("▾", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                    }

                    // Category chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(allTabs) { _, cat ->
                            val active = selectedCategory == cat
                            var focused by remember { mutableStateOf(false) }
                            Surface(
                                color = if (active) Color(0xFFFBBF24) else Color.Black.copy(alpha = if (focused) 0.65f else 0.42f),
                                shape = CircleShape,
                                border = BorderStroke(
                                    width = if (focused) 2.dp else 1.dp,
                                    color = if (focused) Color.White else Color.White.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .onFocusChanged { focused = it.isFocused }
                                    .focusable()
                                    .clickable { selectedCategory = cat }
                            ) {
                                Text(
                                    text = cat,
                                    color = if (active) Color(0xFF09090B) else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconCircle(
                        icon = "🦉",
                        onFocusChanged = { focused ->
                            if (focused) focusedAction = "report"
                            else if (focusedAction == "report") focusedAction = null
                        },
                        onClick = onOpenReport
                    )
                    ParentGateCircle(
                        onFocusChanged = { focused ->
                            if (focused) focusedAction = "parent"
                            else if (focusedAction == "parent") focusedAction = null
                        },
                        onHoldingChanged = { holdingParent = it },
                        onTriggered = onOpenParentQr
                    )
                }
            }

            // Open breathing middle — lets the Enchanted Forest, birds & animals shine!
            Spacer(modifier = Modifier.weight(1f))

            // Bottom Horizontal Video Rail
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val railTitle = buildString {
                        if (isTogether) {
                            append("Watching Together (${filtered.size})")
                        } else {
                            append("${primaryProfile.name}'s Videos & Common Favorites (${filtered.size})")
                        }
                        if (hiddenByRepeatCount > 0) {
                            append(" · $hiddenByRepeatCount resting")
                        }
                    }
                    Text(
                        text = railTitle,
                        style = TextStyle(
                            fontFamily = FredokaFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFFBEB),
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.75f),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f
                            )
                        )
                    )
                    Text(
                        text = "Press OK to play",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                }

                if (filtered.isEmpty()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .padding(horizontal = 32.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (hiddenByRepeatCount > 0) {
                                Text(
                                    "All videos in \"$selectedCategory\" are resting for today ($maxRepeats× limit reached)",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Pick another category or take a fun outdoor break!",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp
                                )
                            } else {
                                Text(
                                    "No videos yet in \"$selectedCategory\"",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Long-press \"🔒 Parent\" to open the QR code and add YouTube videos from your phone.",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, v -> v.id }) { idx, video ->
                            val ownerLabel = video.ownerProfileId?.let { profileNameMap[it] } ?: primaryProfile.name
                            VideoCard(
                                video = video,
                                profileName = ownerLabel,
                                modifier = if (idx == 0) Modifier.focusRequester(firstVideoFocusRequester) else Modifier,
                                onFocused = {
                                    parallaxX = if (filtered.size <= 1) 0f
                                    else (idx.toFloat() / (filtered.size - 1) - 0.5f) * 1.6f
                                },
                                onClick = { onPlayVideo(video, filtered) }
                            )
                        }
                    }
                }
            }
        }

        val homeCaption = when {
            holdingParent -> "🔓 Keep holding..."
            focusedAction == "report" -> if (isTogether) "Watch Report · All kids" else "Watch Report · ${TimeUtils.formatMinutes(todayMinutes)} today"
            focusedAction == "parent" -> "Hold OK for Parent"
            else -> null
        }
        if (homeCaption != null) {
            ActionFocusCaption(
                text = homeCaption,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 68.dp, end = 32.dp)
            )
        }
    }
}

@Composable
private fun VideoCard(
    video: VideoEntity,
    profileName: String,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val thumbFile = remember(video.thumbnailPath) {
        video.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Surface(
        color = Color.Black.copy(alpha = if (focused) 0.72f else 0.52f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (focused) 3.dp else 1.dp,
            color = if (focused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.25f)
        ),
        modifier = modifier
            .width(232.dp)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .clickable { onClick() }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF064E3B))
            ) {
                if (thumbFile != null) {
                    AsyncImage(
                        model = thumbFile,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(if (video.ownerProfileId == null) Color(0xFF10B981) else Color(0xFFFBBF24))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (video.ownerProfileId == null) "Common" else profileName,
                        color = if (video.ownerProfileId == null) Color.White else Color(0xFF09090B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = TimeUtils.formatDuration(video.durationSec),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = video.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${video.channelName} · ${video.categoryName}",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WatchReportScreen(
    app: UTubeApp,
    profiles: List<ProfileEntity>,
    initialProfileId: Long,
    onBack: () -> Unit
) {
    var selectedId by remember { mutableStateOf(initialProfileId) }
    val selectedProfile = profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
    val today = remember { LocalDate.now() }
    val startDay = remember(today) { today.minusDays(6) }

    val dailyEntries by remember(selectedProfile?.id) {
        selectedProfile?.let { app.database.watchDailyDao().observeSince(it.id, startDay.toEpochDay()) }
            ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    val entriesByDay = remember(dailyEntries) { dailyEntries.associateBy { it.dayEpoch } }
    val weeklyMins = (0L..6L).map { offset ->
        (entriesByDay[startDay.plusDays(offset).toEpochDay()]?.watchedSeconds ?: 0L) / 60L
    }
    val dayLabels = (0L..6L).map { offset ->
        val d = startDay.plusDays(offset)
        if (d == today) "Today" else d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    }
    val todayMins = weeklyMins.lastOrNull() ?: 0L
    val weeklyTotal = weeklyMins.sum()
    val goal = selectedProfile?.dailyLimitMinutes?.toLong() ?: 45L
    val diff = todayMins - goal
    val maxBar = maxOf(goal, 30L, weeklyMins.maxOrNull() ?: 30L)

    val selectedThemeId by app.settings.selectedTheme.collectAsState()
    val currentTheme = remember(selectedThemeId) { ParallaxTheme.fromId(selectedThemeId) }

    Box(modifier = Modifier.fillMaxSize()) {
        EnchantedForestParallaxStage(targetOffsetX = -0.25f, theme = currentTheme, showBottomScrim = true)

        Column(modifier = Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("🦉 Watch-Time & Nature Balance", color = Color(0xFFFFFBEB), fontSize = 24.sp, fontFamily = FredokaFont, fontWeight = FontWeight.Bold)
                    profiles.forEach { p ->
                        val active = p.id == selectedProfile?.id
                        Surface(
                            color = if (active) Color(0xFFFBBF24) else Color.Black.copy(alpha = 0.48f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.clickable { selectedId = p.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProfileAvatar(p, size = 22.dp)
                                Text(
                                    p.name,
                                    color = if (active) Color(0xFF09090B) else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                GlassActionPill(text = "← Back", onClick = onBack)
            }

            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                // Ollie the Owl Mascot Card
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(0.44f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.mascot_owl),
                                contentDescription = "Ollie the Owl",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(2.dp, Color(0xFFFCD34D), RoundedCornerShape(18.dp))
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (diff > 0) Color(0xFFFBBF24) else Color(0xFF34D399))
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        if (diff > 0) "Outdoor Play Time" else "Balanced Explorer",
                                        color = Color(0xFF09090B),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text("Ollie the Owl says:", color = Color.White, fontSize = 16.sp, fontFamily = FredokaFont, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val name = selectedProfile?.name ?: "friend"
                                Text(
                                    text = if (diff > 0) "Hey $name, let's give our eyes a nature break!"
                                    else "Hoo-ray, $name! Great screen-time balance!",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 17.sp,
                                    fontFamily = FredokaFont,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (diff > 0) {
                                        "You've watched ${TimeUtils.formatMinutes(todayMins)} today (${diff}m over your ${goal}m goal) and ${TimeUtils.formatMinutes(weeklyTotal)} this week. Real sunshine, grass, and games are even more fun — try trimming 10 minutes tomorrow!"
                                    } else {
                                        "You've watched ${TimeUtils.formatMinutes(todayMins)} today (${-diff}m left in your ${goal}m goal) and ${TimeUtils.formatMinutes(weeklyTotal)} this week. When you finish, let's step outside and listen for real birds!"
                                    },
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }
                }

                // Daily & Weekly Stats Card
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(0.56f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatTile("Today", TimeUtils.formatMinutes(todayMins), if (diff > 0) Color(0xFFFCD34D) else Color(0xFF6EE7B7), Modifier.weight(1f))
                            StatTile("This Week", TimeUtils.formatMinutes(weeklyTotal), Color.White, Modifier.weight(1f))
                            StatTile("Daily Avg", TimeUtils.formatMinutes(weeklyTotal / 7L), Color(0xFF7DD3FC), Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            weeklyMins.forEachIndexed { idx, mins ->
                                val over = mins > goal
                                val frac = (mins.toFloat() / maxBar.toFloat()).coerceIn(0.06f, 1f)
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text("${mins}m", color = if (idx == 6) Color(0xFFFDE047) else Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(28.dp)
                                            .fillMaxHeight(frac * 0.78f)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                            .background(if (over) Color(0xFFFBBF24) else Color(0xFF34D399))
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(dayLabels[idx], color = if (idx == 6) Color.White else Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = if (idx == 6) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
        Text(value, color = valueColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun VideoPlayerScreen(
    app: UTubeApp,
    profileIds: List<Long>,
    queue: List<VideoEntity>,
    startVideo: VideoEntity,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val autoplayNext by app.settings.autoplayNext.collectAsState()
    val maxRepeats by app.settings.maxRepeatsPerSession.collectAsState()
    var currentVideo by remember { mutableStateOf(startVideo) }
    var isPlaying by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setWakeMode(C.WAKE_MODE_LOCAL)
            playWhenReady = true
        }
    }

    LaunchedEffect(currentVideo.id) {
        exoPlayer.setMediaItem(MediaItem.fromUri(File(currentVideo.filePath).toURI().toString()))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        // Record play start in session repeat counter and persistent per-video watch stats
        app.recordSessionPlay(profileIds, currentVideo.id)
        for (pid in profileIds) {
            app.database.videoWatchStatsDao().recordPlayStart(pid, currentVideo)
        }
    }

    // Track real watch time every 5 seconds into Room (daily quota + per-video stats for all active kids)
    LaunchedEffect(exoPlayer, profileIds, currentVideo.id) {
        while (true) {
            delay(5000)
            if (exoPlayer.isPlaying) {
                val todayEpoch = LocalDate.now().toEpochDay()
                for (pid in profileIds) {
                    app.database.watchDailyDao().addSeconds(
                        profileId = pid,
                        dayEpoch = todayEpoch,
                        deltaSeconds = 5L
                    )
                    app.database.videoWatchStatsDao().addWatchedSeconds(
                        profileId = pid,
                        video = currentVideo,
                        deltaSeconds = 5L
                    )
                }
            }
        }
    }

    DisposableEffect(exoPlayer, autoplayNext, maxRepeats, queue, currentVideo) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    if (autoplayNext) {
                        val idx = queue.indexOfFirst { it.id == currentVideo.id }
                        val counts = app.sessionPlayCounts.value
                        val nextVideo = if (idx >= 0) {
                            queue.drop(idx + 1).firstOrNull { candidate ->
                                maxRepeats <= 0 || profileIds.none { pid -> (counts[pid to candidate.id] ?: 0) >= maxRepeats }
                            }
                        } else null
                        if (nextVideo != null) {
                            currentVideo = nextVideo
                        } else {
                            scope.launch { onExit() }
                        }
                    } else {
                        scope.launch { onExit() }
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    controllerShowTimeoutMs = 3000
                    keepScreenOn = isPlaying
                }
            },
            update = { playerView ->
                playerView.keepScreenOn = isPlaying
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Parent-gated About & Pairing Dialog.
 * Supports Always-On background server mode (default) or Dialog-Only mode,
 * with a 4-digit Parent PIN embedded in the QR code for instant multi-device pairing.
 */
@Composable
fun AboutQrDialog(
    app: UTubeApp,
    onDismiss: () -> Unit,
    onExitApp: () -> Unit
) {
    val ip = remember { NetworkUtils.getLocalIpAddress() ?: "127.0.0.1" }
    val url = remember(ip) { "http://$ip:${app.remoteServer.port}" }
    val parentPin by app.settings.parentPin.collectAsState()
    val alwaysOnServer by app.settings.alwaysOnServer.collectAsState()
    val qrUrl = remember(url, parentPin) { "$url/?pin=$parentPin" }
    val qrBitmap = remember(qrUrl) { QrCodeUtils.generateQrBitmap(qrUrl, 380) }
    val jobs by app.downloadManager.jobs.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var availableUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updatingProgress by remember { mutableStateOf<Float?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
    }

    DisposableEffect(Unit) {
        if (app.settings.alwaysOnServer.value) {
            RemoteServerService.start(context)
        } else {
            app.remoteServer.start()
        }
        onDispose {
            if (!app.settings.alwaysOnServer.value) {
                app.remoteServer.stop()
            }
        }
    }

    // Guard against a lingering OK/Enter KeyUp leaking into Exit App when the
    // dialog opens mid-hold on the Google TV remote.
    var dialogReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(450)
        dialogReady = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0A1B12).copy(alpha = 0.96f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, Color(0xFF10B981).copy(alpha = 0.55f)),
            modifier = Modifier.width(760.dp).padding(20.dp)
        ) {
            Column(modifier = Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                // Clean full-width header (no squished buttons!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF34D399)))
                    Text(
                        "About KuttiPetti & Phone Remote",
                        color = Color(0xFFFFFBEB),
                        fontSize = 22.sp,
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR code for $url",
                                modifier = Modifier.size(176.dp)
                            )
                        }
                        Text(url, color = Color(0xFF6EE7B7), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Surface(
                            color = Color(0xFF064E3B).copy(alpha = 0.8f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.55f))
                        ) {
                            Text(
                                "PIN: $parentPin",
                                color = Color(0xFFFDE047),
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            "Scan once on any phone or visit the URL with the PIN to:",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontFamily = NunitoFont,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "• Add YouTube videos & playlists silently in the background\n• Pair multiple parent devices (Add to Home Screen PWA)\n• Assign videos to a specific kid or Common\n• Upload profile photos & set daily time goals",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            fontFamily = NunitoFont,
                            lineHeight = 20.sp
                        )
                        val activeDownloads = jobs.count { it.status == "queued" || it.status == "downloading" || it.status == "muxing" }
                        if (activeDownloads > 0) {
                            Text(
                                "Active downloads: $activeDownloads (will finish in background after closing)",
                                color = Color(0xFFFDE047),
                                fontSize = 12.sp,
                                fontFamily = NunitoFont,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val usedBytes = remember(jobs) { app.storage.totalUsedBytes() }
                        val freeBytes = remember(jobs) { app.storage.usableBytes() }
                        val totalRef = (usedBytes + freeBytes).coerceAtLeast(1L)
                        val lowSpace = freeBytes < 2L * 1024L * 1024L * 1024L
                        val veryLowSpace = freeBytes < 1L * 1024L * 1024L * 1024L
                        val storageColor = when {
                            veryLowSpace -> Color(0xFFF43F5E)
                            lowSpace -> Color(0xFFFBBF24)
                            else -> Color(0xFF34D399)
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, storageColor.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Disk Usage: ${TimeUtils.formatBytes(usedBytes)}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontFamily = NunitoFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${TimeUtils.formatBytes(freeBytes)} free",
                                        color = storageColor,
                                        fontSize = 12.sp,
                                        fontFamily = NunitoFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (usedBytes.toFloat() / totalRef.toFloat()).coerceIn(0.03f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                    color = storageColor,
                                    trackColor = Color.White.copy(alpha = 0.16f)
                                )
                            }
                        }

                        // GitHub Release Auto-Update Banner (parent-only, never interrupts kids)
                        availableUpdate?.let { rel ->
                            Surface(
                                color = Color(0xFF065F46).copy(alpha = 0.85f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFF34D399))
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "New release ${rel.tagName} available!",
                                            color = Color(0xFFECFDF5),
                                            fontSize = 12.sp,
                                            fontFamily = NunitoFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                        var updFocused by remember { mutableStateOf(false) }
                                        Surface(
                                            color = Color(0xFF10B981),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(if (updFocused) 2.dp else 0.dp, Color(0xFFFDE047)),
                                            modifier = Modifier
                                                .onFocusChanged { updFocused = it.isFocused }
                                                .focusable()
                                                .clickable(enabled = updatingProgress == null) {
                                                    updateError = null
                                                    updatingProgress = 0f
                                                    scope.launch {
                                                        runCatching {
                                                            UpdateChecker.downloadAndInstall(context, rel.apkDownloadUrl) { p ->
                                                                updatingProgress = p
                                                            }
                                                        }.onFailure { err ->
                                                            updateError = err.message ?: "Update failed"
                                                            updatingProgress = null
                                                        }
                                                    }
                                                }
                                        ) {
                                            Text(
                                                if (updatingProgress != null) "${(updatingProgress!! * 100).toInt()}%" else "Update Now",
                                                color = Color(0xFF022C22),
                                                fontSize = 11.sp,
                                                fontFamily = NunitoFont,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                    updatingProgress?.let { p ->
                                        LinearProgressIndicator(
                                            progress = { p },
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                                            color = Color(0xFFFDE047),
                                            trackColor = Color.White.copy(alpha = 0.2f)
                                        )
                                    }
                                    updateError?.let { msg ->
                                        Text(msg, color = Color(0xFFFDA4AF), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Clean aligned footer bar with Always-On toggle + New PIN left, Exit/Close right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        var alwaysOnFocused by remember { mutableStateOf(false) }
                        var pinFocused by remember { mutableStateOf(false) }

                        Surface(
                            color = if (alwaysOnServer) Color(0xFF064E3B).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
                            shape = CircleShape,
                            border = BorderStroke(
                                width = if (alwaysOnFocused) 2.dp else 1.dp,
                                color = if (alwaysOnFocused) Color(0xFFFDE047)
                                else if (alwaysOnServer) Color(0xFF10B981).copy(alpha = 0.6f)
                                else Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .onFocusChanged { alwaysOnFocused = it.isFocused }
                                .focusable()
                                .clickable(enabled = dialogReady) {
                                    val next = !alwaysOnServer
                                    app.settings.setAlwaysOnServer(next)
                                    if (next) {
                                        RemoteServerService.start(context)
                                    } else {
                                        // Keep server open while this dialog is open; stop foreground service
                                        context.stopService(android.content.Intent(context, RemoteServerService::class.java))
                                        app.remoteServer.start()
                                    }
                                }
                        ) {
                            Text(
                                if (alwaysOnServer) "● Always-On Remote: ON" else "○ Dialog-Only Remote",
                                color = if (alwaysOnServer) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                fontFamily = NunitoFont,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }

                        Surface(
                            color = Color.White.copy(alpha = if (pinFocused) 0.24f else 0.12f),
                            shape = CircleShape,
                            border = BorderStroke(
                                width = if (pinFocused) 2.dp else 1.dp,
                                color = if (pinFocused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .onFocusChanged { pinFocused = it.isFocused }
                                .focusable()
                                .clickable(enabled = dialogReady) {
                                    app.settings.regenerateParentPin()
                                }
                        ) {
                            Text(
                                "↻ New PIN",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontFamily = NunitoFont,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        var exitFocused by remember { mutableStateOf(false) }
                        var closeFocused by remember { mutableStateOf(false) }

                        Surface(
                            color = if (exitFocused) Color(0xFFBE123C) else Color(0xFF9F1239),
                            shape = CircleShape,
                            border = BorderStroke(if (exitFocused) 2.dp else 1.dp, if (exitFocused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .onFocusChanged { exitFocused = it.isFocused }
                                .focusable()
                                .clickable(enabled = dialogReady) { onExitApp() }
                        ) {
                            Text(
                                "Exit App",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontFamily = NunitoFont,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }

                        Surface(
                            color = Color.White.copy(alpha = if (closeFocused) 0.28f else 0.14f),
                            shape = CircleShape,
                            border = BorderStroke(if (closeFocused) 2.dp else 1.dp, if (closeFocused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .onFocusChanged { closeFocused = it.isFocused }
                                .focusable()
                                .clickable(enabled = dialogReady) { onDismiss() }
                        ) {
                            Text(
                                "Close",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontFamily = NunitoFont,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassActionPill(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = Color.Black.copy(alpha = if (focused) 0.72f else 0.48f),
        shape = CircleShape,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.28f)
        ),
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onClick() }
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontFamily = NunitoFont,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun ActionFocusCaption(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.68f),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = Color(0xFFFEF9C3),
            fontSize = 11.sp,
            fontFamily = NunitoFont,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun GlassIconCircle(
    icon: String,
    onFocusChanged: (Boolean) -> Unit = {},
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = Color.Black.copy(alpha = if (focused) 0.74f else 0.48f),
        shape = CircleShape,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.28f)
        ),
        modifier = Modifier
            .size(44.dp)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChanged(it.isFocused)
            }
            .focusable()
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(text = icon, fontSize = 18.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParentGateCircle(
    onFocusChanged: (Boolean) -> Unit = {},
    onHoldingChanged: (Boolean) -> Unit = {},
    onTriggered: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holdJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var triggeredForPress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun startHold() {
        if (holdJob?.isActive == true || triggeredForPress) return
        onHoldingChanged(true)
        holdJob = scope.launch {
            val totalMs = 700L
            val stepMs = 30L
            var elapsed = 0L
            while (elapsed < totalMs) {
                delay(stepMs)
                elapsed += stepMs
                holdProgress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
            }
            holdProgress = 0f
            onHoldingChanged(false)
            triggeredForPress = true
            onTriggered()
        }
    }

    fun cancelHold() {
        holdJob?.cancel()
        holdJob = null
        holdProgress = 0f
        onHoldingChanged(false)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = if (focused) 0.74f else 0.48f))
            .drawBehind {
                if (holdProgress > 0f) {
                    drawArc(
                        color = Color(0xFF10B981).copy(alpha = 0.72f),
                        startAngle = -90f,
                        sweepAngle = 360f * holdProgress,
                        useCenter = true
                    )
                }
            }
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color(0xFFFDE047) else Color.White.copy(alpha = 0.28f),
                shape = CircleShape
            )
            .onFocusChanged {
                focused = it.isFocused
                onFocusChanged(it.isFocused)
                if (!it.isFocused) {
                    cancelHold()
                    triggeredForPress = false
                }
            }
            .onKeyEvent { event ->
                val isSelectKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (!isSelectKey) return@onKeyEvent false

                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            triggeredForPress = false
                            startHold()
                        }
                        // Always consume repeated KeyDown so holding past 700ms never
                        // triggers a second action or leaks into a newly opened dialog.
                        true
                    }
                    KeyEventType.KeyUp -> {
                        cancelHold()
                        triggeredForPress = false
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .combinedClickable(
                onClick = {}, // Short press ignored so kids don't accidentally open it
                onLongClick = {
                    if (!triggeredForPress) {
                        triggeredForPress = true
                        onTriggered()
                    }
                }
            )
    ) {
        Text(
            text = if (holdProgress > 0f) "🔓" else "🔒",
            fontSize = 18.sp
        )
    }
}
