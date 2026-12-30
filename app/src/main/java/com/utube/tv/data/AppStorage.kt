package com.utube.tv.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("utube_prefs", Context.MODE_PRIVATE)

    private val _autoplayNext = MutableStateFlow(prefs.getBoolean(KEY_AUTOPLAY, false))
    val autoplayNext: StateFlow<Boolean> = _autoplayNext.asStateFlow()

    private val _selectedTheme = MutableStateFlow(prefs.getString(KEY_THEME, "forest") ?: "forest")
    val selectedTheme: StateFlow<String> = _selectedTheme.asStateFlow()

    fun setAutoplayNext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY, enabled).apply()
        _autoplayNext.value = enabled
    }

    fun setTheme(themeId: String) {
        prefs.edit().putString(KEY_THEME, themeId).apply()
        _selectedTheme.value = themeId
    }

    companion object {
        private const val KEY_AUTOPLAY = "autoplay_next"
        private const val KEY_THEME = "selected_theme"
    }
}

class AppStorage(private val context: Context) {
    val videosDir: File get() = File(context.filesDir, "videos").apply { mkdirs() }
    val thumbnailsDir: File get() = File(context.filesDir, "thumbnails").apply { mkdirs() }
    val profilesDir: File get() = File(context.filesDir, "profiles").apply { mkdirs() }
    val tempDir: File get() = File(context.cacheDir, "dl_tmp").apply { mkdirs() }

    fun usableBytes(): Long = context.filesDir.usableSpace
    fun totalUsedBytes(): Long {
        fun dirSize(f: File): Long =
            if (!f.exists()) 0L
            else if (f.isFile) f.length()
            else f.listFiles()?.sumOf { dirSize(it) } ?: 0L
        return dirSize(videosDir) + dirSize(thumbnailsDir) + dirSize(profilesDir)
    }
}
