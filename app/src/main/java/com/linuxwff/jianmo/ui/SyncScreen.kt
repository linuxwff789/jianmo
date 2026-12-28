package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.sync.SyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SyncScreen(app: AppState) {
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf(app.prefs.webdavUrl) }
    var user by remember { mutableStateOf(app.prefs.webdavUser) }
    var password by remember { mutableStateOf(app.prefs.webdavPassword) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf("") }

    fun persist() {
        app.prefs.setWebDav(url, user, password)
    }

    BackHandler {
        persist()
        app.screen = AppScreen.Settings
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        PageTopBar(
            title = "云同步",
            onClose = {
                persist()
                app.screen = AppScreen.Settings
            },
            closeIcon = Icons.Outlined.ArrowBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 4.dp, bottom = 28.dp),
        ) {
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "WebDAV 服务器",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                    )
                    FlatField(
                        value = url,
                        onValueChange = { url = it },
                        placeholder = "https://example.com/dav/jianmo/",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    FlatField(
                        value = user,
                        onValueChange = { user = it },
                        placeholder = "用户名",
                    )
                    FlatField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "密码",
                        password = true,
                    )
                    Text(
                        text = "服务器需支持 WebDAV 的 GET / PUT / MKCOL / DELETE，必须使用 HTTPS（已禁用明文 HTTP）。",
                        fontSize = 12.sp,
                        color = colors.secondary,
                        lineHeight = 17.sp,
                    )
                }
                CardDivider()
                SettingSwitchRow(
                    title = "自动同步",
                    subtitle = "编辑保存后延迟 4 秒自动同步",
                    checked = app.prefs.autoSync,
                    onCheckedChange = { app.prefs.autoSync = (it) },
                )
            }

            Spacer(Modifier.height(16.dp))

            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "操作",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionButton(
                            text = if (testing) "测试中…" else "测试连接",
                            enabled = !testing,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                persist()
                                testing = true
                                testResult = ""
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        val engine = SyncEngine(app.repo, "Android")
                                        engine.testConnection(url, user, password)
                                    }
                                    testing = false
                                    val msg = result.fold(
                                        onSuccess = { "连接成功" },
                                        onFailure = { it.message ?: "连接失败" },
                                    )
                                    testResult = msg
                                    app.toast(msg)
                                }
                            },
                        )
                        ActionButton(
                            text = if (app.syncRunning) "同步中…" else "立即同步",
                            enabled = !app.syncRunning && !testing,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                persist()
                                app.startSync(manual = true)
                            },
                        )
                    }
                    if (testResult.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "测试结果：$testResult",
                            fontSize = 13.sp,
                            color = if (testResult == "连接成功") colors.accent else Color(0xFFFF3B30),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            url = ""
                            user = ""
                            password = ""
                            testResult = ""
                            app.prefs.setWebDav("", "", "")
                            app.toast("已清空 WebDAV 配置")
                        },
                    ) {
                        Text("清空配置", color = colors.secondary, fontSize = 13.sp)
                    }
                }
            }

            SectionLabel("同步状态")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (app.syncRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = colors.accent,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(
                            text = if (app.syncRunning) "正在同步…" else (app.prefs.lastSyncStatus.ifBlank { "尚未同步" }),
                            fontSize = 14.sp,
                            color = colors.ink,
                        )
                    }
                    if (app.prefs.lastSyncAt > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "上次同步：${formatSyncTime(app.prefs.lastSyncAt)}",
                            fontSize = 12.sp,
                            color = colors.secondary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "同步以工作区内的 Markdown 文章为单位；两端同时修改同一篇时会保留为冲突副本，不覆盖任何内容。",
                        fontSize = 12.sp,
                        color = colors.secondary,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    !enabled -> colors.border.copy(alpha = 0.4f)
                    primary -> colors.accent
                    else -> colors.chip
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                !enabled -> colors.secondary
                primary -> Color.White
                else -> colors.ink
            },
        )
    }
}

private fun formatSyncTime(ts: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
