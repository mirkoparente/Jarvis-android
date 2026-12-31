package it.jarvis.telefono

import android.content.Context
import android.util.Log
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** I pagamenti col telefono: dalla notifica di Google Wallet ("Bar Roma" / "3,50 € con Visa ••1234") alle spese.
 *  Il formato non è documentato: se Google lo cambia si aggiusta qui. */
object Wallet {
    val APP = setOf("com.google.android.apps.walletnfcrel", "com.google.android.gms")
    private val SOLDI = Regex("(?:€|\\bEUR)\\s*(\\d[\\d.,]*)|(\\d[\\d.,]*)\\s*(?:€|EUR\\b|euro\\b)", RegexOption.IGNORE_CASE)
    private val CARTA = Regex("[•·∙●*.]{2,}\\s?\\d{4}|\\b(?:visa|mastercard|maestro|amex|american express|bancomat|postepay|carta)\\b", RegexOption.IGNORE_CASE)
    private val NO = Regex("\\b(?:rifiutat|negat|declined|non riuscit|non complet|non autorizz|annullat|storn|rimbors|refund|cashback|guadagn|offert|ricevi|premi|scont)", RegexOption.IGNORE_CASE)

    fun centesimi(s: String): Int? { val t = s.trimEnd('.', ','); val m = Regex("^(.*?)[.,](\\d{2})$").find(t)
        val interi = (m?.groupValues?.get(1) ?: t).filter { it.isDigit() }.toIntOrNull() ?: return null
        return if (interi > 100_000) null else interi * 100 + (m?.groupValues?.get(2)?.toInt() ?: 0) }

    /** Centesimi e negozio, o null se non è un pagamento andato a buon fine. */
    fun capisci(titolo: String, testo: String): Pair<Int, String>? {
        val tutto = "$titolo\n$testo"
        if (NO.containsMatchIn(tutto) || !CARTA.containsMatchIn(tutto)) return null
        val m = SOLDI.find(testo) ?: SOLDI.find(titolo) ?: return null
        val c = centesimi(m.groupValues[1].ifEmpty { m.groupValues[2] })?.takeIf { it > 0 } ?: return null
        val generico = SOLDI.containsMatchIn(titolo) || Regex("wallet|google pay|pagamento|acquisto|transazione|payment", RegexOption.IGNORE_CASE).containsMatchIn(titolo)
        val negozio = if (!generico && titolo.isNotBlank()) titolo else
            Regex("\\b(?:presso|da|at)\\s+(.+?)(?=\\s+(?:con|with|il|on)\\b|[\\n]|\\.\\s|\\.?$)", RegexOption.IGNORE_CASE).find(testo)?.groupValues?.get(1) ?: "pagamento con Wallet"
        return c to negozio.trim()
    }

    /** La stessa notifica può tornare più volte (aggiornata, o riletta al riavvio): si segna una volta sola. */
    @Synchronized fun segna(c: Context, chiave: String, titolo: String, testo: String, quando: Long) {
        val imp = Impostazioni(c); if (!imp.wallet) return
        val (cent, negozio) = capisci(titolo, testo) ?: return
        val cosa = "$chiave|$cent|$negozio".hashCode(); val visti = imp.pagati.lines().mapNotNull { r -> r.split(",").takeIf { it.size == 2 }?.let { it[0].toInt() to it[1].toLong() } }
        if (visti.any { it.first == cosa && abs(it.second - quando) < 120_000 }) return
        Spese.aggiungi(cent, negozio, Instant.ofEpochMilli(quando).atZone(ZoneId.systemDefault()).toLocalDate())
        imp.pagati = (visti + (cosa to quando)).takeLast(40).joinToString("\n") { "${it.first},${it.second}" }
        Log.i("Jarvis", "pagamento segnato")                                          // niente importi nei registri
    }
}
