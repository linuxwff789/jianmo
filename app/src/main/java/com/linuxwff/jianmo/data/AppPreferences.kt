package com.linuxwff.jianmo.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("jianmo_prefs", Context.MODE_PRIVATE)

    private var _themeMode by mutableStateOf(prefs.getString(KEY_THEME, "system") ?: "system")
    var themeMode: String
        get() = _themeMode
        set(v) {
            _themeMode = v
            prefs.edit().putString(KEY_THEME, v).apply()
        }

    private var _fontSize by mutableFloatStateOf(prefs.getFloat(KEY_FONT_SIZE, 17f))
    var fontSize: Float
        get() = _fontSize
        set(v) {
            _fontSize = v
            prefs.edit().putFloat(KEY_FONT_SIZE, v).apply()
        }

    private var _copyAddBlankLine by mutableStateOf(prefs.getBoolean(KEY_COPY_BLANK, false))
    var copyAddBlankLine: Boolean
        get() = _copyAddBlankLine
        set(v) {
            _copyAddBlankLine = v
            prefs.edit().putBoolean(KEY_COPY_BLANK, v).apply()
        }

    private var _autoSync by mutableStateOf(prefs.getBoolean(KEY_AUTO_SYNC, true))
    var autoSync: Boolean
        get() = _autoSync
        set(v) {
            _autoSync = v
            prefs.edit().putBoolean(KEY_AUTO_SYNC, v).apply()
        }

    private var _webdavUrl by mutableStateOf(prefs.getString(KEY_WEBDAV_URL, "") ?: "")
    var webdavUrl: String
        get() = _webdavUrl
        set(v) {
            _webdavUrl = v
            prefs.edit().putString(KEY_WEBDAV_URL, v).apply()
        }

    private var _webdavUser by mutableStateOf(prefs.getString(KEY_WEBDAV_USER, "") ?: "")
    var webdavUser: String
        get() = _webdavUser
        set(v) {
            _webdavUser = v
            prefs.edit().putString(KEY_WEBDAV_USER, v).apply()
        }

    private var _webdavPassword by mutableStateOf(prefs.getString(KEY_WEBDAV_PASS, "") ?: "")
    var webdavPassword: String
        get() = _webdavPassword
        set(v) {
            _webdavPassword = v
            prefs.edit().putString(KEY_WEBDAV_PASS, v).apply()
        }

    private var _lastSyncAt by mutableLongStateOf(prefs.getLong(KEY_LAST_SYNC_AT, 0L))
    var lastSyncAt: Long
        get() = _lastSyncAt
        set(v) {
            _lastSyncAt = v
            prefs.edit().putLong(KEY_LAST_SYNC_AT, v).apply()
        }

    private var _lastSyncStatus by mutableStateOf(prefs.getString(KEY_LAST_SYNC_STATUS, "") ?: "")
    var lastSyncStatus: String
        get() = _lastSyncStatus
        set(v) {
            _lastSyncStatus = v
            prefs.edit().putString(KEY_LAST_SYNC_STATUS, v).apply()
        }

    fun setWebDav(url: String, user: String, password: String) {
        webdavUrl = url.trim()
        webdavUser = user.trim()
        webdavPassword = password
    }

    fun setLastSync(at: Long, status: String) {
        lastSyncAt = at
        lastSyncStatus = status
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
