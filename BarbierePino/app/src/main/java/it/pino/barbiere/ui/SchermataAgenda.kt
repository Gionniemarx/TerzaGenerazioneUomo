package it.pino.barbiere.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import it.pino.barbiere.domain.Fasce
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Appuntamento
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Pagina centrale = oggi; si può scorrere per circa 130 anni in avanti e indietro. */
private const val PAGINA_OGGI = 50_000

/** Agenda a pagine: strisciando si passa al giorno precedente o successivo. */
@Composable
fun SchermataAgenda() {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val oggi = remember { LocalDate.now() }
    val pagine = rememberPagerState(initialPage = PAGINA_OGGI) { PAGINA_OGGI * 2 }
    var mostraCalendario by remember { mutableStateOf(false) }
    var daEliminare by remember { mutableStateOf<Pair<LocalDate, Appuntamento>?>(null) }

    HorizontalPager(state = pagine, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { pagina ->
        val data = oggi.plusDays((pagina - PAGINA_OGGI).toLong())
        PaginaGiorno(
            data = data,
            oggi = oggi,
            onCalendario = { mostraCalendario = true },
            onOggi = { scope.launch { pagine.animateScrollToPage(PAGINA_OGGI) } },
            onElimina = { app -> daEliminare = data to app },
        )
    }

    if (mostraCalendario) {
        DialogoData(
            iniziale = oggi.plusDays((pagine.currentPage - PAGINA_OGGI).toLong()),
            onScelta = { scelta ->
                mostraCalendario = false
                scope.launch { pagine.scrollToPage(PAGINA_OGGI + ChronoUnit.DAYS.between(oggi, scelta).toInt()) }
            },
            onAnnulla = { mostraCalendario = false },
        )
    }

    daEliminare?.let { (data, app) ->
        DialogoConferma(
            titolo = "Eliminare l'appuntamento?",
            messaggio = "${app.nomeServizio} alle ${app.ora}",
            azione = "Elimina",
            onOk = { scope.launch { repo.elimina(data, app); daEliminare = null } },
            onAnnulla = { daEliminare = null },
        )
    }
}

@Composable
private fun PaginaGiorno(
    data: LocalDate,
    oggi: LocalDate,
    onCalendario: () -> Unit,
    onOggi: () -> Unit,
    onElimina: (Appuntamento) -> Unit,
) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val config by repo.config.collectAsState()
    val chiusure by repo.chiusure.collectAsState()
    val clienti by repo.clienti.collectAsState()
    val versione by repo.versioneAgenda.collectAsState()
    val stato = remember(data, config, chiusure) { repo.statoGiorno(data) }
    var appuntamenti by remember { mutableStateOf<List<Appuntamento>>(emptyList()) }

    LaunchedEffect(data, versione) { appuntamenti = repo.giorno(data).appuntamenti }
    val sezioni = remember(appuntamenti, stato) { Fasce.dividi(appuntamenti, stato.fasce) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            IntestazioneGiorno(data, oggi, stato, onCalendario, onOggi)
            if (data == oggi && config.promemoria.attivo && appuntamenti.isNotEmpty()) {
                PulsantePromemoria { apriPromemoria(context) }
            }
        }
        if (!stato.aperto && appuntamenti.isEmpty()) {
            item { Text("Negozio chiuso: nessun appuntamento.", modifier = Modifier.padding(top = 16.dp)) }
        }
        sezioni.forEach { sezione ->
            item { TitoloFascia(sezione.nome, sezione.fascia) }
            if (sezione.appuntamenti.isEmpty()) {
                item {
                    Text(
                        "Nessun appuntamento",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(sezione.appuntamenti, key = { it.id }) { app ->
                val cliente = clienti.firstOrNull { it.id == app.clienteId }
                val servizio = config.servizi.firstOrNull { it.id == app.servizioId }
                CardAppuntamento(
                    app = app,
                    nomeCliente = cliente?.nomeCompleto ?: "Cliente eliminato",
                    colore = servizio?.colore ?: "#2E4A3F",
                    onChiama = cliente?.telefono?.takeIf { it.isNotBlank() }?.let { tel -> { chiama(context, tel) } },
                    onElimina = { onElimina(app) },
                )
            }
        }
    }
}

@Composable
private fun CardAppuntamento(
    app: Appuntamento,
    nomeCliente: String,
    colore: String,
    onChiama: (() -> Unit)?,
    onElimina: () -> Unit,
) {
    val (orario, pose) = descriviOrario(app)
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(coloreDa(colore)))
            Column(Modifier.weight(1f).padding(12.dp)) {
                Text(orario, style = MaterialTheme.typography.titleMedium)
                Text(nomeCliente, style = MaterialTheme.typography.bodyLarge)
                Text(app.nomeServizio, style = MaterialTheme.typography.bodyMedium)
                pose?.let { Text("Pino libero durante la $it", style = MaterialTheme.typography.bodySmall) }
                if (app.note.isNotBlank()) Text(app.note, style = MaterialTheme.typography.bodySmall)
                if (app.forzato) {
                    Text("Inserito fuori dagli orari liberi", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
            onChiama?.let { IconButton(onClick = it) { Icon(Icons.Default.Phone, contentDescription = "Chiama") } }
            IconButton(onClick = onElimina) { Icon(Icons.Default.Delete, contentDescription = "Elimina") }
        }
    }
}
