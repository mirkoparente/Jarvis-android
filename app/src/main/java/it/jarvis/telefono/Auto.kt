package it.jarvis.telefono

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** La macchina: riconosciuta dal nome del suo Bluetooth fra le uscite audio (così non serve il permesso Bluetooth). */
@SuppressLint("StaticFieldLeak")
object Auto {
    private lateinit var c: Context; private lateinit var imp: Impostazioni
    private var dentro = false; private var uscita = 0L

    fun prepara(contesto: Context, i: Impostazioni) { c = contesto; imp = i; dentro = inAuto()
        c.getSystemService(AudioManager::class.java).registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(d: Array<out AudioDeviceInfo>) = controlla()
            override fun onAudioDevicesRemoved(d: Array<out AudioDeviceInfo>) = controlla() }, Handler(Looper.getMainLooper())) }

    /** Il Bluetooth audio collegato adesso, o null. */
    fun collegato(): String? = c.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET }?.productName?.toString()
    fun inAuto() = imp.auto.isNotEmpty() && collegato() == imp.auto

    private fun controlla() {
        val ora = inAuto(); if (ora == dentro) return
        dentro = ora
        if (ora) { if (SystemClock.elapsedRealtime() - uscita > 120_000 || uscita == 0L)                       // non a ogni perdita di segnale
            Mente.annuncia(Risposta("Buon viaggio, ${imp.titolo}. Dove la porto?", inizio = "portami a ")) }
        else { uscita = SystemClock.elapsedRealtime(); if (Stato.servizio != null) thread { segnaDaSolo() } }
    }

    /** Scesi dall'auto: se non riesce a segnare il posto lo dice subito, invece di lasciarlo scoprire quando si cerca la macchina. */
    private fun segnaDaSolo() {
        val metri = try { if (permesso()) parcheggia() else null } catch (e: Exception) { Log.w("Jarvis", "parcheggio: ${e.javaClass.simpleName}"); null }
        if (metri != null || inAuto()) return                                                                  // segnato, oppure era solo una perdita di segnale
        imp.parcheggio = ""                                                                                   // il posto vecchio non vale più: meglio "non so" che la via di ieri
        val perche = when { !permesso() -> "mi manca il permesso della posizione"
            !c.getSystemService(LocationManager::class.java).isLocationEnabled -> "la posizione è spenta"
            else -> "non trovo la posizione" }
        Mente.annuncia(Risposta("Non ho potuto segnare il parcheggio, ${imp.titolo}: $perche."))
    }

    fun permesso() = c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun dove(): Location? {
        val lm = c.getSystemService(LocationManager::class.java)
        val da = listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).firstOrNull { lm.hasProvider(it) && lm.isProviderEnabled(it) } ?: return null
        val l = CountDownLatch(1); var p: Location? = null; val ex = Executors.newSingleThreadExecutor()
        try { lm.getCurrentLocation(da, LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).setDurationMillis(20_000).build(), null, ex) { p = it; l.countDown() }
            l.await(21, TimeUnit.SECONDS) } finally { ex.shutdown() }
        return p
    }

    /** I metri di precisione, o null se non sa dove si trova. */
    fun parcheggia(): Int? { val p = dove() ?: return null; imp.parcheggio = "${p.latitude},${p.longitude},${System.currentTimeMillis()}"; return p.accuracy.toInt() }
}
