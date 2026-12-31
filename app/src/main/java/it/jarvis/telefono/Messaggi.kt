package it.jarvis.telefono

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Parcelable
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/** Legge le notifiche delle sole app di messaggi (e i pagamenti di Google Wallet, vedi Wallet.kt). Tutto in memoria: niente file, niente registri, niente Gemma.
 *  Quando la notifica sparisce (chat aperta o scartata) il messaggio si dimentica. */
class Messaggi : NotificationListenerService() {
    class Chat(val chiave: String, val nome: String, val gruppo: Boolean, val righe: List<Riga>, val rispondi: Notification.Action?) { var letti = 0L }
    class Riga(val chi: String, val testo: String, val quando: Long)

    class Mail(val chiave: String, val da: String, val oggetto: String, val inizio: String) { var letta = false }

    companion object {
        // com.android.shell: le notifiche finte mandate da adb nelle prove
        private val APP = setOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms", "com.facebook.orca",
            "com.instagram.android", "com.google.android.apps.messaging", "com.android.mms", "com.android.shell")
        private val CODICE = Regex("\\b(?:otp|codice|code|pin|password|verifica|verification)\\b")
        private val chat = LinkedHashMap<String, Chat>()
        private val posta = LinkedHashMap<String, Mail>()
        private var ultima: String? = null                                    // l'ultima letta: "rispondi" senza nome va a lei
        private val annunciate = HashMap<String, Long>()

        fun permesso(c: Context) = c.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(c, Messaggi::class.java))
        @SuppressLint("StaticFieldLeak") private var io: Messaggi? = null
        fun provaStacca() { io?.requestUnbind() }                              // solo per le prove da adb
        @Volatile private var collegato = false; private var tentativi = 0
        /** Dopo un aggiornamento o una chiusura il telefono a volte non ricollega le notifiche: si chiede, e se non basta si
         *  spegne e riaccende il componente (il permesso resta). Vero se è collegato. */
        @Synchronized private fun chiediCollegamento(c: Context) { val io = ComponentName(c, Messaggi::class.java)
            if (++tentativi % 2 == 0) for (s in listOf(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.COMPONENT_ENABLED_STATE_ENABLED))
                c.packageManager.setComponentEnabledSetting(io, s, PackageManager.DONT_KILL_APP)
            requestRebind(io) }
        fun ricollega(c: Context, attesa: Long = 0): Boolean {
            if (collegato || !permesso(c)) return collegato
            val fine = SystemClock.elapsedRealtime() + attesa
            do { try { chiediCollegamento(c) } catch (e: Exception) { Log.w("Jarvis", "notifiche: ${e.javaClass.simpleName}") }
                for (i in 1..15) { if (collegato || SystemClock.elapsedRealtime() >= fine) break; Thread.sleep(100) } } while (!collegato && SystemClock.elapsedRealtime() < fine)
            return collegato
        }

        /** I codici di banche e accessi arrivano per SMS: non si leggono ad alta voce. */
        fun segreto(t: String) = CODICE.containsMatchIn(normale(t)) && Regex("\\d[\\d -]{3,}").containsMatchIn(t)
        @Synchronized fun tutte(): List<Chat> = chat.values.toList()
        @Synchronized fun mail(): List<Mail> = posta.values.toList()
        @Synchronized fun mailDi(chi: String): List<Mail> = posta.values.filter { voto(it.da, chi) >= .75 }
        @Synchronized fun cerca(chi: String): Chat? = chat.values.map { it to maxOf(voto(it.nome, chi), if (it.gruppo) 0.0 else voto(it.righe.last().chi, chi)) }
            .filter { it.second >= .75 }.maxByOrNull { it.second }?.first
        private fun voto(nome: String, chi: String): Double { val n = normale(nome); val k = normale(chi)
            return when { n == k -> 1.0; k.isNotEmpty() && k.split(" ").all { it in n.split(" ") } -> .9; else -> somiglianza(n, k) } }
        fun nuove(c: Chat) = c.righe.filter { it.quando > c.letti }
        @Synchronized fun letta(c: Chat) { c.letti = c.righe.maxOf { it.quando }; ultima = c.chiave }
        @Synchronized fun perRispondere(): Chat? = ultima?.let { chat[it] } ?: chat.values.singleOrNull()

        fun manda(c: Context, a: Chat, testo: String): Boolean {
            val az = a.rispondi ?: return false; val campi = az.remoteInputs ?: return false
            val i = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND); val b = Bundle(); for (k in campi) if (k.allowFreeFormInput) b.putCharSequence(k.resultKey, testo)
            RemoteInput.addResultsToIntent(campi, i, b); az.actionIntent.send(c, 0, i); return true
        }
    }

    override fun onListenerConnected() { synchronized(Messaggi) { chat.clear(); posta.clear() }; try { activeNotifications.orEmpty().forEach { leggi(it) } } catch (_: SecurityException) {}
        collegato = true; tentativi = 0; Log.i("Jarvis", "notifiche collegate: ${tutte().size} chat, ${tutte().sumOf { nuove(it).size }} messaggi nuovi, ${mail().size} mail"); io = this }
    override fun onDestroy() { collegato = false; io = null; super.onDestroy() }
    override fun onListenerDisconnected() { collegato = false; synchronized(Messaggi) { chat.clear(); posta.clear() } }
    override fun onNotificationRemoved(s: StatusBarNotification) { synchronized(Messaggi) { chat.remove(s.key); posta.remove(s.key) } }

    override fun onNotificationPosted(s: StatusBarNotification, ordine: RankingMap) {
        val c = leggi(s) ?: return; val r = Ranking()
        val silenziosa = ordine.getRanking(s.key, r) && r.importance < NotificationManager.IMPORTANCE_DEFAULT
        val ora = System.currentTimeMillis(); val nuova = Messaggi.nuove(c).lastOrNull() ?: return
        if (silenziosa || c.gruppo || ora - nuova.quando > 60_000 || ora - (annunciate[c.chiave] ?: 0) < 60_000) return
        annunciate[c.chiave] = ora; Mente.prepara(this); Mente.messaggio(c)
    }

    private fun leggi(s: StatusBarNotification): Chat? {
        if (s.packageName in Wallet.APP || s.packageName == "com.android.shell" && s.tag == "wallet") { pagamento(s); return null }
        if (s.packageName == "com.google.android.gm" || s.packageName == "com.android.shell" && s.tag == "mail") { arrivata(s); return null }
        if (s.packageName !in APP) return null
        val n = s.notification; val x = n.extras
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val m = Notification.MessagingStyle.Message.getMessagesFromBundleArray(x.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java))
        val gruppo = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
        val titolo = (x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) ?: x.getCharSequence(Notification.EXTRA_TITLE))?.toString()
            ?.replace(Regex("\\s*\\(\\d+ .+\\)$"), "") ?: return null                    // "Marco (3 messaggi)"
        // senza mittente = scritto dall'utente
        val righe = m.filter { it.senderPerson != null && !it.text.isNullOrBlank() }.map { Riga(it.senderPerson?.name?.toString() ?: titolo, it.text.toString(), it.timestamp) }
            .filterNot { segreto(it.testo) }
        if (righe.isEmpty()) return null
        val az = n.actions?.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true }
        return synchronized(Messaggi) { Chat(s.key, titolo, gruppo, righe, az).also { it.letti = chat[s.key]?.letti ?: 0; chat[s.key] = it } }
    }

    /** Gmail: titolo = mittente, testo = oggetto, testo lungo = oggetto e inizio della mail. */
    private fun arrivata(s: StatusBarNotification) { val n = s.notification; val x = n.extras; if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        fun t(k: String) = x.getCharSequence(k)?.toString()?.trim().orEmpty()
        val da = t(Notification.EXTRA_TITLE); val oggetto = t(Notification.EXTRA_TEXT); val tutto = t(Notification.EXTRA_BIG_TEXT)
        if (da.isEmpty() || oggetto.isEmpty() || segreto("$oggetto $tutto")) return
        synchronized(Messaggi) { val m = Mail(s.key, da, oggetto, tutto.removePrefix(oggetto).trim()); val prima = posta[s.key]
            m.letta = prima != null && prima.letta && prima.oggetto == m.oggetto && prima.inizio == m.inizio; posta[s.key] = m } }

    private fun pagamento(s: StatusBarNotification) { val x = s.notification.extras; fun t(k: String) = x.getCharSequence(k)?.toString().orEmpty()
        try { Wallet.segna(this, s.key, t(Notification.EXTRA_TITLE), t(Notification.EXTRA_BIG_TEXT).ifEmpty { t(Notification.EXTRA_TEXT) }, s.notification.`when`.takeIf { it > 0 } ?: s.postTime) }
        catch (e: Exception) { Log.e("Jarvis", "pagamento non segnato: ${e.javaClass.simpleName}") } }
}
