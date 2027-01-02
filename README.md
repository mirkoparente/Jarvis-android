# Jarvis per Android

### [⬇ Scarica l'app (APK, beta)](https://github.com/mirkoparente/Jarvis-android/releases/latest/download/Jarvis.apk)

Android avviserà che l'app è sconosciuta: è normale, non è sul Play Store. Al primo avvio scarica i modelli
(almeno 670 MB), meglio col Wi-Fi. [Tutte le versioni](https://github.com/mirkoparente/Jarvis-android/releases)

Un assistente vocale **in italiano che gira sul telefono**. Dici «Jarvis», anche a schermo spento, e lui mette la sveglia,
legge il calendario, prende appunti, segna le spese, legge i messaggi e risponde alle domande.

Riconoscimento vocale e intelligenza artificiale lavorano sul telefono: niente account, niente abbonamento, nessun server
dell'app. Quasi tutto funziona anche in modalità aereo.

> Progetto personale, nato per un solo telefono (POCO F8 Pro, Android 17). Su altri potrebbe servire qualche aggiustamento.

<p align="center">
  <img src="immagini/principale.png" width="32%" alt="Schermata principale con una domanda e la risposta">
  <img src="immagini/configurazione.png" width="32%" alt="Primo avvio: scelta del nome e del colore">
  <img src="immagini/impostazioni.png" width="32%" alt="Impostazioni con le frasi che si possono dire">
</p>

## Cosa puoi dirgli

Inizia con «Jarvis» (o «Sveglia Jarvis»). Funziona anche mentre il telefono suona musica dalle casse. Dalle Impostazioni si può scegliere un altro nome (Friday, Aurora, Ultron, Merlino, Optimus) e il colore; «Jarvis» sveglia comunque sempre. Dopo una risposta hai 8 secondi per replicare senza ripetere il nome.
Puoi anche scrivere, pure con l'ascolto spento.

### Sveglie, calendario, promemoria
| Dici | Fa |
|---|---|
| «Svegliami alle 7 dal lunedì al venerdì» | imposta la sveglia nell'Orologio |
| «Timer di 10 minuti» | avvia il timer |
| «Cosa ho domani?» · «Che impegni ho questa settimana?» | legge il calendario |
| «Segna dentista martedì alle 15» | crea l'evento |
| «Ricordami di chiamare Luca tra mezz'ora» | crea un promemoria con avviso |

### Note, spesa, soldi
| Dici | Fa |
|---|---|
| «Appunta che…» · «Leggimi le note di oggi» · «Cosa ho scritto sulla macchina?» | salva, legge e cerca le note |
| «Aggiungi latte e uova» · «Cosa devo comprare?» · «Ho preso il pane» | gestisce la lista della spesa |
| «Ho speso 12 euro di pranzo» · «Quanto ho speso questo mese?» | tiene il conto delle spese |
| *(paghi col telefono)* | segna da solo importo e negozio dalla notifica di Google Wallet |

Sono file normali nella cartella `Documenti/Jarvis`; le spese sono un CSV che si apre con Excel.

### Messaggi e chiamate
| Dici | Fa |
|---|---|
| «Leggimi i messaggi» · «Cosa mi ha scritto Marco?» | legge quelli non ancora aperti (WhatsApp, Telegram, SMS e altri) |
| «Leggimi le mail» · «Leggi la mail di Marco» | mittente, oggetto e inizio delle mail di Gmail ancora tra le notifiche |
| «Rispondi che arrivo» · «Rispondi a Marco che va bene» | rilegge il testo, aspetta il tuo sì e invia |
| «Scrivi a Marco che faccio tardi» | prepara il messaggio su WhatsApp: lo invii tu |
| «Chiama Marco» | chiede conferma e chiama |

### Giornata e routine
| Dici | Fa |
|---|---|
| «Buongiorno» | ora, meteo, impegni, messaggi nuovi e lista della spesa |
| «Vado a dormire» | silenzioso, volume a zero e «A che ora?» per la sveglia |
| «Stato del telefono» | batteria, temperatura e spazio, con l'animazione di accensione |

Le routine si scrivono nelle Impostazioni, una per riga: `esco = spegni la torcia; che tempo fa`

### In auto e fuori
| Dici | Fa |
|---|---|
| «Portami a casa» | avvia la navigazione |
| «Ho parcheggiato» · «Dov'è la macchina?» | ricorda il posto, dice distanza e direzione |
| *(ti colleghi al Bluetooth dell'auto)* | chiede dove andare e avvisa dei messaggi; quando scendi segna il parcheggio |

### Telefono, foto, domande
| Dici | Fa |
|---|---|
| «Metti Albachiara su YouTube» · «Metti qualcosa di Vasco» · «Pausa» | su YouTube parte da sola; Amazon Music mostra i risultati e si tocca il brano; YouTube Music e Spotify non ancora verificate. La preferita si sceglie nelle Impostazioni |
| «Apri Spotify» · «Accendi la torcia» · «Volume al 50» · «Prossima canzone» · «Metti il silenzioso» | esegue |
| «Che ore sono?» · «Quanta batteria ho?» · «Che tempo fa a Roma?» | risponde |
| «Cosa vedi?» · «Leggi qui» | apre la fotocamera e descrive lo scatto, che poi viene cancellato |
| un calcolo, un problema o «pensaci bene» | con il modello «Più intelligente» ragiona prima di rispondere: circa 16 secondi |
| qualsiasi altra domanda | risponde Gemma; su fatti e date può sbagliare |
| «No, guarda meglio» · «Di che colore è?» | continua a parlare della stessa foto |
| «Ricordati che sono allergico alle noci» · «Cosa sai di me?» · «Dimentica che…» | memoria su di te: Gemma ne tiene conto, la vedi e la correggi nelle Impostazioni |
| «Cambiamo argomento» | ricomincia il discorso da capo |
| «Chiedi al PC…» | gira la domanda al Jarvis del computer di casa (progetto a parte, facoltativo) |

## Privacy

L'app non ha un server e non raccoglie statistiche. L'audio non viene salvato e le frasi non rivolte a Jarvis si buttano.
Dal telefono esce qualcosa solo quando usi queste funzioni:

| Funzione | Cosa esce | Verso |
|---|---|---|
| Meteo, anche nel «Buongiorno» | la città | Open-Meteo |
| Navigazione e percorso fino all'auto | la destinazione | Google Maps |
| Risposte ai messaggi | il testo | l'app di messaggi |
| «Chiedi al PC» | la domanda | il tuo computer, nella rete di casa |
| Primo avvio | la richiesta dei modelli | Hugging Face |
| «Controlla aggiornamenti», solo se lo tocchi | la richiesta dell'elenco delle versioni | GitHub |
| «Metti… su YouTube» | il titolo cercato | YouTube (le altre app di musica cercano da sole) |

- La voce è la sintesi vocale di Google installata sul telefono, con le voci italiane offline. Se non ce ne sono, si usa quella
  predefinita, che potrebbe passare da internet.
- Calendario e contatti si sincronizzano come già fanno per conto loro.
- Messaggi e mail restano solo in memoria e non passano da Gemma. Jarvis cerca di saltare quelli con codici di accesso, e a telefono
  bloccato non li legge, tranne in auto (si può cambiare).
- Il filo del discorso resta solo in memoria, per 15 minuti. Quello che gli chiedi di ricordare resta salvato nell'app finché non lo cancelli.
- Chiamate, invio delle risposte e cancellazioni chiedono sempre conferma.

## Come funziona

```
microfono → c'è un suono? → Vosk: ha detto «Jarvis»? → Parakeet trascrive → parole chiave → azione
                                                                              └ non è un comando → Gemma
```

I comandi si riconoscono con regole a parole chiave, non con l'IA: sono rapidi e prevedibili. Gemma si carica solo per
le domande libere e per le foto, e si libera dopo 5 minuti.

| Pezzo | Usa |
|---|---|
| Parola di risveglio | [Vosk](https://alphacephei.com/vosk/), modello `vosk-model-small-it-0.22` |
| Da voce a testo | [Parakeet TDT 0.6B v3](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8) con [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| Domande e foto | [Gemma 4 E2B](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) con LiteRT-LM; a scelta [E4B](https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm), più intelligente e più lento (altri 3,5 GB) |
| Meteo | [Open-Meteo](https://open-meteo.com/), gratis solo per uso non commerciale |

## Che telefono serve

Android 12 o successivo e processore arm64. Il resto dipende da quanta RAM hai:

| RAM del telefono | Cosa puoi usare | RAM occupata da Jarvis | Da scaricare |
|---|---|---|---|
| 6 GB | solo i comandi: sveglie, note, spese, messaggi, chiamate… | circa 1 GB | 670 MB |
| 8 GB | anche domande libere e foto, con il modello **Veloce** (Gemma 4 E2B) | circa 3,5 GB | altri 2,5 GB |
| 12 GB o più | il modello **Più intelligente** (Gemma 4 E4B), che sbaglia meno | circa 6 GB | altri 3,5 GB |

- La RAM occupata è misurata su un POCO F8 Pro da 12 GB, memoria della scheda grafica compresa. Gli altri telefoni non sono ancora stati
  provati: le righe da 6 e 8 GB sono una stima.
- Gemma occupa memoria solo quando fai una domanda libera o una foto, e si libera dopo 5 minuti. Per il resto del tempo Jarvis resta a circa 1 GB.
- Con poca RAM, al primo avvio scegli «Solo la voce (670 MB)»: i comandi funzionano lo stesso.
- Conta anche il processore: su un telefono vecchio le risposte arrivano più lentamente.

## Installazione

**Serve:** un telefono adatto (vedi sopra) e circa 3,5 GB liberi, o 1 GB per i soli comandi.

1. Dal telefono apri la [pagina delle versioni](https://github.com/mirkoparente/Jarvis-android/releases) e, sotto «Assets» della più recente, tocca `Jarvis.apk` (129 MB).
2. Aprilo e consenti l'installazione. Android può avvisare che l'app è sconosciuta, perché non arriva dal Play Store.
3. Apri Jarvis e segui la configurazione guidata.

Per aggiornarla: Impostazioni → «Controlla aggiornamenti» (dalla 1.6), oppure scarica da qui la versione nuova e installala sopra la vecchia. Impostazioni e modelli restano.

**Al primo avvio** una configurazione guidata scarica i modelli (670 MB per la voce, 2,5 GB per Gemma, in Wi-Fi), chiede i permessi
uno alla volta spiegando a cosa servono e fa la prova finale. Si riapre dalle Impostazioni.

Se il permesso per i messaggi è grigio: Informazioni app → tre puntini → «Consenti impostazioni con limitazioni».

### Compilarla da soli

Servono JDK 17 e Android SDK 36. Due pezzi pesanti non sono nel progetto e vanno aggiunti a mano:
1. l'AAR di sherpa-onnx 2.0.4 in `app/libs/sherpa-onnx.aar`;
2. il contenuto di [`vosk-model-small-it-0.22`](https://alphacephei.com/vosk/models) in `app/src/main/assets/vosk-it`.

```bash
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Limiti

- Dopo un riavvio serve un tocco sulla notifica: Android non lascia riaccendere il microfono da soli.
- Il microfono sempre attivo consuma batteria; quanto, è ancora da misurare.
- L'Orologio accetta solo sveglie entro 24 ore: oltre, Jarvis propone un promemoria in calendario.
- I messaggi già aperti non li vede, e risponde solo a chi ti ha appena scritto.
- Wallet dipende dal testo delle notifiche di Google: se cambia, va aggiornato. Contanti e carta fisica non li vede.

**Ancora da provare dal vivo:** pagamento vero con Wallet, invio di una risposta, funzioni dell'auto e parcheggio, scatto dalla
fotocamera.

## Offrimi un caffè

Jarvis è gratuito, senza pubblicità e lo resterà. Se ti è utile, puoi [offrirmi un caffè su Ko-fi](https://ko-fi.com/jarvisandroid) ☕
Aiuta anche segnalare un problema o dire su quale telefono funziona, nelle [Issues](https://github.com/mirkoparente/Jarvis-android/issues).

## Note

Progetto amatoriale, senza legami con Marvel, Disney, Google, Meta o Xiaomi: i nomi citati appartengono ai rispettivi
proprietari. Librerie e modelli hanno ciascuno la propria licenza.

## Licenza

Codice aperto con licenza [MIT](LICENSE): puoi usarlo, modificarlo e ridistribuirlo citando l’autore.
Librerie, modelli e altri pezzi non miei sono in [CREDITI.md](CREDITI.md).
