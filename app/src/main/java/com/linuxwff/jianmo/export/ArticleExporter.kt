package com.linuxwff.jianmo.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import com.linuxwff.jianmo.editor.MarkdownTools
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ArticleExporter {
    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

    fun exportMergedMarkdown(context: Context, bookName: String, content: String): String? {
        return try {
            val safeName = MarkdownTools.safeFileName(bookName).ifBlank { "合书" }
            val displayName = "简墨-$safeName-${timestamp()}.md"
            saveToDownloads(context, displayName, "text/markdown") { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun exportLongImage(context: Context, title: String, body: String): String? {
        return try {
            val safeTitle = MarkdownTools.safeFileName(title)
            val displayName = "简墨-$safeTitle-${timestamp()}.png"
            val width = 1080
            val margin = 56f
            val contentWidth = (width - margin * 2).toInt()
            val textColor = 0xFF111111.toInt()
            val titlePaint = TextPaint().apply {
                isAntiAlias = true
                color = textColor
                textSize = 62f
                typeface = Typeface.DEFAULT_BOLD
            }
            val bodyPaint = TextPaint().apply {
                isAntiAlias = true
                color = textColor
                textSize = 40f
            }
            fun buildLayout(text: String, paint: TextPaint): StaticLayout =
                StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.5f)
                    .setIncludePad(false)
                    .build()

            val titleText = title.ifBlank { "未命名" }
            val titleLayout = buildLayout(titleText, titlePaint)
            val bodyLayout = buildLayout(body, bodyPaint)
            var height = margin + titleLayout.height + 26f + bodyLayout.height + margin
            if (height < 400f) height = 400f
            val maxHeight = 12000f
            val scale = if (height > maxHeight) maxHeight / height else 1f
            val bitmap = Bitmap.createBitmap(
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            canvas.scale(scale, scale)
            canvas.translate(margin, margin)
            titleLayout.draw(canvas)
            canvas.translate(0f, titleLayout.height + 26f)
            bodyLayout.draw(canvas)
            saveToDownloads(context, displayName, "image/png") { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }.also { bitmap.recycle() }
        } catch (_: Throwable) {
            null
        }
    }

    fun exportPdf(context: Context, title: String, body: String): String? {
        return try {
            val safeTitle = MarkdownTools.safeFileName(title)
            val displayName = "简墨-$safeTitle-${timestamp()}.pdf"
            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 48f
            val contentWidth = (pageWidth - margin * 2).toInt()
            val pageContentHeight = pageHeight - margin * 2
            val paint = TextPaint().apply {
                isAntiAlias = true
                color = Color.BLACK
                textSize = 12f
            }
            val titleText = title.ifBlank { "未命名" }
            val builder = SpannableStringBuilder()
            builder.append(titleText).append("\n\n").append(body)
            builder.setSpan(StyleSpan(Typeface.BOLD), 0, titleText.length, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE)
            builder.setSpan(RelativeSizeSpan(1.8f), 0, titleText.length, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE)
            val layout = StaticLayout.Builder.obtain(builder, 0, builder.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.5f)
                .setIncludePad(false)
                .build()
            var yStart = 0f
            var pageIndex = 0
            while (yStart < layout.height && pageIndex < 200) {
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                )
                val canvas = page.canvas
                canvas.save()
                canvas.clipRect(margin, margin, pageWidth - margin, pageHeight - margin)
                canvas.translate(margin, margin - yStart)
                layout.draw(canvas)
                canvas.restore()
                document.finishPage(page)
                yStart += pageContentHeight
                pageIndex++
            }
            if (pageIndex == 0) {
                val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
                document.finishPage(page)
            }
            val bytes = java.io.ByteArrayOutputStream()
            document.writeTo(bytes)
            document.close()
            val data = bytes.toByteArray()
            saveToDownloads(context, displayName, "application/pdf") { out -> out.write(data) }
        } catch (_: Throwable) {
            try {
            } catch (_: Throwable) {
            }
            null
        }
    }

    private fun saveToDownloads(
        context: Context,
        displayName: String,
        mime: String,
        writer: (OutputStream) -> Unit,
    ): String? {
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writer(out)
                    out.flush()
                } ?: return null
                displayName
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir, "exports")
                dir.mkdirs()
                val file = File(dir, displayName)
                file.outputStream().use { out ->
                    writer(out)
                    out.flush()
                }
                file.absolutePath
            }
        } catch (_: Throwable) {
            null
        }
    }
}
