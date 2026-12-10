package dev.pierodig.sdocx.engine

import org.json.JSONObject
import java.io.Closeable

data class NoteSummary(
    val pages: Int,
    val objects: Int,
    val strokes: Int,
    val others: Int,
    val pdfPaper: Int,
    val warnings: Int,
    /** Larghezza e altezza di ogni pagina, in unità di Samsung Notes. */
    val sizes: List<Pair<Float, Float>>,
)

/**
 * Una nota .sdocx aperta nel motore nativo. Non è thread-safe: le chiamate sono serializzate.
 * Va chiusa con [close].
 */
class SdocxNote private constructor(private var handle: Long) : Closeable {

    val summary: NoteSummary by lazy { parseSummary(call { SdocxNative.nativeSummary(it) }) }

    /** PDF di tutte le pagine visibili (o solo di [pages], indici da 0). */
    fun renderPdf(pages: IntArray = IntArray(0)): ByteArray = call { SdocxNative.nativeRenderPdf(it, pages) }

    @Synchronized
    private fun <T> call(block: (Long) -> T): T {
        check(handle != 0L) { "nota già chiusa" }
        return block(handle)
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) {
            SdocxNative.nativeClose(handle)
            handle = 0L
        }
    }

    companion object {
        fun open(bytes: ByteArray): SdocxNote = SdocxNote(SdocxNative.nativeOpen(bytes))

        internal fun parseSummary(json: String): NoteSummary {
            val o = JSONObject(json)
            val arr = o.getJSONArray("sizes")
            val sizes = (0 until arr.length()).map {
                val p = arr.getJSONArray(it)
                p.getDouble(0).toFloat() to p.getDouble(1).toFloat()
            }
            return NoteSummary(
                pages = o.getInt("pages"),
                objects = o.getInt("objects"),
                strokes = o.getInt("strokes"),
                others = o.getInt("others"),
                pdfPaper = o.getInt("pdfPaper"),
                warnings = o.getInt("warnings"),
                sizes = sizes,
            )
        }
    }
}
