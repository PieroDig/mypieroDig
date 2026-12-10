package dev.pierodig.sdocx.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.pierodig.sdocx.data.NoteItem
import dev.pierodig.sdocx.render.Similarity
import dev.pierodig.sdocx.ui.theme.PlexMono
import dev.pierodig.sdocx.ui.theme.Sdocx

/* Struttura come la versione web: barra in alto, elenco delle note, area di lavoro con le schede
 * Anteprima / Confronto con PDF / Riepilogo. Su schermi larghi (tablet, telefono in orizzontale)
 * elenco e area di lavoro stanno affiancati; sul telefono sono due schermate. */

@Composable
fun App(vm: MainViewModel) {
    val s by vm.state.collectAsState()
    val context = LocalContext.current
    var showInfo by remember { mutableStateOf(false) }

    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::addTree) }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.addUris(it) }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { it?.let(vm::exportPdf) }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }

    val actions = Actions(
        addFolder = { pickTree.launch(null) },
        addFiles = { pickFiles.launch(arrayOf("*/*")) },
        savePdf = { savePdf.launch(vm.suggestedPdfName()) },
        sharePdf = {
            vm.exportForShare()?.let { f ->
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
                val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(send, "Condividi PDF"))
            }
        },
        saveCsv = { saveCsv.launch("riepilogo-decodifica-sdocx.csv") },
        info = { showInfo = true },
        clear = vm::clearAll,
    )

    BackHandler(enabled = s.screen != Screen.LIST) { vm.back() }

    Surface(Modifier.fillMaxSize(), color = Sdocx.colors.paper) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 760.dp
            Column(Modifier.fillMaxSize()) {
                Header(s, vm, actions, wide)
                if (s.busy || s.running) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Sdocx.colors.accent, trackColor = Sdocx.colors.line)
                if (wide) {
                    Row(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars)) {
                        NoteList(s, vm, actions, Modifier.width(320.dp).fillMaxHeight())
                        VerticalDivider(color = Sdocx.colors.line)
                        Workspace(s, vm, actions, Modifier.weight(1f).fillMaxHeight(), wide = true)
                    }
                } else {
                    Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars)) {
                        when (s.screen) {
                            Screen.LIST -> NoteList(s, vm, actions, Modifier.fillMaxSize())
                            else -> Workspace(s, vm, actions, Modifier.fillMaxSize(), wide = false)
                        }
                    }
                }
            }
        }
    }
    if (showInfo) InfoDialog { showInfo = false }
}

class Actions(
    val addFolder: () -> Unit,
    val addFiles: () -> Unit,
    val savePdf: () -> Unit,
    val sharePdf: () -> Unit,
    val saveCsv: () -> Unit,
    val info: () -> Unit,
    val clear: () -> Unit,
)

@Composable
private fun Header(s: UiState, vm: MainViewModel, a: Actions, wide: Boolean) {
    val c = Sdocx.colors
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().background(c.surface).windowInsetsPadding(WindowInsets.statusBars)
            .drawBehind { drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1f) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val inNote = !wide && s.screen != Screen.LIST
            if (inNote) {
                IconButton(onClick = { vm.back() }, Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro", tint = c.ink)
                }
                Spacer(Modifier.width(4.dp))
            }
            Text(
                buildAnnotatedString {
                    append("Decodifica ")
                    withStyle(SpanStyle(fontFamily = PlexMono, color = c.accent)) { append(".sdocx") }
                },
                style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.weight(1f),
            )
            if (!inNote) {
                PrimaryButton("Aggiungi cartella", a.addFolder)
                Spacer(Modifier.width(6.dp))
            }
            Box {
                IconButton(onClick = { menu = true }, Modifier.size(36.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Altro", tint = c.ink)
                }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Aggiungi file") }, onClick = { menu = false; a.addFiles() })
                    DropdownMenuItem(text = { Text("Aggiungi cartella") }, onClick = { menu = false; a.addFolder() })
                    DropdownMenuItem(text = { Text("Riepilogo") }, onClick = { menu = false; vm.setScreen(Screen.SUMMARY) })
                    DropdownMenuItem(text = { Text("Svuota elenco") }, onClick = { menu = false; a.clear() })
                    DropdownMenuItem(text = { Text("Informazioni e licenza") }, onClick = { menu = false; a.info() })
                }
            }
        }
        Text(s.status, style = MaterialTheme.typography.bodySmall, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/* ---------- elenco ---------- */

@Composable
private fun NoteList(s: UiState, vm: MainViewModel, a: Actions, modifier: Modifier) {
    val c = Sdocx.colors
    Column(modifier.background(c.surface)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = s.filter, onValueChange = vm::setFilter, singleLine = true,
                placeholder = { Text("Cerca per titolo o cartella", color = c.muted) },
                shape = Sdocx.radius, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent, unfocusedBorderColor = c.line,
                    focusedContainerColor = c.paper, unfocusedContainerColor = c.paper,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { vm.setOnlyPairs(!s.onlyPairs) }) {
                Checkbox(s.onlyPairs, vm::setOnlyPairs, colors = CheckboxDefaults.colors(checkedColor = c.accent))
                Text("Solo note con PDF abbinato", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = c.muted)
            }
            Text(
                if (s.notes.isEmpty()) "Nessun file caricato"
                else "${s.notes.size} note · ${s.pairs} con PDF · ${s.notes.size - s.pairs} senza PDF" +
                    if (s.orphanPdfs > 0) " · ${s.orphanPdfs} PDF senza nota" else "",
                style = MaterialTheme.typography.bodySmall, color = c.muted,
            )
        }
        HorizontalDivider(color = c.line)
        val vis = s.visible
        if (s.notes.isEmpty()) {
            Column(Modifier.padding(12.dp)) { Welcome(a) }
        } else if (vis.isEmpty()) {
            Text("Nessuna nota corrisponde.", color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                items(vis, key = { it.id }) { n -> NoteRow(n, s, selected = n.id == s.selectedId) { vm.select(n) } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteRow(n: NoteItem, s: UiState, selected: Boolean, onClick: () -> Unit) {
    val c = Sdocx.colors
    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) c.paper else c.surface, Sdocx.radius)
            .drawBehind { if (selected) drawRect(c.accent, size = size.copy(width = 3.dp.toPx())) }
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(n.title, style = MaterialTheme.typography.bodyMedium, color = c.ink)
            val sub = listOf(n.tag, n.folder, n.pages?.let { "$it pag." } ?: "").filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = c.muted)
        }
        Spacer(Modifier.width(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (n.pdf != null) Chip("PDF", ChipKind.ACCENT)
            when (s.verdicts[n.key]) {
                "ok" -> Chip("accettabile", ChipKind.GOOD)
                "ko" -> Chip("da rivedere", ChipKind.BAD)
                else -> if (n.score != null) Chip(Similarity.pct(n.score), scoreKind(n.score))
            }
        }
    }
}

@Composable
private fun Welcome(a: Actions) {
    val c = Sdocx.colors
    EmptyCard("Anteprime e PDF dai file di Samsung Notes") {
        val body = MaterialTheme.typography.bodyMedium
        Text("1. Premi «Aggiungi cartella» e scegli la cartella con i .sdocx e, se ci sono, i .pdf esportati. Puoi anche aprire un .sdocx da un'altra app con «Apri con».", style = body, color = c.muted)
        Text("2. Scegli una nota dall'elenco: le pagine vengono decodificate e mostrate.", style = body, color = c.muted)
        Text("3. «Salva PDF» crea il PDF della nota aperta.", style = body, color = c.muted)
        Text("I PDF vengono abbinati alle note con lo stesso nome, ignorando il prefisso tra parentesi quadre ([Lezione], [Esercizio]…) e un eventuale (1) finale. I file restano sul telefono: nulla viene inviato in rete.", style = MaterialTheme.typography.bodySmall, color = c.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Aggiungi cartella", a.addFolder)
            PlainButton("Aggiungi file", a.addFiles)
        }
    }
}

/* ---------- area di lavoro ---------- */

@Composable
private fun Workspace(s: UiState, vm: MainViewModel, a: Actions, modifier: Modifier, wide: Boolean) {
    val c = Sdocx.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 12.dp, vertical = 6.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TabButton("Anteprima", s.screen != Screen.SUMMARY && s.tab == NoteTab.PREVIEW) { vm.setScreen(Screen.NOTE); vm.setTab(NoteTab.PREVIEW) }
            TabButton("Confronto con PDF", s.screen != Screen.SUMMARY && s.tab == NoteTab.COMPARE) { vm.setScreen(Screen.NOTE); vm.setTab(NoteTab.COMPARE) }
            TabButton("Riepilogo", s.screen == Screen.SUMMARY) { vm.setScreen(Screen.SUMMARY) }
        }
        HorizontalDivider(color = c.line)
        when {
            s.screen == Screen.SUMMARY -> SummaryView(s, vm, a)
            s.tab == NoteTab.COMPARE -> CompareView(s, vm)
            else -> PreviewView(s, a, wide)
        }
    }
}

@Composable
private fun TabButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Sdocx.colors
    Box(
        Modifier
            .background(if (selected) c.paper else c.surface, Sdocx.radius)
            .drawBehind { if (selected) drawRect(c.accent, topLeft = Offset(0f, size.height - 2.dp.toPx()), size = size.copy(height = 2.dp.toPx())) }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text, color = if (selected) c.ink else c.muted,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
        )
    }
}

@Composable
private fun Bar(title: String, meta: String, content: @Composable () -> Unit = {}) {
    val c = Sdocx.colors
    Column(Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
        if (meta.isNotEmpty()) Text(meta, style = Sdocx.mono, color = c.muted)
        content()
    }
    HorizontalDivider(color = c.line)
}

@Composable
private fun OpeningState(s: UiState): Boolean {
    val c = Sdocx.colors
    when {
        s.opening -> Box(Modifier.fillMaxSize().background(c.sheet), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.CircularProgressIndicator(color = c.accent)
                Text("Decodifico la nota…", color = c.muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        s.openError != null -> Box(Modifier.fillMaxSize().background(c.sheet).padding(16.dp)) {
            EmptyCard("Nota non decodificata") { Text(s.openError, color = c.bad, style = MaterialTheme.typography.bodyMedium) }
        }
        s.open == null -> Box(Modifier.fillMaxSize().background(c.sheet).padding(16.dp)) {
            EmptyCard("Nessuna nota aperta") { Text("Scegli una nota dall'elenco.", color = c.muted) }
        }
        else -> return false
    }
    return true
}

@Composable
private fun PreviewView(s: UiState, a: Actions, wide: Boolean) {
    if (OpeningState(s)) return
    val o = s.open!!
    val c = Sdocx.colors
    val withPaper = o.summary.pdfPaper
    Bar(
        o.note.title,
        "${o.decoded.count} pagine" + (if (withPaper > 0) " · $withPaper su PDF importato" else "") +
            " · " + String.format(java.util.Locale.ITALIAN, "%.1f MB", o.note.size / 1048576.0),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Salva PDF", a.savePdf)
            PlainButton("Condividi", a.sharePdf)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(o) { listState.scrollToItem(0) }
    LazyColumn(
        Modifier.fillMaxSize().background(c.sheet), state = listState,
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(o.decoded.count, key = { "p$it" }) { i ->
            PdfPageView(o.decoded, i, "${i + 1}/${o.decoded.count}", Modifier.widthIn(max = 980.dp))
        }
    }
}

@Composable
private fun CompareView(s: UiState, vm: MainViewModel) {
    if (OpeningState(s)) return
    val o = s.open!!
    val c = Sdocx.colors
    val pair = o.pair
    Bar(
        o.note.title,
        if (pair == null) "" else "decodifica ${o.decoded.count} pag. · PDF ${pair.count} pag." +
            if (o.decoded.count != pair.count) " · numero di pagine diverso" else "",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlainButton("Accettabile", { vm.judge("ok") }, enabled = pair != null)
            PlainButton("Da rivedere", { vm.judge("ko") }, enabled = pair != null)
            PlainButton("Coppia successiva", vm::nextPair, enabled = s.pairs > 0)
        }
    }
    if (pair == null) {
        Box(Modifier.fillMaxSize().background(c.sheet).padding(16.dp)) {
            MissingBox("Per questa nota non è stato caricato un PDF con lo stesso nome.")
        }
        return
    }
    val scores = remember(o) { mutableStateMapOf<Int, Float>() }
    val total = maxOf(o.decoded.count, pair.count)
    LazyColumn(
        Modifier.fillMaxSize().background(c.sheet),
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Decodifica dal .sdocx", Modifier.weight(1f), color = c.muted, style = MaterialTheme.typography.labelMedium)
                Text("PDF esportato da Samsung Notes", Modifier.weight(1f), color = c.muted, style = MaterialTheme.typography.labelMedium)
            }
        }
        items(total, key = { "c$it" }) { i ->
            val bitmaps = remember(o, i) { arrayOfNulls<android.graphics.Bitmap>(2) }
            fun maybeScore() {
                val l = bitmaps[0]; val r = bitmaps[1]
                if (l != null && r != null && scores[i] == null) scores[i] = Similarity.score(l, r)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pagina ${i + 1}", style = Sdocx.mono, color = c.muted)
                    val sc = scores[i]
                    when {
                        i >= o.decoded.count || i >= pair.count -> Chip("non confrontabile")
                        sc == null -> Chip("…")
                        else -> Chip("somiglianza ${Similarity.pct(sc)}", scoreKind(sc))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (i < o.decoded.count) PdfPageView(o.decoded, i, "sdocx", onRendered = { bitmaps[0] = it; maybeScore() })
                        else MissingBox("La decodifica non ha questa pagina")
                    }
                    Box(Modifier.weight(1f)) {
                        if (i < pair.count) PdfPageView(pair, i, "pdf", onRendered = { bitmaps[1] = it; maybeScore() })
                        else MissingBox("Il PDF non ha questa pagina")
                    }
                }
            }
        }
    }
}

/* ---------- Riepilogo ---------- */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryView(s: UiState, vm: MainViewModel, a: Actions) {
    val c = Sdocx.colors
    Bar("Riepilogo della decodifica", "") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(s.simEnabled, { vm.setSim(it, s.simPages) }, colors = CheckboxDefaults.colors(checkedColor = c.accent))
                Text("Somiglianza con il PDF, prime ", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = c.muted)
                OutlinedTextField(
                    value = s.simPages.toString(),
                    onValueChange = { t -> t.filter(Char::isDigit).take(2).toIntOrNull()?.let { vm.setSim(s.simEnabled, it) } },
                    singleLine = true, modifier = Modifier.width(64.dp), textStyle = Sdocx.mono.copy(color = c.ink),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = Sdocx.radius,
                )
                Text(" pagine", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = c.muted)
            }
            PrimaryButton(if (s.running) "Ferma" else "Analizza tutto", vm::runAll, enabled = s.notes.isNotEmpty())
            PlainButton("Salva CSV", a.saveCsv, enabled = !s.running && s.notes.any { it.summary != null })
        }
    }
    val done = s.notes.filter { it.summary != null }
    LazyColumn(
        Modifier.fillMaxSize().background(c.sheet),
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (done.isNotEmpty()) item {
            val objs = done.sumOf { it.summary!!.objects }
            val scored = done.filter { it.score != null }
            val withPdf = done.filter { it.pdfPages != null }
            val tiles = listOf(
                "${done.size}/${s.notes.size}" to "note analizzate",
                "%,d".format(java.util.Locale.ITALIAN, objs) to "oggetti trovati (tratti, testi, altri)",
                "%,d".format(java.util.Locale.ITALIAN, done.sumOf { it.summary!!.strokes }) to "tratti a mano",
                "%,d".format(java.util.Locale.ITALIAN, done.sumOf { it.summary!!.pdfPaper }) to "pagine con sfondo da PDF importato",
                (if (withPdf.isEmpty()) "–" else "${withPdf.count { it.pdfPages == it.pages }}/${withPdf.size}") to "coppie con lo stesso numero di pagine",
                (if (scored.isEmpty()) "–" else "${scored.count { it.score!! >= 0.85f }}/${scored.size}") to "coppie con somiglianza ≥ 85%",
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.forEach { (v, l) -> Tile(v, l, Modifier.widthIn(min = 150.dp, max = 220.dp)) }
            }
        }
        if (s.notes.isEmpty() || done.isEmpty()) item {
            Text(
                "Carica i file e premi «Analizza tutto»: ogni nota viene aperta, decodificata e confrontata con il suo PDF.",
                color = c.muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        items(s.notes, key = { "r" + it.id }) { n -> SummaryRow(n, s.verdicts[n.key]) { vm.select(n, if (n.pdf != null) NoteTab.COMPARE else NoteTab.PREVIEW) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryRow(n: NoteItem, verdict: String?, onClick: () -> Unit) {
    val c = Sdocx.colors
    Column(
        Modifier.fillMaxWidth().background(c.surface, Sdocx.radiusLg).border(1.dp, c.line, Sdocx.radiusLg)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(n.title, style = MaterialTheme.typography.bodyMedium, color = c.ink)
                if (n.folder.isNotEmpty()) Text(n.folder, style = MaterialTheme.typography.labelSmall, color = c.muted)
            }
            RowGap {
                if (n.summary != null) Chip(Similarity.pct(n.score), scoreKind(n.score))
                when (verdict) { "ok" -> Chip("accettabile", ChipKind.GOOD); "ko" -> Chip("da rivedere", ChipKind.BAD) }
            }
        }
        val s = n.summary
        when {
            n.error != null -> Text("Non decodificata: ${n.error}", color = c.bad, style = MaterialTheme.typography.bodySmall)
            s == null -> Text("in attesa", color = c.muted, style = MaterialTheme.typography.bodySmall)
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val st = Sdocx.mono
                Text("pagine ${n.pages}", style = st, color = c.muted)
                Text("PDF ${n.pdfPages ?: "–"}", style = st, color = if (n.pdfPages != null && n.pdfPages != n.pages) c.warn else c.muted)
                Text("oggetti ${s.objects}", style = st, color = c.muted)
                Text("tratti ${s.strokes}", style = st, color = c.muted)
                Text("altri ${s.others}", style = st, color = c.muted)
                Text("sfondi PDF ${s.pdfPaper}", style = st, color = c.muted)
                Text("avvisi ${s.warnings}", style = st, color = if (s.warnings > 0) c.warn else c.muted)
            }
        }
    }
}

@Composable
private fun InfoDialog(onDismiss: () -> Unit) {
    val c = Sdocx.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Chiudi", color = c.accent) } },
        title = { Text("Informazioni e licenza") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val st = MaterialTheme.typography.bodySmall
                Text("I file restano sul telefono: nulla viene inviato in rete.", style = st, color = c.muted)
                Text(
                    "La decodifica usa il motore twangodev/sdocx 1.2.0 (github.com/twangodev/sdocx), distribuito con licenza GPL-3.0. " +
                        "Questa app lo include ed è quindi distribuita agli stessi termini (GPL-3.0 o successiva); il codice sorgente è nel repository PieroDig/mypieroDig.",
                    style = st, color = c.muted,
                )
                Text("Caratteri IBM Plex Sans e IBM Plex Mono, SIL Open Font License 1.1.", style = st, color = c.muted)
            }
        },
        containerColor = c.surface, titleContentColor = c.ink, textContentColor = c.muted,
    )
}
