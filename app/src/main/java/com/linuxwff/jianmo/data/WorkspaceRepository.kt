package com.linuxwff.jianmo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.linuxwff.jianmo.editor.ImageTools
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import com.linuxwff.jianmo.editor.WritingStats
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class HistoryEntry(val timestamp: Long, val text: String)
data class TimeNote(val id: String, val text: String, val timestamp: Long)

data class RecoverEntry(
    val sourceId: String,
    val title: String,
    val timestamp: Long,
    val text: String,
    val kind: String,
)

class WorkspaceRepository(context: Context) {
    private val baseDir: File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "workspace").also { it.mkdirs() }
    private val articlesDir: File = File(baseDir, "articles").also { it.mkdirs() }
    private val imagesDir: File = File(baseDir, "images").also { it.mkdirs() }
    private val historyDir: File = File(baseDir, "history").also { it.mkdirs() }
    private val statsFile: File = File(baseDir, "stats.json")
    private val volumesFile: File = File(baseDir, "volumes.json")
    private val backupsDir: File = File(baseDir, "backups").also { it.mkdirs() }
    private val cacheDir: File = File(baseDir, "cache").also { it.mkdirs() }
    private val timeMachineFile: File = File(baseDir, "time_machine.json")
    private val libraryFile: File = File(baseDir, "library.json")
    private val syncBaseFile: File = File(baseDir, ".sync.json")

    fun workspacePath(): String = baseDir.absolutePath
    fun articlesDir(): File = articlesDir
    fun imagesDir(): File = imagesDir
    fun libraryFile(): File = libraryFile
    fun syncBaseFile(): File = syncBaseFile

    fun loadLibrary(): MutableList<ArticleMeta> {
        if (!libraryFile.exists()) return mutableListOf()
        return try {
            val root = JSONObject(libraryFile.readText())
            val arr = root.optJSONArray("articles") ?: JSONArray()
            val list = mutableListOf<ArticleMeta>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                if (!isSafeArticleId(id)) continue
                list.add(
                    ArticleMeta(
                        id = id,
                        title = o.optString("title", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        deleted = o.optBoolean("deleted", false),
                        format = o.optString("format", "text").ifBlank { "text" },
                        locked = o.optBoolean("locked", false),
                        volume = o.optString("volume", ""),
                        manualOrder = o.optLong("manualOrder", 0L),
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }.toMutableList()
        } catch (_: Throwable) {
            mutableListOf()
        }
    }

    fun saveLibrary(articles: List<ArticleMeta>) {
        try {
            val root = JSONObject()
            root.put("format", 1)
            root.put("savedAt", System.currentTimeMillis())
            val arr = JSONArray()
            for (a in articles) {
                if (!isSafeArticleId(a.id)) continue
                arr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        put("createdAt", a.createdAt)
                        put("updatedAt", a.updatedAt)
                        put("deleted", a.deleted)
                        put("format", a.format)
                        put("locked", a.locked)
                        put("volume", a.volume)
                        put("manualOrder", a.manualOrder)
                    }
                )
            }
            root.put("articles", arr)
            atomicWriteText(libraryFile, root.toString(2))
        } catch (_: Throwable) {
        }
    }

    fun loadVolumes(): MutableList<String> {
        if (!volumesFile.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(volumesFile.readText(Charsets.UTF_8))
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val v = arr.optString(i, "").trim()
                if (v.isNotEmpty() && v !in list) list.add(v)
            }
            list
        } catch (_: Throwable) {
            mutableListOf()
        }
    }

    fun saveVolumes(volumes: List<String>) {
        try {
            val arr = JSONArray()
            volumes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { arr.put(it) }
            atomicWriteText(volumesFile, arr.toString(2))
        } catch (_: Throwable) {
        }
    }

    fun readBody(id: String): String {
        if (!isSafeArticleId(id)) return ""
        val f = articleFile(id)
        return try {
            if (f.exists()) f.readText(Charsets.UTF_8) else ""
        } catch (_: Throwable) {
            ""
        }
    }

    fun writeBody(id: String, markdown: String) {
        if (!isSafeArticleId(id)) return
        atomicWriteText(articleFile(id), markdown)
    }

    fun deleteBodyFile(id: String) {
        if (!isSafeArticleId(id)) return
        try {
            articleFile(id).delete()
        } catch (_: Throwable) {
        }
    }

    fun articleFile(id: String): File = File(articlesDir, "$id.md")

    fun appendHistory(id: String, markdown: String) {
        try {
            if (!isSafeArticleId(id) || markdown.isBlank()) return
            val dir = File(historyDir, id).also { it.mkdirs() }
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".md") }
                ?.sortedBy { it.name }?.toMutableList() ?: mutableListOf()
            val latest = files.lastOrNull()
            val now = System.currentTimeMillis()
            if (latest != null && latest.readText(Charsets.UTF_8) == markdown) return
            var ts = now
            var target = File(dir, "$ts.md")
            while (target.exists()) {
                ts++
                target = File(dir, "$ts.md")
            }
            atomicWriteText(target, markdown, sync = false)
            files.add(target)
            files.sortBy { it.name }
            if (files.size > 30) {
                files.take(files.size - 30).forEach { it.delete() }
            }
        } catch (_: Throwable) {
        }
    }

    fun listHistory(id: String, limit: Int = 30): List<HistoryEntry> {
        return try {
            if (!isSafeArticleId(id)) return emptyList()
            val dir = File(historyDir, id)
            if (!dir.isDirectory) return emptyList()
            dir.listFiles { f -> f.isFile && f.name.endsWith(".md") }
                ?.sortedByDescending { it.name }
                ?.take(limit)
                ?.mapNotNull { f ->
                    try {
                        val ts = f.nameWithoutExtension.toLongOrNull() ?: f.lastModified()
                        HistoryEntry(ts, f.readText(Charsets.UTF_8))
                    } catch (_: Throwable) {
                        null
                    }
                } ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun deleteHistory(id: String) {
        if (!isSafeArticleId(id)) return
        try {
            File(historyDir, id).deleteRecursively()
        } catch (_: Throwable) {
        }
    }

    fun loadTimeNotes(): List<TimeNote> {
        return try {
            if (!timeMachineFile.exists()) return emptyList()
            val arr = JSONArray(timeMachineFile.readText(Charsets.UTF_8))
            val list = ArrayList<TimeNote>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    TimeNote(
                        id = o.optString("id", java.util.UUID.randomUUID().toString()),
                        text = o.optString("text", ""),
                        timestamp = o.optLong("timestamp", 0L),
                    )
                )
            }
            list.sortedBy { it.timestamp }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun addTimeNote(text: String): TimeNote? {
        try {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return null
            val list = loadTimeNotes().toMutableList()
            val note = TimeNote(java.util.UUID.randomUUID().toString(), trimmed, System.currentTimeMillis())
            list.add(note)
            val arr = JSONArray()
            for (n in list) {
                arr.put(JSONObject().apply {
                    put("id", n.id)
                    put("text", n.text)
                    put("timestamp", n.timestamp)
                })
            }
            atomicWriteText(timeMachineFile, arr.toString(2))
            return note
        } catch (_: Throwable) {
            return null
        }
    }

    fun listAllSnapshots(): List<RecoverEntry> {
        val result = ArrayList<RecoverEntry>()
        try {
            val titles = HashMap<String, String>()
            val knownIds = HashSet<String>()
            for (a in loadLibrary()) {
                titles[a.id] = a.title.ifBlank { "未命名" }
                knownIds.add(a.id)
            }
            historyDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                val id = dir.name
                val title = titles[id] ?: "未命名"
                dir.listFiles { f -> f.isFile && f.name.endsWith(".md") }?.forEach { f ->
                    try {
                        val text = f.readText(Charsets.UTF_8)
                        if (text.isNotBlank()) {
                            val ts = f.nameWithoutExtension.toLongOrNull() ?: f.lastModified()
                            result.add(RecoverEntry(id, title, ts, text, "历史"))
                        }
                    } catch (_: Throwable) {}
                }
            }
            articlesDir.listFiles { f -> f.isFile && f.name.endsWith(".md") }?.forEach { f ->
                val id = f.nameWithoutExtension
                if (id !in knownIds) {
                    try {
                        val text = f.readText(Charsets.UTF_8)
                        if (text.isNotBlank()) {
                            result.add(RecoverEntry(id, "未命名（孤立正文）", f.lastModified(), text, "孤立"))
                        }
                    } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {
        }
        return result.sortedByDescending { it.timestamp }.take(200)
    }

    fun writeCache(id: String, text: String) {
        if (!isSafeArticleId(id)) return
        try {
            cacheDir.mkdirs()
            atomicWriteText(File(cacheDir, "$id.md"), text, sync = false)
        } catch (_: Throwable) {}
    }

    fun readCache(id: String): Pair<Long, String>? {
        if (!isSafeArticleId(id)) return null
        return try {
            val f = File(cacheDir, "$id.md")
            if (!f.isFile) return null
            val text = f.readText(Charsets.UTF_8)
            if (text.isEmpty()) null else f.lastModified() to text
        } catch (_: Throwable) {
            null
        }
    }

    fun deleteCache(id: String) {
        if (!isSafeArticleId(id)) return
        try { File(cacheDir, "$id.md").delete() } catch (_: Throwable) {}
    }

    private val statsLock = Any()
    private var statsCache: MutableMap<String, Int>? = null

    private fun loadStatsInternal(): MutableMap<String, Int> {
        statsCache?.let { return it }
        val map = mutableMapOf<String, Int>()
        try {
            if (statsFile.exists()) {
                val root = JSONObject(statsFile.readText(Charsets.UTF_8))
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = root.optInt(k, 0)
                    if (v > 0) map[k] = v
                }
            }
        } catch (_: Throwable) {
        }
        statsCache = map
        return map
    }

    fun loadStats(): Map<String, Int> = synchronized(statsLock) {
        loadStatsInternal().toMap()
    }

    fun addWritingStat(delta: Int, timestamp: Long = System.currentTimeMillis()) {
        if (delta <= 0) return
        synchronized(statsLock) {
            try {
                val map = loadStatsInternal()
                val key = WritingStats.dateKey(timestamp)
                map[key] = (map[key] ?: 0) + delta
                val root = JSONObject()
                for ((k, v) in map) root.put(k, v)
                atomicWriteText(statsFile, root.toString(2))
            } catch (_: Throwable) {
            }
        }
    }

    fun createBackup(): String? {
        return try {
            val ts = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            var name = "backup-$ts.zip"
            var counter = 1
            while (File(backupsDir, name).exists()) {
                name = "backup-$ts-$counter.zip"
                counter++
            }
            val target = File(backupsDir, name)
            val roots = listOf(libraryFile, statsFile, volumesFile, articlesDir, imagesDir, historyDir)
            ZipOutputStream(FileOutputStream(target)).use { zos ->
                fun addFile(file: File) {
                    if (!file.isFile) return
                    val rel = file.relativeTo(baseDir).path.replace('\\', '/')
                    if (rel.startsWith("backups/")) return
                    zos.putNextEntry(ZipEntry(rel))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                fun addDir(dir: File) {
                    if (!dir.exists()) return
                    dir.listFiles()?.forEach { f -> if (f.isDirectory) addDir(f) else addFile(f) }
                }
                roots.forEach { root ->
                    if (root.isDirectory) addDir(root) else addFile(root)
                }
            }
            name
        } catch (_: Throwable) {
            null
        }
    }

    fun listBackups(): List<File> {
        return try {
            backupsDir.listFiles { f -> f.isFile && f.name.endsWith(".zip") }
                ?.sortedByDescending { it.name } ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun isSafeBackupName(name: String): Boolean =
        name.isNotEmpty() && name.endsWith(".zip") &&
            !name.contains('/') && !name.contains('\\') && !name.contains("..")

    fun deleteBackup(name: String) {
        if (!isSafeBackupName(name)) return
        try {
            val f = File(backupsDir, name)
            if (f.canonicalFile.parentFile == backupsDir.canonicalFile) f.delete()
        } catch (_: Throwable) {
        }
    }

    fun restoreBackup(name: String): Boolean {
        if (!isSafeBackupName(name)) return false
        val stage = File(baseDir, ".restore_stage")
        val oldDir = File(baseDir, ".restore_old")
        return try {
            val source = File(backupsDir, name)
            if (!source.isFile || source.canonicalFile.parentFile != backupsDir.canonicalFile) return false
            val allowedRoots = listOf("articles", "images", "history", "library.json", "stats.json", "volumes.json")
            val allowedSet = allowedRoots.toHashSet()
            val maxEntryBytes = 64L * 1024 * 1024
            val maxTotalBytes = 512L * 1024 * 1024
            fun validEntryName(raw: String): String? {
                val clean = raw.replace('\\', '/')
                if (clean.isEmpty() || clean.startsWith("/") || clean.contains("..") || clean.contains('\u0000')) return null
                val top = clean.substringBefore('/')
                if (top !in allowedSet) return null
                return clean
            }
            val entriesOk = try {
                java.util.zip.ZipFile(source).use { zf ->
                    val entries = zf.entries()
                    var declaredTotal = 0L
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        if (e.isDirectory) continue
                        if (validEntryName(e.name) == null) return@use false
                        if (e.size > maxEntryBytes) return@use false
                        if (e.size > 0) {
                            declaredTotal += e.size
                            if (declaredTotal > maxTotalBytes) return@use false
                        }
                    }
                    true
                }
            } catch (_: Throwable) {
                false
            }
            if (!entriesOk) return false

            stage.deleteRecursively()
            oldDir.deleteRecursively()
            if (!stage.mkdirs() && !stage.isDirectory) return false
            val stagedRoot = stage.canonicalPath + File.separator
            var totalRead = 0L
            ZipInputStream(source.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val clean = validEntryName(entry.name)
                    if (!entry.isDirectory && clean != null) {
                        val target = File(stage, clean)
                        if (!target.canonicalPath.startsWith(stagedRoot)) {
                            throw IllegalStateException("unsafe entry")
                        }
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { out ->
                            val buf = ByteArray(8192)
                            var entryBytes = 0L
                            while (true) {
                                val n = zis.read(buf)
                                if (n <= 0) break
                                entryBytes += n
                                totalRead += n
                                if (entryBytes > maxEntryBytes || totalRead > maxTotalBytes) {
                                    throw IllegalStateException("backup too large")
                                }
                                out.write(buf, 0, n)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val liveTargets = allowedRoots.map { File(baseDir, it) }
            val moved = ArrayList<Pair<File, File>>()
            try {
                for (live in liveTargets) {
                    if (!live.exists()) continue
                    val dest = File(oldDir, live.name)
                    dest.parentFile?.mkdirs()
                    if (!live.renameTo(dest)) {
                        live.copyRecursively(dest, overwrite = true)
                        live.deleteRecursively()
                    }
                    moved.add(live to dest)
                }
                stage.listFiles()?.forEach { child ->
                    val dest = File(baseDir, child.name)
                    if (dest.exists()) dest.deleteRecursively()
                    if (!child.renameTo(dest)) {
                        child.copyRecursively(dest, overwrite = true)
                        child.deleteRecursively()
                    }
                }
            } catch (t: Throwable) {
                try {
                    stage.listFiles()?.forEach { child ->
                        val dest = File(baseDir, child.name)
                        if (dest.exists()) dest.deleteRecursively()
                    }
                    for ((live, dest) in moved) {
                        if (!dest.exists()) continue
                        if (live.exists()) live.deleteRecursively()
                        live.parentFile?.mkdirs()
                        if (!dest.renameTo(live)) {
                            dest.copyRecursively(live, overwrite = true)
                        }
                    }
                } catch (_: Throwable) {
                }
                throw t
            }
            synchronized(statsLock) { statsCache = null }
            oldDir.deleteRecursively()
            stage.deleteRecursively()
            true
        } catch (_: Throwable) {
            try { stage.deleteRecursively() } catch (_: Throwable) {}
            false
        }
    }

    fun resolve(path: String): File {
        if (path.isBlank()) return File(baseDir, "images")
        return try {
            val raw = File(path)
            val candidate = if (raw.isAbsolute) raw else File(baseDir, path)
            val root = baseDir.canonicalFile
            val resolved = candidate.canonicalFile
            if (resolved.path == root.path || resolved.path.startsWith(root.path + File.separator)) {
                resolved
            } else {
                File(imagesDir, "_missing")
            }
        } catch (_: Throwable) {
            File(imagesDir, "_missing")
        }
    }

    fun imageSize(context: Context, uri: Uri): Long {
        return try {
            var size = -1L
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (idx >= 0) size = c.getLong(idx)
                }
            }
            if (size <= 0L) {
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        total += n
                    }
                    size = total
                }
            }
            if (size > 0L) size else 0L
        } catch (_: Throwable) {
            0L
        }
    }

    fun importImage(context: Context, uri: Uri, compressLarge: Boolean = true): String? {
        return try {
            val mime = context.contentResolver.getType(uri).orEmpty()
            var ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("gif") -> "gif"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                else -> "png"
            }
            val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            var data: ByteArray? = null
            if (compressLarge && ext != "gif" && ImageTools.shouldCompress(original.size.toLong())) {
                val tmp = File(imagesDir, "src-${UUID.randomUUID()}.tmp")
                try {
                    tmp.writeBytes(original)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(tmp.absolutePath, bounds)
                    val (tw, th) = ImageTools.targetSize(bounds.outWidth, bounds.outHeight)
                    if (tw > 0 && th > 0) {
                        var sample = 1
                        while (bounds.outWidth / (sample * 2) >= tw && bounds.outHeight / (sample * 2) >= th) {
                            sample *= 2
                        }
                        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                        val decoded = BitmapFactory.decodeFile(tmp.absolutePath, decodeOpts)
                        if (decoded != null) {
                            val scaled = if (decoded.width == tw && decoded.height == th) decoded else Bitmap.createScaledBitmap(decoded, tw, th, true)
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                            val compressed = out.toByteArray()
                            if (compressed.size < original.size) {
                                data = compressed
                                ext = "jpg"
                            }
                            if (scaled !== decoded) scaled.recycle()
                            decoded.recycle()
                        }
                    }
                } finally {
                    tmp.delete()
                }
            }
            val finalBytes = data ?: original
            val name = "img-${UUID.randomUUID()}.$ext"
            val target = File(imagesDir, name)
            imagesDir.mkdirs()
            val tmp = File(imagesDir, "$name.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(finalBytes)
                out.flush()
                try { out.fd.sync() } catch (_: Throwable) {}
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            "images/$name"
        } catch (_: Throwable) {
            null
        }
    }

    fun listImages(): List<File> {
        return try {
            imagesDir.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") && !f.name.startsWith(".") }
                ?.sortedByDescending { it.lastModified() } ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun deleteImage(path: String): Boolean {
        return try {
            val rel = path.trim().removePrefix("images/")
            if (rel.isEmpty() || rel.contains("..") || rel.contains('/') || rel.contains('\\')) return false
            File(imagesDir, rel).delete()
        } catch (_: Throwable) {
            false
        }
    }

    fun loadSyncBase(): MutableMap<String, String> {
        val map = mutableMapOf<String, String>()
        if (!syncBaseFile.exists()) return map
        return try {
            val root = JSONObject(syncBaseFile.readText())
            val entries = root.optJSONObject("entries") ?: return map
            val keys = entries.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = entries.optString(k, "")
            }
            map
        } catch (_: Throwable) {
            mutableMapOf()
        }
    }

    fun saveSyncBase(entries: Map<String, String>) {
        try {
            val root = JSONObject()
            val obj = JSONObject()
            for ((k, v) in entries) obj.put(k, v)
            root.put("entries", obj)
            atomicWriteText(syncBaseFile, root.toString())
        } catch (_: Throwable) {
        }
    }

    private fun atomicWriteText(target: File, text: String, sync: Boolean = true) {
        try {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".tmp")
            FileOutputStream(tmp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                if (sync) try {
                    out.fd.sync()
                } catch (_: Throwable) {
                }
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeText(text, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Throwable) {
        }
    }
}
