package com.linuxwff.jianmo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.linuxwff.jianmo.data.AppPreferences
import com.linuxwff.jianmo.data.ArticleMeta
import com.linuxwff.jianmo.data.WorkspaceRepository
import com.linuxwff.jianmo.editor.MarkdownTools
import com.linuxwff.jianmo.sync.SyncEngine
import com.linuxwff.jianmo.sync.SyncException
import com.linuxwff.jianmo.sync.SyncResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppScreen { Home, Settings, Sync, TimeMachine }

data class EditorPosition(
    val articleId: String = "",
    val textScroll: Int = 0,
    val textCursor: Int = 0,
    val mdIndex: Int = 0,
    val mdOffset: Int = 0,
    val mdActiveIndex: Int = -1,
    val mdSelStart: Int = 0,
    val mdSelEnd: Int = 0,
    val editing: Boolean = true,
)

class AppState(context: Context) {
    val appContext: Context = context.applicationContext
    val repo = WorkspaceRepository(appContext)
    val prefs = AppPreferences(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val deviceLabel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android" }

    val articles = mutableStateListOf<ArticleMeta>()
    val volumes = mutableStateListOf<String>()

    var loaded by mutableStateOf(false)
    var currentId by mutableStateOf<String?>(null)
    var screen by mutableStateOf(AppScreen.Home)
    var syncEpoch by mutableIntStateOf(0)
    var syncRunning by mutableStateOf(false)
    var currentMarkdownProvider: (() -> String?)? = null
    var dualPane by mutableStateOf(false)
    var imeVisible by mutableStateOf(false)
    var secondEditorMode by mutableStateOf(false)
    var secondHintPending by mutableStateOf(false)
    val editorPositions = mutableMapOf<Boolean, EditorPosition>()

    val activeArticleId: String?
        get() = if (secondEditorMode) (secondArticleId ?: currentId) else currentId

    fun editorPosition(second: Boolean, articleId: String): EditorPosition =
        editorPositions[second]?.takeIf { it.articleId == articleId } ?: EditorPosition(articleId = articleId)

    fun saveEditorPosition(second: Boolean, pos: EditorPosition) {
        editorPositions[second] = pos
    }

    fun toggleSecondEditor() {
        if (secondEditorMode) {
            secondEditorMode = false
            return
        }
        val cur = currentId
        var candidate = secondArticleId?.takeIf { id ->
            id != cur && articles.any { it.id == id && !it.deleted }
        }
        if (candidate == null) {
            candidate = visibleArticles.firstOrNull { it.id != cur }?.id ?: cur
        }
        secondArticleId = candidate
        secondHintPending = true
        secondEditorMode = true
    }
    var appLocked by mutableStateOf(prefs.appLock)
    private var backgroundAt: Long = 0L
    var secondArticleId by mutableStateOf<String?>(null)

    private var librarySaveJob: Job? = null
    private var autoSyncJob: Job? = null
    private val bodyWriteLock = Any()
    private val bodyCharCounts = HashMap<String, Int>()
    private val pendingImports = ArrayDeque<Pair<String, String>>()

    private val visibleArticlesDerived = derivedStateOf {
        articles.filter { !it.deleted }.sortedByDescending { it.updatedAt }
    }
    val visibleArticles: List<ArticleMeta>
        get() = visibleArticlesDerived.value

    private val allVolumeNamesDerived = derivedStateOf {
        val merged = LinkedHashSet<String>()
        merged.addAll(volumes.map { it.trim() }.filter { it.isNotEmpty() })
        articles.forEach { val v = it.volume.trim(); if (v.isNotEmpty()) merged.add(v) }
        merged.sorted()
    }

    val currentArticle: ArticleMeta?
        get() = activeArticleId?.let { id -> articles.firstOrNull { it.id == id && !it.deleted } }

    init {
        scope.launch { initialLoad() }
    }

    private suspend fun initialLoad() {
        val loadedPair = withContext(Dispatchers.IO) {
            val list = repo.loadLibrary()
            val vols = repo.loadVolumes()
            for (a in list) {
                val v = a.volume.trim()
                if (v.isNotEmpty() && v !in vols) vols.add(v)
            }
            if (vols.isNotEmpty()) repo.saveVolumes(vols)
            list to vols
        }
        bodyCharCounts.clear()
        articles.clear()
        articles.addAll(loadedPair.first)
        volumes.clear()
        volumes.addAll(loadedPair.second)
        if (articles.none { !it.deleted }) {
            createArticleInternal(title = "", select = true)
        } else {
            currentId = visibleArticles.firstOrNull()?.id
        }
        loaded = true
    }

    fun onAppBackground() {
        backgroundAt = System.currentTimeMillis()
    }

    fun onAppForeground() {
        if (prefs.appLock && !appLocked && backgroundAt > 0L &&
            System.currentTimeMillis() - backgroundAt >= 3 * 60 * 1000L
        ) {
            appLocked = true
        }
    }

    fun selectArticle(id: String) {
        if (secondEditorMode) {
            if (secondArticleId == id) return
            secondArticleId = id
        } else {
            if (currentId == id) return
            currentId = id
        }
    }

    fun createArticle() {
        createArticleInternal(title = "", select = true)
    }

    private fun createArticleInternal(title: String, select: Boolean) {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val meta = ArticleMeta(id = id, title = title, createdAt = now, updatedAt = now, deleted = false)
        articles.add(meta)
        scope.launch {
            withContext(Dispatchers.IO) {
                repo.writeBody(id, "")
                repo.saveLibrary(articles.toList())
            }
        }
        if (select) {
            if (secondEditorMode) secondArticleId = id else currentId = id
        }
    }

    fun updateTitle(id: String, title: String) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        if (articles[idx].title == title) return
        articles[idx] = articles[idx].copy(title = title, updatedAt = System.currentTimeMillis())
        scheduleLibrarySave()
        scheduleAutoSync()
    }

    fun setFormat(id: String, format: String) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        val normalized = if (format == "markdown") "markdown" else "text"
        if (articles[idx].format == normalized) return
        articles[idx] = articles[idx].copy(format = normalized)
        scheduleLibrarySave()
    }

    fun reloadFromDisk() {
        scope.launch {
            val loadedPair = withContext(Dispatchers.IO) {
                val list = repo.loadLibrary()
                val vols = repo.loadVolumes()
                var volumesChanged = false
                for (a in list) {
                    val v = a.volume.trim()
                    if (v.isNotEmpty() && v !in vols) {
                        vols.add(v)
                        volumesChanged = true
                    }
                }
                if (volumesChanged) repo.saveVolumes(vols)
                list to vols
            }
            val list = loadedPair.first
            bodyCharCounts.clear()
            articles.clear()
            articles.addAll(list)
            volumes.clear()
            volumes.addAll(loadedPair.second)
            if (articles.none { !it.deleted }) {
                createArticleInternal(title = "", select = true)
            } else {
                currentId = visibleArticles.firstOrNull()?.id
            }
            loaded = true
            syncEpoch++
        }
    }

    fun importTextDocument(title: String, body: String) {
        if (appLocked) {
            if (pendingImports.size < 20) pendingImports.addLast(title to body)
            return
        }
        importTextDocumentNow(title, body)
    }

    fun onUnlocked() {
        appLocked = false
        while (pendingImports.isNotEmpty()) {
            val (title, body) = pendingImports.removeFirst()
            importTextDocumentNow(title, body)
        }
    }

    private fun importTextDocumentNow(title: String, body: String) {
        scope.launch {
            var waited = 0
            while (!loaded && waited < 5000) {
                delay(30)
                waited += 30
            }
            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            val cleanTitle = title.trim().ifBlank { "导入文章" }
            val meta = ArticleMeta(id = id, title = cleanTitle, createdAt = now, updatedAt = now, deleted = false, format = "text")
            articles.add(meta)
            withContext(Dispatchers.IO) {
                repo.writeBody(id, body)
                if (body.isNotBlank()) repo.appendHistory(id, body)
                repo.saveLibrary(articles.toList())
            }
            currentId = id
            toast("已导入《$cleanTitle》")
        }
    }

    fun importFromUri(uri: Uri) {
        scope.launch {
            try {
                var displayName = "导入文章"
                appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val full = cursor.getString(idx)
                            if (!full.isNullOrBlank()) {
                                displayName = full.substringBeforeLast('.').ifBlank { "导入文章" }
                            }
                        }
                    }
                }
                val bytes = withContext(Dispatchers.IO) {
                    val out = java.io.ByteArrayOutputStream()
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        val buf = ByteArray(8192)
                        var total = 0
                        val maxBytes = 5 * 1024 * 1024
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            if (total + n > maxBytes) break
                            out.write(buf, 0, n)
                            total += n
                        }
                    }
                    out.toByteArray()
                }
                val text = String(bytes, Charsets.UTF_8)
                importTextDocument(displayName, text)
            } catch (_: Throwable) {
                toast("导入失败")
            }
        }
    }

    fun setArticleVolume(id: String, volume: String) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        val normalized = volume.trim()
        if (articles[idx].volume == normalized) return
        articles[idx] = articles[idx].copy(volume = normalized)
        if (normalized.isNotEmpty() && normalized !in volumes) {
            volumes.add(normalized)
            persistVolumes()
        }
        scheduleLibrarySave()
        scheduleAutoSync()
    }

    fun initManualOrder() {
        val visible = visibleArticles
        for (i in visible.indices) {
            val meta = visible[i]
            val idx = articles.indexOfFirst { it.id == meta.id }
            if (idx >= 0) {
                articles[idx] = articles[idx].copy(manualOrder = (visible.size - i).toLong())
            }
        }
        scheduleLibrarySave()
    }

    fun moveManualOrder(id: String, delta: Int) {
        val sorted = visibleArticles.sortedWith(
            compareByDescending<ArticleMeta> { it.manualOrder }.thenByDescending { it.updatedAt }
        )
        val idx = sorted.indexOfFirst { it.id == id }
        val swapIdx = idx + delta
        if (idx < 0 || swapIdx < 0 || swapIdx >= sorted.size) return
        val a = sorted[idx]
        val b = sorted[swapIdx]
        val ai = articles.indexOfFirst { it.id == a.id }
        val bi = articles.indexOfFirst { it.id == b.id }
        if (ai < 0 || bi < 0) return
        val aOrder = a.manualOrder
        val bOrder = b.manualOrder
        val newA = if (aOrder == bOrder) bOrder + delta else bOrder
        val newB = if (aOrder == bOrder) aOrder - delta else aOrder
        val fixedA = if (delta < 0) maxOf(aOrder - 1, bOrder - 1) else bOrder
        // assign unique descending orders based on current sorted positions with swap
        val orders = sorted.map { it.manualOrder }.toMutableList()
        if (orders[idx] == orders[swapIdx]) {
            for (i in orders.indices) orders[i] = (orders.size - i).toLong()
            val tmp = orders[idx]; orders[idx] = orders[swapIdx]; orders[swapIdx] = tmp
        } else {
            val tmp = orders[idx]; orders[idx] = orders[swapIdx]; orders[swapIdx] = tmp
        }
        sorted.forEachIndexed { i, meta ->
            val mi = articles.indexOfFirst { it.id == meta.id }
            if (mi >= 0) articles[mi] = articles[mi].copy(manualOrder = orders[i])
        }
        scheduleLibrarySave()
    }

    fun autoChapterNames(onDone: (Int) -> Unit = {}) {
        scope.launch {
            val targets = visibleArticles.filter { it.title.isBlank() }
            if (targets.isEmpty()) {
                onDone(0)
                return@launch
            }
            var count = 0
            for (meta in targets) {
                val body = withContext(Dispatchers.IO) { repo.readBody(meta.id) }
                val first = body.lineSequence()
                    .map { it.trim().trimStart('#', '>', '-', '*', '+', ' ').trim() }
                    .firstOrNull { it.isNotEmpty() }
                if (first != null) {
                    val idx = articles.indexOfFirst { it.id == meta.id }
                    if (idx >= 0) {
                        articles[idx] = articles[idx].copy(title = first.take(20))
                        count++
                    }
                }
            }
            if (count > 0) scheduleLibrarySave()
            onDone(count)
        }
    }

    fun createVolume(name: String): Boolean {
        val normalized = name.trim()
        if (normalized.isEmpty() || normalized in volumes) return false
        volumes.add(normalized)
        volumes.sort()
        persistVolumes()
        scheduleAutoSync()
        return true
    }

    fun renameVolume(oldName: String, newName: String): Boolean {
        val old = oldName.trim()
        val next = newName.trim()
        if (old.isEmpty() || next.isEmpty() || old == next) return false
        if (next in volumes && next != old) return false
        val idx = volumes.indexOf(old)
        if (idx >= 0) volumes[idx] = next else volumes.add(next)
        volumes.sort()
        var changed = false
        for (i in articles.indices) {
            if (articles[i].volume.trim() == old) {
                articles[i] = articles[i].copy(volume = next)
                changed = true
            }
        }
        persistVolumes()
        if (changed) scheduleLibrarySave()
        scheduleAutoSync()
        return true
    }

    fun deleteVolume(name: String): Boolean {
        val target = name.trim()
        if (target.isEmpty()) return false
        val removed = volumes.remove(target)
        var changed = false
        for (i in articles.indices) {
            if (articles[i].volume.trim() == target) {
                articles[i] = articles[i].copy(volume = "")
                changed = true
            }
        }
        if (!removed && !changed) return false
        persistVolumes()
        if (changed) scheduleLibrarySave()
        scheduleAutoSync()
        return true
    }

    fun allVolumeNames(): List<String> = allVolumeNamesDerived.value

    private fun persistVolumes() {
        val snapshot = volumes.toList()
        scope.launch {
            withContext(Dispatchers.IO) { repo.saveVolumes(snapshot) }
        }
    }

    fun deleteEmptyArticles(onDone: (Int) -> Unit = {}) {
        scope.launch {
            val snapshot = visibleArticles
            val empties = withContext(Dispatchers.IO) {
                snapshot.filter { it.title.isBlank() && repo.readBody(it.id).isBlank() }
            }
            if (empties.isEmpty()) {
                onDone(0)
                return@launch
            }
            val ids = empties.map { it.id }.toSet()
            val now = System.currentTimeMillis()
            for (i in articles.indices) {
                if (articles[i].id in ids && !articles[i].deleted) {
                    articles[i] = articles[i].copy(deleted = true, updatedAt = now)
                }
            }
            if (currentId in ids) {
                val next = visibleArticles.firstOrNull()
                if (next != null) currentId = next.id else createArticleInternal(title = "", select = true)
            }
            scheduleLibrarySave()
            scheduleAutoSync()
            onDone(empties.size)
        }
    }

    fun setLocked(id: String, locked: Boolean) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        if (articles[idx].locked == locked) return
        articles[idx] = articles[idx].copy(locked = locked)
        scheduleLibrarySave()
    }

    fun saveBody(id: String, markdown: String) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        if (articles[idx].deleted) return
        articles[idx] = articles[idx].copy(updatedAt = System.currentTimeMillis())
        scope.launch {
            withContext(Dispatchers.IO) {
                persistBody(id, markdown)
            }
            scheduleLibrarySave()
            scheduleAutoSync()
        }
    }

    private fun persistBody(id: String, markdown: String) {
        synchronized(bodyWriteLock) {
            val newCount = markdown.count { !it.isWhitespace() }
            val oldCount = bodyCharCounts[id] ?: repo.readBody(id).let { old ->
                old.count { !it.isWhitespace() }.also { bodyCharCounts[id] = it }
            }
            repo.writeBody(id, markdown)
            bodyCharCounts[id] = newCount
            repo.appendHistory(id, markdown)
            val added = newCount - oldCount
            if (added > 0) repo.addWritingStat(added)
        }
    }

    fun deleteArticle(id: String) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        val now = System.currentTimeMillis()
        articles[idx] = articles[idx].copy(deleted = true, updatedAt = now)
        if (currentId == id) {
            val next = visibleArticles.firstOrNull()
            if (next != null) {
                currentId = next.id
            } else {
                createArticleInternal(title = "", select = true)
            }
        }
        scheduleLibrarySave()
        scheduleAutoSync()
    }

    fun restoreArticle(id: String) {
        val idx = articles.indexOfFirst { it.id == id }
        if (idx < 0) return
        articles[idx] = articles[idx].copy(deleted = false, updatedAt = System.currentTimeMillis())
        if (currentArticle == null) currentId = id
        scheduleLibrarySave()
        scheduleAutoSync()
    }

    fun purgeArticle(id: String) {
        val idx = articles.indexOfFirst { it.id == id && it.deleted }
        if (idx < 0) return
        articles.removeAt(idx)
        scope.launch {
            withContext(Dispatchers.IO) {
                repo.deleteBodyFile(id)
                repo.deleteHistory(id)
                repo.saveLibrary(articles.toList())
            }
            scheduleAutoSync()
        }
    }

    fun clearTrash() {
        val removed = articles.filter { it.deleted }
        if (removed.isEmpty()) return
        for (i in articles.indices.reversed()) {
            if (articles[i].deleted) articles.removeAt(i)
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                removed.forEach {
                    repo.deleteBodyFile(it.id)
                    repo.deleteHistory(it.id)
                }
                repo.saveLibrary(articles.toList())
            }
            scheduleAutoSync()
        }
        toast("废纸篓已清空")
    }

    fun shareText(subject: String, text: String) {
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(Intent.createChooser(send, "分享正文").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            toast("没有可用的分享目标")
        }
    }

    private fun scheduleLibrarySave() {
        librarySaveJob?.cancel()
        librarySaveJob = scope.launch {
            delay(350)
            val snapshot = articles.toList()
            withContext(Dispatchers.IO) {
                repo.saveLibrary(snapshot)
            }
        }
    }

    private fun scheduleAutoSync() {
        if (!prefs.autoSync) return
        if (prefs.webdavUrl.isBlank()) return
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(4000)
            startSync(manual = false)
        }
    }

    fun flushCurrentBody() {
        val id = currentId ?: return
        val md = currentMarkdownProvider?.invoke() ?: return
        val snapshot = articles.toList()
        scope.launch {
            withContext(Dispatchers.IO) {
                persistBody(id, md)
                repo.saveLibrary(snapshot)
            }
        }
    }

    fun copyText(label: String, text: String) {
        try {
            val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            toast("已复制$label")
        } catch (_: Throwable) {
            toast("复制失败")
        }
    }

    fun copyBodyText(plainText: String) {
        val text = if (prefs.copyAddBlankLine) addBlankLines(plainText) else plainText
        copyText("正文内容", text)
    }

    fun copyTitleAndBody(title: String, plainText: String) {
        val body = if (prefs.copyAddBlankLine) addBlankLines(plainText) else plainText
        copyText("标题和正文", MarkdownTools.combineTitleBody(title, body))
    }

    fun toast(message: String) {
        scope.launch {
            Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun startSync(manual: Boolean = true) {
        if (syncRunning) {
            if (manual) toast("正在同步中…")
            return
        }
        if (prefs.webdavUrl.isBlank()) {
            if (manual) toast("请先在设置中填写 WebDAV 地址")
            return
        }
        autoSyncJob?.cancel()
        syncRunning = true
        scope.launch {
            val md = currentMarkdownProvider?.invoke()
            val id = currentId
            if (id != null && md != null) {
                val changed = withContext(Dispatchers.IO) { repo.readBody(id) != md }
                if (changed) {
                    articles.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { idx ->
                        articles[idx] = articles[idx].copy(updatedAt = System.currentTimeMillis())
                    }
                    withContext(Dispatchers.IO) {
                        persistBody(id, md)
                    }
                }
            }
            val snapshot = articles.toList()
            withContext(Dispatchers.IO) {
                repo.saveLibrary(snapshot)
            }

            val result: Result<SyncResult> = withContext(Dispatchers.IO) {
                try {
                    val engine = SyncEngine(repo, deviceLabel)
                    Result.success(engine.sync(prefs.webdavUrl, prefs.webdavUser, prefs.webdavPassword))
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }

            result.onSuccess { r ->
                prefs.setLastSync(System.currentTimeMillis(), r.message)
                val list = withContext(Dispatchers.IO) { repo.loadLibrary() }
                bodyCharCounts.clear()
                articles.clear()
                articles.addAll(list)
                val active = currentId?.let { cid -> articles.firstOrNull { it.id == cid && !it.deleted } }
                if (active == null) {
                    val next = visibleArticles.firstOrNull()
                    if (next != null) {
                        currentId = next.id
                    } else {
                        createArticleInternal(title = "", select = true)
                    }
                }
                if (r.downloaded > 0 || r.conflicts > 0) {
                    syncEpoch++
                }
                if (manual) toast(r.message)
            }.onFailure { t ->
                val msg = when (t) {
                    is SyncException -> t.message ?: "同步失败"
                    else -> t.message ?: "同步失败"
                }
                prefs.setLastSync(System.currentTimeMillis(), "同步失败：$msg")
                if (manual) toast("同步失败：$msg")
            }
            syncRunning = false
        }
    }

    companion object {
        fun addBlankLines(text: String): String {
            val lines = text.lines()
            if (lines.size <= 1) return text
            val out = ArrayList<String>(lines.size * 2)
            for (i in lines.indices) {
                val line = lines[i]
                out.add(line)
                if (line.isNotBlank() && i < lines.lastIndex && lines[i + 1].isNotBlank()) {
                    out.add("")
                }
            }
            return out.joinToString("\n")
        }
    }
}
