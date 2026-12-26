package com.linuxwff.jianmo.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState

@Composable
fun JianMoRoot(app: AppState) {
    JianMoTheme(app.prefs.themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LocalAppColors.current.bg,
        ) {
            when (app.screen) {
                AppScreen.Home -> HomeScreen(app)
                AppScreen.Settings -> SettingsScreen(app)
                AppScreen.Sync -> SyncScreen(app)
            }
        }
    }
}
