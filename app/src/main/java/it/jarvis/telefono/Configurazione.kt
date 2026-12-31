package it.jarvis.telefono

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Il primo avvio, una cosa alla volta: spiega a cosa serve, apre la pagina giusta e al ritorno va avanti da sola. Si può saltare tutto. */
class ConfigurazioneActivity : Schermata() {
    private class Passo(val nome: String, val spiega: String, val serve: () -> Boolean = { true }, val fatto: () -> Boolean = { false }, val disegna: () -> Unit)
    private val orologio = Handler(Looper.getMainLooper()); private var aggiorna: (() -> Unit)? = null; private var chiesto = false
    private val pacchetto get() = Uri.parse("package:$packageName")
    private val base = listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE) +
        if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
    private fun ha(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun vuole(c: Char) = c in imp.usi
    /** Prova le pagine in ordine: ogni marca ha le sue, e non tutte ci sono. */
    private fun apri(vararg i: Intent) { chiesto = true; for (x in i) try { startActivity(x); return } catch (_: Exception) {} }
    private val dettagli get() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pacchetto)

    @SuppressLint("BatteryLife")
    private val passi = listOf(
        Passo("CIAO", "Sono il tuo assistente. Come vuoi chiamarmi? E di che colore mi vuoi?") {
            aggiungi(Globo(this).apply { modo = Modo.ATTESA }, 10, dp(170)); nomi { mostra() }; colori { mostra() }
            aggiungi(scritta("«Jarvis» mi sveglia sempre, qualunque nome scegli. Negli elenchi del telefono l'app resta «Jarvis».", 13f, MUTO), 8); avanti("AVANTI") },
        Passo("E TU?", "Come ti chiamo? La città serve solo per il meteo.") {
            aggiungi(campo("il tuo nome, signore, capo…", imp.titolo) { imp.titolo = it.ifBlank { "signore" } }, 18)
            aggiungi(campo("la tua città", imp.citta) { imp.citta = it }, 10); avanti("AVANTI") },
        Passo("SCARICHIAMO IL CERVELLO", "Capisco e rispondo senza internet, quindi i modelli stanno sul telefono. Si scaricano una volta sola, in Wi-Fi. Intanto puoi andare avanti.",
            fatto = { Modelli.pronti(this, Modelli.ORECCHIO) && Modelli.pronti(this, Modelli.CERVELLO) }) {
            val poca = ActivityManager.MemoryInfo().also { getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem < 7_000_000_000
            val a = scritta("", 15f, TESTO); val b = scritta("", 15f, TESTO); aggiungi(a, 20); aggiungi(b, 10)
            if (poca) aggiungi(scritta("Questo telefono ha poca memoria: i comandi vanno, ma le domande libere potrebbero non funzionare.", 13f, ORO), 10)
            val t = tasto("SCARICA TUTTO (3,2 GB)") { Modelli.scarica(this, Modelli.ORECCHIO + Modelli.CERVELLO) }; aggiungi(t, 18, dp(52))
            val s = tasto("SOLO LA VOCE (670 MB)") { Modelli.scarica(this, Modelli.ORECCHIO) }; aggiungi(s, 10, dp(48))
            aggiorna = { a.text = "Capire la voce (serve sempre): " + stato(Modelli.ORECCHIO); b.text = "Domande e foto: " + stato(Modelli.CERVELLO)
                val via = Modelli.attivi(this); t.visibility = if (Modelli.CERVELLO.any { it.nome in via } || Modelli.pronti(this, Modelli.CERVELLO)) View.GONE else View.VISIBLE
                s.visibility = if (via.isNotEmpty() || Modelli.pronti(this, Modelli.ORECCHIO)) View.GONE else View.VISIBLE }
            avanti("AVANTI") },
        Passo("SENTIRTI E AIUTARTI", "Il microfono per sentirti, il calendario per gli impegni, contatti e telefono per chiamare, le notifiche per dirti se sono acceso. Rispondi «Consenti» a ogni domanda. L'audio non lo salvo e non lo mando a nessuno.",
            fatto = { base.all { ha(it) } }) {
            principale("CONSENTI") { if (chiesto && base.any { !ha(it) } && base.none { !ha(it) && shouldShowRequestPermissionRationale(it) }) apri(dettagli) else { chiesto = true; requestPermissions(base.toTypedArray(), 7) } } },
        Passo("SVEGLIE E APP", "Per mettere sveglie e timer e aprire le app quando me lo chiedi, Android vuole il permesso «Mostra sopra altre app». Cerca Jarvis e accendi l'interruttore.",
            fatto = { Settings.canDrawOverlays(this) }) { principale("APRI LA PAGINA") { apri(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pacchetto), Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) } },
        Passo("RESTARE SVEGLIO", "Se no il telefono mi spegne dopo un po' e smetto di sentirti.", fatto = { getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName) }) {
            principale("CONSENTI") { apri(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pacchetto), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
        Passo("SOLO PER XIAOMI", "Qui servono due permessi in più. Nel primo accendi Jarvis. Nel secondo attiva «Apri nuove finestre in background» e «Mostra su schermata di blocco».",
            serve = { Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco") }) {
            aggiungi(tasto("1 · AVVIO AUTOMATICO") { apri(Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"), dettagli) }, 20, dp(52))
            aggiungi(tasto("2 · ALTRE AUTORIZZAZIONI") { apri(Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", packageName), dettagli) }, 10, dp(52)); avanti("FATTO, AVANTI") },
        Passo("COSA VUOI USARE?", "Ti chiedo solo i permessi che servono. Puoi cambiare idea dalle Impostazioni.") {
            fun s(c: Char, t: String, su: Int) = aggiungi(levetta(t, vuole(c)) { v -> imp.usi = if (v) imp.usi + c else imp.usi.replace("$c", "") }.apply { textSize = 15f; minHeight = dp(56) }, su)
            s('m', "Leggere messaggi e mail, segnare i pagamenti di Google Wallet", 14); s('s', "Mettere il telefono in silenzioso", 4); s('p', "Ricordare dove hai parcheggiato", 4); avanti("AVANTI") },
        Passo("MESSAGGI, MAIL E SPESE", "Accendi l'interruttore di Jarvis. Leggo solo le app di messaggi, Gmail e Wallet, e non salvo i testi.\n\nSe l'interruttore è grigio o dice «impostazione con limitazioni»: apri le informazioni dell'app, tocca i tre puntini in alto a destra, scegli «Consenti impostazioni con limitazioni» e riprova.",
            serve = { vuole('m') }, fatto = { Messaggi.permesso(this) }) {
            principale("APRI LA PAGINA") { apri(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(this, Messaggi::class.java).flattenToString()), Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            aggiungi(tasto("È GRIGIO: INFORMAZIONI APP") { apri(dettagli) }, 10, dp(48)) },
        Passo("SILENZIOSO", "Cerca Jarvis nell'elenco e accendi l'interruttore.", serve = { vuole('s') }, fatto = { getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted }) {
            principale("APRI LA PAGINA") { apri(Intent("android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS", pacchetto), Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) } },
        Passo("PARCHEGGIO", "Scegli «Esatta» e «Mentre usi l'app». La posizione resta sul telefono.", serve = { vuole('p') }, fatto = { Auto.permesso() }) {
            principale("CONSENTI") { if (chiesto && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) apri(dettagli)
                else { chiesto = true; requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 8) } } },
        Passo("PROVIAMO", "Accendi l'ascolto e di' «Jarvis, che ore sono?». Da lì in poi ti sento anche a schermo spento.") {
            val a = scritta("", 15f, ORO, true).apply { gravity = Gravity.CENTER }; val b = scritta("", 17f, TESTO).apply { gravity = Gravity.CENTER }
            val t = tasto("ACCENDI L'ASCOLTO") { Stato.detto = ""; Stato.risposta = ""; Orecchio.accendi(this) }; aggiungi(t, 20, dp(52)); aggiungi(a, 24); aggiungi(b, 10)
            aggiorna = { val pronto = Modelli.pronti(this, Modelli.ORECCHIO); val mic = ha(Manifest.permission.RECORD_AUDIO)
                t.visibility = if (Stato.servizio == null && pronto && mic) View.VISIBLE else View.GONE
                a.text = when { !mic -> "MANCA IL MICROFONO: TORNA INDIETRO"; !pronto -> "VOCE: " + stato(Modelli.ORECCHIO).uppercase(); Stato.servizio == null -> ""; Stato.modo == Modo.AVVIO -> "MI AVVIO…"
                    Stato.modo == Modo.ATTESA -> "DI' «${Nome.scelto.uppercase()}, CHE ORE SONO?»"; Stato.modo == Modo.PARLA -> "PARLO"; Stato.modo == Modo.PENSA -> "CI PENSO"; else -> "TI ASCOLTO" }
                b.text = if (!pronto && mic) "Appena finisce di scaricare puoi provare. Se non vuoi aspettare, premi Fine: trovi tutto nella schermata principale." else if (Stato.detto.isEmpty()) Stato.risposta else "«${Stato.detto}»\n\n${Stato.risposta}" }
            principale("FINE") { finisci() } })

    private fun stato(q: List<Modelli.Pezzo>): String { if (Modelli.pronti(this, q)) return "pronto"
        val v = Modelli.attivi(this); val p = q.mapNotNull { v[it.nome] }; return if (p.isEmpty()) "da scaricare" else "scarico, ${p.min()}%" }

    override fun onCreate(b: Bundle?) { super.onCreate(b); mostra() }
    override fun onResume() { super.onResume(); if (chiesto && passi[imp.passo].fatto()) vai(1); orologio.post(giro) }
    override fun onPause() { super.onPause(); orologio.removeCallbacks(giro) }
    private val giro = object : Runnable { override fun run() { aggiorna?.invoke(); orologio.postDelayed(this, 500) } }
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) { super.onRequestPermissionsResult(r, p, g)
        if (r == 8 && Auto.permesso() && Stato.servizio != null) { Orecchio.spegni(this); orologio.postDelayed({ Orecchio.accendi(this) }, 1500) }      // la posizione vale dal prossimo avvio del servizio
        if (g.isNotEmpty() && chiesto && passi[imp.passo].fatto()) vai(1) }

    /** Avanti salta quello che non serve o è già a posto; indietro mostra tutto. */
    private fun vai(verso: Int) { var i = imp.passo + verso
        while (i in 1 until passi.lastIndex && (!passi[i].serve() || verso > 0 && passi[i].fatto())) i += verso
        imp.passo = i.coerceIn(0, passi.lastIndex); mostra() }
    private fun finisci() { imp.configurato = true; imp.passo = 0; startActivity(Intent(this, MainActivity::class.java)); finish() }

    private fun principale(t: String, f: () -> Unit) = aggiungi(tasto(t) { f() }.apply { setTextColor(FONDO); background = forma(BLU) }, 22, dp(54))
    private fun avanti(t: String) = principale(t) { vai(1) }

    private fun mostra() {
        chiesto = false; aggiorna = null; svuota(); val i = imp.passo.coerceIn(0, passi.lastIndex); imp.passo = i; val p = passi[i]
        val testa = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        if (i > 0) testa.addView(simbolo("←", "Indietro") { vai(-1) }, LinearLayout.LayoutParams(dp(48), dp(48)))
        testa.addView(View(this), LinearLayout.LayoutParams(0, dp(48), 1f))
        if (i < passi.lastIndex) testa.addView(TextView(this).apply { text = "Salta"; textSize = 15f; setTextColor(MUTO); gravity = Gravity.CENTER; setPadding(dp(12), 0, dp(12), 0); isClickable = true; setOnClickListener { vai(1) } }, LinearLayout.LayoutParams(-2, dp(48)))
        aggiungi(testa)
        val utili = passi.filter { it.serve() }; val barra = LinearLayout(this)
        for (k in utili.indices) barra.addView(View(this).apply { setBackgroundColor(if (k <= utili.indexOf(p)) BLU else Tema.velo(0x33)) }, LinearLayout.LayoutParams(0, dp(3), 1f).apply { marginEnd = dp(3) })
        barra.contentDescription = "Passo ${utili.indexOf(p) + 1} di ${utili.size}"; aggiungi(barra, 8, dp(3))
        aggiungi(scritta(p.nome, 22f, BLU, true), 44); aggiungi(scritta(p.spiega.replace("«Jarvis, ", "«${Nome.scelto}, "), 16f, TESTO).apply { setLineSpacing(0f, 1.25f) }, 14)
        p.disegna(); aggiorna?.invoke()
    }
}
