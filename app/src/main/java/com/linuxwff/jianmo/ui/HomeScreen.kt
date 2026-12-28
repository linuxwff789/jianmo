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
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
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
        scrimColor = Color.Black.copy(alpha = 0.08f),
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
                    key(article.id, app.secondEditorMode, app.syncEpoch) {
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
    var volumeTargetId by remember { mutableStateOf<String?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var reorderMode by remember { mutableStateOf(false) }
    var showBooksSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val collapsedVolumes = remember { mutableStateMapOf<String, Boolean>() }
    val summaries = remember { mutableStateMapOf<String, String>() }
    val wordCounts = remember { mutableStateMapOf<String, Int>() }
    val summaryCache = remember { mutableMapOf<String, Pair<Long, String>>() }
    val countCache = remember { mutableMapOf<String, Pair<Long, Int>>() }
    var cacheEpoch by remember { mutableStateOf(app.syncEpoch) }
    val deleted = app.articles.filter { it.deleted }.sortedByDescending { it.updatedAt }
    val wordCountMode = app.prefs.wordCountMode
    var cacheWordMode by remember { mutableStateOf(wordCountMode) }

    LaunchedEffect(isOpen, app.articles.size, app.syncEpoch, wordCountMode) {
        if (!isOpen) return@LaunchedEffect
        val snapshot = app.visibleArticles
        if (cacheEpoch != app.syncEpoch) {
            summaryCache.clear()
            countCache.clear()
            cacheEpoch = app.syncEpoch
        }
        if (cacheWordMode != wordCountMode) {
            countCache.clear()
            cacheWordMode = wordCountMode
        }
        val stale = snapshot.filter { meta ->
            summaryCache[meta.id]?.first != meta.updatedAt || countCache[meta.id]?.first != meta.updatedAt
        }
        val computed = withContext(Dispatchers.IO) {
            stale.map { meta ->
                val body = app.repo.readBody(meta.id)
                Triple(meta.id, makeSummary(body), MarkdownTools.countWords(body, wordCountMode))
            }
        }
        val byId = snapshot.associateBy { it.id }
        for ((id, summary, count) in computed) {
            val stamp = byId[id]?.updatedAt ?: 0L
            summaryCache[id] = stamp to summary
            countCache[id] = stamp to count
        }
        val ids = byId.keys
        summaryCache.keys.retainAll(ids)
        countCache.keys.retainAll(ids)
        summaries.clear()
        summaries.putAll(snapshot.associate { it.id to (summaryCache[it.id]?.second ?: "") })
        wordCounts.clear()
        wordCounts.putAll(snapshot.associate { it.id to (countCache[it.id]?.second ?: 0) })
    }

    val list = ArticleGrouping.sort(
        app.visibleArticles.filter { article ->
            if (query.isBlank()) true
            else article.title.contains(query, ignoreCase = true) ||
                summaries[article.id]?.contains(query, ignoreCase = true) == true
        },
        app.prefs.listSortMode,
    )

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.92f)
            .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
            .background(colors.card)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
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
            IconButton(
                onClick = { searchOpen = !searchOpen },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = colors.ink)
            }
            IconButton(
                onClick = {
                    if (!reorderMode) {
                        app.initManualOrder()
                        app.prefs.listSortMode = "manual"
                        reorderMode = true
                    } else {
                        reorderMode = false
                    }
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Outlined.SwapVert,
                    contentDescription = "修改顺序 / 拖动排序模式",
                    tint = if (reorderMode) colors.accent else colors.ink,
                )
            }
            Box {
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.Outlined.FormatAlignLeft,
                        contentDescription = "排序规则",
                        tint = if (app.prefs.listSortMode == "updated_desc") colors.ink else colors.accent,
                    )
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }, containerColor = colors.card) {
                    listOf(
                        "created_desc" to "创建时间新的排前",
                        "created_asc" to "创建时间新的排后",
                        "updated_desc" to "修改时间新的排前",
                        "updated_asc" to "修改时间新的排后",
                        "title_asc" to "标题升序",
                        "title_desc" to "标题降序",
                        "manual" to "手动排序顺序",
                    ).forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            trailingIcon = {
                                if (app.prefs.listSortMode == value) Icon(Icons.Outlined.Check, null, tint = colors.accent)
                            },
                            onClick = {
                                app.prefs.listSortMode = value
                                if (value != "manual") reorderMode = false
                                showSortMenu = false
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(if (app.prefs.listTimeType == "created") "显示时间类型（当前：创建时间）" else "显示时间类型（当前：修改时间）")
                        },
                        onClick = {
                            app.prefs.listTimeType = if (app.prefs.listTimeType == "created") "updated" else "created"
                            showSortMenu = false
                        },
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showMore = true },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = colors.ink)
                }
                DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }, containerColor = colors.card) {
                    DropdownMenuItem(
                        text = { Text("新建文章") },
                        leadingIcon = { Icon(Icons.Outlined.Add, null) },
                        onClick = {
                            showMore = false
                            app.createArticle()
                            onClose()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("简洁列表模式") },
                        trailingIcon = { if (app.prefs.compactList) Icon(Icons.Outlined.Check, null, tint = colors.accent) },
                        onClick = { app.prefs.compactList = !app.prefs.compactList; showMore = false },
                    )
                    DropdownMenuItem(
                        text = { Text("收起所有卷") },
                        onClick = {
                            list.mapNotNull { it.volume.trim().takeIf { v -> v.isNotEmpty() } }
                                .distinct()
                                .forEach { collapsedVolumes[it] = true }
                            collapsedVolumes.keys.toList().forEach { if (it.isNotEmpty()) collapsedVolumes[it] = true }
                            showMore = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("书籍") },
                        onClick = { showMore = false; showBooksSheet = true },
                    )
                    DropdownMenuItem(
                        text = { Text("在底部插入卷") },
                        onClick = {
                            showMore = false
                            volumeNameDraft = "新卷"
                            volumeEditMode = "new"
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除所有空文章") },
                        onClick = { showMore = false; showDeleteEmptyConfirm = true },
                    )
                    DropdownMenuItem(
                        text = { Text("合并成书导出") },
                        onClick = { showMore = false; showMergeConfirm = true },
                    )
                    DropdownMenuItem(
                        text = { Text("自动章节名") },
                        onClick = {
                            showMore = false
                            app.autoChapterNames { count ->
                                app.toast(if (count > 0) "已自动命名 $count 篇文章" else "没有需要自动命名的文章")
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("显示卷文章数") },
                        trailingIcon = { if (app.prefs.showVolumeCount) Icon(Icons.Outlined.Check, null, tint = colors.accent) },
                        onClick = { app.prefs.showVolumeCount = !app.prefs.showVolumeCount; showMore = false },
                    )
                    DropdownMenuItem(
                        text = { Text("卷管理") },
                        onClick = { showMore = false; showVolumeManager = true },
                    )
                    DropdownMenuItem(
                        text = { Text("移动当前文章到卷…") },
                        onClick = {
                            volumeTargetId = app.currentId
                            volumeDraft = app.currentArticle?.volume ?: ""
                            showMore = false
                            showVolumeDialog = true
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

        val groups = ArticleGrouping.group(list, if (query.isBlank()) app.allVolumeNames() else emptyList())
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
                            showCount = app.prefs.showVolumeCount,
                            collapsed = collapsedVolumes[group.volume] == true,
                            onClick = {
                                collapsedVolumes[group.volume] = collapsedVolumes[group.volume] != true
                            },
                            onAdd = {
                                app.createArticle()
                                app.currentId?.let { app.setArticleVolume(it, group.volume) }
                                onClose()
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
                            reorderMode = reorderMode,
                            showCreatedTime = app.prefs.listTimeType == "created",
                            selected = app.activeArticleId == article.id,
                            onClick = {
                                app.selectArticle(article.id)
                                onClose()
                            },
                            onLongClick = { pendingDelete = article },
                            onDelete = { pendingDelete = article },
                            onMove = {
                                volumeTargetId = article.id
                                volumeDraft = article.volume
                                showVolumeDialog = true
                            },
                            onMoveUp = { app.moveManualOrder(article.id, -1) },
                            onMoveDown = { app.moveManualOrder(article.id, 1) },
                        )
                    }
                }
            }
            if (query.isBlank()) {
                item(key = "new-volume-row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                volumeNameDraft = "新卷"
                                volumeEditMode = "new"
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("新建卷", fontSize = 14.sp, color = colors.secondary)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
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
                    val id = volumeTargetId ?: app.currentId
                    if (id != null) {
                        val name = volumeDraft.trim()
                        app.setArticleVolume(id, name)
                        app.toast(if (name.isEmpty()) "已移出卷" else "已移动到《$name》")
                    }
                    volumeTargetId = null
                    showVolumeDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { volumeTargetId = null; showVolumeDialog = false }) { Text("取消") }
            },
        )
    }

    if (showBooksSheet) {
        val volumeNames = app.allVolumeNames()
        AlertDialog(
            onDismissRequest = { showBooksSheet = false },
            containerColor = colors.card,
            title = { Text("书籍") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Row(modifier = Modifier.padding(bottom = 8.dp)) {
                        TagButton(label = "全部", selected = true, onClick = { showBooksSheet = false })
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBooksSheet = false; showTrash = true }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("废纸篓", fontSize = 16.sp, color = colors.ink)
                            Text("找回您删除的文章", fontSize = 12.sp, color = colors.secondary)
                        }
                        Text("${deleted.size}", fontSize = 14.sp, color = colors.secondary)
                    }
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBooksSheet = false }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("简墨", fontSize = 16.sp, color = colors.ink)
                            Text("默认书", fontSize = 12.sp, color = colors.secondary)
                        }
                        Text("${app.visibleArticles.size}", fontSize = 14.sp, color = colors.secondary)
                    }
                    volumeNames.forEach { vol ->
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.divider))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBooksSheet = false }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vol, fontSize = 15.sp, color = colors.ink)
                                Text("卷", fontSize = 11.5.sp, color = colors.secondary)
                            }
                            Text("${app.visibleArticles.count { it.volume.trim() == vol }}", fontSize = 14.sp, color = colors.secondary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBooksSheet = false }) { Text("关闭") }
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
    showCount: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit,
    onAdd: () -> Unit,
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.chip.copy(alpha = 0.75f))
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (collapsed) Icons.Outlined.KeyboardArrowRight else Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (collapsed) "展开卷" else "收起卷",
            tint = colors.secondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (showCount) "$volume ($count)" else volume,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onAdd,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "在卷内新建文章", tint = colors.secondary)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerItem(
    article: ArticleMeta,
    summary: String,
    wordCount: Int,
    compact: Boolean = false,
    reorderMode: Boolean = false,
    showCreatedTime: Boolean = false,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) colors.chip else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 20.dp, vertical = if (compact) 7.dp else 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = article.title.ifBlank { "<未命名>" },
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (article.format == "markdown") {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.accentSoft)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text("MD", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                        }
                    }
                }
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
                    text = (if (showCreatedTime) "创建于 " else "更新于 ") + formatShortDate(if (showCreatedTime) article.createdAt else article.updatedAt) + ", $wordCount 字",
                    fontSize = 11.5.sp,
                    color = colors.secondary.copy(alpha = 0.85f),
                )
            }
            IconButton(
                onClick = onMove,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = "移动到卷",
                    tint = colors.secondary.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp),
                )
            }
            if (reorderMode) {
                Column {
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "上移", tint = colors.secondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "下移", tint = colors.secondary, modifier = Modifier.size(18.dp))
                    }
                }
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

private val shortDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
}

private fun formatShortDate(ts: Long): String =
    shortDateFormat.get()!!.format(Date(ts))

private val SUMMARY_HEADING_RE = Regex("^#{1,6}\\s*")
private val SUMMARY_QUOTE_RE = Regex("^>\\s?")
private val SUMMARY_TASK_RE = Regex("^[-*+]\\s+\\[[ xX]]\\s+")
private val SUMMARY_BULLET_RE = Regex("^[-*+]\\s+")
private val SUMMARY_ORDERED_RE = Regex("^\\d+\\.\\s+")
private val SUMMARY_IMAGE_RE = Regex("!\\[[^\\]]*\\]\\([^)]*\\)")
private val SUMMARY_LINK_RE = Regex("\\[([^\\]]*)\\]\\([^)]*\\)")

private fun makeSummary(markdown: String): String {
    val sb = StringBuilder()
    for (raw in markdown.lineSequence()) {
        var line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("```")) continue
        line = SUMMARY_HEADING_RE.replace(line, "")
        line = SUMMARY_QUOTE_RE.replace(line, "")
        line = SUMMARY_TASK_RE.replace(line, "")
        line = SUMMARY_BULLET_RE.replace(line, "")
        line = SUMMARY_ORDERED_RE.replace(line, "")
        line = SUMMARY_IMAGE_RE.replace(line, "")
        line = SUMMARY_LINK_RE.replace(line) { it.groupValues[1] }
        line = line.replace("**", "").replace("~~", "").replace("`", "").replace("\\", "")
        if (line.isNotBlank()) sb.append(line).append(' ')
        if (sb.length > 100) break
    }
    return sb.toString().trim().take(80)
}
