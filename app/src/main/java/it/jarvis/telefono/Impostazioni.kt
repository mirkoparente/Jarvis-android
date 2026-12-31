package it.jarvis.telefono

import android.content.Context

class Impostazioni(c: Context) {
    private val p = c.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    init { Nome.usa(p.getString("nome", "")!!); Tema.usa(p.getString("colore", "")!!) }
    var nome: String get() = Nome.scelto; set(v) { p.edit().putString("nome", v).apply(); Nome.usa(v) }          // dell'assistente
    var colore: String get() = Tema.scelta.nome; set(v) { p.edit().putString("colore", v).apply(); Tema.usa(v) }
    var titolo: String get() = p.getString("titolo", "signore")!!; set(v) = p.edit().putString("titolo", v).apply()
    var citta: String get() = p.getString("citta", "")!!; set(v) = p.edit().putString("citta", v).apply()
    var voce: String get() = p.getString("voce", "")!!; set(v) = p.edit().putString("voce", v).apply()
    var ascolto: Boolean get() = p.getBoolean("ascolto", false); set(v) = p.edit().putBoolean("ascolto", v).apply()
    private fun testo(k: String, base: String = "") = p.getString(k, base)!!
    private fun salva(k: String, v: String) = p.edit().putString(k, v).apply()
    var pc: String get() = testo("pc"); set(v) { if (v != pc) { salva("pc", v); impronta = "" } }                // indirizzo del Jarvis di casa
    var impronta: String get() = testo("impronta"); set(v) = salva("impronta", v)                                // SHA-256 del suo certificato
    var auto: String get() = testo("auto"); set(v) = salva("auto", v)                                            // nome Bluetooth della macchina
    var parcheggio: String get() = testo("parcheggio"); set(v) = salva("parcheggio", v)                          // lat,lon,millisecondi
    var routine: String get() = testo("routine", ROUTINE); set(v) = salva("routine", v)
    var messaggiBloccato: Boolean get() = p.getBoolean("messaggiBloccato", false); set(v) = p.edit().putBoolean("messaggiBloccato", v).apply()
    var annuncia: Boolean get() = p.getBoolean("annuncia", false); set(v) = p.edit().putBoolean("annuncia", v).apply()
    var memoria: String get() = testo("memoria"); set(v) = salva("memoria", v)                                   // vedi Memoria.kt
    var configurato: Boolean get() = p.getBoolean("configurato", false); set(v) = p.edit().putBoolean("configurato", v).apply()
    var passo: Int get() = p.getInt("passo", 0); set(v) = p.edit().putInt("passo", v).apply()                    // della configurazione guidata
    var usi: String get() = testo("usi", "msp"); set(v) = salva("usi", v)                                        // m messaggi, s silenzioso, p parcheggio
    var musica: String get() = testo("musica", "youtube"); set(v) = salva("musica", v)                             // chiave di Musica.APP
    var wallet: Boolean get() = p.getBoolean("wallet", true); set(v) = p.edit().putBoolean("wallet", v).apply()
    var pagati: String get() = testo("pagati"); set(v) = salva("pagati", v)                                      // pagamenti già segnati
    var animazione: Boolean get() = p.getBoolean("animazione", true); set(v) = p.edit().putBoolean("animazione", v).apply()
    var grande: Boolean get() = p.getBoolean("grande", false); set(v) = p.edit().putBoolean("grande", v).apply()    // Gemma E4B al posto di E2B
    var effetto: String get() = testo("effetto", if (p.getBoolean("metallo", false)) "Ultron" else ""); set(v) = salva("effetto", v)     // sulla voce: una chiave di Metallo.STILI o niente
    companion object { const val ROUTINE = "vado a dormire = silenzioso; volume a zero; metti la sveglia\nsono sveglio = togli il silenzioso; buongiorno" }
}
