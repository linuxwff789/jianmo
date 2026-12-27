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

    @Test fun sortsByUpdatedCreatedTitle() {
        val a = ArticleMeta(id = "a", title = "B", createdAt = 10L, updatedAt = 20L)
        val b = ArticleMeta(id = "b", title = "A", createdAt = 30L, updatedAt = 15L)
        val c = ArticleMeta(id = "c", title = "", createdAt = 20L, updatedAt = 25L)
        val list = listOf(a, b, c)
        assertEquals(listOf("c", "a", "b"), ArticleGrouping.sort(list, "updated").map { it.id })
        assertEquals(listOf("b", "c", "a"), ArticleGrouping.sort(list, "created").map { it.id })
        assertEquals(listOf("b", "a", "c"), ArticleGrouping.sort(list, "title").map { it.id })
    }

    @Test fun explicitSortModesAndManualOrder() {
        val a = ArticleMeta(id = "a", title = "B", createdAt = 10L, updatedAt = 20L, manualOrder = 2L)
        val b = ArticleMeta(id = "b", title = "A", createdAt = 30L, updatedAt = 15L, manualOrder = 5L)
        val c = ArticleMeta(id = "c", title = "", createdAt = 20L, updatedAt = 25L, manualOrder = 1L)
        val list = listOf(a, b, c)
        assertEquals(listOf("b", "c", "a"), ArticleGrouping.sort(list, "created_desc").map { it.id })
        assertEquals(listOf("a", "c", "b"), ArticleGrouping.sort(list, "created_asc").map { it.id })
        assertEquals(listOf("b", "a", "c"), ArticleGrouping.sort(list, "updated_asc").map { it.id })
        assertEquals(listOf("c", "a", "b"), ArticleGrouping.sort(list, "updated_desc").map { it.id })
        assertEquals(listOf("b", "a", "c"), ArticleGrouping.sort(list, "title_asc").map { it.id })
        assertEquals(listOf("c", "a", "b"), ArticleGrouping.sort(list, "title_desc").map { it.id })
        assertEquals(listOf("b", "a", "c"), ArticleGrouping.sort(list, "manual").map { it.id })
    }

    @Test fun includesEmptyVolumes() {
        val groups = ArticleGrouping.group(listOf(meta("a")), listOf("空卷", "卷一 "))
        assertEquals(listOf("", "卷一", "空卷"), groups.map { it.volume })
        assertTrue(groups[1].articles.isEmpty())
        assertTrue(groups[2].articles.isEmpty())
    }
}
