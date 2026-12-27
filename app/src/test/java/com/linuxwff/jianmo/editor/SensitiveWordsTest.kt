package com.linuxwff.jianmo.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveWordsTest {
    @Test fun parseSeparatorsAndDedupe() {
        assertEquals(listOf("测试", "敏感词", "abc"), SensitiveWords.parse("测试, 敏感词\n测试，abc\n\n "))
        assertEquals(emptyList<String>(), SensitiveWords.parse(" , \n "))
    }

    @Test fun rangesFindAllAndCaseInsensitive() {
        val text = "这是测试文本，测试很重要"
        assertEquals(listOf(2..3, 7..8), SensitiveWords.ranges(text, listOf("测试")))
        assertEquals(listOf(0..4, 6..10), SensitiveWords.ranges("Hello hello", listOf("hello")))
        assertEquals(emptyList<IntRange>(), SensitiveWords.ranges("正文", listOf("测试")))
        assertTrue(SensitiveWords.ranges("正文", emptyList()).isEmpty())
    }

    @Test fun rangesMergeOverlapping() {
        assertEquals(listOf(0..2), SensitiveWords.ranges("abc", listOf("ab", "bc")))
        assertEquals(listOf(0..1, 2..3), SensitiveWords.ranges("aaaa", listOf("aa")))
    }
}
