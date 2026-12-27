package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.editor.MarkdownTools
import com.linuxwff.jianmo.editor.QuickBarConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(app: AppState) {
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()
    var showBackups by remember { mutableStateOf(false) }
    var backups by remember { mutableStateOf<List<File>>(emptyList()) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    var pendingDeleteBackup by remember { mutableStateOf<String?>(null) }
    var showSnippetDialog by remember { mutableStateOf(false) }
    var showQuickConfig by remember { mutableStateOf(false) }
    var quickConfigDraft by remember { mutableStateOf(QuickBarConfig.defaultBars()) }
    var addBarIndex by remember { mutableStateOf<Int?>(null) }
    var snippetDraft by remember { mutableStateOf("") }
    var showSensitiveDialog by remember { mutableStateOf(false) }
    var sensitiveDraft by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinDraft by remember { mutableStateOf("") }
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
                    title = "简墨 v0.3.4.13",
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
                CardDivider()
                SettingRow(
                    title = "本地备份与恢复",
                    subtitle = "创建和恢复本地完整备份（文章、图片、统计、历史）",
                    icon = Icons.Outlined.Sync,
                    onClick = {
                        scope.launch {
                            backups = withContext(Dispatchers.IO) { app.repo.listBackups() }
                            showBackups = true
                        }
                    },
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
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "稿纸背景", fontSize = 16.sp, color = colors.ink)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagButton(label = "默认", selected = app.prefs.paperStyle == "default", onClick = { app.prefs.paperStyle = "default" })
                        TagButton(label = "暖纸", selected = app.prefs.paperStyle == "warm", onClick = { app.prefs.paperStyle = "warm" })
                        TagButton(label = "护眼", selected = app.prefs.paperStyle == "green", onClick = { app.prefs.paperStyle = "green" })
                        TagButton(label = "深灰", selected = app.prefs.paperStyle == "gray", onClick = { app.prefs.paperStyle = "gray" })
                    }
                }
                CardDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "图片圆角", fontSize = 16.sp, color = colors.ink)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "直角", 8 to "小", 12 to "中", 24 to "大").forEach { (value, label) ->
                            TagButton(
                                label = label,
                                selected = app.prefs.imageCornerRadius == value,
                                onClick = { app.prefs.imageCornerRadius = value },
                            )
                        }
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

            SectionLabel("写作目标")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "每日字数目标", fontSize = 16.sp, color = colors.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(text = "用于每日统计中的目标进度显示", fontSize = 12.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0 to "关闭", 300 to "300 字", 500 to "500 字", 1000 to "1000 字", 2000 to "2000 字").forEach { (value, label) ->
                            TagButton(
                                label = label,
                                selected = app.prefs.dailyGoal == value,
                                onClick = { app.prefs.dailyGoal = value },
                            )
                        }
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
                    title = "粘贴多行文本保留空行",
                    subtitle = "关闭后粘贴多行文本时会去除空行",
                    checked = app.prefs.pasteKeepBlankLines,
                    onCheckedChange = { app.prefs.pasteKeepBlankLines = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "打字机模式",
                    subtitle = "高亮当前光标所在行，淡化其他文字（纯文本模式）",
                    checked = app.prefs.typewriterMode,
                    onCheckedChange = { app.prefs.typewriterMode = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "快捷输入栏",
                    subtitle = "在编辑器下方显示时间、日期、星期快捷插入按钮",
                    checked = app.prefs.quickInputBar,
                    onCheckedChange = { app.prefs.quickInputBar = it },
                )
                CardDivider()
                SettingRow(
                    title = "快捷输入栏配置",
                    subtitle = "5 栏可配置：添加/删除内置动作、自定义短语，调整顺序",
                    icon = Icons.Outlined.Edit,
                    onClick = {
                        quickConfigDraft = QuickBarConfig.parse(app.prefs.quickBarConfig)
                        showQuickConfig = true
                    },
                )
                CardDivider()
                SettingRow(
                    title = "自定义快捷输入项",
                    subtitle = "每行一个短语，显示在快捷输入栏中，点击即可插入",
                    icon = Icons.Outlined.Edit,
                    onClick = {
                        snippetDraft = app.prefs.quickSnippets
                        showSnippetDialog = true
                    },
                )
                CardDivider()
                SettingRow(
                    title = "敏感词高亮",
                    subtitle = "在编辑器中高亮显示自定义敏感词（每行或逗号分隔）",
                    icon = Icons.Outlined.Search,
                    onClick = {
                        sensitiveDraft = app.prefs.sensitiveWords
                        showSensitiveDialog = true
                    },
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

            SectionLabel("窗口与安全")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingSwitchRow(
                    title = "隐藏状态栏",
                    subtitle = "隐藏系统状态栏，获得更沉浸的写作界面",
                    checked = app.prefs.hideStatusBar,
                    onCheckedChange = { app.prefs.hideStatusBar = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "滚动隐藏顶栏",
                    subtitle = "向下滚动正文时自动隐藏编辑页顶栏",
                    checked = app.prefs.hideTopBarOnScroll,
                    onCheckedChange = { app.prefs.hideTopBarOnScroll = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "屏幕常亮",
                    subtitle = "写作时保持屏幕不熄灭",
                    checked = app.prefs.keepScreenOn,
                    onCheckedChange = { app.prefs.keepScreenOn = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "换行时自动插入空行",
                    subtitle = "纯文本/双栏模式按回车时额外插入一个空行",
                    checked = app.prefs.autoBlankLineOnNewline,
                    onCheckedChange = { app.prefs.autoBlankLineOnNewline = it },
                )
                CardDivider()
                SettingSwitchRow(
                    title = "指纹锁",
                    subtitle = "启动应用时需要指纹或应用锁密码解锁",
                    checked = app.prefs.appLock,
                    onCheckedChange = { app.prefs.appLock = it },
                )
                CardDivider()
                SettingRow(
                    title = "应用锁密码",
                    subtitle = "4-8 位数字，默认 1234",
                    showChevron = true,
                    onClick = {
                        pinDraft = app.prefs.appLockPin
                        showPinDialog = true
                    },
                )
                CardDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "新文章默认光标位置", fontSize = 16.sp, color = colors.ink)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagButton(label = "标题", selected = app.prefs.newArticleCursor == "title", onClick = { app.prefs.newArticleCursor = "title" })
                        TagButton(label = "正文", selected = app.prefs.newArticleCursor == "body", onClick = { app.prefs.newArticleCursor = "body" })
                    }
                }
            }

            SectionLabel("关于")
            GroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                SettingRow(
                    title = "版本",
                    subtitle = "0.3.4.9 · 自研 Markdown 编辑器 · LXGW WenKai Lite（OFL-1.1）",
                    showChevron = false,
                )
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = colors.card,
            title = { Text("应用锁密码") },
            text = {
                Column {
                    Text("请输入 4-8 位数字作为应用锁密码：", fontSize = 12.5.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    FlatField(
                        value = pinDraft,
                        onValueChange = { pinDraft = it.filter { ch -> ch.isDigit() }.take(8) },
                        placeholder = "例如：1234",
                        password = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleaned = pinDraft.filter { it.isDigit() }
                    if (cleaned.length < 4) {
                        app.toast("密码至少需要 4 位数字")
                    } else {
                        app.prefs.appLockPin = cleaned
                        showPinDialog = false
                        app.toast("应用锁密码已更新")
                    }
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("取消") }
            },
        )
    }

    if (showSensitiveDialog) {
        AlertDialog(
            onDismissRequest = { showSensitiveDialog = false },
            containerColor = colors.card,
            title = { Text("敏感词高亮") },
            text = {
                Column {
                    Text("每行或逗号分隔一个敏感词，编辑器中命中内容会以暖色底高亮：", fontSize = 12.5.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    FlatField(
                        value = sensitiveDraft,
                        onValueChange = { sensitiveDraft = it },
                        placeholder = "例如：测试\n敏感词",
                        singleLine = false,
                        modifier = Modifier.heightIn(min = 130.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    app.prefs.sensitiveWords = sensitiveDraft
                    showSensitiveDialog = false
                    app.toast("已保存敏感词")
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSensitiveDialog = false }) { Text("取消") }
            },
        )
    }

    if (showQuickConfig) {
        val snippets = MarkdownTools.parseQuickSnippets(app.prefs.quickSnippets)
        AlertDialog(
            onDismissRequest = { showQuickConfig = false },
            containerColor = colors.card,
            title = { Text("快捷输入栏配置") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                ) {
                    Text("5 栏快捷输入，空栏不显示；每栏可添加内置动作或自定义短语，可调整顺序。", fontSize = 12.sp, color = colors.secondary)
                    Spacer(Modifier.height(8.dp))
                    quickConfigDraft.forEachIndexed { bi, actions ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("栏${bi + 1}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { addBarIndex = bi }) { Text("＋添加", fontSize = 12.sp) }
                        }
                        if (actions.isEmpty()) {
                            Text("（空，不显示此栏）", fontSize = 11.5.sp, color = colors.secondary)
                        }
                        actions.forEachIndexed { ai, token ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                QuickActionPreview(token = token, customSnippets = snippets, size = 26.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    QuickBarConfig.label(token, snippets),
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    if (ai > 0) {
                                        val list = actions.toMutableList()
                                        val t = list.removeAt(ai); list.add(ai - 1, t)
                                        quickConfigDraft = quickConfigDraft.mapIndexed { idx, b -> if (idx == bi) list else b }
                                    }
                                }) { Text("↑", fontSize = 11.sp) }
                                TextButton(onClick = {
                                    if (ai < actions.size - 1) {
                                        val list = actions.toMutableList()
                                        val t = list.removeAt(ai); list.add(ai + 1, t)
                                        quickConfigDraft = quickConfigDraft.mapIndexed { idx, b -> if (idx == bi) list else b }
                                    }
                                }) { Text("↓", fontSize = 11.sp) }
                                TextButton(onClick = {
                                    val list = actions.toMutableList()
                                    list.removeAt(ai)
                                    quickConfigDraft = quickConfigDraft.mapIndexed { idx, b -> if (idx == bi) list else b }
                                }) { Text("删", fontSize = 11.sp) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    app.prefs.quickBarConfig = QuickBarConfig.encode(quickConfigDraft)
                    showQuickConfig = false
                    app.toast("已保存快捷输入栏配置")
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickConfig = false }) { Text("取消") }
            },
        )
    }

    if (addBarIndex != null) {
        val bi = addBarIndex ?: 0
        val snippets = MarkdownTools.parseQuickSnippets(app.prefs.quickSnippets)
        AlertDialog(
            onDismissRequest = { addBarIndex = null },
            containerColor = colors.card,
            title = { Text("添加到栏${bi + 1}") },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    QuickBarConfig.builtins.forEach { def ->
                        TextButton(
                            onClick = {
                                val list = quickConfigDraft.getOrNull(bi).orEmpty() + def.id
                                quickConfigDraft = quickConfigDraft.mapIndexed { idx, b -> if (idx == bi) list else b }
                                addBarIndex = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(def.label, fontSize = 13.sp, modifier = Modifier.fillMaxWidth()) }
                    }
                    if (snippets.isNotEmpty()) {
                        Text("自定义短语", fontSize = 12.sp, color = colors.secondary, modifier = Modifier.padding(top = 6.dp))
                    }
                    snippets.forEachIndexed { idx, sn ->
                        TextButton(
                            onClick = {
                                val list = quickConfigDraft.getOrNull(bi).orEmpty() + "snippet:$idx"
                                quickConfigDraft = quickConfigDraft.mapIndexed { i, b -> if (i == bi) list else b }
                                addBarIndex = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(sn.replace("\n", " "), fontSize = 13.sp, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addBarIndex = null }) { Text("关闭") }
            },
        )
    }

    if (showSnippetDialog) {
        AlertDialog(
            onDismissRequest = { showSnippetDialog = false },
            containerColor = colors.card,
            title = { Text("自定义快捷输入项") },
            text = {
                Column {
                    Text("每行一个快捷短语，保存后显示在编辑器快捷输入栏：", fontSize = 12.5.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    FlatField(
                        value = snippetDraft,
                        onValueChange = { snippetDraft = it },
                        placeholder = "例如：\n草稿\n——简墨",
                        singleLine = false,
                        modifier = Modifier.heightIn(min = 130.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    app.prefs.quickSnippets = snippetDraft
                    showSnippetDialog = false
                    app.toast("已保存快捷输入项")
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSnippetDialog = false }) { Text("取消") }
            },
        )
    }

    if (showBackups) {
        AlertDialog(
            onDismissRequest = { showBackups = false },
            containerColor = colors.card,
            title = { Text("本地备份与恢复") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (backups.isEmpty()) {
                        Text("暂无本地备份", fontSize = 14.sp, color = colors.secondary)
                    }
                    backups.forEach { file ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, fontSize = 13.sp, color = colors.ink, maxLines = 1)
                                Text("${(file.length() / 1024).coerceAtLeast(1)} KB", fontSize = 11.5.sp, color = colors.secondary)
                            }
                            TextButton(onClick = { pendingRestore = file.name }) { Text("恢复") }
                            TextButton(onClick = { pendingDeleteBackup = file.name }) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFFF3B30)) }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            val name = withContext(Dispatchers.IO) { app.repo.createBackup() }
                            backups = withContext(Dispatchers.IO) { app.repo.listBackups() }
                            app.toast(if (name != null) "已创建备份" else "备份失败")
                        }
                    }) { Text("立即备份") }
                    TextButton(onClick = { showBackups = false }) { Text("关闭") }
                }
            },
        )
    }

    pendingRestore?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = colors.card,
            title = { Text("恢复备份") },
            text = { Text("恢复备份将覆盖当前所有文章、图片、统计和历史记录，确定恢复《$name》吗？") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    showBackups = false
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { app.repo.restoreBackup(name) }
                        if (ok) {
                            app.reloadFromDisk()
                            app.screen = AppScreen.Home
                            app.toast("已恢复备份")
                        } else {
                            app.toast("恢复失败")
                        }
                    }
                }) { Text("恢复", color = androidx.compose.ui.graphics.Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("取消") }
            },
        )
    }

    pendingDeleteBackup?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBackup = null },
            containerColor = colors.card,
            title = { Text("删除备份") },
            text = { Text("确定删除备份文件《$name》吗？删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteBackup = null
                    scope.launch {
                        withContext(Dispatchers.IO) { app.repo.deleteBackup(name) }
                        backups = withContext(Dispatchers.IO) { app.repo.listBackups() }
                        app.toast("已删除备份")
                    }
                }) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBackup = null }) { Text("取消") }
            },
        )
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
