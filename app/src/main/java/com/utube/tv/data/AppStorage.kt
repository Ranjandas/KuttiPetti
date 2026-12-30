package com.utube.tv.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.SecureRandom

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("utube_prefs", Context.MODE_PRIVATE)
    private val rng = SecureRandom()

    private val _autoplayNext = MutableStateFlow(prefs.getBoolean(KEY_AUTOPLAY, false))
    val autoplayNext: StateFlow<Boolean> = _autoplayNext.asStateFlow()

    private val _selectedTheme = MutableStateFlow(prefs.getString(KEY_THEME, "forest") ?: "forest")
    val selectedTheme: StateFlow<String> = _selectedTheme.asStateFlow()

    private val _alwaysOnServer = MutableStateFlow(prefs.getBoolean(KEY_ALWAYS_ON_SERVER, true))
    val alwaysOnServer: StateFlow<Boolean> = _alwaysOnServer.asStateFlow()

    private val _parentPin = MutableStateFlow(ensureParentPin())
    val parentPin: StateFlow<String> = _parentPin.asStateFlow()

    val authToken: String
        get() = ensureAuthToken()

    private fun generatePin(): String = String.format("%04d", rng.nextInt(10000))

    private fun generateToken(): String {
        val bytes = ByteArray(16)
        rng.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun ensureParentPin(): String {
        val existing = prefs.getString(KEY_PARENT_PIN, null)
        if (!existing.isNullOrBlank() && existing.length == 4) return existing
        val pin = generatePin()
        prefs.edit().putString(KEY_PARENT_PIN, pin).apply()
        return pin
    }

    private fun ensureAuthToken(): String {
        val existing = prefs.getString(KEY_AUTH_TOKEN, null)
        if (!existing.isNullOrBlank()) return existing
        val token = generateToken()
        prefs.edit().putString(KEY_AUTH_TOKEN, token).apply()
        return token
    }

    fun setAutoplayNext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY, enabled).apply()
        _autoplayNext.value = enabled
    }

    fun setTheme(themeId: String) {
        prefs.edit().putString(KEY_THEME, themeId).apply()
        _selectedTheme.value = themeId
    }

    fun setAlwaysOnServer(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALWAYS_ON_SERVER, enabled).apply()
        _alwaysOnServer.value = enabled
    }

    /**
     * Generates a fresh 4-digit PIN and rotates the auth token (revoking previously paired browsers).
     */
    fun regenerateParentPin(): String {
        val newPin = generatePin()
        val newToken = generateToken()
        prefs.edit()
            .putString(KEY_PARENT_PIN, newPin)
            .putString(KEY_AUTH_TOKEN, newToken)
            .apply()
        _parentPin.value = newPin
        return newPin
    }

    fun verifyPin(candidate: String): Boolean {
        return candidate.trim() == _parentPin.value
    }

    fun isValidAuthToken(candidate: String?): Boolean {
        if (candidate.isNullOrBlank()) return false
        return candidate == authToken
    }

    companion object {
        private const val KEY_AUTOPLAY = "autoplay_next"
        private const val KEY_THEME = "selected_theme"
        private const val KEY_ALWAYS_ON_SERVER = "always_on_server"
        private const val KEY_PARENT_PIN = "parent_pin"
        private const val KEY_AUTH_TOKEN = "auth_token"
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
