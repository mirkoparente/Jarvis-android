package it.jarvis.telefono

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AggiornamentiTest {
    @Test fun `le versioni si confrontano a numeri`() {
        assertTrue(Aggiornamenti.confronta("1.10", "1.9") > 0)
        assertTrue(Aggiornamenti.confronta("v1.6", "1.5") > 0)
        assertTrue(Aggiornamenti.confronta("1.6", "1.6.1") < 0)
        assertTrue(Aggiornamenti.confronta("2.0", "1.9") > 0)
        assertEquals(0, Aggiornamenti.confronta("v1.6", "1.6"))
        assertEquals(0, Aggiornamenti.confronta("1.6.0-beta", "1.6"))
    }
}
