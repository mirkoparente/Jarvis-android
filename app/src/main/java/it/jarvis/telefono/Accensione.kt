package it.jarvis.telefono

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import java.time.LocalTime
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Lo stato vero del telefono. */
class Diagnosi(private val c: Context) {
    class Voce(val nome: String, val esito: String, val bene: Boolean)
    private val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val batteria = c.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    val carica = c.getSystemService(BatteryManager::class.java).isCharging
    val gradi = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
    private val mem = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val spazio = StatFs(Environment.getDataDirectory().path).availableBytes / 1_000_000_000.0
    private fun rete(): String? { val cm = c.getSystemService(ConnectivityManager::class.java); val n = cm.getNetworkCapabilities(cm.activeNetwork ?: return null) ?: return null
        return if (n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "WI-FI" else if (n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) "DATI MOBILI" else "CONNESSO" }

    val passi: List<() -> Voce> = listOf(
        { Voce("INIZIALIZZAZIONE SISTEMI", "OK", true) },
        { Voce("BATTERIA", "$batteria%" + if (carica) " · IN CARICA" else "", batteria > 15 || carica) },
        { Voce("TEMPERATURA", "$gradi °C", gradi < 43) },
        { Voce("MEMORIA", "%.1f GB LIBERI".format(Locale.ITALIAN, mem.availMem / 1e9), !mem.lowMemory) },
        { Voce("ARCHIVIO", "${spazio.toInt()} GB LIBERI", spazio > 5) },
        { rete().let { Voce("RETE", it ?: "OFFLINE", true) } },                         // offline va bene: è fatto per questo
        { Modelli.pronti(c, Modelli.ORECCHIO).let { Voce("RICONOSCIMENTO VOCALE", if (it) "PRONTO" else "DA SCARICARE", it) } },
        { (Modelli.cervello(c, false) != null).let { Voce("RETE NEURALE", if (it) "PRONTA" else "DA SCARICARE", it) } },
        { (Stato.servizio != null).let { Voce("ASCOLTO", if (it) "ATTIVO" else "SPENTO", it) } })

    fun aVoce() = "Batteria al $batteria per cento${if (carica) ", in carica" else ""}, $gradi gradi, ${spazio.toInt()} giga liberi."
    companion object { fun saluto() = when (LocalTime.now().hour) { in 4..12 -> "Buongiorno"; in 13..17 -> "Buon pomeriggio"; else -> "Buonasera" } }
}

/** L'accensione, come quella del PC: anelli, controlli uno alla volta, barra e saluto. Un tocco la salta. */
class Accensione(c: Context, private val titolo: String, private val parla: Boolean) : View(c) {
    companion object { @Volatile var fatta = false; private const val PASSO = 420L }
    private val d = resources.displayMetrics.density; private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blu = BLU; private val verde = 0xFF4CE0A0.toInt(); private val rosso = if (Tema.scelta.nome == "Rosso") ORO else 0xFFFF6B5E.toInt()
    private val stato = Diagnosi(c); private val righe = ArrayList<Diagnosi.Voce>()
    private val t0 = SystemClock.elapsedRealtime(); private var fine = 0L; @Volatile private var via = 0L; @Volatile private var parlando = false
    private val suona = c.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL
    private val alone = RadialGradient(0f, 0f, 34 * d, intArrayOf(Color.WHITE, blu, Tema.velo(0)), floatArrayOf(0f, .4f, 1f), Shader.TileMode.CLAMP)

    init { fatta = true; isClickable = true; setBackgroundColor(0xFF02060C.toInt()); contentDescription = "Accensione di ${Nome.scelto}. Tocca per saltare"
        setOnClickListener { if (parlando) Mente.zitto(); chiudi() }; if (suona) Suono.sale(stato.passi.size, PASSO) }

    private fun chiudi() { if (via == 0L) via = SystemClock.elapsedRealtime() }
    private fun colore(k: Int, a: Int) = Color.argb(a, Color.red(k), Color.green(k), Color.blue(k))

    override fun onDraw(g: Canvas) {
        val ms = SystemClock.elapsedRealtime() - t0; val t = ms / 1000f
        if (righe.size < stato.passi.size && ms > 500 + righe.size * PASSO) righe += stato.passi[righe.size]()
        if (fine == 0L && righe.size == stato.passi.size && ms > 700 + righe.size * PASSO) { fine = ms
            if (suona) Suono.accordo(); if (parla && suona) { parlando = true
                Mente.saluta("Sistemi online. ${Diagnosi.saluto()}, $titolo.", { via == 0L }) { parlando = false } } }
        // resta finché parla (anche quando a parlare è la risposta a «stato del telefono»); mai più di mezzo minuto
        if (fine > 0 && ms - fine > 2600 && (!parlando && Stato.modo != Modo.PARLA || ms - fine > 30_000)) chiudi()

        // sfuma a mano: funziona anche con le animazioni di sistema spente
        if (via > 0) { val k = (SystemClock.elapsedRealtime() - via) / 600f; if (k >= 1) { post { (parent as? ViewGroup)?.removeView(this) }; return }; alpha = 1 - k }

        // anelli
        val cx = width / 2f; val cy = height * .25f; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        val apre = min(1f, t / .6f)
        for ((r, s, v) in listOf(Triple(92f, 3f, 55f), Triple(66f, 2f, -95f), Triple(42f, 2f, 150f))) { p.color = colore(blu, (200 * apre).toInt()); p.strokeWidth = s * d
            val q = r * d * apre; for ((da, a) in listOf(0f to 110f, 180f to 70f)) g.drawArc(cx - q, cy - q, cx + q, cy + q, t * v % 360 + da, a, false, p) }
        p.style = Paint.Style.FILL; p.shader = alone; p.alpha = 255; g.save(); g.translate(cx, cy); val batte = apre * (1 + .06f * sin(t * 5)); g.scale(batte, batte); g.drawCircle(0f, 0f, 34 * d, p); g.restore(); p.shader = null

        // titolo, poi saluto
        val x0 = 28 * d; val x1 = width - 28 * d; var y = height * .25f + 140 * d
        fun testo(s: String, x: Float, dim: Float, k: Int, dove: Paint.Align, grasso: Boolean, largo: Float) { p.color = k; p.textSize = dim * d; p.textAlign = dove; p.letterSpacing = largo
            p.typeface = Typeface.create(Typeface.MONOSPACE, if (grasso) Typeface.BOLD else Typeface.NORMAL); g.drawText(s, x, y, p) }
        testo(Nome.sigla.joinToString("."), cx, 26f, blu, Paint.Align.CENTER, true, .2f); y += 26 * d
        if (fine > 0) testo("${Diagnosi.saluto()}, $titolo.", cx, 15f, Color.WHITE, Paint.Align.CENTER, false, .05f)
        else testo("AVVIO IN CORSO" + ".".repeat((t * 3).toInt() % 4), cx, 12f, colore(blu, 160), Paint.Align.CENTER, false, .1f)

        // controlli
        y += 40 * d
        for (r in righe) { testo(r.nome, x0, 12f, blu, Paint.Align.LEFT, false, 0f); testo(r.esito, x1, 12f, if (r.bene) verde else rosso, Paint.Align.RIGHT, true, 0f); y += 26 * d }

        // barra
        val yb = height * .25f + 206 * d + (stato.passi.size + .4f) * 26 * d
        p.color = colore(blu, 50); g.drawRoundRect(x0, yb, x1, yb + 4 * d, 2 * d, 2 * d, p)
        p.color = blu; g.drawRoundRect(x0, yb, x0 + (x1 - x0) * righe.size / stato.passi.size, yb + 4 * d, 2 * d, 2 * d, p)
        postInvalidateOnAnimation()
    }
}

/** Il suono di accensione del PC, rifatto a mano: ronzio e sibilo che salgono, un bip per riga, accordo finale. */
private object Suono {
    private const val HZ = 24000
    private fun suona(a: FloatArray) = thread {
        val s = ShortArray(a.size) { (a[it].coerceIn(-1f, 1f) * 32767 * .5f).toInt().toShort() }
        try { val t = AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.size * 2)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(HZ).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build()
            t.write(s, 0, s.size); t.play(); Thread.sleep(a.size * 1000L / HZ + 200); t.release() } catch (_: Exception) {}                // senza suono va bene lo stesso
    }
    private fun nota(a: FloatArray, da: Double, hz: Double, durata: Double, vol: Double, quadra: Boolean = false) { val i0 = (da * HZ).toInt()
        for (i in 0 until min((durata * HZ).toInt(), a.size - i0)) { val t = i.toDouble() / HZ; val o = sin(2 * PI * hz * t)
            a[i0 + i] += ((if (quadra) (if (o > 0) 1.0 else -1.0) else o) * vol * min(1.0, t / .015) * exp(-4.5 * t / durata)).toFloat() } }

    fun sale(righe: Int, passo: Long) { thread {
        val tot = .5 + righe * passo / 1000.0; val a = FloatArray(((tot + .5) * HZ).toInt()); var f1 = 0.0; var f2 = 0.0; var b = 0.0; var l = 0.0; var basso = 0.0
        for (i in a.indices) { val t = i.toDouble() / HZ; val k = min(1.0, t / tot); val esce = if (t > tot) exp(-(t - tot) * 12) else 1.0
            f1 += (42 + 16 * k) / HZ; f2 += 70 * (520.0 / 70).pow(k) / HZ
            val sega = 2 * (f2 % 1) - 1; basso += (sega - basso) * min(.6, 2 * PI * 180 * 17.0.pow(k) / HZ)
            val taglio = min(.7, 2 * PI * 300 * 16.0.pow(k) / HZ); val r = Random.nextDouble() * 2 - 1; l += (r - l) * taglio; b += (l - b) * taglio * .5
            a[i] = ((sin(2 * PI * f1) * .3 * k + basso * .09 * min(1.0, t / .6) + (l - b) * .12 * k) * esce).toFloat() }
        for (i in 0 until righe) nota(a, .5 + i * passo / 1000.0, 1320.0 + i * 70, .07, .05, true)
        suona(a) } }

    fun accordo() { val a = FloatArray(HZ * 3); listOf(523.25, 659.25, 783.99, 1046.5, 1567.98).forEachIndexed { i, f -> nota(a, i * .06, f, 2.7, .15 - i * .015) }; nota(a, 0.0, 261.63, 2.2, .1); suona(a) }
}
