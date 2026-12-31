package it.jarvis.telefono

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.io.File
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** La voce del telefono (Google, voci italiane offline). parla() aspetta la fine: così l'orecchio non sente sé stesso. */
class Voce(private val c: Context, private val imp: Impostazioni) {
    private val audio = c.getSystemService(AudioManager::class.java)
    private val MASCHILE = "-itc-"                                       // la più grave delle voci italiane di Google
    private val pronta = CountDownLatch(1)
    @Volatile private var attesa: CountDownLatch? = null
    @Volatile private var ok = false
    private val stile = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val fuoco = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(stile).build()
    private val tts: TextToSpeech = TextToSpeech(c, { ok = it == TextToSpeech.SUCCESS; pronta.countDown() }, "com.google.android.tts")

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { attesa?.countDown() }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { attesa?.countDown() }
            override fun onError(id: String?, codice: Int) { attesa?.countDown() }
            override fun onStop(id: String?, interrotto: Boolean) { attesa?.countDown() }
        })
    }

    fun voci(): List<Voice> {
        pronta.await(8, TimeUnit.SECONDS)
        return try { tts.voices.orEmpty().filter { it.locale.language == "it" && !it.isNetworkConnectionRequired &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features && !it.name.endsWith("-language") }.sortedBy { it.name } } catch (_: Exception) { emptyList() }
    }

    /** Falso se non è riuscita a parlare. */
    @Synchronized fun parla(scritto: String): Boolean {
        val testo = scritto.replace("Optimus Prime", "Optimus Praim")                       // la voce italiana lo leggerebbe «prime»
        pronta.await(8, TimeUnit.SECONDS)
        if (!ok || testo.isBlank()) return false
        tts.language = Locale.ITALIAN; tts.setAudioAttributes(stile); val stileVoce = Metallo.STILI[imp.effetto] ?: Metallo.PROVE[imp.effetto]
        tts.setSpeechRate(stileVoce?.ritmo ?: 1.05f); tts.setPitch(stileVoce?.tono ?: 1f)
        voci().let { v -> (if (stileVoce != null) v.find { MASCHILE in it.name } else null) ?: v.find { it.name == imp.voce } ?: v.firstOrNull() }?.let { tts.voice = it }
        fermata = false
        if (stileVoce != null) return conEffetto(testo.trim(), stileVoce)
        // la domanda è sempre l'ultima frase: si prepara a parte per farla salire alla fine
        val taglio = if (testo.trimEnd().endsWith("?")) Regex("(?<=[.!?;:])\\s+").findAll(testo.trim()).lastOrNull()?.range?.last?.plus(1) ?: 0 else -1
        val domanda = if (taglio >= 0) try { sintetizza(testo.trim().substring(taglio), true, null) } catch (e: Exception) { Log.w("Jarvis", "domanda: ${e.message}"); null } else null
        audio.requestAudioFocus(fuoco)
        try {
            if (fermata) return true
            if (domanda == null) return dilla(testo)
            if (taglio > 0 && !dilla(testo.trim().substring(0, taglio))) return false
            if (!fermata) suona(domanda.first, domanda.second)
            return true
        } finally { audio.abandonAudioFocusRequest(fuoco) }
    }

    private fun frasi(testo: String) = testo.split(Regex("(?<=[.!?;:])\\s+")).filter { it.isNotBlank() }

    /** Con un effetto ogni frase va preparata prima: mentre ne suona una si prepara la successiva, così aspetta solo la prima. */
    private fun conEffetto(testo: String, s: Metallo.Stile): Boolean {
        val frasi = frasi(testo); val pronte = ArrayBlockingQueue<Any>(2); val da = System.currentTimeMillis(); var prima = true
        val prepara = thread { for ((i, f) in frasi.withIndex()) { if (fermata) break
            pronte.put(try { sintetizza(f, f.endsWith("?"), s, i == frasi.lastIndex) } catch (e: Exception) { Log.w("Jarvis", "effetto: ${e.message}"); null } ?: f) }
            pronte.put(Unit) }
        audio.requestAudioFocus(fuoco)
        try { var bene = true
            while (true) when (val x = pronte.take()) {
                is Pair<*, *> -> if (!fermata) { if (prima) { prima = false; Log.i("Jarvis", "effetto: parla dopo ${System.currentTimeMillis() - da} ms") }; suona(x.first as ShortArray, x.second as Int) }
                is String -> if (!fermata) { prepara.join(3000); bene = dilla(x) && bene }             // non riuscita: la dice com'è
                else -> return bene
            }
        } finally { audio.abandonAudioFocusRequest(fuoco) }
    }

    @Volatile private var fermata = false
    private fun dilla(testo: String): Boolean { val l = CountDownLatch(1); attesa = l
        return tts.speak(testo, TextToSpeech.QUEUE_FLUSH, Bundle(), "j") == TextToSpeech.SUCCESS && l.await(60, TimeUnit.SECONDS) }

    /** La frase in memoria, col tono da domanda e l'effetto se servono; null se non riesce (allora si dice normalmente). */
    private fun sintetizza(testo: String, domanda: Boolean, s: Metallo.Stile?, ultima: Boolean = true): Pair<ShortArray, Int>? {
        val f = File(c.cacheDir, "domanda.wav"); val l = CountDownLatch(1); attesa = l
        try {
            if (tts.synthesizeToFile(testo, Bundle(), f, "d") != TextToSpeech.SUCCESS || !l.await(if (s != null) 10 else 5, TimeUnit.SECONDS)) return null
            val d = f.readBytes(); if (d.size < 1000 || d[22].toInt() != 1 || d[34].toInt() != 16) return null                 // solo mono a 16 bit
            val hz = (d[24].toInt() and 255) or ((d[25].toInt() and 255) shl 8)
            val a = FloatArray((d.size - 44) / 2) { ((d[44 + it * 2].toInt() and 255) or (d[45 + it * 2].toInt() shl 8)) / 32768f }
            val r = (if (s != null && s.ampiezza != 1f) Intonazione.recita(a, hz, s.ampiezza, !domanda && ultima, s.nota) else a).let { if (domanda) Intonazione.domanda(it, hz) else it }.let { if (s != null) Metallo.applica(it, hz, s) else it }; return ShortArray(r.size) { (r[it] * 32767).toInt().toShort() } to hz
        } finally { f.delete() }
    }

    private fun suona(a: ShortArray, hz: Int) {
        val t = AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(a.size * 2).setAudioAttributes(stile)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(hz).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build()
        try { t.write(a, 0, a.size); t.play(); val fine = System.currentTimeMillis() + a.size * 1000L / hz + 500
            while (!fermata && t.playbackHeadPosition < a.size && System.currentTimeMillis() < fine) Thread.sleep(20) } finally { t.release() }
    }

    fun zitta() { fermata = true; tts.stop(); attesa?.countDown() }
    /** Per le prove: la stessa frase con tutte le voci e tutti gli effetti, nella cartella dell'app. */
    @Synchronized fun registra(testo: String) { val d = File(c.getExternalFilesDir(null), "voci").apply { mkdirs() }
        for (v in voci()) { tts.voice = v; for ((nome, s) in Metallo.STILI + Metallo.PROVE) { tts.setSpeechRate(s.ritmo); tts.setPitch(s.tono); frasi(testo).let { l -> l.mapIndexedNotNull { i, f -> sintetizza(f, f.endsWith("?"), s, i == l.lastIndex) } }.takeIf { it.isNotEmpty() }?.let { p -> val hz = p[0].second; val a = p.flatMap { it.first.asList() }
            File(d, "${v.name}_${nome}_$hz.pcm").outputStream().buffered().use { o -> for (x in a) { o.write(x.toInt()); o.write(x.toInt() shr 8) } } } } }
        Log.i("Jarvis", "PROVA voci registrate") }

    fun chiudi() { tts.shutdown() }
}
