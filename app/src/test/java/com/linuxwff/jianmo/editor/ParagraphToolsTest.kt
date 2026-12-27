package com.linuxwff.jianmo.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParagraphToolsTest {
    @Test fun toggleIndentAddsAndRemovesPrefixOnCurrentLine() {
        val (a, ca) = MarkdownTools.toggleParagraphIndent("第一行\n第二行", 5)
        assertEquals("第一行\n\u3000\u3000第二行", a)
        assertEquals(7, ca)
        val (b, cb) = MarkdownTools.toggleParagraphIndent(a, ca)
        assertEquals("第一行\n第二行", b)
        assertEquals(5, cb)
    }

    @Test fun moveParagraphUpSwapsCurrentWithPrevious() {
        val src = "第一段\n\n第二段\n\n第三段"
        val res = MarkdownTools.moveParagraphUp(src, src.indexOf("第二段") + 1)
        assertEquals("第二段\n\n第一段\n\n第三段", res?.first)
        assertEquals(1, res?.second)
        assertNull(MarkdownTools.moveParagraphUp(src, 1))
    }
    @Test fun moveCursorVerticalKeepsColumnAcrossLines() {
        val text = "第一行\n第二行\n第三行"
        val p = 1
        val down = MarkdownTools.moveCursorVertical(text, p, 1)
        assertEquals(text.indexOf("第二行") + 1, down)
        val up = MarkdownTools.moveCursorVertical(text, down, -1)
        assertEquals(p, up)
    }
}
