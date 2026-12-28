package com.linuxwff.jianmo.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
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

    private var _lineSpacing by mutableFloatStateOf(prefs.getFloat(KEY_LINE_SPACING, 1.7f))
    var lineSpacing: Float
        get() = _lineSpacing
        set(v) {
            _lineSpacing = v
            prefs.edit().putFloat(KEY_LINE_SPACING, v).apply()
        }

    private var _paragraphSpacing by mutableFloatStateOf(prefs.getFloat(KEY_PARAGRAPH_SPACING, 8f))
    var paragraphSpacing: Float
        get() = _paragraphSpacing
        set(v) {
            _paragraphSpacing = v
            prefs.edit().putFloat(KEY_PARAGRAPH_SPACING, v).apply()
        }

    private var _horizontalMargin by mutableFloatStateOf(prefs.getFloat(KEY_HORIZONTAL_MARGIN, 18f))
    var horizontalMargin: Float
        get() = _horizontalMargin
        set(v) {
            _horizontalMargin = v
            prefs.edit().putFloat(KEY_HORIZONTAL_MARGIN, v).apply()
        }

    private var _titleFontSize by mutableFloatStateOf(prefs.getFloat(KEY_TITLE_FONT_SIZE, 18f))
    var titleFontSize: Float
        get() = _titleFontSize
        set(v) {
            _titleFontSize = v
            prefs.edit().putFloat(KEY_TITLE_FONT_SIZE, v).apply()
        }

    private var _firstLineIndent by mutableStateOf(prefs.getBoolean(KEY_FIRST_LINE_INDENT, false))
    var firstLineIndent: Boolean
        get() = _firstLineIndent
        set(v) {
            _firstLineIndent = v
            prefs.edit().putBoolean(KEY_FIRST_LINE_INDENT, v).apply()
        }

    private var _fontMode by mutableStateOf(prefs.getString(KEY_FONT_MODE, "wenkai") ?: "wenkai")
    var fontMode: String
        get() = _fontMode
        set(v) {
            _fontMode = v
            prefs.edit().putString(KEY_FONT_MODE, v).apply()
        }

    private var _hideStatusBar by mutableStateOf(prefs.getBoolean(KEY_HIDE_STATUS_BAR, false))
    var hideStatusBar: Boolean
        get() = _hideStatusBar
        set(v) {
            _hideStatusBar = v
            prefs.edit().putBoolean(KEY_HIDE_STATUS_BAR, v).apply()
        }

    private var _keepScreenOn by mutableStateOf(prefs.getBoolean(KEY_KEEP_SCREEN_ON, false))
    var keepScreenOn: Boolean
        get() = _keepScreenOn
        set(v) {
            _keepScreenOn = v
            prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, v).apply()
        }

    private var _hideTopBarOnScroll by mutableStateOf(prefs.getBoolean(KEY_HIDE_TOP_BAR_ON_SCROLL, false))
    var hideTopBarOnScroll: Boolean
        get() = _hideTopBarOnScroll
        set(v) {
            _hideTopBarOnScroll = v
            prefs.edit().putBoolean(KEY_HIDE_TOP_BAR_ON_SCROLL, v).apply()
        }

    private var _showSecondEditorHint by mutableStateOf(prefs.getBoolean(KEY_SHOW_SECOND_EDITOR_HINT, true))
    var showSecondEditorHint: Boolean
        get() = _showSecondEditorHint
        set(v) {
            _showSecondEditorHint = v
            prefs.edit().putBoolean(KEY_SHOW_SECOND_EDITOR_HINT, v).apply()
        }

    private var _newArticleCursor by mutableStateOf(prefs.getString(KEY_NEW_ARTICLE_CURSOR, "body") ?: "body")
    var newArticleCursor: String
        get() = _newArticleCursor
        set(v) {
            _newArticleCursor = v
            prefs.edit().putString(KEY_NEW_ARTICLE_CURSOR, v).apply()
        }

    private var _autoBlankLineOnNewline by mutableStateOf(prefs.getBoolean(KEY_AUTO_BLANK_LINE, false))
    var autoBlankLineOnNewline: Boolean
        get() = _autoBlankLineOnNewline
        set(v) {
            _autoBlankLineOnNewline = v
            prefs.edit().putBoolean(KEY_AUTO_BLANK_LINE, v).apply()
        }

    private var _appLock by mutableStateOf(prefs.getBoolean(KEY_APP_LOCK, false))
    var appLock: Boolean
        get() = _appLock
        set(v) {
            _appLock = v
            prefs.edit().putBoolean(KEY_APP_LOCK, v).apply()
        }

    private var _appLockPin by mutableStateOf(loadLockPin())

    private fun loadLockPin(): String {
        val stored = prefs.getString(KEY_APP_LOCK_PIN, "1234") ?: "1234"
        if (PinHasher.isHashed(stored)) return stored
        val hashed = PinHasher.hashPin(stored)
        prefs.edit().putString(KEY_APP_LOCK_PIN, hashed).apply()
        return hashed
    }

    fun setLockPin(pin: String) {
        val hashed = PinHasher.hashPin(pin)
        _appLockPin = hashed
        prefs.edit().putString(KEY_APP_LOCK_PIN, hashed).apply()
    }

    fun verifyLockPin(input: String): Boolean = PinHasher.verify(input, _appLockPin)

    private var _pasteKeepBlankLines by mutableStateOf(prefs.getBoolean(KEY_PASTE_KEEP_BLANK, true))
    var pasteKeepBlankLines: Boolean
        get() = _pasteKeepBlankLines
        set(v) {
            _pasteKeepBlankLines = v
            prefs.edit().putBoolean(KEY_PASTE_KEEP_BLANK, v).apply()
        }

    private var _typewriterMode by mutableStateOf(prefs.getBoolean(KEY_TYPEWRITER_MODE, false))
    var typewriterMode: Boolean
        get() = _typewriterMode
        set(v) {
            _typewriterMode = v
            prefs.edit().putBoolean(KEY_TYPEWRITER_MODE, v).apply()
        }

    private var _listSortMode by mutableStateOf(prefs.getString(KEY_LIST_SORT_MODE, "updated_desc") ?: "updated_desc")
    var listSortMode: String
        get() = _listSortMode
        set(v) {
            _listSortMode = v
            prefs.edit().putString(KEY_LIST_SORT_MODE, v).apply()
        }

    private var _listTimeType by mutableStateOf(prefs.getString(KEY_LIST_TIME_TYPE, "updated") ?: "updated")
    var listTimeType: String
        get() = _listTimeType
        set(v) {
            _listTimeType = v
            prefs.edit().putString(KEY_LIST_TIME_TYPE, v).apply()
        }

    private var _showVolumeCount by mutableStateOf(prefs.getBoolean(KEY_SHOW_VOLUME_COUNT, true))
    var showVolumeCount: Boolean
        get() = _showVolumeCount
        set(v) {
            _showVolumeCount = v
            prefs.edit().putBoolean(KEY_SHOW_VOLUME_COUNT, v).apply()
        }

    private var _imageCornerRadius by mutableIntStateOf(prefs.getInt(KEY_IMAGE_CORNER, 12))
    var imageCornerRadius: Int
        get() = _imageCornerRadius
        set(v) {
            _imageCornerRadius = v
            prefs.edit().putInt(KEY_IMAGE_CORNER, v).apply()
        }

    private var _compactList by mutableStateOf(prefs.getBoolean(KEY_COMPACT_LIST, false))
    var compactList: Boolean
        get() = _compactList
        set(v) {
            _compactList = v
            prefs.edit().putBoolean(KEY_COMPACT_LIST, v).apply()
        }

    private var _paperStyle by mutableStateOf(prefs.getString(KEY_PAPER_STYLE, "default") ?: "default")
    var paperStyle: String
        get() = _paperStyle
        set(v) {
            _paperStyle = v
            prefs.edit().putString(KEY_PAPER_STYLE, v).apply()
        }

    private var _quickSnippets by mutableStateOf(prefs.getString(KEY_QUICK_SNIPPETS, "") ?: "")
    var quickSnippets: String
        get() = _quickSnippets
        set(v) {
            _quickSnippets = v
            prefs.edit().putString(KEY_QUICK_SNIPPETS, v).apply()
        }

    private var _dailyGoal by mutableStateOf(prefs.getInt(KEY_DAILY_GOAL, 500))
    var dailyGoal: Int
        get() = _dailyGoal
        set(v) {
            _dailyGoal = v
            prefs.edit().putInt(KEY_DAILY_GOAL, v).apply()
        }

    private var _sensitiveWords by mutableStateOf(prefs.getString(KEY_SENSITIVE_WORDS, "") ?: "")
    var sensitiveWords: String
        get() = _sensitiveWords
        set(v) {
            _sensitiveWords = v
            prefs.edit().putString(KEY_SENSITIVE_WORDS, v).apply()
        }

    private var _autoPair by mutableStateOf(prefs.getBoolean(KEY_AUTO_PAIR, true))
    var autoPair: Boolean
        get() = _autoPair
        set(v) {
            _autoPair = v
            prefs.edit().putBoolean(KEY_AUTO_PAIR, v).apply()
        }

    private var _autoDeleteSymbols by mutableStateOf(prefs.getBoolean(KEY_AUTO_DELETE, true))
    var autoDeleteSymbols: Boolean
        get() = _autoDeleteSymbols
        set(v) {
            _autoDeleteSymbols = v
            prefs.edit().putBoolean(KEY_AUTO_DELETE, v).apply()
        }

    private var _wordCountMode by mutableStateOf(prefs.getString(KEY_WORD_COUNT_MODE, "chars") ?: "chars")
    var wordCountMode: String
        get() = _wordCountMode
        set(v) {
            _wordCountMode = v
            prefs.edit().putString(KEY_WORD_COUNT_MODE, v).apply()
        }

    private var _quickBarConfig by mutableStateOf(prefs.getString(KEY_QUICK_BAR_CONFIG, "") ?: "")
    var quickBarConfig: String
        get() = _quickBarConfig
        set(v) {
            _quickBarConfig = v
            prefs.edit().putString(KEY_QUICK_BAR_CONFIG, v).apply()
        }

    private var _quickInputBar by mutableStateOf(prefs.getBoolean(KEY_QUICK_INPUT_BAR, true))
    var quickInputBar: Boolean
        get() = _quickInputBar
        set(v) {
            _quickInputBar = v
            prefs.edit().putBoolean(KEY_QUICK_INPUT_BAR, v).apply()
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

    private var _webdavPassword by mutableStateOf(loadWebdavPassword())
    var webdavPassword: String
        get() = _webdavPassword
        set(v) {
            _webdavPassword = v
            prefs.edit()
                .putString(KEY_WEBDAV_PASS_ENC, SecretStore.encrypt(v))
                .remove(KEY_WEBDAV_PASS)
                .apply()
        }

    private fun loadWebdavPassword(): String {
        val enc = prefs.getString(KEY_WEBDAV_PASS_ENC, null)
        if (enc != null) return SecretStore.decrypt(enc)
        val legacy = prefs.getString(KEY_WEBDAV_PASS, "") ?: ""
        if (legacy.isNotEmpty()) {
            prefs.edit()
                .putString(KEY_WEBDAV_PASS_ENC, SecretStore.encrypt(legacy))
                .remove(KEY_WEBDAV_PASS)
                .apply()
        }
        return legacy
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
        private const val KEY_LINE_SPACING = "line_spacing"
        private const val KEY_PARAGRAPH_SPACING = "paragraph_spacing"
        private const val KEY_HORIZONTAL_MARGIN = "horizontal_margin"
        private const val KEY_TITLE_FONT_SIZE = "title_font_size"
        private const val KEY_FIRST_LINE_INDENT = "first_line_indent"
        private const val KEY_FONT_MODE = "font_mode"
        private const val KEY_QUICK_INPUT_BAR = "quick_input_bar"
        private const val KEY_QUICK_BAR_CONFIG = "quick_bar_config"
        private const val KEY_WORD_COUNT_MODE = "word_count_mode"
        private const val KEY_AUTO_PAIR = "auto_pair"
        private const val KEY_PAPER_STYLE = "paper_style"
        private const val KEY_QUICK_SNIPPETS = "quick_snippets"
        private const val KEY_DAILY_GOAL = "daily_goal"
        private const val KEY_SENSITIVE_WORDS = "sensitive_words"
        private const val KEY_COMPACT_LIST = "compact_list"
        private const val KEY_IMAGE_CORNER = "image_corner_radius"
        private const val KEY_LIST_SORT_MODE = "list_sort_mode"
        private const val KEY_PASTE_KEEP_BLANK = "paste_keep_blank"
        private const val KEY_TYPEWRITER_MODE = "typewriter_mode"
        private const val KEY_HIDE_STATUS_BAR = "hide_status_bar"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_HIDE_TOP_BAR_ON_SCROLL = "hide_top_bar_on_scroll"
        private const val KEY_NEW_ARTICLE_CURSOR = "new_article_cursor"
        private const val KEY_SHOW_SECOND_EDITOR_HINT = "show_second_editor_hint"
        private const val KEY_AUTO_BLANK_LINE = "auto_blank_line"
        private const val KEY_APP_LOCK = "app_lock"
        private const val KEY_APP_LOCK_PIN = "app_lock_pin"
        private const val KEY_LIST_TIME_TYPE = "list_time_type"
        private const val KEY_SHOW_VOLUME_COUNT = "show_volume_count"
        private const val KEY_AUTO_DELETE = "auto_delete_symbols"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_WEBDAV_URL = "webdav_url"
        private const val KEY_WEBDAV_USER = "webdav_user"
        private const val KEY_WEBDAV_PASS = "webdav_pass"
        private const val KEY_WEBDAV_PASS_ENC = "webdav_pass_enc"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        private const val KEY_LAST_SYNC_STATUS = "last_sync_status"
    }
}
