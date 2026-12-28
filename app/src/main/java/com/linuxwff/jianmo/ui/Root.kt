package com.linuxwff.jianmo.ui

import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState
import kotlinx.coroutines.delay

@Composable
fun JianMoRoot(app: AppState) {
    JianMoTheme(app.prefs.themeMode) {
        val colors = LocalAppColors.current
        val view = LocalView.current
        val activity = view.context as? FragmentActivity
        SideEffect {
            view.keepScreenOn = app.prefs.keepScreenOn
            val window = activity?.window
            if (window != null) {
                if (app.prefs.appLock) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
        LaunchedEffect(app.prefs.appLock) {
            if (!app.prefs.appLock) app.appLocked = false
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg,
        ) {
            if (app.prefs.appLock && app.appLocked) {
                LockScreen(app, colors) { app.onUnlocked() }
            } else {
                when (app.screen) {
                    AppScreen.Home -> HomeScreen(app)
                    AppScreen.Settings -> SettingsScreen(app)
                    AppScreen.Sync -> SyncScreen(app)
                    AppScreen.TimeMachine -> TimeMachineScreen(app)
                }
            }
        }
    }
}

@Composable
fun EditorWindowChrome(hideStatusBar: Boolean) {
    val view = LocalView.current
    val activity = view.context as? FragmentActivity
    DisposableEffect(hideStatusBar) {
        val window = activity?.window
        if (window != null) {
            try {
                val controller = WindowCompat.getInsetsController(window, view)
                if (hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            } catch (_: Throwable) {}
        }
        onDispose {
            if (window != null) {
                try {
                    WindowCompat.getInsetsController(window, view)
                        .show(WindowInsetsCompat.Type.statusBars())
                } catch (_: Throwable) {}
            }
        }
    }
}

@Composable
private fun LockScreen(app: AppState, colors: AppColors, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var failedAttempts by remember { mutableStateOf(0) }
    var lockoutUntil by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(lockoutUntil) {
        while (lockoutUntil > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(250)
        }
        now = System.currentTimeMillis()
    }
    val lockoutLeft = ((lockoutUntil - now + 999) / 1000).coerceAtLeast(0)

    fun launchBiometric() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            app.toast("当前设备不支持指纹验证，请输入应用锁密码")
            return
        }
        val manager = BiometricManager.from(context)
        val can = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            app.toast("设备未录入指纹或不可用，请使用应用锁密码")
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    app.toast("指纹验证未通过：$errString")
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁简墨")
            .setSubtitle("请验证指纹")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .setNegativeButtonText("取消")
            .build()
        prompt.authenticate(info)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.width(46.dp).height(46.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text("简墨", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = colors.ink)
        Spacer(Modifier.height(4.dp))
        Text("应用已锁定", fontSize = 13.sp, color = colors.secondary)
        Spacer(Modifier.height(26.dp))
        FlatField(
            value = pin,
            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(8) },
            placeholder = "应用锁密码",
            password = true,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TagButton(label = "指纹解锁", selected = false, onClick = { launchBiometric() })
            TagButton(label = if (lockoutLeft > 0) "已锁定 ${lockoutLeft}s" else "密码解锁", selected = true, onClick = {
                when {
                    lockoutLeft > 0 -> app.toast("尝试次数过多，请稍后再试")
                    app.prefs.verifyLockPin(pin) -> onUnlocked()
                    else -> {
                        failedAttempts++
                        if (failedAttempts >= 5) {
                            failedAttempts = 0
                            now = System.currentTimeMillis()
                            lockoutUntil = now + 30_000L
                            app.toast("密码错误次数过多，请 30 秒后再试")
                        } else {
                            app.toast("密码错误，还可尝试 ${5 - failedAttempts} 次")
                        }
                    }
                }
            })
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "默认密码 1234，可在设置 → 窗口与安全中修改；连续输错 5 次将暂时锁定",
            fontSize = 11.sp,
            color = colors.secondary,
        )
    }
}
