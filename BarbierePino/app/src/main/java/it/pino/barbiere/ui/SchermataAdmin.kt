package it.pino.barbiere.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import it.pino.barbiere.domain.IconaServizio
import it.pino.barbiere.domain.IconeServizi
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.pino.barbiere.BarbiereApp
import it.pino.barbiere.data.Repository
import it.pino.barbiere.domain.Abilitazione
import it.pino.barbiere.domain.Festivi
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Eccezione
import it.pino.barbiere.model.Fase
import it.pino.barbiere.model.GiornoMese
import it.pino.barbiere.model.GiornoTipo
import it.pino.barbiere.model.Postazione
import it.pino.barbiere.model.Servizio
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val nomiGiorni = listOf("Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica")
private val formatoBreve = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun SchermataAdmin() {
    var scheda by rememberSaveable { mutableStateOf(0) }
    // "Accessi" solo se l'app è attivata con l'account del gestore (gionniemarx@gmail.com)
    val app = LocalContext.current.applicationContext as BarbiereApp
    val gestore = remember { Abilitazione.gestore(app.abilitazione.emailAttivata) }
    val schede = listOf("Servizi", "Postazioni", "Orari", "Chiusure", "Promemoria", "Backup") +
        (if (gestore) listOf("Accessi") else emptyList())
    if (scheda >= schede.size) scheda = 0
    Column {
        ScrollableTabRow(selectedTabIndex = scheda, edgePadding = 16.dp) {
            schede.forEachIndexed { i, titolo ->
                Tab(selected = scheda == i, onClick = { scheda = i }, text = { Text(titolo) })
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            when (schede[scheda]) {
                "Servizi" -> AdminServizi()
                "Postazioni" -> AdminPostazioni()
                "Orari" -> AdminOrari()
                "Chiusure" -> AdminChiusure()
                "Promemoria" -> AdminPromemoria()
                "Accessi" -> AdminAccessi(app.listaOnline)
                else -> AdminBackup()
            }
        }
    }
}

// ---------------- Servizi ----------------

@Composable
private fun AdminServizi() {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val config by repo.config.collectAsState()
    var inModifica by remember { mutableStateOf<Servizio?>(null) }

    config.servizi.forEach { s ->
        ListItem(
            leadingContent = {
                Icon(
                    painterResource(IconeServizi.per(s).disegno()), contentDescription = null,
                    tint = coloreDa(s.colore), modifier = Modifier.size(32.dp),
                )
            },
            headlineContent = { Text(if (s.attivo) s.nome else "${s.nome} (disattivato)") },
            supportingContent = { Text(descriviFasi(s.fasi) + if (s.prezzo > 0) ", € %.2f".format(s.prezzo) else "") },
            trailingContent = { Icon(Icons.Default.Edit, contentDescription = "Modifica") },
            modifier = Modifier.clickable { inModifica = s },
        )
        HorizontalDivider()
    }
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = { inModifica = Servizio("", "", fasi = listOf(Fase(30, true))) }) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text("Nuovo servizio")
    }

    inModifica?.let { servizio ->
        DialogoServizio(
            servizio = servizio,
            onSalva = { salvato ->
                val conId = if (salvato.id.isBlank()) salvato.copy(id = Repository.nuovoId()) else salvato
                val servizi = if (config.servizi.any { it.id == conId.id })
                    config.servizi.map { if (it.id == conId.id) conId else it }
                else config.servizi + conId
                scope.launch { repo.salvaConfig(config.copy(servizi = servizi)) }
                inModifica = null
            },
            onAnnulla = { inModifica = null },
        )
    }
}

private fun descriviFasi(fasi: List<Fase>): String =
    "${fasi.sumOf { it.minuti }} min" + if (fasi.any { !it.attiva })
        " (" + fasi.joinToString(" + ") { "${it.minuti}' ${if (it.attiva) "lavoro" else "posa"}" } + ")"
    else ""

private val palette = listOf("#2E4A3F", "#8A5A2B", "#3D5A80", "#7A3E48", "#5B5F97", "#4F6D3A")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoServizio(servizio: Servizio, onSalva: (Servizio) -> Unit, onAnnulla: () -> Unit) {
    var nome by remember { mutableStateOf(servizio.nome) }
    var prezzo by remember { mutableStateOf(if (servizio.prezzo > 0) servizio.prezzo.toString() else "") }
    var colore by remember { mutableStateOf(servizio.colore) }
    var icona by remember { mutableStateOf(IconeServizi.per(servizio)) }
    var iconaScelta by remember { mutableStateOf(servizio.icona.isNotBlank()) } // false = segue il nome
    var attivo by remember { mutableStateOf(servizio.attivo) }
    val minuti = remember { servizio.fasi.map { it.minuti.toString() }.toMutableStateList() }
    val attive = remember { servizio.fasi.map { it.attiva }.toMutableStateList() }
    val valido = nome.isNotBlank() && minuti.isNotEmpty() && minuti.all { (it.toIntOrNull() ?: 0) > 0 }

    AlertDialog(
        onDismissRequest = onAnnulla,
        title = { Text(if (servizio.id.isBlank()) "Nuovo servizio" else "Modifica servizio") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    nome,
                    {
                        nome = it
                        if (!iconaScelta) icona = IconeServizi.indovina(it) // finché Pino non sceglie, segue il nome
                    },
                    label = { Text("Nome") }, singleLine = true,
                )
                Text("Icona", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconaServizio.entries.forEach { i ->
                        val scelta = i == icona
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(44.dp)
                                .background(
                                    if (scelta) coloreDa(colore) else coloreDa(colore).copy(alpha = 0.12f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { icona = i; iconaScelta = true },
                        ) {
                            Icon(
                                painterResource(i.disegno()), contentDescription = i.etichetta,
                                tint = if (scelta) Color.White else coloreDa(colore), modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    prezzo, { prezzo = it.replace(',', '.') }, label = { Text("Prezzo €") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 12.dp)) {
                    palette.forEach { hex ->
                        Box(
                            Modifier.size(32.dp)
                                .background(coloreDa(hex), CircleShape)
                                .border(if (hex == colore) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { colore = hex },
                        )
                    }
                }
                Text("Fasi, in ordine", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Lavoro = Pino è impegnato. Posa = il cliente aspetta e Pino può servire un altro cliente.",
                    style = MaterialTheme.typography.bodySmall,
                )
                minuti.indices.forEach { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            minuti[i], { minuti[i] = it.filter(Char::isDigit) },
                            label = { Text("Minuti") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(96.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (attive[i]) "Lavoro" else "Posa", modifier = Modifier.weight(1f))
                        Switch(checked = attive[i], onCheckedChange = { attive[i] = it })
                        IconButton(enabled = minuti.size > 1, onClick = { minuti.removeAt(i); attive.removeAt(i) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Togli fase")
                        }
                    }
                }
                TextButton(onClick = { minuti.add("15"); attive.add(true) }) { Text("Aggiungi fase") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Prenotabile", modifier = Modifier.weight(1f))
                    Switch(checked = attivo, onCheckedChange = { attivo = it })
                }
            }
        },
        confirmButton = {
            Button(enabled = valido, onClick = {
                onSalva(
                    servizio.copy(
                        nome = nome.trim(),
                        prezzo = prezzo.toDoubleOrNull() ?: 0.0,
                        colore = colore,
                        icona = icona.codice,
                        attivo = attivo,
                        fasi = minuti.indices.map { Fase(minuti[it].toInt(), attive[it]) },
                    ),
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    )
}

// ---------------- Postazioni ----------------

@Composable
private fun AdminPostazioni() {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val config by repo.config.collectAsState()
    var rinomina by remember { mutableStateOf<Postazione?>(null) }

    fun salva(postazioni: List<Postazione>) = scope.launch { repo.salvaConfig(config.copy(postazioni = postazioni)) }

    Text(
        "Clienti contemporaneamente in negozio (in lavorazione o in posa): al massimo ${config.postazioniAttive}.",
        style = MaterialTheme.typography.bodyMedium,
    )
    config.postazioni.forEach { p ->
        ListItem(
            headlineContent = { Text(p.nome) },
            supportingContent = { Text(if (p.attiva) "In uso" else "Non in uso") },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { rinomina = p }) { Icon(Icons.Default.Edit, contentDescription = "Rinomina") }
                    Switch(
                        checked = p.attiva,
                        enabled = !p.attiva || config.postazioniAttive > 1,
                        onCheckedChange = { on -> salva(config.postazioni.map { if (it.id == p.id) it.copy(attiva = on) else it }) },
                    )
                }
            },
        )
        HorizontalDivider()
    }
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = {
        salva(config.postazioni + Postazione(Repository.nuovoId(), "Poltrona ${config.postazioni.size + 1}"))
    }) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text("Aggiungi postazione")
    }

    rinomina?.let { p ->
        DialogoTesto(
            titolo = "Nome postazione",
            iniziale = p.nome,
            onOk = { nome -> salva(config.postazioni.map { if (it.id == p.id) it.copy(nome = nome) else it }); rinomina = null },
            onAnnulla = { rinomina = null },
        )
    }
}

// ---------------- Orari ----------------

@Composable
private fun AdminOrari() {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by repo.config.collectAsState()

    val aperti = remember(config) {
        (1..7).map { g -> config.settimanaTipo.firstOrNull { it.giorno == g }?.aperto ?: false }.toMutableStateList()
    }
    val testi = remember(config) {
        (1..7).map { g -> Orari.formatFasce(config.settimanaTipo.firstOrNull { it.giorno == g }?.fasce.orEmpty()) }
            .toMutableStateList()
    }

    Text("Settimana tipo. Scrivi le fasce separate da virgola, es. 09:00-13:00, 16:00-20:00 (va bene anche 9-13, 16-20).",
        style = MaterialTheme.typography.bodyMedium)
    (0 until 7).forEach { i ->
        Column(Modifier.padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nomiGiorni[i], style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(if (aperti[i]) "Aperto" else "Chiuso")
                Spacer(Modifier.width(8.dp))
                Switch(checked = aperti[i], onCheckedChange = { aperti[i] = it })
            }
            if (aperti[i]) {
                OutlinedTextField(
                    testi[i], { testi[i] = it },
                    singleLine = true,
                    isError = Orari.parseFasce(testi[i]) == null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    Button(
        onClick = {
            val settimana = (0 until 7).map { i ->
                val fasce = if (aperti[i]) Orari.parseFasce(testi[i]) else emptyList()
                if (fasce == null) {
                    Toast.makeText(context, "Orario non valido: ${nomiGiorni[i]}", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                GiornoTipo(i + 1, aperti[i] && fasce.isNotEmpty(), fasce)
            }
            scope.launch {
                repo.salvaConfig(config.copy(settimanaTipo = settimana))
                Toast.makeText(context, "Orari salvati", Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) { Text("Salva orari") }
}

// ---------------- Chiusure ----------------

@Composable
private fun AdminChiusure() {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chiusure by repo.chiusure.collectAsState()
    val clienti by repo.clienti.collectAsState()

    var giornoPatrono by remember(chiusure) { mutableStateOf(chiusure.patrono?.giorno?.toString() ?: "") }
    var mesePatrono by remember(chiusure) { mutableStateOf(chiusure.patrono?.mese?.toString() ?: "") }
    var nomePatrono by remember(chiusure) { mutableStateOf(chiusure.patrono?.nome ?: "") }
    var nuovaEccezione by remember { mutableStateOf(false) }
    var daConfermare by remember { mutableStateOf<Pair<Eccezione, List<Pair<LocalDate, Appuntamento>>>?>(null) }

    fun aggiungi(e: Eccezione) = scope.launch {
        repo.salvaChiusure(chiusure.copy(eccezioni = (chiusure.eccezioni + e).sortedBy { it.dal }))
    }

    TitoloSezione("Festivi")
    val oggi = LocalDate.now()
    val prossimi = (Festivi.nazionali(oggi.year) + Festivi.nazionali(oggi.year + 1))
        .filterKeys { !it.isBefore(oggi) }.toSortedMap().entries.take(4)
    Text(
        "I festivi nazionali sono automatici. Prossimi: " +
            prossimi.joinToString(", ") { "${it.value} ${it.key.format(formatoBreve)}" },
        style = MaterialTheme.typography.bodyMedium,
    )

    TitoloSezione("Santo patrono")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(giornoPatrono, { giornoPatrono = it.filter(Char::isDigit).take(2) }, label = { Text("Giorno") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        OutlinedTextField(mesePatrono, { mesePatrono = it.filter(Char::isDigit).take(2) }, label = { Text("Mese") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
    }
    OutlinedTextField(nomePatrono, { nomePatrono = it }, label = { Text("Nome (es. San Gennaro)") },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    TextButton(onClick = {
        val g = giornoPatrono.toIntOrNull()
        val m = mesePatrono.toIntOrNull()
        val patrono = when {
            giornoPatrono.isBlank() && mesePatrono.isBlank() -> null
            g != null && m != null && runCatching { LocalDate.of(2024, m, g) }.isSuccess -> GiornoMese(g, m, nomePatrono.trim())
            else -> { Toast.makeText(context, "Data del patrono non valida", Toast.LENGTH_SHORT).show(); return@TextButton }
        }
        scope.launch { repo.salvaChiusure(chiusure.copy(patrono = patrono)) }
        Toast.makeText(context, "Patrono salvato", Toast.LENGTH_SHORT).show()
    }) { Text("Salva patrono") }

    TitoloSezione("Ferie, chiusure e orari speciali")
    if (chiusure.eccezioni.isEmpty()) Text("Nessuna chiusura programmata.", style = MaterialTheme.typography.bodyMedium)
    chiusure.eccezioni.forEach { e ->
        val periodo = if (e.dal == e.al) LocalDate.parse(e.dal).format(formatoBreve)
        else "dal ${LocalDate.parse(e.dal).format(formatoBreve)} al ${LocalDate.parse(e.al).format(formatoBreve)}"
        ListItem(
            headlineContent = { Text(e.descrizione.ifBlank { if (e.aperto) "Orario speciale" else "Chiusura" }) },
            supportingContent = { Text(if (e.aperto) "$periodo, ${Orari.formatFasce(e.fasce)}" else periodo) },
            trailingContent = {
                IconButton(onClick = {
                    scope.launch { repo.salvaChiusure(chiusure.copy(eccezioni = chiusure.eccezioni.filter { it.id != e.id })) }
                }) { Icon(Icons.Default.Delete, contentDescription = "Elimina") }
            },
        )
        HorizontalDivider()
    }
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = { nuovaEccezione = true }) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text("Aggiungi chiusura o orario speciale")
    }

    if (nuovaEccezione) {
        DialogoEccezione(
            onSalva = { e ->
                nuovaEccezione = false
                scope.launch {
                    val coinvolti = repo.appuntamentiNelPeriodo(LocalDate.parse(e.dal), LocalDate.parse(e.al))
                    if (e.aperto || coinvolti.isEmpty()) aggiungi(e) else daConfermare = e to coinvolti
                }
            },
            onAnnulla = { nuovaEccezione = false },
        )
    }

    daConfermare?.let { (e, coinvolti) ->
        AlertDialog(
            onDismissRequest = { daConfermare = null },
            title = { Text("Ci sono ${coinvolti.size} appuntamenti") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Avvisa questi clienti prima di chiudere:")
                    Spacer(Modifier.height(8.dp))
                    coinvolti.forEach { (data, app) ->
                        val cliente = clienti.firstOrNull { it.id == app.clienteId }
                        Text("${data.format(formatoBreve)} ${app.ora}  ${cliente?.nomeCompleto ?: "?"}  ${cliente?.telefono.orEmpty()}")
                    }
                    Text(
                        "Gli appuntamenti restano in agenda finché non li elimini.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { aggiungi(e); daConfermare = null }) { Text("Chiudi comunque") } },
            dismissButton = { TextButton(onClick = { daConfermare = null }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun DialogoEccezione(onSalva: (Eccezione) -> Unit, onAnnulla: () -> Unit) {
    val oggi = LocalDate.now()
    var dal by remember { mutableStateOf(oggi) }
    var al by remember { mutableStateOf(oggi) }
    var descrizione by remember { mutableStateOf("") }
    var aperto by remember { mutableStateOf(false) }
    var fasce by remember { mutableStateOf("09:00-13:00") }
    var scegliDal by remember { mutableStateOf(false) }
    var scegliAl by remember { mutableStateOf(false) }
    val fasceValide = Orari.parseFasce(fasce)
    val valido = !al.isBefore(dal) && (!aperto || !fasceValide.isNullOrEmpty())

    AlertDialog(
        onDismissRequest = onAnnulla,
        title = { Text("Chiusura o orario speciale") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedButton(onClick = { scegliDal = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Dal ${dal.format(formatoBreve)}")
                }
                OutlinedButton(onClick = { scegliAl = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Al ${al.format(formatoBreve)}")
                }
                OutlinedTextField(descrizione, { descrizione = it }, label = { Text("Descrizione (es. Ferie)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Aperto con orario speciale", modifier = Modifier.weight(1f))
                    Switch(checked = aperto, onCheckedChange = { aperto = it })
                }
                if (aperto) {
                    OutlinedTextField(fasce, { fasce = it }, label = { Text("Fasce, es. 09:00-13:00") },
                        singleLine = true, isError = fasceValide.isNullOrEmpty())
                }
            }
        },
        confirmButton = {
            Button(enabled = valido, onClick = {
                onSalva(
                    Eccezione(
                        id = Repository.nuovoId(),
                        dal = dal.toString(),
                        al = al.toString(),
                        descrizione = descrizione.trim(),
                        aperto = aperto,
                        fasce = if (aperto) fasceValide.orEmpty() else emptyList(),
                    ),
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    )

    if (scegliDal) DialogoData(dal, onScelta = { dal = it; if (al.isBefore(it)) al = it; scegliDal = false }, onAnnulla = { scegliDal = false })
    if (scegliAl) DialogoData(al, onScelta = { al = it; scegliAl = false }, onAnnulla = { scegliAl = false })
}
