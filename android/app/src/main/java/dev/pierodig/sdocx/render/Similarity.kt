package dev.pierodig.sdocx.render

import android.graphics.Bitmap

/**
 * Somiglianza tra due pagine come nella versione web: si ricavano i pixel "con inchiostro"
 * (più scuri dello sfondo), si tollera uno scarto di 4 pixel e si calcola l'F1 tra le due maschere.
 */
object Similarity {
    private class Mask(val m: BooleanArray, val count: Int)

    private fun inkMask(src: Bitmap, w: Int, h: Int): Mask {
        val b = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        if (b !== src) b.recycle()
        val lum = IntArray(w * h)
        val hist = IntArray(256)
        for (i in px.indices) {
            val c = px[i]
            val l = (((c shr 16) and 0xff) * 3 + ((c shr 8) and 0xff) * 6 + (c and 0xff)) / 10
            lum[i] = l; hist[l]++
        }
        var bg = 255; var best = 0
        for (v in 0 until 256) if (hist[v] > best) { best = hist[v]; bg = v }
        val m = BooleanArray(w * h); var count = 0
        for (i in lum.indices) if (lum[i] < bg - 14) { m[i] = true; count++ }
        return Mask(m, count)
    }

    private fun dilate(m: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val o = BooleanArray(w * h)
        for (y in 0 until h) for (x in 0 until w) if (m[y * w + x]) {
            for (dy in -r..r) {
                val yy = y + dy; if (yy < 0 || yy >= h) continue
                for (dx in -r..r) { val xx = x + dx; if (xx in 0 until w) o[yy * w + xx] = true }
            }
        }
        return o
    }

    fun score(a: Bitmap, b: Bitmap): Float {
        val w = 320
        val h = maxOf(8, Math.round(w.toFloat() * a.height / a.width))
        val ma = inkMask(a, w, h); val mb = inkMask(b, w, h)
        if (ma.count == 0 && mb.count == 0) return 1f
        if (ma.count == 0 || mb.count == 0) return 0f
        val da = dilate(ma.m, w, h, 4); val db = dilate(mb.m, w, h, 4)
        var pa = 0; var pb = 0
        for (i in 0 until w * h) { if (ma.m[i] && db[i]) pa++; if (mb.m[i] && da[i]) pb++ }
        val p = pa.toFloat() / ma.count; val r = pb.toFloat() / mb.count
        return if (p + r > 0) 2 * p * r / (p + r) else 0f
    }

    fun pct(v: Float?): String = if (v == null) "–" else "${Math.round(v * 100)}%"
}
