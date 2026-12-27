package com.linuxwff.jianmo.export

import com.linuxwff.jianmo.data.ArticleGrouping
import com.linuxwff.jianmo.data.ArticleMeta

object BookMerger {
    fun merge(entries: List<Pair<ArticleMeta, String>>): String {
        if (entries.isEmpty()) return ""
        val bodyById = entries.associate { it.first.id to it.second }
        val metas = entries.map { it.first }
        val groups = ArticleGrouping.group(metas)
        val out = StringBuilder()
        var hasVolume = false
        for (group in groups) {
            if (group.volume.isNotEmpty()) {
                if (out.isNotEmpty()) out.append("\n\n---\n\n")
                out.append("# ").append(group.volume).append("\n\n")
                hasVolume = true
                var firstInVolume = true
                for (meta in group.articles) {
                    if (!firstInVolume) out.append("\n\n---\n\n")
                    firstInVolume = false
                    out.append("## ").append(meta.title.ifBlank { "未命名" }).append("\n\n")
                    out.append(bodyById[meta.id].orEmpty().trimEnd())
                }
            } else {
                for (meta in group.articles) {
                    if (out.isNotEmpty()) out.append("\n\n---\n\n")
                    out.append("# ").append(meta.title.ifBlank { "未命名" }).append("\n\n")
                    out.append(bodyById[meta.id].orEmpty().trimEnd())
                }
            }
        }
        return out.toString()
    }
}
