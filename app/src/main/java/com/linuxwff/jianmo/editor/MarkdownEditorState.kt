package com.linuxwff.jianmo.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange

enum class InlineStyle { BOLD, ITALIC, STRIKE, CODE }

fun adjustMarksOnEdit(oldText: String, oldMarks: List<Mark>, newText: String): List<Mark> {
    val oldLen = oldText.length
    val newLen = newText.length
    if (oldText == newText) return oldMarks
    val minLen = minOf(oldLen, newLen)
    var prefix = 0
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
    val maxSuffix = minOf(oldLen - prefix, newLen - prefix)
    var suffix = 0
    while (suffix < maxSuffix && oldText[oldLen - 1 - suffix] == newText[newLen - 1 - suffix]) suffix++
    val delStart = prefix
    val delEnd = oldLen - suffix

    fun mapPos(pos: Int): Int = when {
        pos <= delStart -> pos
        pos >= delEnd -> pos + (newLen - oldLen)
        else -> delStart
    }

    val out = mutableListOf<Mark>()
    for (m in oldMarks) {
        val ns = mapPos(m.start.coerceIn(0, oldLen)).coerceIn(0, newLen)
        val ne = mapPos(m.end.coerceIn(0, oldLen)).coerceIn(0, newLen)
        if (ne > ns) out.add(m.copy(start = ns, end = ne))
    }
    return mergeMarks(out)
}

fun clipShiftMarks(marks: List<Mark>, from: Int, to: Int, shift: Int): List<Mark> {
    val out = mutableListOf<Mark>()
    for (m in marks) {
        val s = maxOf(m.start, from)
        val e = minOf(m.end, to)
        if (e > s) out.add(m.copy(start = s - from + shift, end = e - from + shift))
    }
    return mergeMarks(out)
}

fun mergeMarks(marks: List<Mark>): List<Mark> {
    if (marks.size <= 1) return marks
    val sorted = marks.sortedBy { it.start }
    val out = mutableListOf<Mark>()
    for (m in sorted) {
        if (m.end <= m.start) continue
        val last = out.lastOrNull()
        if (last != null && last.end == m.start && last.bold == m.bold && last.italic == m.italic &&
            last.strike == m.strike && last.code == m.code && last.link == m.link
        ) {
            out[out.size - 1] = last.copy(end = m.end)
        } else {
            out.add(m)
        }
    }
    return out
}

private fun markFlag(m: Mark, style: InlineStyle): Boolean = when (style) {
    InlineStyle.BOLD -> m.bold
    InlineStyle.ITALIC -> m.italic
    InlineStyle.STRIKE -> m.strike
    InlineStyle.CODE -> m.code
}

private fun setFlag(m: Mark, style: InlineStyle, value: Boolean): Mark = when (style) {
    InlineStyle.BOLD -> m.copy(bold = value)
    InlineStyle.ITALIC -> m.copy(italic = value)
    InlineStyle.STRIKE -> m.copy(strike = value)
    InlineStyle.CODE -> m.copy(code = value)
}

private fun hasAnyStyle(m: Mark): Boolean = m.bold || m.italic || m.strike || m.code || m.link != null

data class TableCursor(val blockId: String, val row: Int, val col: Int)

data class PendingStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
) {
    fun isEmpty(): Boolean = !bold && !italic && !strike && !code
}

data class DocSelection(
    val anchorBlockId: String,
    val anchorOffset: Int,
    val focusBlockId: String,
    val focusOffset: Int,
)

class MarkdownEditorState(initial: List<MdBlock>) {
    val blocks = mutableStateListOf<MdBlock>().also { it.addAll(if (initial.isEmpty()) listOf(MdBlock()) else initial) }
    var version by mutableIntStateOf(0)
    var activeId by mutableStateOf<String?>(null)
    var selection by mutableStateOf(TextRange.Zero)
    var requestFocusId by mutableStateOf<String?>(null)
    var tableCursor by mutableStateOf<TableCursor?>(null)
    var pendingStyle by mutableStateOf(PendingStyle())
    var docSelection by mutableStateOf<DocSelection?>(null)
    var docSelecting by mutableStateOf(false)

    private val undoStack = ArrayDeque<List<MdBlock>>()
    private val redoStack = ArrayDeque<List<MdBlock>>()
    private var lastPushAt = 0L
    private var lastPushBlockId: String? = null

    private fun pushUndo(blockId: String?, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && blockId != null && blockId == lastPushBlockId && now - lastPushAt < 800) {
            lastPushAt = now
            return
        }
        undoStack.addLast(blocks.toList())
        if (undoStack.size > 80) undoStack.removeFirst()
        redoStack.clear()
        lastPushBlockId = blockId
        lastPushAt = now
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(blocks.toList())
        blocks.clear(); blocks.addAll(prev)
        version++
        lastPushBlockId = null
        docSelection = null
        docSelecting = false
        ensureActive()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(blocks.toList())
        blocks.clear(); blocks.addAll(next)
        version++
        lastPushBlockId = null
        docSelection = null
        docSelecting = false
        ensureActive()
    }

    private fun ensureActive() {
        if (activeId == null || blocks.none { it.id == activeId }) {
            activeId = blocks.firstOrNull()?.id
        }
    }

    fun activeBlock(): MdBlock? = activeId?.let { id -> blocks.firstOrNull { it.id == id } }

    fun updateBlock(block: MdBlock, forceUndo: Boolean = false) {
        val idx = blocks.indexOfFirst { it.id == block.id }
        if (idx < 0) return
        if (blocks[idx] == block) return
        pushUndo(block.id, forceUndo)
        blocks[idx] = block
        version++
    }

    fun replaceAndInsertAfter(id: String, updated: MdBlock, after: MdBlock) {
        pushUndo(null, true)
        val idx = blocks.indexOfFirst { it.id == id }
        if (idx < 0) return
        blocks[idx] = updated
        blocks.add(idx + 1, after)
        version++
        activeId = after.id
        if (after.isTextual) requestFocusId = after.id
        selection = TextRange.Zero
    }

    fun insertAfterActive(block: MdBlock) {
        pushUndo(null, true)
        val idx = blocks.indexOfFirst { it.id == activeId }
        if (idx >= 0) blocks.add(idx + 1, block) else blocks.add(block)
        version++
        activeId = block.id
        if (block.isTextual) requestFocusId = block.id
        selection = TextRange.Zero
    }

    fun addParagraphAtEnd() {
        val p = MdBlock()
        pushUndo(null, true)
        blocks.add(p)
        version++
        activeId = p.id
        requestFocusId = p.id
        selection = TextRange.Zero
    }

    fun removeBlock(id: String) {
        val idx = blocks.indexOfFirst { it.id == id }
        if (idx < 0) return
        pushUndo(null, true)
        blocks.removeAt(idx)
        if (tableCursor?.blockId == id) tableCursor = null
        if (blocks.isEmpty()) blocks.add(MdBlock())
        version++
        val prev = if (idx > 0) blocks.getOrNull(idx - 1) else blocks.firstOrNull()
        activeId = prev?.id
        if (prev != null && prev.isTextual) {
            selection = TextRange(if (idx > 0) prev.text.length else 0)
            requestFocusId = prev.id
        } else {
            selection = TextRange.Zero
        }
    }

    private fun applyBlockKind(b: MdBlock, kind: BlockKind, level: Int = 1): MdBlock = when (kind) {
        BlockKind.HEADING -> b.copy(kind = BlockKind.HEADING, level = level.coerceIn(1, 6), indent = 0, checked = false)
        BlockKind.BULLET, BlockKind.ORDERED, BlockKind.TASK, BlockKind.QUOTE -> {
            if (b.kind == kind && (kind == BlockKind.BULLET || kind == BlockKind.ORDERED || kind == BlockKind.TASK || kind == BlockKind.QUOTE)) {
                b.copy(kind = BlockKind.PARAGRAPH, indent = 0, checked = false)
            } else {
                b.copy(kind = kind, indent = b.indent, checked = false)
            }
        }
        BlockKind.CODE -> b.copy(kind = BlockKind.CODE, marks = emptyList())
        BlockKind.PARAGRAPH -> b.copy(kind = BlockKind.PARAGRAPH, indent = 0, checked = false)
        else -> b
    }

    fun setBlockKind(kind: BlockKind, level: Int = 1) {
        val b = activeBlock() ?: return
        if (b.kind == BlockKind.PARAGRAPH && kind != BlockKind.PARAGRAPH && b.text.contains("\n\n")) {
            splitParagraphAndSetKind(b, kind, level)
            return
        }
        val new = applyBlockKind(b, kind, level)
        if (new != b) {
            updateBlock(new, forceUndo = true)
            requestFocusId = b.id
        }
    }

    private fun splitParagraphAndSetKind(b: MdBlock, kind: BlockKind, level: Int) {
        val text = b.text
        val caret = selection.min.coerceIn(0, text.length)
        val prevSep = if (caret > 0) text.lastIndexOf("\n\n", caret - 1) else -1
        val start = if (prevSep >= 0 && prevSep + 2 <= caret) prevSep + 2 else 0
        val nextSep = text.indexOf("\n\n", caret)
        val end = if (nextSep >= 0) nextSep else text.length
        if (start > end) return
        val prefixEnd = if (start >= 2) start - 2 else 0
        val prefixText = if (start >= 2) text.substring(0, prefixEnd) else ""
        val curText = text.substring(start, end)
        val suffixStart = if (end + 2 <= text.length) end + 2 else text.length
        val suffixText = if (end + 2 <= text.length) text.substring(suffixStart) else ""
        val prefixMarks = if (prefixText.isNotEmpty()) clipShiftMarks(b.marks, 0, prefixEnd, 0) else emptyList()
        val curMarks = if (curText.isNotEmpty()) clipShiftMarks(b.marks, start, end, 0) else emptyList()
        val suffixMarks = if (suffixText.isNotEmpty()) clipShiftMarks(b.marks, suffixStart, text.length, 0) else emptyList()
        val currentBase = b.copy(text = curText, marks = curMarks, kind = BlockKind.PARAGRAPH, level = 1, indent = 0, checked = false)
        val current = applyBlockKind(currentBase, kind, level)
        val idx = blocks.indexOfFirst { it.id == b.id }
        if (idx < 0) return
        pushUndo(null, true)
        val replacements = ArrayList<MdBlock>(3)
        if (prefixText.isNotEmpty()) replacements.add(MdBlock(kind = BlockKind.PARAGRAPH, text = prefixText, marks = prefixMarks))
        replacements.add(current)
        if (suffixText.isNotEmpty()) replacements.add(MdBlock(kind = BlockKind.PARAGRAPH, text = suffixText, marks = suffixMarks))
        blocks.removeAt(idx)
        replacements.forEachIndexed { offset, item -> blocks.add(idx + offset, item) }
        if (tableCursor?.blockId == b.id) tableCursor = null
        version++
        activeId = current.id
        selection = TextRange((caret - start).coerceIn(0, current.text.length))
        requestFocusId = current.id
        pendingStyle = PendingStyle()
    }

    fun toggleTaskChecked(id: String) {
        val b = blocks.firstOrNull { it.id == id } ?: return
        updateBlock(b.copy(checked = !b.checked), forceUndo = true)
    }

    private fun adjacentTextualIndex(from: Int, step: Int): Int {
        var i = from + step
        while (i in blocks.indices) {
            if (blocks[i].isTextual) return i
            i += step
        }
        return -1
    }

    fun moveCursorHorizontal(delta: Int): Boolean {
        val idx = blocks.indexOfFirst { it.id == activeId }
        if (idx < 0) return false
        val b = blocks[idx]
        if (!b.isTextual) return false
        val sel = selection
        if (!sel.collapsed) {
            selection = TextRange((if (delta < 0) sel.min else sel.max).coerceIn(0, b.text.length))
            return true
        }
        val target = sel.min.coerceIn(0, b.text.length) + delta
        if (target in 0..b.text.length) {
            selection = TextRange(target)
            return true
        }
        val targetIdx = adjacentTextualIndex(idx, if (delta < 0) -1 else 1)
        if (targetIdx < 0) return false
        val tb = blocks[targetIdx]
        activeId = tb.id
        requestFocusId = tb.id
        selection = TextRange(if (delta < 0) tb.text.length else 0)
        return true
    }

    fun moveCursorVertical(delta: Int): Boolean {
        val idx = blocks.indexOfFirst { it.id == activeId }
        if (idx < 0) return false
        val b = blocks[idx]
        if (!b.isTextual) return false
        val sel = selection
        if (!sel.collapsed) {
            selection = TextRange((if (delta < 0) sel.min else sel.max).coerceIn(0, b.text.length))
            return true
        }
        val pos = sel.min.coerceIn(0, b.text.length)
        val moved = MarkdownTools.moveCursorVertical(b.text, pos, delta)
        if (moved != pos) {
            selection = TextRange(moved)
            return true
        }
        val targetIdx = adjacentTextualIndex(idx, if (delta < 0) -1 else 1)
        if (targetIdx < 0) return false
        val tb = blocks[targetIdx]
        val lineStart = if (pos == 0) 0 else b.text.lastIndexOf('\n', (pos - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val col = (pos - lineStart).coerceAtLeast(0)
        val targetPos = if (delta < 0) {
            val lastLineStart = tb.text.lastIndexOf('\n') + 1
            (lastLineStart + col).coerceIn(lastLineStart, tb.text.length)
        } else {
            val firstLineEnd = tb.text.indexOf('\n').let { if (it < 0) tb.text.length else it }
            col.coerceIn(0, firstLineEnd)
        }
        activeId = tb.id
        requestFocusId = tb.id
        selection = TextRange(targetPos)
        return true
    }

    fun mergeWithPrevious(blockId: String): Boolean {
        val idx = blocks.indexOfFirst { it.id == blockId }
        if (idx <= 0) return false
        val cur = blocks[idx]
        val prev = blocks[idx - 1]
        if (!cur.isTextual || !prev.isTextual) return false
        val offset = prev.text.length
        val mergedLen = offset + cur.text.length
        val shifted = cur.marks.map { m ->
            m.copy(
                start = (m.start + offset).coerceIn(0, mergedLen),
                end = (m.end + offset).coerceIn(0, mergedLen),
            )
        }
        pushUndo(null, true)
        blocks[idx - 1] = prev.copy(text = prev.text + cur.text, marks = mergeMarks(prev.marks + shifted))
        blocks.removeAt(idx)
        if (tableCursor?.blockId == blockId) tableCursor = null
        version++
        activeId = prev.id
        selection = TextRange(offset.coerceIn(0, blocks[idx - 1].text.length))
        requestFocusId = prev.id
        return true
    }

    fun mergeWithNext(blockId: String): Boolean {
        val idx = blocks.indexOfFirst { it.id == blockId }
        if (idx < 0 || idx + 1 >= blocks.size) return false
        val cur = blocks[idx]
        val next = blocks[idx + 1]
        if (!cur.isTextual || !next.isTextual) return false
        val offset = cur.text.length
        val mergedLen = offset + next.text.length
        val shifted = next.marks.map { m ->
            m.copy(
                start = (m.start + offset).coerceIn(0, mergedLen),
                end = (m.end + offset).coerceIn(0, mergedLen),
            )
        }
        pushUndo(null, true)
        blocks[idx] = cur.copy(text = cur.text + next.text, marks = mergeMarks(cur.marks + shifted))
        blocks.removeAt(idx + 1)
        if (tableCursor?.blockId == next.id) tableCursor = null
        version++
        activeId = cur.id
        selection = TextRange(offset.coerceIn(0, blocks[idx].text.length))
        requestFocusId = cur.id
        return true
    }

    private fun blockSelectionText(b: MdBlock): String = when (b.kind) {
        BlockKind.IMAGE, BlockKind.DIVIDER -> ""
        BlockKind.TABLE -> b.rows.joinToString("\n") { it.joinToString("\t") }
        else -> b.text
    }

    private data class DocRange(
        val startIdx: Int,
        val startOff: Int,
        val endIdx: Int,
        val endOff: Int,
    )

    private fun normalizedDocRange(sel: DocSelection): DocRange? {
        val ai = blocks.indexOfFirst { it.id == sel.anchorBlockId }
        val fi = blocks.indexOfFirst { it.id == sel.focusBlockId }
        if (ai < 0 || fi < 0) return null
        val forward = ai < fi || (ai == fi && sel.anchorOffset <= sel.focusOffset)
        val startIdx = if (forward) ai else fi
        val startOff = if (forward) sel.anchorOffset else sel.focusOffset
        val endIdx = if (forward) fi else ai
        val endOff = if (forward) sel.focusOffset else sel.anchorOffset
        return DocRange(startIdx, startOff, endIdx, endOff)
    }

    fun isDocSelectionCollapsed(): Boolean {
        val sel = docSelection ?: return true
        return sel.anchorBlockId == sel.focusBlockId && sel.anchorOffset == sel.focusOffset
    }

    fun beginDocSelection(blockId: String, offset: Int) {
        val idx = blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        val b = blocks[idx]
        if (!b.isTextual) return
        val pos = offset.coerceIn(0, b.text.length)
        docSelection = DocSelection(blockId, pos, blockId, pos)
        docSelecting = true
        activeId = blockId
        selection = TextRange(pos)
    }

    fun updateDocSelectionFocus(blockId: String, offset: Int) {
        val cur = docSelection ?: return
        val idx = blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        val b = blocks[idx]
        if (!b.isTextual) return
        val pos = offset.coerceIn(0, b.text.length)
        if (cur.focusBlockId == blockId && cur.focusOffset == pos) return
        docSelection = cur.copy(focusBlockId = blockId, focusOffset = pos)
    }

    fun finishDocSelection() {
        docSelecting = false
        val cur = docSelection ?: return
        if (cur.anchorBlockId == cur.focusBlockId && cur.anchorOffset == cur.focusOffset) {
            docSelection = null
            val b = blocks.firstOrNull { it.id == cur.anchorBlockId }
            if (b != null) {
                activeId = b.id
                selection = TextRange(cur.anchorOffset.coerceIn(0, b.text.length))
            }
            return
        }
        val anchor = blocks.firstOrNull { it.id == cur.anchorBlockId }
        if (anchor != null && anchor.isTextual) {
            activeId = cur.anchorBlockId
            selection = TextRange(cur.anchorOffset.coerceIn(0, anchor.text.length))
        }
    }

    fun cancelDocSelection() {
        val cur = docSelection
        docSelection = null
        docSelecting = false
        if (cur != null) {
            val b = blocks.firstOrNull { it.id == cur.anchorBlockId }
            if (b != null) {
                activeId = b.id
                selection = TextRange(cur.anchorOffset.coerceIn(0, b.text.length))
            }
        }
    }

    fun clearDocSelection() {
        docSelection = null
        docSelecting = false
    }

    fun docSelectionRangeFor(blockId: String): IntRange? {
        val sel = docSelection ?: return null
        val range = normalizedDocRange(sel) ?: return null
        val idx = blocks.indexOfFirst { it.id == blockId }
        if (idx < range.startIdx || idx > range.endIdx) return null
        val b = blocks[idx]
        val text = blockSelectionText(b)
        if (text.isEmpty()) return null
        val s = if (idx == range.startIdx) range.startOff.coerceIn(0, text.length) else 0
        val e = if (idx == range.endIdx) range.endOff.coerceIn(0, text.length) else text.length
        if (e <= s) return null
        return s..(e - 1)
    }

    fun selectedText(): String {
        val sel = docSelection ?: return ""
        val range = normalizedDocRange(sel) ?: return ""
        val parts = ArrayList<String>()
        for (i in range.startIdx..range.endIdx) {
            val b = blocks[i]
            val text = blockSelectionText(b)
            val s = if (i == range.startIdx) range.startOff.coerceIn(0, text.length) else 0
            val e = if (i == range.endIdx) range.endOff.coerceIn(0, text.length) else text.length
            if (e > s) parts.add(text.substring(s, e)) else if (i in (range.startIdx + 1) until range.endIdx) parts.add("")
        }
        return parts.joinToString("\n\n")
    }

    fun replaceDocSelectionWith(replacement: String) {
        val sel = docSelection ?: return
        val range = normalizedDocRange(sel) ?: return
        val startB = blocks.getOrNull(range.startIdx) ?: return
        val endB = blocks.getOrNull(range.endIdx) ?: return
        if (range.startIdx == range.endIdx) {
            val b = startB
            if (!b.isTextual) return
            val s = range.startOff.coerceIn(0, b.text.length)
            val e = range.endOff.coerceIn(s, b.text.length)
            val newText = b.text.substring(0, s) + replacement + b.text.substring(e)
            val newMarks = adjustMarksOnEdit(b.text, b.marks, newText)
            pushUndo(null, true)
            blocks[range.startIdx] = b.copy(text = newText, marks = newMarks)
            version++
            docSelection = null
            docSelecting = false
            activeId = b.id
            selection = TextRange((s + replacement.length).coerceIn(0, newText.length))
            requestFocusId = b.id
            return
        }
        if (!startB.isTextual || !endB.isTextual) return
        val s = range.startOff.coerceIn(0, startB.text.length)
        val e = range.endOff.coerceIn(0, endB.text.length)
        val prefix = startB.text.substring(0, s) + replacement
        val suffix = endB.text.substring(e)
        val newText = prefix + suffix
        val prefixMarks = clipShiftMarks(startB.marks, 0, s, 0)
        val suffixMarks = clipShiftMarks(endB.marks, e, endB.text.length, prefix.length)
        val newMarks = mergeMarks(prefixMarks + suffixMarks)
        pushUndo(null, true)
        val newBlock = startB.copy(text = newText, marks = newMarks)
        blocks[range.startIdx] = newBlock
        for (i in range.endIdx downTo range.startIdx + 1) {
            val removed = blocks.removeAt(i)
            if (tableCursor?.blockId == removed.id) tableCursor = null
        }
        version++
        docSelection = null
        docSelecting = false
        activeId = newBlock.id
        selection = TextRange((s + replacement.length).coerceIn(0, newText.length))
        requestFocusId = newBlock.id
    }

    private fun selectionRange(block: MdBlock): IntRange? {
        val s = selection.min.coerceIn(0, block.text.length)
        val e = selection.max.coerceIn(0, block.text.length)
        if (s >= e) return null
        return s until e
    }

    private fun isStyleCovered(block: MdBlock, style: InlineStyle, range: IntRange): Boolean {
        var k = range.first
        while (k <= range.last) {
            val m = block.marks.firstOrNull { it.start <= k && it.end > k }
            if (m == null || !markFlag(m, style)) return false
            k = m.end
        }
        return true
    }

    private fun modifyMarks(block: MdBlock, from: Int, to: Int, transform: (Mark) -> Mark?): List<Mark> {
        val n = block.text.length
        val bounds = sortedSetOf(from.coerceIn(0, n), to.coerceIn(0, n))
        for (m in block.marks) {
            if (m.start in 0..n) bounds.add(m.start)
            if (m.end in 0..n) bounds.add(m.end)
        }
        val sorted = bounds.toList()
        val out = mutableListOf<Mark>()
        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (b <= a) continue
            val cur = block.marks.firstOrNull { it.start <= a && it.end >= b }
            val base = (cur ?: Mark(a, b)).copy(start = a, end = b)
            val inside = a >= from && b <= to
            val next = if (inside) transform(base) else base
            if (next != null && hasAnyStyle(next)) out.add(next)
        }
        return mergeMarks(out)
    }

    private fun wordRangeAt(text: String, caret: Int): IntRange? {
        if (text.isEmpty()) return null
        fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'
        val pos = caret.coerceIn(0, text.length)
        var start = pos
        if (start > 0 && isWordChar(text[start - 1])) start--
        while (start > 0 && isWordChar(text[start - 1])) start--
        var end = pos
        while (end < text.length && isWordChar(text[end])) end++
        if (end <= start) return null
        return start until end
    }

    private fun togglePending(style: InlineStyle) {
        pendingStyle = when (style) {
            InlineStyle.BOLD -> pendingStyle.copy(bold = !pendingStyle.bold)
            InlineStyle.ITALIC -> pendingStyle.copy(italic = !pendingStyle.italic)
            InlineStyle.STRIKE -> pendingStyle.copy(strike = !pendingStyle.strike)
            InlineStyle.CODE -> pendingStyle.copy(code = !pendingStyle.code)
        }
    }

    private fun pendingFlag(style: InlineStyle): Boolean = when (style) {
        InlineStyle.BOLD -> pendingStyle.bold
        InlineStyle.ITALIC -> pendingStyle.italic
        InlineStyle.STRIKE -> pendingStyle.strike
        InlineStyle.CODE -> pendingStyle.code
    }

    fun clearPendingStyle() {
        if (!pendingStyle.isEmpty()) pendingStyle = PendingStyle()
    }

    fun toggleInline(style: InlineStyle) {
        val b = activeBlock() ?: return
        if (!b.isTextual) return
        val range = selectionRange(b)
        if (range != null) {
            val active = isStyleCovered(b, style, range)
            val marks = modifyMarks(b, range.first, range.last + 1) { m -> setFlag(m, style, !active) }
            updateBlock(b.copy(marks = marks), forceUndo = true)
            pendingStyle = PendingStyle()
            requestFocusId = b.id
            return
        }
        val caret = selection.min.coerceIn(0, b.text.length)
        val word = wordRangeAt(b.text, caret)
        if (word != null) {
            val active = isStyleCovered(b, style, word)
            val marks = modifyMarks(b, word.first, word.last + 1) { m -> setFlag(m, style, !active) }
            updateBlock(b.copy(marks = marks), forceUndo = true)
            pendingStyle = PendingStyle()
        } else {
            togglePending(style)
        }
        requestFocusId = b.id
    }

    fun marksAfterEdit(block: MdBlock, newText: String): List<Mark> {
        val adjusted = adjustMarksOnEdit(block.text, block.marks, newText)
        val p = pendingStyle
        if (p.isEmpty() || newText.length <= block.text.length) return adjusted
        val old = block.text
        val minLen = minOf(old.length, newText.length)
        var prefix = 0
        while (prefix < minLen && old[prefix] == newText[prefix]) prefix++
        var suffix = 0
        while (suffix < minLen - prefix && old[old.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
        val from = prefix.coerceIn(0, newText.length)
        val to = (newText.length - suffix).coerceIn(from, newText.length)
        if (to <= from) return adjusted
        val tmp = block.copy(text = newText, marks = adjusted)
        return modifyMarks(tmp, from, to) { m ->
            m.copy(
                bold = m.bold || p.bold,
                italic = m.italic || p.italic,
                strike = m.strike || p.strike,
                code = m.code || p.code,
            )
        }
    }

    fun insertTextAtCursor(snippet: String): Boolean {
        val b = activeBlock() ?: return false
        if (!b.isTextual) return false
        val n = b.text.length
        val (newText, newCursor) = MarkdownTools.insertAtCursor(b.text, selection.min, selection.max, snippet)
        val newMarks = adjustMarksOnEdit(b.text, b.marks, newText)
        updateBlock(b.copy(text = newText, marks = newMarks), forceUndo = true)
        selection = TextRange(newCursor.coerceIn(0, newText.length))
        requestFocusId = b.id
        return true
    }

    fun applyLink(url: String) {
        val b = activeBlock() ?: return
        if (!b.isTextual) return
        val range = selectionRange(b) ?: return
        val clean = url.trim()
        val marks = modifyMarks(b, range.first, range.last + 1) { m -> m.copy(link = clean.ifEmpty { null }) }
        updateBlock(b.copy(marks = marks), forceUndo = true)
        pendingStyle = PendingStyle()
        requestFocusId = b.id
    }

    fun insertTextWithLink(text: String, url: String) {
        val b = activeBlock() ?: return
        if (!b.isTextual) return
        if (b.text.isEmpty() && text.isNotEmpty()) {
            val mark = Mark(0, text.length, link = url.ifEmpty { null })
            updateBlock(b.copy(text = text, marks = if (url.isNotEmpty()) listOf(mark) else emptyList()), forceUndo = true)
            selection = TextRange(text.length)
            requestFocusId = b.id
            return
        }
        val range = selectionRange(b)
        if (range != null) {
            applyLink(url)
            return
        }
        if (text.isEmpty()) return
        val s = selection.min.coerceIn(0, b.text.length)
        val e = selection.max.coerceIn(0, b.text.length)
        val newText = b.text.substring(0, s) + text + b.text.substring(e)
        val adjusted = adjustMarksOnEdit(b.text, b.marks, newText)
        val withLink = modifyMarks(b.copy(text = newText, marks = adjusted), s, s + text.length) { m ->
            m.copy(link = url.ifEmpty { null })
        }
        updateBlock(b.copy(text = newText, marks = withLink), forceUndo = true)
        selection = TextRange(s + text.length)
        requestFocusId = b.id
    }

    fun removeLink() {
        val b = activeBlock() ?: return
        if (!b.isTextual) return
        val marks = b.marks.map { it.copy(link = null) }
        updateBlock(b.copy(marks = marks), forceUndo = true)
    }

    fun clearAllMarks() {
        val b = activeBlock() ?: return
        if (!b.isTextual) return
        updateBlock(b.copy(marks = emptyList()), forceUndo = true)
    }

    fun isStyleActive(style: InlineStyle): Boolean {
        val b = activeBlock() ?: return false
        if (!b.isTextual) return false
        if (selection.collapsed) {
            if (pendingFlag(style)) return true
            val s = selection.min.coerceIn(0, b.text.length)
            val k = if (s < b.text.length) s else s - 1
            if (k < 0) return false
            val m = b.marks.firstOrNull { it.start <= k && it.end > k } ?: return false
            return markFlag(m, style)
        }
        val s = selection.min.coerceIn(0, b.text.length)
        val e = selection.max.coerceIn(0, b.text.length)
        return s < e && isStyleCovered(b, style, s until e)
    }

    fun isLinkActive(): Boolean {
        val b = activeBlock() ?: return false
        val s = selection.min.coerceIn(0, b.text.length)
        return b.marks.any { it.link != null && it.start <= s && it.end > s }
    }

    fun updateTableCell(blockId: String, row: Int, col: Int, value: String) {
        val idx = blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        val b = blocks[idx]
        val rows = b.rows.mapIndexed { ri, cells ->
            if (ri != row) cells else cells.mapIndexed { ci, cell -> if (ci == col) value else cell }
        }.toMutableList()
        if (rows.isEmpty()) return
        val maxCols = rows.maxOf { it.size }.coerceAtLeast(col + 1)
        val normalized = rows.map { if (it.size < maxCols) it + List(maxCols - it.size) { "" } else it }
        val newBlock = b.copy(rows = normalized)
        blocks[idx] = newBlock
        tableCursor = TableCursor(blockId, row, col)
        version++
    }

    fun focusTableCell(blockId: String, row: Int, col: Int) {
        tableCursor = TableCursor(blockId, row, col)
        activeId = blockId
    }

    private fun tableRows(b: MdBlock): List<List<String>> {
        val rows = if (b.rows.isEmpty()) listOf(listOf("", "")) else b.rows
        val cols = rows.maxOf { it.size }.coerceAtLeast(1)
        return rows.map { if (it.size < cols) it + List(cols - it.size) { "" } else it }
    }

    fun insertTableRow(blockId: String, anchorRow: Int, above: Boolean) {
        val b = blocks.firstOrNull { it.id == blockId } ?: return
        val rows = tableRows(b)
        val cols = rows.first().size
        val at = (if (above) anchorRow else anchorRow + 1).coerceIn(0, rows.size)
        val newRows = rows.toMutableList()
        newRows.add(at, List(cols) { "" })
        updateBlock(b.copy(rows = newRows), forceUndo = true)
        tableCursor = TableCursor(blockId, at, (tableCursor?.col ?: 0).coerceIn(0, cols - 1))
    }

    fun deleteTableRow(blockId: String, anchorRow: Int) {
        val b = blocks.firstOrNull { it.id == blockId } ?: return
        val rows = tableRows(b)
        if (rows.size <= 1) return
        val at = anchorRow.coerceIn(0, rows.size - 1)
        val newRows = rows.toMutableList()
        newRows.removeAt(at)
        updateBlock(b.copy(rows = newRows), forceUndo = true)
        tableCursor = TableCursor(blockId, at.coerceAtMost(newRows.size - 1), (tableCursor?.col ?: 0).coerceIn(0, rows.first().size - 1))
    }

    fun insertTableCol(blockId: String, anchorCol: Int, left: Boolean) {
        val b = blocks.firstOrNull { it.id == blockId } ?: return
        val rows = tableRows(b)
        val cols = rows.first().size
        val at = (if (left) anchorCol else anchorCol + 1).coerceIn(0, cols)
        val newRows = rows.map { row ->
            val cells = row.toMutableList()
            cells.add(at, "")
            cells.toList()
        }
        updateBlock(b.copy(rows = newRows), forceUndo = true)
        tableCursor = TableCursor(blockId, (tableCursor?.row ?: 0).coerceIn(0, newRows.size - 1), at)
    }

    fun deleteTableCol(blockId: String, anchorCol: Int) {
        val b = blocks.firstOrNull { it.id == blockId } ?: return
        val rows = tableRows(b)
        val cols = rows.first().size
        if (cols <= 1) return
        val at = anchorCol.coerceIn(0, cols - 1)
        val newRows = rows.map { row -> row.filterIndexed { i, _ -> i != at } }
        updateBlock(b.copy(rows = newRows), forceUndo = true)
        tableCursor = TableCursor(blockId, (tableCursor?.row ?: 0).coerceIn(0, newRows.size - 1), at.coerceAtMost(cols - 2))
    }

    fun toMarkdown(): String = serializeMarkdown(blocks)

    fun plainText(): String = blocksPlainText(blocks)

    fun wordCount(): Int = plainText().count { !it.isWhitespace() }
}
