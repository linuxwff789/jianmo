package com.linuxwff.jianmo.editor

import java.util.Locale

object MarkdownTools {
    fun countOccurrences(text: String, query: String): Int {
        if (query.isEmpty()) return 0
        var count = 0
        var index = text.indexOf(query)
        while (index >= 0) {
            count++
            index = text.indexOf(query, index + query.length)
        }
        return count
    }

    fun replaceAll(source: String, query: String, replacement: String): Pair<String, Int> {
        if (query.isEmpty()) return source to 0
        val count = countOccurrences(source, query)
        if (count == 0) return source to 0
        return source.replace(query, replacement) to count
    }

    /**
     * One-tap formatting: normalizes line endings, trims trailing whitespace,
     * collapses multiple blank lines outside fenced code blocks, and strips
     * leading/trailing blank lines. Content inside fenced code blocks is kept verbatim.
     */
    fun formatLayout(source: String): String {
        val lines = source.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val out = ArrayList<String>()
        var inFence = false
        var pendingBlank = false
        for (raw in lines) {
            val trimmedStart = raw.trimStart()
            if (!inFence && trimmedStart.startsWith("```")) {
                if (pendingBlank && out.isNotEmpty()) out.add("")
                pendingBlank = false
                out.add(raw.trimEnd())
                inFence = true
                continue
            }
            if (inFence) {
                val kept = raw.trimEnd()
                if (kept.startsWith("```")) {
                    out.add(kept)
                    inFence = false
                } else {
                    out.add(raw)
                }
                continue
            }
            val line = raw.trimEnd()
            if (line.isEmpty()) {
                pendingBlank = true
                continue
            }
            if (pendingBlank && out.isNotEmpty()) out.add("")
            pendingBlank = false
            out.add(line)
        }
        return out.joinToString("\n")
    }

    fun combineTitleBody(title: String, body: String): String {
        val t = title.trim()
        val b = body.trim()
        return when {
            t.isEmpty() -> b
            b.isEmpty() -> t
            else -> "$t\n\n$b"
        }
    }

    fun formatTimestamp(ts: Long): String =
        java.text.SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(java.util.Date(ts))

    fun insertAtCursor(text: String, start: Int, end: Int, snippet: String): Pair<String, Int> {
        val n = text.length
        val s = minOf(start, end).coerceIn(0, n)
        val e = maxOf(start, end).coerceIn(s, n)
        val updated = text.substring(0, s) + snippet + text.substring(e)
        return updated to (s + snippet.length)
    }

    fun timeText(ts: Long = System.currentTimeMillis()): String =
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(java.util.Date(ts))

    fun dateText(ts: Long = System.currentTimeMillis()): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(java.util.Date(ts))

    fun weekdayText(ts: Long = System.currentTimeMillis()): String =
        java.text.SimpleDateFormat("EEEE", Locale.CHINA).format(java.util.Date(ts))

    fun countWords(text: String, mode: String): Int = when (mode) {
        "all" -> text.length
        "words" -> {
            var count = 0
            var inLatinWord = false
            for (ch in text) {
                val isCjk = ch.code in 0x3400..0x9FFF || ch.code in 0xF900..0xFAFF
                if (isCjk) {
                    count++
                    inLatinWord = false
                } else if (ch.isLetterOrDigit()) {
                    if (!inLatinWord) {
                        count++
                        inLatinWord = true
                    }
                } else {
                    inLatinWord = false
                }
            }
            count
        }
        else -> text.count { !it.isWhitespace() }
    }

    private val OPEN_TO_CLOSE: Map<Char, Char> = mapOf(
        '(' to ')', '[' to ']', '{' to '}', '（' to '）', '【' to '】',
        '「' to '」', '『' to '』', '《' to '》', '“' to '”', '‘' to '’',
        '"' to '"', '\'' to '\'',
    )

    fun autoPairEdit(
        oldText: String,
        newText: String,
        newCursor: Int,
        autoPair: Boolean,
        autoDelete: Boolean,
    ): Pair<String, Int>? {
        if (newText.length == oldText.length + 1 && autoPair) {
            val minLen = minOf(oldText.length, newText.length)
            var p = 0
            while (p < minLen && oldText[p] == newText[p]) p++
            if (p == oldText.length && p < newText.length && newText.substring(p + 1) == oldText.substring(p)) {
                val inserted = newText[p]
                val close = OPEN_TO_CLOSE[inserted] ?: return null
                if (p < oldText.length && oldText[p] == close) return null
                val paired = newText.substring(0, p + 1) + close + newText.substring(p + 1)
                return paired to (p + 1)
            }
        }
        if (newText.length == oldText.length - 1 && autoDelete) {
            val minLen = minOf(oldText.length, newText.length)
            var p = 0
            while (p < minLen && oldText[p] == newText[p]) p++
            if (p < oldText.length && newText.substring(p) == oldText.substring(p + 1)) {
                val deleted = oldText[p]
                val close = OPEN_TO_CLOSE[deleted]
                if (close != null && p + 1 < oldText.length && oldText[p + 1] == close && newCursor == p) {
                    if (p < newText.length && newText[p] == close) {
                        val shortened = newText.substring(0, p) + newText.substring(p + 1)
                        return shortened to p
                    }
                }
            }
        }
        return null
    }

    fun safeFileName(title: String): String {
        val cleaned = title.trim().replace(Regex("[\\\\/:*?\"<>|\\n\\r]+"), "_").trim('_')
        return cleaned.take(40).ifBlank { "未命名" }
    }
    fun parseQuickSnippets(raw: String): List<String> =
        raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    fun dateTimeText(ts: Long = System.currentTimeMillis()): String =
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(ts))

    fun autoBlankLineEdit(oldText: String, newText: String, newCursor: Int): Pair<String, Int>? {
        if (newText.length != oldText.length + 1) return null
        if (newCursor <= 0 || newCursor > newText.length) return null
        if (newText[newCursor - 1] != '\n') return null
        return (newText.substring(0, newCursor) + "\n" + newText.substring(newCursor)) to (newCursor + 1)
    }
    fun wrapSelection(text: String, start: Int, end: Int, open: String, close: String): Pair<String, Int> {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val selected = text.substring(s, e)
        val wrapped = open + selected + close
        val newText = text.substring(0, s) + wrapped + text.substring(e)
        val cursor = if (selected.isEmpty()) s + open.length else s + wrapped.length
        return newText to cursor
    }
    fun normalizePastedText(oldText: String, newText: String): String? {
        if (newText.length <= oldText.length + 8 || !newText.contains("\n\n")) return null
        var p = 0
        while (p < oldText.length && p < newText.length && oldText[p] == newText[p]) p++
        var s = 0
        while (s < oldText.length - p && s < newText.length - p &&
            oldText[oldText.length - 1 - s] == newText[newText.length - 1 - s]
        ) s++
        val inserted = newText.substring(p, newText.length - s)
        if (!inserted.contains("\n")) return null
        val fixed = inserted.replace(Regex("\\n[ \\t]*\\n+"), "\n")
        if (fixed == inserted) return null
        return newText.substring(0, p) + fixed + newText.substring(newText.length - s)
    }
    fun toggleParagraphIndent(text: String, cursor: Int): Pair<String, Int> {
        val pos = cursor.coerceIn(0, text.length)
        val lineStart = if (pos == 0) 0 else text.lastIndexOf('\n', pos - 1).let { if (it < 0) 0 else it + 1 }
        val prefix = "\u3000\u3000"
        return if (text.startsWith(prefix, lineStart)) {
            val newText = text.removeRange(lineStart, lineStart + prefix.length)
            val newPos = (pos - prefix.length).coerceIn(lineStart, newText.length)
            newText to newPos
        } else {
            val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            newText to (pos + prefix.length)
        }
    }

    fun moveParagraphUp(text: String, cursor: Int): Pair<String, Int>? {
        val paras = text.split("\n\n")
        if (paras.size < 2) return null
        val starts = IntArray(paras.size)
        var off = 0
        for (i in paras.indices) {
            starts[i] = off
            off += paras[i].length + 2
        }
        val pos = cursor.coerceIn(0, text.length)
        var idx = paras.indices.lastOrNull { starts[it] <= pos } ?: 0
        if (idx <= 0) return null
        val prev = idx - 1
        val curOffset = pos - starts[idx]
        val swapped = paras.toMutableList()
        val tmp = swapped[prev]; swapped[prev] = swapped[idx]; swapped[idx] = tmp
        val newText = swapped.joinToString("\n\n")
        val prevLen = paras[prev].length
        val curLen = paras[idx].length
        val newStart = starts[prev]
        val newPos = (newStart + curOffset).coerceIn(newStart, newStart + curLen)
        return newText to newPos
    }
    fun moveCursorVertical(text: String, cursor: Int, delta: Int): Int {
        val pos = cursor.coerceIn(0, text.length)
        val lineStart = if (pos == 0) 0 else text.lastIndexOf('\n', pos - 1).let { if (it < 0) 0 else it + 1 }
        val col = pos - lineStart
        val starts = mutableListOf(0)
        for (i in text.indices) if (text[i] == '\n') starts.add(i + 1)
        var line = starts.indexOfLast { it <= pos }.coerceAtLeast(0)
        val target = (line + delta).coerceIn(0, starts.size - 1)
        val ts = starts[target]
        val te = text.indexOf('\n', ts).let { if (it < 0) text.length else it }
        return (ts + col).coerceIn(ts, te)
    }
}
