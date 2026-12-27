package com.linuxwff.jianmo.data

data class ArticleGroup(
    val volume: String,
    val articles: List<ArticleMeta>,
)

object ArticleGrouping {
    fun group(articles: List<ArticleMeta>, extraVolumes: List<String> = emptyList()): List<ArticleGroup> {
        val result = ArrayList<ArticleGroup>()
        val ungrouped = articles.filter { it.volume.trim().isEmpty() }
        if (ungrouped.isNotEmpty()) result.add(ArticleGroup("", ungrouped))
        val grouped = articles
            .filter { it.volume.trim().isNotEmpty() }
            .groupBy { it.volume.trim() }
        val names = LinkedHashSet<String>()
        names.addAll(grouped.keys)
        extraVolumes.map { it.trim() }.filter { it.isNotEmpty() }.forEach { names.add(it) }
        if (names.isEmpty()) return result
        for (volume in names.sorted()) {
            result.add(ArticleGroup(volume, grouped[volume] ?: emptyList()))
        }
        return result
    }

    fun sort(articles: List<ArticleMeta>, mode: String): List<ArticleMeta> = when (mode) {
        "created", "created_desc" -> articles.sortedByDescending { it.createdAt }
        "created_asc" -> articles.sortedBy { it.createdAt }
        "updated_asc" -> articles.sortedBy { it.updatedAt }
        "title", "title_asc" -> articles.sortedBy { it.title.ifBlank { "未命名" }.lowercase() }
        "title_desc" -> articles.sortedByDescending { it.title.ifBlank { "未命名" }.lowercase() }
        "manual" -> articles.sortedWith(compareByDescending<ArticleMeta> { it.manualOrder }.thenByDescending { it.updatedAt })
        else -> articles.sortedByDescending { it.updatedAt }
    }
}
