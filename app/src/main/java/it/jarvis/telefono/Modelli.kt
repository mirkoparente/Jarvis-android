package it.jarvis.telefono

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import java.io.File

/** I modelli, scaricati una volta sola da Hugging Face nella cartella privata dell'app. Poi tutto funziona senza rete. */
object Modelli {
    class Pezzo(val nome: String, val url: String, val byte: Long)

    private const val HF = "https://huggingface.co"
    private const val P = "$HF/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8/resolve/main"
    val ORECCHIO = listOf(
        Pezzo("encoder.int8.onnx", "$P/encoder.int8.onnx", 653312901), Pezzo("decoder.int8.onnx", "$P/decoder.int8.onnx", 11845274),
        Pezzo("joiner.int8.onnx", "$P/joiner.int8.onnx", 6355277), Pezzo("tokens.txt", "$P/tokens.txt", 93939))
    val CERVELLO = listOf(Pezzo("gemma-4-E2B-it.litertlm",
        "$HF/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2481831936))
    /** Più intelligente ma più lento e pesante: si sceglie nelle Impostazioni. */
    val GRANDE = listOf(Pezzo("gemma-4-E4B-it.litertlm",
        "$HF/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm", 3486040064))

    /** Il modello da usare per le domande: quello scelto, o l'altro finché il primo non è scaricato. */
    fun cervello(c: Context, grande: Boolean) = (if (grande) GRANDE + CERVELLO else CERVELLO + GRANDE).find { pronti(c, listOf(it)) }

    private fun cartella(c: Context) = File(c.getExternalFilesDir(null), "modelli").apply { mkdirs() }
    fun file(c: Context, p: Pezzo) = File(cartella(c), p.nome)
    fun percorso(c: Context, nome: String) = File(cartella(c), nome).path
    fun pronti(c: Context, quali: List<Pezzo>) = quali.all { file(c, it).let { f -> f.exists() && (it.byte == 0L || f.length() == it.byte) } }

    fun scarica(c: Context, quali: List<Pezzo>) {
        val dm = c.getSystemService(DownloadManager::class.java)
        val inCorso = attivi(c).keys
        for (p in quali) {
            val f = file(c, p)
            if (p.nome in inCorso || (f.exists() && (p.byte == 0L || f.length() == p.byte))) continue
            f.delete(); File(f.path + ".parte").delete()
            dm.enqueue(DownloadManager.Request(Uri.parse(p.url)).setTitle(p.nome).setDescription("Jarvis")
                .setAllowedOverMetered(false).setDestinationUri(Uri.fromFile(File(f.path + ".parte"))))
        }
    }

    /** nome -> percentuale. Quando uno finisce lo rinomina: così un file a metà non sembra mai pronto. */
    fun attivi(c: Context): Map<String, Int> {
        val dm = c.getSystemService(DownloadManager::class.java); val esito = LinkedHashMap<String, Int>()
        dm.query(DownloadManager.Query()).use { q ->
            while (q.moveToNext()) {
                val nome = q.getString(q.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE))
                val p = (ORECCHIO + CERVELLO + GRANDE).find { it.nome == nome } ?: continue
                val id = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                when (q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val parte = File(file(c, p).path + ".parte")
                        if (parte.exists() && (p.byte == 0L || parte.length() == p.byte)) parte.renameTo(file(c, p))
                        // la riga del download resta: toglierla cancellerebbe il file
                    }
                    DownloadManager.STATUS_FAILED -> dm.remove(id)
                    else -> {
                        val tot = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val fatti = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        esito[nome] = if (tot > 0) (fatti * 100 / tot).toInt() else 0
                    }
                }
            }
        }
        return esito
    }

    /** Il modello di Vosk sta nell'APK: alla prima apertura va copiato, perché Vosk vuole file veri. */
    fun vosk(c: Context): File {
        val dest = File(c.filesDir, "vosk-it"); val fatto = File(dest, ".pronto")
        if (!fatto.exists()) { dest.deleteRecursively(); copia(c, "vosk-it", dest); fatto.createNewFile() }
        return dest
    }

    private fun copia(c: Context, da: String, a: File) {
        val dentro = c.assets.list(da).orEmpty()
        if (dentro.isEmpty()) c.assets.open(da).use { i -> a.outputStream().use { i.copyTo(it) } }
        else { a.mkdirs(); dentro.forEach { copia(c, "$da/$it", File(a, it)) } }
    }
}
