package it.pino.barbiere.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.pino.barbiere.domain.Adesso
import it.pino.barbiere.domain.IconeServizi
import it.pino.barbiere.domain.InCorso
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Appuntamento
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Chi c'è in negozio in questo momento, calcolato dall'ora del telefono:
 * sopra il cliente precedente, al centro quello corrente (scritta grande), sotto il successivo.
 * Si aggiorna da sola ogni 20 secondi.
 */
@Composable
fun SchermataAdesso() {
    val repo = LocalRepository.current
    val versione by repo.versioneAgenda.collectAsState()
    var ora by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            ora = LocalDateTime.now()
        }
    }
    val oggi = ora.toLocalDate()
    val minuti = ora.hour * 60 + ora.minute
    var appuntamenti by remember { mutableStateOf<List<Appuntamento>?>(null) }
    LaunchedEffect(oggi, versione) { appuntamenti = repo.giorno(oggi).appuntamenti }
    val situazione = remember(appuntamenti, minuti) { appuntamenti?.let { Adesso.situazione(it, minuti) } }
    val stato = remember(oggi) { repo.statoGiorno(oggi) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            oggi.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN))
                .replaceFirstChar { it.titlecase(Locale.ITALIAN) } + " · ore ${Orari.testo(minuti)}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (situazione == null) return@Column

        RiquadroVicino("Prima", situazione.precedente, minuti)

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("ADESSO", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
            if (situazione.correnti.isEmpty()) {
                Text(
                    "Nessun cliente",
                    style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                val prossimo = situazione.successivo
                Text(
                    when {
                        !stato.aperto && appuntamenti.isNullOrEmpty() -> stato.motivo ?: "Oggi il negozio è chiuso"
                        prossimo != null -> "Il prossimo arriva ${traQuanto(Orari.minuti(prossimo.ora) - minuti)}"
                        else -> "Nessun altro appuntamento oggi"
                    },
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                situazione.correnti.forEach { ClienteCorrente(it, grande = situazione.correnti.size == 1) }
            }
        }

        RiquadroVicino("Dopo", situazione.successivo, minuti)
    }
}

/** Il cliente corrente: nome grande, servizio, fase in corso e pulsanti per contattarlo. */
@Composable
private fun ClienteCorrente(corrente: InCorso, grande: Boolean) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val config by repo.config.collectAsState()
    val app = corrente.appuntamento
    val cliente = repo.cliente(app.clienteId)
    val servizio = config.servizi.firstOrNull { it.id == app.servizioId }
    val icona = servizio?.let { IconeServizi.per(it) } ?: IconeServizi.indovina(app.nomeServizio)
    val colore = coloreDa(servizio?.colore ?: "#2E4A3F")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colore.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surface),
        border = BorderStroke(2.dp, colore),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val telefono = cliente?.telefono?.takeIf { it.isNotBlank() }
        // due clienti insieme: riquadri più bassi, telefono come icona a destra, così entrano entrambi
        Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = if (grande) 24.dp else 12.dp),
        ) {
            Text(
                cliente?.nomeCompleto ?: "Cliente eliminato",
                style = if (grande) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icona.disegno()), contentDescription = null, tint = colore,
                    modifier = Modifier.size(if (grande) 32.dp else 26.dp))
                Spacer(Modifier.width(8.dp))
                Text("${app.nomeServizio} · ${descriviOrario(app).first}",
                    style = if (grande) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(if (grande) 6.dp else 2.dp))
            Text(
                if (corrente.inPosa) "In posa fino alle ${Orari.testo(corrente.fineFase)}"
                else if (corrente.fineFase < corrente.fine) "In lavorazione fino alle ${Orari.testo(corrente.fineFase)}"
                else "Finisce alle ${Orari.testo(corrente.fine)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (corrente.inPosa) MaterialTheme.colorScheme.onSurfaceVariant else colore,
            )
            if (app.note.isNotBlank()) {
                Text(app.note, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp))
            }
            if (grande && telefono != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                    Button(onClick = { chiama(context, telefono) }) { Text("Chiama") }
                    OutlinedButton(onClick = { apriWhatsApp(context, telefono) }) { Text("WhatsApp") }
                }
            }
        }
        if (!grande && telefono != null) {
            IconButton(onClick = { chiama(context, telefono) }, modifier = Modifier.padding(end = 4.dp)) {
                Icon(Icons.Default.Phone, contentDescription = "Chiama")
            }
        }
        }
    }
}

/** Riquadro piccolo per il cliente precedente o successivo. */
@Composable
private fun RiquadroVicino(titolo: String, app: Appuntamento?, minuti: Int) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val config by repo.config.collectAsState()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (app == null) {
            Column(Modifier.padding(12.dp)) {
                Text(titolo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (titolo == "Prima") "Nessuno prima" else "Nessun altro oggi",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Surface
        }
        val cliente = repo.cliente(app.clienteId)
        val servizio = config.servizi.firstOrNull { it.id == app.servizioId }
        val icona = servizio?.let { IconeServizi.per(it) } ?: IconeServizi.indovina(app.nomeServizio)
        val colore = coloreDa(servizio?.colore ?: "#2E4A3F")
        val inizio = Orari.minuti(app.ora)
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(colore))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    if (inizio > minuti) "$titolo · ${traQuanto(inizio - minuti)}" else titolo,
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(icona.disegno()), contentDescription = null, tint = colore,
                        modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(cliente?.nomeCompleto ?: "Cliente eliminato", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold)
                }
                Text("${app.nomeServizio} · ${descriviOrario(app).first}", style = MaterialTheme.typography.bodyMedium)
            }
            cliente?.telefono?.takeIf { it.isNotBlank() }?.let { tel ->
                IconButton(onClick = { chiama(context, tel) }) { Icon(Icons.Default.Phone, contentDescription = "Chiama") }
            }
        }
    }
}

/** "tra 5 minuti", "tra 1 ora e 10 minuti". */
private fun traQuanto(minuti: Int): String {
    val h = minuti / 60
    val m = minuti % 60
    val ore = if (h == 1) "1 ora" else "$h ore"
    val min = if (m == 1) "1 minuto" else "$m minuti"
    return when {
        h == 0 -> "tra $min"
        m == 0 -> "tra $ore"
        else -> "tra $ore e $min"
    }
}
