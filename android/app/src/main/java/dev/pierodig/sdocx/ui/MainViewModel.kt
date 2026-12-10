package dev.pierodig.sdocx.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pierodig.sdocx.data.Library
import dev.pierodig.sdocx.data.NoteItem
import dev.pierodig.sdocx.data.Scanner
import dev.pierodig.sdocx.data.SourceFile
import dev.pierodig.sdocx.data.Verdicts
import dev.pierodig.sdocx.engine.NoteSummary
import dev.pierodig.sdocx.engine.SdocxNote
import dev.pierodig.sdocx.render.PdfPages
import dev.pierodig.sdocx.render.Similarity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.util.Locale

enum class Screen { LIST, NOTE, SUMMARY }
enum class NoteTab { PREVIEW, COMPARE }

/** La nota aperta: il PDF decodificato (che è anche l'anteprima) e, se c'è, il PDF di Samsung Notes abbinato. */
class OpenNote(
    val note: NoteItem,
    val summary: NoteSummary,
    val decoded: PdfPages,
    val pair: PdfPages?,
)

data class UiState(
    val notes: List<NoteItem> = emptyList(),
    val orphanPdfs: Int = 0,
    val filter: String = "",
    val onlyPairs: Boolean = false,
    val verdicts: Map<String, String> = emptyMap(),
    val status: String = "Aggiungi una cartella con i file .sdocx e i PDF",
    val screen: Screen = Screen.LIST,
    val tab: NoteTab = NoteTab.PREVIEW,
    val selectedId: String? = null,
    val open: OpenNote? = null,
    val opening: Boolean = false,
    val openError: String? = null,
    val busy: Boolean = false,
    val running: Boolean = false,
    val simEnabled: Boolean = true,
    val simPages: Int = 3,
) {
    val visible: List<NoteItem>
        get() {
            val q = filter.trim().lowercase(Locale.ITALIAN)
            return notes.filter { n ->
                (!onlyPairs || n.pdf != null) &&
                    (q.isEmpty() || "${n.title} ${n.folder} ${n.tag}".lowercase(Locale.ITALIAN).contains(q))
            }
        }
    val pairs: Int get() = notes.count { it.pdf != null }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val library = Library()
    private val verdictStore = Verdicts(ctx)
    private val prefs = ctx.getSharedPreferences("settings", 0)
    private val _state = MutableStateFlow(UiState(verdicts = verdictStore.all()))
    val state: StateFlow<UiState> = _state
    private var openJob: Job? = null
    private var runJob: Job? = null
    private val cacheDir get() = File(ctx.cacheDir, "pdf").apply { mkdirs() }

    init {
        // Ricarica le cartelle già autorizzate in passato.
        val trees = prefs.getStringSet("trees", emptySet()).orEmpty()
        val granted = ctx.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet()
        val ok = trees.filter { it in granted }
        if (ok.isNotEmpty()) viewModelScope.launch {
            setBusy(true, "Rileggo le cartelle salvate…")
            val files = withContext(Dispatchers.IO) { ok.flatMap { runCatching { Scanner.scanTree(ctx, Uri.parse(it)) }.getOrDefault(emptyList()) } }
            addFiles(files)
        }
    }

    private fun setBusy(b: Boolean, status: String? = null) = _state.update { it.copy(busy = b, status = status ?: it.status) }

    private fun publish(status: String? = null) = _state.update {
        it.copy(notes = library.notes, orphanPdfs = library.orphanPdfs, status = status ?: it.status, busy = false)
    }

    private fun addFiles(files: List<SourceFile>): Int {
        val added = library.add(files)
        val pairs = library.notes.count { it.pdf != null }
        publish(if (added > 0) "${library.notes.size} note, $pairs con PDF abbinato" else "Nessun nuovo file .sdocx o .pdf trovato")
        return added
    }

    fun addTree(uri: Uri) {
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        prefs.edit().putStringSet("trees", prefs.getStringSet("trees", emptySet()).orEmpty() + uri.toString()).apply()
        viewModelScope.launch {
            setBusy(true, "Cerco i file nella cartella…")
            val files = withContext(Dispatchers.IO) { runCatching { Scanner.scanTree(ctx, uri) }.getOrDefault(emptyList()) }
            addFiles(files)
        }
    }

    fun addUris(uris: List<Uri>, openFirst: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { Scanner.fromUris(ctx.contentResolver, uris) }
            addFiles(files)
            if (openFirst) {
                val first = files.firstOrNull { it.path.endsWith(".sdocx", true) } ?: return@launch
                library.notes.firstOrNull { it.uri == first.uri }?.let { select(it) }
            }
        }
    }

    fun handleIntent(intent: Intent?) {
        intent ?: return
        val uris = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(intent.parcelableExtra(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> intent.parcelableListExtra(Intent.EXTRA_STREAM)
            else -> emptyList()
        }
        addUris(uris, openFirst = true)
    }

    fun clearAll() {
        closeOpen()
        prefs.edit().remove("trees").apply()
        for (p in ctx.contentResolver.persistedUriPermissions) runCatching {
            ctx.contentResolver.releasePersistableUriPermission(p.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        library.clear()
        _state.update { it.copy(selectedId = null, screen = Screen.LIST) }
        publish("Elenco svuotato")
    }

    fun setFilter(q: String) = _state.update { it.copy(filter = q) }
    fun setOnlyPairs(v: Boolean) = _state.update { it.copy(onlyPairs = v) }
    fun setTab(t: NoteTab) = _state.update { it.copy(tab = t) }
    fun setScreen(s: Screen) = _state.update { it.copy(screen = s) }
    fun setSim(enabled: Boolean, pages: Int) = _state.update { it.copy(simEnabled = enabled, simPages = pages.coerceIn(1, 50)) }

    fun back(): Boolean {
        val s = _state.value
        return when (s.screen) {
            Screen.NOTE -> { _state.update { it.copy(screen = Screen.LIST) }; true }
            Screen.SUMMARY -> { _state.update { it.copy(screen = Screen.LIST) }; true }
            Screen.LIST -> false
        }
    }

    private fun closeOpen() {
        openJob?.cancel()
        val o = _state.value.open
        _state.update { it.copy(open = null) }
        if (o != null) viewModelScope.launch(Dispatchers.IO) { o.decoded.close(); o.pair?.close() }
    }

    fun select(note: NoteItem, tab: NoteTab? = null) {
        closeOpen()
        _state.update {
            it.copy(selectedId = note.id, screen = Screen.NOTE, tab = tab ?: it.tab, opening = true, openError = null, status = "Apro «${note.title}»…")
        }
        openJob = viewModelScope.launch {
            try {
                val o = withContext(Dispatchers.IO) { openNote(note) }
                if (!isActive) { o.decoded.close(); o.pair?.close(); return@launch }
                library.update(note.id) { it.copy(pages = o.summary.pages, pdfPages = o.pair?.count ?: it.pdfPages, summary = o.summary) }
                _state.update { it.copy(open = o, opening = false) }
                publish("«${note.title}»: ${o.summary.pages} pagine")
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(opening = false, openError = e.message ?: e.toString(), status = "Impossibile aprire «${note.title}»") }
            }
        }
    }

    private fun readBytes(uri: Uri): ByteArray =
        ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("file non leggibile")

    private fun copyToCache(uri: Uri, name: String): File {
        val f = File(cacheDir, name)
        ctx.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } } ?: error("file non leggibile")
        return f
    }

    private fun openNote(note: NoteItem): OpenNote {
        val stamp = System.nanoTime()
        SdocxNote.open(readBytes(note.uri)).use { doc ->
            val summary = doc.summary
            val decodedFile = File(cacheDir, "nota-$stamp.pdf").apply { writeBytes(doc.renderPdf()) }
            val decoded = PdfPages.open(decodedFile)
            val pair = note.pdf?.let { runCatching { PdfPages.open(copyToCache(it, "abbinato-$stamp.pdf")) }.getOrNull() }
            return OpenNote(note, summary, decoded, pair)
        }
    }

    /** Copia il PDF della nota aperta nel file scelto dall'utente. */
    fun exportPdf(dest: Uri) {
        val o = _state.value.open ?: return
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(dest)?.use { out -> o.decoded.file.inputStream().use { it.copyTo(out) } } ?: error("destinazione non scrivibile") }
            }
            publish(r.fold({ "PDF salvato" }, { "PDF non salvato: ${it.message}" }))
        }
    }

    /** File da condividere, con un nome leggibile. */
    fun exportForShare(): File? {
        val o = _state.value.open ?: return null
        val dir = File(ctx.cacheDir, "export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, safeName(o.note.title) + ".pdf").also { o.decoded.file.copyTo(it, overwrite = true) }
    }

    fun suggestedPdfName(): String = safeName(_state.value.open?.note?.title ?: "nota") + ".pdf"

    fun judge(verdict: String) {
        val n = _state.value.open?.note ?: return
        verdictStore.set(n.key, verdict)
        _state.update { it.copy(verdicts = verdictStore.all()) }
        nextPair()
    }

    fun nextPair() {
        val s = _state.value
        val pairs = s.visible.filter { it.pdf != null }
        if (pairs.isEmpty()) return
        val i = pairs.indexOfFirst { it.id == s.selectedId }
        val nx = pairs.drop(i + 1).firstOrNull { s.verdicts[it.key] == null } ?: pairs[(i + 1) % pairs.size]
        if (nx.id != s.selectedId) select(nx, NoteTab.COMPARE)
    }

    /* ---------- Riepilogo ---------- */

    fun runAll() {
        if (runJob?.isActive == true) { runJob?.cancel(); return }
        val s = _state.value
        val sim = if (s.simEnabled) s.simPages else 0
        runJob = viewModelScope.launch {
            _state.update { it.copy(running = true) }
            var stopped = false
            try {
                val list = library.notes
                list.forEachIndexed { i, n ->
                    val cur = library.notes.first { it.id == n.id }
                    if (cur.summary != null && cur.error == null && (cur.score != null || cur.pdf == null || sim == 0)) return@forEachIndexed
                    _state.update { it.copy(status = "Analisi ${i + 1}/${list.size}: ${n.title}") }
                    val r = withContext(Dispatchers.IO) { runCatching { analyse(cur, sim) } }
                    library.update(n.id) { old -> r.getOrNull() ?: old.copy(error = r.exceptionOrNull()?.message?.take(160) ?: "errore") }
                    publish()
                    yield()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                stopped = true
            } finally {
                val done = library.notes.count { it.summary != null }
                _state.update { it.copy(running = false) }
                publish(if (stopped) "Analisi interrotta" else "Analisi completata: $done note")
            }
        }
    }

    private suspend fun analyse(n: NoteItem, simPages: Int): NoteItem {
        val stamp = System.nanoTime()
        SdocxNote.open(readBytes(n.uri)).use { doc ->
            val summary = doc.summary
            var pdfPages: Int? = null
            var score: Float? = null
            if (n.pdf != null) {
                val pairFile = copyToCache(n.pdf, "analisi-pdf-$stamp.pdf")
                PdfPages.open(pairFile).use { pair ->
                    pdfPages = pair.count
                    val m = minOf(simPages, summary.pages, pair.count)
                    if (m > 0) {
                        val f = File(cacheDir, "analisi-nota-$stamp.pdf").apply { writeBytes(doc.renderPdf(IntArray(m) { it })) }
                        PdfPages.open(f).use { dec ->
                            var sum = 0f
                            for (i in 0 until m) {
                                val a = dec.render(i, 800); val b = pair.render(i, 800)
                                if (a != null && b != null) sum += Similarity.score(a, b)
                            }
                            score = sum / m
                        }
                        f.delete()
                    }
                }
                pairFile.delete()
            }
            return n.copy(summary = summary, pages = summary.pages, pdfPages = pdfPages, score = score, error = null)
        }
    }

    fun csv(): String {
        fun q(v: Any?) = "\"" + (v?.toString() ?: "").replace("\"", "\"\"") + "\""
        val head = listOf("nota", "cartella", "tipo", "pagine", "pagine_pdf", "oggetti", "tratti", "altri", "sfondi_pdf", "avvisi", "somiglianza", "giudizio")
        val v = _state.value.verdicts
        val lines = library.notes.filter { it.summary != null }.map { n ->
            val s = n.summary!!
            listOf(n.title, n.folder, n.tag, n.pages, n.pdfPages, s.objects, s.strokes, s.others, s.pdfPaper, s.warnings,
                n.score?.let { Math.round(it * 100) }, v[n.key]).joinToString(";") { q(it) }
        }
        return "﻿" + (listOf(head.joinToString(";")) + lines).joinToString("\r\n")
    }

    fun exportCsv(dest: Uri) {
        val text = csv()
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(dest)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("destinazione non scrivibile") }
            }
            publish(r.fold({ "CSV salvato" }, { "CSV non salvato: ${it.message}" }))
        }
    }

    override fun onCleared() {
        _state.value.open?.let { it.decoded.close(); it.pair?.close() }
        cacheDir.listFiles()?.forEach { it.delete() }
    }
}

fun safeName(s: String) = s.replace(Regex("""[\\/:*?"<>|]"""), "_").ifBlank { "nota" }

@Suppress("DEPRECATION")
private fun Intent.parcelableExtra(key: String): Uri? =
    if (android.os.Build.VERSION.SDK_INT >= 33) getParcelableExtra(key, Uri::class.java) else getParcelableExtra(key) as? Uri

@Suppress("DEPRECATION")
private fun Intent.parcelableListExtra(key: String): List<Uri> =
    (if (android.os.Build.VERSION.SDK_INT >= 33) getParcelableArrayListExtra(key, Uri::class.java) else getParcelableArrayListExtra<Uri>(key)).orEmpty()
