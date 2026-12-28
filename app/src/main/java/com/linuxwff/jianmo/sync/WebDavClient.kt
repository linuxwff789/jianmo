package com.linuxwff.jianmo.sync

import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class WebDavClient(
    rawBaseUrl: String,
    private val user: String,
    private val password: String,
) {
    private val base: String = normalizeBase(rawBaseUrl)
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun normalizeBase(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return ""
        if (!s.contains("://")) s = "https://$s"
        if (!s.startsWith("https://", ignoreCase = true)) return ""
        if (s.any { it.isWhitespace() }) return ""
        return s.trimEnd('/') + "/"
    }

    fun isConfigured(): Boolean = base.isNotEmpty()

    private fun url(path: String): String = base + path.trimStart('/')

    private fun Request.Builder.withAuth(): Request.Builder {
        if (user.isNotEmpty() || password.isNotEmpty()) {
            header("Authorization", Credentials.basic(user, password, Charsets.UTF_8))
        }
        return header("User-Agent", "JianMo/0.1 (Android)")
    }

    fun get(path: String): Pair<Int, String?> {
        val request = Request.Builder()
            .url(url(path))
            .withAuth()
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        client.newCall(request).execute().use { resp ->
            val code = resp.code
            val body = if (code == 200) readLimitedBody(resp) else null
            return code to body
        }
    }

    private fun readLimitedBody(resp: okhttp3.Response, maxBytes: Long = 8L * 1024 * 1024): String {
        val body = resp.body ?: return ""
        if (body.contentLength() > maxBytes) throw java.io.IOException("服务器响应过大")
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        body.source().use { source ->
            while (true) {
                val n = source.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) throw java.io.IOException("服务器响应过大")
                out.write(buf, 0, n)
            }
        }
        return out.toString("UTF-8")
    }

    fun put(path: String, bytes: ByteArray, mediaType: String = "text/markdown; charset=utf-8"): Int {
        val request = Request.Builder()
            .url(url(path))
            .withAuth()
            .put(bytes.toRequestBody(mediaType.toMediaType()))
            .build()
        client.newCall(request).execute().use { return it.code }
    }

    fun delete(path: String): Int {
        val request = Request.Builder()
            .url(url(path))
            .withAuth()
            .delete()
            .build()
        client.newCall(request).execute().use { return it.code }
    }

    fun mkcol(path: String): Int {
        val request = Request.Builder()
            .url(url(path))
            .withAuth()
            .method("MKCOL", null)
            .build()
        client.newCall(request).execute().use { return it.code }
    }

    fun ensureCollections() {
        try {
            mkcol("")
        } catch (_: Throwable) {
        }
        try {
            mkcol("articles")
        } catch (_: Throwable) {
        }
    }
}
