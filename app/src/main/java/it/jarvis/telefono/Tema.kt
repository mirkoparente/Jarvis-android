package it.jarvis.telefono

/** Il colore scelto dall'utente. Tutto il resto (tasti, bordi, scritte) si ricava da qui, così si legge sempre bene. */
object Tema {
    class Tinta(val nome: String, val colore: Int)
    val TINTE = listOf(Tinta("Blu", 0xFF2EA8FF.toInt()), Tinta("Rosso", 0xFFFF5A4E.toInt()), Tinta("Oro", 0xFFF0AA46.toInt()),
        Tinta("Verde", 0xFF3DDC97.toInt()), Tinta("Viola", 0xFFA98BFF.toInt()), Tinta("Bianco", 0xFFE6EEF5.toInt()))
    @Volatile var scelta = TINTE[0]; private set
    fun usa(nome: String) { scelta = TINTE.find { it.nome == nome } ?: TINTE[0] }

    /** Quanto di [b] mettere in [a], da 0 a 1. */
    fun mescola(a: Int, b: Int, k: Float): Int { fun c(s: Int) = ((a shr s and 255) * (1 - k) + (b shr s and 255) * k).toInt() shl s
        return (0xFF shl 24) or c(16) or c(8) or c(0) }
    fun velo(alfa: Int) = (scelta.colore and 0xFFFFFF) or (alfa shl 24)
}

internal const val FONDO = 0xFF02060C.toInt()
internal val BLU get() = Tema.scelta.colore                                                 // il colore principale, blu solo di partenza
internal val ORO get() = if (Tema.scelta.nome == "Oro") 0xFF7FD0FF.toInt() else 0xFFF0AA46.toInt()      // avvisi e globo sveglio: deve staccare
internal val TESTO get() = Tema.mescola(0xFFFFFFFF.toInt(), BLU, .22f)
internal val MUTO get() = Tema.mescola(0xFF98979A.toInt(), BLU, .25f)
internal val TASTO get() = Tema.mescola(FONDO, BLU, .13f)
