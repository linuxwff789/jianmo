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
