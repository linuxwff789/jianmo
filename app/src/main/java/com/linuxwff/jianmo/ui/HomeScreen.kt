package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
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
        }

        if (searchOpen) {
            FlatField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索文章",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            items(list, key = { it.id }) { article ->
                DrawerItem(
                    article = article,
                    summary = summaries[article.id].orEmpty(),
                    wordCount = wordCounts[article.id] ?: 0,
                    selected = app.currentId == article.id,
                    onClick = {
                        app.selectArticle(article.id)
                        onClose()
                    },
                    onLongClick = { pendingDelete = article },
                    onDelete = { pendingDelete = article },
                )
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerItem(
    article: ArticleMeta,
    summary: String,
    wordCount: Int,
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                if (summary.isNotBlank()) {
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
                Spacer(Modifier.height(4.dp))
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
