package it.jarvis.telefono

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class Modo { SPENTO, AVVIO, ATTESA, ASCOLTO, PENSA, PARLA }

/** Quello che la schermata mostra. */
object Stato {
    @Volatile var modo = Modo.SPENTO
    @Volatile var detto = ""
    @Volatile var risposta = ""
    @Volatile var servizio: Orecchio? = null
}

/** L'orecchio sempre attivo. Microfono -> soglia di volume -> Vosk cerca solo "Jarvis" -> Parakeet trascrive -> si esegue.
 *  Niente audio salvato, niente frasi scartate nei registri. */
class Orecchio : Service() {
    companion object {
        private const val HZ = 16000; private const val BLOCCO = 800                          // 50 ms
        private const val PAUSA = 1000L; private const val REPLICA = 8000L                    // silenzio che chiude la frase; tempo per replicare
        private const val LUNGA = 20_000 / 50                                                 // oltre è la TV
        private const val CANALE = "ascolto"; private const val AVVISI = "avvisi"
        const val SPEGNI = "spegni"; const val PARLA = "parla"

        fun accendi(c: Context) { Impostazioni(c).ascolto = true; c.startForegroundService(Intent(c, Orecchio::class.java)) }
        fun spegni(c: Context) { Impostazioni(c).ascolto = false; c.stopService(Intent(c, Orecchio::class.java)) }

        fun canali(c: Context) = c.getSystemService(NotificationManager::class.java).apply {
            createNotificationChannel(NotificationChannel(CANALE, "Ascolto attivo", NotificationManager.IMPORTANCE_LOW))
            createNotificationChannel(NotificationChannel(AVVISI, "Avvisi di Jarvis", NotificationManager.IMPORTANCE_DEFAULT)) }

        /** Android non lascia riaccendere il microfono da soli in sottofondo: serve un tocco. */
        fun chiediTocco(c: Context) = canali(c).notify(2, Notification.Builder(c, AVVISI).setSmallIcon(R.drawable.notifica).setAutoCancel(true)
            .setContentTitle("${Nome.scelto} non ti sta ascoltando").setContentText("Tocca per riattivare l'ascolto")
            .setContentIntent(PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java).putExtra("riaccendi", true), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())
    }

    private var blocco: PowerManager.WakeLock? = null
    private var parakeet: OfflineRecognizer? = null
    @Volatile private var vivo = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Mente.prepara(this); canali(this)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) { SPEGNI -> { spegni(this); return START_NOT_STICKY }; PARLA -> { Mente.ascoltaAdesso(); return START_STICKY } }
        if (vivo) return START_STICKY
        try { startForeground(1, notifica("In ascolto di «${Nome.scelto}»"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
            if (Auto.permesso()) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0) }
        catch (e: Exception) { Log.w("Jarvis", "microfono non concesso in sottofondo: ${e.message}"); chiediTocco(this); stopSelf(); return START_NOT_STICKY }
        vivo = true; Stato.servizio = this; Stato.modo = Modo.AVVIO
        getSystemService(NotificationManager::class.java).cancel(2)
        blocco = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:orecchio").apply { acquire() }
        Thread({ try { ascolta() } catch (e: Throwable) { Log.e("Jarvis", "orecchio", e); Stato.risposta = "L'ascolto si è fermato: ${e.message}"; stopSelf() } }, "orecchio").start()
        return START_STICKY
    }

    override fun onDestroy() {
        vivo = false; Stato.servizio = null; Stato.modo = Modo.SPENTO
        Mente.zitto(); Mente.sveglioFino = 0; Mente.lavoro.execute { parakeet?.release(); parakeet = null }
        blocco?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    private fun notifica(testo: String): Notification {
        fun azione(a: String, n: Int) = PendingIntent.getService(this, n, Intent(this, Orecchio::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CANALE).setSmallIcon(R.drawable.notifica).setContentTitle(Nome.scelto).setContentText(testo).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(Notification.Action.Builder(null, "Parla", azione(PARLA, 3)).build())
            .addAction(Notification.Action.Builder(null, "Spegni", azione(SPEGNI, 4)).build()).build()
    }

    // ------------------------------------------------------------------------------------- ascolto ---
    private fun ascolta() {
        val modello = Model(Modelli.vosk(this).path)
        var nomi = Nome.sveglie(); var sveglia = riconoscitore(modello, nomi); var severo = riconoscitore(modello, nomi, Nome.PAROLE)
        Mente.lavoro.execute { try { trascrittore() } catch (e: Throwable) { Log.e("Jarvis", "parakeet", e) } }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) throw SecurityException("manca il permesso del microfono")
        val am = getSystemService(AudioManager::class.java)
        var suMusica = false; var mic = microfono(false); var giri = 0; var zitta = 0; var dopo = 0
        try {
            mic.startRecording(); Stato.modo = Modo.ATTESA
            val prima = ArrayDeque<ShortArray>(); var frase: ArrayList<ShortArray>? = null
            var fondo = 0.003; var forti = 0; var ultima = 0L; var voceBlocchi = 0; var chiamato = false; var troppo = false; var libero = 0L
            while (vivo) {
                val b = ShortArray(BLOCCO); var letti = 0
                while (letti < BLOCCO && vivo) { val k = mic.read(b, letti, BLOCCO - letti); if (k < 0) error("microfono perso ($k)"); letti += k }
                val ora = SystemClock.elapsedRealtime()
                // con la musica passa al microfono delle chiamate in vivavoce, che cancella il suono delle casse; torna indietro dopo 3 s di silenzio
                if (++giri % 10 == 0 && !Mente.occupato && am.mode == AudioManager.MODE_NORMAL) {
                    zitta = if (am.isMusicActive) 0 else zitta + 1
                    if (if (suMusica) zitta >= 6 && frase == null else zitta == 0 && !chiamato) { /* la canzone che attacca sembra una frase: si butta */
                        suMusica = !suMusica; mic.stop(); mic.release(); mic = microfono(suMusica); mic.startRecording()
                        prima.clear(); frase = null; forti = 0; fondo = 0.003; sveglia.reset(); Log.i("Jarvis", if (suMusica) "microfono per la musica" else "microfono normale"); continue }
                }
                if (Mente.occupato || am.mode != AudioManager.MODE_NORMAL) {                      // pensa, parla o c'è una telefonata: non ascolta
                    if (frase != null) sveglia.reset(); frase = null; prima.clear(); forti = 0; libero = ora; continue }
                if (ora - libero < 300) continue                                             // l'eco della sua voce
                val sveglio = Mente.sveglioFino > 0
                val v = sqrt(b.sumOf { it.toDouble() * it } / BLOCCO) / 32768; val forte = v > max(0.004, fondo * 2.5)
                fondo = if (v < fondo) v * .3 + fondo * .7 else min(.02, fondo * 1.003)
                forti = if (forte) forti + 1 else 0
                val f = frase
                if (f == null) {
                    if (nomi != Nome.sveglie()) { nomi = Nome.sveglie(); sveglia.close(); severo.close(); sveglia = riconoscitore(modello, nomi); severo = riconoscitore(modello, nomi, Nome.PAROLE)       // ha cambiato nome
                        getSystemService(NotificationManager::class.java).notify(1, notifica("In ascolto di «${Nome.scelto}»")) }
                    prima.addLast(b); if (prima.size > 12) prima.removeFirst()
                    if (forti >= 3) { frase = ArrayList(prima); prima.clear(); ultima = ora; voceBlocchi = 3; chiamato = false; troppo = false; dopo = 0
                        if (!sveglio) frase.forEach { if (sente(sveglia, nomi, it)) chiamato = true } }
                    else if (sveglio && ora > Mente.sveglioFino) Mente.torna()
                    continue
                }
                if (!troppo) f.add(b); if (forte) { ultima = ora; voceBlocchi++ }
                if (!sveglio && sente(sveglia, nomi, b)) chiamato = true
                if (suMusica) {                                                                    // il silenzio può non arrivare mai: ultimi 2 s prima del nome, poi 4 s di comando
                    if (chiamato || sveglio) { if (++dopo > 80) ultima = 0 } else { dopo = 0; if (f.size > 60) f.subList(0, 20).clear() } }
                if (f.size > LUNGA) { if (sveglio || chiamato) ultima = 0 else { f.clear(); troppo = true; sveglia.reset() } }
                if (ora - ultima > PAUSA) {
                    if (!chiamato && !sveglio && sveglia.finalResult.let { t -> nomi.any { it in t } }) chiamato = true
                    sveglia.reset()
                    if (voceBlocchi >= 5 && !troppo && (chiamato || sveglio)) { Mente.occupato = true; val tutto = unisci(f); val m = suMusica; val s = if (sveglio) emptyList() else parole(severo, f); Mente.lavoro.execute { capisci(tutto, sveglio, m, s) } }
                    frase = null; forti = 0; chiamato = false
                }
            }
        } finally { mic.stop(); mic.release(); sveglia.close(); severo.close(); modello.close() }
    }

    @android.annotation.SuppressLint("MissingPermission")                                          // controllato in ascolta()
    private fun microfono(musica: Boolean) = AudioRecord(if (musica) MediaRecorder.AudioSource.VOICE_COMMUNICATION else MediaRecorder.AudioSource.VOICE_RECOGNITION,
        HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(AudioRecord.getMinBufferSize(HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), HZ * 2))
        .also { check(it.state == AudioRecord.STATE_INITIALIZED) { "microfono non disponibile" } }
    private fun riconoscitore(m: Model, nomi: List<String>, altre: List<String> = emptyList()) = Recognizer(m, HZ.toFloat(),
        nomi.flatMap { listOf("svegliati $it", "sveglia $it", "ehi $it", it) }.plus(altre).plus("[unk]").joinToString(", ", "[", "]") { "\"$it\"" })
    private fun sente(r: Recognizer, nomi: List<String>, b: ShortArray) = (if (r.acceptWaveForm(b, b.size)) r.result else r.partialResult).let { t -> nomi.any { it in t } }
    /** Secondo parere sulla frase intera: parola e secondo in cui finisce. Vosk conta i secondi da quando è nato, anche dopo reset(). */
    private var contati = 0.0; private var contatore: Recognizer? = null
    private fun parole(r: Recognizer, f: List<ShortArray>): List<Pair<String, Double>> = try { if (contatore !== r) { contatore = r; contati = 0.0 }; val da = contati; contati += f.size * BLOCCO / HZ.toDouble()
        r.setWords(true); f.forEach { r.acceptWaveForm(it, it.size) }
        val l = org.json.JSONObject(r.finalResult).optJSONArray("result"); r.reset()
        (0 until (l?.length() ?: 0)).map { l!!.getJSONObject(it) }.map { it.getString("word") to it.getDouble("end") - da }.filter { it.first != "[unk]" } } catch (e: Exception) { Log.w("Jarvis", "secondo parere: ${e.message}"); emptyList() }
    private fun unisci(f: List<ShortArray>) = FloatArray(f.size * BLOCCO) { f[it / BLOCCO][it % BLOCCO] / 32768f }
    

    private fun trascrittore() = parakeet ?: run {
        check(Modelli.pronti(this, Modelli.ORECCHIO)) { "modello della voce non ancora scaricato" }
        val t = SystemClock.elapsedRealtime(); fun p(n: String) = Modelli.percorso(this, n)
        OfflineRecognizer(config = OfflineRecognizerConfig(modelConfig = OfflineModelConfig(
            transducer = OfflineTransducerModelConfig(p("encoder.int8.onnx"), p("decoder.int8.onnx"), p("joiner.int8.onnx")),
            tokens = p("tokens.txt"), modelType = "nemo_transducer", numThreads = 4))).also { parakeet = it
            Log.i("Jarvis", "Parakeet pronto in ${SystemClock.elapsedRealtime() - t} ms") }
    }

    fun trascrivi(audio: FloatArray): String {
        val r = trascrittore(); val s = r.createStream()
        try { s.acceptWaveform(audio, HZ); r.decode(s); return r.getResult(s).text.trim() } finally { s.release() }
    }

    // ------------------------------------------------------------------------------------ risposta ---
    private fun capisci(audio: FloatArray, sveglio: Boolean, musica: Boolean, severo: List<Pair<String, Double>>) {
        try {
            if (sveglio) Stato.modo = Modo.PENSA
            val t = SystemClock.elapsedRealtime(); val testo = trascrivi(audio)
            val domanda = Nome.richiamo(testo) ?: (if (musica) Nome.inMezzo(testo) else null) ?: (if (sveglio) null else storpiato(testo, severo, audio)) ?:
                if (sveglio && testo.isNotEmpty()) testo else { Log.i("Jarvis", "sentito forse il nome, ma non era per me"); return }
            Log.i("Jarvis", "trascritti ${audio.size / HZ} s in ${SystemClock.elapsedRealtime() - t} ms")
            Mente.rispondi(domanda)
        } catch (e: Throwable) { Log.e("Jarvis", "capisci", e); Mente.di("Non riesco a capire la voce: ${e.message}.") }
        finally { Mente.fine() }
    }

    private fun storpiato(testo: String, severo: List<Pair<String, Double>>, audio: FloatArray): String? {
        val r = Nome.storpiato(testo, severo.map { it.first }) ?: return null
        Log.i("Jarvis", "nome recuperato"); if (r != Nome.DOPO) return r
        val da = (severo.first { it.first in Nome.sveglie() }.second * HZ).toInt()
        return if (audio.size - da < HZ * 1.6) "" else Nome.senzaPrime(trascrivi(audio.copyOfRange(da, audio.size))).trim(' ', ',', '.', '!')          // c'è sempre un secondo di silenzio in coda
    }

    fun provaAudio(file: File) = Mente.lavoro.execute {
        Mente.occupato = true
        try { val d = file.readBytes(); val a = FloatArray((d.size - 44) / 2) { ((d[44 + it * 2].toInt() and 255) or (d[45 + it * 2].toInt() shl 8)) / 32768f }
            val t = SystemClock.elapsedRealtime(); Log.i("Jarvis", "PROVA audio: «${trascrivi(a)}» in ${SystemClock.elapsedRealtime() - t} ms") }
        catch (e: Throwable) { Log.e("Jarvis", "PROVA audio", e) } finally { Mente.fine() }
    }
}

class Avvio : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (Impostazioni(c).ascolto) Orecchio.chiediTocco(c) }
}

/** adb shell am broadcast -a it.jarvis.telefono.PROVA -n it.jarvis.telefono/.Prova --es frase "che ore sono" */
class Prova : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Mente.prepara(c)
        i.getStringExtra("audio")?.let { Stato.servizio?.provaAudio(File(c.getExternalFilesDir(null), it)) }
        i.getStringExtra("foto")?.let { Mente.foto(File(c.getExternalFilesDir(null), it), i.getStringExtra("domanda").orEmpty(), false) }
        i.getStringExtra("pc")?.let { Impostazioni(c).apply { pc = it; impronta = i.getStringExtra("impronta").orEmpty() } }
        i.getStringExtra("frase")?.let { Mente.scritto(it) }
        if (i.hasExtra("impostazioni")) c.startActivity(Intent(c, ImpostazioniActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        i.getStringExtra("voci")?.let { Mente.registraVoci(it) }
        i.getStringExtra("dici")?.let { Mente.provaVoce(it) }
        i.getStringExtra("effetto")?.let { Impostazioni(c).effetto = it }
        if (i.hasExtra("globo")) Globo.ritratti(c, c.getExternalFilesDir(null)!!)
        if (i.hasExtra("stacca")) { Messaggi.provaStacca(); Log.i("Jarvis", "PROVA: notifiche staccate") }
        if (i.hasExtra("stato")) Log.i("Jarvis", "PROVA stato: ${Stato.modo} «${Stato.detto}» -> «${Stato.risposta}»")
        // cosa capirebbe, senza fare niente
        i.getStringExtra("capisci")?.let { Log.i("Jarvis", "PROVA capisci: ${Comandi.capisci(it, LocalDateTime.now())}") }
    }
}
