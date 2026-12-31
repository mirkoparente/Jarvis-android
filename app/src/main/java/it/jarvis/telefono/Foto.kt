package it.jarvis.telefono

import android.app.Activity
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/** Apre la fotocamera del telefono, passa lo scatto a Gemma e lo cancella: non finisce in galleria. */
class FotoActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); if (b != null) return
        val u = Uri.parse("content://$packageName.scatto/scatto.jpg"); Scatto.file(this).delete()
        val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, u).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("", u)
        try { @Suppress("DEPRECATION") startActivityForResult(i, 1) } catch (_: Exception) { Stato.risposta = "Non trovo la fotocamera."; finish() }
    }
    @Deprecated("Deprecated in Java") override fun onActivityResult(r: Int, esito: Int, d: Intent?) {
        val f = Scatto.file(this)
        if (esito == RESULT_OK && f.length() > 0) { Mente.prepara(this); Mente.foto(f, intent.getStringExtra("domanda").orEmpty(), true)
            startActivity(Intent(this, MainActivity::class.java)) } else f.delete()
        finish()
    }
}

/** La fotocamera scrive qui dentro, e solo in questo file. */
class Scatto : ContentProvider() {
    companion object {
        fun file(c: Context) = File(c.cacheDir, "scatto.jpg")
        fun piccola(f: File): ByteArray { val b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { d, i, _ -> val k = max(i.size.width, i.size.height) / 1024f
            if (k > 1) d.setTargetSize((i.size.width / k).toInt(), (i.size.height / k).toInt()); d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
            return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it); b.recycle() }.toByteArray() }
    }
    override fun onCreate() = true
    override fun openFile(u: Uri, m: String): ParcelFileDescriptor = ParcelFileDescriptor.open(file(context!!), ParcelFileDescriptor.parseMode(m))
    override fun getType(u: Uri) = "image/jpeg"
    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) = null
    override fun insert(u: Uri, v: ContentValues?) = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
