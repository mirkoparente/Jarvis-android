package it.jarvis.telefono

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Le voci italiane di Google chiudono le domande in giù, come le affermazioni. Qui si rialza il tono dell'ultimo pezzo:
 *  si ritaglia la voce periodo per periodo e si rimettono i pezzi più fitti (PSOLA). La durata non cambia. */
object Intonazione {
    private const val CODA = .36                    // secondi finali che salgono
    private const val SALE = 1.32                   // quanto in alto arriva, rispetto al tono medio della frase
    private const val MASSIMO = 2.1                 // oltre, la voce si sporca

    fun domanda(a: FloatArray, hz: Int) = rifai(a, hz, 0.0, false)

    /** Recitata: le salite e le discese della voce si allargano (ampiezza 1 = com'è) e, se [scende], la fine cade nel grave. [nota] (Hz, 0 = com'è) è dove va a finire il tono GREZZO: stessa regola per ogni frase, altrimenti quelle corte si appiattiscono. */
    private const val GREZZO = 107.0                // Hz medi della voce maschile di Google col tono .7
    fun recita(a: FloatArray, hz: Int, ampiezza: Float, scende: Boolean, nota: Float = 0f) = rifai(a, hz, ampiezza.toDouble(), scende, nota.toDouble())

    /** ampiezza 0 = domanda: tocca solo la coda e la fa salire. */
    private fun rifai(a: FloatArray, hz: Int, ampiezza: Double, scende: Boolean, nota: Double = 0.0): FloatArray {
        val recita = ampiezza > 0
        val passo = hz / 100; val n = (hz * .045).toInt(); if (a.size < n * 4) return a
        val grezzi = DoubleArray((a.size - n) / passo) { tono(a, it * passo, n, hz) }                  // Hz ogni 10 ms, 0 = non sonoro
        val toni = if (!recita) grezzi else DoubleArray(grezzi.size) { i -> if (grezzi[i] == 0.0) 0.0 else           // senza i salti sbagliati, che allargati si sentirebbero
            (max(0, i - 4)..min(grezzi.size - 1, i + 4)).map { grezzi[it] }.filter { it > 0 }.sorted().let { it[it.size / 2] } }
        val sonori = toni.indices.filter { toni[it] > 0 }; if (sonori.size < 12) return a
        val medio = sonori.map { toni[it] }.sorted()[sonori.size / 2]
        val fine = min(a.size - 1, sonori.last() * passo + n); val inizio = if (recita) sonori.first() * passo else max(sonori.first() * passo, fine - (CODA * hz).toInt())
        fun t0(p: Int): Double { val i = (p - n / 2) / passo; for (k in 0..4) for (j in listOf(i - k, i + k)) if (j in toni.indices && toni[j] > 0) return toni[j]; return 0.0 }
        val parte = t0(inizio).let { if (it > 0) it.coerceIn(medio * .75, medio * 1.15) else medio }

        // i segni: un picco per periodo
        val segni = ArrayList<Int>(); val periodi = ArrayList<Int>(); var p = inizio
        while (p < fine) { val f = t0(p); val t = if (f > 0) (hz / f).toInt() else hz / 180
            var q = p; if (f > 0) for (k in max(0, p - t / 4)..min(a.size - 1, p + t / 4)) if (a[k] > a[q]) q = k
            if (segni.isEmpty() || q > segni.last()) { segni += q; periodi += t }; p = max(q, p) + t }
        if (segni.size < 4) return a

        val somma = FloatArray(a.size); val pesi = FloatArray(a.size); var s = segni.first().toDouble(); var k = 0
        while (s < fine) {
            while (k + 1 < segni.size && abs(segni[k + 1] - s) < abs(segni[k] - s)) k++
            val t = periodi[k]; val f = t0(segni[k]); val x = ((s - inizio) / (fine - inizio)).coerceIn(0.0, 1.0)
            val voluto = if (recita) (if (nota > 0) nota else medio) * (f / (if (nota > 0) GREZZO else medio)).pow(ampiezza).coerceIn(.68, if (nota > 0) 2.6 else 1.8) * (if (scende) 1 - .2 * ((s - fine) / (.5 * hz) + 1).coerceIn(0.0, 1.0) else 1.0)
                else parte * (medio * SALE / parte).pow(x * x * (3 - 2 * x))
            val su = if (f > 0) (voluto / f).coerceIn(if (nota > 0) .45 else if (recita) .6 else .8, MASSIMO) else 1.0
            for (i in -t..t) { val da = segni[k] + i; val verso = s.toInt() + i; if (da !in a.indices || verso !in a.indices) continue
                val w = (.5 + .5 * cos(PI * i / t)).toFloat(); somma[verso] += a[da] * w; pesi[verso] += w }
            s += t / su
        }
        val r = a.copyOf(); val sfuma = hz / 100
        for (i in segni.first() until min(a.size, fine + n)) { if (pesi[i] < .05f) continue
            val k2 = min(1f, (i - segni.first()) / sfuma.toFloat()) * min(1f, pesi[i] * 2)
            r[i] = (a[i] * (1 - k2) + somma[i] / max(pesi[i], .5f) * k2).coerceIn(-1f, 1f) }
        return r
    }

    private fun tono(a: FloatArray, da: Int, n: Int, hz: Int): Double {
        var e = 0.0; for (i in da until da + n) e += a[i] * a[i]; if (sqrt(e / n) < .008) return 0.0
        var meglio = 0.0; var dove = 0
        for (l in hz / 400..hz / 70) { var c = 0.0; var e1 = 0.0; var e2 = 0.0
            for (i in da until da + n - l) { c += a[i] * a[i + l]; e1 += a[i] * a[i]; e2 += a[i + l] * a[i + l] }
            val v = c / sqrt(e1 * e2 + 1e-9) * (1 - .1 * l * 70 / hz); if (v > meglio) { meglio = v; dove = l } }
        return if (meglio > .5) hz.toDouble() / dove else 0.0
    }
}
