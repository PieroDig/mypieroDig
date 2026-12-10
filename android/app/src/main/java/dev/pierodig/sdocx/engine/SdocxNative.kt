package dev.pierodig.sdocx.engine

import java.io.IOException

/** Funzioni del motore Rust (native/sdocx-jni). Gli errori arrivano come [IOException]. */
internal object SdocxNative {
    init {
        System.loadLibrary("sdocx_jni")
    }

    @JvmStatic @Throws(IOException::class)
    external fun nativeOpen(bytes: ByteArray): Long

    @JvmStatic
    external fun nativeClose(handle: Long)

    @JvmStatic @Throws(IOException::class)
    external fun nativeSummary(handle: Long): String

    /** PDF delle pagine indicate (indici tra quelle visibili); array vuoto = tutte. */
    @JvmStatic @Throws(IOException::class)
    external fun nativeRenderPdf(handle: Long, pages: IntArray): ByteArray
}
