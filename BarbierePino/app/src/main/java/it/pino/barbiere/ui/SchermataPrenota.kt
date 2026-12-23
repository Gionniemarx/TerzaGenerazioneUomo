package it.pino.barbiere.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import it.pino.barbiere.domain.Blocco
import it.pino.barbiere.domain.Blocchi
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import it.pino.barbiere.domain.IconeServizi
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import it.pino.barbiere.domain.Orari
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.Color
import it.pino.barbiere.domain.SlotCalculator
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Cliente
import it.pino.barbiere.model.Servizio
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.layout.fillMaxSize

/** Giorni prenotabili scorrendo: da oggi a circa 10 anni avanti (i giorni passati non servono). */
private const val GIORNI_PRENOTABILI = 3650

/**
 * Flusso al telefono: giorno (strisciando, come nell'Agenda) -> servizio -> orario -> cliente -> salva.
 * Il servizio scelto resta lo stesso mentre si scorrono i giorni.
 */
@Composable
fun SchermataPrenota() {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by repo.config.collectAsState()

    val servizi = config.servizi.filter { it.attivo }
    var servizioId by rememberSaveable { mutableStateOf<String?>(null) }
    val servizio = servizi.firstOrNull { it.id == servizioId }
    val oggi = remember { LocalDate.now() }
    val pagine = rememberPagerState(initialPage = 0) { GIORNI_PRENOTABILI }
    val data = oggi.plusDays(pagine.currentPage.toLong())

    var mostraCalendario by remember { mutableStateOf(false) }
    var mostraOrarioDiverso by remember { mutableStateOf(false) }
    var occupato by remember { mutableStateOf<Pair<SlotCalculator.OrarioGriglia, List<Appuntamento>>?>(null) }
    var prenotazione by remember { mutableStateOf<Pair<Int, Boolean>?>(null) } // orario, forzato
    var dettaglio by remember { mutableStateOf<Appuntamento?>(null) }

    HorizontalPager(state = pagine, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { pagina ->
        PaginaPrenota(
            data = oggi.plusDays(pagina.toLong()),
            oggi = oggi,
            servizi = servizi,
            servizio = servizio,
            onServizio = { servizioId = it },
            onCalendario = { mostraCalendario = true },
            onOggi = { scope.launch { pagine.animateScrollToPage(0) } },
            onLibero = { minuti -> prenotazione = minuti to false },
            onOccupato = { orario, appuntamenti -> occupato = orario to appuntamenti },
            onAppuntamento = { dettaglio = it },
            onAltroOrario = { mostraOrarioDiverso = true },
        )
    }

    if (mostraCalendario) {
        DialogoData(
            iniziale = data,
            selezionabile = { !it.isBefore(oggi) && repo.statoGiorno(it).aperto },
            onScelta = { scelta ->
                mostraCalendario = false
                val indice = ChronoUnit.DAYS.between(oggi, scelta).toInt().coerceIn(0, GIORNI_PRENOTABILI - 1)
                scope.launch { pagine.scrollToPage(indice) }
            },
            onAnnulla = { mostraCalendario = false },
        )
    }

    if (mostraOrarioDiverso && servizio != null) {
        DialogoOrarioDiverso(
            data = data,
            servizio = servizio,
            onProsegui = { minuti, forzato -> mostraOrarioDiverso = false; prenotazione = minuti to forzato },
            onAnnulla = { mostraOrarioDiverso = false },
        )
    }

    dettaglio?.let { app -> DialogoAppuntamento(app, onChiudi = { dettaglio = null }) }

    val rosso = occupato
    if (rosso != null && servizio != null) {
        DialogoOrarioOccupato(
            orario = rosso.first,
            servizio = servizio,
            appuntamenti = rosso.second,
            onPrenotaComunque = { occupato = null; prenotazione = rosso.first.minuti to true },
            onChiudi = { occupato = null },
        )
    }

    val scelta = prenotazione
    if (scelta != null && servizio != null) {
        DialogoPrenotazione(
            titolo = "${servizio.nome} alle ${Orari.testo(scelta.first)}",
            sottotitolo = Orari.dataLunga(data),
            onAnnulla = { prenotazione = null },
            onConferma = { cliente, note ->
                scope.launch {
                    try {
                        repo.prenota(data, scelta.first, servizio, cliente, note, forzato = scelta.second)
                        Toast.makeText(context, "Prenotato: ${cliente.nomeCompleto}", Toast.LENGTH_SHORT).show()
                        prenotazione = null
                    } catch (e: IllegalStateException) {
                        Toast.makeText(context, e.message ?: "Orario non più disponibile", Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }
}

/** Un giorno: intestazione grande, riquadri dei servizi e orari divisi per fascia. */
@Composable
private fun PaginaPrenota(
    data: LocalDate,
    oggi: LocalDate,
    servizi: List<Servizio>,
    servizio: Servizio?,
    onServizio: (String) -> Unit,
    onCalendario: () -> Unit,
    onOggi: () -> Unit,
    onLibero: (Int) -> Unit,
    onOccupato: (SlotCalculator.OrarioGriglia, List<Appuntamento>) -> Unit,
    onAppuntamento: (Appuntamento) -> Unit,
    onAltroOrario: () -> Unit,
) {
    val repo = LocalRepository.current
    val config by repo.config.collectAsState()
    val chiusure by repo.chiusure.collectAsState()
    val versione by repo.versioneAgenda.collectAsState()
    val stato = remember(data, config, chiusure) { repo.statoGiorno(data) }
    var griglia by remember { mutableStateOf<List<SlotCalculator.SezioneGriglia>>(emptyList()) }
    var appuntamenti by remember { mutableStateOf<List<Appuntamento>>(emptyList()) }

    LaunchedEffect(servizio, data, config, chiusure, versione) {
        if (servizio == null) {
            griglia = emptyList()
        } else {
            val (sezioni, delGiorno) = repo.griglia(data, servizio)
            griglia = sezioni
            appuntamenti = delGiorno
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            IntestazioneGiorno(data, oggi, stato, onCalendario, onOggi)
            TitoloSezione("Servizio")
            servizi.chunked(3).forEach { riga ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    riga.forEach { s ->
                        RiquadroServizio(
                            servizio = s,
                            selezionato = s.id == servizio?.id,
                            onClick = { onServizio(s.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - riga.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            TitoloSezione("Orari")
            when {
                !stato.aperto -> Text("Negozio chiuso: striscia per passare a un altro giorno.")
                servizio == null -> Text("Scegli prima il servizio richiesto dal cliente.")
                else -> LegendaOrari()
            }
        }
        griglia.forEach { sezione ->
            item(key = sezione.nome) {
                TitoloFascia(sezione.nome, sezione.fascia)
                // righe e riquadri hanno altezze fisse: con il carattere di sistema molto grande il testo non ci sta
                ScalaTestoMassima(1.2f) {
                    BloccoFascia(
                        sezione = sezione,
                        appuntamenti = appuntamenti,
                        passo = config.granularitaMinuti,
                        onOrario = { orario -> if (orario.libero) onLibero(orario.minuti) else onOccupato(orario, appuntamenti) },
                        onAppuntamento = onAppuntamento,
                    )
                }
            }
        }
        item {
            if (servizio != null) {
                TextButton(onClick = onAltroOrario) { Text("Inserisci a un altro orario") }
            }
        }
    }
}

@Composable
private fun LegendaOrari() {
    Text(
        "Tocca un orario verde per prenotare, uno rosso per sapere perché non è libero. " +
            "Tocca un appuntamento per vederne i dettagli.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val ALTEZZA_RIGA = 64.dp
private val LARGHEZZA_ORARIO = 92.dp
private val SPAZIO_ORARIO = 12.dp

/**
 * Orari di una fascia come in un'agenda: a sinistra una riga per orario; a destra ogni
 * appuntamento è un unico riquadro alto quanto la sua durata (un taglio di 30' copre due righe).
 * Due clienti in negozio insieme stanno affiancati. Le righe restano toccabili dove non c'è un riquadro.
 */
@Composable
private fun BloccoFascia(
    sezione: SlotCalculator.SezioneGriglia,
    appuntamenti: List<Appuntamento>,
    passo: Int,
    onOrario: (SlotCalculator.OrarioGriglia) -> Unit,
    onAppuntamento: (Appuntamento) -> Unit,
) {
    val inizioFascia = Orari.minuti(sezione.fascia.inizio)
    val fineFascia = Orari.minuti(sezione.fascia.fine)
    val blocchi = remember(appuntamenti, sezione.fascia) { Blocchi.disponi(appuntamenti, inizioFascia, fineFascia) }
    fun y(minuti: Int) = ALTEZZA_RIGA * ((minuti - inizioFascia).toFloat() / passo)

    Box(Modifier.fillMaxWidth().height(ALTEZZA_RIGA * sezione.orari.size)) {
        sezione.orari.forEach { orario ->
            val coperta = blocchi.any { it.inizio < orario.minuti + passo && orario.minuti < it.fine }
            RigaOrario(
                orario = orario,
                coperta = coperta,
                onClick = { onOrario(orario) },
                modifier = Modifier.offset(y = y(orario.minuti)),
            )
        }
        BoxWithConstraints(Modifier.padding(start = LARGHEZZA_ORARIO + SPAZIO_ORARIO).fillMaxSize()) {
            blocchi.forEach { b ->
                val larghezza = maxWidth / b.colonne
                RiquadroAppuntamento(
                    blocco = b,
                    passo = passo,
                    onClick = { onAppuntamento(b.appuntamento) },
                    modifier = Modifier
                        .offset(x = larghezza * b.colonna, y = y(b.inizio))
                        .width(larghezza)
                        .height(y(b.fine) - y(b.inizio))
                        .padding(2.dp),
                )
            }
        }
    }
}

/** Una riga: orario verde (libero), rosso (occupato) o grigio (passato); a destra "Libero" o il motivo. */
@Composable
private fun RigaOrario(
    orario: SlotCalculator.OrarioGriglia,
    coperta: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val sfondo = when {
        orario.passato -> MaterialTheme.colorScheme.surfaceVariant
        orario.libero -> VerdeLibero
        else -> RossoOccupato
    }
    Column(modifier.fillMaxWidth().height(ALTEZZA_RIGA).clickable(enabled = !orario.passato, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(shape = RoundedCornerShape(12.dp), color = sfondo, modifier = Modifier.width(LARGHEZZA_ORARIO).height(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        Orari.testo(orario.minuti),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (orario.passato) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                    )
                }
            }
            Spacer(Modifier.width(SPAZIO_ORARIO))
            if (!coperta && !orario.passato) {
                if (orario.libero) {
                    Text("Libero", style = MaterialTheme.typography.bodyMedium, color = VerdeLibero)
                } else {
                    // rosso senza nessuno in negozio: per es. sforerebbe la pausa o il prossimo cliente
                    Text(
                        orario.problemi.firstOrNull()?.substringAfter("apertura: ")?.replaceFirstChar { it.uppercase() }.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = RossoOccupato,
                    )
                }
            }
        }
        HorizontalDivider()
    }
}

/** Un appuntamento: icona e colore del servizio, nome (va a capo se lungo), servizio e orario; posa più chiara. */
@Composable
private fun RiquadroAppuntamento(blocco: Blocco, passo: Int, onClick: () -> Unit, modifier: Modifier) {
    val repo = LocalRepository.current
    val config by repo.config.collectAsState()
    val app = blocco.appuntamento
    val nome = repo.cliente(app.clienteId)?.nomeCompleto ?: "Cliente eliminato"
    // se il servizio non c'è più, icona dal nome salvato nell'appuntamento
    val servizio = config.servizi.firstOrNull { it.id == app.servizioId }
    val icona = servizio?.let { IconeServizi.per(it) } ?: IconeServizi.indovina(app.nomeServizio)
    val colore = coloreDa(servizio?.colore ?: "#2E4A3F")
    val (orario, _) = descriviOrario(app)
    fun y(minuti: Int) = ALTEZZA_RIGA * ((minuti - blocco.inizio).toFloat() / passo)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        // sfondo pieno (non trasparente), così le righe degli orari non si vedono attraverso
        color = colore.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, colore.copy(alpha = 0.5f)),
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize()) {
            // posa: fascia più chiara, Pino è libero
            blocco.pose.forEach { (da, a) ->
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.offset(y = y(da)).fillMaxWidth().height(y(a) - y(da))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                ) {
                    Text(
                        "in posa", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(5.dp).fillMaxHeight().background(colore))
                // un riquadro di una sola riga (15') ha posto solo per il nome
                val righe = (blocco.fine - blocco.inizio) / passo
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(icona.disegno()), contentDescription = app.nomeServizio,
                            tint = colore, modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            nome,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.1.em),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (righe <= 1) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (righe > 1) {
                        Text(
                            "${app.nomeServizio} · $orario",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Dettagli di un appuntamento toccato nell'elenco, con chiamata e WhatsApp. */
@Composable
private fun DialogoAppuntamento(app: Appuntamento, onChiudi: () -> Unit) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val cliente = repo.cliente(app.clienteId)
    val (orario, pose) = descriviOrario(app)
    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text(cliente?.nomeCompleto ?: "Cliente eliminato") },
        text = {
            Column {
                Text("${app.nomeServizio}  $orario", style = MaterialTheme.typography.titleMedium)
                pose?.let { Text("Pino libero durante la $it", style = MaterialTheme.typography.bodySmall) }
                if (app.note.isNotBlank()) Text(app.note, style = MaterialTheme.typography.bodyMedium)
                if (app.forzato) Text("Inserito fuori dagli orari liberi", color = RossoOccupato, style = MaterialTheme.typography.bodySmall)
                cliente?.telefono?.takeIf { it.isNotBlank() }?.let { tel ->
                    Spacer(Modifier.height(12.dp))
                    Text(tel, style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = { chiama(context, tel) }) { Text("Chiama") }
                        OutlinedButton(onClick = { apriWhatsApp(context, tel) }) { Text("WhatsApp") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onChiudi) { Text("Chiudi") } },
    )
}

/** Orario rosso: chi è prenotato in quel momento e perché non è libero; si può forzare. */
@Composable
private fun DialogoOrarioOccupato(
    orario: SlotCalculator.OrarioGriglia,
    servizio: Servizio,
    appuntamenti: List<Appuntamento>,
    onPrenotaComunque: () -> Unit,
    onChiudi: () -> Unit,
) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val presenti = remember(orario, appuntamenti) {
        SlotCalculator.sovrapposti(orario.minuti, servizio.durata, appuntamenti)
    }
    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text("${Orari.testo(orario.minuti)} non è libero") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                orario.problemi.forEach { Text("• $it", color = RossoOccupato) }
                if (presenti.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Prenotati tra ${Orari.testo(orario.minuti)} e ${Orari.testo(orario.minuti + servizio.durata)}:",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    presenti.forEach { app ->
                        val cliente = repo.cliente(app.clienteId)
                        val (fascia, pose) = descriviOrario(app)
                        ListItem(
                            headlineContent = { Text(cliente?.nomeCompleto ?: "Cliente eliminato") },
                            supportingContent = {
                                Text("$fascia  ${app.nomeServizio}" + (pose?.let { "\n$it" } ?: ""))
                            },
                            trailingContent = cliente?.telefono?.takeIf { it.isNotBlank() }?.let { tel ->
                                { IconButton(onClick = { chiama(context, tel) }) { Icon(Icons.Default.Phone, "Chiama") } }
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onPrenotaComunque) { Text("Prenota comunque") } },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Chiudi") } },
    )
}

/** Orario fuori griglia: mostra i problemi e permette di forzare. */
@Composable
private fun DialogoOrarioDiverso(
    data: LocalDate,
    servizio: Servizio,
    onProsegui: (Int, Boolean) -> Unit,
    onAnnulla: () -> Unit,
) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var testo by remember { mutableStateOf("") }
    var problemi by remember { mutableStateOf<List<String>?>(null) }
    // La tastiera numerica non ha i due punti: "1250", "12.50" o "9" vengono interpretati da soli.
    val ora = Orari.daDigitato(testo)
    val valido = ora != null

    AlertDialog(
        onDismissRequest = onAnnulla,
        title = { Text("Altro orario") },
        text = {
            Column {
                OutlinedTextField(
                    value = testo,
                    onValueChange = { nuovo ->
                        testo = nuovo.filter { it.isDigit() || it in ".,: " }.take(5)
                        problemi = null
                    },
                    label = { Text("Ora di inizio") },
                    placeholder = { Text("es. 1250 = 12:50") },
                    supportingText = {
                        when {
                            testo.isBlank() -> Text("Scrivi solo i numeri: 1250, 950, oppure 9 per le 9:00")
                            ora != null -> Text("= $ora", style = MaterialTheme.typography.titleMedium)
                            else -> Text("Orario non valido", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                problemi?.let { lista ->
                    Spacer(Modifier.height(12.dp))
                    if (lista.isEmpty()) Text("Orario libero.")
                    else lista.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            val p = problemi
            when {
                p == null -> TextButton(enabled = valido, onClick = {
                    scope.launch { problemi = repo.verifica(data, Orari.minuti(ora!!), servizio) }
                }) { Text("Verifica") }
                p.isEmpty() -> TextButton(onClick = { onProsegui(Orari.minuti(ora!!), false) }) { Text("Prosegui") }
                else -> TextButton(onClick = { onProsegui(Orari.minuti(ora!!), true) }) { Text("Prenota comunque") }
            }
        },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    )
}

/** Scelta del cliente: ricerca mentre si digita, oppure creazione al volo. */
@Composable
private fun DialogoPrenotazione(
    titolo: String,
    sottotitolo: String,
    onConferma: (Cliente, String) -> Unit,
    onAnnulla: () -> Unit,
) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val clienti by repo.clienti.collectAsState()

    var ricerca by remember { mutableStateOf("") }
    var scelto by remember { mutableStateOf<Cliente?>(null) }
    var nuovo by remember { mutableStateOf(false) }
    var nome by remember { mutableStateOf("") }
    var cognome by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val risultati = remember(ricerca, clienti) { if (ricerca.isBlank()) emptyList() else repo.cerca(ricerca).take(6) }

    AlertDialog(
        onDismissRequest = onAnnulla,
        title = { Text(titolo) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(sottotitolo, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                val cliente = scelto
                when {
                    cliente != null -> ListItem(
                        headlineContent = { Text(cliente.nomeCompleto) },
                        supportingContent = {
                            if (cliente.id.isBlank()) Text("${cliente.telefono}\nDalla rubrica: verrà aggiunto ai clienti")
                            else Text(cliente.note.ifBlank { cliente.telefono })
                        },
                        trailingContent = { TextButton(onClick = { scelto = null }) { Text("Cambia") } },
                    )
                    nuovo -> {
                        OutlinedTextField(nome, { nome = it }, label = { Text("Nome") }, singleLine = true)
                        OutlinedTextField(cognome, { cognome = it }, label = { Text("Cognome") }, singleLine = true)
                        OutlinedTextField(
                            telefono, { telefono = it }, label = { Text("Telefono") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        )
                        TextButton(onClick = { nuovo = false }) { Text("Cerca tra i clienti") }
                    }
                    else -> {
                        OutlinedTextField(
                            ricerca, { ricerca = it },
                            label = { Text("Cerca cliente") }, singleLine = true,
                        )
                        risultati.forEach { c ->
                            ListItem(
                                headlineContent = { Text(c.nomeCompleto) },
                                supportingContent = { if (c.telefono.isNotBlank()) Text(c.telefono) },
                                modifier = Modifier.clickable { scelto = c },
                            )
                            HorizontalDivider()
                        }
                        RisultatiRubrica(ricerca, chiediSubito = true) { contatto ->
                            // non ancora salvato: diventa cliente solo se Pino conferma la prenotazione
                            scelto = Cliente("", contatto.nome, contatto.cognome, contatto.telefono)
                        }
                        TextButton(onClick = {
                            nuovo = true
                            nome = ricerca.trim() // quello che ha già digitato diventa il nome
                        }) { Text("Nuovo cliente") }
                    }
                }
                OutlinedTextField(note, { note = it }, label = { Text("Note appuntamento") })
            }
        },
        confirmButton = {
            Button(
                enabled = scelto != null || (nuovo && nome.isNotBlank()),
                onClick = {
                    val c = scelto
                    if (c != null && c.id.isNotBlank()) onConferma(c, note)
                    else if (c != null) scope.launch {
                        // contatto della rubrica: se il numero è già di un cliente si usa quello
                        val cliente = repo.clientePerTelefono(c.telefono) ?: repo.salvaCliente(c)
                        onConferma(cliente, note)
                    }
                    else scope.launch {
                        val creato = repo.salvaCliente(Cliente("", nome.trim(), cognome.trim(), telefono.trim()))
                        onConferma(creato, note)
                    }
                },
            ) { Text("Prenota") }
        },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    )
}
