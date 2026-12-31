package it.jarvis.telefono

import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min

/** Minuscole, senza accenti né punteggiatura; "7.30" e "7:30" diventano "7:30"; i numeri a parole diventano cifre. */
fun normale(testo: String): String {
    var t = Normalizer.normalize(testo.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    t = t.replace(Regex("\\b(\\d{1,2})[.:](\\d{2})\\b"), "$1:$2").replace(Regex("[^a-z0-9:/]+"), " ")
    t = t.replace(Regex("(?<!\\d):|:(?!\\d)|(?<!\\d)/|/(?!\\d)"), " ")
    return t.trim().split(Regex("\\s+")).joinToString(" ") { NUMERI[it]?.toString() ?: it }
}

private val NUMERI: Map<String, Int> = buildMap {
    val unita = listOf("", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove")
    listOf("zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove", "dieci", "undici", "dodici", "tredici",
        "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove").forEachIndexed { i, p -> put(p, i) }
    listOf("venti", "trenta", "quaranta", "cinquanta", "sessanta", "settanta", "ottanta", "novanta").forEachIndexed { i, d ->
        put(d, (i + 2) * 10)
        for (u in 1..9) put((if (u == 1 || u == 8) d.dropLast(1) else d) + unita[u], (i + 2) * 10 + u)
    }
    val finoA99 = filterValues { it in 1..99 }.toList()
    for (c in 1..9) { val p = (if (c == 1) "" else unita[c]) + "cento"; put(p, c * 100); for ((x, v) in finoA99) put(p + x, c * 100 + v) }
    put("mille", 1000)
}

/** Una frase che ricorda da quale parola originale viene ogni pezzo: serve a tenere accenti e maiuscole nei titoli. */
class Frase(originale: String) {
    private val parole = originale.trim().split(Regex("\\s+")).filter { normale(it).isNotEmpty() }
    private val inizi = ArrayList<Int>()
    val n: String

    init {
        val b = StringBuilder()
        for (p in parole) { if (b.isNotEmpty()) b.append(' '); inizi += b.length; b.append(normale(p)) }
        n = b.toString()
    }

    /** Le parole originali non toccate dagli intervalli (di n) dati. */
    fun senza(vararg via: IntRange?): String = parole.filterIndexed { i, p ->
        val fine = inizi[i] + normale(p).length - 1
        via.none { it != null && it.first <= fine && it.last >= inizi[i] }
    }.joinToString(" ").trim(' ', ',', '.', ':', ';', '!', '?')

    fun da(posizione: Int): String = if (posizione >= n.length) "" else senza(0 until max(0, posizione))
}

// ------------------------------------------------------------------ la frase è per Jarvis? ---
/** Le domande su cui Gemma deve ragionare prima di rispondere: calcoli, problemi, o quando glielo si chiede. Ci mette circa 16 secondi. */
object Ragiona {
    private val CHIESTO = Regex("\\b(pensaci|ragiona|ragionaci|riflettici|pensa bene|rifletti)\\b")
    private val CONTO = Regex("\\d+ (per|piu|meno|diviso|x) \\d+|\\d+ per cento|\\bsconto\\b.*\\d|\\d.*\\bsconto\\b")
    private val QUANTO = Regex("\\b(quant[oaie]|che giorno|che ora|a che ora)\\b")
    private val NUMERO = Regex("\\b(\\d+|\\d+:\\d+|un|una|doppio|triplo|mezzo|mezza|meta|terzo|lunedi|martedi|mercoledi|giovedi|venerdi|sabato|domenica)\\b")
    private val PIU = Regex("\\b(piu|meno) \\w+ (di|del|della)\\b")
    fun serve(testo: String): Boolean { val n = normale(testo)
        return CHIESTO.containsMatchIn(n) || CONTO.containsMatchIn(n) || QUANTO.containsMatchIn(n) && NUMERO.findAll(n).count() >= 2 || PIU.findAll(n).count() >= 2 }
}

object Nome {
    /** I nomi che si possono scegliere: provati uno per uno. Accanto, come li scrive a volte la trascrizione. */
    val SCELTE = linkedMapOf("Jarvis" to emptySet<String>(), "Friday" to setOf("fraidei", "fridei", "frajdej", "fraidi", "fraidai"), "Aurora" to emptySet(),
        "Ultron" to setOf("oltron", "outron", "utrons", "ultrons"), "Merlino" to emptySet(), "Optimus" to setOf("optimum", "ottimus"))
    @Volatile var scelto = "Jarvis"; private set
    fun usa(nome: String) { scelto = if (nome in SCELTE) nome else "Jarvis" }
    /** Le parole che lo svegliano: il nome scelto e, sempre, «Jarvis». */
    fun sveglie() = listOf(scelto.lowercase(), "jarvis").distinct()
    /** Come si presenta: Optimus lo fa a ogni domanda. */
    fun presentazione(titolo: String) = if (scelto == "Optimus") "${titolo.replaceFirstChar { it.uppercase() }}, sono Optimus Prime." else null
    /** «Optimus Prime» vale come «Optimus». */
    fun senzaPrime(t: String) = if (scelto == "Optimus") t.replace(Regex("(?i)(^|\\bopt?imus)[,.]?\\s*\\b(?:prime|praim|praime|prim)\\b"), "$1") else t
    val sigla get() = scelto.uppercase().toList()

    private val NOMI = setOf("jarvis", "giarvis", "jervis", "gervis", "garvis", "jarvi", "giarvi", "yarvis", "charvis", "iarvis")
    private val PRIMA = setOf("ehi", "hei", "hey", "okay", "ciao", "sveglia", "svegliati", "ascolta", "ascoltami", "senti", "allora")
    private val SOLO = Regex("((?:sei|6) sveglio|svegliati|sveglia|ci sei|mi senti|ascolta|ascoltami)?")
    private val CONGEDO = Regex("(ok |va bene )?(basta( cosi)?|grazie( mille)?|a dopo|puoi andare|niente|((torna|vai|mettiti) )?in (standby|attesa))( grazie)?")

    fun eIlNome(parola: String): Boolean = normale(parola).let { it in NOMI || somiglianza(it, "jarvis") >= 0.8 ||
        scelto != "Jarvis" && (it in SCELTE.getValue(scelto) || somiglianza(it, scelto.lowercase()) >= 0.87) }      // più stretto: «Berlino» non è «Merlino»

    /** La domanda senza il nome, "" se è solo la sveglia, null se la frase non è per lui (il nome vale all'inizio o alla fine). */
    fun richiamo(testo: String): String? {
        val parole = senzaPrime(testo).trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for ((i, p) in parole.take(3).withIndex()) {
            if (eIlNome(p)) return pulita(parole.drop(i + 1))
            if (normale(p) !in PRIMA && normale(p).length > 2) break
        }
        return if (parole.size > 1 && eIlNome(parole.last())) pulita(parole.dropLast(1)) else null
    }

    /** Con eco o rumore la trascrizione storpia il nome («Giarris», «Ya vis», «It's very jar is»). Qui si decide se era lui lo stesso.
     *  severo: le parole sentite da Vosk con le PAROLE comuni come alternativa. Rende la domanda, "" se è solo il nome e
     *  DOPO se la domanda va ritrascritta da dopo il nome; null se non era per lui. */
    fun storpiato(testo: String, severo: List<String>): String? {
        val parole = testo.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }; val nomi = sveglie()
        val (quanto, n) = (1..min(2, parole.size)).map { n -> somigliaAlNome(parole.take(n).joinToString(" "), nomi) to n }.maxByOrNull { it.first } ?: (0.0 to 0)
        if (quanto > .82) return pulita(parole.drop(n))
        if (severo.zipWithNext().any { (a, b) -> a in CHIAMATE && b in nomi }) return DOPO
        if (severo.firstOrNull() !in nomi || QUASI[scelto]?.containsMatchIn(normale(testo)) == true) return null
        if (quanto >= .6) return pulita(parole.drop(n))
        if (testo.any { it in '\u0400'..'\u04FF' }) return DOPO                          // «Ультран»: a volte Parakeet scrive il nome in cirillico
        return if (parole.isNotEmpty() && somigliaAlNome(normale(parole[0]).take(7), nomi) >= .6) DOPO else null            // attaccato alla parola dopo: «Giambiskelore sono»
    }
    /** Parole vere che per Vosk sono il nome: «Ultimo giorno», «Un tronco»; «Ottimista», «Autobus». */
    private val QUASI = mapOf("Ultron" to Regex("^(1|un|una|il|ultim\\w*|ultra\\w*|oltre\\w*)\\b"), "Optimus" to Regex("^(ottim[oaie]\\w*|otten\\w*|8|ho|autobus)\\b"))
    const val DOPO = "\u0000"
    private val CHIAMATE = setOf("sveglia", "svegliati", "ehi")
    private fun somigliaAlNome(t: String, nomi: List<String>): Double {
        val unito = normale(t).replace(" ", ""); val suono = unito.replace(Regex("^(?:gi|y|dj|z|i(?=a))"), "j")
        return nomi.maxOf { if (it == "jarvis") (if (suono.startsWith("j")) somiglianza(suono, it) else 0.0) else if (unito.take(1) == it.take(1)) somiglianza(unito, it) - .05 else 0.0 }
    }
    /** Parole comuni: danno a Vosk qualcosa di meglio da scegliere, così «partita» non diventa «Jarvis». */
    val PAROLE = (
        "il lo la i gli le un uno una di a da in con su per tra fra e o ma se che non si ci " +
        "ne mi ti vi lui lei noi voi loro io tu questo questa quello quella cosa come quando dove chi quanto meno molto poco tutto tutti " +
        "niente anche ancora poi ora adesso oggi domani ieri sempre mai bene male no sono sei siamo ho hai ha abbiamo hanno era fa fare faccio " +
        "fatto va vado vai andare viene vieni detto dire dico dice sai so sapere posso puoi devo devi deve voglio vuoi vuole casa macchina lavoro tempo " +
        "giorno sera mattina notte ore anno mese settimana volta parte mano occhi acqua pane latte vino pizza pasta mare sole amici amico mamma figlio figlia fratello " +
        "sorella signora signore grazie prego ciao allora ecco senti guarda aspetta dai certo forse magari proprio bello bella buono buona grande piccolo nuovo nuova primo prima " +
        "dopo dentro fuori sopra sotto qui qua due tre quattro cinque dieci cento euro telefono computer scuola strada piazza stazione treno film musica canzone partita sale " +
        "letto gatto cane libro porta luce cucina").split(" ")

    /** Con la musica accesa: quello che segue il nome, ovunque sia. Prima ci possono essere parole della canzone. */
    fun inMezzo(testo: String): String? { val p = testo.trim().split(Regex("\\s+")); val i = p.indexOfFirst { eIlNome(it) }; return if (i < 0) null else pulita(p.drop(i + 1)) }

    private fun pulita(parole: List<String>) =
        parole.joinToString(" ").trim(' ', ',', '.', ':', ';', '!', '?', '-').let { if (SOLO.matches(normale(it))) "" else it }

    fun congedo(testo: String) = CONGEDO.matches(normale(testo))
}

/** Come difflib.ratio() di Python: 1 = uguali. */
fun somiglianza(a: String, b: String): Double {
    if (a.isEmpty() || b.isEmpty()) return 0.0
    fun comuni(a: String, b: String): Int {
        var migliore = 0; var fa = 0; var fb = 0
        for (i in a.indices) for (j in b.indices) {
            var k = 0
            while (i + k < a.length && j + k < b.length && a[i + k] == b[j + k]) k++
            if (k > migliore) { migliore = k; fa = i; fb = j }
        }
        return if (migliore == 0) 0 else migliore + comuni(a.substring(0, fa), b.substring(0, fb)) +
            comuni(a.substring(fa + migliore), b.substring(fb + migliore))
    }
    return 2.0 * comuni(a, b) / (a.length + b.length)
}

// ------------------------------------------------------------------------- date, ore, durate ---
class Trovato<T>(val valore: T, val dove: IntRange)

object Tempo {
    val GIORNI = listOf("lunedi", "martedi", "mercoledi", "giovedi", "venerdi", "sabato", "domenica")
    val MESI = listOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre",
        "novembre", "dicembre")
    private const val PRE = "(?:per |entro )?"
    private const val PARTE = "(?: (?:di|del|della|in) (mattina|mattino|pomeriggio|sera|notte))?"
    private val ORA = Regex("\\b$PRE(?:alle ore|alle|all|alla|dalle|ore|le) (\\d{1,2}|una)(?::(\\d{2})| (?:e )?(mezza|mezzo|un quarto|\\d{1,2})(?! (?:gennaio|febbraio|marzo|minut|or[ae]\\b))| meno (un quarto|\\d{1,2}))?(?: in punto)?$PARTE\\b")
    private val FISSE = Regex("\\b$PRE(?:a |alla )?(mezzogiorno|mezzanotte)(?: e (mezza|mezzo|un quarto|\\d{1,2}))?\\b")

    private fun minuti(s: String) = when (s) { "" -> 0; "mezza", "mezzo" -> 30; "un quarto" -> 15; else -> s.toInt() }

    fun ora(n: String, pomeriggio: Boolean = false): Trovato<LocalTime>? {
        FISSE.find(n)?.let { m ->
            val min = minuti(m.groupValues[2])
            return if (min > 59) null else Trovato(LocalTime.of(if (m.groupValues[1] == "mezzogiorno") 12 else 0, min), m.range)
        }
        val m = ORA.find(n) ?: return null
        val (h, due, e, meno, parte) = m.destructured
        var ore = if (h == "una") 1 else h.toInt()
        var min = if (due.isNotEmpty()) due.toInt() else minuti(e)
        if (ore > 24 || min > 59) return null
        val giorno = Regex("\\b(stasera|stanotte|questa sera|questo pomeriggio)\\b").containsMatchIn(n)
        if (ore in 1..11 && (parte == "pomeriggio" || parte == "sera" || (giorno && ore >= 5))) ore += 12
        else if (ore in 1..6 && pomeriggio && parte.isEmpty()) ore += 12            // "riunione alle 3" è di pomeriggio
        if (ore == 12 && parte == "notte") ore = 0
        if (meno.isNotEmpty()) { val tot = (ore * 60 - minuti(meno) + 1440) % 1440; ore = tot / 60; min = tot % 60 }
        return Trovato(LocalTime.of(ore % 24, min), m.range)
    }

    fun giorno(n: String, oggi: LocalDate): Trovato<LocalDate>? {
        Regex("\\bdopo ?domani\\b").find(n)?.let { return Trovato(oggi.plusDays(2), it.range) }
        Regex("\\bdomani(?: (?:mattina|pomeriggio|sera))?\\b").find(n)?.let { return Trovato(oggi.plusDays(1), it.range) }
        Regex("\\b(?:oggi|stasera|stamattina|stanotte|questa sera|questo pomeriggio)\\b").find(n)?.let { return Trovato(oggi, it.range) }
        Regex("\\b(?:(?:il|l|per il|del|dell) )?(?:(?:${GIORNI.joinToString("|")}) )?(\\d{1,2}|primo) (${MESI.joinToString("|")})(?: (\\d{4}))?\\b").find(n)?.let { m ->
            val g = if (m.groupValues[1] == "primo") 1 else m.groupValues[1].toInt()
            return data(oggi, g, MESI.indexOf(m.groupValues[2]) + 1, m.groupValues[3].toIntOrNull())?.let { Trovato(it, m.range) }
        }
        Regex("\\b(?:il )?(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?\\b").find(n)?.let { m ->
            return data(oggi, m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull())?.let { Trovato(it, m.range) }
        }
        Regex("\\b(?:(?:di|per|il|la) )?(?:(?:prossimo|prossima) )?(${GIORNI.joinToString("|")})(?: (?:prossimo|prossima|mattina|pomeriggio|sera))?\\b").find(n)?.let { m ->
            val diff = (GIORNI.indexOf(m.groupValues[1]) + 1 - oggi.dayOfWeek.value + 7) % 7
            return Trovato(oggi.plusDays(if (diff == 0) 7L else diff.toLong()), m.range)
        }
        Regex("\\bil (?:giorno )?(\\d{1,2})\\b(?! (?:minuti|ore|euro|per cento))").find(n)?.let { m ->
            val g = m.groupValues[1].toInt()
            for (k in 0L..12L) {
                val mese = oggi.withDayOfMonth(1).plusMonths(k)
                if (g in 1..mese.lengthOfMonth()) { val d = mese.withDayOfMonth(g); if (!d.isBefore(oggi)) return Trovato(d, m.range) }
            }
        }
        return null
    }

    private fun data(oggi: LocalDate, g: Int, m: Int, anno: Int?): LocalDate? = try {
        LocalDate.of(anno ?: oggi.year, m, g).let { if (anno == null && it.isBefore(oggi)) it.plusYears(1) else it }
    } catch (_: Exception) { null }

    /** Secondi: "10 minuti", "1 ora e 30 minuti", "mezz'ora", "un minuto e mezzo", "un quarto d'ora", "tre quarti d'ora". */
    fun durata(n: String): Trovato<Int>? {
        Regex("\\b(?:tra |fra |di |da )?(mezz ora|mezza ora|un quarto d ora|(\\d) quarti d ora)\\b").find(n)?.let { m ->
            val s = when { m.groupValues[2].isNotEmpty() -> m.groupValues[2].toInt() * 900; m.groupValues[1].startsWith("mezz") -> 1800; else -> 900 }
            if (!Regex("\\bor[ae] e $").containsMatchIn(n.substring(0, m.range.first + 1))) return Trovato(s, m.range)
        }
        val pezzo = "(\\d{1,3}|un|una) (or[ae]|minut[oi]|second[oi])"
        val m = Regex("\\b(?:tra |fra |di |da )?$pezzo(?:(?: e|,)? (?:$pezzo|(mezzo|mezza|un quarto|\\d{1,2})(?!\\d)))?(?:(?: e)? $pezzo)?\\b").find(n) ?: return null
        val v = m.groupValues
        fun q(s: String) = if (s == "un" || s == "una") 1 else s.toInt()
        fun u(s: String) = when { s.startsWith("or") -> 3600; s.startsWith("min") -> 60; else -> 1 }
        var tot = q(v[1]) * u(v[2])
        if (v[3].isNotEmpty()) tot += q(v[3]) * u(v[4])
        if (v[5].isNotEmpty()) tot += when (v[5]) { "mezzo", "mezza" -> u(v[2]) / 2; "un quarto" -> u(v[2]) / 4; else -> v[5].toInt() * u(v[2]) / 60 }
        if (v[6].isNotEmpty()) tot += q(v[6]) * u(v[7])
        return if (tot > 0) Trovato(tot, m.range) else null
    }
}
