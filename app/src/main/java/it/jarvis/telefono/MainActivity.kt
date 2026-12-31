package it.jarvis.telefono

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** I pezzi comuni alle schermate: colonna che scorre, scritte, tasti, campi. */
abstract class Schermata : Activity() {
    protected lateinit var imp: Impostazioni; private lateinit var col: LinearLayout
    protected fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    protected fun svuota() = col.removeAllViews()
    protected fun aggiungi(v: View, su: Int = 0, h: Int = -2) = col.addView(v, LinearLayout.LayoutParams(-1, h).apply { topMargin = dp(su) })

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); imp = Impostazioni(this); Mente.prepara(this)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(12), dp(20), dp(32))
            isFocusableInTouchMode = true }                       // se no il primo campo prende il fuoco e la pagina si apre a metà
        val s = ScrollView(this).apply { isFillViewport = true; addView(col) }
        s.setOnApplyWindowInsetsListener { v, i -> val b2 = i.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.ime() or android.view.WindowInsets.Type.displayCutout())
            v.setPadding(b2.left, b2.top, b2.right, b2.bottom); i }
        setContentView(s)
    }

    protected fun scritta(t: String, sp: Float, colore: Int, titolo: Boolean = false) = TextView(this).apply { text = t; textSize = sp; setTextColor(colore)
        if (titolo) { typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); letterSpacing = .18f } }
    protected fun forma(pieno: Int) = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(pieno); setStroke(dp(1), Tema.velo(0x55)) }
    protected fun tasto(t: String, f: () -> Unit) = Button(this).apply { text = t; textSize = 13f; setTextColor(BLU); letterSpacing = .1f; background = forma(TASTO); stateListAnimator = null; setOnClickListener { f() } }
    protected fun campo(aiuto: String, valore: String, cambia: (String) -> Unit) = EditText(this).apply { hint = aiuto; setText(valore); setHintTextColor(MUTO); setTextColor(TESTO); textSize = 16f; isSingleLine = true
        background = forma(TASTO); setPadding(dp(14), dp(12), dp(14), dp(12))
        addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(e: android.text.Editable) = cambia(e.toString().trim())
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {} }) }
    protected fun levetta(t: String, valore: Boolean, cambia: (Boolean) -> Unit) = android.widget.Switch(this).apply { text = t; isChecked = valore; textSize = 14f; setTextColor(TESTO); minHeight = dp(48)
        fun tinte(su: Int, giu: Int) = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(su, giu))
        thumbTintList = tinte(BLU, MUTO); trackTintList = tinte(Tema.velo(0x66), 0x44FFFFFF); setOnCheckedChangeListener { _, v -> cambia(v) } }

    /** I nomi tra cui scegliere, tre per riga. */
    protected fun nomi(poi: () -> Unit) = Nome.SCELTE.keys.chunked(3).forEachIndexed { i, tre -> val riga = LinearLayout(this)
        tre.forEachIndexed { k, n -> val suo = n == imp.nome
            riga.addView(tasto(n) { if (n != imp.nome) { imp.nome = n; imp.effetto = if (n in Metallo.STILI) n else ""; poi() } }.apply { isAllCaps = false; letterSpacing = 0f; textSize = 15f; isSelected = suo; contentDescription = if (suo) "$n, scelto" else n
                if (suo) { setTextColor(FONDO); background = forma(BLU) } }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { if (k < 2) marginEnd = dp(8) }) }
        aggiungi(riga, if (i == 0) 10 else 8) }

    /** I colori: un cerchio l'uno, quello scelto ha l'anello. */
    protected fun colori(poi: () -> Unit) { val riga = LinearLayout(this)
        for (t in Tema.TINTE) { val suo = t.nome == imp.colore
            riga.addView(FrameLayout(this).apply { isClickable = true; isFocusable = true; isSelected = suo; contentDescription = if (suo) "${t.nome}, scelto" else t.nome
                fun cerchio(pieno: Int, bordo: Int) = View(context).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(pieno); setStroke(dp(2), bordo) } }
                if (suo) addView(cerchio(0, t.colore), FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER))
                addView(cerchio(t.colore, t.colore), FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
                setOnClickListener { if (t.nome != imp.colore) { imp.colore = t.nome; poi() } } }, LinearLayout.LayoutParams(0, dp(52), 1f)) }
        aggiungi(riga, 8) }

    /** Un tasto senza riquadro: ingranaggio e freccia indietro. */
    protected fun simbolo(t: String, descrizione: String, f: () -> Unit) = TextView(this).apply { text = t; textSize = 24f; setTextColor(BLU); gravity = Gravity.CENTER
        contentDescription = descrizione; isClickable = true; isFocusable = true; setOnClickListener { f() } }
}

class ImpostazioniActivity : Schermata() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val testa = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        testa.addView(simbolo("←", "Indietro") { finish() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        testa.addView(scritta("IMPOSTAZIONI", 15f, BLU, true)); aggiungi(testa)
        fun titolo(t: String) = aggiungi(scritta(t, 11f, ORO, true), 26)
        titolo("COME VUOI CHIAMARMI?"); nomi { recreate() }
        aggiungi(scritta("«Jarvis» mi sveglia sempre, qualunque nome scegli.", 13f, MUTO), 8)
        titolo("COLORE"); colori { recreate() }
        titolo("COME TI CHIAMO?"); aggiungi(campo("signore, capo…", imp.titolo) { imp.titolo = it.ifBlank { "signore" } }, 8)
        titolo("LA TUA CITTÀ, PER IL METEO"); aggiungi(campo("per esempio Roma", imp.citta) { imp.citta = it }, 8)
        titolo("VOCE"); val avviso = scritta("A ogni tocco passa alla voce successiva e te la fa sentire.", 13f, MUTO); aggiungi(avviso, 6)
        aggiungi(tasto("CAMBIA VOCE") { cambiaVoce(avviso) }, 8, dp(48))
        effetti()
        titolo("INTELLIGENZA"); intelligenza()
        titolo("COSA SA DI TE"); aggiungi(scritta("Una cosa per riga. Le aggiunge quando dici «ricordati che…»; qui le puoi correggere o cancellare.", 13f, MUTO), 6)
        ricordi = campo("sono allergico alle noci", imp.memoria) { imp.memoria = it }.apply { isSingleLine = false; setText(imp.memoria); minLines = 2; gravity = Gravity.TOP; textSize = 14f }; aggiungi(ricordi, 8)
        titolo("ROUTINE"); aggiungi(scritta("Una per riga: la frase da dire = i comandi, separati da punto e virgola.", 13f, MUTO), 6)
        aggiungi(campo("vado a dormire = silenzioso; metti la sveglia", imp.routine) { imp.routine = it }.apply { isSingleLine = false; setText(imp.routine); minLines = 3; gravity = Gravity.TOP; textSize = 14f }, 8)

        titolo("MESSAGGI"); aggiungi(scritta("Legge solo le app di messaggi e Gmail, e solo quello che è ancora tra le notifiche. Non salva niente e salta i codici.", 13f, MUTO), 6)
        permesso("LEGGERE E RISPONDERE", { Messaggi.permesso(this) }) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        scelta("Leggili anche a telefono bloccato", imp.messaggiBloccato) { imp.messaggiBloccato = it }
        scelta("Avvisami a voce quando arrivano (in auto lo fa sempre)", imp.annuncia) { imp.annuncia = it }

        titolo("SILENZIOSO"); permesso("METTERE E TOGLIERE IL SILENZIOSO", { getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted }) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }

        titolo("AUTO E PARCHEGGIO"); aggiungi(scritta("Con il telefono collegato al Bluetooth della macchina tocca il secondo tasto: da allora la riconosce, e quando scendi segna dove hai parcheggiato.", 13f, MUTO), 6)
        permesso("POSIZIONE", { Auto.permesso() }) { if (chiesta && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION))
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            else { chiesta = true; requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 8) } }
        lateinit var auto: Button; fun nome() = if (imp.auto.isEmpty()) "QUESTA È LA MIA AUTO" else "AUTO: ${imp.auto} · TOCCA PER TOGLIERLA"
        auto = tasto(nome()) { if (imp.auto.isNotEmpty()) { imp.auto = ""; auto.text = nome() } else { val x = Auto.collegato(); if (x == null) auto.text = "NESSUN BLUETOOTH AUDIO COLLEGATO" else { imp.auto = x; auto.text = nome() } } }
        aggiungi(auto, 8, dp(48))

        titolo("JARVIS DEL PC"); aggiungi(scritta("L'indirizzo del computer nella rete di casa. Lo usa solo se dici «chiedi al PC…».", 13f, MUTO), 6)
        aggiungi(campo("per esempio 192.168.1.20", imp.pc) { imp.pc = it }, 8)

        titolo("MUSICA"); aggiungi(scritta("L'app che uso quando non mi dici quale. Tocca per cambiarla.", 13f, MUTO), 6)
        val ci = Musica.installate(this).keys.toList(); fun lettore() = if (imp.musica in ci) imp.musica else ci.firstOrNull()
        lateinit var musica: Button; fun nomeMusica() = lettore()?.let { Musica.APP.getValue(it).nome.uppercase() } ?: "NESSUNA APP TROVATA"
        musica = tasto(nomeMusica()) { if (ci.isNotEmpty()) { imp.musica = ci[(ci.indexOf(lettore()) + 1) % ci.size]; musica.text = nomeMusica() } }; aggiungi(musica, 8, dp(48))

        titolo("COSA PUOI DIRGLI")
        aggiungi(scritta("«Buongiorno» · «Vado a dormire»\n«Svegliami alle 7» · «Timer di 10 minuti»\n«Cosa ho domani?»\n«Segna dentista martedì alle 15»\n«Ricordami di… alle 18»\n«Appunta che…» · «Leggimi le note»\n«Aggiungi il latte» · «Cosa devo comprare?»\n«Ho preso il pane»\n«Ho speso 12 euro di pranzo»\n«Quanto ho speso questo mese?»\n«Leggimi i messaggi» · «Leggimi le mail»\n«Rispondi che…»\n«Ho parcheggiato» · «Dov'è la macchina?»\n«Cosa vedi?» · «Leggi qui»\n«Ricordati che…» · «Cosa sai di me?»\n«Dimentica che…» · «Cambiamo argomento»\n«Metti Albachiara su YouTube»\n«Metti qualcosa di Vasco» · «Pausa»\n«Apri Spotify» · «Accendi la torcia»\n«Metti il silenzioso» · «Stato del telefono»\n«Chiama Marco» · «Scrivi a Marco che…»\n«Portami a casa» · «Che tempo fa a Roma?»\n«Chiedi al PC…»", 14f, MUTO).apply { setLineSpacing(0f, 1.25f) }, 6)
        titolo("ACCENSIONE"); scelta("Animazione con lo stato del telefono all'apertura", imp.animazione) { imp.animazione = it }
        titolo("SPESE"); scelta("Segna da solo i pagamenti di Google Wallet (serve il permesso dei messaggi)", imp.wallet) { imp.wallet = it }
        titolo("PERMESSI"); aggiungi(tasto("RIAPRI LA CONFIGURAZIONE GUIDATA") { imp.passo = 0; startActivity(Intent(this, ConfigurazioneActivity::class.java)) }, 8, dp(48))
        titolo("NOTE, LISTA E SPESE"); aggiungi(scritta("Sono nella cartella Documenti/Jarvis.", 14f, MUTO), 6)
        titolo("AGGIORNAMENTI"); aggiornamenti()
        titolo("TI SONO UTILE?"); aggiungi(scritta("Jarvis è gratuito e senza pubblicità. Se ti va, puoi offrire un caffè a chi lo ha fatto: si apre la pagina Ko-fi nel browser.", 13f, MUTO), 6)
        aggiungi(tasto("OFFRIMI UN CAFFÈ") { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/jarvisandroid"))) } catch (_: android.content.ActivityNotFoundException) {} }, 8, dp(48))
    }

    /** Gli effetti sulla voce: ogni nome da robot accende il suo, ma si possono mescolare. */
    private fun effetti() {
        aggiungi(scritta("Effetto sulla voce. Con Ultron e Optimus usa sempre la voce maschile.", 13f, MUTO), 14)
        val riga = LinearLayout(this); val tasti = LinkedHashMap<String, Button>()
        fun mostra() = tasti.forEach { (e, t) -> val suo = e == imp.effetto; t.isSelected = suo; t.setTextColor(if (suo) FONDO else BLU); t.background = forma(if (suo) BLU else TASTO); t.contentDescription = if (suo) "${t.text}, scelto" else t.text }
        for (e in listOf("") + Metallo.STILI.keys) { val t = tasto(e.ifEmpty { "NORMALE" }.uppercase()) { imp.effetto = e; mostra(); Mente.zitto()
            Mente.provaVoce(if (e.isEmpty()) "Sono tornato alla voce normale." else "Eccomi, ${imp.titolo}. Adesso ho una voce degna di me.") }
            tasti[e] = t; riga.addView(t, LinearLayout.LayoutParams(0, dp(48), 1f).apply { if (tasti.size > 1) marginStart = dp(8) }) }
        mostra(); aggiungi(riga, 8)
    }

    /** Chiede a GitHub se c'è una versione nuova, solo al tocco; se c'è, il tasto diventa quello per scaricarla. */
    private fun aggiornamenti() {
        val mia = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(); val stato = scritta("Hai la versione $mia.", 13f, MUTO); aggiungi(stato, 6)
        val sviluppo = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        var nuova: Aggiornamenti.Versione? = null; lateinit var t: Button
        t = tasto("CONTROLLA AGGIORNAMENTI") { val n = nuova
            if (n != null) { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(n.indirizzo))) } catch (_: android.content.ActivityNotFoundException) {} }
            else { t.isEnabled = false; stato.text = "Controllo…"
                thread { val r = runCatching { Aggiornamenti.ultima() }
                    runOnUiThread { t.isEnabled = true; val u = r.getOrNull()
                        stato.text = when { r.isFailure -> "Non riesco a controllare: riprova tra poco, con internet acceso."
                            u == null || Aggiornamenti.confronta(u.numero, mia) <= 0 -> "Hai la versione $mia: è la più recente."
                            sviluppo -> "È uscita la ${u.numero}, ma questa è la copia di sviluppo: si aggiorna dal PC."
                            else -> { nuova = u; t.text = "SCARICA LA ${u.numero}"; "È uscita la ${u.numero}. Scaricala e aprila: si installa sopra questa, impostazioni e modelli restano." } } } } } }
        aggiungi(t, 8, dp(48))
    }

    /** Quale Gemma risponde alle domande libere. Il download si segue da qui. */
    private fun intelligenza() {
        aggiungi(scritta("Vale per le domande libere e le foto. «Più intelligente» sbaglia meno, ma risponde più lentamente e usa più memoria: si scarica una volta sola, 3,5 GB in Wi-Fi.", 13f, MUTO), 6)
        val memoria = android.app.ActivityManager.MemoryInfo().also { getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(it) }.totalMem
        if (memoria < 10_000_000_000) aggiungi(scritta("Questo telefono ha poca memoria: «Più intelligente» potrebbe non funzionare.", 13f, ORO), 6)
        val riga = LinearLayout(this); val stato = scritta("", 13f, MUTO); var avviso = ""
        fun scarica() { if (Modelli.pronti(this, Modelli.GRANDE) || Modelli.GRANDE[0].nome in Modelli.attivi(this)) return
            if ((getExternalFilesDir(null)?.usableSpace ?: 0) < 4_500_000_000) avviso = "Non c'è abbastanza spazio: servono almeno 4,5 GB liberi." else Modelli.scarica(this, Modelli.GRANDE) }
        lateinit var mostra: () -> Unit
        val veloce = tasto("VELOCE") { imp.grande = false; avviso = ""; mostra() }
        val grande = tasto("PIÙ INTELLIGENTE") { imp.grande = true; avviso = ""; scarica(); mostra() }
        riga.addView(veloce, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) }); riga.addView(grande, LinearLayout.LayoutParams(0, dp(48), 1.4f)); aggiungi(riga, 10); aggiungi(stato, 8)
        val libera = tasto("CANCELLA IL MODELLO GRANDE (3,5 GB)") { if (!imp.grande) Modelli.file(this, Modelli.GRANDE[0]).delete(); mostra() }; aggiungi(libera, 8, dp(48))
        var firma = ""
        mostra = {
            val via = Modelli.attivi(this)[Modelli.GRANDE[0].nome]; val pronto = Modelli.pronti(this, Modelli.GRANDE); val nuova = "${imp.grande} $via $pronto $avviso"
            if (nuova != firma) { firma = nuova
                for ((t, suo) in listOf(veloce to !imp.grande, grande to imp.grande)) { t.isSelected = suo; t.setTextColor(if (suo) FONDO else BLU); t.background = forma(if (suo) BLU else TASTO)
                    t.contentDescription = if (suo) "${t.text}, scelto" else t.text }
                stato.text = when { avviso.isNotEmpty() -> avviso
                    via != null -> "Scarico il modello grande… $via%." + if (imp.grande) " Intanto rispondo con quello veloce." else ""
                    imp.grande && !pronto -> "Il modello grande non è scaricato: tocca di nuovo «Più intelligente»."
                    imp.grande -> "In uso: Gemma 4 E4B."; else -> "In uso: Gemma 4 E2B." }
                libera.visibility = if (pronto && !imp.grande) View.VISIBLE else View.GONE } }
        aggiornaCervello = mostra
    }
    private var aggiornaCervello: () -> Unit = {}; private val orologio = Handler(Looper.getMainLooper())
    private val giro = object : Runnable { override fun run() { aggiornaCervello(); orologio.postDelayed(this, 1000) } }
    override fun onPause() { super.onPause(); orologio.removeCallbacks(giro) }

    private lateinit var ricordi: EditText
    private val daAggiornare = ArrayList<() -> Unit>(); private var chiesta = false
    override fun onResume() { super.onResume(); orologio.removeCallbacks(giro); orologio.post(giro); daAggiornare.forEach { it() }; if (ricordi.text.toString().trim() != imp.memoria) ricordi.setText(imp.memoria) }
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) { super.onRequestPermissionsResult(r, p, g); daAggiornare.forEach { it() }
        if (r == 8 && Auto.permesso() && Stato.servizio != null) { Orecchio.spegni(this); Handler(Looper.getMainLooper()).postDelayed({ Orecchio.accendi(this) }, 1500) } }   // il servizio prende la posizione solo ripartendo

    private fun permesso(nome: String, dato: () -> Boolean, chiedi: () -> Unit) { val t = tasto("") { chiedi() }; aggiungi(t, 8, dp(48))
        daAggiornare += { t.text = if (dato()) "$nome: ATTIVO" else "$nome: CONSENTI" } }
    private fun scelta(testo: String, valore: Boolean, cambia: (Boolean) -> Unit) = aggiungi(levetta(testo, valore, cambia), 4)

    private fun cambiaVoce(avviso: TextView) = thread {
        val v = Mente.voci()
        val testo = if (v.isEmpty()) "Non trovo voci italiane offline: scaricale da Impostazioni del telefono → Sintesi vocale." else {
            val i = (v.indexOf(imp.voce) + 1) % v.size; imp.voce = v[i]
            Mente.provaVoce("Buongiorno, ${imp.titolo}. Tutti i sistemi sono operativi."); "Voce ${i + 1} di ${v.size}" }
        runOnUiThread { avviso.text = testo }
    }
}

class MainActivity : Schermata() {
    private lateinit var stato: TextView; private lateinit var detto: TextView; private lateinit var risposta: TextView
    private lateinit var interruttore: Button; private val aspetto = lazy { Nome.scelto + Tema.scelta.nome }; private lateinit var titoloFare: TextView; private lateinit var lista: LinearLayout; private lateinit var globo: Globo
    private val orologio = Handler(Looper.getMainLooper()); private var firma = "?"; private var giro = 0
    private val permessi = listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE) + if (android.os.Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()      // prima di Android 13 non esiste
    private fun ha(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (!imp.configurato) { if (ha(Manifest.permission.RECORD_AUDIO) && imp.passo == 0) imp.configurato = true       // chi l'usava già prima
            else { startActivity(Intent(this, ConfigurazioneActivity::class.java)); finish(); return } }
        aspetto.value
        val testa = FrameLayout(this)
        testa.addView(scritta(Nome.sigla.joinToString(" . ", postfix = " ."), 15f, BLU, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
        testa.addView(simbolo("⚙\uFE0E", "Impostazioni") { startActivity(Intent(this, ImpostazioniActivity::class.java)) }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END))
        aggiungi(testa, 0, dp(48))
        globo = Globo(this); aggiungi(globo, 4, dp(230)); globo.setOnClickListener { parlaOra() }
        stato = scritta("", 13f, ORO, true).apply { gravity = Gravity.CENTER }; aggiungi(stato)
        detto = scritta("", 14f, MUTO).apply { gravity = Gravity.CENTER }; aggiungi(detto, 14)
        risposta = scritta("", 18f, TESTO).apply { gravity = Gravity.CENTER; setTextIsSelectable(true) }; aggiungi(risposta, 6)
        val scrivi = campo("Scrivi a ${Nome.scelto}…", "") {}
        scrivi.imeOptions = EditorInfo.IME_ACTION_SEND
        scrivi.setOnEditorActionListener { _, _, _ -> val t = scrivi.text.toString().trim(); if (t.isNotEmpty()) { Mente.scritto(t)
            scrivi.setText(""); getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(scrivi.windowToken, 0) }; true }
        aggiungi(scrivi, 22)
        interruttore = tasto("") { if (Stato.servizio == null) accendi() else Orecchio.spegni(this) }; aggiungi(interruttore, 10, dp(48))
        titoloFare = scritta("DA SISTEMARE", 11f, ORO, true); aggiungi(titoloFare, 26)
        lista = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; aggiungi(lista, 4)
        if (b == null && intent.getBooleanExtra("riaccendi", false) || imp.ascolto) accendi()
        if (b == null && intent.getBooleanExtra("animazione", false)) accensione(false) else if (!Accensione.fatta && imp.animazione) accensione(true)
    }

    private fun accensione(parla: Boolean) { addContentView(Accensione(this, imp.titolo, parla), android.view.ViewGroup.LayoutParams(-1, -1)) }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (i.getBooleanExtra("riaccendi", false)) accendi(); if (i.getBooleanExtra("animazione", false)) accensione(false) }
    override fun onResume() { super.onResume()
        if (aspetto.isInitialized() && aspetto.value != Nome.scelto + Tema.scelta.nome) { recreate(); return }              // nome o colore cambiati nelle Impostazioni
        firma = "?"; orologio.post(aggiorna) }
    override fun onPause() { super.onPause(); orologio.removeCallbacks(aggiorna) }
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) { super.onRequestPermissionsResult(r, p, g); firma = "?"
        if (r == 7 && ha(Manifest.permission.RECORD_AUDIO)) accendi() }

    private fun accendi() {
        if (!ha(Manifest.permission.RECORD_AUDIO)) { requestPermissions(permessi.toTypedArray(), 7); return }
        if (!Modelli.pronti(this, Modelli.ORECCHIO)) { Stato.risposta = "Prima scarica il modello della voce, qui sotto."; return }
        if (Stato.servizio == null) Orecchio.accendi(this)
    }
    private fun parlaOra() { if (Stato.servizio != null) Mente.ascoltaAdesso() else accendi() }

    // ---------------------------------------------------------------------------------- cose da sistemare ---
    @SuppressLint("BatteryLife")
    private fun daFare(): List<Triple<String, String, () -> Unit>> {
        val l = ArrayList<Triple<String, String, () -> Unit>>(); val pacchetto = Uri.parse("package:$packageName"); val scarico = Modelli.attivi(this)
        fun modello(n: String, quali: List<Modelli.Pezzo>, peso: String) { if (!Modelli.pronti(this, quali)) {
            val p = quali.mapNotNull { scarico[it.nome] }
            l += Triple(n, if (p.isEmpty()) "Scarica ($peso, solo Wi-Fi)" else "Scarico… ${p.min()}%") { Modelli.scarica(this, quali) } } }
        modello("Modello della voce: serve per capire i comandi", Modelli.ORECCHIO, "670 MB")
        if (Modelli.cervello(this, imp.grande) == null) modello("Gemma: serve per le domande libere", Modelli.CERVELLO, "2,5 GB")
        if (permessi.any { !ha(it) }) l += Triple("Microfono, calendario, contatti, telefono", "Consenti") {
            if (permessi.any { !ha(it) && shouldShowRequestPermissionRationale(it) } || giro == 0) { giro++; requestPermissions(permessi.toTypedArray(), 7) }
            else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pacchetto)) }
        if (!Settings.canDrawOverlays(this)) l += Triple("Mostra sopra altre app: serve per sveglie, timer e aprire app", "Consenti") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pacchetto)) }
        if (!getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) l += Triple("Batteria senza limiti: se no il telefono lo spegne", "Consenti") {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pacchetto)) }
        return l
    }

    private val aggiorna = object : Runnable { override fun run() {
        val m = Stato.modo; globo.modo = m
        stato.text = when (m) { Modo.SPENTO -> "ASCOLTO SPENTO"; Modo.AVVIO -> "MI AVVIO…"; Modo.ATTESA -> "DI' «${Nome.scelto.uppercase()}»"; Modo.ASCOLTO -> "TI ASCOLTO"; Modo.PENSA -> "CI PENSO"; Modo.PARLA -> "PARLO" }
        detto.text = if (Stato.detto.isEmpty()) "" else "«${Stato.detto}»"
        if (risposta.text.toString() != Stato.risposta) { risposta.text = Stato.risposta
            if (Stato.servizio == null && Stato.detto.isNotEmpty() && Stato.risposta.isNotEmpty()) globo.risponde(Stato.risposta) }
        interruttore.text = if (Stato.servizio == null) "ACCENDI L'ASCOLTO" else "SPEGNI L'ASCOLTO"
        val cose = daFare(); val nuova = cose.joinToString { it.first + it.second }
        if (nuova != firma) { firma = nuova; lista.removeAllViews()
            titoloFare.visibility = if (cose.isEmpty()) View.GONE else View.VISIBLE
            for ((n, a, f) in cose) { lista.addView(scritta(n, 14f, TESTO).apply { setPadding(0, dp(10), 0, dp(4)) }); lista.addView(tasto(a.uppercase(), f), LinearLayout.LayoutParams(-1, dp(46))) } }
        orologio.postDelayed(this, 250) } }
}

