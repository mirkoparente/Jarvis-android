package it.jarvis.telefono

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ComandiTest {
    private val ora = LocalDateTime.of(2026, 12, 23, 14, 30)            // mercoledì
    private val oggi = ora.toLocalDate()
    private fun prova(vararg casi: Pair<String, Azione>) {
        val errori = casi.mapNotNull { (f, a) -> Comandi.capisci(f, ora).let { if (it == a) null else "«$f»\n   atteso $a\n   avuto  $it" } }
        assertTrue(errori.joinToString("\n", "\n"), errori.isEmpty())
    }
    private fun alle(g: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, g, h, m)

    @Test fun sveglie() = prova(
        "Metti la sveglia alle sette e mezza." to Azione.Sveglia(alle(24, 7, 30)),
        "Svegliami domani alle 6:45" to Azione.Sveglia(alle(24, 6, 45)),
        "Svegliami domani alle sei e quarantacinque." to Azione.Sveglia(alle(24, 6, 45)),
        "Svegliami alle sette trenta" to Azione.Sveglia(alle(24, 7, 30)),
        "Puoi mettere una sveglia per le 18?" to Azione.Sveglia(alle(23, 18)),
        "Imposta una sveglia alle otto meno un quarto" to Azione.Sveglia(alle(24, 7, 45)),
        "Svegliami tra venti minuti" to Azione.Sveglia(alle(23, 14, 50)),
        "Metti la sveglia alle 7 dal lunedì al venerdì" to Azione.Sveglia(alle(24, 7), listOf(1, 2, 3, 4, 5)),
        "Metti la sveglia" to Azione.Chiedi("A che ora?", "Metti la sveglia alle "),
        "Cancella la sveglia" to Azione.MostraSveglie)

    @Test fun timer() = prova(
        "Imposta un timer di dieci minuti." to Azione.Timer(600), "Timer di un'ora e mezza" to Azione.Timer(5400),
        "Metti un timer di mezz'ora" to Azione.Timer(1800), "Timer di un minuto e trenta secondi" to Azione.Timer(90),
        "Metti un timer di un'ora e 20 minuti" to Azione.Timer(4800), "Fai partire un timer" to Azione.Chiedi("Di quanto?", "timer di "),
        "Metti un timer" to Azione.Chiedi("Di quanto?", "timer di "))

    @Test fun calendario() = prova(
        "Cosa ho in calendario domani?" to Azione.LeggiAgenda(oggi.plusDays(1)), "Cosa ho domani?" to Azione.LeggiAgenda(oggi.plusDays(1)),
        "Che impegni ho questa settimana?" to Azione.LeggiAgenda(oggi, 7), "Leggimi l'agenda di venerdì" to Azione.LeggiAgenda(oggi.plusDays(2)),
        "Segna dentista martedì alle quindici." to Azione.Evento("Dentista", LocalDate.of(2026, 12, 29), LocalTime.of(15, 0)),
        "Aggiungi riunione con Paolo il tre gennaio alle nove e trenta." to Azione.Evento("Riunione con Paolo", LocalDate.of(2027, 1, 3), LocalTime.of(9, 30)),
        "Metti un appuntamento dal medico domani alle 4" to Azione.Evento("Appuntamento dal medico", oggi.plusDays(1), LocalTime.of(16, 0)),
        "Ricordami di pagare la bolletta venerdì alle 10" to Azione.Evento("Pagare la bolletta", oggi.plusDays(2), LocalTime.of(10, 0), true),
        "Ricordami di chiamare Luca tra mezz'ora" to Azione.Evento("Chiamare Luca", oggi, LocalTime.of(15, 0), true),
        "Ricordami di comprare il pane" to Azione.Chiedi("Quando?", "Ricordami di comprare il pane "),
        "Segna compleanno di Papà il 25 dicembre" to Azione.Evento("Compleanno di Papà", LocalDate.of(2026, 12, 25), null))

    @Test fun note() = prova(
        "Appunta che devo comprare latte, uova e pane." to Azione.Appunta("devo comprare latte, uova e pane"),
        "A punta che devo comprare il pane." to Azione.Appunta("devo comprare il pane"),
        "Prendi nota: il codice è 4512" to Azione.Appunta("il codice è 4512"),
        "Appunta che domani alle 5 viene l'idraulico" to Azione.Appunta("domani alle 5 viene l'idraulico"),
        "Leggimi le note di oggi." to Azione.LeggiNote(true), "Leggi le note" to Azione.LeggiNote(false),
        "Cosa ho scritto sulla macchina?" to Azione.CercaNote("macchina"), "Cerca nelle note idraulico" to Azione.CercaNote("idraulico"),
        "Appunta" to Azione.Chiedi("Cosa devo appuntare?", "appunta "))

    @Test fun telefono() = prova(
        "Apri Spotify." to Azione.Apri("Spotify"), "Apri la calcolatrice." to Azione.Apri("calcolatrice"), "Puoi aprire YouTube?" to Azione.Apri("YouTube"),
        "Accendi la torcia." to Azione.Torcia(true), "Spegni la torcia" to Azione.Torcia(false),
        "Chiama Marco Bianchi." to Azione.Chiama("Marco Bianchi"), "Portami in via Garibaldi a Torino." to Azione.Naviga("via Garibaldi a Torino"),
        "Portami a casa" to Azione.Naviga("casa"), "Alza il volume." to Azione.Volume(null, 1), "Volume al 50 per cento" to Azione.Volume(50),
        "Scrivi a Marco che arrivo tardi" to Azione.Messaggio("Marco", "arrivo tardi"),
        "Manda un messaggio su WhatsApp a Mamma dicendo che sto arrivando" to Azione.Messaggio("Mamma", "sto arrivando"),
        "Metti in pausa la musica" to Azione.Musica(Comandi.PAUSA), "Prossima canzone" to Azione.Musica(Comandi.SUCCESSIVA))

    @Test fun informazioni() = prova(
        "Che ore sono?" to Azione.CheOra, "Che giorno è oggi?" to Azione.CheGiorno, "Quanta batteria ho?" to Azione.Batteria,
        "Che tempo fa domani a Torino?" to Azione.Meteo("Torino", true), "Che tempo fa?" to Azione.Meteo(null, false),
        "Chi ha scritto la Divina Commedia?" to Azione.Domanda("Chi ha scritto la Divina Commedia?"),
        "Come si apre un barattolo?" to Azione.Domanda("Come si apre un barattolo?"),
        "Cosa ho sbagliato?" to Azione.Domanda("Cosa ho sbagliato?"))

    @Test fun nome() {
        for ((f, a) in listOf("Jarvis, che ore sono?" to "che ore sono", "Ehi Giarvis che ore sono" to "che ore sono", "Sveglia Jarvis!" to "",
            "Sveglia di Jarvis" to "", "Jarvis, sei sveglio?" to "", "Che ore sono, Jarvis?" to "Che ore sono")) assertEquals(f, a, Nome.richiamo(f))
        for (f in listOf("Ho visto Jarvis al cinema", "Che bella giornata", "Il servizio era ottimo", "")) assertNull(f, Nome.richiamo(f))
        assertEquals("metti in pausa", Nome.inMezzo("e allora prendo il treno. Jarvis, metti in pausa")); assertNull(Nome.inMezzo("e allora prendo il treno"))
        assertTrue(Nome.congedo("Grazie.")); assertTrue(Nome.congedo("Basta così"))
    }

    @Test fun nomeStorpiato() {
        // trascrizioni vere con eco e rumore
        for ((t, s, a) in listOf(Triple("Giarris che ore sono.", "jarvis sono", "che ore sono"), Triple("¿Ya vis que ore sono?", "ore sono", "que ore sono"), Triple("Già vi ore sono.", "jarvis ci ore sono", "ore sono"),
            Triple("Giannis che ore sono.", "jarvis", "che ore sono"), Triple("It's very jar is.", "sveglia jarvis", Nome.DOPO), Triple("Giambiskelore sono.", "jarvis", Nome.DOPO), Triple("Sweet adjacent.", "ehi jarvis", Nome.DOPO))) assertEquals(t, a, Nome.storpiato(t, s.split(" ")))
        for ((t, s) in listOf("Hai visto la partita ieri sera?" to "jarvis partita ieri", "Il gatto dorme sul letto" to "jarvis letto tutto", "Già risolto grazie" to "già", "Giardino molto bello" to "", "Yari viene domani" to "viene",
            "Giovedì ho una riunione" to "", "Zia Maria" to "", "" to "")) assertNull(t, Nome.storpiato(t, s.split(" ")))
    }

    @Test fun quandoRagiona() {
        for (f in listOf("Se ho tre mele e ne mangio una, poi ne compro il doppio di quelle rimaste, quante mele ho in tutto?", "Un mattone pesa un chilo più mezzo mattone: quanto pesa il mattone?", "Quanto fa 17 per 24?",
            "Un treno parte alle 14 e 50 e arriva alle 17 e 15: quanto dura il viaggio?", "Una maglia costa 80 euro e ha il 15 per cento di sconto: quanto la pago?", "Se oggi è mercoledì, che giorno sarà fra 10 giorni?",
            "Marco è più alto di Luca, Luca è più alto di Paolo: chi è il più basso?", "Pensaci bene", "Chi ha scritto il Gattopardo? Pensaci bene")) {
            assertTrue(f, Ragiona.serve(f)); assertTrue(f, Comandi.capisci(f, LocalDateTime.now()) is Azione.Domanda) }
        for (f in listOf("Qual è la capitale dell'Australia?", "Chi ha vinto i mondiali del 2006?", "In che anno è caduto il muro di Berlino?", "Quanti abitanti ha Roma?", "Quanto è alto l'Everest?", "Perché il cielo è blu?", "Raccontami una storia"))
            assertFalse(f, Ragiona.serve(f))
    }

    @Test fun nomeScelto() = try {
        // a sinistra quello che la trascrizione ha scritto davvero nelle prove
        for ((n, f) in listOf("Friday" to "Friday che ore sono?", "Friday" to "Sveglia Frajdej, che ore sono?", "Aurora" to "Aurora, che ore sono?", "Ultron" to "Ultron che ore sono?", "Ultron" to "E oltron, che ore sono?", "Ultron" to "Utron che ore sono.",
            "Merlino" to "Ehi Merlino, che ore sono?", "Optimus" to "Optimus che ore sono!", "Optimus" to "Optimus Prime, che ore sono?", "Optimus" to "che ore sono, Optimus Prime?")) { Nome.usa(n)
            assertEquals(f, "che ore sono", Nome.richiamo(f)); assertEquals(n, "che ore sono", Nome.richiamo("Jarvis, che ore sono?")); assertEquals(listOf(n.lowercase(), "jarvis"), Nome.sveglie()) }
        for ((n, f) in listOf("Merlino" to "Berlino è bella", "Aurora" to "Allora andiamo", "Aurora" to "Ancora un po'", "Ultron" to "Ultimo giorno di scuola", "Ultron" to "Un altro caffè", "Ultron" to "Voltron era un cartone", "Friday" to "Venerdì ho una riunione")) { Nome.usa(n); assertNull(f, Nome.richiamo(f)) }
        Nome.usa("Ultron"); for ((t, s) in listOf("Ultimo giorno di scuola domani." to "ultron giorno di scuola domani", "Ultra leggero e molto comodo." to "ultron molto computer", "Un tronco di legno" to "ultron di lei", "Il trono del re" to "ultron loro"))
            assertNull(t, Nome.storpiato(t, s.split(" ")))
        Nome.usa("Optimus"); assertEquals("", Nome.richiamo("Optimus Prime.")); assertEquals("Padrone, sono Optimus Prime.", Nome.presentazione("padrone"))
        for ((t, s) in listOf("Ottimista come sempre." to "optimus come sempre", "Ottimo ci vediamo domani." to "optimus abbiamo domani", "Autobus in ritardo" to "optimus anche oggi")) { assertNull(t, Nome.richiamo(t)); assertNull(t, Nome.storpiato(t, s.split(" "))) }
        Nome.usa("Ultron"); assertNull(Nome.presentazione("padrone")); assertEquals(Nome.DOPO, Nome.storpiato("Ультран.", listOf("ultron"))); assertNull(Nome.storpiato("Ультран.", listOf("sono")))
        Nome.usa("Jarvis"); assertNull(Nome.richiamo("Aurora, che ore sono?")); assertEquals(listOf("jarvis"), Nome.sveglie())
        Nome.usa("inventato"); assertEquals("Jarvis", Nome.scelto)
    } finally { Nome.usa("Jarvis") }
}
