package com.linuxwff.jianmo.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickBarConfigTest {
    @Test fun defaultConfigHasFiveBars() {
        val bars = QuickBarConfig.defaultBars()
        assertEquals(5, bars.size)
        assertEquals(17, bars[0].size)
        assertTrue(bars.drop(1).all { it.isEmpty() })
        assertEquals(bars, QuickBarConfig.parse(""))
    }

    @Test fun encodeParseRoundTripKeepsEmptyBarAndCustom() {
        val token = QuickBarConfig.customToken("草稿—简墨")
        val bars = listOf(
            listOf("undo", "redo"),
            emptyList(),
            listOf("time", token),
            listOf("cursor_left"),
            listOf("search"),
        )
        val parsed = QuickBarConfig.parse(QuickBarConfig.encode(bars))
        assertEquals(bars, parsed)
        assertEquals("草稿—简墨", QuickBarConfig.customText(token))
        assertEquals("“”", QuickBarConfig.label("quote_cn"))
    }

    @Test fun labelTruncatesLongCustomAndSnippet() {
        val token = QuickBarConfig.customToken("这是一个非常非常长的快捷短语内容")
        assertTrue(QuickBarConfig.label(token).endsWith("…"))
        assertEquals("短语", QuickBarConfig.label("snippet:0", listOf("短语")))
    }
}
