package it.jarvis.telefono

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NuoviTest {
    private val ora = LocalDateTime.of(2026, 12, 23, 14, 30)
    private fun prova(vararg casi: Pair<String, Azione>) {
        val errori = casi.mapNotNull { (f, a) -> Comandi.capisci(f, ora).let { if (it == a) null else "«$f»\n   atteso $a\n   avuto  $it" } }
        assertTrue(errori.joinToString("\n", "\n"), errori.isEmpty())
    }

    @Test fun spesa() = prova(
        "Aggiungi il latte." to Azione.ListaAggiungi(listOf("latte")),
        "Aggiungi latte, uova e pane alla lista della spesa" to Azione.ListaAggiungi(listOf("latte", "uova", "pane")),
        "Metti l'olio nella lista" to Azione.ListaAggiungi(listOf("olio")),
        "Aggiungi alla spesa dei pomodori e la carta igienica" to Azione.ListaAggiungi(listOf("pomodori", "carta igienica")),
        "Cosa devo comprare?" to Azione.ListaLeggi, "Leggimi la lista della spesa" to Azione.ListaLeggi,
        "Ho preso il pane e le uova" to Azione.ListaTogli(listOf("pane", "uova")), "Togli il latte dalla lista" to Azione.ListaTogli(listOf("latte")),
        "Svuota la lista della spesa" to Azione.ListaSvuota)

    @Test fun spese() = prova(
        "Ho speso 12 euro di pranzo." to Azione.Speso(1200, "pranzo"), "Ho speso dodici euro e cinquanta per la benzina" to Azione.Speso(1250, "la benzina"),
        "Ho speso 7,50 € al bar" to Azione.Speso(750, "bar"), "Ho speso 1.200 euro per il divano" to Azione.Speso(120000, "il divano"),
        "Ho pagato la bolletta 80 euro" to Azione.Speso(8000, "la bolletta"), "Ho speso 5 euro" to Azione.Chiedi("Per cosa?", "Ho speso 5 euro per "),
        "Quanto ho speso questo mese?" to Azione.QuantoSpeso("mese", null), "Quanto ho speso oggi?" to Azione.QuantoSpeso("oggi", null),
        "Quanto ho speso di benzina questo mese?" to Azione.QuantoSpeso("mese", "benzina"),
        "Cancella l'ultima spesa" to Azione.CancellaUltimaSpesa)

    @Test fun messaggi() = prova(
        "Leggimi i messaggi" to Azione.LeggiMessaggi(null), "Ho messaggi?" to Azione.LeggiMessaggi(null), "Ci sono nuovi messaggi?" to Azione.LeggiMessaggi(null),
        "Cosa mi ha scritto Marco?" to Azione.LeggiMessaggi("Marco"), "Leggi i messaggi di Mamma" to Azione.LeggiMessaggi("Mamma"),
        "Rispondi che arrivo tra dieci minuti" to Azione.Rispondi(null, "arrivo tra dieci minuti"),
        "Rispondi a Marco che va bene" to Azione.Rispondi("Marco", "va bene"), "Rispondi ok perfetto" to Azione.Rispondi(null, "ok perfetto"),
        "Rispondi" to Azione.Chiedi("Cosa rispondo?", "rispondi "),
        "Manda un messaggio a Marco dicendo che arrivo" to Azione.Messaggio("Marco", "arrivo"))

    @Test fun musica() = prova(
        "Metti Albachiara di Vasco su Amazon Music." to Azione.Suona("Albachiara di Vasco", "amazon"), "Metti Albachiara su YouTube" to Azione.Suona("Albachiara", "youtube"),
        "Puoi mettere Domani su You Tube Music?" to Azione.Suona("Domani", "youtube music"), "Metti su Spotify i Coldplay" to Azione.Suona("i Coldplay", "spotify"),
        "Apri YouTube e metti Azzurro" to Azione.Suona("Azzurro", "youtube"), "Metti una canzone di Vasco Rossi su YouTube" to Azione.Suona("Vasco Rossi", "youtube"),
        "Metti una canzone su YouTube" to Azione.Chiedi("Cosa metto?", "metti su youtube "), "metti su youtube Albachiara" to Azione.Suona("Albachiara", "youtube"),
        "Metti una canzone" to Azione.Chiedi("Cosa metto?", "metti la canzone "), "metti la canzone Albachiara" to Azione.Suona("Albachiara", null),
        "Metti qualcosa di Vasco" to Azione.Suona("Vasco", null), "Metti Albachiara" to Azione.Suona("Albachiara", null), "Fammi sentire un po' di musica dei Queen" to Azione.Suona("Queen", null),
        // queste restano com'erano
        "Metti un po' di musica" to Azione.Musica(Comandi.PLAY), "Pausa" to Azione.Musica(Comandi.PAUSA), "Apri YouTube" to Azione.Apri("YouTube"),
        "Metti l'olio nella lista" to Azione.ListaAggiungi(listOf("olio")), "Metti il silenzioso" to Azione.Suoneria(0), "Metti il wifi" to Azione.Domanda("Metti il wifi"),
        "Metti in ordine queste parole" to Azione.Domanda("Metti in ordine queste parole"), "Metti un timer di 5 minuti" to Azione.Timer(300),
        "Cerca le scarpe su Amazon" to Azione.Domanda("Cerca le scarpe su Amazon"))

    @Test fun primoVideo() {
        assertEquals("rdorzAplV3M", Musica.primo("""x{"videoRenderer":{"videoId":"rdorzAplV3M","t":1}},{"videoRenderer":{"videoId":"xt-3gNs8rUo"""")); assertEquals(null, Musica.primo("<html>"))
    }

    @Test fun domandaSale() {
        // una voce finta che scende da 170 a 95 Hz: dopo deve finire più in alto di dove era
        val hz = 24000; var fase = 0.0
        val a = FloatArray(hz) { i -> fase += (170 - 75.0 * i / hz) / hz; (1..6).sumOf { k -> Math.sin(2 * Math.PI * k * fase) / k }.toFloat() * .2f }
        fun fine(x: FloatArray): Double { val da = x.size - 4000; return (hz / 400..hz / 70).maxBy { l -> (da until da + 2000).sumOf { (x[it] * x[it + l]).toDouble() } - l * .001 }.let { hz.toDouble() / it } }
        val r = Intonazione.domanda(a, hz)
        assertEquals(a.size, r.size); assertTrue("${fine(a)} -> ${fine(r)}", fine(r) > fine(a) * 1.4); assertTrue(r.all { it in -1f..1f })
        assertTrue(a.take(hz / 2) == r.take(hz / 2)); FloatArray(hz).let { assertTrue(it.contentEquals(Intonazione.domanda(it, hz))) }
    }

    @Test fun altro() = prova(
        "Buongiorno" to Azione.Buongiorno, "Buongiorno Jarvis" to Azione.Buongiorno, "Com'è la mia giornata?" to Azione.Buongiorno,
        "Ho parcheggiato qui" to Azione.Parcheggiato, "Dove ho parcheggiato?" to Azione.DoveParcheggio, "Portami alla macchina" to Azione.DoveParcheggio,
        "Metti il silenzioso" to Azione.Suoneria(0), "Metti la vibrazione" to Azione.Suoneria(1), "Togli il silenzioso" to Azione.Suoneria(2),
        "Cosa vedi?" to Azione.Foto("Cosa vedi?"), "Fai una foto" to Azione.Foto(""),
        "Chiedi al PC cosa ho scritto sul viaggio" to Azione.ChiediPc("cosa ho scritto sul viaggio"),
        "Cosa dice Obsidian sul progetto?" to Azione.ChiediPc("Cosa dice Obsidian sul progetto?"),
        // quelle di prima non devono cambiare
        "Aggiungi riunione domani alle 10" to Azione.Evento("Riunione", ora.toLocalDate().plusDays(1), java.time.LocalTime.of(10, 0)),
        "Portami a casa" to Azione.Naviga("casa"), "Quanto costa una casa?" to Azione.Domanda("Quanto costa una casa?"))

    @Test fun routine() {
        val r = Routine.leggi("vado a dormire = silenzioso; volume a zero; metti la sveglia\n# commento\nriga sbagliata\nesco = spegni la torcia")
        assertEquals(listOf("silenzioso", "volume a zero", "metti la sveglia"), Routine.cerca(r, "Vado a dormire."))
        assertEquals(null, Routine.cerca(r, "Vado a dormire tardi")); assertEquals(2, r.size)
    }

    @Test fun conti() {
        val s = Spese.leggi(listOf("2026-12-23;12,00;pranzo", "2026-12-21;7,50;benzina", "2026-12-20;1,05;bar", "2026-11-30;9,00;benzina", "rotta"))
        fun tot(p: String, per: String? = null) = Spese.nel(s, p, per, ora.toLocalDate()).sumOf { it.centesimi }
        assertEquals(listOf(1200, 1950, 2055, 2955, 750), listOf(tot("oggi"), tot("settimana"), tot("mese"), tot("anno"), tot("mese", "la benzina")))
        assertEquals("1 euro e 5", Spese.euro(105)); assertEquals("ho speso 250 euro", normale("Ho speso duecentocinquanta euro"))
    }

    @Test fun codici() {
        assertTrue(Messaggi.segreto("Il tuo codice è 123 456")); assertTrue(Messaggi.segreto("OTP: 88412"))
        assertTrue(!Messaggi.segreto("Ci vediamo alle 18:30")); assertTrue(!Messaggi.segreto("Il codice del cancello te lo dico dopo"))
    }

    @Test fun wallet() {
        fun w(t: String, x: String) = Wallet.capisci(t, x)
        assertEquals(350 to "Bar Roma", w("Bar Roma", "3,50 € con Visa ••1234")); assertEquals(350 to "Bar Roma", w("Bar Roma", "€3.50 with Mastercard •••• 1234"))
        assertEquals(123456 to "Mobili", w("Mobili", "€ 1.234,56 con carta •• 9876")); assertEquals(1200 to "CONAD", w("CONAD", "12 EUR con Mastercard ••1234"))
        assertEquals(1990 to "Decathlon", w("Pagamento effettuato", "Hai pagato 19,90 € presso Decathlon con Visa ••1234"))
        assertEquals(500 to "pagamento con Wallet", w("Google Wallet", "5,00 € Visa ••1234"))
        for ((t, x) in listOf("Bar Roma" to "Pagamento di 3,50 € rifiutato, Visa ••1234", "Rimborso da Zara" to "20,00 € su Visa ••1234", "Offerta" to "Ricevi 10 € con la tua carta",
            "Aggiungi una carta" to "Paga col telefono", "Aggiornamento" to "Scarica 5 € di giochi", "Shop" to "\$5.00 with Visa ••1234")) assertEquals(null, w(t, x))
    }

    @Test fun stato() = prova("Stato del telefono" to Azione.Diagnosi, "Fai una diagnostica" to Azione.Diagnosi, "Dimmi lo stato dei sistemi" to Azione.Diagnosi, "Quanta batteria ho?" to Azione.Batteria)

    @Test fun mail() = prova("Leggimi le mail" to Azione.LeggiMail(null), "Leggi la posta" to Azione.LeggiMail(null), "Leggimi l'ultima email" to Azione.LeggiMail(null), "Ho nuove e-mail?" to Azione.LeggiMail(null),
        "Leggi la mail di Marco" to Azione.LeggiMail("Marco"), "Cosa dice la mail?" to Azione.LeggiMail(null), "Portami alla posta" to Azione.Naviga("posta"), "Leggimi i messaggi" to Azione.LeggiMessaggi(null))

    @Test fun ricordi() {
        prova("Ricordati che sono allergico alle noci." to Azione.Ricorda("sono allergico alle noci"), "Ricorda che mia sorella è nata il 3 maggio" to Azione.Ricorda("mia sorella è nata il 3 maggio"),
            "Ricordati che devo comprare il pane" to Azione.Appunta("devo comprare il pane"), "Ricordati che domani viene l'idraulico" to Azione.Appunta("domani viene l'idraulico"),
            "Cosa sai di me?" to Azione.CosaSai, "Dimentica che sono allergico alle noci" to Azione.Dimentica("sono allergico alle noci"), "Dimentica tutto" to Azione.Dimentica(null),
            "Cambiamo argomento" to Azione.NuovoDiscorso, "Ricordami di chiamare Luca" to Azione.Chiedi("Quando?", "Ricordami di chiamare Luca "),
            "No, guarda meglio" to Azione.Domanda("No, guarda meglio"), "No, è un cane" to Azione.Domanda("No, è un cane"), "Ricorda dove ho parcheggiato" to Azione.Parcheggiato)
        val m = Memoria.aggiungi(Memoria.aggiungi("mia sorella si chiama Anna", "Sono allergico alle noci"), "sono allergico alle noci")
        assertEquals(2, Memoria.righe(m).size); assertEquals(listOf("sono allergico alle noci"), Memoria.trova(m, "l'allergia alle noci"))
        assertEquals("mia sorella si chiama Anna", Memoria.togli(m, Memoria.trova(m, "noci"))); assertTrue(Memoria.trova(m, "il gatto").isEmpty())
    }
}
