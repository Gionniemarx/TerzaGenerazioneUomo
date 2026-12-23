# Terza Generazione Uomo

App Android per gli appuntamenti del negozio di Pino (pacchetto `it.pino.barbiere`).

App Android (Kotlin + Jetpack Compose) per gli appuntamenti di un barbiere.
Nessun database: tutti i dati sono file JSON nella memoria interna dell'app.

## Aprire il progetto

1. Android Studio (Koala o successivo) → **File › Open** → cartella `BarbierePino`.
2. Al primo avvio Android Studio scarica Gradle e le librerie (serve connessione).
   Se chiede di creare il Gradle wrapper, accetta.
3. Collega il telefono con il debug USB attivo e premi **Run**.

I test della logica (slot, festivi, chiusure, backup) sono in `app/src/test`:
tasto destro su `LogicaTest` / `BackupTest` → **Run**.

## Versione di produzione

```powershell
.\gradlew :app:assembleRelease
```

APK in `app/build/outputs/apk/release/app-release.apk`: codice ottimizzato e ridotto con R8
(regole in `app/proguard-rules.pro`), non debuggabile, firmato con la chiave dedicata
(la stessa della versione di sviluppo, quindi si installa sopra senza perdere i dati).
Prima di ogni nuova versione aumentare `versionCode` (e `versionName`) in `app/build.gradle.kts`.
Gradle 8.9 richiede JDK 17 o 21 (non 25): da riga di comando impostare `JAVA_HOME`.

## Struttura

```
model/      Modelli.kt               classi dei file JSON
domain/     SlotCalculator.kt        orari liberi: mani di Pino + poltrone + fasce
            CalendarioLavorativo.kt  ferie/orari speciali > festivi > settimana tipo
            Festivi.kt               festività italiane, Pasqua calcolata
            Orari.kt                 conversioni "09:30" <-> minuti
            Rubrica.kt               confronto numeri (+39, spazi) e contatti della rubrica
            ConfigPredefinita.kt     servizi e orari del primo avvio
data/       RubricaTelefono.kt       lettura contatti (READ_CONTACTS, chiesto al primo uso)
            ArchivioFile.kt          lettura/scrittura atomica dei JSON
            Repository.kt            unico punto di accesso ai dati
data/backup/CopiaZip.kt              esporta/importa lo zip di tutti i dati (logica testabile)
            ImpostazioniBackup.kt    data dell'ultima copia manuale (SharedPreferences)
ui/         SchermataPrenota.kt      servizio → giorno → orario → cliente
            SchermataAgenda.kt       appuntamenti del giorno
            SchermataClienti.kt      anagrafica, chiamata, WhatsApp, storico
            SchermataAdmin.kt        servizi, postazioni, orari, chiusure, backup
            SchermataBackup.kt       benvenuto (importa copia) e scheda Admin › Backup
res/xml/    regole_backup.xml, regole_estrazione.xml   cosa salva il backup automatico di Android
            percorsi_condivisi.xml   FileProvider per condividere lo zip
```

## File sul telefono

In `/data/data/it.pino.barbiere/files/barbiere/`:

```
config.json             servizi (con fasi lavoro/posa), postazioni, settimana tipo
chiusure.json           santo patrono, ferie, chiusure e orari speciali
clienti.json            anagrafica (con indice delle date per lo storico)
giorni/AAAA/MM/AAAA-MM-GG.json
```

## Backup

Il telefono resta l'unica fonte di verità. Nessun server, nessun progetto Google Cloud,
nessuna connessione a internet usata dall'app. Due livelli:

### 1. Backup automatico di Android

`allowBackup="true"` con regole in `res/xml/regole_backup.xml` (Android 8-11) e
`res/xml/regole_estrazione.xml` (Android 12+): si salva **solo** la cartella `files/barbiere/`
(niente preferenze del telefono).
- Android la copia nell'account Google del telefono circa una volta al giorno
  (di solito di notte, in carica e con il Wi-Fi), se in *Impostazioni › Google › Backup*
  il backup è attivo. Limite 25 MB: i dati sono pochi MB anche dopo anni.
- Su un telefono nuovo, con lo stesso account Google, reinstallando l'app i dati tornano
  da soli **prima** del primo avvio (quindi non compare la schermata di benvenuto).
  Vale anche per il trasferimento dati da vecchio a nuovo telefono.
- `AgenteBackup` (registrato nel manifest con `fullBackupOnly="true"`, quindi resta il backup
  automatico standard) annota data e ora di ogni backup e ripristino in `noBackupFilesDir`;
  Admin › Backup mostra "Ultimo backup automatico" (in rosso dopo 3 giorni) e l'eventuale
  "Dati recuperati dal backup Google". Nelle impostazioni di Google One i dati dell'app
  sono nella voce **Altri dati del dispositivo**, che deve essere attiva.
- Prova sull'emulatore:
  ```
  adb shell bmgr enable true
  adb shell bmgr transport com.android.localtransport/.LocalTransport
  adb shell bmgr backupnow it.pino.barbiere
  adb uninstall it.pino.barbiere && adb install app-release.apk   # i dati tornano
  ```

### 2. Copia manuale (zip)

**Admin › Backup**:
- *Crea copia e invia*: crea `TerzaGenerazioneUomo-copia-AAAA-MM-GG.zip` (stessa struttura della
  cartella dati) e apre la condivisione di Android (WhatsApp, Gmail, Drive, Bluetooth…).
- *Salva copia in un file*: lo salva dove si sceglie (Download, Drive…).
- *Importa una copia*: sostituisce tutti i dati con quelli di uno zip, dopo conferma;
  i dati sostituiti restano in `files/barbiere_prima_del_ripristino/` fino all'importazione
  successiva. Lo stesso pulsante c'è nella schermata di primo avvio.
- L'importazione accetta solo file `.json` con percorsi semplici (niente `..`, percorsi
  assoluti o nomi nascosti), al massimo 100 MB, e rifiuta gli zip senza `config.json`.
- La scheda mostra la data dell'ultima copia, in rosso dopo 7 giorni.

### Chiave di firma dedicata

L'app è firmata (debug e release) con `firma/barbiere-pino.jks`; alias e password sono in
`keystore.properties`. Entrambi sono esclusi da git: **conservane una copia sicura**
(chiavetta + cloud personale). Android installa un aggiornamento solo se è firmato con la
stessa chiave: se la chiave va persa, la nuova APK si installa solo dopo aver disinstallato
la vecchia (i dati si recuperano con l'importazione di una copia zip).

Nota: il 4 ottobre (San Francesco) è inserito come festivo nazionale dal 2026;
verificare in caso di modifiche normative.
