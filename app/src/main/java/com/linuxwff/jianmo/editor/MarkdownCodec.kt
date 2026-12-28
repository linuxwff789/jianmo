package com.linuxwff.jianmo.editor

import java.util.UUID

enum class BlockKind {
    PARAGRAPH, HEADING, BULLET, ORDERED, TASK, QUOTE, CODE, DIVIDER, IMAGE, TABLE, FORMULA
}

private fun MdBlock.isListKind(): Boolean =
    kind == BlockKind.BULLET || kind == BlockKind.ORDERED || kind == BlockKind.TASK

data class Mark(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val link: String? = null,
)

data class MdBlock(
    val id: String = UUID.randomUUID().toString(),
    val kind: BlockKind = BlockKind.PARAGRAPH,
    val text: String = "",
    val level: Int = 1,
    val indent: Int = 0,
    val checked: Boolean = false,
    val language: String = "",
    val marks: List<Mark> = emptyList(),
    val rows: List<List<String>> = emptyList(),
    val imagePath: String = "",
    val alt: String = "",
) {
    val isTextual: Boolean
        get() = kind == BlockKind.PARAGRAPH || kind == BlockKind.HEADING ||
            kind == BlockKind.BULLET || kind == BlockKind.ORDERED ||
            kind == BlockKind.TASK || kind == BlockKind.QUOTE
}

private class Flags(
    val b: Boolean = false,
    val i: Boolean = false,
    val s: Boolean = false,
    val c: Boolean = false,
)

data class ParsedInline(val text: String, val marks: List<Mark>)

private const val FLAG_BOLD = 1
private const val FLAG_ITALIC = 2
private const val FLAG_STRIKE = 4
private const val FLAG_CODE = 8

private val TABLE_SEPARATOR_RE = Regex("^\\s*\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)+\\|?\\s*$")
private val HEADING_RE = Regex("^(#{1,6})\\s+(.*)$")
private val TASK_RE = Regex("^([ \\t]*)[-*+]\\s+\\[([ xX])\\]\\s+(.*)$")
private val BULLET_RE = Regex("^([ \\t]*)[-*+]\\s+(.*)$")
private val ORDERED_RE = Regex("^([ \\t]*)\\d+\\.\\s+(.*)$")
private val QUOTE_RE = Regex("^\\s*>\\s?(.*)$")
private val IMAGE_RE = Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)\\s*$")

fun parseInline(raw: String): ParsedInline {
    if (raw.isEmpty()) return ParsedInline("", emptyList())
    val out = StringBuilder()
    val flagsList = ArrayList<Int>()
    val linkList = ArrayList<String?>()

    fun appendChar(c: Char, flags: Int, link: String?) {
        out.append(c)
        flagsList.add(flags)
        linkList.add(link)
    }

    fun appendText(text: String, flags: Int, link: String?) {
        for (ch in text) appendChar(ch, flags, link)
    }

    fun parseRange(s: Int, e: Int, flags: Int, link: String?) {
        var i = s
        while (i < e) {
            val c = raw[i]
            if (c == '\\' && i + 1 < e) {
                appendChar(raw[i + 1], flags, link)
                i += 2
                continue
            }
            if (c == '`') {
                var j = i + 1
                while (j < e && raw[j] != '`') j++
                if (j < e) {
                    appendText(raw.substring(i + 1, j), flags or FLAG_CODE, link)
                    i = j + 1
                    continue
                }
            }
            if (c == '[') {
                val close = raw.indexOf("](", i + 1)
                if (close in (i + 1) until e) {
                    val end = raw.indexOf(')', close + 2)
                    if (end in (close + 2) until e) {
                        val url = raw.substring(close + 2, end).trim()
                        parseRange(i + 1, close, flags, url)
                        i = end + 1
                        continue
                    }
                }
            }
            if (raw.startsWith("***", i)) {
                val j = raw.indexOf("***", i + 3)
                if (j in (i + 3) until e) {
                    parseRange(i + 3, j, flags or FLAG_BOLD or FLAG_ITALIC, link)
                    i = j + 3
                    continue
                }
            }
            if (raw.startsWith("**", i)) {
                val j = raw.indexOf("**", i + 2)
                if (j in (i + 2) until e) {
                    parseRange(i + 2, j, flags or FLAG_BOLD, link)
                    i = j + 2
                    continue
                }
            }
            if (raw.startsWith("~~", i)) {
                val j = raw.indexOf("~~", i + 2)
                if (j in (i + 2) until e) {
                    parseRange(i + 2, j, flags or FLAG_STRIKE, link)
                    i = j + 2
                    continue
                }
            }
            if (c == '*' && (i + 1 >= e || raw[i + 1] != '*')) {
                var j = i + 1
                var close = -1
                while (j < e) {
                    if (raw[j] == '\\' && j + 1 < e) {
                        j += 2
                        continue
                    }
                    if (raw[j] == '*') {
                        val prevStar = j > i + 1 && raw[j - 1] == '*'
                        val nextStar = j + 1 < e && raw[j + 1] == '*'
                        if (!prevStar && !nextStar) {
                            close = j
                            break
                        }
                    }
                    j++
                }
                if (close in (i + 1) until e) {
                    parseRange(i + 1, close, flags or FLAG_ITALIC, link)
                    i = close + 1
                    continue
                }
            }
            appendChar(c, flags, link)
            i++
        }
    }

    parseRange(0, raw.length, 0, null)

    val marks = mutableListOf<Mark>()
    val n = out.length
    var i = 0
    while (i < n) {
        val f = flagsList[i]
        val lk = linkList[i]
        if (f == 0 && lk == null) {
            i++
            continue
        }
        var j = i + 1
        while (j < n && flagsList[j] == f && linkList[j] == lk) j++
        marks.add(Mark(i, j, (f and FLAG_BOLD) != 0, (f and FLAG_ITALIC) != 0, (f and FLAG_STRIKE) != 0, (f and FLAG_CODE) != 0, lk))
        i = j
    }
    return ParsedInline(out.toString(), marks)
}

fun encodeInline(text: String, marks: List<Mark>): String {
    if (text.isEmpty()) return ""
    val n = text.length
    val bold = BooleanArray(n)
    val italic = BooleanArray(n)
    val strike = BooleanArray(n)
    val code = BooleanArray(n)
    val links = arrayOfNulls<String>(n)
    for (m in marks) {
        val s = m.start.coerceIn(0, n)
        val e = m.end.coerceIn(s, n)
        for (k in s until e) {
            if (m.bold) bold[k] = true
            if (m.italic) italic[k] = true
            if (m.strike) strike[k] = true
            if (m.code) code[k] = true
            if (m.link != null) links[k] = m.link
        }
    }

    val sb = StringBuilder()
    var curB = false
    var curI = false
    var curS = false
    var curC = false
    var curL: String? = null

    fun closeLink() {
        if (curL != null) sb.append("](").append(curL).append(")")
        curL = null
    }
    fun closeAll() {
        if (curC) sb.append('`')
        if (curS) sb.append("~~")
        if (curI) sb.append('*')
        if (curB) sb.append("**")
        closeLink()
        curB = false; curI = false; curS = false; curC = false
    }

    for (i in 0 until n) {
        val wb = bold[i]; val wi = italic[i]; val ws = strike[i]; val wc = code[i]; val wl = links[i]
        if (wb != curB || wi != curI || ws != curS || wc != curC || wl != curL) {
            closeAll()
            if (wl != null) {
                sb.append('[')
                curL = wl
            }
            if (wb) { sb.append("**"); curB = true }
            if (wi) { sb.append('*'); curI = true }
            if (ws) { sb.append("~~"); curS = true }
            if (wc) { sb.append('`'); curC = true }
        }
        val ch = text[i]
        if (!curC) {
            val escape = ch == '\\' || ch == '`' || ch == '*' || ch == '[' || ch == ']' ||
                (ch == '~' && ((i + 1 < n && text[i + 1] == '~') || (i > 0 && text[i - 1] == '~')))
            if (escape) sb.append('\\')
        }
        sb.append(ch)
    }
    closeAll()
    return sb.toString()
}

private fun indentLevel(spaces: String): Int {
    var count = 0
    for (c in spaces) count += if (c == '\t') 2 else 1
    return (count / 2).coerceIn(0, 4)
}

private fun splitRow(line: String): List<String> {
    var s = line.trim()
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|") && !s.endsWith("\\|")) s = s.substring(0, s.length - 1)
    val cells = mutableListOf<String>()
    val cur = StringBuilder()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '\\' && i + 1 < s.length && s[i + 1] == '|') {
            cur.append('|')
            i += 2
            continue
        }
        if (c == '|') {
            cells.add(cur.toString().trim())
            cur.clear()
        } else {
            cur.append(c)
        }
        i++
    }
    cells.add(cur.toString().trim())
    return cells
}

fun parseMarkdown(md: String): MutableList<MdBlock> {
    val lines = md.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val out = mutableListOf<MdBlock>()
    val para = mutableListOf<String>()

    fun flushPara() {
        if (para.isNotEmpty()) {
            val inline = parseInline(para.joinToString("\n"))
            out.add(MdBlock(kind = BlockKind.PARAGRAPH, text = inline.text, marks = inline.marks))
            para.clear()
        }
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            flushPara(); i++; continue
        }
        if (trimmed.startsWith("```")) {
            flushPara()
            val lang = trimmed.removePrefix("```").trim()
            i++
            val sb = StringBuilder()
            while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                sb.append(lines[i])
                if (i < lines.size - 1) sb.append('\n')
                i++
            }
            val text = sb.toString().trimEnd('\n')
            i++
            out.add(MdBlock(kind = BlockKind.CODE, text = text, language = lang))
            continue
        }
        if (trimmed == "$$") {
            flushPara()
            i++
            val sb = StringBuilder()
            while (i < lines.size && lines[i].trim() != "$$") {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(lines[i])
                i++
            }
            i++
            out.add(MdBlock(kind = BlockKind.FORMULA, text = sb.toString()))
            continue
        }
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            flushPara()
            out.add(MdBlock(kind = BlockKind.DIVIDER))
            i++
            continue
        }
        if (line.contains('|') && i + 1 < lines.size &&
            TABLE_SEPARATOR_RE.matches(lines[i + 1].trim())
        ) {
            flushPara()
            val rows = mutableListOf<List<String>>()
            rows.add(splitRow(line))
            i += 2
            while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                rows.add(splitRow(lines[i]))
                i++
            }
            out.add(MdBlock(kind = BlockKind.TABLE, rows = rows))
            continue
        }
        val h = HEADING_RE.find(line)
        if (h != null) {
            flushPara()
            val inline = parseInline(h.groupValues[2])
            out.add(MdBlock(kind = BlockKind.HEADING, level = h.groupValues[1].length, text = inline.text, marks = inline.marks))
            i++
            continue
        }
        val task = TASK_RE.find(line)
        if (task != null) {
            flushPara()
            val inline = parseInline(task.groupValues[3])
            out.add(
                MdBlock(
                    kind = BlockKind.TASK,
                    indent = indentLevel(task.groupValues[1]),
                    checked = task.groupValues[2].equals("x", ignoreCase = true),
                    text = inline.text,
                    marks = inline.marks,
                )
            )
            i++
            continue
        }
        val bullet = BULLET_RE.find(line)
        if (bullet != null) {
            flushPara()
            val inline = parseInline(bullet.groupValues[2])
            out.add(MdBlock(kind = BlockKind.BULLET, indent = indentLevel(bullet.groupValues[1]), text = inline.text, marks = inline.marks))
            i++
            continue
        }
        val ordered = ORDERED_RE.find(line)
        if (ordered != null) {
            flushPara()
            val inline = parseInline(ordered.groupValues[2])
            out.add(MdBlock(kind = BlockKind.ORDERED, indent = indentLevel(ordered.groupValues[1]), text = inline.text, marks = inline.marks))
            i++
            continue
        }
        val quote = QUOTE_RE.find(line)
        if (quote != null) {
            flushPara()
            val inline = parseInline(quote.groupValues[1])
            out.add(MdBlock(kind = BlockKind.QUOTE, text = inline.text, marks = inline.marks))
            i++
            continue
        }
        val image = IMAGE_RE.find(line)
        if (image != null) {
            flushPara()
            out.add(MdBlock(kind = BlockKind.IMAGE, alt = image.groupValues[1], imagePath = image.groupValues[2].trim()))
            i++
            continue
        }
        para.add(line)
        i++
    }
    flushPara()
    val merged = ArrayList<MdBlock>(out.size)
    for (b in out) {
        val last = merged.lastOrNull()
        if (b.kind == BlockKind.PARAGRAPH && last?.kind == BlockKind.PARAGRAPH) {
            val sep = "\n\n"
            val offset = last.text.length + sep.length
            val shifted = b.marks.map { it.copy(start = it.start + offset, end = it.end + offset) }
            merged[merged.size - 1] = last.copy(
                text = last.text + sep + b.text,
                marks = mergeMarks(last.marks + shifted),
            )
        } else {
            merged.add(b)
        }
    }
    return merged
}

private val BLOCK_START_PATTERN = Regex("^(#{1,6}\\s|>|[-*+]\\s|\\d+\\.\\s|---|\\*\\*\\*|___|```|\\$\\$|!\\[)")

private fun escapeParagraphLines(encoded: String): String =
    encoded.split("\n").joinToString("\n") { line ->
        if (BLOCK_START_PATTERN.containsMatchIn(line)) "\\" + line else line
    }

fun serializeMarkdown(blocks: List<MdBlock>): String {
    val sb = StringBuilder()
    var prev: MdBlock? = null
    var orderedNumber = 0
    for (b in blocks) {
        if (b.kind == BlockKind.DIVIDER && prev == null) {
            // still emit
        }
        if (sb.isNotEmpty()) {
            val p = prev
            val compact = (p != null) && (
                (b.isListKind() && p.isListKind()) ||
                    (b.kind == BlockKind.QUOTE && p.kind == BlockKind.QUOTE)
                )
            sb.append(if (compact) "\n" else "\n\n")
        }
        when (b.kind) {
            BlockKind.PARAGRAPH -> sb.append(escapeParagraphLines(encodeInline(b.text, b.marks)))
            BlockKind.HEADING -> sb.append("#".repeat(b.level.coerceIn(1, 6))).append(' ').append(encodeInline(b.text, b.marks))
            BlockKind.BULLET -> sb.append("  ".repeat(b.indent)).append("- ").append(encodeInline(b.text, b.marks))
            BlockKind.ORDERED -> {
                orderedNumber = if (prev?.kind == BlockKind.ORDERED) orderedNumber + 1 else 1
                sb.append("  ".repeat(b.indent)).append(orderedNumber).append(". ").append(encodeInline(b.text, b.marks))
            }
            BlockKind.TASK -> sb.append("  ".repeat(b.indent))
                .append(if (b.checked) "- [x] " else "- [ ] ")
                .append(encodeInline(b.text, b.marks))
            BlockKind.QUOTE -> sb.append("> ").append(encodeInline(b.text, b.marks))
            BlockKind.CODE -> sb.append("```").append(b.language).append('\n').append(b.text).append("\n```")
            BlockKind.DIVIDER -> sb.append("---")
            BlockKind.IMAGE -> sb.append("![").append(b.alt).append("](").append(b.imagePath).append(")")
            BlockKind.TABLE -> {
                val rows = if (b.rows.isEmpty()) listOf(listOf("", "")) else b.rows
                val cols = rows.maxOf { it.size }.coerceAtLeast(1)
                fun cell(v: String) = v.replace("|", "\\|")
                for ((ri, row) in rows.withIndex()) {
                    sb.append('|')
                    for (c in 0 until cols) {
                        sb.append(' ').append(cell(row.getOrElse(c) { "" })).append(" |")
                    }
                    sb.append('\n')
                    if (ri == 0) {
                        sb.append('|')
                        repeat(cols) { sb.append(" --- |") }
                        sb.append('\n')
                    }
                }
                if (sb.endsWith("\n")) sb.setLength(sb.length - 1)
            }
            BlockKind.FORMULA -> sb.append("$$\n").append(b.text).append("\n$$")
        }
        prev = b
    }
    return sb.toString()
}

fun blocksPlainText(blocks: List<MdBlock>): String {
    val parts = mutableListOf<String>()
    for (b in blocks) {
        when (b.kind) {
            BlockKind.CODE, BlockKind.FORMULA -> parts.add(b.text)
            BlockKind.TABLE -> parts.add(b.rows.joinToString("\n") { it.joinToString("\t") })
            BlockKind.DIVIDER, BlockKind.IMAGE -> {}
            else -> parts.add(b.text)
        }
    }
    return parts.joinToString("\n\n")
}
