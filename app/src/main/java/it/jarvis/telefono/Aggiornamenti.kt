package it.jarvis.telefono

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/** Le versioni pubblicate su GitHub. Si guarda solo quando l'utente tocca il tasto nelle Impostazioni: da sola l'app non chiede niente. */
object Aggiornamenti {
    class Versione(val numero: String, val indirizzo: String)

    private fun numeri(v: String) = v.trim().removePrefix("v").split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    /** Confronta a numeri, non a lettere: la 1.10 viene dopo la 1.9. */
    fun confronta(a: String, b: String): Int { val x = numeri(a); val y = numeri(b)
        for (i in 0 until maxOf(x.size, y.size)) { val c = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 }); if (c != 0) return c }
        return 0 }

    /** L'ultima versione con un APK, beta comprese; null se non ce ne sono. Va chiamata fuori dal thread principale; senza rete lancia un'eccezione. */
    fun ultima(): Versione? {
        val h = URL("https://api.github.com/repos/mirkoparente/Jarvis-android/releases?per_page=10").openConnection() as HttpURLConnection
        try { h.connectTimeout = 8000; h.readTimeout = 8000; h.setRequestProperty("Accept", "application/vnd.github+json"); h.setRequestProperty("User-Agent", "Jarvis")
            val a = JSONArray(h.inputStream.bufferedReader().use { it.readText() })
            return (0 until a.length()).map { a.getJSONObject(it) }.filter { !it.optBoolean("draft") }.mapNotNull { r -> val f = r.getJSONArray("assets")
                (0 until f.length()).map { f.getJSONObject(it).getString("browser_download_url") }.find { it.endsWith(".apk") }?.let { Versione(r.getString("tag_name").removePrefix("v"), it) } }
                .maxWithOrNull { x, y -> confronta(x.numero, y.numero) }
        } finally { h.disconnect() }
    }
}
