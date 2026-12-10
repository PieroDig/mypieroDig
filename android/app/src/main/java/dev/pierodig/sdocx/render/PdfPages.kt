package dev.pierodig.sdocx.render

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/** Pagine di un file PDF disegnate come immagini con il PdfRenderer di Android. */
class PdfPages private constructor(
    val file: File,
    private val fd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) : Closeable {
    private val lock = Mutex()
    private val cache = object : LruCache<String, Bitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    val count: Int = renderer.pageCount
    /** Rapporto larghezza/altezza di ogni pagina. */
    val ratios: List<Float> = (0 until count).map { i ->
        renderer.openPage(i).use { it.width.toFloat() / it.height.coerceAtLeast(1) }
    }
    @Volatile var closed = false
        private set

    suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (index !in 0 until count) return@withContext null
        val w = widthPx.coerceIn(64, 2400)
        val key = "$index@$w"
        cache.get(key)?.let { return@withContext it }
        lock.withLock {
            if (closed) return@withLock null
            renderer.openPage(index).use { page ->
                val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bmp)
                bmp
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        // Si chiude sotto lock per non interrompere un disegno in corso.
        kotlinx.coroutines.runBlocking { lock.withLock { runCatching { renderer.close() }; runCatching { fd.close() } } }
        cache.evictAll()
    }

    companion object {
        fun open(file: File): PdfPages {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            return try {
                PdfPages(file, fd, PdfRenderer(fd))
            } catch (e: Exception) {
                fd.close(); throw e
            }
        }
    }
}
