package dev.pierodig.sdocx.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NamesTest {
    @Test
    fun tagAndCopySuffixAreIgnoredForPairing() {
        val note = parseName("Analisi/[Lezione] Integrali_241015_093012.sdocx")
        val pdf = parseName("Analisi/Integrali_241015_093012 (1).pdf")
        assertEquals("sdocx", note.ext)
        assertEquals("Lezione", note.tag)
        assertEquals("Integrali", note.title)
        assertEquals("Analisi", note.folder)
        assertEquals(note.key, pdf.key)
    }

    @Test
    fun plainNameWithoutFolder() {
        val p = parseName("Appunti.SDOCX")
        assertEquals("", p.folder)
        assertEquals("sdocx", p.ext)
        assertEquals("appunti", p.key)
    }
}
