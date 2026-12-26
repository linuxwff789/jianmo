package com.linuxwff.jianmo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.linuxwff.jianmo.ui.JianMoRoot

class MainActivity : ComponentActivity() {
    private lateinit var appState: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        appState = AppState(applicationContext)
        setContent {
            JianMoRoot(appState)
        }
    }

    override fun onStop() {
        super.onStop()
        if (::appState.isInitialized) {
            appState.flushCurrentBody()
        }
    }
}
