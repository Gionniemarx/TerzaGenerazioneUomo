package it.pino.barbiere.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import it.pino.barbiere.BarbiereApp
import it.pino.barbiere.data.backup.AgenteBackup
import it.pino.barbiere.data.backup.CopiaZip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Dopo quanti giorni senza copia manuale l'app lo fa notare. */
private const val GIORNI_PROMEMORIA = 7

private fun Context.app() = applicationContext as BarbiereApp

/** Tipi con cui gli zip arrivano dalle varie app (Drive, WhatsApp, file manager…). */
private val TIPI_ZIP = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

// ---------------- Operazioni ----------------

/** Estrae la copia scelta e sostituisce i dati del telefono; restituisce quanti file conteneva. */
private suspend fun importaCopia(app: BarbiereApp, uri: Uri): Int {
    val cartella = File(app.filesDir, "barbiere_ripristino")
    val estratti = withContext(Dispatchers.IO) {
        val ingresso = app.contentResolver.openInputStream(uri) ?: throw IOException("Impossibile aprire il file")
        ingresso.use { CopiaZip.estrai(it, cartella) }
    }
    // Appena i dati sono sostituiti la schermata di benvenuto sparisce e il suo scope viene
    // annullato: lo scambio delle cartelle deve arrivare comunque fino in fondo.
    withContext(NonCancellable) { app.repository.sostituisciDati(cartella) }
    return estratti
}

/** Crea lo zip nella cache e restituisce l'indirizzo da passare a WhatsApp, email, Drive… */
private suspend fun creaCopiaDaCondividere(app: BarbiereApp): Uri = withContext(Dispatchers.IO) {
    val cartella = File(app.cacheDir, "copie").apply { deleteRecursively(); mkdirs() }
    val file = File(cartella, CopiaZip.nomeFile())
    file.outputStream().use { CopiaZip.crea(app.archivio, it) }
    FileProvider.getUriForFile(app, "${app.packageName}.copie", file)
}

private suspend fun salvaCopiaIn(app: BarbiereApp, uri: Uri): Int = withContext(Dispatchers.IO) {
    val uscita = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Impossibile scrivere il file")
    uscita.use { CopiaZip.crea(app.archivio, it) }
}

/** Impostazioni del backup Google del telefono; se il produttore le ha spostate, le impostazioni generali. */
private fun apriImpostazioniBackup(context: Context) {
    val tentativi = listOf(
        Intent().setComponent(ComponentName("com.google.android.gms", "com.google.android.gms.backup.component.BackupSettingsActivity")),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in tentativi) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
            // prova il successivo
        } catch (e: SecurityException) {
            // prova il successivo
        }
    }
}

/**
 * Scelta di un file zip e importazione, con indicatore e messaggio d'errore leggibile.
 * Restituisce (avvia, inCorso, errore).
 */
@Composable
private fun rememberImportazione(onFatto: (Int) -> Unit): Triple<() -> Unit, Boolean, String?> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inCorso by remember { mutableStateOf(false) }
    var errore by remember { mutableStateOf<String?>(null) }
    val sceltaFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            inCorso = true
            errore = null
            try {
                onFatto(importaCopia(context.app(), uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errore = e.message ?: "Importazione non riuscita"
            } finally {
                inCorso = false
            }
        }
    }
    return Triple({ sceltaFile.launch(TIPI_ZIP) }, inCorso, errore)
}

// ---------------- Primo avvio ----------------

/** Telefono nuovo senza dati: importare una copia oppure partire con la configurazione predefinita. */
@Composable
fun SchermataBenvenuto() {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val (importa, inCorso, errore) = rememberImportazione { }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Terza Generazione Uomo", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "Se usavi già l'app su un altro telefono e hai una copia dei dati (file .zip), " +
                "importala per ritrovare appuntamenti, clienti e impostazioni.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        if (inCorso) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Importo la copia…")
        } else {
            Button(onClick = importa, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Importa una copia (.zip)", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { scope.launch { repo.iniziaDaZero() } },
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("Inizia da zero", style = MaterialTheme.typography.titleMedium) }
        }
        errore?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
    }
}

// ---------------- Admin › Backup ----------------

/** Dopo quanti giorni senza backup automatico l'app avvisa (di norma ne passa uno). */
private const val GIORNI_SENZA_BACKUP = 3

private val formatoDataOra = DateTimeFormatter.ofPattern("dd/MM/yyyy 'alle' HH:mm")

/** "oggi alle 03:12", "ieri alle 02:40" oppure "28/11/2026 alle 03:05". */
private fun descriviMomento(millis: Long): String {
    val momento = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val ora = momento.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
    return when (ChronoUnit.DAYS.between(momento.toLocalDate(), LocalDate.now())) {
        0L -> "oggi alle $ora"
        1L -> "ieri alle $ora"
        else -> momento.format(formatoDataOra)
    }
}

/**
 * Quando Android ha fatto l'ultimo backup automatico (lo annota AgenteBackup).
 * Si rilegge ogni volta che si apre la scheda: il backup avviene mentre l'app è chiusa.
 */
@Composable
private fun StatoBackupAutomatico() {
    val context = LocalContext.current
    val ultimo = remember { AgenteBackup.ultimoBackup(context) }
    val ripristino = remember { AgenteBackup.ultimoRipristino(context) }
    val quota = remember { AgenteBackup.quotaSuperataDopoUltimoBackup(context) }
    val giorni = if (ultimo == 0L) null else ChronoUnit.DAYS.between(
        Instant.ofEpochMilli(ultimo).atZone(ZoneId.systemDefault()).toLocalDate(), LocalDate.now(),
    )
    val inRitardo = giorni == null || giorni >= GIORNI_SENZA_BACKUP

    Text(
        if (ultimo == 0L) "Ultimo backup automatico: non ancora eseguito"
        else "Ultimo backup automatico: ${descriviMomento(ultimo)}",
        style = MaterialTheme.typography.titleSmall,
        color = if (inRitardo) MaterialTheme.colorScheme.error else VerdeLibero,
    )
    when {
        quota -> Text(
            "Google ha rifiutato l'ultimo backup: i dati superano il limite. Fai una copia manuale.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
        ultimo == 0L -> Text(
            "Di solito parte entro un giorno dall'installazione, di notte con il telefono in carica " +
                "e il Wi-Fi. Se non arriva, controlla che il backup Google sia attivo.",
            style = MaterialTheme.typography.bodySmall,
        )
        inRitardo -> Text(
            "Da $giorni giorni nessun backup: controlla che il backup Google sia attivo " +
                "e che il telefono stia in carica con il Wi-Fi di notte.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
    }
    if (ripristino > 0L) {
        Text(
            "Dati recuperati dal backup Google: ${descriviMomento(ripristino)}",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun AdminBackup() {
    val context = LocalContext.current
    val app = context.app()
    val scope = rememberCoroutineScope()
    val ultimaCopia by app.impostazioniBackup.ultimaCopia.collectAsState()
    var chiediImportazione by remember { mutableStateOf(false) }
    var inPreparazione by remember { mutableStateOf(false) }

    fun avviso(testo: String) = Toast.makeText(context, testo, Toast.LENGTH_LONG).show()

    val salvaFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            try {
                val n = salvaCopiaIn(app, uri)
                app.impostazioniBackup.copiaFatta()
                avviso("Copia salvata: $n file")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                avviso("Copia non riuscita: ${e.message}")
            }
        }
    }
    val (importa, importazioneInCorso, erroreImportazione) = rememberImportazione { n ->
        avviso("Copia importata: $n file")
    }

    // ---- A. backup automatico di Android
    TitoloSezione("Backup automatico")
    Text(
        "Android salva da solo una copia dei dati nell'account Google del telefono, circa una volta " +
            "al giorno (di solito di notte, in carica e con il Wi-Fi). Se cambi telefono, accedi con lo " +
            "stesso account Google e reinstalla l'app: i dati tornano da soli.",
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "Controlla che sia attivo in Impostazioni › Google › Backup (\"Backup di Google One\").",
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(8.dp))
    Spacer(Modifier.height(8.dp))
    StatoBackupAutomatico()
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = { apriImpostazioniBackup(context) }, modifier = Modifier.fillMaxWidth()) {
        Text("Apri impostazioni di backup")
    }

    // ---- C. copia manuale
    TitoloSezione("Copia manuale")
    Text("Un file .zip con tutti i dati, da tenere dove vuoi: WhatsApp, email, Google Drive, PC.")
    Spacer(Modifier.height(8.dp))
    val giorni = if (ultimaCopia == 0L) null else ChronoUnit.DAYS.between(
        Instant.ofEpochMilli(ultimaCopia).atZone(ZoneId.systemDefault()).toLocalDate(), LocalDate.now(),
    )
    Text(
        when (giorni) {
            null -> "Ultima copia: mai"
            0L -> "Ultima copia: oggi"
            1L -> "Ultima copia: ieri"
            else -> "Ultima copia: " + Instant.ofEpochMilli(ultimaCopia).atZone(ZoneId.systemDefault())
                .format(formatoData) + " ($giorni giorni fa)"
        },
        color = if (giorni == null || giorni >= GIORNI_PROMEMORIA) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurface,
    )
    if (giorni == null || giorni >= GIORNI_PROMEMORIA) {
        Text("Consiglio: fai una copia ogni settimana.", style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(12.dp))
    if (inPreparazione) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text("Preparo la copia…")
        }
    } else {
        Button(
            onClick = {
                scope.launch {
                    inPreparazione = true
                    try {
                        val uri = creaCopiaDaCondividere(app)
                        val invio = Intent(Intent.ACTION_SEND)
                            .setType("application/zip")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .putExtra(Intent.EXTRA_SUBJECT, "Copia Terza Generazione Uomo del ${LocalDate.now().format(formatoData)}")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(Intent.createChooser(invio, "Invia la copia a…"))
                        app.impostazioniBackup.copiaFatta()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        avviso("Copia non riuscita: ${e.message}")
                    } finally {
                        inPreparazione = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Crea copia e invia") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { salvaFile.launch(CopiaZip.nomeFile()) }, modifier = Modifier.fillMaxWidth()) {
            Text("Salva copia in un file")
        }
    }

    // ---- ripristino da copia
    TitoloSezione("Ripristino")
    Text("Sostituisce tutti i dati di questo telefono con quelli di una copia (.zip).")
    Spacer(Modifier.height(8.dp))
    if (importazioneInCorso) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text("Importo la copia…")
        }
    } else {
        OutlinedButton(onClick = { chiediImportazione = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Importa una copia")
        }
    }
    erroreImportazione?.let { Text(it, color = MaterialTheme.colorScheme.error) }

    if (chiediImportazione) {
        DialogoConferma(
            titolo = "Importare una copia?",
            messaggio = "Appuntamenti, clienti e impostazioni di questo telefono verranno sostituiti " +
                "con quelli della copia che sceglierai. Se non sei sicuro, fai prima una copia dei dati attuali.",
            azione = "Scegli il file",
            onOk = {
                chiediImportazione = false
                importa()
            },
            onAnnulla = { chiediImportazione = false },
        )
    }
}
