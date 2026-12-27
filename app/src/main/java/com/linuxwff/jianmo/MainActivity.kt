package com.linuxwff.jianmo

import android.content.Intent
import android.graphics.Rect
import android.view.View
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
        val contentRoot = findViewById<View>(android.R.id.content)
        contentRoot.viewTreeObserver.addOnGlobalLayoutListener {
            val r = Rect()
            contentRoot.getWindowVisibleDisplayFrame(r)
            val totalHeight = contentRoot.rootView.height
            if (totalHeight > 0) {
                val hiddenBottom = totalHeight - r.bottom
                val shown = hiddenBottom > totalHeight / 6
                if (appState.imeVisible != shown) appState.imeVisible = shown
            }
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

    override fun onStart() {
        super.onStart()
        if (::appState.isInitialized) appState.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        if (::appState.isInitialized) {
            appState.onAppBackground()
            appState.flushCurrentBody()
        }
    }
}
