package dev.pierodig.sdocx.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import dev.pierodig.sdocx.engine.NoteSummary
import java.text.Collator
import java.util.Locale

data class SourceFile(val uri: Uri, val path: String, val size: Long)

data class NoteItem(
    val id: String,
    val uri: Uri,
    val path: String,
    val folder: String,
    val tag: String,
    val title: String,
    val key: String,
    val size: Long,
    val pdf: Uri? = null,
    val pages: Int? = null,
    val pdfPages: Int? = null,
    val summary: NoteSummary? = null,
    val score: Float? = null,
    val error: String? = null,
)

/** Elenco delle note caricate e dei PDF da abbinare, con le stesse regole della versione web. */
class Library {
    private val seen = HashSet<String>()
    private val pdfByKey = HashMap<String, MutableList<Pair<Uri, String>>>()
    var notes: List<NoteItem> = emptyList()
        private set
    val orphanPdfs: Int get() = pdfByKey.keys.count { k -> notes.none { it.key == k } }

    /** Aggiunge i file; restituisce quanti erano nuovi. */
    fun add(files: List<SourceFile>): Int {
        var added = 0
        val list = notes.toMutableList()
        for (f in files) {
            val id = f.path + "|" + f.size
            if (!seen.add(id)) continue
            val p = parseName(f.path)
            when (p.ext) {
                "sdocx" -> {
                    list += NoteItem(id, f.uri, f.path, p.folder, p.tag, p.title, p.key, f.size); added++
                }
                "pdf" -> {
                    pdfByKey.getOrPut(p.key) { mutableListOf() } += f.uri to p.folder; added++
                }
                else -> seen.remove(id)
            }
        }
        val coll = Collator.getInstance(Locale.ITALIAN)
        notes = list.map { n ->
            val c = pdfByKey[n.key]
            if (c == null) n else n.copy(pdf = (c.firstOrNull { it.second == n.folder } ?: c.first()).first)
        }.sortedWith { a, b ->
            val f = coll.compare(a.folder, b.folder)
            if (f != 0) f else naturalCompare(a.title, b.title, coll)
        }
        return added
    }

    fun update(id: String, f: (NoteItem) -> NoteItem) {
        notes = notes.map { if (it.id == id) f(it) else it }
    }

    fun clear() {
        seen.clear(); pdfByKey.clear(); notes = emptyList()
    }
}

/** Confronto "numerico" come localeCompare(..., {numeric:true}): "Lezione 2" prima di "Lezione 10". */
private fun naturalCompare(a: String, b: String, coll: Collator): Int {
    val re = Regex("""\d+|\D+""")
    val x = re.findAll(a).map { it.value }.toList()
    val y = re.findAll(b).map { it.value }.toList()
    for (i in 0 until minOf(x.size, y.size)) {
        val p = x[i]; val q = y[i]
        val c = if (p[0].isDigit() && q[0].isDigit()) {
            p.trimStart('0').length.compareTo(q.trimStart('0').length).takeIf { it != 0 } ?: p.trimStart('0').compareTo(q.trimStart('0'))
        } else coll.compare(p, q)
        if (c != 0) return c
    }
    return x.size.compareTo(y.size)
}

object Scanner {
    private val wanted = setOf("sdocx", "pdf")

    /** Tutti i .sdocx e .pdf in una cartella scelta con il selettore di sistema, sottocartelle comprese. */
    fun scanTree(context: Context, tree: Uri): List<SourceFile> {
        val root = DocumentFile.fromTreeUri(context, tree) ?: return emptyList()
        val out = ArrayList<SourceFile>()
        fun walk(dir: DocumentFile, prefix: String) {
            for (f in dir.listFiles()) {
                val name = f.name ?: continue
                if (f.isDirectory) walk(f, "$prefix$name/")
                else if (name.substringAfterLast('.', "").lowercase() in wanted) out += SourceFile(f.uri, prefix + name, f.length())
            }
        }
        walk(root, (root.name ?: "cartella") + "/")
        return out
    }

    fun fromUris(resolver: ContentResolver, uris: List<Uri>): List<SourceFile> = uris.map { uri ->
        var name: String? = null
        var size = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        val n = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "nota.sdocx"
        // Da «Apri con» il nome può arrivare senza estensione: si tratta come .sdocx.
        val fixed = if (n.substringAfterLast('.', "").lowercase() in wanted) n else "$n.sdocx"
        SourceFile(uri, fixed, size)
    }
}
