package dev.pierodig.sdocx.data

/**
 * Nome di un file scomposto come nella versione web: prefisso tra parentesi quadre ([Lezione]…),
 * eventuale "(1)" finale e data/ora "_aammgg_hhmmss" esclusi dalla chiave di abbinamento.
 */
data class ParsedName(val folder: String, val ext: String, val tag: String, val title: String, val key: String)

private val EXT = Regex("""\.([a-z0-9]+)$""", RegexOption.IGNORE_CASE)
private val TAG = Regex("""^\s*\[([^\]]*)\]\s*""")
private val COPY = Regex("""\s*\(\d+\)\s*$""")
private val STAMP = Regex("""_\d{6}_\d{6}$""")

fun parseName(path: String): ParsedName {
    val parts = path.split('/')
    val fname = parts.last()
    val folder = parts.dropLast(1).joinToString("/")
    val ext = EXT.find(fname)?.groupValues?.get(1)?.lowercase() ?: ""
    var base = fname.replace(EXT, "")
    val tag = TAG.find(base)?.groupValues?.get(1) ?: ""
    base = base.replace(TAG, "").replace(COPY, "").trim()
    val title = base.replace(STAMP, "")
    return ParsedName(folder, ext, tag, title, base.lowercase())
}
