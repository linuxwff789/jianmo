package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) app.importFromUri(uri)
    }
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
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 4.dp, bottom = 28.dp),
        ) {
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingRow(
                    title = "简墨 v0.3.2.4",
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
                CardDivider()
                SettingRow(
                    title = "从其他 App 导入",
                    subtitle = "选择 txt / md 等文本文件新建文章",
                    icon = Icons.Outlined.Edit,
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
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
                            text = "正文字号",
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

            SectionLabel("排版")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingSlider(
                    title = "标题字号",
                    valueLabel = "${app.prefs.titleFontSize.toInt()} sp",
                    value = app.prefs.titleFontSize,
                    range = 14f..28f,
                    steps = 13,
                    onChange = { app.prefs.titleFontSize = it },
                )
                CardDivider()
                SettingSlider(
                    title = "行间距",
                    valueLabel = "%.1f".format(app.prefs.lineSpacing),
                    value = app.prefs.lineSpacing,
                    range = 1.2f..2.2f,
                    steps = 9,
                    onChange = { app.prefs.lineSpacing = it },
                )
                CardDivider()
                SettingSlider(
                    title = "段间距",
                    valueLabel = "${app.prefs.paragraphSpacing.toInt()} dp",
                    value = app.prefs.paragraphSpacing,
                    range = 0f..24f,
                    steps = 11,
                    onChange = { app.prefs.paragraphSpacing = it },
                )
                CardDivider()
                SettingSlider(
                    title = "左右边距",
                    valueLabel = "${app.prefs.horizontalMargin.toInt()} dp",
                    value = app.prefs.horizontalMargin,
                    range = 8f..40f,
                    steps = 15,
                    onChange = { app.prefs.horizontalMargin = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "段首缩进",
                    subtitle = "正文段落首行缩进两个字符",
                    checked = app.prefs.firstLineIndent,
                    onCheckedChange = { app.prefs.firstLineIndent = it },
                )
                CardDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "字体", fontSize = 16.sp, color = colors.ink)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagButton(label = "霞鹜文楷", selected = app.prefs.fontMode == "wenkai", onClick = { app.prefs.fontMode = "wenkai" })
                        TagButton(label = "系统", selected = app.prefs.fontMode == "system", onClick = { app.prefs.fontMode = "system" })
                        TagButton(label = "等宽", selected = app.prefs.fontMode == "mono", onClick = { app.prefs.fontMode = "mono" })
                    }
                }
            }

            SectionLabel("编辑与复制")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "字数统计", fontSize = 16.sp, color = colors.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(text = "字数统计模式与标点符号", fontSize = 12.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagButton(label = "非空白字符", selected = app.prefs.wordCountMode == "chars", onClick = { app.prefs.wordCountMode = "chars" })
                        TagButton(label = "全部字符", selected = app.prefs.wordCountMode == "all", onClick = { app.prefs.wordCountMode = "all" })
                        TagButton(label = "单词模式", selected = app.prefs.wordCountMode == "words", onClick = { app.prefs.wordCountMode = "words" })
                    }
                }
                CardDivider()
                SettingSwitchRow(
                    title = "智能自动补全",
                    subtitle = "输入括号、引号、书名号等成对符号时自动补全",
                    checked = app.prefs.autoPair,
                    onCheckedChange = { app.prefs.autoPair = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "自动成对删除符号",
                    subtitle = "光标位于空的一对符号之间时，退格同时删除两侧符号",
                    checked = app.prefs.autoDeleteSymbols,
                    onCheckedChange = { app.prefs.autoDeleteSymbols = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "快捷输入栏",
                    subtitle = "在编辑器下方显示时间、日期、星期快捷插入按钮",
                    checked = app.prefs.quickInputBar,
                    onCheckedChange = { app.prefs.quickInputBar = it },
                )
                CardDivider()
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
                    subtitle = "0.3.2.4 · 自研 Markdown 编辑器 · LXGW WenKai Lite（OFL-1.1）",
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

@Composable
private fun SettingSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    val colors = LocalAppColors.current
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, fontSize = 16.sp, color = colors.ink, modifier = Modifier.weight(1f))
            Text(text = valueLabel, fontSize = 13.sp, color = colors.secondary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.border,
            ),
        )
    }
}
