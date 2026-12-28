package com.linuxwff.jianmo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linuxwff.jianmo.editor.BlockKind
import com.linuxwff.jianmo.editor.SensitiveWords
import com.linuxwff.jianmo.editor.Mark
import com.linuxwff.jianmo.editor.MarkdownEditorState
import com.linuxwff.jianmo.editor.MarkdownTools
import com.linuxwff.jianmo.editor.MdBlock
import com.linuxwff.jianmo.editor.adjustMarksOnEdit
import com.linuxwff.jianmo.editor.clipShiftMarks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private suspend fun PointerInputScope.detectLongPressDragSelection(
    onStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val slop = viewConfiguration.touchSlop
        var longPressed = false
        try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeout
                    if (!change.pressed) return@withTimeout
                    if ((change.position - down.position).getDistance() > slop) return@withTimeout
                }
            }
        } catch (_: TimeoutCancellationException) {
            longPressed = true
        } catch (e: CancellationException) {
            throw e
        }
        if (!longPressed) return@awaitEachGesture
        onStart(down.position)
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                onDrag(change.position)
                if (!change.pressed) {
                    onEnd()
                    return@awaitEachGesture
                }
            }
            onEnd()
        } catch (e: CancellationException) {
            onCancel()
            throw e
        }
    }
}

private class BlockTextInfo {
    var layout: TextLayoutResult? = null
    var bounds: Rect? = null
}

private data class BlockStyleParams(
    val colors: AppColors,
    val indent: Float,
    val sensitiveWords: List<String>,
    val highlight: IntRange?,
)

private fun insertedText(oldText: String, newText: String): String {
    val minLen = minOf(oldText.length, newText.length)
    var prefix = 0
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
    var suffix = 0
    while (suffix < minLen - prefix && oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
    return if (newText.length > prefix + suffix) newText.substring(prefix, newText.length - suffix) else ""
}

private fun buildAnnotated(
    text: String,
    marks: List<Mark>,
    colors: AppColors,
    indentFirstLineSp: Float = 0f,
    sensitiveWords: List<String> = emptyList(),
    highlight: IntRange? = null,
): AnnotatedString {
    val builder = AnnotatedString.Builder(text)
    if (indentFirstLineSp > 0f && text.isNotEmpty()) {
        builder.addStyle(
            ParagraphStyle(textIndent = TextIndent(firstLine = indentFirstLineSp.sp)),
            0,
            text.length,
        )
    }
    val n = text.length
    for (m in marks) {
        val s = m.start.coerceIn(0, n)
        val e = m.end.coerceIn(s, n)
        if (e <= s) continue
        val decorations = mutableListOf<TextDecoration>()
        if (m.strike) decorations.add(TextDecoration.LineThrough)
        if (m.link != null) decorations.add(TextDecoration.Underline)
        val deco = when (decorations.size) {
            0 -> null
            1 -> decorations[0]
            else -> TextDecoration.combine(decorations)
        }
        val style = SpanStyle(
            fontWeight = if (m.bold) FontWeight.Bold else null,
            fontStyle = if (m.italic) FontStyle.Italic else null,
            textDecoration = deco,
            fontFamily = when {
                m.code -> FontFamily.Monospace
                m.bold || m.italic -> FontFamily.SansSerif
                else -> null
            },
            background = if (m.code) colors.chip else Color.Unspecified,
            color = if (m.link != null) colors.accent else Color.Unspecified,
        )
        builder.addStyle(style, s, e)
    }
    for (r in SensitiveWords.ranges(text, sensitiveWords)) {
        builder.addStyle(
            SpanStyle(background = Color(0xFFFFB300).copy(alpha = 0.35f)),
            r.first,
            r.last + 1,
        )
    }
    if (highlight != null && text.isNotEmpty()) {
        val hs = highlight.first.coerceIn(0, text.length)
        val he = (highlight.last + 1).coerceIn(hs, text.length)
        if (he > hs) {
            builder.addStyle(SpanStyle(background = colors.accent.copy(alpha = 0.30f)), hs, he)
        }
    }
    return builder.toAnnotatedString()
}

private fun orderedNumber(blocks: List<MdBlock>, index: Int): Int {
    var n = 1
    var i = index - 1
    while (i >= 0 && blocks[i].kind == BlockKind.ORDERED) {
        n++
        i--
    }
    return n
}

@Composable
fun MarkdownEditor(
    state: MarkdownEditorState,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
    fontFamily: FontFamily,
    resolveImage: (String) -> File,
    modifier: Modifier = Modifier,
    lineSpacing: Float = 1.7f,
    paragraphSpacing: Float = 8f,
    horizontalMargin: Float = 18f,
    firstLineIndent: Boolean = false,
    autoPair: Boolean = false,
    autoDeleteSymbols: Boolean = false,
    sensitiveWords: List<String> = emptyList(),
    imageCornerRadius: Int = 12,
    header: (@Composable () -> Unit)? = null,
    onScrollPosition: (Int) -> Unit = {},
    onRequestEdit: ((String, Int) -> Unit)? = null,
    listState: LazyListState? = null,
) {
    val listState = listState ?: rememberLazyListState()
    val latestOnScroll = rememberUpdatedState(onScrollPosition)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex * 100000 + listState.firstVisibleItemScrollOffset
        }.collect { latestOnScroll.value(it) }
    }
    val blockInfos = remember { HashMap<String, BlockTextInfo>() }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val context = LocalContext.current

    fun hitTest(rootPos: Offset): Pair<String, Int>? {
        val entries = blockInfos.entries.mapNotNull { (id, info) ->
            val b = info.bounds
            val l = info.layout
            if (b == null || l == null) null else Triple(id, b, l)
        }
        if (entries.isEmpty()) return null
        val chosen = entries.minByOrNull { (_, b, _) ->
            when {
                rootPos.y < b.top -> b.top - rootPos.y
                rootPos.y > b.bottom -> rootPos.y - b.bottom
                else -> 0f
            }
        } ?: return null
        val (id, bounds, layout) = chosen
        val localX = (rootPos.x - bounds.left).coerceIn(0f, bounds.width.coerceAtLeast(1f))
        val localY = (rootPos.y - bounds.top).coerceIn(0f, bounds.height.coerceAtLeast(1f))
        val textLen = state.blocks.firstOrNull { it.id == id }?.text?.length ?: 0
        val offset = layout.getOffsetForPosition(Offset(localX, localY)).coerceIn(0, textLen)
        return id to offset
    }

    fun copySelectedToClipboard() {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("简墨", state.selectedText()))
        } catch (_: Throwable) {
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { rootCoords = it }
            .pointerInput(state, readOnly) {
                if (!readOnly) {
                    detectLongPressDragSelection(
                        onStart = { pos ->
                            val coords = rootCoords
                            val root = if (coords != null) coords.localToRoot(pos) else pos
                            hitTest(root)?.let { (id, off) -> state.beginDocSelection(id, off) }
                        },
                        onDrag = { pos ->
                            if (state.docSelecting && state.docSelection != null) {
                                val coords = rootCoords
                                val root = if (coords != null) coords.localToRoot(pos) else pos
                                hitTest(root)?.let { (id, off) -> state.updateDocSelectionFocus(id, off) }
                            }
                        },
                        onEnd = { if (state.docSelecting) state.finishDocSelection() },
                        onCancel = { if (state.docSelecting) state.cancelDocSelection() },
                    )
                }
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = horizontalMargin.dp, vertical = 6.dp),
        ) {
            if (header != null) {
                item(key = "editor-title-header") { header() }
            }
            itemsIndexed(state.blocks, key = { _, b -> b.id }) { index, block ->
                val prev = if (index > 0) state.blocks.getOrNull(index - 1) else null
                val next = if (index + 1 < state.blocks.size) state.blocks.getOrNull(index + 1) else null
                val quoteTop = block.kind == BlockKind.QUOTE && prev?.kind == BlockKind.QUOTE
                val quoteBottom = block.kind == BlockKind.QUOTE && next?.kind == BlockKind.QUOTE
                val topPadding = when {
                    index == 0 -> 0.dp
                    block.kind == BlockKind.DIVIDER && prev?.kind == BlockKind.DIVIDER -> 4.dp
                    quoteTop -> 0.dp
                    else -> paragraphSpacing.dp
                }
                Box(modifier = Modifier.fillMaxWidth().padding(top = topPadding)) {
                    BlockView(
                        state = state,
                        index = index,
                        block = block,
                        readOnly = readOnly,
                        fontSize = fontSize,
                        colors = colors,
                        fontFamily = fontFamily,
                        resolveImage = resolveImage,
                        quoteContinuousTop = quoteTop,
                        quoteContinuousBottom = quoteBottom,
                        lineSpacing = lineSpacing,
                        firstLineIndent = firstLineIndent,
                        autoPair = autoPair,
                        autoDeleteSymbols = autoDeleteSymbols,
                        sensitiveWords = sensitiveWords,
                        imageCornerRadius = imageCornerRadius,
                        onRequestEdit = onRequestEdit,
                        blockInfos = blockInfos,
                    )
                }
            }
            item("tail") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .clickable(enabled = !readOnly) {
                            state.clearDocSelection()
                            state.addParagraphAtEnd()
                        },
                )
            }
        }
        if (!readOnly && state.docSelection != null && !state.isDocSelectionCollapsed()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(50)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { copySelectedToClipboard() }) {
                    Text("复制", fontSize = 13.sp, color = colors.ink)
                }
                TextButton(onClick = {
                    copySelectedToClipboard()
                    state.replaceDocSelectionWith("")
                }) {
                    Text("剪切", fontSize = 13.sp, color = colors.ink)
                }
                TextButton(onClick = { state.replaceDocSelectionWith("") }) {
                    Text("删除", fontSize = 13.sp, color = colors.ink)
                }
                TextButton(onClick = { state.cancelDocSelection() }) {
                    Text("取消", fontSize = 13.sp, color = colors.secondary)
                }
            }
        }
    }
}

@Composable
private fun BlockView(
    state: MarkdownEditorState,
    index: Int,
    block: MdBlock,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
    fontFamily: FontFamily,
    resolveImage: (String) -> File,
    quoteContinuousTop: Boolean = false,
    quoteContinuousBottom: Boolean = false,
    lineSpacing: Float = 1.7f,
    firstLineIndent: Boolean = false,
    autoPair: Boolean = false,
    autoDeleteSymbols: Boolean = false,
    sensitiveWords: List<String> = emptyList(),
    imageCornerRadius: Int = 12,
    onRequestEdit: ((String, Int) -> Unit)? = null,
    blockInfos: MutableMap<String, BlockTextInfo>? = null,
) {
    val focusRequester = remember(block.id) { FocusRequester() }
    LaunchedEffect(state.requestFocusId) {
        if (state.requestFocusId == block.id) {
            state.requestFocusId = null
            try {
                focusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        }
    }
    when (block.kind) {
        BlockKind.DIVIDER -> DividerBlock(state, block, readOnly, colors)
        BlockKind.IMAGE -> ImageBlock(state, block, readOnly, colors, resolveImage, imageCornerRadius)
        BlockKind.TABLE -> TableBlock(state, block, readOnly, fontSize, colors)
        BlockKind.CODE -> CodeBlock(state, block, readOnly, fontSize, colors)
        BlockKind.FORMULA -> FormulaBlock(state, block, readOnly, fontSize, colors)
        else -> TextBlock(state, index, block, readOnly, fontSize, colors, fontFamily, focusRequester, quoteContinuousTop, quoteContinuousBottom, lineSpacing, firstLineIndent, autoPair, autoDeleteSymbols, sensitiveWords, if (onRequestEdit != null) { off -> onRequestEdit(block.id, off) } else null, blockInfos)
    }
}

@Composable
private fun TextBlock(
    state: MarkdownEditorState,
    index: Int,
    block: MdBlock,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
    fontFamily: FontFamily,
    focusRequester: FocusRequester,
    quoteContinuousTop: Boolean = false,
    quoteContinuousBottom: Boolean = false,
    lineSpacing: Float = 1.7f,
    firstLineIndent: Boolean = false,
    autoPair: Boolean = false,
    autoDeleteSymbols: Boolean = false,
    sensitiveWords: List<String> = emptyList(),
    onRequestEdit: ((Int) -> Unit)? = null,
    blockInfos: MutableMap<String, BlockTextInfo>? = null,
) {
    val style = when (block.kind) {
        BlockKind.HEADING -> {
            val scale = when (block.level.coerceIn(1, 6)) {
                1 -> 1.9f; 2 -> 1.55f; 3 -> 1.32f; 4 -> 1.18f; 5 -> 1.08f else -> 1.0f
            }
            TextStyle(
                fontSize = (fontSize * scale).sp,
                lineHeight = (fontSize * scale * lineSpacing * 0.85f).sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                fontFamily = fontFamily,
            )
        }
        BlockKind.QUOTE -> TextStyle(
            fontSize = fontSize.sp,
            lineHeight = (fontSize * lineSpacing).sp,
            color = colors.ink,
            fontFamily = fontFamily,
        )
        else -> TextStyle(
            fontSize = fontSize.sp,
            lineHeight = (fontSize * lineSpacing).sp,
            color = colors.ink,
            fontFamily = fontFamily,
        )
    }

    val isQuote = block.kind == BlockKind.QUOTE
    val quoteShape = RoundedCornerShape(
        topStart = if (quoteContinuousTop) 0.dp else 8.dp,
        topEnd = if (quoteContinuousTop) 0.dp else 8.dp,
        bottomStart = if (quoteContinuousBottom) 0.dp else 8.dp,
        bottomEnd = if (quoteContinuousBottom) 0.dp else 8.dp,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isQuote) Modifier.height(IntrinsicSize.Min) else Modifier)
            .then(if (isQuote) Modifier.clip(quoteShape).background(colors.chip.copy(alpha = 0.45f)) else Modifier)
            .padding(start = if (block.kind == BlockKind.BULLET || block.kind == BlockKind.ORDERED || block.kind == BlockKind.TASK) (block.indent * 16).dp else 0.dp),
        verticalAlignment = Alignment.Top,
    ) {
        when (block.kind) {
            BlockKind.BULLET -> {
                Text("•", style = style, modifier = Modifier.width(18.dp))
            }
            BlockKind.ORDERED -> {
                Text("${orderedNumber(state.blocks, index)}.", style = style, modifier = Modifier.width(26.dp))
            }
            BlockKind.TASK -> {
                val checked = block.checked
                Box(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (checked) colors.accent else Color.Transparent)
                        .border(1.5.dp, if (checked) colors.accent else colors.border, RoundedCornerShape(5.dp))
                        .clickable(enabled = !readOnly) { state.toggleTaskChecked(block.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            BlockKind.QUOTE -> {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(colors.accent),
                )
                Spacer(Modifier.width(10.dp))
            }
            else -> {}
        }
        InlineField(
            state = state,
            block = block,
            readOnly = readOnly,
            textStyle = style,
            colors = colors,
            focusRequester = focusRequester,
            indentFirstLineSp = if (firstLineIndent && block.kind == BlockKind.PARAGRAPH) fontSize * 2f else 0f,
            autoPair = autoPair,
            autoDeleteSymbols = autoDeleteSymbols,
            sensitiveWords = sensitiveWords,
            onRequestEdit = onRequestEdit,
            blockInfos = blockInfos,
            modifier = Modifier.weight(1f).then(
                if (isQuote) Modifier.padding(
                    end = 10.dp,
                    top = if (quoteContinuousTop) 0.dp else 6.dp,
                    bottom = if (quoteContinuousBottom) 0.dp else 6.dp,
                ) else Modifier,
            ),
        )
    }
}

private fun handleBackspace(state: MarkdownEditorState, block: MdBlock) {
    if (block.text.isNotEmpty()) return
    if (block.kind == BlockKind.BULLET || block.kind == BlockKind.ORDERED ||
        block.kind == BlockKind.TASK || block.kind == BlockKind.QUOTE || block.kind == BlockKind.HEADING
    ) {
        state.updateBlock(block.copy(kind = BlockKind.PARAGRAPH, level = 1, indent = 0, checked = false), forceUndo = true)
        return
    }
    val idx = state.blocks.indexOfFirst { it.id == block.id }
    if (idx > 0) {
        state.removeBlock(block.id)
    }
}

@Composable
private fun InlineField(
    state: MarkdownEditorState,
    block: MdBlock,
    readOnly: Boolean,
    textStyle: TextStyle,
    colors: AppColors,
    focusRequester: FocusRequester,
    indentFirstLineSp: Float = 0f,
    autoPair: Boolean = false,
    autoDeleteSymbols: Boolean = false,
    sensitiveWords: List<String> = emptyList(),
    onRequestEdit: ((Int) -> Unit)? = null,
    blockInfos: MutableMap<String, BlockTextInfo>? = null,
    modifier: Modifier = Modifier,
) {
    val highlight = state.docSelectionRangeFor(block.id)
    val blockInfo = remember(block.id) { BlockTextInfo() }
    DisposableEffect(block.id) {
        onDispose { blockInfos?.remove(block.id) }
    }
    val initialAnn = remember(block.id) {
        buildAnnotated(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords, highlight)
    }
    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(initialAnn, selection = TextRange.Zero)) }
    var appliedMarks by remember(block.id) { mutableStateOf(block.marks) }
    var appliedParams by remember(block.id) {
        mutableStateOf(BlockStyleParams(colors, indentFirstLineSp, sensitiveWords, highlight))
    }
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(readOnly, state.activeId) {
        if (!readOnly && state.activeId == block.id) {
            snapshotFlow { state.selection }.collect { sel ->
                if (state.activeId != block.id) return@collect
                val len = state.activeBlock()?.text?.length ?: 0
                val s0 = sel.min.coerceIn(0, len)
                val e0 = sel.max.coerceIn(0, len)
                if (tfv.selection.min != s0 || tfv.selection.max != e0) {
                    tfv = tfv.copy(selection = TextRange(s0, e0))
                }
            }
        }
    }

    val styleParams = BlockStyleParams(colors, indentFirstLineSp, sensitiveWords, highlight)
    LaunchedEffect(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords, highlight) {
        if (tfv.text != block.text || appliedMarks != block.marks || appliedParams != styleParams) {
            val ann = buildAnnotated(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords, highlight)
            val s = tfv.selection.start.coerceIn(0, block.text.length)
            val e = tfv.selection.end.coerceIn(0, block.text.length)
            tfv = tfv.copy(annotatedString = ann, selection = TextRange(s, e))
            appliedMarks = block.marks
            appliedParams = styleParams
        }
    }

    if (readOnly && onRequestEdit != null) {
        var previewLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
        val previewAnn = remember(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords, highlight) {
            buildAnnotated(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords, highlight)
        }
        Text(
            text = previewAnn,
            style = textStyle,
            onTextLayout = { previewLayout = it },
            modifier = modifier.pointerInput(block.id, block.text) {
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
            if (readOnly) return@BasicTextField
            if (state.docSelecting) return@BasicTextField
            val activeDocSel = state.docSelection
            if (activeDocSel != null && !state.isDocSelectionCollapsed()) {
                if (nv.text != block.text) {
                    state.replaceDocSelectionWith(insertedText(block.text, nv.text))
                    return@BasicTextField
                }
                state.clearDocSelection()
            }
            if (state.activeId != block.id) state.clearPendingStyle()
            state.activeId = block.id
            val newText = nv.text
            if (newText == block.text) {
                if (state.docSelection != null) state.clearDocSelection()
                tfv = nv
                state.selection = nv.selection
                return@BasicTextField
            }
            var usingText = newText
            var usingSelection = nv.selection
            val paired = if (nv.selection.collapsed) {
                MarkdownTools.autoPairEdit(block.text, newText, nv.selection.start, autoPair, autoDeleteSymbols)
            } else {
                null
            }
            if (paired != null) {
                usingText = paired.first
                usingSelection = TextRange(paired.second)
            }
            val newMarks = state.marksAfterEdit(block, usingText)
            val oldNewlines = block.text.count { it == '\n' }
            val newNewlines = usingText.count { it == '\n' }
            val insertedNl = if (newNewlines > oldNewlines) {
                var prefix = 0
                val minLen = minOf(block.text.length, usingText.length)
                while (prefix < minLen && block.text[prefix] == usingText[prefix]) prefix++
                val idx = usingText.indexOf('\n', prefix)
                if (idx >= 0) idx else usingText.indexOf('\n')
            } else {
                -1
            }
            val splitIdx = if (insertedNl >= 0 && block.kind != BlockKind.PARAGRAPH) insertedNl else -1
            if (splitIdx >= 0) {
                if (block.text.isBlank() && (block.kind == BlockKind.BULLET || block.kind == BlockKind.ORDERED ||
                        block.kind == BlockKind.TASK || block.kind == BlockKind.QUOTE || block.kind == BlockKind.HEADING)
                ) {
                    state.updateBlock(
                        block.copy(kind = BlockKind.PARAGRAPH, level = 1, indent = 0, checked = false, text = "", marks = emptyList()),
                        forceUndo = true,
                    )
                    appliedMarks = emptyList()
                    tfv = TextFieldValue(AnnotatedString(""), selection = TextRange.Zero)
                    return@BasicTextField
                }
                val leftText = usingText.substring(0, splitIdx)
                val rightText = usingText.substring(splitIdx + 1)
                val leftMarks = clipShiftMarks(newMarks, 0, splitIdx, 0)
                val rightMarks = clipShiftMarks(newMarks, splitIdx + 1, usingText.length, 0)
                val continuation = when (block.kind) {
                    BlockKind.BULLET -> BlockKind.BULLET
                    BlockKind.ORDERED -> BlockKind.ORDERED
                    BlockKind.TASK -> BlockKind.TASK
                    BlockKind.QUOTE -> BlockKind.QUOTE
                    else -> BlockKind.PARAGRAPH
                }
                val updated = block.copy(text = leftText, marks = leftMarks)
                val after = MdBlock(kind = continuation, text = rightText, marks = rightMarks, indent = block.indent)
                appliedMarks = leftMarks
                state.replaceAndInsertAfter(block.id, updated, after)
                tfv = TextFieldValue(buildAnnotated(leftText, leftMarks, colors, indentFirstLineSp, sensitiveWords, state.docSelectionRangeFor(block.id)), selection = TextRange(leftText.length.coerceIn(0, leftText.length)))
                return@BasicTextField
            }
            val updated = block.copy(text = usingText, marks = newMarks)
            appliedMarks = newMarks
            state.updateBlock(updated)
            state.selection = usingSelection
            val currentHighlight = state.docSelectionRangeFor(block.id)
            tfv = if (usingText == newText && usingSelection == nv.selection) {
                nv.copy(annotatedString = buildAnnotated(newText, newMarks, colors, indentFirstLineSp, sensitiveWords, currentHighlight))
            } else {
                TextFieldValue(buildAnnotated(usingText, newMarks, colors, indentFirstLineSp, sensitiveWords, currentHighlight), selection = usingSelection)
            }
        },
        readOnly = readOnly,
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.accent),
        onTextLayout = {
            blockInfo.layout = it
            blockInfos?.set(block.id, blockInfo)
        },
        modifier = modifier
            .onGloballyPositioned { coords ->
                blockInfo.bounds = coords.boundsInRoot()
                blockInfos?.set(block.id, blockInfo)
            }
            .focusRequester(focusRequester)
            .bringIntoViewRequester(bring)
            .onFocusChanged {
                if (it.isFocused && state.activeId != block.id) {
                    state.clearPendingStyle()
                    state.activeId = block.id
                    state.selection = tfv.selection
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || readOnly || state.activeId != block.id) {
                    return@onPreviewKeyEvent false
                }
                if (ev.nativeKeyEvent.isShiftPressed) return@onPreviewKeyEvent false
                if (state.docSelection != null && !state.isDocSelectionCollapsed()) {
                    if (ev.key == Key.Backspace || ev.key == Key.Delete) {
                        state.replaceDocSelectionWith("")
                        return@onPreviewKeyEvent true
                    }
                }
                val sel = tfv.selection
                when (ev.key) {
                    Key.Backspace -> {
                        if (sel.collapsed && sel.start == 0) {
                            if (block.text.isNotEmpty()) state.mergeWithPrevious(block.id) else {
                                handleBackspace(state, block)
                                true
                            }
                        } else false
                    }
                    Key.Delete -> {
                        if (sel.collapsed && sel.start == block.text.length) state.mergeWithNext(block.id) else false
                    }
                    Key.DirectionLeft -> {
                        if (sel.collapsed && sel.start == 0) state.moveCursorHorizontal(-1) else false
                    }
                    Key.DirectionRight -> {
                        if (sel.collapsed && sel.start >= block.text.length) state.moveCursorHorizontal(1) else false
                    }
                    Key.DirectionUp -> {
                        if (sel.collapsed && MarkdownTools.moveCursorVertical(block.text, sel.start, -1) == sel.start) {
                            state.moveCursorVertical(-1)
                        } else false
                    }
                    Key.DirectionDown -> {
                        if (sel.collapsed && MarkdownTools.moveCursorVertical(block.text, sel.start, 1) == sel.start) {
                            state.moveCursorVertical(1)
                        } else false
                    }
                    else -> false
                }
            },
    )

    LaunchedEffect(state.activeId) {
        if (state.activeId == block.id && !readOnly) {
            try {
                bring.bringIntoView()
            } catch (_: Throwable) {
            }
        }
    }
}

@Composable
private fun DividerBlock(state: MarkdownEditorState, block: MdBlock, readOnly: Boolean, colors: AppColors) {
    val active = state.activeId == block.id
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !readOnly) { state.activeId = block.id },
    ) {
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(colors.ink))
        if (!readOnly && active) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    text = "删除",
                    fontSize = 11.sp,
                    color = colors.accent,
                    modifier = Modifier
                        .clickable { state.removeBlock(block.id) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CodeBlock(
    state: MarkdownEditorState,
    block: MdBlock,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
) {
    var menu by remember { mutableStateOf(false) }
    val languages = listOf("", "kotlin", "java", "python", "javascript", "typescript", "json", "bash", "sql", "xml", "html", "css", "c", "cpp", "go", "rust")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.chip)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton(onClick = { menu = true }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                    Text((if (block.language.isBlank()) "代码" else block.language) + " ▾", fontSize = 12.sp, color = colors.secondary)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = colors.card) {
                    languages.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(if (lang.isBlank()) "纯文本" else lang, fontSize = 14.sp) },
                            onClick = {
                                menu = false
                                state.updateBlock(block.copy(language = lang), forceUndo = true)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (!readOnly) {
                TextButton(
                    onClick = { state.removeBlock(block.id) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text("删除", fontSize = 11.sp, color = colors.secondary)
                }
            }
        }
        BasicTextField(
            value = block.text,
            onValueChange = { if (!readOnly) state.updateBlock(block.copy(text = it)) },
            readOnly = readOnly,
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = (fontSize - 1).sp,
                lineHeight = (fontSize * 1.45f).sp,
                color = colors.ink,
            ),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .onFocusChanged { if (it.isFocused) state.activeId = block.id },
        )
    }
}

@Composable
private fun FormulaBlock(
    state: MarkdownEditorState,
    block: MdBlock,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.chip)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("公式", fontSize = 12.sp, color = colors.secondary, modifier = Modifier.weight(1f))
            if (!readOnly) {
                TextButton(
                    onClick = { state.removeBlock(block.id) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text("删除", fontSize = 11.sp, color = colors.secondary)
                }
            }
        }
        BasicTextField(
            value = block.text,
            onValueChange = { if (!readOnly) state.updateBlock(block.copy(text = it)) },
            readOnly = readOnly,
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = (fontSize - 1).sp,
                lineHeight = (fontSize * 1.45f).sp,
                color = colors.ink,
            ),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .onFocusChanged { if (it.isFocused) state.activeId = block.id },
        )
    }
}

@Composable
private fun TableActionButton(label: String, color: Color, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Text(label, fontSize = 11.sp, color = color)
    }
}

@Composable
private fun TableBlock(
    state: MarkdownEditorState,
    block: MdBlock,
    readOnly: Boolean,
    fontSize: Float,
    colors: AppColors,
) {
    val rows = if (block.rows.isEmpty()) listOf(listOf("", "")) else block.rows
    val cols = rows.maxOf { it.size }.coerceAtLeast(1)
    val tableActive = state.activeId == block.id
    val cursor = if (tableActive) state.tableCursor?.takeIf { it.blockId == block.id } else null
    val anchorRow = (cursor?.row ?: 0).coerceIn(0, rows.size - 1)
    val anchorCol = (cursor?.col ?: 0).coerceIn(0, cols - 1)
    val heights = remember(block.id) { mutableStateMapOf<Pair<Int, Int>, Int>() }
    val density = LocalDensity.current
    val cellFontSize = (fontSize - 2f).coerceAtLeast(10f)
    val cellLineHeight = cellFontSize * 1.4f
    val minTextHeightPx = with(density) { cellLineHeight.sp.toPx() }.toInt()
    var maxTextHeightPx = minTextHeightPx
    for (r in 0 until rows.size) {
        for (c in 0 until cols) {
            val h = heights[r to c] ?: 0
            if (h > maxTextHeightPx) maxTextHeightPx = h
        }
    }
    val cellHeight = with(density) { maxTextHeightPx.toDp() } + 12.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.5.dp, colors.border, RoundedCornerShape(8.dp)),
        ) {
            for (r in 0 until rows.size) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until cols) {
                        val cell = rows[r].getOrElse(c) { "" }
                        val focusedCell = cursor != null && cursor.row == r && cursor.col == c
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = cellHeight)
                                .background(if (focusedCell) colors.accentSoft else Color.Transparent)
                                .border(1.dp, colors.border)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                        ) {
                            BasicTextField(
                                value = cell,
                                onValueChange = {
                                    state.focusTableCell(block.id, r, c)
                                    if (!readOnly) state.updateTableCell(block.id, r, c, it)
                                },
                                readOnly = readOnly,
                                singleLine = false,
                                textStyle = TextStyle(
                                    fontSize = cellFontSize.sp,
                                    lineHeight = cellLineHeight.sp,
                                    color = colors.ink,
                                    fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                onTextLayout = { result ->
                                    val measured = if (result.layoutInput.text.length == 0) {
                                        minTextHeightPx
                                    } else {
                                        maxOf(result.size.height, minTextHeightPx)
                                    }
                                    if (heights[r to c] != measured) heights[r to c] = measured
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) state.focusTableCell(block.id, r, c) },
                            )
                        }
                    }
                }
            }
        }
        if (!readOnly && tableActive) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${anchorRow + 1}行${anchorCol + 1}列",
                        fontSize = 10.sp,
                        color = colors.secondary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    TableActionButton("↑插行", colors.secondary) { state.insertTableRow(block.id, anchorRow, above = true) }
                    TableActionButton("↓插行", colors.secondary) { state.insertTableRow(block.id, anchorRow, above = false) }
                    TableActionButton("←插列", colors.secondary) { state.insertTableCol(block.id, anchorCol, left = true) }
                    TableActionButton("→插列", colors.secondary) { state.insertTableCol(block.id, anchorCol, left = false) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TableActionButton("删当前行", colors.secondary) { state.deleteTableRow(block.id, anchorRow) }
                    TableActionButton("删当前列", colors.secondary) { state.deleteTableCol(block.id, anchorCol) }
                    TableActionButton("删除表格", colors.accent) { state.removeBlock(block.id) }
                }
            }
        }
    }
}

@Composable
private fun ImageBlock(
    state: MarkdownEditorState,
    block: MdBlock,
    readOnly: Boolean,
    colors: AppColors,
    resolveImage: (String) -> File,
    imageCornerRadius: Int = 12,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, block.imagePath) {
        value = withContext(Dispatchers.IO) {
            try {
                val file = resolveImage(block.imagePath)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
            } catch (_: Throwable) {
                null
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(imageCornerRadius.coerceAtLeast(0).dp))
            .background(colors.chip)
            .padding(8.dp),
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = block.alt,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(RoundedCornerShape(imageCornerRadius.coerceAtLeast(0).dp)),
            )
        } else {
            Text("图片：${block.imagePath}", fontSize = 12.sp, color = colors.secondary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = block.alt.ifBlank { "图片" },
                fontSize = 11.sp,
                color = colors.secondary,
                modifier = Modifier.weight(1f),
            )
            if (!readOnly) {
                TextButton(
                    onClick = { state.removeBlock(block.id) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text("删除", fontSize = 11.sp, color = colors.secondary)
                }
            }
        }
    }
}
