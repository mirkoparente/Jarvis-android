package it.jarvis.telefono

/** Quello che l'utente ha detto di sé: una riga per cosa, con le sue parole. Sta nelle impostazioni, dove si legge e si corregge. */
object Memoria {
    fun righe(testo: String) = testo.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun aggiungi(testo: String, fatto: String) = (righe(testo).filter { normale(it) != normale(fatto) } + fatto.replace('\n', ' ')).joinToString("\n")
    fun trova(testo: String, cosa: String): List<String> { val k = Note.chiavi(cosa); val n = normale(cosa)
        return righe(testo).filter { normale(it) == n || k.isNotEmpty() && Note.contiene(it, k) } }
    fun togli(testo: String, via: List<String>) = righe(testo).filter { it !in via }.joinToString("\n")
    /** Per Gemma: le più recenti, entro lo spazio che può leggere senza rallentare. */
    fun perGemma(testo: String): String { var tot = 0; return righe(testo).reversed().takeWhile { tot += it.length + 3; tot <= 1500 }.reversed().joinToString("\n") { "- $it" } }
}
