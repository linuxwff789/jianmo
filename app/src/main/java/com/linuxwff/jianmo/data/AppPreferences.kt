package com.linuxwff.jianmo.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("jianmo_prefs", Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(prefs.getString(KEY_THEME, "system") ?: "system")
    var fontSize by mutableFloatStateOf(prefs.getFloat(KEY_FONT_SIZE, 17f))
    var copyAddBlankLine by mutableStateOf(prefs.getBoolean(KEY_COPY_BLANK, false))
    var autoSync by mutableStateOf(prefs.getBoolean(KEY_AUTO_SYNC, true))
    var webdavUrl by mutableStateOf(prefs.getString(KEY_WEBDAV_URL, "") ?: "")
    var webdavUser by mutableStateOf(prefs.getString(KEY_WEBDAV_USER, "") ?: "")
    var webdavPassword by mutableStateOf(prefs.getString(KEY_WEBDAV_PASS, "") ?: "")
    var lastSyncAt by mutableLongStateOf(prefs.getLong(KEY_LAST_SYNC_AT, 0L))
    var lastSyncStatus by mutableStateOf(prefs.getString(KEY_LAST_SYNC_STATUS, "") ?: "")

    fun setThemeMode(v: String) {
        themeMode = v
        prefs.edit().putString(KEY_THEME, v).apply()
    }

    fun setFontSize(v: Float) {
        fontSize = v
        prefs.edit().putFloat(KEY_FONT_SIZE, v).apply()
    }

    fun setCopyAddBlankLine(v: Boolean) {
        copyAddBlankLine = v
        prefs.edit().putBoolean(KEY_COPY_BLANK, v).apply()
    }

    fun setAutoSync(v: Boolean) {
        autoSync = v
        prefs.edit().putBoolean(KEY_AUTO_SYNC, v).apply()
    }

    fun setWebDav(url: String, user: String, password: String) {
        webdavUrl = url.trim()
        webdavUser = user.trim()
        webdavPassword = password
        prefs.edit()
            .putString(KEY_WEBDAV_URL, webdavUrl)
            .putString(KEY_WEBDAV_USER, webdavUser)
            .putString(KEY_WEBDAV_PASS, webdavPassword)
            .apply()
    }

    fun setLastSync(at: Long, status: String) {
        lastSyncAt = at
        lastSyncStatus = status
        prefs.edit().putLong(KEY_LAST_SYNC_AT, at).putString(KEY_LAST_SYNC_STATUS, status).apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_COPY_BLANK = "copy_add_blank_line"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_WEBDAV_URL = "webdav_url"
        private const val KEY_WEBDAV_USER = "webdav_user"
        private const val KEY_WEBDAV_PASS = "webdav_pass"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        private const val KEY_LAST_SYNC_STATUS = "last_sync_status"
    }
}
