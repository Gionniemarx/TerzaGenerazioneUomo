package it.pino.barbiere.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.domain.Promemoria
import it.pino.barbiere.domain.Turno
import it.pino.barbiere.model.CanalePromemoria
import it.pino.barbiere.promemoria.InvioPromemoria
import it.pino.barbiere.promemoria.VocePromemoria
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/**
 * Elenco dei clienti da avvisare oggi per un turno (Mattina / Pomeriggio), con l'invio:
 * SMS tutti insieme, oppure WhatsApp in sequenza (si apre una chat, Pino preme Invia e torna
 * indietro: l'app segna il cliente come avvisato e apre il successivo).
 */
@Composable
fun SchermataPromemoria(turnoIniziale: Turno?) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by repo.config.collectAsState()
    val versione by repo.versioneAgenda.collectAsState()
    val imp = config.promemoria
    val oggi = remember { LocalDate.now() }
    val adesso = LocalTime.now().let { it.hour * 60 + it.minute }

    var turno by remember(turnoIniziale) { mutableStateOf(turnoIniziale ?: Promemoria.turnoCorrente(adesso)) }
    var voci by remember { mutableStateOf<List<VocePromemoria>>(emptyList()) }
    var inviati by remember { mutableStateOf<List<VocePromemoria>>(emptyList()) }
    // sequenza WhatsApp: id dell'appuntamento la cui chat è aperta adesso
    var inSequenza by remember { mutableStateOf(false) }
    var chatAperta by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(turno, versione, imp) {
        // riferimento: l'orario dell'invio, o adesso se è già passato
        val riferimento = maxOf(Promemoria.oraInvio(imp, turno), adesso)
        voci = InvioPromemoria.elenco(repo, oggi, turno, riferimento)
        inviati = repo.giorno(oggi).appuntamenti
            .filter { it.promemoriaInviato && Promemoria.turnoDi(it) == turno }
            .sortedBy { Orari.minuti(it.ora) }
            .map { InvioPromemoria.voce(repo, imp, it) }
    }

    fun apriProssima() {
        val prossima = voci.firstOrNull { it.cellulare != null && it.appuntamento.id != chatAperta }
        if (prossima == null) {
            inSequenza = false
            chatAperta = null
            Toast.makeText(context, "Promemoria inviati", Toast.LENGTH_SHORT).show()
            return
        }
        chatAperta = prossima.appuntamento.id
        if (!InvioPromemoria.apriWhatsApp(context, prossima.cellulare!!, prossima.testo)) {
            inSequenza = false
            chatAperta = null
            Toast.makeText(context, "WhatsApp non è installato", Toast.LENGTH_SHORT).show()
        }
    }

    // ritorno da WhatsApp: il cliente della chat aperta è avvisato, si passa al successivo
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val osservatore = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                val id = chatAperta ?: return@LifecycleEventObserver
                scope.launch {
                    repo.segnaPromemoriaInviato(oggi, listOf(id))
                    voci = voci.filter { it.appuntamento.id != id }
                    if (inSequenza) apriProssima() else chatAperta = null
                }
            }
        }
        ciclo.lifecycle.addObserver(osservatore)
        onDispose { ciclo.lifecycle.removeObserver(osservatore) }
    }

    val permessoSms = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concesso ->
        if (!concesso) Toast.makeText(context, "Senza permesso gli SMS non partono", Toast.LENGTH_LONG).show()
    }

    val conCellulare = voci.filter { it.cellulare != null }
    val whatsapp = imp.canale == CanalePromemoria.WHATSAPP

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().padding(16.dp),
    ) {
        item {
            Text("Promemoria di oggi", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (!imp.attivo) {
                Text("I promemoria sono spenti (Admin › Promemoria).", color = MaterialTheme.colorScheme.error)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Turno.entries.forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = turno == t,
                        onClick = { turno = t; inSequenza = false; chatAperta = null },
                        shape = SegmentedButtonDefaults.itemShape(i, Turno.entries.size),
                    ) { Text(t.etichetta) }
                }
            }
        }
        if (voci.isEmpty()) {
            item { Text("Nessun cliente da avvisare.", style = MaterialTheme.typography.titleMedium) }
        } else {
            item {
                Button(
                    enabled = conCellulare.isNotEmpty(),
                    onClick = {
                        if (whatsapp) {
                            inSequenza = true
                            chatAperta = null
                            apriProssima()
                        } else if (!InvioPromemoria.puoInviareSms(context)) {
                            permessoSms.launch(Manifest.permission.SEND_SMS)
                        } else {
                            scope.launch {
                                val n = InvioPromemoria.inviaTuttiSms(context, repo, oggi, conCellulare)
                                Toast.makeText(context, "Inviati $n SMS", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                ) {
                    Text(
                        if (whatsapp) "Invia su WhatsApp (${conCellulare.size})" else "Invia ${conCellulare.size} SMS",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                if (whatsapp) {
                    Text(
                        "Si apre una chat alla volta: premi Invia in WhatsApp e torna indietro, si apre la successiva.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            items(voci, key = { it.appuntamento.id }) { v -> RigaPromemoria(v, inviato = false) {
                scope.launch {
                    repo.segnaPromemoriaInviato(oggi, listOf(v.appuntamento.id))
                }
            } }
        }
        if (inviati.isNotEmpty()) {
            item { TitoloSezione("Già avvisati") }
            items(inviati, key = { "i" + it.appuntamento.id }) { v -> RigaPromemoria(v, inviato = true, onSegna = null) }
        }
    }
}

@Composable
private fun RigaPromemoria(v: VocePromemoria, inviato: Boolean, onSegna: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${v.appuntamento.ora}  ${v.cliente?.nomeCompleto ?: "Cliente eliminato"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (v.cellulare == null || inviato) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    when {
                        inviato -> "✓ avvisato"
                        v.cellulare == null -> "nessun cellulare: si salta"
                        else -> v.appuntamento.nomeServizio
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (v.cellulare == null && !inviato) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onSegna != null && v.cellulare != null) {
                TextButton(onClick = onSegna) { Text("Segna avvisato") }
            }
        }
    }
}

/** Pulsante "Promemoria" (Agenda di oggi): apre la schermata dei promemoria. */
@Composable
fun PulsantePromemoria(onApri: () -> Unit) {
    OutlinedButton(onClick = onApri, modifier = Modifier.padding(top = 4.dp)) { Text("Promemoria clienti") }
}

/** Chiede alla navigazione di aprire la schermata dei promemoria. */
fun apriPromemoria(context: android.content.Context, turno: Turno? = null) {
    (context.applicationContext as it.pino.barbiere.BarbiereApp).apertura.value = InvioPromemoria.APRI_PROMEMORIA to turno
}
