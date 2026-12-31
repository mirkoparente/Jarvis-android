package it.jarvis.telefono

import android.Manifest
import android.app.AlarmManager
import android.app.KeyguardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** conferma: cosa fare se l'utente risponde sì. inizio: l'inizio della frase da completare con la prossima risposta. */
class Risposta(val testo: String, val conferma: (() -> Risposta)? = null, val inizio: String? = null,
    val basta: Boolean = false)          // non resta in ascolto: se no prende la canzone per una risposta

class Esecutore(private val c: Context, private val imp: Impostazioni, private val cervello: Cervello) {
    private val zona get() = ZoneId.systemDefault()
    private fun ha(p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun serve(cosa: String) = Risposta("Mi manca il permesso per $cosa: lo può dare dalla schermata dell'app.")
    private fun detta(t: LocalTime) = if (t.minute == 0) "${t.hour}" else "${t.hour} e ${t.minute}"
    private fun alle(t: LocalTime) = when (t.hour) { 1 -> "all'una" + if (t.minute > 0) " e ${t.minute}" else ""; else -> "alle ${detta(t)}" }
    private fun giorno(d: LocalDate): String = when (d) {
        LocalDate.now() -> "oggi"; LocalDate.now().plusDays(1) -> "domani"
        else -> d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN))
    }
    private fun durata(s: Int): String {
        fun q(n: Int, uno: String, tanti: String) = if (n == 0) null else if (n == 1) uno else "$n $tanti"
        return listOfNotNull(q(s / 3600, "un'ora", "ore"), q(s % 3600 / 60, "un minuto", "minuti"), q(s % 60, "un secondo", "secondi")).joinToString(" e ")
    }

    fun esegui(a: Azione): Risposta = try { fai(a) } catch (e: Exception) {
        Log.e("Jarvis", "azione", e); Risposta("Non ci sono riuscito, ${imp.titolo}.")
    }

    private fun fai(a: Azione): Risposta = when (a) {
        is Azione.Sveglia -> sveglia(a)
        Azione.MostraSveglie -> apri(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Le ho aperto le sveglie: da lì le può cambiare o togliere.")
        is Azione.Timer -> apri(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.secondi).putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true), "Timer di ${durata(a.secondi)} avviato.", ancheBloccato = true)
        is Azione.LeggiAgenda -> agenda(a)
        is Azione.Evento -> evento(a)
        is Azione.Appunta -> { Note.aggiungi(a.testo); Risposta("Appuntato.") }
        is Azione.LeggiNote -> elenca(if (a.soloOggi) Note.oggi() else Note.tutte(), if (a.soloOggi) "Oggi non ha preso note." else "Non ci sono ancora note.")
        is Azione.CercaNote -> elenca(Note.cerca(a.cosa), "Non trovo note su questo.")
        Azione.CancellaUltimaNota -> Note.tutte().lastOrNull()?.let { n -> Risposta("L'ultima nota è: ${n.testo}. La cancello?", conferma = { Note.togliUltima(); Risposta("Cancellata.") }) }
            ?: Risposta("Non ci sono note.")
        is Azione.Apri -> app(a.app)
        is Azione.Torcia -> torcia(a.accesa)
        is Azione.Chiama -> contatto(a.chi) { nome, numero -> if (!ha(Manifest.permission.CALL_PHONE)) serve("telefonare") else
            Risposta("Chiamo $nome?", conferma = { apri(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", numero, null)), "Chiamo $nome.", ancheBloccato = true) }) }
        is Azione.Messaggio -> contatto(a.chi) { nome, numero ->
            val cifre = numero.filter { it.isDigit() }
            apri(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cifre?text=" + Uri.encode(a.testo))), "Messaggio per $nome pronto: controlli e tocchi invia.") }
        is Azione.Naviga -> apri(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(a.dove))), "Avvio la navigazione verso ${a.dove}.")
        is Azione.Volume -> volume(a)
        is Azione.Musica -> { val am = c.getSystemService(AudioManager::class.java)
            for (e in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) am.dispatchMediaKeyEvent(KeyEvent(e, a.tasto)); Risposta("Fatto.", basta = a.tasto != Comandi.PAUSA) }
        is Azione.Suona -> suona(a)
        Azione.CheOra -> Risposta(LocalTime.now().let { if (it.hour == 1) "È l'una e ${it.minute}." else "Sono le ${detta(it)}." })
        Azione.CheGiorno -> Risposta("Oggi è " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ITALIAN)) + ".")
        Azione.Batteria -> { val b = c.getSystemService(BatteryManager::class.java)
            Risposta("Batteria al ${b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)} per cento${if (b.isCharging) ", in carica" else ""}.") }
        is Azione.Meteo -> meteo(a)
        is Azione.Chiedi -> Risposta(a.domanda, inizio = a.inizio)
        is Azione.ListaAggiungi -> { val n = Lista.aggiungi(a.cose); Risposta(if (n.isEmpty()) "C'era già." else "Aggiunto alla lista: ${elenco(n)}.") }
        Azione.ListaLeggi -> Lista.tutte().let { Risposta(if (it.isEmpty()) "La lista della spesa è vuota." else "Deve comprare: ${elenco(it)}.") }
        is Azione.ListaTogli -> { val v = Lista.togli(a.cose); Risposta(if (v.isEmpty()) "Nella lista non c'è." else "Tolto dalla lista: ${elenco(v)}." + Lista.tutte().size.let { if (it == 0) " Ha preso tutto." else "" }) }
        Azione.ListaSvuota -> Lista.tutte().size.let { n -> if (n == 0) Risposta("La lista è già vuota.") else Risposta("Nella lista ${if (n == 1) "c'è una cosa" else "ci sono $n cose"}: la svuoto?", conferma = { Lista.svuota(); Risposta("Lista svuotata.") }) }
        is Azione.Speso -> { Spese.aggiungi(a.centesimi, a.per); Risposta("Segnato: ${Spese.euro(a.centesimi)} per ${a.per}. Questo mese: ${Spese.euro(Spese.nel(Spese.tutte(), "mese", null, LocalDate.now()).sumOf { it.centesimi })}.") }
        is Azione.QuantoSpeso -> { val s = Spese.nel(Spese.tutte(), a.periodo, a.per, LocalDate.now())
            val q = when (a.periodo) { "oggi" -> "Oggi"; "settimana" -> "Questa settimana"; "anno" -> "Quest'anno"; else -> "Questo mese" }; val per = a.per?.let { " per $it" } ?: ""
            Risposta(if (s.isEmpty()) "$q non ha segnato spese$per." else "$q ha speso ${Spese.euro(s.sumOf { it.centesimi })}$per" + (if (s.size > 1) ", in ${s.size} volte" else "") + ".") }
        Azione.CancellaUltimaSpesa -> Spese.tutte().lastOrNull()?.let { u -> Risposta("L'ultima è ${Spese.euro(u.centesimi)} per ${u.per}. La cancello?", conferma = { Spese.togliUltima(); Risposta("Cancellata.") }) } ?: Risposta("Non ci sono spese.")
        is Azione.LeggiMessaggi -> messaggi(a.chi)
        is Azione.LeggiMail -> mail(a.chi)
        is Azione.Ricorda -> { imp.memoria = Memoria.aggiungi(imp.memoria, a.fatto); Risposta("Lo terrò a mente.") }
        Azione.CosaSai -> Memoria.righe(imp.memoria).let { m -> Risposta(if (m.isEmpty()) "Ancora niente. Mi dica «ricordati che», e me lo segno." else
            (if (m.size > 8) "Ricordo ${m.size} cose, le ultime sono: " else "Mi ha detto: ") + m.takeLast(8).joinToString("; ") + ".") }
        is Azione.Dimentica -> { val via = a.cosa?.let { Memoria.trova(imp.memoria, it) } ?: Memoria.righe(imp.memoria)
            if (a.cosa == null) Risposta("Cancello tutto quello che so di lei e la nostra conversazione?", conferma = { imp.memoria = ""; cervello.dimentica(); Risposta("Fatto, ho dimenticato tutto.") })
            else if (via.isEmpty()) Risposta("Non ho niente del genere in memoria.")
            else Risposta("Dimentico questo: ${via.joinToString("; ")}. Va bene?", conferma = { imp.memoria = Memoria.togli(imp.memoria, via); cervello.dimentica(); Risposta("Dimenticato.") }) }
        Azione.NuovoDiscorso -> { cervello.dimentica(); Risposta("Va bene, ricominciamo.") }
        is Azione.Rispondi -> rispondi(a)
        Azione.Buongiorno -> buongiorno()
        Azione.Diagnosi -> { if (!bloccato() && Settings.canDrawOverlays(c)) c.startActivity(Intent(c, MainActivity::class.java).putExtra("animazione", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Risposta(Diagnosi(c).aVoce()) }
        Azione.Parcheggiato -> if (!Auto.permesso()) serveExtra("la posizione") else Auto.parcheggia()?.let { Risposta("Ho segnato dove ha parcheggiato" + (if (it > 40) ", con una precisione di circa $it metri" else "") + ".") } ?: Risposta("Non riesco a capire dove siamo: controlli che la posizione sia accesa.")
        Azione.DoveParcheggio -> macchina()
        is Azione.Suoneria -> { val am = c.getSystemService(AudioManager::class.java)
            if (!c.getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted) serveExtra("il silenzioso") else { am.ringerMode = a.modo
                Risposta(when (a.modo) { 0 -> "Silenzioso attivo: le sveglie suonano lo stesso."; 1 -> "Vibrazione attiva."; else -> "Suoneria riattivata." }) } }
        is Azione.Foto -> if (a.domanda.isEmpty()) apri(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Ecco la fotocamera.") else
            apri(Intent(c, FotoActivity::class.java).putExtra("domanda", a.domanda), "Inquadri e scatti: poi le dico.")
        is Azione.ChiediPc -> Risposta(Pc(imp).chiedi(a.testo))
        is Azione.Domanda -> Risposta(cervello.chiedi(a.testo))
    }

    private fun serveExtra(cosa: String) = Risposta("Mi manca il permesso per $cosa: lo può dare dalle Impostazioni dell'app.")
    private fun elenco(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " e " + l.last()

    // --------------------------------------------------------------------------- messaggi e giornata ---
    fun libero() = c.getSystemService(AudioManager::class.java).mode == AudioManager.MODE_NORMAL
    /** Chi passa accanto a un telefono bloccato non deve poterseli far leggere; in macchina sì, le mani sono occupate. */
    fun messaggiPermessi() = !bloccato() || imp.messaggiBloccato || Auto.inAuto()

    private fun messaggi(chi: String?): Risposta {
        if (!Messaggi.permesso(c)) return serveExtra("leggere i messaggi")
        if (!Messaggi.ricollega(c, 5000)) return Risposta("In questo momento non riesco a vedere le notifiche. Riprovi tra poco.")
        if (!messaggiPermessi()) return Risposta("Prima sblocchi il telefono.")
        val quali = if (chi != null) listOf(Messaggi.cerca(chi) ?: return Risposta("Non vedo messaggi non letti di $chi.")) else Messaggi.tutte().filter { Messaggi.nuove(it).isNotEmpty() }
        if (quali.isEmpty()) return Risposta("Nessun messaggio nuovo.")
        val b = StringBuilder()
        for (q in quali.take(4)) { val righe = Messaggi.nuove(q).ifEmpty { q.righe }.takeLast(5)
            if (q.gruppo) b.append("Nel gruppo ${q.nome}: ").append(righe.joinToString(". ") { "${it.chi} scrive: ${corto(it.testo)}" }) else b.append("${q.nome} scrive: ").append(righe.joinToString(". ") { corto(it.testo) })
            b.append(". "); Messaggi.letta(q) }
        if (quali.size > 4) b.append("Ci sono altre ${quali.size - 4} chat.")
        return Risposta(b.toString().trim())
    }
    private fun mail(chi: String?): Risposta {
        if (!Messaggi.permesso(c)) return serveExtra("leggere le mail")
        if (!Messaggi.ricollega(c, 5000)) return Risposta("In questo momento non riesco a vedere le notifiche. Riprovi tra poco.")
        if (!messaggiPermessi()) return Risposta("Prima sblocchi il telefono.")
        val quali = if (chi != null) Messaggi.mailDi(chi) else Messaggi.mail().filter { !it.letta }
        if (quali.isEmpty()) return Risposta(if (chi != null) "Non vedo mail di $chi tra le notifiche." else "Nessuna mail nuova tra le notifiche.")
        val dette = quali.takeLast(4).reversed().joinToString(" ") { m -> m.letta = true
            "Da ${m.da}: ${corto(m.oggetto)}." + corto(m.inizio.replace(Regex("\\s+"), " ")).take(200).let { if (it.isEmpty()) "" else " $it." } }
        return Risposta((if (quali.size > 1) "Ha ${quali.size} mail. " else "") + dette + (if (quali.size > 4) " Le altre sono più vecchie." else ""))
    }
    private fun corto(t: String) = t.replace(Regex("https?://\\S+"), "un link").let { if (it.length > 300) it.take(300) + "… e continua" else it }.trimEnd('.')

    private fun rispondi(a: Azione.Rispondi): Risposta {
        if (!Messaggi.permesso(c)) return serveExtra("rispondere ai messaggi")
        if (!Messaggi.ricollega(c, 5000)) return Risposta("In questo momento non riesco a vedere le notifiche. Riprovi tra poco.")
        if (!messaggiPermessi()) return Risposta("Prima sblocchi il telefono.")
        var testo = a.testo; var chat = a.chi?.let { Messaggi.cerca(it) ?: return Risposta("Non vedo messaggi non letti di $it: posso rispondere solo a quelli.") }
        if (chat == null) Regex("^(?i)(?:a|ad|al|alla) (\\S+) (.+)$").find(testo)?.let { m -> Messaggi.cerca(m.groupValues[1])?.let { chat = it; testo = m.groupValues[2] } }
        val x = chat ?: Messaggi.perRispondere() ?: return Risposta(if (Messaggi.tutte().isEmpty()) "Non ci sono messaggi a cui rispondere." else "A chi? Mi dica: rispondi a, il nome, che, e il messaggio.")
        if (x.rispondi == null) return Risposta("A ${x.nome} non posso rispondere da qui.")
        testo = testo.replaceFirstChar { it.uppercase() }
        return Risposta("${if (x.gruppo) "Nel gruppo ${x.nome}" else "A ${x.nome}"}: «$testo». Invio?", conferma = {
            Risposta(if (Messaggi.manda(c, x, testo)) "Inviato." else "Non sono riuscito a inviarlo.") })
    }

    private fun buongiorno(): Risposta {
        val o = LocalTime.now(); val p = ArrayList<String>()
        p += Diagnosi.saluto() + ", ${imp.titolo}. Sono le ${detta(o)} di " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)) + "."
        if (imp.citta.isNotBlank()) p += meteo(Azione.Meteo(null, false)).testo
        p += agenda(Azione.LeggiAgenda(LocalDate.now())).testo
        if (Messaggi.ricollega(c, 3000)) Messaggi.tutte().count { Messaggi.nuove(it).isNotEmpty() }.let { if (it > 0) p += if (it == 1) "C'è una chat con messaggi nuovi." else "Ci sono $it chat con messaggi nuovi." }
        Messaggi.mail().count { !it.letta }.let { if (it > 0) p += if (it == 1) "C'è una mail nuova." else "Ci sono $it mail nuove." }
        Lista.tutte().size.let { if (it > 0) p += if (it == 1) "Nella lista della spesa c'è una cosa." else "Nella lista della spesa ci sono $it cose." }
        return Risposta(p.joinToString(" "))
    }

    private fun macchina(): Risposta {
        val (lat, lon, t) = imp.parcheggio.split(",").takeIf { it.size == 3 } ?: return Risposta("Non so dove ha parcheggiato: la prossima volta mi dica «ho parcheggiato».")
        val q = Instant.ofEpochMilli(t.toLong()).atZone(zona); val quando = "${giorno(q.toLocalDate())} ${alle(q.toLocalTime())}".replace("oggi ", "")
        val qui = if (Auto.permesso()) Auto.dove() else null
        val dove = qui?.let { val r = FloatArray(2); android.location.Location.distanceBetween(it.latitude, it.longitude, lat.toDouble(), lon.toDouble(), r)
            val verso = listOf("nord", "nord est", "est", "sud est", "sud", "sud ovest", "ovest", "nord ovest")[Math.round((r[1] + 360) % 360 / 45) % 8]
            if (r[0] < 30) "È proprio qui vicino" else "È a circa ${if (r[0] < 1000) "${(r[0] / 10).toInt() * 10} metri" else "%.1f chilometri".format(Locale.ITALIAN, r[0] / 1000)}, verso $verso" } ?: "La posizione è salvata"
        return Risposta("$dove. Ha parcheggiato $quando. Apro Mappe per arrivarci?", conferma = {
            apri(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lon&mode=w")), "Avvio il percorso a piedi.") })
    }

    // ------------------------------------------------------------------------------ aprire schermate ---
    private fun bloccato() = c.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** Da un servizio Android lascia aprire schermate solo con "Mostra sopra altre app"; senza, le blocca zitto zitto. */
    private fun apri(i: Intent, fatto: String, ancheBloccato: Boolean = false): Risposta {
        if (!Settings.canDrawOverlays(c)) return serve("aprire altre app")
        if (i.resolveActivity(c.packageManager) == null) return Risposta("Non trovo un'app per farlo.")
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return Risposta(if (bloccato() && !ancheBloccato) "Sblocchi il telefono e la trova aperta." else fatto)
    }

    private fun suona(a: Azione.Suona): Risposta {
        val ci = Musica.installate(c); val k = a.app ?: if (imp.musica in ci) imp.musica else ci.keys.firstOrNull() ?: return Risposta("Non trovo app per la musica.")
        val app = ci[k] ?: return Risposta("${Musica.APP.getValue(k).nome} non è installata.")
        val video = Musica.video(app, a.cosa)?.takeIf { it.resolveActivity(c.packageManager) != null }
        return apri(video ?: Musica.intento(app, a.cosa), "${if (video != null) "Metto" else "Cerco"} ${a.cosa} su ${app.nome}.").let { Risposta(it.testo, basta = true) }
    }

    private fun app(nome: String): Risposta {
        val pm = c.packageManager; val cerco = normale(nome).replace(" ", "")
        val tutte = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo }
        val scelta = tutte.map { (e, i) ->
            val n = normale(e).replace(" ", "")
            Triple(e, i, when { n == cerco -> 1.0; cerco.length >= 4 && (n.startsWith(cerco) || cerco.startsWith(n) && n.length >= 4) -> 0.95
                else -> somiglianza(n, cerco) })
        }.maxByOrNull { it.third }
        if (scelta == null || scelta.third < 0.7) return Risposta("Non trovo un'app che si chiama $nome.")
        return apri(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(scelta.second.packageName, scelta.second.name), "Apro ${scelta.first}.")
    }

    // ------------------------------------------------------------------------------------- sveglia ---
    private fun sveglia(a: Azione.Sveglia): Risposta {
        // l'Orologio accetta solo ore e minuti: suona la prima volta che arriva quell'ora
        val prima = LocalDateTime.now().let { o -> o.toLocalDate().atTime(a.quando.toLocalTime()).let { if (it.isAfter(o)) it else it.plusDays(1) } }
        if (a.giorni.isEmpty() && prima.toLocalDate() != a.quando.toLocalDate())
            return Risposta("L'Orologio accetta solo sveglie entro ventiquattro ore. La segno in calendario per ${giorno(a.quando.toLocalDate())} ${alle(a.quando.toLocalTime())}?",
                conferma = { evento(Azione.Evento("Sveglia", a.quando.toLocalDate(), a.quando.toLocalTime(), true)) })
        val i = Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, a.quando.hour).putExtra(AlarmClock.EXTRA_MINUTES, a.quando.minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis").putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        if (a.giorni.isNotEmpty()) i.putExtra(AlarmClock.EXTRA_DAYS, ArrayList(a.giorni.map { it % 7 + 1 }))        // Calendar: domenica = 1
        val r = apri(i, "", ancheBloccato = true)
        if (r.testo.isNotEmpty()) return r
        // controllo che ci sia davvero: la prossima sveglia non può essere più tardi di questa
        val am = c.getSystemService(AlarmManager::class.java); var messa = false
        for (k in 1..12) { Thread.sleep(250)
            val t = am.nextAlarmClock?.triggerTime ?: continue
            if (a.giorni.isNotEmpty() || t <= a.quando.atZone(zona).toInstant().toEpochMilli() + 60_000) { messa = true; break } }
        if (!messa) return Risposta("Ho chiesto la sveglia all'Orologio ma non la vedo: controlli che ci sia.")
        val quando = if (a.giorni.isEmpty()) giorno(a.quando.toLocalDate()) + " " else ""
        return Risposta("Sveglia impostata $quando${alle(a.quando.toLocalTime())}" + (if (a.giorni.size == 7) ", ogni giorno" else if (a.giorni.isNotEmpty()) ", nei giorni richiesti" else "") + ".")
    }

    // ---------------------------------------------------------------------------------- calendario ---
    private fun agenda(a: Azione.LeggiAgenda): Risposta {
        if (!ha(Manifest.permission.READ_CALENDAR)) return serve("leggere il calendario")
        val da = a.giorno.atStartOfDay(zona).toInstant().toEpochMilli(); val al = a.giorno.plusDays(a.giorni.toLong()).atStartOfDay(zona).toInstant().toEpochMilli()
        val I = CalendarContract.Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(I, da); ContentUris.appendId(I, al)
        val voci = ArrayList<Triple<LocalDate, LocalTime?, String>>()
        c.contentResolver.query(I.build(), arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.TITLE, CalendarContract.Instances.ALL_DAY),
            "${CalendarContract.Instances.VISIBLE} = 1", null, CalendarContract.Instances.BEGIN)?.use { q ->
            while (q.moveToNext()) {
                val tutto = q.getInt(2) == 1; val t = Instant.ofEpochMilli(q.getLong(0)).atZone(if (tutto) ZoneOffset.UTC else zona)   // tutto il giorno = UTC
                val g = t.toLocalDate()
                if (g >= a.giorno.plusDays(a.giorni.toLong()) || (tutto && g < a.giorno)) continue
                voci += Triple(maxOf(g, a.giorno), if (tutto) null else t.toLocalTime(), q.getString(1)?.ifBlank { null } ?: "impegno senza titolo")
            }
        }
        val v = voci.distinct(); val periodo = if (a.giorni > 1) "Nei prossimi sette giorni" else giorno(a.giorno).replaceFirstChar { it.uppercase() }
        if (v.isEmpty()) return Risposta("$periodo non ha impegni.")
        val testo = v.take(6).joinToString("; ") { (g, t, n) -> (if (a.giorni > 1) giorno(g) + " " else "") + (t?.let { alle(it) + " " } ?: "") + n }
        return Risposta("$periodo: $testo" + (if (v.size > 6) "; e altri ${v.size - 6}" else "") + ".")
    }

    private fun evento(a: Azione.Evento): Risposta {
        if (!ha(Manifest.permission.WRITE_CALENDAR) || !ha(Manifest.permission.READ_CALENDAR)) return serve("scrivere nel calendario")
        val K = CalendarContract.Calendars._ID
        val id = c.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, arrayOf(K, CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.Calendars.IS_PRIMARY),
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= 500 AND ${CalendarContract.Calendars.VISIBLE} = 1", null, K)?.use { q ->
            val l = ArrayList<Pair<Long, Int>>()
            while (q.moveToNext()) l += q.getLong(0) to (if (q.getString(1) == "com.google") 2 else 0) + (if (q.getInt(2) == 1) 1 else 0)
            l.maxByOrNull { it.second }?.first
        } ?: return Risposta("Non trovo un calendario in cui scrivere.")
        val v = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, id); put(CalendarContract.Events.TITLE, a.titolo)
            if (a.ora == null) {
                val g = a.giorno.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                put(CalendarContract.Events.ALL_DAY, 1); put(CalendarContract.Events.DTSTART, g); put(CalendarContract.Events.DTEND, g + 86_400_000)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
            } else {
                val t = a.giorno.atTime(a.ora).atZone(zona).toInstant().toEpochMilli()
                put(CalendarContract.Events.DTSTART, t); put(CalendarContract.Events.DTEND, t + if (a.promemoria) 900_000 else 3_600_000)
                put(CalendarContract.Events.EVENT_TIMEZONE, zona.id)
            }
        }
        val e = c.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)?.lastPathSegment?.toLongOrNull() ?: return Risposta("Il calendario non ha accettato l'evento.")
        if (a.ora != null) c.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, ContentValues().apply {
            put(CalendarContract.Reminders.EVENT_ID, e); put(CalendarContract.Reminders.MINUTES, if (a.promemoria) 0 else 30)
            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT) })
        return Risposta("Segnato: ${a.titolo}, ${giorno(a.giorno)}${a.ora?.let { " " + alle(it) } ?: ""}.")
    }

    // ---------------------------------------------------------------------------------------- resto ---
    private fun elenca(n: List<Note.Nota>, vuoto: String) = if (n.isEmpty()) Risposta(vuoto) else
        Risposta((if (n.size > 5) "Le ultime cinque di ${n.size}: " else "") + n.takeLast(5).reversed().joinToString("; ") { it.testo } + ".")

    private fun contatto(chi: String, poi: (String, String) -> Risposta): Risposta {
        if (!ha(Manifest.permission.READ_CONTACTS)) return serve("leggere i contatti")
        val cerco = normale(chi); val P = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val trovati = LinkedHashMap<String, Pair<String, Double>>()
        c.contentResolver.query(P, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
            ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, "${ContactsContract.Data.IS_SUPER_PRIMARY} DESC")?.use { q ->
            while (q.moveToNext()) {
                val nome = q.getString(0) ?: continue; val n = normale(nome); if (n.isEmpty()) continue
                val voto = when { n == cerco -> 1.0; cerco.split(" ").all { it in n.split(" ") } -> 0.9; else -> somiglianza(n, cerco) * 0.95 }
                val numero = q.getString(1) ?: q.getString(2) ?: continue
                if (voto >= 0.75 && nome !in trovati) trovati[nome] = numero to voto
            }
        }
        val meglio = trovati.values.maxOfOrNull { it.second } ?: return Risposta("Non trovo $chi tra i contatti.")
        val pari = trovati.filter { it.value.second == meglio }
        if (pari.size > 1) return Risposta("Ne ho più di uno: ${pari.keys.take(4).joinToString(", ")}. Mi dica nome e cognome.")
        return pari.entries.first().let { poi(it.key, it.value.first) }
    }

    private fun torcia(accesa: Boolean): Risposta {
        val cm = c.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).let { k -> k.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
            k.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK } } ?: return Risposta("Non trovo la torcia.")
        cm.setTorchMode(id, accesa); return Risposta(if (accesa) "Torcia accesa." else "Torcia spenta.")
    }

    private fun volume(a: Azione.Volume): Risposta {
        val am = c.getSystemService(AudioManager::class.java); val s = AudioManager.STREAM_MUSIC; val max = am.getStreamMaxVolume(s)
        val nuovo = (a.percento?.let { Math.round(it / 100f * max) } ?: (am.getStreamVolume(s) + a.passo * maxOf(1, max / 6))).coerceIn(0, max)
        am.setStreamVolume(s, nuovo, 0); return Risposta("Volume al ${nuovo * 100 / max} per cento.")
    }

    /** L'unica cosa che usa internet: Open-Meteo, senza chiave. Parte solo la città. */
    private fun meteo(a: Azione.Meteo): Risposta {
        val citta = a.citta ?: imp.citta.ifBlank { return Risposta("Di quale città?", inizio = "che tempo fa ${if (a.domani) "domani " else ""}a ") }
        fun prendi(u: String): JSONObject { val h = URL(u).openConnection() as HttpURLConnection; h.connectTimeout = 6000; h.readTimeout = 6000
            try { return JSONObject(h.inputStream.bufferedReader().readText()) } finally { h.disconnect() } }
        try {
            val l = prendi("https://geocoding-api.open-meteo.com/v1/search?count=1&language=it&name=" + URLEncoder.encode(citta, "UTF-8"))
                .optJSONArray("results")?.optJSONObject(0) ?: return Risposta("Non trovo la città $citta.")
            val d = prendi("https://api.open-meteo.com/v1/forecast?latitude=${l.getDouble("latitude")}&longitude=${l.getDouble("longitude")}" +
                "&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=2")
            val g = d.getJSONObject("daily"); val i = if (a.domani) 1 else 0; fun n(k: String) = Math.round(g.getJSONArray(k).optDouble(i, 0.0))
            val ora = d.getJSONObject("current")
            val inizio = if (a.domani) "Domani a ${l.getString("name")} ${cielo(g.getJSONArray("weather_code").getInt(1))}" else
                "A ${l.getString("name")} ci sono ${Math.round(ora.getDouble("temperature_2m"))} gradi, ${cielo(ora.getInt("weather_code"))}"
            return Risposta("$inizio, tra ${n("temperature_2m_min")} e ${n("temperature_2m_max")} gradi. Probabilità di pioggia ${n("precipitation_probability_max")} per cento.")
        } catch (e: java.io.IOException) { return Risposta("Per il meteo serve internet, e adesso non riesco a collegarmi.") }
    }

    private fun cielo(k: Int) = when (k) { 0 -> "sereno"; 1, 2 -> "poco nuvoloso"; 3 -> "coperto"; 45, 48 -> "nebbia"; in 51..57 -> "pioviggine"
        in 61..67, in 80..82 -> "pioggia"; in 71..77, 85, 86 -> "neve"; in 95..99 -> "temporale"; else -> "variabile" }
}
