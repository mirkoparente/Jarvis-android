package it.jarvis.telefono

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.util.Log
import java.time.LocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Dalla frase alla risposta. Vive anche senza l'orecchio: con l'ascolto spento si può scrivere lo stesso. */
@SuppressLint("StaticFieldLeak")                              // tiene solo il contesto dell'applicazione
object Mente {
    private const val REPLICA = 8000L                         // tempo per replicare senza dire il nome
    val lavoro = Executors.newSingleThreadScheduledExecutor()
    private lateinit var imp: Impostazioni; private lateinit var voce: Voce; private lateinit var cervello: Cervello; private lateinit var mani: Esecutore
    private var pronta = false
    @Volatile var occupato = false
    @Volatile var sveglioFino = 0L
    @Volatile private var muto = false                        // scritto con l'ascolto spento: risponde solo sullo schermo
    private var conferma: (() -> Risposta)? = null
    private var inizio: String? = null
    private var coda: List<String> = emptyList()              // i passi della routine rimasti dopo una domanda

    @Synchronized fun prepara(c: Context) {
        if (pronta) return
        val a = c.applicationContext
        imp = Impostazioni(a); voce = Voce(a, imp); cervello = Cervello(a, imp); mani = Esecutore(a, imp, cervello); Auto.prepara(a, imp); pronta = true
        lavoro.scheduleWithFixedDelay({ try { Messaggi.ricollega(a) } catch (_: Exception) {} }, 5, 120, TimeUnit.SECONDS)      // se no perde messaggi e pagamenti
    }

    fun torna() { sveglioFino = 0; conferma = null; inizio = null; coda = emptyList(); Stato.modo = if (Stato.servizio != null) Modo.ATTESA else Modo.SPENTO }

    fun fine() {
        occupato = false; muto = false
        if (Stato.servizio == null) { sveglioFino = 0; Stato.modo = Modo.SPENTO }       // la conferma resta: si può scrivere "sì"
        else if (sveglioFino > 0) { sveglioFino = SystemClock.elapsedRealtime() + REPLICA; Stato.modo = Modo.ASCOLTO } else torna()
        lavoro.schedule({ cervello.liberaSeFermo() }, 310, TimeUnit.SECONDS)
    }

    fun rispondi(domanda: String) {
        sveglioFino = SystemClock.elapsedRealtime() + REPLICA
        if (domanda.isEmpty()) { di(Nome.presentazione(imp.titolo) ?: "Eccomi, ${imp.titolo}."); return }
        Stato.detto = domanda; Stato.risposta = ""; Stato.modo = Modo.PENSA
        val si = conferma; val da = inizio; conferma = null; inizio = null
        val n = normale(domanda)
        var presenta = if (si == null && da == null) Nome.presentazione(imp.titolo) else null            // non quando si risponde a una sua domanda
        val passi = Routine.cerca(Routine.leggi(imp.routine), domanda)
        var r = when {
            si != null && Regex("^(si|certo|ok|okay|va bene|esatto|confermo|vai|procedi|fallo)\\b").containsMatchIn(n) -> si()
            si != null && Regex("^(no|annulla|lascia|niente|non)\\b").containsMatchIn(n) -> Risposta("D'accordo, lascio stare.")
            da != null && Regex("no|no grazie|niente|annulla|lascia (?:stare|perdere)|da nessuna parte").matches(n) -> Risposta("D'accordo.")
            passi != null -> { coda = passi; Risposta("") }
            Nome.congedo(domanda) -> { di("A dopo, ${imp.titolo}."); sveglioFino = 0; return }
            else -> {
                var a = Comandi.capisci(domanda, LocalDateTime.now())
                if (da != null && (a is Azione.Domanda || a is Azione.Chiedi)) {                         // risponde a "A che ora?"
                    val resto = if (da.endsWith("alle ")) domanda.replace(Regex("^(?i)(alle|all'|per le|le)\\s*"), "") else domanda
                    a = Comandi.capisci(da + resto, LocalDateTime.now())
                }
                if (a is Azione.Domanda && cervello.ragiona(a.testo)) { val attesa = presenta?.let { "$it Ci penso." } ?: "Ci penso, ${imp.titolo}."; presenta = null          // lo dice mentre già pensa
                    Stato.risposta = attesa; if (!muto) thread { voce.parla(attesa) } }
                mani.esegui(a)
            }
        }
        if (r.conferma == null && r.inizio == null && coda.isNotEmpty()) r = continua(r.testo)
        conferma = r.conferma; inizio = r.inizio
        val p = presenta; val doppio = "${imp.titolo}, "                                         // «Padrone, sono Optimus Prime. Padrone, …»
        di(if (p == null || r.testo.isBlank()) r.testo else "$p " + if (r.testo.startsWith(doppio, true)) r.testo.drop(doppio.length).replaceFirstChar { it.uppercase() } else r.testo)
        if (r.basta) sveglioFino = 0
    }

    /** I passi di una routine, fino alla fine o alla prima domanda. */
    private fun continua(prima: String): Risposta {
        val detti = ArrayList<String>(); var basta = false; if (prima.isNotEmpty()) detti += prima
        while (coda.isNotEmpty()) {
            val p = coda.first(); coda = coda.drop(1)
            val a = Comandi.capisci(p, LocalDateTime.now())
            val r = if (a is Azione.Domanda) Risposta("Il passo «$p» non lo capisco.") else mani.esegui(a)
            detti += r.testo; basta = basta || r.basta
            if (r.conferma != null || r.inizio != null) return Risposta(detti.joinToString(" "), r.conferma, r.inizio)
        }
        return Risposta(detti.joinToString(" "), basta = basta)
    }

    /** Parla per primo (messaggi, macchina). Tace se è spento, in telefonata o se aspetta già una risposta. */
    fun annuncia(r: Risposta) { lavoro.execute {
        if (Stato.servizio == null || conferma != null || inizio != null || !mani.libero()) return@execute
        occupato = true; sveglioFino = SystemClock.elapsedRealtime() + REPLICA
        try { conferma = r.conferma; inizio = r.inizio; di(r.testo) } finally { fine() } } }

    fun messaggio(m: Messaggi.Chat) { if (mani.messaggiPermessi() && (imp.annuncia || Auto.inAuto()))
        annuncia(Risposta("Messaggio da ${m.nome}. Lo leggo?", conferma = { mani.esegui(Azione.LeggiMessaggi(m.nome)) })) }

    fun foto(f: java.io.File, domanda: String, cancella: Boolean) { lavoro.execute { occupato = true; muto = Stato.servizio == null
        Stato.detto = domanda; Stato.risposta = ""; Stato.modo = Modo.PENSA
        try { val b = try { Scatto.piccola(f) } finally { if (cancella) f.delete() }; di(cervello.guarda(b, domanda)) }
        catch (e: Throwable) { Log.e("Jarvis", "foto", e); Stato.risposta = "Non sono riuscito a guardare la foto." } finally { fine() } } }

    fun di(testo: String) { Stato.risposta = testo; if (muto) return; Stato.modo = Modo.PARLA; if (!voce.parla(testo)) Log.w("Jarvis", "voce non disponibile") }
    fun zitto() { if (pronta) voce.zitta() }

    /** Tasto PARLA: come dire "Sveglia Jarvis", ma senza che risponda. Se sta parlando, lo zittisce. */
    fun ascoltaAdesso() { voce.zitta(); sveglioFino = SystemClock.elapsedRealtime() + REPLICA; if (!occupato) Stato.modo = Modo.ASCOLTO }

    fun scritto(testo: String) {
        if (occupato) voce.zitta()
        lavoro.execute { occupato = true; muto = Stato.servizio == null
            try { rispondi(Nome.richiamo(testo) ?: testo) } catch (e: Throwable) { Log.e("Jarvis", "scritto", e); Stato.risposta = "Non ci sono riuscito." } finally { fine() } }
    }

    /** Il saluto dell'accensione: non tocca lo schermo e tace se sta già facendo altro. */
    fun saluta(testo: String, ancora: () -> Boolean, finito: () -> Unit) { if (occupato) finito() else lavoro.execute { try {
        if (ancora() && sveglioFino == 0L && mani.libero()) { occupato = true; try { voce.parla(testo) } finally { fine() } } } finally { finito() } } }

    fun provaVoce(testo: String) { lavoro.execute { occupato = true; try { di(testo) } finally { fine() } } }
    fun registraVoci(testo: String) { lavoro.execute { voce.registra(testo) } }
    fun voci() = voce.voci().map { it.name }
}
