package com.linuxwff.jianmo.sync

import com.linuxwff.jianmo.data.ArticleMeta
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class ManifestEntry(
    val id: String,
    val title: String,
    val contentHash: String,
    val updatedAt: Long,
    val deleted: Boolean,
    val volume: String = "",
)

data class SyncManifest(
    val entries: Map<String, ManifestEntry> = emptyMap(),
    val generatedAt: Long = 0L,
    val device: String = "",
    val volumes: List<String> = emptyList(),
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("format", 1)
        root.put("generatedAt", generatedAt)
        root.put("device", device)
        val arr = JSONArray()
        for (e in entries.values) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("contentHash", e.contentHash)
                    put("updatedAt", e.updatedAt)
                    put("deleted", e.deleted)
                    put("volume", e.volume)
                }
            )
        }
        root.put("articles", arr)
        val volArr = JSONArray()
        volumes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { volArr.put(it) }
        root.put("volumes", volArr)
        return root.toString()
    }

    companion object {
        fun fromJson(text: String): SyncManifest {
            val root = JSONObject(text)
            val map = mutableMapOf<String, ManifestEntry>()
            val arr = root.optJSONArray("articles") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val e = ManifestEntry(
                    id = o.getString("id"),
                    title = o.optString("title", ""),
                    contentHash = o.optString("contentHash", ""),
                    updatedAt = o.optLong("updatedAt", 0L),
                    deleted = o.optBoolean("deleted", false),
                    volume = o.optString("volume", ""),
                )
                map[e.id] = e
            }
            val volumes = mutableListOf<String>()
            val volArr = root.optJSONArray("volumes") ?: JSONArray()
            for (i in 0 until volArr.length()) {
                val v = volArr.optString(i, "").trim()
                if (v.isNotEmpty() && v !in volumes) volumes.add(v)
            }
            return SyncManifest(
                entries = map,
                generatedAt = root.optLong("generatedAt", 0L),
                device = root.optString("device", ""),
                volumes = volumes,
            )
        }
    }
}

fun sha256Hex(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    return buildString(digest.size * 2) {
        for (b in digest) {
            val v = b.toInt() and 0xff
            append("0123456789abcdef"[v ushr 4])
            append("0123456789abcdef"[v and 0x0f])
        }
    }
}

fun activeHash(title: String, body: String): String = sha256Hex("A\n$title\n$body")

fun deletedHash(title: String): String = sha256Hex("D\n$title")

fun localHash(meta: ArticleMeta, body: String): String =
    if (meta.deleted) deletedHash(meta.title) else activeHash(meta.title, body)

class SyncException(message: String) : Exception(message)

data class SyncResult(
    val uploaded: Int,
    val downloaded: Int,
    val conflicts: Int,
    val message: String,
)
