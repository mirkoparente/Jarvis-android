package it.jarvis.telefono

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/** Gli effetti sulla voce, nello stile dei robot dei film: quella del telefono, già più grave, prende corpo e, per Ultron, metallo. Solo conti sui campioni, senza Android. */
object Metallo {
    /** tono e ritmo: per la sintesi di Google. corpo: letta più piano, scendono la nota e il timbro, come da un petto più grande.
     *  sotto e quantoSotto: la seconda voce più bassa. tubo: risonanza da armatura. ronzio: il metallo. bassi: quanto rinforzarli.
     *  roca: grana irregolare. scuro: quanti acuti togliere. ampiezza: vedi Intonazione.recita. pause: di quanto allungarle. acuti: quanta presenza aggiungere sopra i 900 Hz.
     *  soffio: il fruscio insieme alla grana. grinta: satura prima del timbro, crea armoniche acute. timbro: dB da dare a ognuna delle BANDE. nota: vedi Intonazione.recita. */
    class Stile(val tono: Float, val ritmo: Float, val corpo: Float, val sotto: Float, val quantoSotto: Float, val tubo: Float, val doppia: Float, val ronzio: Float, val eco: Float, val bassi: Float,
        val roca: Float = 0f, val scuro: Float = 0f, val ampiezza: Float = 1f, val pause: Float = 1f, val acuti: Float = 0f,
        val soffio: Float = .25f, val grinta: Float = 0f, val timbro: FloatArray? = null, val nota: Float = 0f)
    val BANDE = floatArrayOf(90f, 160f, 250f, 375f, 575f, 850f, 1250f, 1850f, 2700f, 3850f, 5500f, 7750f, 10400f)
    val STILI = linkedMapOf("Ultron" to Stile(.67f, 1.02f, .93f, .7f, .65f, .3f, .3f, .22f, 1f, 0f),                     // la primissima versione, rimessa su richiesta dell'utente: una quinta sotto, armatura e ronzio
        "Optimus" to Stile(.63f, 1.12f, .8f, .5f, 0f, 0f, 0f, 0f, .12f, 1.4f))                                   // nessun metallo: umana, profonda, calda e lenta

    val PROVE = mapOf("Velluto" to Stile(.61f, .98f, .87f, .5f, 0f, .14f, .1f, 0f, .45f, .7f, roca = .12f, ampiezza = 1.6f, pause = 3.6f, acuti = .9f))

    fun applica(originale: FloatArray, hz: Int, s: Stile): FloatArray {
        if (originale.isEmpty()) return originale
        val voce = if (s.pause > 1) conPause(originale, hz, s.pause) else originale
        val a = FloatArray((voce.size / s.corpo).toInt()) { val p = it * s.corpo; val i = p.toInt().coerceAtMost(voce.size - 1); val j = (i + 1).coerceAtMost(voce.size - 1); voce[i] + (voce[j] - voce[i]) * (p - i) }
        val coda = (hz * .3).toInt(); val n = a.size + coda; fun x(i: Int) = if (i in a.indices) a[i] else 0f
        val bassa = piuBassa(a, hz, s.sotto)
        val r = FloatArray(n); val tubo = FloatArray(n); val giro = 2 * PI / hz
        val d = (hz * .0065).toInt()                                // risonanza da armatura
        for (i in 0 until n) {
            tubo[i] = x(i) + if (i >= d) .5f * tubo[i - d] else 0f
            val doppia = x(i - (hz * (.014 + .003 * sin(giro * .7 * i))).toInt())
            val anello = x(i) * sin(giro * 55 * i).toFloat()        // il ronzio
            r[i] = .5f * x(i) + s.tubo * tubo[i] + s.doppia * doppia + s.ronzio * anello + s.quantoSotto * (if (i < bassa.size) bassa[i] else 0f)
        }
        for ((t, k) in listOf(.067 to .2f, .113 to .13f)) { val e = (hz * t).toInt(); for (i in n - 1 downTo e) r[i] += k * s.eco * r[i - e] }
        if (s.roca > 0) { val caso = java.util.Random(7); var fase = 0.0; var passo = 45.0; var forza = 0f
            for (i in 0 until n) { fase += giro * passo; if (fase > 2 * PI) { fase -= 2 * PI; passo = 38 + caso.nextDouble() * 16 }
                forza += .004f * (abs(r[i]) - forza)
                r[i] = r[i] * (1 - s.roca * .5f * (1 + sin(fase).toFloat())) + s.roca * s.soffio * forza * caso.nextGaussian().toFloat() } }
        if (s.scuro > 0) { var p1 = 0f; var p2 = 0f; val k = (1 - kotlin.math.exp(-2 * PI * 1300 / hz)).toFloat()
            for (i in 0 until n) { p1 += k * (r[i] - p1); p2 += k * (p1 - p2); r[i] += s.scuro * (p2 - r[i]) } }
        if (s.acuti > 0) { var p = 0f; val k = (1 - kotlin.math.exp(-2 * PI * 900 / hz)).toFloat(); for (i in 0 until n) { p += k * (r[i] - p); r[i] += s.acuti * (r[i] - p) } }
        if (s.bassi > 0) { var b = 0f; val k = (2 * PI * 220 / hz).toFloat(); for (i in 0 until n) { b += k * (r[i] - b); r[i] += s.bassi * b } }
        if (s.grinta > 0) { val p = max(1e-4f, r.maxOf { abs(it) }); for (i in r.indices) r[i] = tanh(s.grinta * r[i] / p + .2f) - tanh(.2f) }
        s.timbro?.let { colora(r, hz, it) }
        val picco = max(1e-4f, r.maxOf { abs(it) })
        for (i in r.indices) r[i] = tanh(1.8f * r[i] / picco) / tanh(1.8f) * .92f
        val f = coda / 2; for (i in 0 until f) r[n - 1 - i] *= i / f.toFloat()     // si spegne senza scatti
        return r
    }

    /** Dà a ogni banda i suoi dB: un filtro simmetrico, che non sposta le consonanti. */
    private fun colora(r: FloatArray, hz: Int, db: FloatArray) { val m = 160; val punti = 512
        val g = DoubleArray(punti + 1) { val f = (it * hz / 2f / punti).coerceIn(BANDE.first(), BANDE.last()); val j = (BANDE.indexOfLast { b -> b <= f }).coerceAtMost(BANDE.size - 2)
            val q = ln(f / BANDE[j]) / ln(BANDE[j + 1] / BANDE[j]); 10.0.pow((db[j] + (db[j + 1] - db[j]) * q) / 20.0) }
        val h = FloatArray(m + 1) { k -> var c = 0.0; for (p in 0..punti) c += g[p] * cos(PI * p * k / punti) * (if (p == 0 || p == punti) .5 else 1.0); (c / punti * (.5 + .5 * cos(PI * k / (m + 1)))).toFloat() }
        val a = FloatArray(r.size + 2 * m); r.copyInto(a, m)
        for (i in r.indices) { val c = i + m; var v = h[0] * a[c]; for (k in 1..m) v += h[k] * (a[c - k] + a[c + k]); r[i] = v } }

    /** Allunga i silenzi in mezzo alla frase (almeno 80 ms) e ne aggiunge uno alla fine. */
    private fun conPause(a: FloatArray, hz: Int, quanto: Float): FloatArray { val b = hz / 100; val r = ArrayList<FloatArray>(); var da = 0; var muti = 0; var parlato = false
        for (i in 0 until a.size / b) { val zitto = (i * b until (i + 1) * b).all { abs(a[it]) < .012f }
            if (zitto) muti++ else { if (parlato && muti >= 8) { val meta = (i - muti / 2) * b; r += a.copyOfRange(da, meta); r += FloatArray((muti * b * (quanto - 1)).toInt()); da = meta }; muti = 0; parlato = true } }
        r += a.copyOfRange(da, a.size); r += FloatArray((hz * .15f * (quanto - 1)).toInt())
        val u = FloatArray(r.sumOf { it.size }); var p = 0; for (x in r) { x.copyInto(u, p); p += x.size }; return u }

    /** Abbassa il tono senza allungare: due testine che leggono più piano e si danno il cambio ogni 40 ms. */
    private fun piuBassa(a: FloatArray, hz: Int, k: Float): FloatArray { val g = hz * .04f
        fun leggi(p: Float): Float { val i = p.toInt(); return if (p < 0 || i + 1 >= a.size) 0f else a[i] + (a[i + 1] - a[i]) * (p - i) }
        return FloatArray(a.size) { i -> val f = i * (1 - k) / g % 1f; val f2 = (f + .5f) % 1f
            val v = sin(PI * f).let { it * it }.toFloat(); v * leggi(i - f * g) + (1 - v) * leggi(i - f2 * g) } }
}
