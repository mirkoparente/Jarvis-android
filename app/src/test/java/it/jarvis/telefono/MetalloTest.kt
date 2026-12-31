package it.jarvis.telefono

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class MetalloTest {
    @Test fun nonDistorceENonScatta() { val hz = 24000
        for (s in Metallo.STILI.values + Metallo.PROVE.values) { val r = Metallo.applica(FloatArray(hz) { .5f * sin(it * 2 * Math.PI * 120 / hz).toFloat() }, hz, s)
        assertTrue(r.size > hz * 1.3); assertTrue(r.all { it.isFinite() && abs(it) <= .93f }); assertTrue(abs(r.last()) < .01f)
        assertEquals(0, Metallo.applica(FloatArray(0), hz, s).size); assertTrue(Metallo.applica(FloatArray(500), hz, s).all { it == 0f }) } }

    @Test fun laRecitaAllargaIlTono() { val hz = 24000; var fase = 0.0
        val a = FloatArray(hz * 2) { fase += 2 * Math.PI * (120 + 25 * sin(it * 2 * Math.PI / hz)) / hz; (.4 * sin(fase) + .2 * sin(2 * fase)).toFloat() }
        fun giri(x: FloatArray, da: Double) = ((da * hz).toInt() until ((da + .1) * hz).toInt()).count { x[it] <= 0 && x[it + 1] > 0 }
        val r = Intonazione.recita(a, hz, 1.8f, false)
        assertEquals(a.size, r.size); assertTrue(r.all { it.isFinite() && abs(it) <= 1f })
        assertTrue(giri(r, .2) - giri(r, .7) > giri(a, .2) - giri(a, .7)) }
}
