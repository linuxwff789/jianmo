package com.linuxwff.jianmo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StrikethroughS
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.data.ArticleMeta
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import com.mohamedrejeb.richeditor.model.HeadingStyle
import com.mohamedrejeb.richeditor.model.RichTextFeature
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalRichTextApi::class)
private val MARKDOWN_FEATURES: Set<RichTextFeature> = setOf(
    RichTextFeature.Bold,
    RichTextFeature.Italic,
    RichTextFeature.Strikethrough,
    RichTextFeature.Link,
    RichTextFeature.CodeSpan,
    RichTextFeature.OrderedList,
    RichTextFeature.UnorderedList,
    RichTextFeature.Heading,
    RichTextFeature.CodeBlock,
)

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
                        EditorContent(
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

@OptIn(ExperimentalRichTextApi::class)
@Composable
private fun EditorContent(
    app: AppState,
    articleId: String,
    onOpenDrawer: () -> Unit,
) {
    val colors = LocalAppColors.current
    val initialMeta: ArticleMeta? = remember(articleId) {
        app.articles.firstOrNull { it.id == articleId }
    }
    val initialBody: String = remember(articleId) {
        app.repo.readBody(articleId)
    }

    val state: RichTextState = rememberRichTextState {
        config.features = MARKDOWN_FEATURES
        config.listTypingShortcutsEnabled = true
        config.headingTypingShortcutsEnabled = false
        config.inlineTypingShortcutsEnabled = false
        config.autoLinkEnabled = true
        setMarkdown(initialBody)
    }

    var title by remember(articleId) { mutableStateOf(initialMeta?.title ?: "") }
    var editing by remember(articleId) { mutableStateOf(true) }
    var showMore by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var linkUrl by remember { mutableStateOf("") }
    var linkText by remember { mutableStateOf("") }

    // Debounced autosave of Markdown source. Only save when the content really changed
    // relative to the baseline (prevents load/reload from triggering spurious saves/syncs).
    val baselineRef = remember(articleId) { arrayOf<String?>(null) }

    LaunchedEffect(state) {
        baselineRef[0] = state.toMarkdown()
        var first = true
        snapshotFlow { state.annotatedString.text }
            .collectLatest {
                if (first) {
                    first = false
                    return@collectLatest
                }
                delay(700)
                val md = state.toMarkdown()
                if (md != baselineRef[0]) {
                    baselineRef[0] = md
                    app.saveBody(articleId, md)
                }
            }
    }

    DisposableEffect(state) {
        app.currentMarkdownProvider = { state.toMarkdown() }
        onDispose {
            val md = state.toMarkdown()
            if (md != baselineRef[0]) {
                baselineRef[0] = md
                app.saveBody(articleId, md)
            }
            if (app.currentId == articleId) {
                app.currentMarkdownProvider = null
            }
        }
    }

    val annotated = state.annotatedString.text
    val wordCount = annotated.count { !it.isWhitespace() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Top bar.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                onClick = onOpenDrawer,
                icon = Icons.Outlined.Menu,
                contentDescription = "篇章",
            )

            BasicTextField(
                value = title,
                onValueChange = {
                    title = it
                    app.updateTitle(articleId, it)
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (title.isEmpty()) {
                            Text(
                                text = "标题",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.secondary.copy(alpha = 0.55f),
                            )
                        }
                        inner()
                    }
                },
            )

            Box {
                RoundButton(
                    onClick = { showMore = true },
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = "更多",
                )
                DropdownMenu(
                    expanded = showMore,
                    onDismissRequest = { showMore = false },
                    containerColor = colors.card,
                ) {
                    DropdownMenuItem(
                        text = { Text("复制标题") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = {
                            showMore = false
                            app.copyText("标题", title)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (app.prefs.copyAddBlankLine) "复制正文内容（段落间加空行）"
                                else "复制正文内容（不加空行）"
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = {
                            showMore = false
                            app.copyBodyText(state.toText())
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("复制 Markdown 源码") },
                        leadingIcon = { Icon(Icons.Outlined.Code, null) },
                        onClick = {
                            showMore = false
                            app.copyText("Markdown 源码", state.toMarkdown())
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("分享正文") },
                        leadingIcon = { Icon(Icons.Outlined.Share, null) },
                        onClick = {
                            showMore = false
                            app.shareText(title.ifBlank { "未命名" }, state.toText())
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除文章") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                        onClick = {
                            showMore = false
                            showDeleteDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("设置") },
                        leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                        onClick = {
                            showMore = false
                            app.screen = AppScreen.Settings
                        },
                    )
                }
            }
        }

        // Word count pill.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            LabelPill(text = wordCount.toString())
        }

        // Editor body.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            BasicRichTextEditor(
                state = state,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                readOnly = !editing,
                textStyle = TextStyle(
                    fontSize = app.prefs.fontSize.sp,
                    lineHeight = (app.prefs.fontSize * 1.7f).sp,
                    color = colors.ink,
                    fontFamily = EditorFontFamily,
                ),
                cursorBrush = SolidColor(colors.accent),
            )
        }

        // Format toolbar (above bottom bar, follows keyboard).
        if (editing) {
            FormatToolbar(
                state = state,
                onLinkClick = {
                    linkUrl = ""
                    linkText = ""
                    showLinkDialog = true
                },
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.divider),
            )
        }

        // Bottom bar.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.card)
                    .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .clickable { app.screen = AppScreen.Settings }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(text = "简墨", fontSize = 15.sp, color = colors.ink)
            }
            Spacer(Modifier.weight(1f))
            RoundButton(
                onClick = { editing = !editing },
                icon = if (editing) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                contentDescription = if (editing) "预览" else "编辑",
            )
            Spacer(Modifier.width(8.dp))
            RoundButton(
                onClick = { app.createArticle() },
                icon = Icons.Outlined.Add,
                contentDescription = "创建新文章",
            )
        }
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = colors.card,
            title = { Text("插入链接") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlatField(
                        value = linkText,
                        onValueChange = { linkText = it },
                        placeholder = "链接文字（有选中文本时可留空）",
                    )
                    FlatField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        placeholder = "https://",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val url = linkUrl.trim()
                        if (url.isNotEmpty()) {
                            if (!state.selection.collapsed) {
                                state.addLinkToSelection(url)
                            } else {
                                val text = linkText.trim().ifEmpty { url }
                                state.addLink(text, url)
                            }
                        }
                        showLinkDialog = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.card,
            title = { Text("删除文章") },
            text = { Text("确定删除《${title.ifBlank { "未命名" }}》吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        app.deleteArticle(articleId)
                    },
                ) {
                    Text("删除", color = Color(0xFFFF3B30))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@OptIn(ExperimentalRichTextApi::class)
@Composable
private fun FormatToolbar(
    state: RichTextState,
    onLinkClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    val scrollState = rememberScrollState()
    var headingMenu by remember { mutableStateOf(false) }

    val headingLabel = when (state.currentHeadingStyle) {
        HeadingStyle.H1 -> "H1"
        HeadingStyle.H2 -> "H2"
        HeadingStyle.H3 -> "H3"
        HeadingStyle.H4 -> "H4"
        HeadingStyle.H5 -> "H5"
        HeadingStyle.H6 -> "H6"
        else -> "H"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ToolbarTextButton(
                text = headingLabel,
                active = state.currentHeadingStyle != HeadingStyle.Normal,
                onClick = { headingMenu = true },
            )
            DropdownMenu(
                expanded = headingMenu,
                onDismissRequest = { headingMenu = false },
                containerColor = colors.card,
            ) {
                listOf(
                    "正文" to HeadingStyle.Normal,
                    "标题 1" to HeadingStyle.H1,
                    "标题 2" to HeadingStyle.H2,
                    "标题 3" to HeadingStyle.H3,
                    "标题 4" to HeadingStyle.H4,
                    "标题 5" to HeadingStyle.H5,
                    "标题 6" to HeadingStyle.H6,
                ).forEach { (label, style) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            headingMenu = false
                            state.setHeadingStyle(style)
                        },
                    )
                }
            }
        }

        ToolbarIconButton(
            icon = Icons.Outlined.FormatBold,
            description = "粗体",
            active = state.currentSpanStyle.fontWeight == FontWeight.Bold,
            onClick = { state.toggleSpanStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.FormatItalic,
            description = "斜体",
            active = state.currentSpanStyle.fontStyle == FontStyle.Italic,
            onClick = { state.toggleSpanStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic)) },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.StrikethroughS,
            description = "删除线",
            active = state.currentSpanStyle.textDecoration == TextDecoration.LineThrough,
            onClick = { state.toggleSpanStyle(androidx.compose.ui.text.SpanStyle(textDecoration = TextDecoration.LineThrough)) },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.Code,
            description = "行内代码",
            active = state.isCodeSpan,
            onClick = { state.toggleCodeSpan() },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.FormatListBulleted,
            description = "无序列表",
            active = state.isUnorderedList,
            onClick = { state.toggleUnorderedList() },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.FormatListNumbered,
            description = "有序列表",
            active = state.isOrderedList,
            onClick = { state.toggleOrderedList() },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.Link,
            description = "链接",
            active = state.isLink,
            onClick = onLinkClick,
        )
        ToolbarIconButton(
            icon = Icons.Outlined.Undo,
            description = "撤销",
            active = false,
            enabled = state.history.canUndo,
            onClick = { state.history.undo() },
        )
        ToolbarIconButton(
            icon = Icons.Outlined.Redo,
            description = "重做",
            active = false,
            enabled = state.history.canRedo,
            onClick = { state.history.redo() },
        )
    }
}

@Composable
private fun ToolbarSurface(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) colors.accentSoft else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ToolbarTextButton(text: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    ToolbarSurface(active = active, onClick = onClick) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) colors.accent else colors.ink,
        )
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = LocalAppColors.current
    ToolbarSurface(active = active, onClick = onClick, enabled = enabled) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = (if (active) colors.accent else colors.ink).copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun DrawerContent(app: AppState, isOpen: Boolean, onClose: () -> Unit) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var showTrash by remember { mutableStateOf(false) }
    val summaries = remember { mutableStateMapOf<String, String>() }
    val deleted = app.articles.filter { it.deleted }.sortedByDescending { it.updatedAt }

    LaunchedEffect(isOpen, app.articles.size, app.syncEpoch) {
        if (!isOpen) return@LaunchedEffect
        val snapshot = app.visibleArticles
        val loaded = withContext(Dispatchers.IO) {
            snapshot.associate { it.id to makeSummary(app.repo.readBody(it.id)) }
        }
        summaries.clear()
        summaries.putAll(loaded)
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
                    selected = app.currentId == article.id,
                    onClick = {
                        app.selectArticle(article.id)
                        onClose()
                    },
                )
            }
            item {
                Spacer(Modifier.height(16.dp))
            }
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
                Text(
                    text = "废纸篓 (${deleted.size})",
                    fontSize = 14.sp,
                    color = colors.secondary,
                )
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
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrash = false }) {
                    Text("关闭")
                }
            },
        )
    }
}

@Composable
private fun DrawerItem(
    article: ArticleMeta,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.chip else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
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
            text = "更新于 ${formatShortDate(article.updatedAt)}",
            fontSize = 11.5.sp,
            color = colors.secondary.copy(alpha = 0.85f),
        )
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
        line = line.replace(Regex("^#{1,6}\\s*"), "")
        line = line.replace(Regex("^>\\s?"), "")
        line = line.replace(Regex("^[-*+]\\s+"), "")
        line = line.replace(Regex("^\\d+\\.\\s+"), "")
        line = line.replace(Regex("!\\[[^\\]]*\\]\\([^)]*\\)"), "")
        line = line.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)")) { it.groupValues[1] }
        line = line.replace("**", "").replace("__", "").replace("~~", "").replace("`", "")
        if (line.isNotBlank()) {
            sb.append(line).append(' ')
        }
        if (sb.length > 100) break
    }
    return sb.toString().trim().take(80)
}
