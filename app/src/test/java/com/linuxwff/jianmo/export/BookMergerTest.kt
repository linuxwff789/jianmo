package com.linuxwff.jianmo.export

import com.linuxwff.jianmo.data.ArticleMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class BookMergerTest {
    private fun meta(id: String, title: String, volume: String = "") = ArticleMeta(
        id = id, title = title, createdAt = 1L, updatedAt = 1L, volume = volume,
    )

    @Test fun mergesUngroupedAndVolumesInOrder() {
        val entries = listOf(
            meta("a", "不分组") to "正文A\n",
            meta("b", "卷一文章", "卷一") to "正文B",
            meta("c", "卷二文章", "卷二") to "正文C",
            meta("d", "卷一第二篇", "卷一") to "正文D",
        )
        val expected = "# 不分组\n\n正文A\n\n---\n\n# 卷一\n\n## 卷一文章\n\n正文B\n\n---\n\n## 卷一第二篇\n\n正文D\n\n---\n\n# 卷二\n\n## 卷二文章\n\n正文C"
        assertEquals(expected, BookMerger.merge(entries))
    }

    @Test fun handlesEmptyAndBlankTitle() {
        assertEquals("", BookMerger.merge(emptyList()))
        val out = BookMerger.merge(listOf(meta("a", "") to ""))
        assertEquals("# 未命名\n\n", out)
    }
}
