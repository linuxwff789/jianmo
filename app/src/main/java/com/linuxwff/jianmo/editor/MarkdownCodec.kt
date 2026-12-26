package com.linuxwff.jianmo.editor

import java.util.UUID

enum class BlockKind {
    PARAGRAPH, HEADING, BULLET, ORDERED, TASK, QUOTE, CODE, DIVIDER, IMAGE, TABLE, FORMULA
}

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

fun parseInline(text: String): List<Mark> {
    val n = text.length
    if (n == 0) return emptyList()
    val bold = BooleanArray(n)
    val italic = BooleanArray(n)
    val strike = BooleanArray(n)
    val code = BooleanArray(n)
    val links = arrayOfNulls<String>(n)

    fun mark(s: Int, e: Int, f: Flags, link: String?) {
        if (s >= e) return
        for (k in s until e) {
            if (f.b) bold[k] = true
            if (f.i) italic[k] = true
            if (f.s) strike[k] = true
            if (f.c) code[k] = true
            if (link != null) links[k] = link
        }
    }

    fun parseRange(s: Int, e: Int, f: Flags, link: String?) {
        var i = s
        while (i < e) {
            val c = text[i]
            if (c == '\\' && i + 1 < e) {
                i += 2
                continue
            }
            if (c == '`') {
                val j = text.indexOf('`', i + 1)
                if (j in (i + 1) until e) {
                    val nf = Flags(f.b, f.i, f.s, true)
                    mark(i + 1, j, nf, link)
                    i = j + 1
                    continue
                }
            }
            if (c == '[') {
                val close = text.indexOf("](", i + 1)
                if (close in (i + 1) until e) {
                    val end = text.indexOf(')', close + 2)
                    if (end in (close + 2) until e) {
                        val url = text.substring(close + 2, end).trim()
                        mark(i + 1, close, f, url)
                        parseRange(i + 1, close, f, url)
                        i = end + 1
                        continue
                    }
                }
            }
            if (text.startsWith("***", i)) {
                val j = text.indexOf("***", i + 3)
                if (j in (i + 3) until e) {
                    val nf = Flags(true, true, f.s, f.c)
                    mark(i + 3, j, nf, link)
                    parseRange(i + 3, j, nf, link)
                    i = j + 3
                    continue
                }
            }
            if (text.startsWith("**", i)) {
                val j = text.indexOf("**", i + 2)
                if (j in (i + 2) until e) {
                    val nf = Flags(true, f.i, f.s, f.c)
                    mark(i + 2, j, nf, link)
                    parseRange(i + 2, j, nf, link)
                    i = j + 2
                    continue
                }
            }
            if (text.startsWith("~~", i)) {
                val j = text.indexOf("~~", i + 2)
                if (j in (i + 2) until e) {
                    val nf = Flags(f.b, f.i, true, f.c)
                    mark(i + 2, j, nf, link)
                    parseRange(i + 2, j, nf, link)
                    i = j + 2
                    continue
                }
            }
            if (c == '*') {
                val j = text.indexOf('*', i + 1)
                if (j in (i + 1) until e) {
                    val nf = Flags(f.b, true, f.s, f.c)
                    mark(i + 1, j, nf, link)
                    parseRange(i + 1, j, nf, link)
                    i = j + 1
                    continue
                }
            }
            i++
        }
    }

    parseRange(0, n, Flags(), null)

    val out = mutableListOf<Mark>()
    var k = 0
    while (k < n) {
        val b = bold[k]; val it = italic[k]; val st = strike[k]; val co = code[k]; val lk = links[k]
        if (!b && !it && !st && !co && lk == null) {
            k++
            continue
        }
        var m = k + 1
        while (m < n && bold[m] == b && italic[m] == it && strike[m] == st && code[m] == co && links[m] == lk) {
            m++
        }
        out.add(Mark(k, m, b, it, st, co, lk))
        k = m
    }
    return out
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
        if (!curC && ch in "\\*_~`[]") {
            sb.append('\\')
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
            val text = para.joinToString("\n")
            out.add(MdBlock(kind = BlockKind.PARAGRAPH, text = text, marks = parseInline(text)))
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
            Regex("^\\s*\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)+\\|?\\s*$").matches(lines[i + 1].trim())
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
        val h = Regex("^(#{1,6})\\s+(.*)$").find(line)
        if (h != null) {
            flushPara()
            val text = h.groupValues[2]
            out.add(MdBlock(kind = BlockKind.HEADING, level = h.groupValues[1].length, text = text, marks = parseInline(text)))
            i++
            continue
        }
        val task = Regex("^([ \\t]*)[-*+]\\s+\\[([ xX])\\]\\s+(.*)$").find(line)
        if (task != null) {
            flushPara()
            val text = task.groupValues[3]
            out.add(
                MdBlock(
                    kind = BlockKind.TASK,
                    indent = indentLevel(task.groupValues[1]),
                    checked = task.groupValues[2].equals("x", ignoreCase = true),
                    text = text,
                    marks = parseInline(text),
                )
            )
            i++
            continue
        }
        val bullet = Regex("^([ \\t]*)[-*+]\\s+(.*)$").find(line)
        if (bullet != null) {
            flushPara()
            val text = bullet.groupValues[2]
            out.add(MdBlock(kind = BlockKind.BULLET, indent = indentLevel(bullet.groupValues[1]), text = text, marks = parseInline(text)))
            i++
            continue
        }
        val ordered = Regex("^([ \\t]*)\\d+\\.\\s+(.*)$").find(line)
        if (ordered != null) {
            flushPara()
            val text = ordered.groupValues[2]
            out.add(MdBlock(kind = BlockKind.ORDERED, indent = indentLevel(ordered.groupValues[1]), text = text, marks = parseInline(text)))
            i++
            continue
        }
        val quote = Regex("^\\s*>\\s?(.*)$").find(line)
        if (quote != null) {
            flushPara()
            val text = quote.groupValues[1]
            out.add(MdBlock(kind = BlockKind.QUOTE, text = text, marks = parseInline(text)))
            i++
            continue
        }
        val image = Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)\\s*$").find(line)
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
    return out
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
                (b.kind in listOf(BlockKind.BULLET, BlockKind.ORDERED, BlockKind.TASK)) &&
                    (p.kind in listOf(BlockKind.BULLET, BlockKind.ORDERED, BlockKind.TASK)) ||
                    (b.kind == BlockKind.QUOTE && p.kind == BlockKind.QUOTE)
                )
            sb.append(if (compact) "\n" else "\n\n")
        }
        when (b.kind) {
            BlockKind.PARAGRAPH -> sb.append(encodeInline(b.text, b.marks))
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
