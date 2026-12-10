package dev.pierodig.sdocx.data

import android.content.Context

/** Giudizi «accettabile» / «da rivedere» per coppia nota–PDF, salvati sul telefono. */
class Verdicts(context: Context) {
    private val prefs = context.getSharedPreferences("verdicts", Context.MODE_PRIVATE)
    fun all(): Map<String, String> = prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
    fun set(key: String, verdict: String) = prefs.edit().putString(key, verdict).apply()
}
