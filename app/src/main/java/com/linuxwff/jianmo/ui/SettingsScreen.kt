package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState

@Composable
fun SettingsScreen(app: AppState) {
    val colors = LocalAppColors.current
    BackHandler { app.screen = AppScreen.Home }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        PageTopBar(
            title = "设置",
            onClose = { app.screen = AppScreen.Home },
            closeIcon = Icons.Outlined.Close,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 4.dp, bottom = 28.dp),
        ) {
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingRow(
                    title = "简墨 v0.3.0",
                    subtitle = "原生 Markdown 写作 · 本地优先",
                    icon = Icons.Outlined.Edit,
                    showChevron = false,
                )
            }

            Spacer(Modifier.height(16.dp))

            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingRow(
                    title = "云同步（WebDAV）",
                    subtitle = cloudSubtitle(app),
                    icon = Icons.Outlined.Cloud,
                    onClick = { app.screen = AppScreen.Sync },
                )
                CardDivider()
                SettingRow(
                    title = "工作区",
                    subtitle = app.repo.workspacePath(),
                    icon = Icons.Outlined.Folder,
                    onClick = { app.copyText("工作区路径", app.repo.workspacePath()) },
                )
            }

            SectionLabel("外观")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "主题",
                        fontSize = 16.sp,
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagButton(
                            label = "跟随系统",
                            selected = app.prefs.themeMode == "system",
                            onClick = { app.prefs.themeMode = ("system") },
                        )
                        TagButton(
                            label = "浅色",
                            selected = app.prefs.themeMode == "light",
                            onClick = { app.prefs.themeMode = ("light") },
                        )
                        TagButton(
                            label = "深色",
                            selected = app.prefs.themeMode == "dark",
                            onClick = { app.prefs.themeMode = ("dark") },
                        )
                    }
                }
                CardDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "编辑字号",
                            fontSize = 16.sp,
                            color = colors.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${app.prefs.fontSize.toInt()} sp",
                            fontSize = 13.sp,
                            color = colors.secondary,
                        )
                    }
                    Slider(
                        value = app.prefs.fontSize,
                        onValueChange = { app.prefs.fontSize = (it) },
                        valueRange = 13f..26f,
                        steps = 12,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.border,
                        ),
                    )
                }
            }

            SectionLabel("编辑与复制")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingSwitchRow(
                    title = "复制正文时在段落间加空行",
                    subtitle = "复制正文内容时在段落之间插入空行",
                    checked = app.prefs.copyAddBlankLine,
                    onCheckedChange = { app.prefs.copyAddBlankLine = (it) },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "自动同步",
                    subtitle = "编辑后自动同步到 WebDAV（需先配置服务器）",
                    icon = Icons.Outlined.Sync,
                    checked = app.prefs.autoSync,
                    onCheckedChange = { app.prefs.autoSync = (it) },
                )
            }

            SectionLabel("关于")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingRow(
                    title = "版本",
                    subtitle = "0.3.0 · Compose Rich Editor 1.3.0（Apache-2.0）· LXGW WenKai Lite（OFL-1.1）",
                    showChevron = false,
                )
            }
        }
    }
}

private fun cloudSubtitle(app: AppState): String {
    if (app.prefs.webdavUrl.isBlank()) return "未配置"
    val status = app.prefs.lastSyncStatus
    return if (status.isBlank()) app.prefs.webdavUrl else status
}
