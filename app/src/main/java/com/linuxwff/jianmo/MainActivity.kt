package com.linuxwff.jianmo

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.linuxwff.jianmo.data.AppPreferences
import com.linuxwff.jianmo.ui.JianMoRoot

class MainActivity : FragmentActivity() {
    private lateinit var appState: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Developer convenience: prefill WebDAV settings from launch intent extras in debug builds.
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            val prefs = AppPreferences(applicationContext)
            if (intent?.getBooleanExtra("jianmo_webdav_clear", false) == true) {
                prefs.setWebDav("", "", "")
            }
            val url = intent?.getStringExtra("jianmo_webdav_url")
            if (!url.isNullOrBlank()) {
                prefs.setWebDav(
                    url,
                    intent?.getStringExtra("jianmo_webdav_user") ?: "",
                    intent?.getStringExtra("jianmo_webdav_pass") ?: "",
                )
            }
        }
        appState = AppState(applicationContext)
        setContent {
            JianMoRoot(appState)
        }
        handleImportIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleImportIntent(intent)
    }

    private fun handleImportIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            if (!text.isNullOrBlank()) {
                val title = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() } ?: "导入文章"
                appState.importTextDocument(title, text)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (::appState.isInitialized) {
            appState.flushCurrentBody()
        }
    }
}
