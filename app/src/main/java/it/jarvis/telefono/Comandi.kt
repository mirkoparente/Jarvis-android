package it.jarvis.telefono

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Quello che l'utente vuole. Lo smistamento è a parole chiave, come nel Jarvis del PC: prevedibile e immediato. */
sealed class Azione {
    data class Sveglia(val quando: LocalDateTime, val giorni: List<Int> = emptyList()) : Azione()     // giorni: 1 = lunedì
    object MostraSveglie : Azione()
    data class Timer(val secondi: Int) : Azione()
    data class LeggiAgenda(val giorno: LocalDate, val giorni: Int = 1) : Azione()
    data class Evento(val titolo: String, val giorno: LocalDate, val ora: LocalTime?, val promemoria: Boolean = false) : Azione()
    data class Appunta(val testo: String) : Azione()
    data class LeggiNote(val soloOggi: Boolean) : Azione()
    data class CercaNote(val cosa: String) : Azione()
    object CancellaUltimaNota : Azione()
    data class Apri(val app: String) : Azione()
    data class Torcia(val accesa: Boolean) : Azione()
    data class Chiama(val chi: String) : Azione()
    data class Messaggio(val chi: String, val testo: String) : Azione()
    data class Naviga(val dove: String) : Azione()
    /** percento = valore preciso; se null si sposta di "passo" (+1 alza, -1 abbassa, 0 muto). */
    data class Volume(val percento: Int?, val passo: Int = 0) : Azione()
    data class Musica(val tasto: Int) : Azione()
    /** app: una chiave di Musica.APP, null = la preferita */
    data class Suona(val cosa: String, val app: String?) : Azione()
    object CheOra : Azione()
    object CheGiorno : Azione()
    object Batteria : Azione()
    data class Meteo(val citta: String?, val domani: Boolean) : Azione()
    data class ListaAggiungi(val cose: List<String>) : Azione()
    object ListaLeggi : Azione()
    data class ListaTogli(val cose: List<String>) : Azione()
    object ListaSvuota : Azione()
    data class Speso(val centesimi: Int, val per: String) : Azione()
    /** periodo: oggi, settimana, mese, anno */
    data class QuantoSpeso(val periodo: String, val per: String?) : Azione()
    object CancellaUltimaSpesa : Azione()
    data class LeggiMessaggi(val chi: String?) : Azione()
    data class Ricorda(val fatto: String) : Azione()
    object CosaSai : Azione()
    /** null = tutto */
    data class Dimentica(val cosa: String?) : Azione()
    object NuovoDiscorso : Azione()
    data class LeggiMail(val chi: String?) : Azione()
    data class Rispondi(val chi: String?, val testo: String) : Azione()
    object Buongiorno : Azione()
    object Diagnosi : Azione()
    object Parcheggiato : Azione()
    object DoveParcheggio : Azione()
    /** 0 silenzioso, 1 vibrazione, 2 normale: come AudioManager.RINGER_MODE_* */
    data class Suoneria(val modo: Int) : Azione()
    data class Foto(val domanda: String) : Azione()
    data class ChiediPc(val testo: String) : Azione()
    /** Manca un pezzo: chiede, e la risposta si attacca dopo "inizio". */
    data class Chiedi(val domanda: String, val inizio: String) : Azione()
    data class Domanda(val testo: String) : Azione()
}

object Comandi {
    const val PLAY_PAUSA = 85; const val SUCCESSIVA = 87; const val PRECEDENTE = 88; const val PLAY = 126; const val PAUSA = 127

    private const val METTI = "(?:metti|mettimi|imposta|impostami|punta|puntami|crea|aggiungi|fissa|attiva|programma|fai|avvia|fammi)"
    private const val SEGNA = "(?:segna|segnami|aggiungi|metti|mettimi|crea|fissa|fissami|inserisci|prendi|programma|annota|imposta)"
    private const val CORTESIA = "^(?:(?:per favore|mi puoi|puoi|potresti|vorrei che|senti|ok|allora|e) )*"
    private val INFINITI = mapOf("mettere" to "metti", "impostare" to "imposta", "aprire" to "apri", "chiamare" to "chiama", "aggiungere" to "aggiungi",
        "segnare" to "segna", "accendere" to "accendi", "spegnere" to "spegni", "leggere" to "leggi", "leggermi" to "leggimi", "alzare" to "alza",
        "abbassare" to "abbassa", "appuntare" to "appunta", "scrivere" to "scrivi", "mandare" to "manda", "svegliarmi" to "svegliami",
        "ricordarmi" to "ricordami", "portarmi" to "portami", "avviare" to "avvia")

    fun capisci(testo: String, ora: LocalDateTime): Azione {
        val pulito = testo.trim().split(Regex("\\s+")).let { p ->          // "puoi aprire Spotify" -> "apri Spotify"
            val i = p.take(4).indexOfFirst { normale(it) in INFINITI }
            if (i > 0 && normale(p[i - 1]) in setOf("puoi", "potresti")) listOf(INFINITI.getValue(normale(p[i]))) + p.drop(i + 1) else p
        }.joinToString(" ")
        val prima = Frase(euro(pulito))
        val f = Regex(CORTESIA).find(prima.n)?.takeIf { it.value.isNotEmpty() && it.value.length < prima.n.length }?.let { Frase(prima.da(it.value.length)) } ?: prima
        val n = f.n
        val oggi = ora.toLocalDate()
        fun c(r: String) = Regex(r).containsMatchIn(n)
        fun m(r: String) = Regex(r).find(n)

        // ---- memoria. "Ricordati che domani..." o "che devo..." sono cose da fare: restano note
        m("^(?:ricordati|ricorda|tieni a mente|tieni presente|memorizza) che\\b")?.let {
            val cosa = f.da(it.range.last + 2)
            if (cosa.isEmpty()) return Azione.Chiedi("Cosa devo ricordare?", "ricordati che ")
            return if (c("\\b(?:oggi|domani|dopo ?domani|stasera|stamattina|stanotte|devo|dobbiamo)\\b")) Azione.Appunta(cosa) else Azione.Ricorda(cosa)
        }
        if (c("^(?:cosa|che cosa|che) (?:sai|ti ricordi|ricordi) (?:di|su) me\\b|^cosa ti ho detto di me\\b")) return Azione.CosaSai
        if (c("^(?:cambiamo (?:argomento|discorso)|ricominciamo|nuova conversazione|dimentica (?:la|questa) conversazione)$")) return Azione.NuovoDiscorso
        if (c("^(?:dimentica|scorda|cancella) tutto(?: quello che (?:sai|ti ho detto))?(?: (?:di|su) me)?$")) return Azione.Dimentica(null)
        m("^(?:dimentica|dimenticati|scorda|scordati)(?: (?:che|di|del|della|dell|il|la|l))?\\b")?.let {
            val cosa = f.da(it.range.last + 2)
            return if (cosa.isEmpty()) Azione.Chiedi("Cosa devo dimenticare?", "dimentica ") else Azione.Dimentica(cosa)
        }

        // ---- note (prima di tutto: "appunta che domani alle 5 ho il dentista" è una nota, non un evento)
        m("^(?:(?:a |la )punta(?= che)|appunta(?:mi|ti)?|annota(?:mi|ti)?|segna(?:mi|ti)? che|ricordati che|prendi (?:nota|appunti)|scrivi (?:una |nelle |un )?(?:nota|note|appunto)|(?:aggiungi|metti|crea) (?:una |alle |nelle |un )?(?:nota|note|appunto))(?: che| di)?\\b")?.let {
            val cosa = f.da(it.range.last + 2)
            return if (cosa.isEmpty()) Azione.Chiedi("Cosa devo appuntare?", "appunta ") else Azione.Appunta(cosa)
        }
        if (c("^(?:cancella|elimina|togli) l ultim[ao] (?:nota|appunto)")) return Azione.CancellaUltimaNota
        m("^(?:cerca (?:nelle|tra le|nei|fra le) (?:mie |miei )?(?:note|appunti)|cosa ho (?:scritto|appuntato|annotato)(?: nelle note)?)(?: su| di| riguardo a?)? ?")?.let {
            val cosa = f.da(it.range.last + 1).takeIf { x -> it.range.last + 1 < n.length && x.isNotEmpty() }
            return if (cosa == null || Tempo.giorno(normale(cosa), oggi) != null) Azione.LeggiNote(cosa != null && "oggi" in normale(cosa)) else Azione.CercaNote(cosa)
        }
        if (c("^(?:leggi|leggimi|dimmi|mostrami|quali sono|che|elenca).*\\b(?:note|appunti)\\b")) return Azione.LeggiNote(c("\\boggi\\b"))

        // ---- musica con il nome dell'app: è chiaro, viene prima di liste e calendario
        val app = "(you ?tube(?: music)?|amazon(?: music)?|spotify)"; val suona = "(?:metti|mettimi|riproduci|suona|avvia|fai partire|fammi (?:sentire|ascoltare|vedere)|voglio (?:sentire|ascoltare|vedere))"
        (m("^(?:$suona|cerca|cercami) (.+?) (?:su|con|da|in) $app$")?.let { gruppo(f, it, 1) to it.groupValues[2] }
            ?: m("^(?:$suona|cerca|cercami) (?:su|con|da|in) $app(?: (.+))?$")?.let { gruppo(f, it, 2) to it.groupValues[1] }
            ?: m("^apri $app e (?:$suona|cerca|cercami) (.+)$")?.let { gruppo(f, it, 2) to it.groupValues[1] })?.let { (cosa, dove) ->
            if (!(dove == "amazon" && c("^cerca")))                                                                // «cerca le scarpe su Amazon» è il negozio
                return canzone(cosa).let { if (it.isEmpty()) Azione.Chiedi("Cosa metto?", "metti su $dove ") else Azione.Suona(it, Musica.chiave(dove)) } }

        // ---- PC, giornata, messaggi
        m("^(?:chiedi|domanda|fatti dire) (?:al|dal|a) (?:pc|computer|jarvis (?:del|sul) (?:pc|computer))\\b")?.let {
            val cosa = f.da(it.range.last + 2)
            return if (cosa.isEmpty()) Azione.Chiedi("Cosa gli chiedo?", "chiedi al pc ") else Azione.ChiediPc(cosa)
        }
        if (c("\\b(?:obsidian|vault)\\b")) return Azione.ChiediPc(testo.trim())
        if (c("^buongiorno\\b(?: \\w+)?$|^(?:com e|come sara|dimmi|raccontami) la mia giornata\\b|^riepilogo\\b")) return Azione.Buongiorno
        if (c("^(?:(?:fai|avvia|dammi|dimmi|mostrami|com e|qual e) )?(?:il |lo |la |una |un )?(?:stato (?:del telefono|del sistema|dei sistemi)|diagnostica|diagnosi|check|check up|controllo dei sistemi)$|^come sta il telefono$|^stato$")) return Azione.Diagnosi
        val mail = "(?:mail|email|e mail|posta)"
        m("^(?:leggi|leggimi|sentiamo|dimmi|cosa dice|cosa dicono|controlla) (?:(?:le|la|l) )?(?:(?:mie|mia|nuove|nuova|ultime|ultima) )*$mail(?: (?:nuove|nuova|non lette|su gmail|di gmail))?(?: (?:di|da|del|della) (.+))?$")?.let { return Azione.LeggiMail(gruppo(f, it, 1)) }
        if (c("^(?:ho|ci sono|c e|e arrivata|sono arrivate|ho ricevuto)(?: (?:nuove|nuova|una|delle|altre))* $mail\\b|^chi mi ha (?:mandato|scritto) (?:una |la )?$mail")) return Azione.LeggiMail(null)
        m("^cosa (?:mi )?(?:ha|hanno) (?:scritto|mandato|detto) (.+)$")?.let { return Azione.LeggiMessaggi(gruppo(f, it, 1)) }
        m("^(?:leggi|leggimi|sentiamo|dimmi) (?:(?:i|gli|il|l) )?(?:(?:nuovi|ultimi|ultimo) )?messagg(?:i|io)(?: (?:nuovi|non letti|su whatsapp|di whatsapp))?(?: (?:di|da|del|della) (.+))?$")?.let { return Azione.LeggiMessaggi(gruppo(f, it, 1)) }
        if (c("^(?:ho|ci sono|c e|e arrivato|sono arrivati|qualche)(?: (?:nuovi|nuovo|un|dei|altri))* messagg(?:i|io)\\b|^chi mi ha scritto")) return Azione.LeggiMessaggi(null)
        m("^(?:rispondi|rispondigli|rispondile)\\b(?: (?:a|ad|al|alla) (.+?)(?= (?:che|dicendo|con)\\b))?(?: (?:che|dicendo(?: che)?|con))?(?: |$)")?.let {
            val cosa = if (it.range.last + 1 >= n.length) "" else f.da(it.range.last + 1)
            return if (cosa.isEmpty()) Azione.Chiedi("Cosa rispondo?", "$pulito ".replace("Rispondi", "rispondi")) else Azione.Rispondi(gruppo(f, it, 1), cosa)
        }

        // ---- soldi spesi (prima della lista: "ho speso" non è "la spesa")
        if (c("^(?:cancella|elimina|togli) l ultima spesa")) return Azione.CancellaUltimaSpesa
        m("^quanto (?:ho|abbiamo) speso\\b")?.let {
            val quando = m("\\b(?:oggi|(?:in |di )?quest[oa] (?:settimana|mese|anno)|quest anno|nell ultimo mese)\\b")
            val per = f.senza(it.range, quando?.range).replace(Regex("^(?i)(di|per|in|al|alla|a)\\s+"), "")
            val p = quando?.value.orEmpty()
            return Azione.QuantoSpeso(when { "oggi" in p -> "oggi"; "settimana" in p -> "settimana"; "anno" in p -> "anno"; else -> "mese" }, per.ifEmpty { null })
        }
        m("^(?:ho )?(?:speso|pagato) (?:(.+?) )?(\\d+|un) euro(?: e (\\d{1,2})(?: centesimi)?)?\\b(?: (?:di|per|in|al|allo|alla|a|dal|dalla|da)\\b)?")?.let {
            val cent = (it.groupValues[2].toIntOrNull() ?: 1) * 100 + (it.groupValues[3].toIntOrNull() ?: 0)
            val per = gruppo(f, it, 1) ?: f.da(it.range.last + 2)
            return if (per.isEmpty()) Azione.Chiedi("Per cosa?", "$pulito per ".replace(Regex("[.!]+ per $"), " per ")) else Azione.Speso(cent, per)
        }

        // ---- lista della spesa
        val lista = "(?:lista(?: della spesa)?|spesa)"
        if (c("^(?:svuota|azzera|cancella) (?:tutta )?(?:la )?$lista$")) return Azione.ListaSvuota
        m("^(?:aggiungi|metti|mettimi|segna|scrivi) (?:alla|nella|in|sulla) $lista (.+)$")?.let { return Azione.ListaAggiungi(cose(gruppo(f, it, 1)!!)) }
        m("^(?:aggiungi|metti|mettimi|segna|scrivi) (.+) (?:alla|nella|in|sulla) $lista$")?.let { return Azione.ListaAggiungi(cose(gruppo(f, it, 1)!!)) }
        m("^(?:togli|cancella|elimina|leva) (.+) dalla $lista$|^ho (?:preso|comprato) (.+)$")?.let { return Azione.ListaTogli(cose(gruppo(f, it, 1) ?: gruppo(f, it, 2)!!)) }
        if (c("\\blista della spesa\\b|^(?:cosa|che cosa|che) (?:devo|dobbiamo|c e da) comprare\\b|^leggi(?:mi)? la lista$")) return Azione.ListaLeggi

        // ---- macchina, suoneria, foto
        if (c("^ho (?:parcheggiato|lasciato la macchina)\\b|^(?:ricorda|ricordati|segna|salva) (?:dove ho parcheggiato|il parcheggio)")) return Azione.Parcheggiato
        if (c("^dove ho (?:parcheggiato|lasciato la macchina|messo la macchina)|^dov e la (?:mia )?macchina|^(?:portami|guidami) alla (?:mia )?macchina|^trova la (?:mia )?macchina")) return Azione.DoveParcheggio
        if (c("\\b(?:togli|disattiva|leva) (?:il |la )?(?:silenzioso|vibrazione|modalita silenziosa)|\\b(?:riattiva|attiva|accendi) la suoneria\\b|\\bsuoneria normale\\b")) return Azione.Suoneria(2)
        if (c("^(?:(?:metti|attiva|imposta)(?: in| il| la)? )?(?:silenzioso|modalita silenziosa)$|^silenzia il telefono|^(?:metti il telefono in|togli la) (?:silenzioso|suoneria)")) return Azione.Suoneria(0)
        if (c("^(?:(?:metti|attiva|imposta)(?: in| la)? )?(?:solo )?vibrazione$")) return Azione.Suoneria(1)
        if (c("^(?:fai|scatta) una foto$|^fotografa$")) return Azione.Foto("")
        if (c("^(?:cosa vedi|guarda (?:questo|questa|qui)|(?:che )?cos e quest[oa]|cosa c e scritto qui|leggi (?:questo|questa|qui))\\b")) return Azione.Foto(testo.trim())

        // ---- sveglie e timer
        if (c("^(?:cancella|elimina|togli|disattiva|spegni|mostra|mostrami|fammi vedere|quali|che) .*\\bsvegli[ae]\\b")) return Azione.MostraSveglie
        if (c("^(?:$METTI .*\\btimer\\b|timer\\b|conto alla rovescia)"))
            return Tempo.durata(n)?.let { Azione.Timer(it.valore) } ?: Azione.Chiedi("Di quanto?", "timer di ")
        if (c("\\bsvegliami\\b|^$METTI (?:\\w+ ){0,2}sveglia\\b|^sveglia (?:alle|all|per|tra|fra|domani|a mezz)")) {
            if (c("\\b(?:tra|fra) ")) Tempo.durata(n)?.let { d ->
                val q = ora.plusSeconds(d.valore.toLong()).let { if (it.second > 0) it.plusMinutes(1) else it }.withSecond(0).withNano(0)
                return Azione.Sveglia(q)
            }
            val t = Tempo.ora(n) ?: return Azione.Chiedi("A che ora?", "$pulito alle ")
            val giorni = when {
                c("\\b(?:ogni giorno|tutti i giorni)\\b") -> (1..7).toList()
                c("\\b(?:giorni feriali|dal lunedi al venerdi|giorni lavorativi)\\b") -> (1..5).toList()
                else -> Regex("\\b(?:ogni|tutti i|tutte le) (${Tempo.GIORNI.joinToString("|")}|domeniche|sabati)").find(n)?.let { g ->
                    listOf(when (g.groupValues[1]) { "domeniche" -> 7; "sabati" -> 6; else -> Tempo.GIORNI.indexOf(g.groupValues[1]) + 1 })
                } ?: emptyList()
            }
            val giorno = if (giorni.isEmpty()) Tempo.giorno(n, oggi)?.valore else null
            val quando = giorno?.atTime(t.valore)?.takeIf { it.isAfter(ora) }
                ?: oggi.atTime(t.valore).let { if (it.isAfter(ora)) it else it.plusDays(1) }
            return Azione.Sveglia(quando, giorni)
        }

        // ---- calendario
        m("^ricordami (?:di |che |del |della |dell |il |la )?")?.let {
            val g = Tempo.giorno(n, oggi); val t = Tempo.ora(n, pomeriggio = true); val fra = if (c("\\b(?:tra|fra) ")) Tempo.durata(n) else null
            val titolo = f.senza(it.range.first until it.range.last, g?.dove, t?.dove, fra?.dove)
            if (titolo.isEmpty()) return Azione.Chiedi("Cosa devo ricordarti?", "ricordami di ")
            if (fra != null) { val q = ora.plusSeconds(fra.valore.toLong()); return Azione.Evento(titolo.replaceFirstChar { x -> x.uppercase() }, q.toLocalDate(), q.toLocalTime().withSecond(0).withNano(0), true) }
            if (g == null && t == null) return Azione.Chiedi("Quando?", "$pulito ")
            return evento(titolo, g?.valore, t?.valore, ora, true)
        }
        val agenda = c("\\b(?:calendario|agenda|impegn[oi]|appuntament[oi]|event[oi])\\b")
        if (c("^(?:cosa|che|quali|leggi|leggimi|dimmi|ho|quando|mostrami)\\b") && (agenda || c("^(?:cosa|che) (?:cosa )?(?:ho|devo fare|c e)\\b.*\\b(?:oggi|domani|dopodomani|stasera|settimana|${Tempo.GIORNI.joinToString("|")})\\b|\\bin programma\\b")))
            return if (c("\\bsettimana\\b")) Azione.LeggiAgenda(oggi, 7) else Azione.LeggiAgenda(Tempo.giorno(n, oggi)?.valore ?: oggi)
        m("^$SEGNA(?: (?:un|una|l|il|la|nuovo|nuova))*(?: (?:evento|appuntamento|impegno|promemoria))?(?: (?:in|nel|nell|sul) (?:calendario|agenda))?(?: (?:per|con scritto|chiamato|di))?\\b")?.let {
            val g = Tempo.giorno(n, oggi); val t = Tempo.ora(n, pomeriggio = true)
            if (agenda || g != null || t != null) {
                val nel = m("\\b(?:in|nel|nell|sul|al|all) (?:calendario|agenda)\\b")
                // "appuntamento dal dentista": la parola serve al titolo; "evento cena": no
                val fine = Regex("\\bappuntamento\\b").find(it.value)?.let { a -> it.range.first + a.range.first - 1 } ?: it.range.last
                val titolo = f.senza(it.range.first..fine, nel?.range, g?.dove, t?.dove).replaceFirstChar { x -> x.uppercase() }
                if (titolo.isEmpty() || normale(titolo) == "appuntamento") return Azione.Chiedi("Cosa devo segnare?", "$pulito ")
                if (g == null && t == null) return Azione.Chiedi("Per quando?", "$pulito ")
                return evento(titolo, g?.valore, t?.valore, ora, false)
            }
        }

        m("^aggiungi (.+)$")?.let { return Azione.ListaAggiungi(cose(gruppo(f, it, 1)!!)) }       // senza giorno né ora: è la spesa

        // ---- telefono
        if (c("\\b(?:torcia|flash)\\b") && c("\\b(?:accendi|attiva|spegni|disattiva)\\b")) return Azione.Torcia(!c("\\b(?:spegni|disattiva)\\b"))
        m("^(?:scrivi|manda|invia|mandami)(?: un)?(?: messaggio| whatsapp)?(?: (?:su|con|di) whatsapp)? (?:a|ad|al|alla) (.+?)(?: su whatsapp)?(?: (?:che|dicendo(?:gli|le)?(?: che)?|con scritto|scrivendo)\\b|$)")?.let {
            val nome = f.senza(0 until it.groups[1]!!.range.first, it.groups[1]!!.range.last + 1..n.length)
            val msg = f.da(it.range.last + 2)
            return if (msg.isEmpty()) Azione.Chiedi("Cosa scrivo a $nome?", "scrivi a $nome che ") else Azione.Messaggio(nome, msg)
        }
        m("^(?:chiama|chiamami|telefona|fai una (?:chiamata|telefonata))(?: a| ad| al| alla)?\\b")?.let {
            val chi = f.da(it.range.last + 2)
            return if (chi.isEmpty()) Azione.Chiedi("Chi chiamo?", "chiama ") else Azione.Chiama(chi)
        }
        m("^(?:portami|guidami|naviga|navigami|indicazioni|dammi indicazioni|dammi le indicazioni)(?: (?:stradali|verso|fino|per andare|per|a|ad|al|alla|all|allo|in|da|dal))*\\b")?.let {
            val dove = f.da(it.range.last + 2)
            return if (dove.isEmpty()) Azione.Chiedi("Dove?", "portami a ") else Azione.Naviga(dove)
        }
        if (c("\\bvolume\\b") || c("^(?:alza|abbassa)$")) {
            Regex("\\b(?:al|a|di) (\\d{1,3})\\b").find(n)?.let { return Azione.Volume(it.groupValues[1].toInt().coerceIn(0, 100)) }
            if (c("\\bmassimo\\b")) return Azione.Volume(100)
            if (c("\\b(?:togli|azzera|muto)\\b")) return Azione.Volume(0)
            return Azione.Volume(null, if (c("\\b(?:abbassa|diminuisci|riduci)\\b")) -1 else 1)
        }
        if (c("^(?:metti in )?pausa\\b|^(?:ferma|stoppa|metti in pausa) (?:la )?(?:musica|canzone|riproduzione|podcast)")) return Azione.Musica(PAUSA)
        if (c("^(?:riprendi|fai ripartire|metti|avvia|fai partire)(?: la| un po di)? (?:musica|canzone|riproduzione)$")) return Azione.Musica(PLAY)
        if (c("\\b(?:prossima|successiva)\\b.*|^(?:salta|cambia) (?:la )?canzone") && c("\\b(?:canzone|brano|traccia|prossima|successiva)\\b") && n.split(" ").size <= 5) return Azione.Musica(SUCCESSIVA)
        if (c("\\bprecedente\\b") && n.split(" ").size <= 5) return Azione.Musica(PRECEDENTE)
        m("^(?:apri|aprimi|avvia|lancia)(?: (?:l |la |un )?(?:app|applicazione))?(?: (?:di|il|la|lo|l|le|i|gli))?\\b")?.let {
            val app = f.da(it.range.last + 2)
            return if (app.isEmpty()) Azione.Chiedi("Quale app?", "apri ") else Azione.Apri(app)
        }

        // ---- musica senza dire l'app
        m("^$suona ((?:(?:la|una|delle|un|il|qualche|della|un po di) )?(?:canzon[ei]|brano|musica)\\b.*|qualcosa (?:di|dei|degli|delle|della|del)\\b.*)$")?.let {
            return canzone(gruppo(f, it, 1)).let { x -> if (x.isEmpty()) Azione.Chiedi("Cosa metto?", "metti la canzone ") else Azione.Suona(x, null) } }
        m("^(?:metti|mettimi|riproduci|suona|fammi (?:sentire|ascoltare)) (?!(?:in|a|al|alla|via|su|giu|da|che|ordine|fine|me|te)\\b)(.+)$")?.let {
            if (!c("\\b(?:wi ?fi|wifi|bluetooth|luc[ei]|telefono|modalita|schermo|luminosita|aereo|dati|sveglia|timer|promemoria|allarme|suoneria|campanello|messagg[io]o?|vocal[ei]|not[ae]|foto)\\b"))
                return Azione.Suona(canzone(gruppo(f, it, 1)).ifEmpty { return Azione.Chiedi("Cosa metto?", "metti la canzone ") }, null) }

        // ---- informazioni
        if (c("\\bche or[ae] (?:e|sono)\\b|^(?:dimmi )?l ora$")) return Azione.CheOra
        if (c("\\bche giorno (?:e|siamo)\\b|\\bquanti ne abbiamo\\b|\\bche data\\b")) return Azione.CheGiorno
        if (c("\\bbatteria\\b") && c("\\b(?:quanta|quanto|livello|percentuale|stato|carica|come)\\b")) return Azione.Batteria
        if (c("\\b(?:che tempo|previsioni|meteo|piove|piovera|temperatura|quanti gradi)\\b")) {
            val luogo = Regex("\\b(?:a|ad|in) (?!casa\\b|giornata\\b)([a-z][a-z ]*?)(?= (?:oggi|domani|adesso|ora|stasera)\\b|$)").find(n)?.groups?.get(1)
            return Azione.Meteo(luogo?.let { f.senza(0 until it.range.first, it.range.last + 1..n.length) }, c("\\bdomani\\b"))
        }
        return Azione.Domanda(testo.trim())
    }

    /** "7,50 €" -> "7 euro e 50", "1.200 euro" -> "1200 euro": normale() scambierebbe 7.50 per un'ora. */
    private fun euro(t: String): String {
        if (!Regex("(?i)€|euro").containsMatchIn(t)) return t
        return t.replace(Regex("€\\s*(\\d[\\d.,]*)"), "$1 euro").replace("€", " euro").replace(Regex("(\\d)\\.(\\d{3})(?=\\D)"), "$1$2")
            .replace(Regex("(?i)(\\d+)[.,](\\d{1,2})\\s*euro")) { "${it.groupValues[1]} euro e ${it.groupValues[2].padEnd(2, '0')}" }
    }

    private fun gruppo(f: Frase, m: MatchResult, i: Int): String? =
        m.groups[i]?.range?.let { f.senza(0 until it.first, it.last + 1..f.n.length) }?.ifEmpty { null }

    /** "una canzone di Vasco" -> "Vasco"; "una canzone" -> "" */
    private fun canzone(t: String?): String { val f = Frase(t.orEmpty())
        val via = Regex("^(?:(?:la|una|delle|un|il|qualche|della|un po di) )?(?:canzon[ei]|brano|musica|video|qualcosa)(?: (?:che si chiama|intitolat[ao]|di|dei|degli|delle|della|del))?(?: |$)").find(f.n)
        return if (via == null) f.da(0) else f.da(via.range.last + 1) }

    private val ARTICOLI = Regex("^(?i)(?:(?:il|lo|la|i|gli|le|un|uno|una|del|dello|della|dei|degli|delle|anche|poi)\\s+|(?:l|un|dell)['’]\\s*)")
    private fun cose(t: String) = t.split(Regex("\\s*,\\s*(?:e\\s+)?|\\s+(?:e|ed)\\s+")).map { it.trim().replace(ARTICOLI, "").replace(ARTICOLI, "").trim('.', '!', '?', ' ') }.filter { it.isNotEmpty() }

    private fun evento(titolo: String, g: LocalDate?, t: LocalTime?, ora: LocalDateTime, promemoria: Boolean): Azione {
        val giorno = g ?: ora.toLocalDate().let { if (t != null && !it.atTime(t).isAfter(ora)) it.plusDays(1) else it }
        return Azione.Evento(titolo.replaceFirstChar { it.uppercase() }, giorno, t, promemoria)
    }
}

/** Le routine scritte dall'utente nelle impostazioni: "vado a dormire = silenzioso; volume a zero; metti la sveglia". */
object Routine {
    fun leggi(testo: String): Map<String, List<String>> = testo.lines().filter { '=' in it && !it.trimStart().startsWith("#") }.mapNotNull { r ->
        val (nome, passi) = r.split("=", limit = 2)
        val p = passi.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (normale(nome).isEmpty() || p.isEmpty()) null else normale(nome) to p
    }.toMap()

    fun cerca(tutte: Map<String, List<String>>, detto: String) = tutte[normale(detto)]
}
