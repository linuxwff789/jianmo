package com.linuxwff.jianmo.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.io.File

private fun buildAnnotated(
    text: String,
    marks: List<Mark>,
    colors: AppColors,
    indentFirstLineSp: Float = 0f,
    sensitiveWords: List<String> = emptyList(),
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
    LazyColumn(
        state = listState,
        modifier = modifier,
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
                )
            }
        }
        item("tail") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .clickable(enabled = !readOnly) { state.addParagraphAtEnd() },
            )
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
        else -> TextBlock(state, index, block, readOnly, fontSize, colors, fontFamily, focusRequester, quoteContinuousTop, quoteContinuousBottom, lineSpacing, firstLineIndent, autoPair, autoDeleteSymbols, sensitiveWords, if (onRequestEdit != null) { off -> onRequestEdit(block.id, off) } else null)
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
    modifier: Modifier = Modifier,
) {
    val initialAnn = remember(block.id) {
        buildAnnotated(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords)
    }
    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(initialAnn, selection = TextRange.Zero)) }
    var appliedMarks by remember(block.id) { mutableStateOf(block.marks) }
    var appliedParams by remember(block.id) {
        mutableStateOf(Triple(colors, indentFirstLineSp, sensitiveWords))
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

    val styleParams = Triple(colors, indentFirstLineSp, sensitiveWords)
    LaunchedEffect(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords) {
        if (tfv.text != block.text || appliedMarks != block.marks || appliedParams != styleParams) {
            val ann = buildAnnotated(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords)
            val s = tfv.selection.start.coerceIn(0, block.text.length)
            val e = tfv.selection.end.coerceIn(0, block.text.length)
            tfv = tfv.copy(annotatedString = ann, selection = TextRange(s, e))
            appliedMarks = block.marks
            appliedParams = styleParams
        }
    }

    if (readOnly && onRequestEdit != null) {
        var previewLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
        val previewAnn = remember(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords) {
            buildAnnotated(block.text, block.marks, colors, indentFirstLineSp, sensitiveWords)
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
            if (state.activeId != block.id) state.clearPendingStyle()
            state.activeId = block.id
            val newText = nv.text
            if (newText == block.text) {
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
            val isParagraph = block.kind == BlockKind.PARAGRAPH
            val blankSepIdx = if (insertedNl >= 0 && isParagraph) {
                val searchFrom = (insertedNl - 1).coerceAtLeast(0)
                usingText.indexOf("\n\n", searchFrom)
            } else {
                -1
            }
            val splitIdx = when {
                insertedNl < 0 -> -1
                isParagraph -> blankSepIdx
                else -> insertedNl
            }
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
                val removeLen = if (isParagraph) 2 else 1
                val leftText = usingText.substring(0, splitIdx)
                val rightText = usingText.substring(splitIdx + removeLen)
                val leftMarks = clipShiftMarks(newMarks, 0, splitIdx, 0)
                val rightMarks = clipShiftMarks(newMarks, splitIdx + removeLen, usingText.length, -(splitIdx + removeLen))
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
                tfv = TextFieldValue(buildAnnotated(leftText, leftMarks, colors, indentFirstLineSp, sensitiveWords), selection = TextRange(leftText.length.coerceIn(0, leftText.length)))
                return@BasicTextField
            }
            val updated = block.copy(text = usingText, marks = newMarks)
            appliedMarks = newMarks
            state.updateBlock(updated)
            state.selection = usingSelection
            tfv = if (usingText == newText && usingSelection == nv.selection) {
                nv.copy(annotatedString = buildAnnotated(newText, newMarks, colors, indentFirstLineSp, sensitiveWords))
            } else {
                TextFieldValue(buildAnnotated(usingText, newMarks, colors, indentFirstLineSp, sensitiveWords), selection = usingSelection)
            }
        },
        readOnly = readOnly,
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.accent),
        modifier = modifier
            .focusRequester(focusRequester)
            .bringIntoViewRequester(bring)
            .onFocusChanged {
                if (it.isFocused) {
                    if (state.activeId != block.id) state.clearPendingStyle()
                    state.activeId = block.id
                    state.selection = tfv.selection
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || readOnly || state.activeId != block.id) {
                    return@onPreviewKeyEvent false
                }
                if (ev.nativeKeyEvent.isShiftPressed) return@onPreviewKeyEvent false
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
