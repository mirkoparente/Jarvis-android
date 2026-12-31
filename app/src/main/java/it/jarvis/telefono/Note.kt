package it.jarvis.telefono

import android.os.Environment
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Le note: un file di testo in Documenti/Jarvis, una riga per nota. Restano anche se l'app viene tolta. */
object Note {
    private val cartella get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Jarvis")
    private val quando = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    class Nota(val data: String, val testo: String)

    /** Reinstallando l'app Android non fa più riaprire i file vecchi: in quel caso ne comincia un altro accanto. */
    internal fun file(nome: String = "Note", tipo: String = "md"): File {
        cartella.mkdirs()
        for (i in 1..50) { val f = File(cartella, if (i == 1) "$nome.$tipo" else "$nome $i.$tipo"); if (!f.exists() || f.canWrite()) return f }
        throw IOException("cartella delle note non scrivibile")
    }

    fun aggiungi(testo: String) = file().appendText("- ${LocalDateTime.now().format(quando)} ${testo.replace('\n', ' ')}\n")

    fun tutte(): List<Nota> = file().takeIf { it.exists() }?.readLines().orEmpty().mapNotNull { r ->
        Regex("^- (\\d\\d/\\d\\d/\\d{4}) \\d\\d:\\d\\d (.+)$").find(r)?.let { Nota(it.groupValues[1], it.groupValues[2]) }
    }

    fun oggi() = LocalDateTime.now().format(quando).take(10).let { g -> tutte().filter { it.data == g } }

    fun cerca(cosa: String): List<Nota> = chiavi(cosa).let { k -> if (k.isEmpty()) emptyList() else tutte().filter { contiene(it.testo, k) } }

    /** Scrive prima accanto e poi scambia: se si spegne a metà il file vecchio resta intero. */
    internal fun riscrivi(f: File, righe: List<String>) {
        val nuovo = File(f.path + ".tmp"); nuovo.writeText(righe.joinToString("") { "$it\n" })
        if (!nuovo.renameTo(f)) { nuovo.delete(); throw IOException("file non riscritto") }
    }

    internal fun contiene(testo: String, chiavi: List<String>) = normale(testo).let { t -> chiavi.all { it in t } }
    internal fun chiavi(cosa: String): List<String> {
        val vuote = setOf("sulla", "sullo", "sulle", "sugli", "della", "dello", "delle", "degli", "con", "per", "che", "sul", "sui", "del", "dei", "una")
        return normale(cosa).split(" ").filter { it.length > 2 && it !in vuote }.map { if (it.length > 4) it.dropLast(1) else it }
    }

    fun togliUltima(): String? {
        val f = file(); val ultima = tutte().lastOrNull() ?: return null
        val righe = f.readLines(); val i = righe.indexOfLast { it.startsWith("- ") && it.endsWith(ultima.testo) }
        riscrivi(f, righe.filterIndexed { k, _ -> k != i })
        return ultima.testo
    }
}

/** La lista della spesa: Documenti/Jarvis/Lista della spesa.md, una riga per cosa. */
object Lista {
    private fun file() = Note.file("Lista della spesa")
    fun tutte() = file().takeIf { it.exists() }?.readLines().orEmpty().filter { it.startsWith("- ") }.map { it.drop(2) }
    private fun salva(l: List<String>) = Note.riscrivi(file(), l.map { "- $it" })
    /** Quelle davvero aggiunte: le altre c'erano già. */
    fun aggiungi(cose: List<String>): List<String> { val ora = tutte(); val nuove = cose.filter { n -> ora.none { normale(it) == normale(n) } }.distinct()
        if (nuove.isNotEmpty()) salva(ora + nuove); return nuove }
    fun togli(cose: List<String>): List<String> { val ora = tutte()
        val via = cose.mapNotNull { x -> ora.map { it to somiglianza(normale(it), normale(x)) }.maxByOrNull { it.second }?.takeIf { it.second >= .75 || Note.contiene(it.first, listOf(normale(x))) }?.first }.distinct()
        if (via.isNotEmpty()) salva(ora - via.toSet()); return via }
    fun svuota() = salva(emptyList())
}

/** Le spese: Documenti/Jarvis/Spese.csv (data;euro;per cosa), si apre anche con Excel. */
object Spese {
    class Spesa(val giorno: LocalDate, val centesimi: Int, val per: String)
    private fun file() = Note.file("Spese", "csv")
    fun euro(c: Int) = if (c % 100 == 0) "${c / 100} euro" else "${c / 100} euro e ${c % 100}"
    @Synchronized fun aggiungi(c: Int, per: String, giorno: LocalDate = LocalDate.now()) = file().appendText("$giorno;${c / 100},${"%02d".format(c % 100)};${per.replace(Regex("[;\n]"), " ")}\n")
    fun leggi(righe: List<String>) = righe.mapNotNull { r -> try { val (g, e, p) = r.split(";", limit = 3); val (i, d) = e.split(",")
        Spesa(LocalDate.parse(g), i.toInt() * 100 + d.toInt(), p) } catch (_: Exception) { null } }
    fun tutte() = leggi(file().takeIf { it.exists() }?.readLines().orEmpty())
    fun nel(tutte: List<Spesa>, periodo: String, per: String?, oggi: LocalDate): List<Spesa> {
        val da = when (periodo) { "oggi" -> oggi; "settimana" -> oggi.minusDays(oggi.dayOfWeek.value - 1L); "anno" -> oggi.withDayOfYear(1); else -> oggi.withDayOfMonth(1) }
        val k = per?.let { Note.chiavi(it) }.orEmpty()
        return tutte.filter { it.giorno in da..oggi && Note.contiene(it.per, k) }
    }
    @Synchronized fun togliUltima() { val f = file(); Note.riscrivi(f, f.readLines().dropLastWhile { it.isBlank() }.dropLast(1)) }
}
