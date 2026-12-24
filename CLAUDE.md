# Progetto: Terza Generazione Uomo – app Android per appuntamenti

Il nome visibile dell'app è **Terza Generazione Uomo** (il negozio di Pino). Il pacchetto
resta `it.pino.barbiere` e le classi restano invariate: cambiare il pacchetto renderebbe
la nuova versione un'app diversa (niente aggiornamento sopra la vecchia, niente backup).

Questo file riassume requisiti e decisioni già prese. Leggilo prima di scrivere codice
e rispetta le scelte qui sotto senza riproporle, salvo che io chieda di cambiarle.
Rispondi sempre in italiano.

## Contesto

- Pino è un barbiere per uomo e lavora **da solo**. Il negozio ha **2 postazioni** (poltrone).
- L'app è installata su **un solo telefono Android** (quello di Pino).
- Uso tipico: un cliente telefona, Pino risponde, sceglie servizio e giorno, vede gli
  orari liberi e prenota mentre è ancora al telefono. Deve essere rapidissima e con
  pulsanti grandi.

## Vincoli tecnici (decisi)

- **Kotlin + Jetpack Compose (Material 3)**, minSdk 26, compileSdk 34.
- **Nessun database**: solo file JSON nella memoria interna (`filesDir/barbiere/`),
  letti/scritti con kotlinx.serialization.
- Ogni scrittura è **atomica**: file `.tmp` + `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`.
- Telefono unico = **unica fonte di verità**: niente server, niente sincronizzazione,
  niente merge. Il backup è solo una copia (vedi sezione Backup). Deciso il 01/12/2026:
  **niente Google Drive / Google Cloud** (configurazione OAuth troppo complicata per Pino).
- Nomi di classi, funzioni e variabili **in italiano**, coerenti con il codice esistente.

## Struttura dei file dati

```
config.json             servizi, postazioni, settimana tipo, granularità (15 min)
chiusure.json           santo patrono + eccezioni (ferie, chiusure, orari speciali)
clienti.json            anagrafica; ogni cliente ha l'indice dateAppuntamenti
giorni/AAAA/MM/AAAA-MM-GG.json   appuntamenti del giorno (creato solo se serve)
```

Circa 250 file giornalieri l'anno. Lettura di un giorno: pochi millisecondi.
Config, chiusure e clienti stanno in memoria (StateFlow) dopo il caricamento.

## Modello dei servizi

- Ogni servizio è una sequenza di **fasi**: `{ minuti, attiva }`.
  - attiva = Pino lavora; passiva = cliente in posa, Pino libero.
  - Esempio colore: 15' attiva, 30' posa, 15' attiva.
- All'atto della prenotazione le fasi vengono **copiate nell'appuntamento**, così
  modifiche successive al servizio non alterano gli appuntamenti già presi.
- Servizi predefiniti: Taglio 30', Barba 15', Taglio e barba 45', Colore (15+30+15),
  Shampoo e taglio 45'.
- I servizi si **disattivano**, non si cancellano. Ogni servizio ha un'icona (`icona`, vuota =
  indovinata dal nome); i servizi predefiniti mancanti vengono aggiunti all'avvio (per id).

## Regole di disponibilità (SlotCalculator)

Griglia a passi di 15 minuti. Un servizio può iniziare all'orario T se:
1. le sue fasi attive non si sovrappongono a fasi attive di altri appuntamenti;
2. in ogni minuto i clienti presenti (in lavorazione o in posa) sono meno delle
   postazioni attive;
3. inizia e finisce **dentro la stessa fascia** di apertura (niente lavoro in pausa pranzo).

Gli orari si scrivono anche senza due punti (la tastiera numerica non li ha): `Orari.daDigitato`
capisce 1250, 950, 12.50, 9 (= 09:00); le fasce in Admin accettano anche 9-13, 16-20.

Per oggi si escludono gli orari già passati. È possibile **forzare** un orario
("Prenota comunque") dopo aver mostrato i problemi; l'appuntamento ha `forzato = true`.

## Calendario lavorativo

Priorità: eccezione (ferie / chiusura / orario speciale) > festivo > settimana tipo.
- Settimana tipo: martedì–sabato 09:00–13:00 e 16:00–20:00; lunedì e domenica chiusi.
- Festivi nazionali italiani calcolati in automatico (Pasqua con algoritmo di Meeus,
  Pasquetta, 4 ottobre dal 2026) + santo patrono configurabile.
- Se Pino aggiunge una chiusura con appuntamenti già presi, l'app elenca i clienti
  da avvisare.

## Funzioni presenti (scheletro già scritto)

- **Prenota**: servizio (riquadri con icona) → giorno (giorni chiusi non selezionabili) →
  tutti gli orari **in elenco** divisi per fascia (Mattina/Pomeriggio): verdi liberi, rossi occupati,
  a destra **un unico riquadro per appuntamento** alto quanto la sua durata (icona e colore del
  servizio, nome che va a capo, posa più chiara), affiancati se i clienti sono insieme
  (`domain/Blocchi.kt`, testato in `BlocchiTest`); toccando un riquadro: dettagli, Chiama, WhatsApp
  (toccando un rosso si vede chi è prenotato e si può forzare), grigi se già passati →
  ricerca cliente (anche rubrica) o creazione al volo → salva.
- **Adesso** (barra in basso, icona orologio): in base all'ora del telefono mostra al centro, in grande,
  il cliente in negozio (due riquadri più compatti se sono due insieme; fase in corso: lavorazione/posa,
  Chiama, WhatsApp), sopra il precedente e sotto il successivo ("tra 10 minuti"); se non c'è nessuno
  "Nessun cliente". Si aggiorna ogni 20 secondi. Logica in `domain/Adesso.kt`, testata in `AdessoTest`.
- **Agenda**: pagine a scorrimento orizzontale (un giorno per pagina, giorno grande in alto,
  pulsante Oggi), divisa in Mattina/Pomeriggio/Fuori orario; colore del servizio, pose evidenziate,
  chiamata cliente, eliminazione.
- **Rubrica**: la ricerca cliente (Prenota e Clienti) mostra anche i contatti del telefono
  non ancora clienti (READ_CONTACTS chiesto al primo uso); un contatto diventa cliente
  solo quando viene scelto e salvato. Numeri confrontati ignorando +39/spazi.
- **Clienti**: ricerca, scheda con note, storico (legge solo i giorni dell'indice),
  chiamata, WhatsApp (`wa.me`, prefisso 39 aggiunto ai cellulari italiani).
- **Admin**: servizi con fasi, postazioni, settimana tipo, patrono, eccezioni, promemoria.
- **Promemoria ai clienti** (Admin › Promemoria, `config.promemoria`): due invii al giorno con orari
  configurabili (predefiniti 08:30 e 15:30); quello della mattina avvisa gli appuntamenti prima delle 13,
  quello del pomeriggio gli altri. Si salta chi arriva entro N minuti dall'invio (predefinito 30), chi non
  ha un cellulare e i giorni chiusi. Canali: SMS automatico, SMS con conferma, WhatsApp in sequenza
  (WhatsApp non permette l'invio automatico: una chat alla volta, al ritorno nell'app si apre la successiva).
  `Appuntamento.promemoriaInviato` evita doppi invii. Logica in `domain/Promemoria.kt` (`PromemoriaTest`),
  allarme/SMS/notifiche in `promemoria/`, schermata `ui/SchermataPromemoria.kt` (aperta dalla notifica,
  dall'Agenda di oggi e da Admin). L'allarme si riprogramma a ogni cambio di config/chiusure, al riavvio
  e dopo un aggiornamento.
- **Abilitazione** (deciso il 23/12/2026): all'avvio l'app si blocca finché non si sceglie, con il selettore
  di account di Android (`AccountManager.newChooseAccountIntent`, niente Google Cloud/OAuth), un account
  Google abilitato. Liste di **impronte** SHA-256 (`"terza-generazione-uomo:" + email minuscola`), mai le email:
  `Abilitazione.INTERNI` nell'app (gestore, vale anche offline) + lista online nel Gist secret di Gionniemarx
  (un solo file, letto con il link `/raw` senza nome del file), letta **solo all'attivazione** (unico uso di INTERNET). Attivazione
  in SharedPreferences (fuori dal backup: su un telefono nuovo si riattiva); a ogni avvio si controlla che
  l'account sia ancora sul telefono. Nessuna revoca a distanza di chi è già attivo. "Chiedi accesso" apre una
  mail a gionniemarx@gmail.com. Impronte nuove con `strumenti/impronta-email.ps1` oppure da **Admin › Accessi**, scheda visibile solo se
  l'app è attivata con gionniemarx@gmail.com (`Abilitazione.gestore`): aggiunge/toglie righe nel Gist via API GitHub
  (OkHttp, `data/ListaOnline.kt`) con un token "gist" incollato dal gestore sul suo telefono (SharedPreferences
  "accessi", mai nell'APK). Nel Gist solo impronta + nome dopo il #. Logica in
  `domain/Abilitazione.kt` (`AbilitazioneTest`), Android in `data/GestoreAbilitazione.kt`, `ui/SchermataAbilitazione.kt`.
- Test JUnit della logica in `app/src/test/.../LogicaTest.kt`.

Struttura del codice: `model/`, `domain/` (logica pura, testabile), `data/`
(`ArchivioFile`, `Repository`), `ui/` (schermate Compose).

## Backup (backup automatico Android + copia zip manuale)

Codice in `data/backup/CopiaZip.kt` (logica pura, testata in `BackupTest`) e `ui/SchermataBackup.kt`.
- **Backup automatico di Android**: `allowBackup="true"`, regole in `res/xml/regole_backup.xml`
  e `regole_estrazione.xml` che includono solo `files/barbiere/`. Circa una volta al giorno
  nell'account Google del telefono; su un telefono nuovo i dati tornano da soli all'installazione.
- **Copia manuale**: Admin › Backup › "Crea copia e invia" (zip via condivisione Android),
  "Salva copia in un file", "Importa una copia" (anche al primo avvio). L'importazione
  sostituisce tutto; i dati precedenti restano in `files/barbiere_prima_del_ripristino/`.
- Data dell'ultima copia in SharedPreferences (in rosso dopo 7 giorni).
- `data/backup/AgenteBackup.kt` (manifest: `backupAgent` + `fullBackupOnly="true"`) lascia fare
  il backup automatico standard e annota in `noBackupFilesDir` quando è avvenuto (e i ripristini):
  Admin › Backup mostra "Ultimo backup automatico: …" (rosso dopo 3 giorni).
  Nelle impostazioni Google One i dati dell'app rientrano in "Altri dati del dispositivo".
- La vecchia coda `da_sincronizzare.json` viene cancellata all'avvio se presente.

Idee per dopo: modifica/spostamento di un appuntamento, statistiche mensili, riconoscimento del numero chiamante (permessi speciali,
opzionale).
