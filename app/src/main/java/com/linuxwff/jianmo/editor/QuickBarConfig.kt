package com.linuxwff.jianmo.editor

data class QuickActionDef(val id: String, val label: String)

object QuickBarConfig {
    val builtins: List<QuickActionDef> = listOf(
        QuickActionDef("indent", "段首缩进"),
        QuickActionDef("quote_cn", "“”"),
        QuickActionDef("quote_jp", "「」"),
        QuickActionDef("paren", "（）"),
        QuickActionDef("move_cursor", "移动光标"),
        QuickActionDef("copy", "复制"),
        QuickActionDef("focus_top", "聚焦顶部"),
        QuickActionDef("focus_bottom", "聚焦文末"),
        QuickActionDef("search", "搜索文章"),
        QuickActionDef("redo", "重做"),
        QuickActionDef("time", "一键时间"),
        QuickActionDef("undo", "撤销"),
        QuickActionDef("cursor_left", "光标左移"),
        QuickActionDef("cursor_right", "光标右移"),
        QuickActionDef("up_paragraph", "上移当前段落"),
        QuickActionDef("format", "一键排版"),
        QuickActionDef("book", "《》"),
        QuickActionDef("date", "日期"),
        QuickActionDef("weekday", "星期"),
        QuickActionDef("datetime", "日期时间"),
        QuickActionDef("bracket", "【】"),
    )

    fun defaultBars(): List<List<String>> = listOf(
        listOf(
            "indent", "quote_cn", "quote_jp", "paren", "move_cursor", "copy",
            "focus_top", "focus_bottom", "search", "redo", "time", "undo",
            "cursor_left", "cursor_right", "up_paragraph", "format", "book",
        ),
        emptyList(),
        emptyList(),
        emptyList(),
        emptyList(),
    )

    fun parse(raw: String): List<List<String>> {
        if (raw.isBlank()) return defaultBars()
        val lines = raw.split("\n")
        return (0 until 5).map { i ->
            lines.getOrNull(i).orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    fun encode(bars: List<List<String>>): String =
        (0 until 5).joinToString("\n") { i -> bars.getOrNull(i).orEmpty().joinToString(",") }

    fun customToken(text: String): String {
        val hex = text.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
        return "custom:$hex"
    }

    fun customText(token: String): String? {
        if (!token.startsWith("custom:")) return null
        val hex = token.removePrefix("custom:")
        if (hex.length % 2 != 0 || hex.isEmpty()) return null
        return try {
            val bytes = ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            String(bytes, Charsets.UTF_8)
        } catch (_: Throwable) {
            null
        }
    }

    fun label(token: String, customSnippets: List<String> = emptyList()): String {
        customText(token)?.let { return it.replace("\n", " ").let { s -> if (s.length > 12) s.take(12) + "…" else s } }
        if (token.startsWith("snippet:")) {
            val idx = token.removePrefix("snippet:").toIntOrNull()
            val text = idx?.let { customSnippets.getOrNull(it) }
            if (text != null) return text.replace("\n", " ").let { s -> if (s.length > 12) s.take(12) + "…" else s }
            return "（已删除）"
        }
        return builtins.firstOrNull { it.id == token }?.label ?: token
    }
}
