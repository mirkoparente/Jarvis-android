package it.jarvis.telefono

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Le app a cui si può chiedere «cerca questa canzone e falla partire». La ricerca la fanno loro. */
object Musica {
    class App(val nome: String, val pacchetto: String)
    val APP = linkedMapOf("youtube" to App("YouTube", "com.google.android.youtube"), "youtube music" to App("YouTube Music", "com.google.android.apps.youtube.music"),
        "amazon" to App("Amazon Music", "com.amazon.mp3"), "spotify" to App("Spotify", "com.spotify.music"))

    /** "you tube", "amazon music" -> la chiave di APP */
    fun chiave(detto: String) = detto.replace("you tube", "youtube").let { if (it.startsWith("amazon")) "amazon" else it }
    /** Amazon Music alla richiesta standard apre una pagina vuota: le si dà la sua pagina di ricerca, il brano poi lo tocca l'utente. */
    fun intento(a: App, cosa: String) = if ("amazon" in a.pacchetto) Intent(Intent.ACTION_VIEW, Uri.parse("https://music.amazon.it/search/" + Uri.encode(cosa))).setPackage(a.pacchetto) else Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(a.pacchetto)
        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(SearchManager.QUERY, cosa)

    /** YouTube con la richiesta qui sopra si ferma ai risultati: allora si cerca il primo video e si apre quello.
     *  Legge la pagina pubblica dei risultati: se un giorno cambia, torna null e resta la ricerca normale. */
    fun video(a: App, cosa: String): Intent? = if ("youtube" !in a.pacchetto) null else try {
        val h = URL("https://www.youtube.com/results?hl=it&gl=IT&sp=EgIQAQ%253D%253D&search_query=" + URLEncoder.encode(cosa, "UTF-8")).openConnection() as HttpURLConnection
        h.connectTimeout = 4000; h.readTimeout = 5000; h.setRequestProperty("User-Agent", "Mozilla/5.0"); h.setRequestProperty("Cookie", "SOCS=CAI")
        val id = try { primo(h.inputStream.bufferedReader().readText()) } finally { h.disconnect() }
        id?.let { Intent(Intent.ACTION_VIEW, Uri.parse("https://${if (a.nome == "YouTube") "www" else "music"}.youtube.com/watch?v=$it")).setPackage(a.pacchetto) }
    } catch (e: Exception) { Log.w("Jarvis", "primo video: ${e.message}"); null }
    fun primo(pagina: String) = Regex("\"videoRenderer\":\\{\"videoId\":\"([\\w-]{11})\"").find(pagina)?.groupValues?.get(1)

    fun installate(c: Context) = APP.filterValues { intento(it, "").resolveActivity(c.packageManager) != null }
}
