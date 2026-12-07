package com.raj.pdfflashcards.data.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Thread-safe, memory-bounded on-demand PDF page renderer with LRU bitmap caching.
 * Keeps large 500-page PDFs smooth by rendering high-res pages only when viewed.
 */
object PdfPageRenderCache {

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceIn(8 * 1024, 64 * 1024)

    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private val renderMutex = Mutex()

    suspend fun renderHighResPage(
        pdfPath: String,
        pageNumber1Based: Int,
        targetWidthPx: Int = 1800
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "$pdfPath#$pageNumber1Based@$targetWidthPx"
        bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        val file = File(pdfPath)
        if (!file.exists()) return@withContext null

        renderMutex.withLock {
            bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withLock it }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val pageIdx = (pageNumber1Based - 1).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        if (renderer.pageCount == 0) return@withLock null
                        renderer.openPage(pageIdx).use { page ->
                            val aspect = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                            val width = targetWidthPx.coerceAtLeast(400)
                            val height = (width / aspect).toInt().coerceIn(200, 4200)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmapCache.put(cacheKey, bmp)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
    }

    fun clear() {
        bitmapCache.evictAll()
    }
}
