package it.jarvis.telefono

import android.annotation.SuppressLint
import org.json.JSONObject
import java.net.URL
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** Il Jarvis del PC, nella rete di casa. Il certificato è fatto in casa: al posto di un ente ci si fida della sua impronta,
 *  presa la prima volta. Se un altro computer risponde a quell'indirizzo la domanda non parte. */
class Pc(private val imp: Impostazioni) {
    fun chiedi(domanda: String): String {
        if (imp.pc.isBlank()) return "Non so ancora dov'è il PC: scriva l'indirizzo nelle Impostazioni."
        var nuova = ""; var diversa = false
        val fiducia = @SuppressLint("CustomX509TrustManager") object : X509TrustManager {
            override fun checkClientTrusted(c: Array<out X509Certificate>?, a: String?) = throw CertificateException()
            override fun checkServerTrusted(c: Array<out X509Certificate>, a: String?) {
                val i = MessageDigest.getInstance("SHA-256").digest(c[0].encoded).joinToString("") { "%02x".format(it) }
                if (imp.impronta.isEmpty()) nuova = i else if (i != imp.impronta) { diversa = true; throw CertificateException("impronta diversa") }
            }
            override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
        }
        return try {
            val h = URL("https://${if (':' in imp.pc) imp.pc else imp.pc + ":8766"}/chat").openConnection() as HttpsURLConnection
            h.sslSocketFactory = SSLContext.getInstance("TLS").apply { init(null, arrayOf(fiducia), null) }.socketFactory
            h.setHostnameVerifier { _, _ -> true }                                    // conta l'impronta, non il nome
            h.connectTimeout = 4000; h.readTimeout = 150_000; h.requestMethod = "POST"; h.doOutput = true; h.setRequestProperty("Content-Type", "application/json")
            try { h.outputStream.use { it.write(JSONObject().put("message", domanda).toString().toByteArray()) }
                val r = JSONObject(h.inputStream.bufferedReader().readText()); if (nuova.isNotEmpty()) imp.impronta = nuova
                r.optString("reply").ifBlank { "Il PC non ha risposto niente." } } finally { h.disconnect() }
        } catch (e: java.io.IOException) {
            if (diversa) "Il computer che risponde non è quello che conosco: non gli ho chiesto niente." else "Non raggiungo il PC: deve essere acceso, con Jarvis avviato, sulla stessa rete Wi-Fi."
        }
    }
}
