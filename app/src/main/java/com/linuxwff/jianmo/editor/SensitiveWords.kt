package com.linuxwff.jianmo.editor

object SensitiveWords {
    fun parse(raw: String): List<String> =
        raw.split('\n', ',', '，').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun ranges(text: String, words: List<String>): List<IntRange> {
        if (text.isEmpty() || words.isEmpty()) return emptyList()
        val lower = text.lowercase()
        val found = ArrayList<IntRange>()
        for (word in words) {
            val w = word.trim()
            if (w.isEmpty()) continue
            val lw = w.lowercase()
            var from = 0
            while (from <= lower.length - lw.length) {
                val idx = lower.indexOf(lw, from)
                if (idx < 0) break
                found.add(idx until (idx + w.length).coerceAtMost(text.length))
                from = idx + lw.length.coerceAtLeast(1)
            }
        }
        if (found.isEmpty()) return emptyList()
        found.sortBy { it.first }
        val merged = ArrayList<IntRange>()
        for (r in found) {
            if (r.isEmpty()) continue
            if (merged.isNotEmpty() && r.first <= merged.last().last + 1) {
                val last = merged.removeAt(merged.size - 1)
                merged.add(last.first..maxOf(last.last, r.last))
            } else {
                merged.add(r)
            }
        }
        return merged
    }
}
