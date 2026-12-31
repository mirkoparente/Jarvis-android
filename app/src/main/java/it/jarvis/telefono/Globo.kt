package it.jarvis.telefono

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** La geometria del globo, tutta calcolata: trattini sparsi su tre sfere, una frangia all'equatore e grandi archi. Senza Android, così si prova. */
object Trama {
    /** Una linea spezzata: punti x,y,z di fila. [giro] dice con quale rotazione si muove, [grande] se è un arco. */
    class Tratto(val giro: Int, val punti: FloatArray, val luce: Float, val grande: Boolean)
    /** Ogni rotazione ha il suo asse (x, y, z) e la sua velocità; segno opposto = gira al contrario. Le prime tre sono le sfere, poi gli archi. */
    val ASSI = arrayOf(asse(.18f, 1f, .12f), asse(-.35f, 1f, .3f), asse(.7f, .8f, -.2f), asse(.1f, 1f, .1f), asse(.25f, 1f, -.2f), asse(-.15f, 1f, .3f))
    val PASSI = floatArrayOf(.8f, -1.2f, 1.7f, 1f, -.6f, 1.3f)
    private const val PASSO = .07f                                                             // radianti fra un punto e il successivo

    private fun asse(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z).let { floatArrayOf(x / it, y / it, z / it) }
    private fun croce(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

    val tratti: List<Tratto> by lazy { val caso = Random(1970)
        trattini(0, 1f, 400, caso) + trattini(1, .82f, 260, caso) + trattini(2, .55f, 90, caso) + frangia(170, caso) + archi(caso) }

    /** Partono da punti sparsi in modo uniforme (spirale aurea) e seguono la sfera, quasi sempre lungo i paralleli. Pochi svoltano ad angolo retto. */
    private fun trattini(giro: Int, raggio: Float, quanti: Int, caso: Random) = List(quanti) { i ->
        val alto = 1 - 2 * (i + .5f) / quanti; val largo = sqrt(1 - alto * alto); val ang = i * 2.399963f + caso.nextFloat() * 1.6f
        var p = floatArrayOf(largo * cos(ang), alto, largo * sin(ang)); val r = raggio * (.95f + .1f * caso.nextFloat())
        val est = croce(floatArrayOf(0f, 1f, 0f), p).let { asse(it[0], it[1], it[2]) }; val nord = croce(p, est)
        val storto = if (caso.nextFloat() < .85f) (caso.nextFloat() - .5f) * .35f else 1.57f + (caso.nextFloat() - .5f) * .6f
        var verso = FloatArray(3) { est[it] * cos(storto) + nord[it] * sin(storto) }
        val punti = ArrayList<Float>(); fun segna() { for (v in p) punti += v * r }; segna()
        fun avanti(quanto: Float) { val c = cos(quanto); val s = sin(quanto); val q = p; val v = verso
            p = FloatArray(3) { q[it] * c + v[it] * s }; verso = FloatArray(3) { v[it] * c - q[it] * s }; segna() }
        val lungo = caso.nextFloat().let { .07f + .3f * it * it }; val passi = 1 + (lungo / .1f).toInt(); repeat(passi) { avanti(lungo / passi) }
        if (caso.nextFloat() < .13f) { val s = if (caso.nextBoolean()) 1f else -1f; verso = croce(p, verso).let { l -> FloatArray(3) { l[it] * s } }; avanti(.05f + .1f * caso.nextFloat()) }
        Tratto(giro, punti.toFloatArray(), caso.nextFloat().let { .3f + .7f * it * it }, false) }

    /** Raggi in piano che escono dalla sfera, più fitti e più lunghi verso l'equatore. */
    private fun frangia(quanti: Int, caso: Random) = List(quanti) {
        val alto = (caso.nextFloat() + caso.nextFloat() - 1) * .62f; val ang = caso.nextFloat() * 6.283f; val storto = ang + (caso.nextFloat() - .5f) * .16f
        val da = sqrt(1 - alto * alto) * (.8f + .24f * caso.nextFloat()); val a = da + (.1f + .2f * caso.nextFloat()) * (1.1f - alto * alto * 2)
        Tratto(0, floatArrayOf(da * cos(ang), alto, da * sin(ang), a * cos(storto), alto + (caso.nextFloat() - .5f) * .03f, a * sin(storto)), .3f + .5f * caso.nextFloat(), false) }

    /** Archi interrotti su tre piani: un disco inclinato intorno al nucleo, un grande cerchio spezzato e uno stretto in piedi. */
    private fun archi(caso: Random): List<Tratto> {
        val piani = arrayOf(asse(.42f, 1f, .3f), asse(.3f, .25f, 1f), asse(1f, .3f, .1f))
        fun arco(piano: Int, raggio: Float, da: Float, lungo: Float): Tratto { val n = piani[piano]; val u = croce(n, floatArrayOf(.3f, .2f, 1.3f)).let { asse(it[0], it[1], it[2]) }.takeIf { piano != 1 } ?: croce(n, floatArrayOf(0f, 1f, 0f)).let { asse(it[0], it[1], it[2]) }
            val v = croce(n, u); val passi = (lungo / PASSO).toInt()
            return Tratto(3 + piano, FloatArray((passi + 1) * 3) { val a = da + (it / 3) * PASSO; (u[it % 3] * cos(a) + v[it % 3] * sin(a)) * raggio }, .7f + .3f * caso.nextFloat(), true) }
        return listOf(arco(0, .63f, .4f, 5.6f), arco(0, .58f, 2.6f, 5.1f), arco(0, .37f, 1.1f, 4.4f), arco(0, .27f, 4f, 3.2f), arco(0, .19f, .2f, 3.6f)) +
            List(5) { arco(1, .8f, it * 1.257f + .3f * caso.nextFloat(), .6f + .4f * caso.nextFloat()) } + List(3) { arco(1, .93f, it * 2.1f + caso.nextFloat(), .5f + .4f * caso.nextFloat()) } +
            listOf(arco(2, .48f, .3f, 1.5f), arco(2, .46f, 2.7f, 1.2f), arco(2, .43f, 4.4f, 1.3f), arco(2, .72f, 5.5f, 1f)) }
}

/** Il globo: trattini sottili che girano su assi diversi, una frangia all'equatore, grandi archi, scintille e un nucleo morbido; quando parla, le onde intorno.
 *  Del colore scelto quando aspetta, oro quando ascolta, pensa o parla. */
class Globo(c: Context) : View(c) {
    var modo = Modo.SPENTO
    /** Con l'ascolto spento risponde solo sullo schermo: le onde si vedono lo stesso, per il tempo di leggere. */
    fun risponde(testo: String) { finoA = SystemClock.uptimeMillis() + (testo.length * 45L).coerceIn(1500, 7000) }
    private var finoA = 0L; private var prima = 0L

    companion object {
        private var angolo = 0f; private var t = 0f      // in comune: quando si cambia colore il globo non salta
        private const val LIVELLI = 6; private const val SCINTILLE = 70
        private val segmenti = Trama.tratti.sumOf { it.punti.size / 3 - 1 }
        private val semi = Random(7).let { r -> FloatArray(SCINTILLE * 4) { r.nextFloat() } }                // direzione (2), partenza, velocità

        /** Per le prove dal PC: un'immagine per ogni stato, senza fotografare lo schermo. */
        fun ritratti(c: Context, dove: File) { for (m in Modo.entries) { val g = Globo(c); g.modo = m; angolo += .9f; g.layout(0, 0, 690, 690)
            val b = Bitmap.createBitmap(690, 690, Bitmap.Config.ARGB_8888); val tela = Canvas(b); tela.drawColor(FONDO); g.draw(tela)
            File(dove, "globo_$m.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; b.recycle() } }
    }

    private val linea = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; blendMode = BlendMode.PLUS }
    private val pieno = Paint(Paint.ANTI_ALIAS_FLAG).apply { blendMode = BlendMode.PLUS }
    private val fili = Array(LIVELLI) { FloatArray(segmenti * 4) }; private val filiN = IntArray(LIVELLI)      // segmenti divisi per luminosità
    private val archi = Array(LIVELLI) { FloatArray(segmenti * 4) }; private val archiN = IntArray(LIVELLI)
    private val ruota = Array(Trama.ASSI.size) { FloatArray(9) }; private val onda = Path()

    private fun velo(colore: Int, a: Float) = (colore and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
    private fun alone(g: Canvas, x: Float, y: Float, r: Float, vararg colori: Int) {
        pieno.shader = RadialGradient(x, y, r, colori, null, Shader.TileMode.CLAMP); g.drawCircle(x, y, r, pieno); pieno.shader = null }
    /** Matrice che gira di [a] radianti intorno all'asse [n]. */
    private fun gira(m: FloatArray, n: FloatArray, a: Float) { val c = cos(a); val s = sin(a); val k = 1 - c; val (x, y, z) = n
        m[0] = c + x * x * k; m[1] = x * y * k - z * s; m[2] = x * z * k + y * s
        m[3] = y * x * k + z * s; m[4] = c + y * y * k; m[5] = y * z * k - x * s
        m[6] = z * x * k - y * s; m[7] = z * y * k + x * s; m[8] = c + z * z * k }

    override fun onDraw(g: Canvas) {
        val ora = SystemClock.uptimeMillis(); val dt = if (prima == 0L) 0f else min(80L, ora - prima) / 1000f; prima = ora
        val parla = modo == Modo.PARLA || ora < finoA && modo != Modo.PENSA && modo != Modo.ASCOLTO
        val sveglio = parla || modo == Modo.ASCOLTO || modo == Modo.PENSA; val spento = modo == Modo.SPENTO && !parla
        val ritmo = when { spento -> .2f; modo == Modo.PENSA -> 1.5f; parla -> .8f; modo == Modo.ASCOLTO -> .65f; else -> .4f }
        t += dt; angolo += dt * ritmo
        val voce = if (parla) (.6f + .25f * sin(t * 5.3f) + .15f * sin(t * 11.9f + 1f)) else 0f
        val forza = if (spento) .55f else 1f; val bianco = 0xFFFFFFFF.toInt(); val base = if (sveglio) ORO else BLU
        val chiaro = Tema.mescola(base, bianco, .65f)

        val cx = width / 2f; val cy = height / 2f; val meta = min(width, height) / 2f; val u = meta / 230                 // u: un punto del disegno
        val raggio = meta * .7f * (1 + .012f * sin(t * 1.3f) + .03f * voce)
        alone(g, cx, cy, meta * .98f, velo(base, .24f * forza), velo(base, .09f * forza), 0)

        for (i in ruota.indices) gira(ruota[i], Trama.ASSI[i], angolo * Trama.PASSI[i] + i)
        filiN.fill(0); archiN.fill(0); pieno.color = velo(chiaro, .85f * forza)
        for (tr in Trama.tratti) { val m = ruota[tr.giro]; val p = tr.punti; var x0 = 0f; var y0 = 0f
            for (i in 0 until p.size / 3) { val x = p[3 * i]; val y = p[3 * i + 1]; val z = p[3 * i + 2]
                val xx = m[0] * x + m[1] * y + m[2] * z; val yy = m[3] * x + m[4] * y + m[5] * z; val zz = m[6] * x + m[7] * y + m[8] * z
                val lente = 1 + .1f * zz; val px = cx + xx * raggio * lente; val py = cy - yy * raggio * lente      // chi è davanti è un po' più grande
                if (i > 0) { val luce = tr.luce * (.5f + .5f * (zz + 1) / 2) * (.85f + .15f * sin(t * (if (sveglio) 2.6f else 1.1f) + tr.luce * 40)) + .22f * voce
                    val l = (luce * LIVELLI).toInt().coerceIn(0, LIVELLI - 1); val v = if (tr.grande) archi[l] else fili[l]; val n = if (tr.grande) archiN else filiN; val o = n[l]
                    v[o] = x0; v[o + 1] = y0; v[o + 2] = px; v[o + 3] = py; n[l] = o + 4 }
                x0 = px; y0 = py
                if (i == p.size / 3 - 1 && !tr.grande && tr.luce > .74f && zz > -.4f) g.drawCircle(px, py, 1.25f * u, pieno) } }       // qualche puntino in fondo ai trattini
        for (l in 0 until LIVELLI) { val q = (l + 1f) / LIVELLI
            linea.color = velo(Tema.mescola(base, bianco, .35f * q), (.2f + .75f * q) * forza); linea.strokeWidth = (.7f + .5f * q + .35f * q * voce) * u; g.drawLines(fili[l], 0, filiN[l], linea)
            linea.color = velo(chiaro, (.35f + .6f * q) * forza); linea.strokeWidth = (1.2f + .7f * q) * u; g.drawLines(archi[l], 0, archiN[l], linea) }

        for (i in 0 until SCINTILLE) { val alto = 1.8f * semi[4 * i] - .9f; val ang = 6.283f * semi[4 * i + 1] + angolo * .4f
            val vita = (semi[4 * i + 2] + t * (.05f + .1f * semi[4 * i + 3]) * if (sveglio) 2 else 1) % 1f; val r = raggio * (.95f + .42f * vita)          // si staccano e si spengono
            pieno.color = velo(chiaro, 3.2f * vita * (1 - vita) * (1 - vita) * forza * 1.6f)
            g.drawCircle(cx + sqrt(1 - alto * alto) * cos(ang) * r, cy + alto * r, (.8f + .6f * semi[4 * i + 3]) * u, pieno) }

        val battito = (.8f + .08f * sin(t * 2.1f) + .35f * voce) * forza; val rn = raggio * (.2f + .05f * voce)
        alone(g, cx, cy, rn, velo(Tema.mescola(base, bianco, .7f), battito), velo(base, .4f * battito), 0)
        linea.color = velo(chiaro, .8f * forza); linea.strokeWidth = 1.4f * u; val largo = raggio * .11f; val alto = largo * (.72f + .26f * sin(angolo * 1.2f))
        g.drawOval(cx - largo, cy - alto, cx + largo, cy + alto, linea)

        if (parla) for (i in 0..2) { onda.rewind()
            for (k in 0..120) { val a = (k * PI / 60).toFloat(); val r = raggio * (1.17f + .075f * i) + voce * 6 * u * (sin(5 * a - t * 3 + i) + .6f * sin(8 * a + t * 5 - i))
                if (k == 0) onda.moveTo(cx + cos(a) * r, cy + sin(a) * r) else onda.lineTo(cx + cos(a) * r, cy + sin(a) * r) }
            onda.close(); linea.color = velo(chiaro, (.6f - .17f * i) * voce); linea.strokeWidth = (1.5f - .3f * i) * u; g.drawPath(onda, linea) }

        if (isShown) if (sveglio) postInvalidateOnAnimation() else postInvalidateDelayed(30)       // a riposo basta metà dei fotogrammi: consuma meno
    }
}
