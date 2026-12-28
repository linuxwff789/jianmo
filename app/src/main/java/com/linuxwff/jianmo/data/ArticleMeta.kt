package com.linuxwff.jianmo.data

data class ArticleMeta(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val format: String = "text",
    val locked: Boolean = false,
    val volume: String = "",
    val manualOrder: Long = 0L,
)

fun isSafeArticleId(id: String): Boolean {
    if (id.isEmpty() || id.length > 128) return false
    return id.all { ch ->
        (ch in 'a'..'z') || (ch in 'A'..'Z') || (ch in '0'..'9') || ch == '-' || ch == '_'
    }
}
