package com.linuxwff.jianmo.sync

import com.linuxwff.jianmo.data.ArticleMeta
import com.linuxwff.jianmo.data.WorkspaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class SyncEngine(
    private val repo: WorkspaceRepository,
    private val deviceName: String,
) {
    suspend fun testConnection(url: String, user: String, pass: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val client = WebDavClient(url, user, pass)
                if (!client.isConfigured()) {
                    return@withContext Result.failure(SyncException("请先填写 HTTPS WebDAV 地址"))
                }
                val (code, _) = client.get("manifest.json")
                when (code) {
                    in 200..299, 404 -> Result.success(Unit)
                    401, 403 -> Result.failure(SyncException("认证失败（HTTP $code）"))
                    else -> Result.failure(SyncException("服务器返回 HTTP $code"))
                }
            } catch (t: Throwable) {
                Result.failure(SyncException(t.message ?: "连接失败"))
            }
        }

    suspend fun sync(url: String, user: String, pass: String): SyncResult =
        withContext(Dispatchers.IO) {
            val client = WebDavClient(url, user, pass)
            if (!client.isConfigured()) throw SyncException("请先配置 HTTPS WebDAV 地址")

            client.ensureCollections()

            val (manifestCode, manifestBody) = client.get("manifest.json")
            val remote: SyncManifest = when (manifestCode) {
                200 -> try {
                    SyncManifest.fromJson(manifestBody ?: "{}")
                } catch (_: Throwable) {
                    throw SyncException("远端 manifest 解析失败")
                }
                404 -> SyncManifest()
                401, 403 -> throw SyncException("WebDAV 认证失败（HTTP $manifestCode）")
                else -> throw SyncException("读取远端 manifest 失败（HTTP $manifestCode）")
            }

            val localMap = repo.loadLibrary().associateBy { it.id }.toMutableMap()
            val remoteMap = remote.entries.toMutableMap()
            val baseMap = repo.loadSyncBase().toMutableMap()
            val localVolumes = repo.loadVolumes().toMutableList()

            var uploaded = 0
            var downloaded = 0
            var conflicts = 0

            val ids = (localMap.keys + remoteMap.keys).toSortedSet()

            for (id in ids) {
                val lm = localMap[id]
                val re = remoteMap[id]
                val base = baseMap[id]

                if (lm == null && re == null) continue

                if (lm == null) {
                    // Remote only.
                    if (re!!.deleted) {
                        localMap[id] = ArticleMeta(id = id, title = re.title, createdAt = re.updatedAt, updatedAt = re.updatedAt, deleted = true, volume = re.volume)
                        baseMap[id] = re.contentHash
                    } else {
                        val (code, body) = client.get("articles/$id.md")
                        if (code != 200) throw SyncException("下载文章失败（HTTP $code）")
                        val text = body ?: ""
                        localMap[id] = ArticleMeta(id = id, title = re.title, createdAt = re.updatedAt, updatedAt = re.updatedAt, deleted = false, volume = re.volume)
                        repo.writeBody(id, text)
                        baseMap[id] = re.contentHash
                        downloaded++
                    }
                    continue
                }

                if (re == null) {
                    // Local only.
                    val body = repo.readBody(id)
                    val lh = localHash(lm, body)
                    if (!lm.deleted) {
                        putArticle(client, id, body)
                        remoteMap[id] = ManifestEntry(id, lm.title, lh, lm.updatedAt, false, lm.volume)
                        uploaded++
                    } else {
                        remoteMap[id] = ManifestEntry(id, lm.title, lh, lm.updatedAt, true, lm.volume)
                    }
                    baseMap[id] = lh
                    continue
                }

                // Both sides exist.
                val body = repo.readBody(id)
                val lh = localHash(lm, body)
                val rHash = re.contentHash
                val lBase = base != null && base == lh
                val rBase = base != null && base == rHash

                when {
                    lm.deleted && re.deleted -> {
                        localMap[id] = lm.copy(title = re.title, deleted = true, updatedAt = re.updatedAt)
                        baseMap[id] = rHash
                    }

                    lm.deleted && !re.deleted -> {
                        if (rBase) {
                            deleteArticle(client, id)
                            remoteMap[id] = ManifestEntry(id, lm.title, lh, lm.updatedAt, true, lm.volume)
                            baseMap[id] = lh
                        } else {
                            val (code, remoteBody) = client.get("articles/$id.md")
                            if (code != 200) throw SyncException("下载文章失败（HTTP $code）")
                            val text = remoteBody ?: ""
                            localMap[id] = lm.copy(title = re.title, updatedAt = re.updatedAt, deleted = false, volume = if (re.volume.isNotBlank()) re.volume else lm.volume)
                            repo.writeBody(id, text)
                            baseMap[id] = rHash
                            downloaded++
                        }
                    }

                    !lm.deleted && re.deleted -> {
                        if (lBase) {
                            localMap[id] = lm.copy(title = re.title, updatedAt = re.updatedAt, deleted = true, volume = if (re.volume.isNotBlank()) re.volume else lm.volume)
                            baseMap[id] = rHash
                        } else {
                            putArticle(client, id, body)
                            remoteMap[id] = ManifestEntry(id, lm.title, lh, lm.updatedAt, false, lm.volume)
                            baseMap[id] = lh
                            uploaded++
                        }
                    }

                    else -> {
                        when {
                            lh == rHash -> {
                                var lm2 = lm
                                if (lm2.updatedAt < re.updatedAt) lm2 = lm2.copy(updatedAt = re.updatedAt)
                                if (lm2.volume != re.volume) {
                                    when {
                                        lm2.volume.isNotBlank() && re.volume.isBlank() ->
                                            remoteMap[id] = re.copy(volume = lm2.volume)
                                        re.volume.isNotBlank() && lm2.volume.isBlank() ->
                                            lm2 = lm2.copy(volume = re.volume)
                                        lm2.updatedAt >= re.updatedAt ->
                                            remoteMap[id] = re.copy(volume = lm2.volume)
                                        else ->
                                            lm2 = lm2.copy(volume = re.volume)
                                    }
                                }
                                localMap[id] = lm2
                                baseMap[id] = lh
                            }

                            lBase && !rBase -> {
                                val (code, remoteBody) = client.get("articles/$id.md")
                                if (code != 200) throw SyncException("下载文章失败（HTTP $code）")
                                val text = remoteBody ?: ""
                                localMap[id] = lm.copy(title = re.title, updatedAt = re.updatedAt, volume = if (re.volume.isNotBlank()) re.volume else lm.volume)
                                repo.writeBody(id, text)
                                baseMap[id] = rHash
                                downloaded++
                            }

                            !lBase && rBase -> {
                                putArticle(client, id, body)
                                remoteMap[id] = ManifestEntry(id, lm.title, lh, lm.updatedAt, false, lm.volume)
                                baseMap[id] = lh
                                uploaded++
                            }

                            else -> {
                                // Both changed (or first sync mismatch): keep both.
                                val (code, remoteBody) = client.get("articles/$id.md")
                                if (code != 200) throw SyncException("下载文章失败（HTTP $code）")
                                val remoteText = remoteBody ?: ""
                                val now = System.currentTimeMillis()
                                val conflictId = UUID.randomUUID().toString()
                                val baseTitle = re.title.ifBlank { lm.title.ifBlank { "未命名" } }
                                val conflictTitle = "$baseTitle（冲突副本 $deviceName ${formatTime(now)}）"
                                val conflictHash = activeHash(conflictTitle, remoteText)
                                localMap[conflictId] = ArticleMeta(id = conflictId, title = conflictTitle, createdAt = now, updatedAt = now, deleted = false, volume = lm.volume)
                                repo.writeBody(conflictId, remoteText)
                                putArticle(client, conflictId, remoteText)
                                remoteMap[conflictId] = ManifestEntry(conflictId, conflictTitle, conflictHash, now, false, lm.volume)
                                baseMap[conflictId] = conflictHash
                                // Local version stays canonical on this device.
                                putArticle(client, id, body)
                                remoteMap[id] = ManifestEntry(id, lm.title, lh, lm.updatedAt, false, lm.volume)
                                baseMap[id] = lh
                                conflicts++
                                uploaded++
                            }
                        }
                    }
                }
            }

            val mergedVolumes = LinkedHashSet<String>()
            mergedVolumes.addAll(localVolumes.map { it.trim() }.filter { it.isNotEmpty() })
            mergedVolumes.addAll(remote.volumes.map { it.trim() }.filter { it.isNotEmpty() })
            localMap.values.forEach { val v = it.volume.trim(); if (v.isNotEmpty()) mergedVolumes.add(v) }
            remoteMap.values.forEach { val v = it.volume.trim(); if (v.isNotEmpty()) mergedVolumes.add(v) }
            val finalVolumes = mergedVolumes.sorted()
            val newManifest = SyncManifest(
                entries = remoteMap,
                generatedAt = System.currentTimeMillis(),
                device = deviceName,
                volumes = finalVolumes,
            )
            val manifestPutCode = client.put(
                "manifest.json",
                newManifest.toJson().toByteArray(Charsets.UTF_8),
                "application/json; charset=utf-8",
            )
            if (manifestPutCode !in 200..299) {
                throw SyncException("上传 manifest 失败（HTTP $manifestPutCode）")
            }

            // Persist local bookkeeping only after the remote manifest is safely updated.
            repo.saveLibrary(localMap.values.sortedByDescending { it.updatedAt })
            repo.saveVolumes(finalVolumes)
            repo.saveSyncBase(baseMap)

            SyncResult(
                uploaded = uploaded,
                downloaded = downloaded,
                conflicts = conflicts,
                message = "同步完成：上传 $uploaded，下载 $downloaded，冲突 $conflicts",
            )
        }

    private fun putArticle(client: WebDavClient, id: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        var code = client.put("articles/$id.md", bytes)
        if (code == 409) {
            try {
                client.mkcol("articles")
            } catch (_: Throwable) {
            }
            code = client.put("articles/$id.md", bytes)
        }
        if (code !in 200..299) throw SyncException("上传文章失败（HTTP $code）")
    }

    private fun deleteArticle(client: WebDavClient, id: String) {
        val code = client.delete("articles/$id.md")
        if (code != 404 && code !in 200..299) throw SyncException("删除远端文章失败（HTTP $code）")
    }

    private fun formatTime(ts: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
}
