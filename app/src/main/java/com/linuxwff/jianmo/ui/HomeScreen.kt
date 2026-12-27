package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.editor.MarkdownTools
import com.linuxwff.jianmo.export.ArticleExporter
import com.linuxwff.jianmo.export.BookMerger
import com.linuxwff.jianmo.data.ArticleGrouping
import com.linuxwff.jianmo.data.ArticleMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(app: AppState) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(app, isOpen = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalAppColors.current.paper),
        ) {
            when {
                !app.loaded -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = LocalAppColors.current.accent)
                }

                app.currentArticle == null -> EmptyArticles(app)

                else -> {
                    val article = app.currentArticle!!
                    key(article.id, app.syncEpoch) {
                        EditorScreen(
                            app = app,
                            articleId = article.id,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyArticles(app: AppState) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "还没有文章", color = colors.secondary, fontSize = 15.sp)
        Spacer(Modifier.height(14.dp))
        TagButton(label = "创建新文章", selected = true, onClick = { app.createArticle() })
    }
}

@Composable
private fun DrawerContent(app: AppState, isOpen: Boolean, onClose: () -> Unit) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var showTrash by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ArticleMeta?>(null) }
    var pendingPurge by remember { mutableStateOf<ArticleMeta?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showVolumeDialog by remember { mutableStateOf(false) }
    var volumeDraft by remember { mutableStateOf("") }
    var showDeleteEmptyConfirm by remember { mutableStateOf(false) }
    var showMergeConfirm by remember { mutableStateOf(false) }
    var showVolumeManager by remember { mutableStateOf(false) }
    var volumeEditMode by remember { mutableStateOf<String?>(null) }
    var volumeNameDraft by remember { mutableStateOf("") }
    var pendingDeleteVolume by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val collapsedVolumes = remember { mutableStateMapOf<String, Boolean>() }
    val summaries = remember { mutableStateMapOf<String, String>() }
    val wordCounts = remember { mutableStateMapOf<String, Int>() }
    val deleted = app.articles.filter { it.deleted }.sortedByDescending { it.updatedAt }

    LaunchedEffect(isOpen, app.articles.size, app.syncEpoch) {
        if (!isOpen) return@LaunchedEffect
        val snapshot = app.visibleArticles
        val bodies = withContext(Dispatchers.IO) {
            snapshot.associate { it.id to app.repo.readBody(it.id) }
        }
        summaries.clear()
        summaries.putAll(bodies.mapValues { makeSummary(it.value) })
        wordCounts.clear()
        wordCounts.putAll(bodies.mapValues { MarkdownTools.countWords(it.value, app.prefs.wordCountMode) })
    }

    val list = app.visibleArticles.filter { article ->
        if (query.isBlank()) true
        else article.title.contains(query, ignoreCase = true) ||
            summaries[article.id]?.contains(query, ignoreCase = true) == true
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.86f)
            .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
            .background(colors.card)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "篇章 (${app.visibleArticles.size})",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                )
                Text(text = "简墨", fontSize = 12.sp, color = colors.secondary)
            }
            RoundButton(
                onClick = { searchOpen = !searchOpen },
                icon = Icons.Outlined.Search,
                contentDescription = "搜索",
                size = 38.dp,
            )
            Spacer(Modifier.width(8.dp))
            RoundButton(
                onClick = {
                    app.createArticle()
                    onClose()
                },
                icon = Icons.Outlined.Add,
                contentDescription = "新建文章",
                size = 38.dp,
            )
            Spacer(Modifier.width(8.dp))
            Box {
                RoundButton(
                    onClick = { showMore = true },
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = "篇章更多",
                    size = 38.dp,
                )
                DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }, containerColor = colors.card) {
                    DropdownMenuItem(
                        text = { Text("卷管理") },
                        onClick = {
                            showMore = false
                            showVolumeManager = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("简洁列表模式") },
                        trailingIcon = {
                            if (app.prefs.compactList) Icon(Icons.Outlined.Check, null, tint = colors.accent)
                        },
                        onClick = {
                            app.prefs.compactList = !app.prefs.compactList
                            showMore = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("移动当前文章到卷…") },
                        onClick = {
                            volumeDraft = app.currentArticle?.volume ?: ""
                            showMore = false
                            showVolumeDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("收起所有卷") },
                        onClick = {
                            list.mapNotNull { it.volume.trim().takeIf { v -> v.isNotEmpty() } }
                                .distinct()
                                .forEach { collapsedVolumes[it] = true }
                            showMore = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("合并成书导出") },
                        onClick = {
                            showMore = false
                            showMergeConfirm = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除所有空文章") },
                        onClick = {
                            showMore = false
                            showDeleteEmptyConfirm = true
                        },
                    )
                }
            }
        }

        if (searchOpen) {
            FlatField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索文章",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        val groups = ArticleGrouping.group(list)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            groups.forEach { group ->
                if (group.volume.isNotEmpty()) {
                    item(key = "volume-${group.volume}") {
                        VolumeHeader(
                            volume = group.volume,
                            count = group.articles.size,
                            collapsed = collapsedVolumes[group.volume] == true,
                            onClick = {
                                collapsedVolumes[group.volume] = collapsedVolumes[group.volume] != true
                            },
                        )
                    }
                }
                if (group.volume.isEmpty() || collapsedVolumes[group.volume] != true) {
                    items(group.articles, key = { it.id }) { article ->
                        DrawerItem(
                            article = article,
                            summary = summaries[article.id].orEmpty(),
                            wordCount = wordCounts[article.id] ?: 0,
                            compact = app.prefs.compactList,
                            selected = app.currentId == article.id,
                            onClick = {
                                app.selectArticle(article.id)
                                onClose()
                            },
                            onLongClick = { pendingDelete = article },
                            onDelete = { pendingDelete = article },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        if (deleted.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTrash = true }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(text = "废纸篓 (${deleted.size})", fontSize = 14.sp, color = colors.secondary)
            }
        }
    }

    if (showTrash) {
        AlertDialog(
            onDismissRequest = { showTrash = false },
            containerColor = colors.card,
            title = { Text("废纸篓") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (deleted.isEmpty()) {
                        Text("废纸篓是空的", color = colors.secondary, fontSize = 14.sp)
                    }
                    deleted.forEach { article ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = article.title.ifBlank { "<未命名>" },
                                    fontSize = 15.sp,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "更新于 ${formatShortDate(article.updatedAt)}",
                                    fontSize = 11.5.sp,
                                    color = colors.secondary,
                                )
                            }
                            TextButton(onClick = { app.restoreArticle(article.id) }) {
                                Text("恢复")
                            }
                            TextButton(onClick = { pendingPurge = article }) {
                                Text("删除", color = Color(0xFFFF3B30))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        enabled = deleted.isNotEmpty(),
                    ) {
                        Text("清空", color = if (deleted.isNotEmpty()) Color(0xFFFF3B30) else LocalAppColors.current.secondary)
                    }
                    TextButton(onClick = { showTrash = false }) { Text("关闭") }
                }
            },
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.card,
            title = { Text("删除文章") },
            text = { Text("确定删除《${target.title.ifBlank { "未命名" }}》吗？文章会移入废纸篓，可在废纸篓中恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    pendingDelete = null
                    app.deleteArticle(id)
                }) { Text("删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }

    pendingPurge?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingPurge = null },
            containerColor = colors.card,
            title = { Text("彻底删除") },
            text = { Text("确定彻底删除《${target.title.ifBlank { "未命名" }}》吗？删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    pendingPurge = null
                    app.purgeArticle(id)
                }) { Text("彻底删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingPurge = null }) { Text("取消") }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.card,
            title = { Text("清空废纸篓") },
            text = { Text("将彻底删除废纸篓中的 ${deleted.size} 篇文章，删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    app.clearTrash()
                }) { Text("清空", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showVolumeDialog) {
        AlertDialog(
            onDismissRequest = { showVolumeDialog = false },
            containerColor = colors.card,
            title = { Text("移动到卷") },
            text = {
                Column {
                    Text("输入卷名，留空表示移出卷（可在「卷管理」中新建/重命名/删除卷）：", fontSize = 12.5.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    FlatField(
                        value = volumeDraft,
                        onValueChange = { volumeDraft = it },
                        placeholder = "例如：卷一",
                    )
                    val names = app.allVolumeNames()
                    if (names.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            names.forEach { name ->
                                TagButton(
                                    label = name,
                                    selected = volumeDraft.trim() == name,
                                    onClick = { volumeDraft = name },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = app.currentId
                    if (id != null) {
                        val name = volumeDraft.trim()
                        app.setArticleVolume(id, name)
                        app.toast(if (name.isEmpty()) "已移出卷" else "已移动到《$name》")
                    }
                    showVolumeDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showVolumeDialog = false }) { Text("取消") }
            },
        )
    }

    if (showVolumeManager) {
        val names = app.allVolumeNames()
        AlertDialog(
            onDismissRequest = { showVolumeManager = false },
            containerColor = colors.card,
            title = { Text("卷管理") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (names.isEmpty()) {
                        Text("暂无卷，点击下方「新建卷」创建", fontSize = 14.sp, color = colors.secondary)
                    }
                    names.forEach { name ->
                        val count = app.visibleArticles.count { it.volume.trim() == name }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontSize = 15.sp, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$count 篇文章", fontSize = 11.5.sp, color = colors.secondary)
                            }
                            TextButton(onClick = {
                                volumeEditMode = "rename:$name"
                                volumeNameDraft = name
                            }) { Text("重命名") }
                            TextButton(onClick = { pendingDeleteVolume = name }) {
                                Text("删除", color = Color(0xFFFF3B30))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        volumeEditMode = "new"
                        volumeNameDraft = ""
                    }) { Text("新建卷") }
                    TextButton(onClick = { showVolumeManager = false }) { Text("关闭") }
                }
            },
        )
    }

    val editMode = volumeEditMode
    if (editMode != null) {
        val isNew = editMode == "new"
        AlertDialog(
            onDismissRequest = { volumeEditMode = null },
            containerColor = colors.card,
            title = { Text(if (isNew) "新建卷" else "重命名卷") },
            text = {
                Column {
                    Text(if (isNew) "输入新卷名称：" else "输入新的卷名称，卷内文章会一起移动：", fontSize = 12.5.sp, color = colors.secondary)
                    Spacer(Modifier.height(10.dp))
                    FlatField(
                        value = volumeNameDraft,
                        onValueChange = { volumeNameDraft = it },
                        placeholder = "例如：卷一",
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val draft = volumeNameDraft
                    val ok = if (isNew) {
                        app.createVolume(draft)
                    } else {
                        app.renameVolume(editMode.removePrefix("rename:"), draft)
                    }
                    if (ok) {
                        app.toast(if (isNew) "已创建卷" else "已重命名卷")
                        volumeEditMode = null
                    } else {
                        app.toast("卷名无效或已存在")
                    }
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { volumeEditMode = null }) { Text("取消") }
            },
        )
    }

    val deleteVol = pendingDeleteVolume
    if (deleteVol != null) {
        val count = app.visibleArticles.count { it.volume.trim() == deleteVol }
        AlertDialog(
            onDismissRequest = { pendingDeleteVolume = null },
            containerColor = colors.card,
            title = { Text("删除卷") },
            text = { Text("确定删除卷《$deleteVol》吗？卷内 $count 篇文章会移到未分组，文章本身不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    app.deleteVolume(deleteVol)
                    pendingDeleteVolume = null
                    app.toast("已删除卷")
                }) { Text("删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVolume = null }) { Text("取消") }
            },
        )
    }

    if (showMergeConfirm) {
        AlertDialog(
            onDismissRequest = { showMergeConfirm = false },
            containerColor = colors.card,
            title = { Text("合并成书导出") },
            text = { Text("将把当前 ${app.visibleArticles.size} 篇文章按卷顺序合并导出为 Markdown 文件，保存到 Download 目录。") },
            confirmButton = {
                TextButton(onClick = {
                    showMergeConfirm = false
                    val snapshot = app.visibleArticles
                    val ctx = app.appContext
                    scope.launch {
                        val name = withContext(Dispatchers.IO) {
                            val entries = snapshot.map { it to app.repo.readBody(it.id) }
                            val merged = BookMerger.merge(entries)
                            ArticleExporter.exportMergedMarkdown(ctx, "合书", merged)
                        }
                        app.toast(if (name != null) "已导出：$name" else "导出失败")
                    }
                }) { Text("导出") }
            },
            dismissButton = {
                TextButton(onClick = { showMergeConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showDeleteEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteEmptyConfirm = false },
            containerColor = colors.card,
            title = { Text("删除所有空文章") },
            text = { Text("将把标题和正文都为空的文章移入废纸篓，确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteEmptyConfirm = false
                    app.deleteEmptyArticles { count ->
                        app.toast(if (count > 0) "已删除 $count 篇空文章" else "没有空文章")
                    }
                }) { Text("删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteEmptyConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun VolumeHeader(
    volume: String,
    count: Int,
    collapsed: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.chip.copy(alpha = 0.75f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (collapsed) Icons.Outlined.KeyboardArrowRight else Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (collapsed) "展开卷" else "收起卷",
            tint = colors.secondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$volume ($count)",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerItem(
    article: ArticleMeta,
    summary: String,
    wordCount: Int,
    compact: Boolean = false,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.chip else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = article.title.ifBlank { "<未命名>" },
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact && summary.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = summary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = colors.secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                Text(
                    text = "更新于 ${formatShortDate(article.updatedAt)}, $wordCount 字",
                    fontSize = 11.5.sp,
                    color = colors.secondary.copy(alpha = 0.85f),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "删除文章",
                    tint = colors.secondary.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(0.5.dp)
                .background(colors.divider.copy(alpha = 0.6f)),
        )
    }
}

private fun formatShortDate(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))

private fun makeSummary(markdown: String): String {
    val sb = StringBuilder()
    for (raw in markdown.lines()) {
        var line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("```")) continue
        line = line.replace(Regex("^#{1,6}\\s*"), "")
        line = line.replace(Regex("^>\\s?"), "")
        line = line.replace(Regex("^[-*+]\\s+\\[[ xX]]\\s+"), "")
        line = line.replace(Regex("^[-*+]\\s+"), "")
        line = line.replace(Regex("^\\d+\\.\\s+"), "")
        line = line.replace(Regex("!\\[[^\\]]*\\]\\([^)]*\\)"), "")
        line = line.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)")) { it.groupValues[1] }
        line = line.replace("**", "").replace("~~", "").replace("`", "").replace("\\", "")
        if (line.isNotBlank()) sb.append(line).append(' ')
        if (sb.length > 100) break
    }
    return sb.toString().trim().take(80)
}
