package com.linuxwff.jianmo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleGroupingTest {
    private fun meta(id: String, volume: String = "") = ArticleMeta(
        id = id,
        title = "T-$id",
        createdAt = 1L,
        updatedAt = 1L,
        volume = volume,
    )

    @Test fun groupsUngroupedFirstThenVolumesSorted() {
        val list = listOf(
            meta("a", "卷二"),
            meta("b"),
            meta("c", "卷一"),
            meta("d", "卷二"),
            meta("e", ""),
        )
        val groups = ArticleGrouping.group(list)
        assertEquals(listOf("", "卷一", "卷二"), groups.map { it.volume })
        assertEquals(listOf("b", "e"), groups[0].articles.map { it.id })
        assertEquals(listOf("c"), groups[1].articles.map { it.id })
        assertEquals(listOf("a", "d"), groups[2].articles.map { it.id })
    }

    @Test fun emptyListAndTrimming() {
        assertTrue(ArticleGrouping.group(emptyList()).isEmpty())
        val groups = ArticleGrouping.group(listOf(meta("a", "  卷三 "), meta("b", "   ")))
        assertEquals(listOf("", "卷三"), groups.map { it.volume })
        assertEquals(1, groups[1].articles.size)
    }
}
