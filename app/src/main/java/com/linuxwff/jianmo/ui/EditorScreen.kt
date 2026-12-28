package com.linuxwff.jianmo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StrikethroughS
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.AppScreen
import com.linuxwff.jianmo.AppState
import com.linuxwff.jianmo.EditorPosition
import com.linuxwff.jianmo.data.HistoryEntry
import com.linuxwff.jianmo.data.RecoverEntry
import com.linuxwff.jianmo.editor.BlockKind
import com.linuxwff.jianmo.editor.ImageTools
import com.linuxwff.jianmo.editor.QuickBarConfig
import com.linuxwff.jianmo.editor.InlineStyle
import com.linuxwff.jianmo.editor.MarkdownEditorState
import com.linuxwff.jianmo.editor.MarkdownTools
import com.linuxwff.jianmo.editor.SensitiveWords
import com.linuxwff.jianmo.editor.MdBlock
import com.linuxwff.jianmo.editor.WritingStats
import com.linuxwff.jianmo.export.ArticleExporter
import com.linuxwff.jianmo.editor.parseMarkdown
import com.linuxwff.jianmo.editor.blocksPlainText
import com.linuxwff.jianmo.editor.serializeMarkdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun EditorScreen(
    app: AppState,
    articleId: String,
    onOpenDrawer: () -> Unit,
) {
    val colors = LocalAppColors.current
    val sensitiveWords = remember(app.prefs.sensitiveWords) {
        SensitiveWords.parse(app.prefs.sensitiveWords)
    }
    EditorWindowChrome(app.prefs.hideStatusBar)
    val initialMeta = remember(articleId) { app.articles.firstOrNull { it.id == articleId } }
    val initialBody = remember(articleId) { app.repo.readBody(articleId) }
    val slotSecond = app.secondEditorMode
    val savedPos = remember(articleId, slotSecond) { app.editorPosition(slotSecond, articleId) }
    var format by remember(articleId) { mutableStateOf(if (initialMeta?.format == "markdown") "markdown" else "text") }
    var textBody by remember(articleId) { mutableStateOf(initialBody) }
    var mdKey by remember(articleId) { mutableIntStateOf(0) }
    val editorState = remember(articleId, mdKey, slotSecond) {
        val st = MarkdownEditorState(parseMarkdown(textBody))
        val idx = savedPos.mdActiveIndex.takeIf { it in st.blocks.indices } ?: 0
        st.activeId = st.blocks.getOrNull(idx)?.id ?: st.blocks.firstOrNull()?.id
        val b = st.activeId?.let { id -> st.blocks.firstOrNull { it.id == id } }
        if (b != null) {
            val selStart = minOf(savedPos.mdSelStart, savedPos.mdSelEnd).coerceIn(0, b.text.length)
            val selEnd = maxOf(savedPos.mdSelStart, savedPos.mdSelEnd).coerceIn(0, b.text.length)
            st.selection = TextRange(selStart, selEnd)
        }
        st
    }
    val scope = rememberCoroutineScope()

    var title by remember(articleId) { mutableStateOf(initialMeta?.title ?: "") }
    var editing by remember(articleId, slotSecond) { mutableStateOf(savedPos.editing) }
    var locked by remember(articleId) { mutableStateOf(initialMeta?.locked == true) }
    var sourceSelection by remember(articleId, slotSecond) {
        mutableStateOf(TextRange(savedPos.textCursor.coerceIn(0, initialBody.length)))
    }
    val textScroll = rememberScrollState(savedPos.textScroll)
    val mdListState = rememberLazyListState(savedPos.mdIndex, savedPos.mdOffset)
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    DisposableEffect(articleId, slotSecond) {
        onDispose {
            val mdIdx = editorState.blocks.indexOfFirst { it.id == editorState.activeId }
            app.saveEditorPosition(
                slotSecond,
                EditorPosition(
                    articleId = articleId,
                    textScroll = textScroll.value,
                    textCursor = sourceSelection.min,
                    mdIndex = mdListState.firstVisibleItemIndex,
                    mdOffset = mdListState.firstVisibleItemScrollOffset,
                    mdActiveIndex = mdIdx,
                    mdSelStart = editorState.selection.min,
                    mdSelEnd = editorState.selection.max,
                    editing = editing,
                ),
            )
        }
    }
    var pendingEditFocus by remember(articleId) { mutableStateOf(false) }
    var editSession by remember(articleId) { mutableStateOf(0) }
    var pendingMdFocusBlock by remember(articleId) { mutableStateOf<String?>(null) }
    var showMore by remember { mutableStateOf(false) }
    var showImages by remember { mutableStateOf(false) }
    var imageFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var pendingDeleteImage by remember { mutableStateOf<String?>(null) }
    val titleFocusRequester = remember(articleId) { FocusRequester() }
    val bodyFocusRequester = remember(articleId) { FocusRequester() }
    var showSecondPicker by remember { mutableStateOf(false) }
    var showSecondHint by remember { mutableStateOf(false) }
    LaunchedEffect(app.secondEditorMode) {
        if (app.secondEditorMode && app.secondHintPending) {
            app.secondHintPending = false
            if (app.prefs.showSecondEditorHint) showSecondHint = true
        }
    }
    var showCursorPad by remember { mutableStateOf(false) }
    var cursorMoveMode by remember(articleId) { mutableStateOf(false) }
    var showDualNeedsGlass by remember { mutableStateOf(false) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var topBarHidden by remember(articleId) { mutableStateOf(false) }
    LaunchedEffect(app.prefs.hideTopBarOnScroll) {
        if (!app.prefs.hideTopBarOnScroll) topBarHidden = false
    }
    LaunchedEffect(showMore) {
        if (showMore) topBarHidden = false
    }
    var showWriteCache by remember { mutableStateOf(false) }
    var cacheInfo by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var showUltimateRecover by remember { mutableStateOf(false) }
    var recoverEntries by remember { mutableStateOf<List<RecoverEntry>>(emptyList()) }
    var showTimeMachine by remember { mutableStateOf(false) }
    var timeEntries by remember { mutableStateOf<List<RecoverEntry>>(emptyList()) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var historyEntries by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var showDailyStats by remember { mutableStateOf(false) }
    var showYearStats by remember { mutableStateOf(false) }
    var statsData by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var linkUrl by remember { mutableStateOf("") }
    var linkText by remember { mutableStateOf("") }
    var textUndo by remember(articleId) { mutableStateOf(listOf<String>()) }
    var textRedo by remember(articleId) { mutableStateOf(listOf<String>()) }
    var lastTextEditAt by remember(articleId) { mutableStateOf(0L) }

    val baselineRef = remember(articleId) { arrayOf<String?>(initialBody) }
    val latestFormat = rememberUpdatedState(format)
    val latestText = rememberUpdatedState(textBody)
    val latestEditor = rememberUpdatedState(editorState)

    fun currentSource(): String =
        if (latestFormat.value == "text") latestText.value else latestEditor.value.toMarkdown()

    fun currentPlainTextNow(): String =
        if (format == "text") textBody else editorState.plainText()

    suspend fun snapshotSource(): String {
        val isText = latestFormat.value == "text"
        val text = if (isText) latestText.value else null
        val blocks = if (isText) null else latestEditor.value.blocks.toList()
        return withContext(Dispatchers.Default) {
            if (text != null) text else serializeMarkdown(blocks!!)
        }
    }

    fun undoText() {
        if (textUndo.isEmpty()) return
        val prev = textUndo.last()
        textUndo = textUndo.dropLast(1)
        textRedo = textRedo + textBody
        textBody = prev
        sourceSelection = TextRange(prev.length)
        lastTextEditAt = 0L
    }

    fun redoText() {
        if (textRedo.isEmpty()) return
        val next = textRedo.last()
        textRedo = textRedo.dropLast(1)
        textUndo = textUndo + textBody
        textBody = next
        sourceSelection = TextRange(next.length)
        lastTextEditAt = 0L
    }

    fun applySource(newSource: String) {
        if (locked) {
            app.toast("文章已锁定，请先解锁")
            return
        }
        if (newSource == currentSource()) return
        if (format == "text") {
            val now = System.currentTimeMillis()
            if (now - lastTextEditAt > 800 || textUndo.isEmpty()) {
                textUndo = (textUndo + textBody).takeLast(80)
            }
            textRedo = emptyList()
            lastTextEditAt = 0L
            textBody = newSource
            sourceSelection = TextRange(newSource.length)
        } else {
            textBody = newSource
            sourceSelection = TextRange(newSource.length)
            mdKey++
        }
    }

    fun insertSnippet(snippet: String) {
        if (locked) {
            app.toast("文章已锁定，请先解锁")
            return
        }
        if (format == "text") {
            val (newText, newCursor) = MarkdownTools.insertAtCursor(textBody, sourceSelection.min, sourceSelection.max, snippet)
            if (newText != textBody) {
                val now = System.currentTimeMillis()
                if (now - lastTextEditAt > 800 || textUndo.isEmpty()) {
                    textUndo = (textUndo + textBody).takeLast(80)
                }
                textRedo = emptyList()
                lastTextEditAt = 0L
                textBody = newText
                sourceSelection = TextRange(newCursor)
            }
        } else {
            if (!editorState.insertTextAtCursor(snippet)) {
                app.toast("请先将光标放到文字段落")
            }
        }
    }

    fun switchFormat() {
        textUndo = emptyList()
        textRedo = emptyList()
        lastTextEditAt = 0L
        if (format == "text") {
            format = "markdown"
            mdKey++
            app.setFormat(articleId, "markdown")
        } else {
            textBody = editorState.toMarkdown()
            sourceSelection = TextRange(textBody.length)
            format = "text"
            app.setFormat(articleId, "text")
        }
    }

    fun openDual(secondId: String) {
        val src = currentSource()
        if (src != baselineRef[0]) {
            baselineRef[0] = src
            try {
                app.repo.writeBody(articleId, src)
            } catch (_: Throwable) {}
        }
        app.secondArticleId = secondId
        app.dualPane = true
    }

    LaunchedEffect(articleId, editorState) {
        snapshotFlow {
            if (latestFormat.value == "text") latestText.value else latestEditor.value.version
        }.collectLatest {
            delay(220)
            val src = snapshotSource()
            withContext(Dispatchers.IO) { app.repo.writeCache(articleId, src) }
        }
    }

    LaunchedEffect(articleId, editorState) {
        snapshotFlow {
            if (latestFormat.value == "text") latestText.value else latestEditor.value.version
        }.collectLatest {
            delay(700)
            val src = snapshotSource()
            if (src != baselineRef[0]) {
                baselineRef[0] = src
                app.saveBody(articleId, src)
            }
        }
    }
    DisposableEffect(articleId) {
        app.currentMarkdownProvider = { currentSource() }
        onDispose {
            val src = currentSource()
            if (src != baselineRef[0]) {
                baselineRef[0] = src
                app.saveBody(articleId, src)
            }
            if (app.currentId == articleId) app.currentMarkdownProvider = null
        }
    }

    LaunchedEffect(articleId) {
        if (initialBody.isNotBlank()) {
            withContext(Dispatchers.IO) { app.repo.appendHistory(articleId, initialBody) }
        }
    }

    LaunchedEffect(articleId) {
        if ((initialMeta?.title.isNullOrBlank()) && initialBody.isBlank()) {
            delay(350)
            if (app.prefs.newArticleCursor == "body") {
                if (format == "text") {
                    try { bodyFocusRequester.requestFocus() } catch (_: Throwable) {}
                } else {
                    editorState.requestFocusId = editorState.blocks.firstOrNull()?.id
                }
            } else {
                try { titleFocusRequester.requestFocus() } catch (_: Throwable) {}
            }
        }
    }

    fun doImportImage(uri: Uri, compress: Boolean) {
        scope.launch {
            val path = withContext(Dispatchers.IO) { app.repo.importImage(app.appContext, uri, compress) }
            if (path != null) {
                editorState.insertAfterActive(MdBlock(kind = BlockKind.IMAGE, imagePath = path, alt = ""))
            } else {
                app.toast("导入图片失败")
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val size = withContext(Dispatchers.IO) { app.repo.imageSize(app.appContext, uri) }
                if (size > ImageTools.COMPRESS_THRESHOLD) {
                    pendingImageUri = uri
                } else {
                    doImportImage(uri, false)
                }
            }
        }
    }

    LaunchedEffect(editing) {
        if (editing && pendingEditFocus) {
            repeat(5) {
                withFrameNanos { }
                try { bodyFocusRequester.requestFocus() } catch (_: Throwable) {}
            }
            pendingEditFocus = false
        }
        val mdBlock = pendingMdFocusBlock
        if (editing && mdBlock != null) {
            repeat(2) { withFrameNanos { } }
            pendingMdFocusBlock = null
            editorState.requestFocusId = mdBlock
        }
    }
    val canEdit = editing && !locked
    var wordCount by remember(articleId) { mutableIntStateOf(0) }
    val wordCountMode = app.prefs.wordCountMode
    LaunchedEffect(articleId, format, textBody, editorState.version, wordCountMode) {
        val plain = if (format == "text") textBody else null
        val blocks = if (plain == null) editorState.blocks.toList() else null
        delay(120)
        val count = withContext(Dispatchers.Default) {
            MarkdownTools.countWords(plain ?: blocksPlainText(blocks!!), wordCountMode)
        }
        wordCount = count
    }
    val imeVisible = app.imeVisible
    LaunchedEffect(imeVisible) {
        if (imeVisible) topBarHidden = false
    }
    val titleField: @Composable () -> Unit = {
        BasicTextField(
            value = title,
            onValueChange = {
                if (!locked && editing) {
                    title = it
                    app.updateTitle(articleId, it)
                }
            },
            readOnly = locked || !editing,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = app.prefs.titleFontSize.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(titleFocusRequester)
                .padding(horizontal = if (format == "markdown") 6.dp else 24.dp)
                .padding(top = 10.dp, bottom = 14.dp),
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (title.isEmpty()) {
                        Text(
                            "标题",
                            fontSize = app.prefs.titleFontSize.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.secondary.copy(alpha = 0.55f),
                        )
                    }
                    inner()
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(paperBackground(colors, app.prefs.paperStyle))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(app.secondEditorMode) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (kotlin.math.abs(total) > 140f) {
                            app.toggleSecondEditor()
                        }
                    },
                    onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                )
            },
    ) {
        if (!(app.prefs.hideTopBarOnScroll && topBarHidden && !showMore)) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Box(modifier = Modifier.align(if (app.secondEditorMode) Alignment.CenterEnd else Alignment.CenterStart)) {
                RoundButton(onClick = onOpenDrawer, icon = Icons.Outlined.Menu, contentDescription = "篇章", size = 36.dp)
            }
            Box(modifier = Modifier.align(if (app.secondEditorMode) Alignment.CenterStart else Alignment.CenterEnd)) {
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.card)
                        .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(50)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable {
                                if (locked) app.toast("文章已锁定，请先解锁") else switchFormat()
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (format == "text") "Markdown" else "源码"
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "M↓",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (format == "markdown") colors.accent else colors.ink,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable {
                                topBarHidden = false
                                showMore = true
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = "更多"
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = null,
                            tint = colors.ink,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }, containerColor = colors.card) {
                    DropdownMenuItem(
                        text = { Text("导出 PDF") },
                        onClick = {
                            showMore = false
                            val t = title
                            val body = currentPlainTextNow()
                            scope.launch {
                                val name = withContext(Dispatchers.IO) {
                                    ArticleExporter.exportPdf(app.appContext, t, body)
                                }
                                app.toast(if (name != null) "已导出：$name" else "导出失败")
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("查找 & 替换") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        onClick = { showMore = false; findQuery = ""; replaceQuery = ""; showFindReplace = true },
                    )
                    DropdownMenuItem(
                        text = { Text("一键排版") },
                        leadingIcon = { Icon(Icons.Outlined.FormatAlignLeft, null) },
                        onClick = {
                            showMore = false
                            val formatted = MarkdownTools.formatLayout(currentSource())
                            if (formatted != currentSource()) {
                                applySource(formatted)
                                app.toast("已排版")
                            } else {
                                app.toast("正文已是整齐排版")
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (app.secondEditorMode) "第一编辑器" else "第二编辑器") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = {
                            showMore = false
                            app.toggleSecondEditor()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("历史记录") },
                        leadingIcon = { Icon(Icons.Outlined.History, null) },
                        onClick = {
                            showMore = false
                            val src = currentSource()
                            scope.launch {
                                historyEntries = withContext(Dispatchers.IO) {
                                    app.repo.appendHistory(articleId, src)
                                    app.repo.listHistory(articleId)
                                }
                                showHistory = true
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("每日统计") },
                        onClick = {
                            showMore = false
                            scope.launch {
                                statsData = withContext(Dispatchers.IO) { app.repo.loadStats() }
                                showDailyStats = true
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (locked) "解锁当前文章" else "锁定当前文章") },
                        leadingIcon = { Icon(if (locked) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null) },
                        onClick = {
                            showMore = false
                            val next = !locked
                            locked = next
                            app.setLocked(articleId, next)
                            app.toast(if (next) "已锁定，当前为只读模式" else "已解锁")
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除文章") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                        onClick = { showMore = false; showDeleteDialog = true },
                    )
                    DropdownMenuItem(
                        text = { Text("终极找回文章") },
                        leadingIcon = { Icon(Icons.Outlined.History, null) },
                        onClick = {
                            showMore = false
                            scope.launch {
                                recoverEntries = withContext(Dispatchers.IO) { app.repo.listAllSnapshots() }
                                showUltimateRecover = true
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("时光机") },
                        leadingIcon = { Icon(Icons.Outlined.History, null) },
                        onClick = { showMore = false; app.screen = AppScreen.TimeMachine },
                    )
                    DropdownMenuItem(
                        text = { Text(if (editing) "预览" else "继续编辑") },
                        leadingIcon = { Icon(if (editing) Icons.Outlined.Visibility else Icons.Outlined.Edit, null) },
                        onClick = {
                            showMore = false
                            if (!locked) editing = !editing else app.toast("文章已锁定，请先解锁")
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("设置") },
                        leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                        onClick = { showMore = false; app.screen = AppScreen.Settings },
                    )
                }
            }
        }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.End) {
            if (locked) {
                LabelPill(text = "已锁定")
                Spacer(Modifier.width(8.dp))
            }
            LabelPill(text = wordCount.toString())
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (format == "text") {
                LaunchedEffect(textScroll.value, app.prefs.hideTopBarOnScroll, imeVisible, showMore) {
                    if (!app.prefs.hideTopBarOnScroll || imeVisible || showMore) {
                        topBarHidden = false
                    } else if (!topBarHidden && textScroll.value > 360) {
                        topBarHidden = true
                    } else if (topBarHidden && textScroll.value < 120) {
                        topBarHidden = false
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(textScroll),
                ) {
                    titleField()
                    PlainTextEditor(
                    text = textBody,
                    onTextChange = { newText ->
                        if (editing && newText != textBody) {
                            val now = System.currentTimeMillis()
                            if (now - lastTextEditAt > 800 || textUndo.isEmpty()) {
                                textUndo = (textUndo + textBody).takeLast(80)
                                textRedo = emptyList()
                            }
                            lastTextEditAt = now
                            textBody = newText
                        }
                    },
                    readOnly = !canEdit,
                    fontSize = app.prefs.fontSize,
                    colors = colors,
                    fontFamily = editorFontFamily(app.prefs.fontMode),
                    lineSpacing = app.prefs.lineSpacing,
                    horizontalMargin = app.prefs.horizontalMargin,
                    firstLineIndent = app.prefs.firstLineIndent,
                    autoPair = app.prefs.autoPair,
                    autoDeleteSymbols = app.prefs.autoDeleteSymbols,
                    sensitiveWords = sensitiveWords,
                    focusRequester = bodyFocusRequester,
                    autoBlankLineOnNewline = app.prefs.autoBlankLineOnNewline,
                    keepBlankLinesOnPaste = app.prefs.pasteKeepBlankLines,
                    typewriterMode = app.prefs.typewriterMode,
                    selection = sourceSelection,
                    editSession = editSession,
                    onLayout = { textLayout = it },
                    onRequestEdit = if (!editing && !locked) {
                        { offset ->
                            sourceSelection = TextRange(offset.coerceIn(0, textBody.length))
                            editSession++
                            editing = true
                            pendingEditFocus = true
                        }
                    } else null,
                    onSelectionChange = { sourceSelection = it },
                    )
                }
            } else {
                MarkdownEditor(
                    state = editorState,
                    readOnly = !canEdit,
                    fontSize = app.prefs.fontSize,
                    colors = colors,
                    fontFamily = editorFontFamily(app.prefs.fontMode),
                    resolveImage = { path -> app.repo.resolve(path) },
                    modifier = Modifier.fillMaxSize(),
                    lineSpacing = app.prefs.lineSpacing,
                    paragraphSpacing = app.prefs.paragraphSpacing,
                    horizontalMargin = app.prefs.horizontalMargin,
                    firstLineIndent = app.prefs.firstLineIndent,
                    autoPair = app.prefs.autoPair,
                    autoDeleteSymbols = app.prefs.autoDeleteSymbols,
                    sensitiveWords = sensitiveWords,
                    imageCornerRadius = app.prefs.imageCornerRadius,
                    header = { titleField() },
                    listState = mdListState,
                    onRequestEdit = if (!editing && !locked) {
                        { blockId, offset ->
                            val b = editorState.blocks.firstOrNull { it.id == blockId }
                            if (b != null) {
                                editorState.activeId = blockId
                                editorState.selection = TextRange(offset.coerceIn(0, b.text.length))
                                pendingMdFocusBlock = blockId
                                editing = true
                            }
                        }
                    } else null,
                    onScrollPosition = { pos ->
                        if (!app.prefs.hideTopBarOnScroll || imeVisible || showMore) {
                            topBarHidden = false
                        } else if (!topBarHidden && pos > 360) {
                            topBarHidden = true
                        } else if (topBarHidden && pos < 120) {
                            topBarHidden = false
                        }
                    },
                )
            }
            if (cursorMoveMode) {
                val density = LocalDensity.current
                val stepX = with(density) { (app.prefs.fontSize * 0.75f).dp.toPx() }.coerceAtLeast(1f)
                val stepY = with(density) { (app.prefs.fontSize * app.prefs.lineSpacing * 1.05f).dp.toPx() }.coerceAtLeast(1f)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .pointerInput(cursorMoveMode, format, textLayout) {
                            var accX = 0f
                            var accY = 0f
                            var vx = 0f
                            var vy = 0f
                            detectDragGestures(
                                onDragStart = { _ ->
                                    accX = 0f; accY = 0f
                                    val layout = textLayout
                                    if (format == "text" && layout != null) {
                                        val off = sourceSelection.min.coerceIn(0, textBody.length)
                                        val rect = layout.getCursorRect(off)
                                        vx = rect.left
                                        vy = rect.center.y
                                    }
                                },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val layout = textLayout
                                    if (format == "text" && layout != null) {
                                        vx = (vx + drag.x).coerceIn(0f, layout.size.width.toFloat())
                                        vy = (vy + drag.y).coerceIn(0f, layout.size.height.toFloat())
                                        val pos = layout.getOffsetForPosition(Offset(vx, vy))
                                        if (pos != sourceSelection.min) sourceSelection = TextRange(pos)
                                    } else if (format == "text") {
                                        accX += drag.x
                                        accY += drag.y
                                        var pos = sourceSelection.min
                                        while (accX >= stepX) { pos = (pos + 1).coerceAtMost(textBody.length); accX -= stepX }
                                        while (accX <= -stepX) { pos = (pos - 1).coerceAtLeast(0); accX += stepX }
                                        while (accY >= stepY) { pos = MarkdownTools.moveCursorVertical(textBody, pos, 1); accY -= stepY }
                                        while (accY <= -stepY) { pos = MarkdownTools.moveCursorVertical(textBody, pos, -1); accY += stepY }
                                        if (pos != sourceSelection.min) sourceSelection = TextRange(pos)
                                    } else {
                                        val b = editorState.activeBlock()
                                        if (b != null) {
                                            accX += drag.x
                                            accY += drag.y
                                            var pos = editorState.selection.min
                                            while (accX >= stepX) { pos = (pos + 1).coerceAtMost(b.text.length); accX -= stepX }
                                            while (accX <= -stepX) { pos = (pos - 1).coerceAtLeast(0); accX += stepX }
                                            while (accY >= stepY) { pos = MarkdownTools.moveCursorVertical(b.text, pos, 1); accY -= stepY }
                                            while (accY <= -stepY) { pos = MarkdownTools.moveCursorVertical(b.text, pos, -1); accY += stepY }
                                            if (pos != editorState.selection.min) editorState.selection = TextRange(pos)
                                        }
                                    }
                                },
                            )
                        },
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.accentSoft)
                        .clickable { cursorMoveMode = false }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text("移动光标中 · 滑动屏幕移动 · 点击结束", fontSize = 11.5.sp, color = colors.accent)
                }
            }
        }

        if (format == "markdown" && canEdit) {
            FormatToolbar(
                state = editorState,
                colors = colors,
                onPickImage = { imagePicker.launch("image/*") },
                onLinkClick = {
                    linkUrl = ""
                    linkText = ""
                    showLinkDialog = true
                },
            )
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.divider))
        }

        if (app.prefs.quickInputBar && canEdit && imeVisible) {
            val bars = remember(app.prefs.quickBarConfig) {
                QuickBarConfig.parse(app.prefs.quickBarConfig)
                    .withIndex().filter { it.value.isNotEmpty() }
                    .map { it.index to it.value }
            }
            val customSnippets = remember(app.prefs.quickSnippets) {
                MarkdownTools.parseQuickSnippets(app.prefs.quickSnippets)
            }
            QuickInputBar(
                bars = bars,
                customSnippets = customSnippets,
                moveCursorActive = cursorMoveMode,
                onAction = { token ->
                    fun pushTextUndo() {
                        val now = System.currentTimeMillis()
                        if (now - lastTextEditAt > 800 || textUndo.isEmpty()) {
                            textUndo = (textUndo + textBody).takeLast(80)
                        }
                        textRedo = emptyList()
                        lastTextEditAt = 0L
                    }
                    fun replaceText(newText: String, newCursor: Int) {
                        if (newText != textBody) {
                            pushTextUndo()
                            textBody = newText
                            sourceSelection = TextRange(newCursor.coerceIn(0, newText.length))
                        }
                    }
                    fun pair(open: String, close: String) {
                        if (format == "text") {
                            val (newText, newCursor) = MarkdownTools.wrapSelection(
                                textBody, sourceSelection.min, sourceSelection.max, open, close,
                            )
                            replaceText(newText, newCursor)
                        } else {
                            insertSnippet(open + close)
                        }
                    }
                    when (token) {
                        "undo" -> if (format == "text") undoText() else editorState.undo()
                        "redo" -> if (format == "text") redoText() else editorState.redo()
                        "copy" -> app.copyBodyText(currentPlainTextNow())
                        "format" -> {
                            val formatted = MarkdownTools.formatLayout(currentSource())
                            if (formatted != currentSource()) {
                                applySource(formatted)
                                app.toast("已排版")
                            } else {
                                app.toast("正文已是整齐排版")
                            }
                        }
                        "time" -> insertSnippet(MarkdownTools.timeText())
                        "date" -> insertSnippet(MarkdownTools.dateText())
                        "weekday" -> insertSnippet(MarkdownTools.weekdayText())
                        "datetime" -> insertSnippet(MarkdownTools.dateTimeText())
                        "quote_cn" -> pair("“", "”")
                        "quote_jp" -> pair("「", "」")
                        "paren" -> pair("（", "）")
                        "book" -> pair("《", "》")
                        "bracket" -> pair("【", "】")
                        "indent" -> {
                            if (format == "text") {
                                val (nt, nc) = MarkdownTools.toggleParagraphIndent(textBody, sourceSelection.min)
                                replaceText(nt, nc)
                            } else {
                                insertSnippet("\u3000\u3000")
                            }
                        }
                        "cursor_left", "cursor_right" -> {
                            val delta = if (token == "cursor_left") -1 else 1
                            if (format == "text") {
                                val sel = sourceSelection
                                val pos = if (sel.min == sel.max) {
                                    (sel.min + delta).coerceIn(0, textBody.length)
                                } else if (delta < 0) sel.min else sel.max
                                sourceSelection = TextRange(pos)
                            } else {
                                val b = editorState.activeBlock()
                                if (b != null) {
                                    val sel = editorState.selection
                                    val pos = (sel.max + delta).coerceIn(0, b.text.length)
                                    editorState.selection = TextRange(pos)
                                }
                            }
                            try { bodyFocusRequester.requestFocus() } catch (_: Throwable) {}
                        }
                        "focus_top", "focus_bottom" -> {
                            if (format == "text") {
                                val pos = if (token == "focus_top") 0 else textBody.length
                                sourceSelection = TextRange(pos)
                                scope.launch { textScroll.scrollTo(if (token == "focus_top") 0 else textScroll.maxValue) }
                            } else {
                                val b = if (token == "focus_top") editorState.blocks.firstOrNull() else editorState.blocks.lastOrNull()
                                if (b != null) {
                                    editorState.activeId = b.id
                                    editorState.selection = TextRange(if (token == "focus_top") 0 else b.text.length)
                                }
                            }
                            try { bodyFocusRequester.requestFocus() } catch (_: Throwable) {}
                        }
                        "up_paragraph" -> {
                            if (format == "text") {
                                val moved = MarkdownTools.moveParagraphUp(textBody, sourceSelection.min)
                                if (moved != null) replaceText(moved.first, moved.second)
                            } else {
                                val idx = editorState.blocks.indexOfFirst { it.id == editorState.activeId }
                                if (idx > 0) {
                                    val prev = editorState.blocks[idx - 1]
                                    editorState.blocks[idx - 1] = editorState.blocks[idx]
                                    editorState.blocks[idx] = prev
                                    editorState.activeId = editorState.blocks[idx - 1].id
                                }
                            }
                        }
                        "move_cursor" -> {
                            cursorMoveMode = !cursorMoveMode
                            if (cursorMoveMode) {
                                try { bodyFocusRequester.requestFocus() } catch (_: Throwable) {}
                            }
                        }
                        "search" -> onOpenDrawer()
                        else -> {
                            val text = QuickBarConfig.customText(token) ?: token.removePrefix("snippet:").toIntOrNull()
                                ?.let { customSnippets.getOrNull(it) }
                            if (text != null) insertSnippet(text)
                        }
                    }
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.card)
                    .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .clickable { app.screen = AppScreen.Settings }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text("简墨", fontSize = 14.sp, color = colors.ink)
            }
            Spacer(Modifier.weight(1f))
            RoundButton(
                onClick = { if (editing && !locked) { if (format == "text") undoText() else editorState.undo() } },
                icon = Icons.Outlined.Undo,
                contentDescription = "撤销",
                enabled = editing && !locked && (if (format == "text") textUndo.isNotEmpty() else editorState.canUndo()),
                size = 36.dp,
            )
            Spacer(Modifier.width(6.dp))
            RoundButton(
                onClick = { if (editing && !locked) { if (format == "text") redoText() else editorState.redo() } },
                icon = Icons.Outlined.Redo,
                contentDescription = "重做",
                enabled = editing && !locked && (if (format == "text") textRedo.isNotEmpty() else editorState.canRedo()),
                size = 36.dp,
            )
        }
    }

    if (showCursorPad) {
        fun moveCursor(deltaX: Int, deltaY: Int) {
            if (format == "text") {
                val pos = if (deltaY != 0) {
                    MarkdownTools.moveCursorVertical(textBody, sourceSelection.min, deltaY)
                } else {
                    (sourceSelection.min + deltaX).coerceIn(0, textBody.length)
                }
                sourceSelection = TextRange(pos)
            } else {
                val b = editorState.activeBlock()
                if (b != null) {
                    val pos = (editorState.selection.min + deltaX).coerceIn(0, b.text.length)
                    editorState.selection = TextRange(pos)
                }
            }
            try { bodyFocusRequester.requestFocus() } catch (_: Throwable) {}
        }
        AlertDialog(
            onDismissRequest = { showCursorPad = false },
            containerColor = colors.card,
            title = { Text("移动光标") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = { moveCursor(0, -1) }) { Text("↑ 上移一行") }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = { moveCursor(-1, 0) }) { Text("← 左移") }
                        TextButton(onClick = { moveCursor(1, 0) }) { Text("右移 →") }
                    }
                    TextButton(onClick = { moveCursor(0, 1) }) { Text("↓ 下移一行") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCursorPad = false }) { Text("完成") }
            },
        )
    }

    if (showDualNeedsGlass) {
        AlertDialog(
            onDismissRequest = { showDualNeedsGlass = false },
            containerColor = colors.card,
            title = { Text("双栏模式需要液态玻璃") },
            text = { Text("双栏模式需要开启液态玻璃后使用；当前简墨按你的要求未启用液态玻璃。") },
            confirmButton = {
                TextButton(onClick = { showDualNeedsGlass = false }) { Text("我知道了") }
            },
        )
    }

    if (pendingImageUri != null) {
        val uri = pendingImageUri!!
        AlertDialog(
            onDismissRequest = { pendingImageUri = null },
            containerColor = colors.card,
            title = { Text("图片超过 2 MB") },
            text = { Text("插入的图片超过 2 MB，是否先压缩再插入？") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImageUri = null
                    doImportImage(uri, true)
                }) { Text("压缩") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingImageUri = null
                    doImportImage(uri, false)
                }) { Text("不压缩") }
            },
        )
    }

    if (showSecondHint) {
        var dontShowAgain by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showSecondHint = false },
            containerColor = colors.card,
            title = { Text("第二编辑器") },
            text = {
                Column {
                    Text("您正处在第二编辑器中，它的顶部图标和第一编辑器是位置相反的。如果您希望回到第一编辑器，可以在菜单中切换，或返回第一编辑器。")
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { dontShowAgain = !dontShowAgain },
                    ) {
                        Checkbox(
                            checked = dontShowAgain,
                            onCheckedChange = { dontShowAgain = it },
                            colors = CheckboxDefaults.colors(checkedColor = colors.accent),
                        )
                        Text("不再显示", fontSize = 13.sp, color = colors.ink)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (dontShowAgain) app.prefs.showSecondEditorHint = false
                    showSecondHint = false
                }) { Text("我知道了") }
            },
        )
    }

    if (showSecondPicker) {
        val candidates = app.visibleArticles.filter { it.id != articleId }
        AlertDialog(
            onDismissRequest = { showSecondPicker = false },
            containerColor = colors.card,
            title = { Text("选择第二编辑器文章") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                ) {
                    if (candidates.isEmpty()) {
                        Text("没有其他文章，可先在篇章列表中新建文章", fontSize = 14.sp, color = colors.secondary)
                    }
                    candidates.forEach { meta ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = meta.title.ifBlank { "<未命名>" },
                                fontSize = 14.sp,
                                color = colors.ink,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                showSecondPicker = false
                                openDual(meta.id)
                            }) { Text("打开") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecondPicker = false }) { Text("取消") }
            },
        )
    }

    if (showWriteCache) {
        val info = cacheInfo
        AlertDialog(
            onDismissRequest = { showWriteCache = false },
            containerColor = colors.card,
            title = { Text("写作缓存") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (info == null) {
                        Text("暂无写作缓存", fontSize = 14.sp, color = colors.secondary)
                    } else {
                        Text("缓存时间：${MarkdownTools.formatTimestamp(info.first)}", fontSize = 12.sp, color = colors.secondary)
                        Text(info.second.take(400), fontSize = 13.sp, color = colors.ink, maxLines = 8)
                    }
                }
            },
            confirmButton = {
                Row {
                    if (info != null) {
                        TextButton(onClick = {
                            applySource(info.second)
                            showWriteCache = false
                            app.toast("已恢复写作缓存")
                        }) { Text("恢复缓存") }
                        TextButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { app.repo.deleteCache(articleId) }
                                showWriteCache = false
                                app.toast("已删除写作缓存")
                            }
                        }) { Text("删除缓存", color = Color(0xFFFF3B30)) }
                    }
                    TextButton(onClick = { showWriteCache = false }) { Text("关闭") }
                }
            },
        )
    }

    if (showUltimateRecover) {
        AlertDialog(
            onDismissRequest = { showUltimateRecover = false },
            containerColor = colors.card,
            title = { Text("终极找回文章") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                ) {
                    if (recoverEntries.isEmpty()) {
                        Text("没有可找回的历史快照或孤立正文", fontSize = 14.sp, color = colors.secondary)
                    }
                    recoverEntries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, fontSize = 13.5.sp, color = colors.ink, maxLines = 1)
                                Text("${MarkdownTools.formatTimestamp(entry.timestamp)} · ${entry.kind}", fontSize = 11.sp, color = colors.secondary)
                                Text(entry.text.replace("\n", " ").take(60), fontSize = 11.sp, color = colors.secondary, maxLines = 1)
                            }
                            TextButton(onClick = {
                                showUltimateRecover = false
                                app.importTextDocument("${entry.title}（找回）".take(24), entry.text)
                            }) { Text("恢复") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUltimateRecover = false }) { Text("关闭") }
            },
        )
    }

    if (showTimeMachine) {
        AlertDialog(
            onDismissRequest = { showTimeMachine = false },
            containerColor = colors.card,
            title = { Text("时光机") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                ) {
                    if (timeEntries.isEmpty()) {
                        Text("暂无历史时光记录", fontSize = 14.sp, color = colors.secondary)
                    }
                    timeEntries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, fontSize = 13.5.sp, color = colors.ink, maxLines = 1)
                                Text("${MarkdownTools.formatTimestamp(entry.timestamp)} · ${entry.kind}", fontSize = 11.sp, color = colors.secondary)
                                Text(entry.text.replace("\n", " ").take(60), fontSize = 11.sp, color = colors.secondary, maxLines = 1)
                            }
                            if (entry.sourceId == articleId) {
                                TextButton(onClick = {
                                    showTimeMachine = false
                                    applySource(entry.text)
                                    app.toast("已回到该时间点")
                                }) { Text("还原") }
                            } else {
                                TextButton(onClick = {
                                    showTimeMachine = false
                                    app.importTextDocument("${entry.title}（时光机）".take(26), entry.text)
                                }) { Text("打开副本") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimeMachine = false }) { Text("关闭") }
            },
        )
    }

    if (showImages) {
        AlertDialog(
            onDismissRequest = { showImages = false },
            containerColor = colors.card,
            title = { Text("图片资源") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (imageFiles.isEmpty()) {
                        Text("暂无图片资源", fontSize = 14.sp, color = colors.secondary)
                    }
                    imageFiles.forEach { file ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, fontSize = 13.sp, color = colors.ink, maxLines = 1)
                                Text("${(file.length() / 1024).coerceAtLeast(1)} KB", fontSize = 11.5.sp, color = colors.secondary)
                            }
                            TextButton(onClick = {
                                val rel = "images/${file.name}"
                                val alt = file.nameWithoutExtension
                                if (format == "markdown") {
                                    editorState.insertAfterActive(MdBlock(kind = BlockKind.IMAGE, imagePath = rel, alt = alt))
                                } else {
                                    insertSnippet("![$alt]($rel)")
                                }
                                showImages = false
                            }) { Text("插入") }
                            TextButton(onClick = { pendingDeleteImage = file.name }) {
                                Text("删除", color = Color(0xFFFF3B30))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImages = false }) { Text("关闭") }
            },
        )
    }

    val pendingDelImg = pendingDeleteImage
    if (pendingDelImg != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteImage = null },
            containerColor = colors.card,
            title = { Text("删除图片") },
            text = { Text("确定删除图片资源《$pendingDelImg》吗？文章中的图片引用将失效。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteImage = null
                    scope.launch {
                        withContext(Dispatchers.IO) { app.repo.deleteImage("images/$pendingDelImg") }
                        imageFiles = withContext(Dispatchers.IO) { app.repo.listImages() }
                        app.toast("已删除图片")
                    }
                }) { Text("删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteImage = null }) { Text("取消") }
            },
        )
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
                TextButton(onClick = {
                    val url = linkUrl.trim()
                    val text = linkText.trim()
                    if (url.isNotEmpty()) {
                        editorState.insertTextWithLink(text.ifEmpty { url }, url)
                    }
                    showLinkDialog = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("取消") }
            },
        )
    }

    if (showFindReplace) {
        val source = currentSource()
        val occurrenceCount = if (findQuery.isEmpty()) 0 else MarkdownTools.countOccurrences(source, findQuery)
        AlertDialog(
            onDismissRequest = { showFindReplace = false },
            containerColor = colors.card,
            title = { Text("查找 & 替换") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlatField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        placeholder = "查找内容",
                    )
                    FlatField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        placeholder = "替换为（留空则删除匹配内容）",
                    )
                    Text(
                        text = if (findQuery.isEmpty()) "请输入查找内容" else "找到 $occurrenceCount 处",
                        fontSize = 12.sp,
                        color = colors.secondary,
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        enabled = findQuery.isNotEmpty() && occurrenceCount > 0,
                        onClick = {
                            val (updated, count) = MarkdownTools.replaceAll(currentSource(), findQuery, replaceQuery)
                            if (count > 0) {
                                applySource(updated)
                                app.toast("已替换 $count 处")
                            }
                            showFindReplace = false
                        },
                    ) { Text("全部替换") }
                    TextButton(onClick = { showFindReplace = false }) { Text("关闭") }
                }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.card,
            title = { Text("清空当前正文") },
            text = { Text("确定清空当前正文吗？清空后内容会保存，可通过「历史记录」找回之前的版本。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    applySource("")
                    app.toast("已清空正文")
                }) { Text("清空", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            containerColor = colors.card,
            title = { Text("历史记录（${historyEntries.size}）") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (historyEntries.isEmpty()) {
                        Text("暂无历史记录", fontSize = 14.sp, color = colors.secondary)
                    }
                    historyEntries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = MarkdownTools.formatTimestamp(entry.timestamp),
                                    fontSize = 11.5.sp,
                                    color = colors.secondary,
                                )
                                Text(
                                    text = entry.text.lineSequence().firstOrNull { it.isNotBlank() } ?: "（空）",
                                    fontSize = 13.sp,
                                    color = colors.ink,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(onClick = {
                                applySource(entry.text)
                                showHistory = false
                                app.toast("已恢复历史版本")
                            }) { Text("恢复") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) { Text("关闭") }
            },
        )
    }

    if (showDailyStats) {
        val now = System.currentTimeMillis()
        AlertDialog(
            onDismissRequest = { showDailyStats = false },
            containerColor = colors.card,
            title = { Text("每日统计") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val todayCount = WritingStats.todayWords(statsData, now)
                    val goal = app.prefs.dailyGoal
                    val streak = WritingStats.currentStreak(statsData, now)
                    Text("今日字数：$todayCount", fontSize = 13.sp, color = colors.ink)
                    Text("累计字数：${WritingStats.totalWords(statsData)}", fontSize = 13.sp, color = colors.ink)
                    Text("写作天数：${WritingStats.activeDays(statsData)} 天", fontSize = 13.sp, color = colors.ink)
                    Text("连续写作：$streak 天", fontSize = 13.sp, color = colors.ink)
                    if (goal > 0) {
                        val progress = (todayCount.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
                        Text("今日目标：$todayCount / $goal 字", fontSize = 13.sp, color = colors.ink)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(colors.border),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.accent),
                            )
                        }
                    } else {
                        Text("今日目标：未设置", fontSize = 13.sp, color = colors.secondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("近 7 天", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.secondary)
                    WritingStats.recentDays(statsData, now, 7).reversed().forEach { (date, words) ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(date, fontSize = 12.sp, color = colors.secondary, modifier = Modifier.weight(1f))
                            Text("$words 字", fontSize = 12.sp, color = colors.ink)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDailyStats = false }) { Text("关闭") }
            },
        )
    }

    if (showYearStats) {
        val now = System.currentTimeMillis()
        val year = WritingStats.yearOf(now)
        val yWords = WritingStats.yearWords(statsData, now)
        val yDays = WritingStats.yearActiveDays(statsData, now)
        AlertDialog(
            onDismissRequest = { showYearStats = false },
            containerColor = colors.card,
            title = { Text("$year 年度回顾") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("年度累计字数：$yWords 字", fontSize = 14.sp, color = colors.ink)
                    Text("年度写作天数：$yDays 天", fontSize = 14.sp, color = colors.ink)
                    Text("日均字数：${if (yDays > 0) yWords / yDays else 0} 字", fontSize = 14.sp, color = colors.ink)
                    Text("历史累计字数：${WritingStats.totalWords(statsData)} 字", fontSize = 14.sp, color = colors.ink)
                }
            },
            confirmButton = {
                TextButton(onClick = { showYearStats = false }) { Text("关闭") }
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
                TextButton(onClick = {
                    showDeleteDialog = false
                    app.deleteArticle(articleId)
                }) { Text("删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            },
        )
    }
}

private val EMPTY_MARKS = emptyList<com.linuxwff.jianmo.editor.Mark>()

@Composable
private fun QuickInputBar(
    bars: List<Pair<Int, List<String>>>,
    customSnippets: List<String>,
    moveCursorActive: Boolean,
    onAction: (String) -> Unit,
) {
    if (bars.isEmpty()) return
    val colors = LocalAppColors.current
    var page by remember { mutableStateOf(0) }
    val safePage = page.coerceIn(0, bars.size - 1)
    val current = bars[safePage]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.chip.copy(alpha = 0.55f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bars.forEachIndexed { index, (barIndex, _) ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (safePage == index) colors.accentSoft else Color.Transparent)
                    .clickable { page = index }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(
                    "${barIndex + 1}",
                    fontSize = 11.sp,
                    fontWeight = if (safePage == index) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (safePage == index) colors.accent else colors.secondary,
                    modifier = Modifier.semantics { contentDescription = "快捷栏${barIndex + 1}" },
                )
            }
        }
        Box(Modifier.width(1.dp).height(16.dp).background(colors.divider))
        current.second.forEach { token ->
            QuickActionCircle(
                token = token,
                customSnippets = customSnippets,
                selected = moveCursorActive && token == "move_cursor",
                onClick = { onAction(token) },
            )
        }
    }
}

@Composable
internal fun PlainTextEditor(
    text: String,
    onTextChange: (String) -> Unit,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
    fontFamily: FontFamily,
    lineSpacing: Float,
    horizontalMargin: Float,
    firstLineIndent: Boolean,
    autoPair: Boolean,
    autoDeleteSymbols: Boolean,
    sensitiveWords: List<String> = emptyList(),
    focusRequester: FocusRequester? = null,
    autoBlankLineOnNewline: Boolean = false,
    keepBlankLinesOnPaste: Boolean = true,
    typewriterMode: Boolean = false,
    selection: TextRange? = null,
    editSession: Int = 0,
    onLayout: (TextLayoutResult) -> Unit = {},
    onRequestEdit: ((Int) -> Unit)? = null,
    onSelectionChange: (TextRange) -> Unit = {},
) {
    var localLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val indentFirstLineSp = if (firstLineIndent) fontSize * 2f else 0f
    fun buildPlain(t: String, cursor: Int = t.length): AnnotatedString {
        val builder = AnnotatedString.Builder(t)
        if (typewriterMode && t.isNotEmpty()) {
            val pos = cursor.coerceIn(0, t.length)
            val lineStart = if (pos == 0) 0 else t.lastIndexOf('\n', (pos - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
            val lineEnd = t.indexOf('\n', pos).let { if (it < 0) t.length else it }
            builder.addStyle(SpanStyle(color = colors.secondary.copy(alpha = 0.45f)), 0, t.length)
            if (lineEnd > lineStart) builder.addStyle(SpanStyle(color = colors.ink), lineStart, lineEnd)
        }
        if (indentFirstLineSp > 0f && t.isNotEmpty()) {
            builder.addStyle(
                ParagraphStyle(textIndent = TextIndent(firstLine = indentFirstLineSp.sp)),
                0,
                t.length,
            )
        }
        for (r in SensitiveWords.ranges(t, sensitiveWords)) {
            builder.addStyle(
                SpanStyle(background = Color(0xFFFFB300).copy(alpha = 0.35f)),
                r.first,
                r.last + 1,
            )
        }
        return builder.toAnnotatedString()
    }
    var tfv by remember(editSession) {
        mutableStateOf(
            TextFieldValue(
                buildPlain(text),
                selection = selection?.let {
                    TextRange(it.min.coerceIn(0, text.length), it.max.coerceIn(0, text.length))
                } ?: TextRange(text.length),
            ),
        )
    }
    LaunchedEffect(selection) {
        if (selection != null && selection != tfv.selection) {
            val s = selection.min.coerceIn(0, tfv.text.length)
            val e = selection.max.coerceIn(0, tfv.text.length)
            tfv = tfv.copy(selection = TextRange(s, e))
        }
    }
    LaunchedEffect(text) {
        if (tfv.text != text) {
            val ann = buildPlain(text, tfv.selection.start)
            val s = tfv.selection.start.coerceIn(0, text.length)
            val e = tfv.selection.end.coerceIn(0, text.length)
            tfv = tfv.copy(annotatedString = ann, selection = TextRange(s, e))
        }
    }
    LaunchedEffect(indentFirstLineSp, sensitiveWords, typewriterMode) {
        val ann = buildPlain(text, tfv.selection.start)
        if (tfv.annotatedString != ann) tfv = tfv.copy(annotatedString = ann)
    }
    LaunchedEffect(typewriterMode, tfv.selection.start) {
        if (typewriterMode) {
            val ann = buildPlain(text, tfv.selection.start)
            if (tfv.annotatedString != ann) tfv = tfv.copy(annotatedString = ann)
        }
    }
    if (readOnly && onRequestEdit != null) {
        var previewLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
        val previewAnn = remember(text, indentFirstLineSp, sensitiveWords, typewriterMode, colors) {
            buildPlain(text, text.length)
        }
        Text(
            text = previewAnn,
            style = TextStyle(
                fontSize = fontSize.sp,
                lineHeight = (fontSize * lineSpacing).sp,
                color = colors.ink,
                fontFamily = fontFamily,
            ),
            onTextLayout = { previewLayout = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp)
                .padding(horizontal = horizontalMargin.dp, vertical = 6.dp)
                .pointerInput(text) {
                    detectTapGestures { pos ->
                        previewLayout?.let { layout ->
                            onRequestEdit(layout.getOffsetForPosition(pos))
                        }
                    }
                },
        )
        return
    }

    BasicTextField(
        value = tfv,
        onValueChange = { nv ->
            val previous = tfv.text
            val paired = if (nv.selection.collapsed) {
                MarkdownTools.autoPairEdit(previous, nv.text, nv.selection.start, autoPair, autoDeleteSymbols)
            } else {
                null
            }
            val blank = if (autoBlankLineOnNewline && paired == null) {
                MarkdownTools.autoBlankLineEdit(previous, nv.text, nv.selection.start)
            } else {
                null
            }
            var resultText = paired?.first ?: blank?.first ?: nv.text
            var resultSel = when {
                paired != null -> TextRange(paired.second.coerceIn(0, paired.first.length))
                blank != null -> TextRange(blank.second.coerceIn(0, blank.first.length))
                else -> nv.selection
            }
            if (!keepBlankLinesOnPaste) {
                val normalized = MarkdownTools.normalizePastedText(previous, resultText)
                if (normalized != null) {
                    val removed = resultText.length - normalized.length
                    resultText = normalized
                    resultSel = TextRange((resultSel.start - removed).coerceIn(0, resultText.length))
                    onTextChange(resultText)
                    tfv = TextFieldValue(buildPlain(resultText, resultSel.start), selection = resultSel)
                    onSelectionChange(tfv.selection)
                    return@BasicTextField
                }
            }
            if (paired != null || blank != null) {
                onTextChange(resultText)
                tfv = TextFieldValue(buildPlain(resultText, resultSel.start), selection = resultSel)
                onSelectionChange(tfv.selection)
            } else {
                onTextChange(nv.text)
                onSelectionChange(nv.selection)
                tfv = nv.copy(annotatedString = buildPlain(nv.text, nv.selection.start))
            }
        },
        readOnly = readOnly,
        textStyle = TextStyle(
            fontSize = fontSize.sp,
            lineHeight = (fontSize * lineSpacing).sp,
            color = colors.ink,
            fontFamily = fontFamily,
        ),
        cursorBrush = SolidColor(colors.accent),
        onTextLayout = {
            localLayout = it
            onLayout(it)
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 420.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .padding(horizontal = horizontalMargin.dp, vertical = 6.dp)
            .then(
                if (readOnly && onRequestEdit != null) {
                    Modifier.pointerInput(readOnly, text) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val slop = viewConfiguration.touchSlop
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                if (dx * dx + dy * dy > slop * slop) break
                                if (!change.pressed) {
                                    localLayout?.let { layout ->
                                        onRequestEdit(layout.getOffsetForPosition(change.position))
                                    }
                                    break
                                }
                            }
                        }
                    }
                } else Modifier,
            ),
    )
}

@Composable
private fun FormatToolbar(
    state: MarkdownEditorState,
    colors: AppColors,
    onPickImage: () -> Unit,
    onLinkClick: () -> Unit,
) {
    val scrollState = rememberScrollState()
    var headingMenu by remember { mutableStateOf(false) }
    val active = state.activeBlock()
    val headingLabel = if (active?.kind == BlockKind.HEADING) "H${active.level.coerceIn(1, 6)}" else "H"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ToolbarTextButton(text = headingLabel, active = active?.kind == BlockKind.HEADING, onClick = { headingMenu = true })
            DropdownMenu(expanded = headingMenu, onDismissRequest = { headingMenu = false }, containerColor = colors.card) {
                DropdownMenuItem(text = { Text("正文") }, onClick = {
                    headingMenu = false
                    state.setBlockKind(BlockKind.PARAGRAPH)
                })
                for (level in 1..6) {
                    DropdownMenuItem(text = { Text("标题 $level") }, onClick = {
                        headingMenu = false
                        state.setBlockKind(BlockKind.HEADING, level)
                    })
                }
            }
        }
        ToolbarIconButton(Icons.Outlined.FormatBold, "粗体", state.isStyleActive(InlineStyle.BOLD)) { state.toggleInline(InlineStyle.BOLD) }
        ToolbarIconButton(Icons.Outlined.FormatItalic, "斜体", state.isStyleActive(InlineStyle.ITALIC)) { state.toggleInline(InlineStyle.ITALIC) }
        ToolbarIconButton(Icons.Outlined.StrikethroughS, "删除线", state.isStyleActive(InlineStyle.STRIKE)) { state.toggleInline(InlineStyle.STRIKE) }
        ToolbarIconButton(Icons.Outlined.Code, "行内代码", state.isStyleActive(InlineStyle.CODE)) { state.toggleInline(InlineStyle.CODE) }
        ToolbarIconButton(Icons.Outlined.FormatListBulleted, "无序列表", active?.kind == BlockKind.BULLET) {
            state.setBlockKind(BlockKind.BULLET)
        }
        ToolbarIconButton(Icons.Outlined.FormatListNumbered, "有序列表", active?.kind == BlockKind.ORDERED) {
            state.setBlockKind(BlockKind.ORDERED)
        }
        ToolbarIconButton(Icons.Outlined.CheckBoxOutlineBlank, "任务列表", active?.kind == BlockKind.TASK) {
            state.setBlockKind(BlockKind.TASK)
        }
        ToolbarIconButton(Icons.Outlined.FormatQuote, "引用", active?.kind == BlockKind.QUOTE) {
            state.setBlockKind(BlockKind.QUOTE)
        }
        ToolbarIconButton(Icons.Outlined.Terminal, "代码块", active?.kind == BlockKind.CODE) {
            state.setBlockKind(BlockKind.CODE)
        }
        ToolbarIconButton(Icons.Outlined.TableChart, "表格", active?.kind == BlockKind.TABLE) {
            state.insertAfterActive(MdBlock(kind = BlockKind.TABLE, rows = listOf(listOf("", ""), listOf("", ""))))
        }
        ToolbarIconButton(Icons.Outlined.HorizontalRule, "分割线", false) {
            state.insertAfterActive(MdBlock(kind = BlockKind.DIVIDER))
        }
        ToolbarIconButton(Icons.Outlined.Functions, "公式", active?.kind == BlockKind.FORMULA) {
            state.insertAfterActive(MdBlock(kind = BlockKind.FORMULA, text = ""))
        }
        ToolbarIconButton(Icons.Outlined.Image, "图片", false) { onPickImage() }
        ToolbarIconButton(Icons.Outlined.Link, "链接", state.isLinkActive()) { onLinkClick() }
    }
}

@Composable
private fun ToolbarSurface(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) colors.accentSoft else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                if (description != null) contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ToolbarTextButton(text: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    ToolbarSurface(active = active, onClick = onClick, description = text) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (active) colors.accent else colors.ink)
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    ToolbarSurface(active = active, onClick = onClick, enabled = enabled, description = description) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = (if (active) colors.accent else colors.ink).copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(20.dp),
        )
    }
}
