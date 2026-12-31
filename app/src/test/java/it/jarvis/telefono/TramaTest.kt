package it.jarvis.telefono

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class TramaTest {
    @Test fun `i punti restano dentro il globo`() {
        assertTrue(Trama.tratti.size > 300)
        for (t in Trama.tratti) { val r = t.punti.toList().chunked(3).map { (x, y, z) -> sqrt(x * x + y * y + z * z) }
            assertTrue(r.size > 1 && r.all { it in .15f..1.38f }) }
    }
}
