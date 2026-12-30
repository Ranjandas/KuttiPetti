package com.utube.tv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.utube.tv.data.VideoEntity
import com.utube.tv.ui.AboutQrDialog
import com.utube.tv.ui.HomeScreen
import com.utube.tv.ui.ProfilePickerScreen
import com.utube.tv.ui.VideoPlayerScreen
import com.utube.tv.ui.WatchReportScreen
import java.time.LocalDate

sealed interface Screen {
    data object ProfilePicker : Screen
    data class Home(val profileId: Long) : Screen
    data class WatchReport(val profileId: Long) : Screen
    data class Player(val profileId: Long, val video: VideoEntity, val queue: List<VideoEntity>) : Screen
}

class MainActivity : ComponentActivity() {
    private var openParentDialogTrigger: (() -> Unit)? = null
    private var handleBackTrigger: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as UTubeApp

        // Prevent the Back button from accidentally exiting KuttiPetti.
        // Only the explicit parent-gated "Exit App" button closes the app.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBackTrigger?.invoke()
                }
            }
        )

        setContent {
            val profiles by app.database.profileDao().observeAll().collectAsState(initial = emptyList())
            val categories by app.database.categoryDao().observeAll().collectAsState(initial = emptyList())
            val todayEpoch = remember { LocalDate.now().toEpochDay() }
            val allTodayEntries by app.database.watchDailyDao()
                .observeAllSince(todayEpoch)
                .collectAsState(initial = emptyList())

            val todayMinutesMap = remember(allTodayEntries) {
                allTodayEntries
                    .filter { it.dayEpoch == todayEpoch }
                    .associate { it.profileId to (it.watchedSeconds / 60L) }
            }

            var currentScreen by remember { mutableStateOf<Screen>(Screen.ProfilePicker) }
            var showAboutQr by remember { mutableStateOf(false) }

            openParentDialogTrigger = { showAboutQr = true }
            handleBackTrigger = {
                when {
                    showAboutQr -> showAboutQr = false
                    currentScreen is Screen.Player -> {
                        val s = currentScreen as Screen.Player
                        currentScreen = Screen.Home(s.profileId)
                    }
                    currentScreen is Screen.WatchReport -> {
                        val s = currentScreen as Screen.WatchReport
                        val target = profiles.firstOrNull { it.id == s.profileId }
                        currentScreen = if (target != null) Screen.Home(target.id) else Screen.ProfilePicker
                    }
                    currentScreen is Screen.Home -> currentScreen = Screen.ProfilePicker
                    // ProfilePicker: intentionally ignore Back so kids stay inside KuttiPetti
                }
            }

            when (val screen = currentScreen) {
                is Screen.ProfilePicker -> {
                    ProfilePickerScreen(
                        app = app,
                        profiles = profiles,
                        todayMinutesMap = todayMinutesMap,
                        onSelectProfile = { profile ->
                            currentScreen = Screen.Home(profile.id)
                        },
                        onOpenReport = {
                            val firstId = profiles.firstOrNull()?.id ?: 0L
                            currentScreen = Screen.WatchReport(firstId)
                        },
                        onOpenParentQr = { showAboutQr = true }
                    )
                }

                is Screen.Home -> {
                    val activeProfile = profiles.firstOrNull { it.id == screen.profileId } ?: profiles.firstOrNull()
                    if (activeProfile == null) {
                        currentScreen = Screen.ProfilePicker
                    } else {
                        val videos by remember(activeProfile.id) {
                            app.database.videoDao().observeForProfile(activeProfile.id)
                        }.collectAsState(initial = emptyList())

                        HomeScreen(
                            app = app,
                            profile = activeProfile,
                            categories = categories.map { it.name },
                            videos = videos,
                            todayMinutes = todayMinutesMap[activeProfile.id] ?: 0L,
                            onSwitchProfile = { currentScreen = Screen.ProfilePicker },
                            onPlayVideo = { video, queue ->
                                currentScreen = Screen.Player(activeProfile.id, video, queue)
                            },
                            onOpenReport = { currentScreen = Screen.WatchReport(activeProfile.id) },
                            onOpenParentQr = { showAboutQr = true }
                        )
                    }
                }

                is Screen.WatchReport -> {
                    WatchReportScreen(
                        app = app,
                        profiles = profiles,
                        initialProfileId = screen.profileId,
                        onBack = {
                            val target = profiles.firstOrNull { it.id == screen.profileId }
                            currentScreen = if (target != null) Screen.Home(target.id) else Screen.ProfilePicker
                        }
                    )
                }

                is Screen.Player -> {
                    VideoPlayerScreen(
                        app = app,
                        profileId = screen.profileId,
                        queue = screen.queue,
                        startVideo = screen.video,
                        onExit = { currentScreen = Screen.Home(screen.profileId) }
                    )
                }
            }

            if (showAboutQr) {
                AboutQrDialog(
                    app = app,
                    onDismiss = { showAboutQr = false },
                    onExitApp = {
                        showAboutQr = false
                        finishAffinity()
                    }
                )
            }
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            openParentDialogTrigger?.invoke()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}
