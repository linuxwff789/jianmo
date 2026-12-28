package com.linuxwff.jianmo.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownToolsTest {
    @Test fun replaceAllCountsAndReplaces() {
        val (text, count) = MarkdownTools.replaceAll("a **b** b", "b", "x")
        assertEquals("a **x** x", text)
        assertEquals(2, count)
        assertEquals(0, MarkdownTools.countOccurrences("abc", ""))
        val (same, zero) = MarkdownTools.replaceAll("abc", "z", "y")
        assertEquals("abc", same)
        assertEquals(0, zero)
    }

    @Test fun replaceAllRemovesWhenReplacementEmpty() {
        val (text, count) = MarkdownTools.replaceAll("foo bar foo", "foo", "")
        assertEquals(" bar ", text)
        assertEquals(2, count)
    }

    @Test fun formatLayoutNormalizesSpacesAndBlankLines() {
        val input = "\n\n# 标题   \n\n\n\n正文行  \n\n\n第二段\t\n\n"
        val expected = "# 标题\n\n正文行\n\n第二段"
        assertEquals(expected, MarkdownTools.formatLayout(input))
        assertEquals(expected, MarkdownTools.formatLayout(expected))
    }

    @Test fun formatLayoutKeepsFencedCodeVerbatim() {
        val input = "```kotlin\nval a = 1  \n\n\nval b = 2\n```\n\n\n\n正文  "
        val expected = "```kotlin\nval a = 1  \n\n\nval b = 2\n```\n\n正文"
        assertEquals(expected, MarkdownTools.formatLayout(input))
    }

    @Test fun combineTitleBody() {
        assertEquals("标题\n\n正文", MarkdownTools.combineTitleBody("标题", "正文\n"))
        assertEquals("标题", MarkdownTools.combineTitleBody(" 标题 ", ""))
        assertEquals("正文", MarkdownTools.combineTitleBody("", " 正文 "))
    }

    @Test fun insertAtCursorAndSnippets() {
        assertEquals("abXYcd" to 4, MarkdownTools.insertAtCursor("abcd", 2, 2, "XY"))
        assertEquals("aXYd" to 3, MarkdownTools.insertAtCursor("abcd", 3, 1, "XY"))
        assertEquals("ab" to 2, MarkdownTools.insertAtCursor("ab", 99, 99, ""))
        val ts = 1798334388000L
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(MarkdownTools.timeText(ts)))
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2}").matches(MarkdownTools.dateText(ts)))
        assertTrue(MarkdownTools.weekdayText(ts).isNotBlank())
    }

    @Test fun countWordsModes() {
        val text = "hello world 你好！"
        assertEquals(13, MarkdownTools.countWords(text, "chars"))
        assertEquals(text.length, MarkdownTools.countWords(text, "all"))
        assertEquals(4, MarkdownTools.countWords(text, "words"))
        assertEquals(0, MarkdownTools.countWords("", "words"))
        assertEquals(0, MarkdownTools.countWords("，。！", "words"))
    }

    @Test fun autoPairEdits() {
        assertEquals("()" to 1, MarkdownTools.autoPairEdit("", "(", 1, true, true))
        assertEquals("（）" to 1, MarkdownTools.autoPairEdit("", "（", 1, true, true))
        assertEquals(null, MarkdownTools.autoPairEdit("ab", "a(b", 2, true, true))
        assertEquals("ab()" to 3, MarkdownTools.autoPairEdit("ab", "ab(", 3, true, true))
        assertEquals(null, MarkdownTools.autoPairEdit(")", "()", 1, true, true))
        assertEquals(null, MarkdownTools.autoPairEdit("", "(", 1, false, true))
        assertEquals("" to 0, MarkdownTools.autoPairEdit("()", ")", 0, true, true))
        assertEquals("ab" to 1, MarkdownTools.autoPairEdit("a()b", "a)b", 1, true, true))
        assertEquals(null, MarkdownTools.autoPairEdit("()", ")", 0, true, false))
    }

    @Test fun safeFileName() {
        assertEquals("未命名", MarkdownTools.safeFileName(""))
        assertEquals("a_b_c", MarkdownTools.safeFileName("a/b\\c"))
        assertEquals("测试标题", MarkdownTools.safeFileName("  测试标题  "))
    }

    @Test fun markdownInlineRoundTripDoesNotAccumulate() {
        val source = "**粗体** *斜体* ~~删除~~ `code` [链接](https://example.com) _下划线_"
        val once = MarkdownCodecRoundTripTestHelpers.roundTrip(source)
        assertEquals(source, once)
        assertEquals(source, MarkdownCodecRoundTripTestHelpers.roundTrip(once))
    }

    @Test fun markdownBlocksRoundTrip() {
        val source = "# 标题\n\n- 项目\n- 项目二\n\n> 引用一\n> 引用二\n\n---\n\n---\n\n| A | B |\n| --- | --- |\n| 1 | 2 |"
        val once = MarkdownCodecRoundTripTestHelpers.roundTrip(source)
        assertEquals(source, once)
        assertEquals(source, MarkdownCodecRoundTripTestHelpers.roundTrip(once))
    }

    @Test fun markdownBlankSeparatedParagraphsStayOneEditableBlock() {
        val source = "第一段\n\n第二段\n\n第三段"
        val blocks = parseMarkdown(source)
        assertEquals(1, blocks.size)
        assertEquals(BlockKind.PARAGRAPH, blocks[0].kind)
        assertEquals(source, blocks[0].text)
        assertEquals(source, MarkdownCodecRoundTripTestHelpers.roundTrip(source))
        val withHeading = "# 标题\n\n第一段\n\n第二段"
        val hblocks = parseMarkdown(withHeading)
        assertEquals(2, hblocks.size)
        assertEquals(BlockKind.HEADING, hblocks[0].kind)
        assertEquals("第一段\n\n第二段", hblocks[1].text)
        assertEquals(withHeading, MarkdownCodecRoundTripTestHelpers.roundTrip(withHeading))
    }

    @Test fun parseQuickSnippetsLines() {
        assertEquals(listOf("草稿", "——简墨", "第二条"), MarkdownTools.parseQuickSnippets(" 草稿 \n\n——简墨\n第二条\n草稿"))
        assertEquals(emptyList<String>(), MarkdownTools.parseQuickSnippets(" \n \n"))
    }

    @Test fun dateTimeAndAutoBlankLine() {
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(MarkdownTools.dateTimeText(1798334388000L)))
        assertEquals("a\n\nb" to 3, MarkdownTools.autoBlankLineEdit("ab", "a\nb", 2))
        assertEquals(null, MarkdownTools.autoBlankLineEdit("ab", "a\nb", 1))
        assertEquals(null, MarkdownTools.autoBlankLineEdit("ab", "abc", 2))
    }


    @Test fun wrapSelectionAddsPairOrWrapsRange() {
        assertEquals("（）" to 1, MarkdownTools.wrapSelection("", 0, 0, "（", "）"))
        assertEquals("「文字」" to 4, MarkdownTools.wrapSelection("文字", 0, 2, "「", "」"))
        assertEquals("a《b》c" to 4, MarkdownTools.wrapSelection("abc", 1, 2, "《", "》"))
    }


    @Test fun normalizePastedTextRemovesBlankLinesOnlyInPaste() {
        val old = "前缀"
        val pasted = "前缀\n\n第一行\n\n第二行\n\n"
        assertEquals("前缀\n第一行\n第二行\n", MarkdownTools.normalizePastedText(old, pasted))
        assertEquals(null, MarkdownTools.normalizePastedText(old, "前缀短"))
    }

}

object MarkdownCodecRoundTripTestHelpers {
    fun roundTrip(source: String): String = serializeMarkdown(parseMarkdown(source))
}
