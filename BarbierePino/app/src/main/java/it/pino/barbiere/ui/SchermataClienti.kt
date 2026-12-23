package it.pino.barbiere.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Cliente
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SchermataClienti() {
    val repo = LocalRepository.current
    val clienti by repo.clienti.collectAsState()
    var ricerca by remember { mutableStateOf("") }
    var aperto by remember { mutableStateOf<Cliente?>(null) }
    val elenco = remember(ricerca, clienti) { repo.cerca(ricerca) }

    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
        ) {
            OutlinedTextField(
                ricerca, { ricerca = it },
                placeholder = { Text("Nome o telefono") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedButton(onClick = { aperto = Cliente("", "") }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Nuovo cliente")
        }
        Text(
            "${clienti.size} clienti in anagrafica",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        LazyColumn {
            items(elenco, key = { it.id }) { c ->
                ListItem(
                    headlineContent = { Text(c.nomeCompleto) },
                    supportingContent = {
                        val dettagli = listOf(c.telefono, c.note).filter { it.isNotBlank() }.joinToString(", ")
                        if (dettagli.isNotEmpty()) Text(dettagli, maxLines = 1)
                    },
                    modifier = Modifier.clickable { aperto = c },
                )
                HorizontalDivider()
            }
            item {
                // apre la scheda "Nuovo cliente" già compilata con nome e numero del contatto
                RisultatiRubrica(ricerca) { c -> aperto = Cliente("", c.nome, c.cognome, c.telefono) }
            }
        }
    }

    aperto?.let { cliente -> SchedaCliente(cliente, onChiudi = { aperto = null }) }
}

/** Scheda cliente: modifica dati, chiamata, WhatsApp e storico. */
@Composable
private fun SchedaCliente(cliente: Cliente, onChiudi: () -> Unit) {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nuovo = cliente.id.isBlank()
    var nome by remember { mutableStateOf(cliente.nome) }
    var cognome by remember { mutableStateOf(cliente.cognome) }
    var telefono by remember { mutableStateOf(cliente.telefono) }
    var note by remember { mutableStateOf(cliente.note) }
    var storico by remember { mutableStateOf<List<Pair<LocalDate, Appuntamento>>>(emptyList()) }
    var confermaElimina by remember { mutableStateOf(false) }
    val formato = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }

    LaunchedEffect(cliente.id) { if (!nuovo) storico = repo.storico(cliente) }

    AlertDialog(
        onDismissRequest = onChiudi,
        title = { Text(if (nuovo) "Nuovo cliente" else cliente.nomeCompleto) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(cognome, { cognome = it }, label = { Text("Cognome") }, singleLine = true)
                OutlinedTextField(
                    telefono, { telefono = it }, label = { Text("Telefono") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                OutlinedTextField(note, { note = it }, label = { Text("Note (es. sfumatura alta)") })
                if (telefono.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = { chiama(context, telefono) }) { Text("Chiama") }
                        OutlinedButton(onClick = { apriWhatsApp(context, telefono) }) { Text("WhatsApp") }
                    }
                }
                if (!nuovo) {
                    Spacer(Modifier.height(12.dp))
                    Text("Storico", style = MaterialTheme.typography.titleSmall)
                    if (storico.isEmpty()) Text("Nessun appuntamento.", style = MaterialTheme.typography.bodySmall)
                    storico.forEach { (data, app) ->
                        Text("${data.format(formato)} ${app.ora}  ${app.nomeServizio}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { confermaElimina = true }) {
                        Text("Elimina cliente", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = nome.isNotBlank(), onClick = {
                scope.launch {
                    repo.salvaCliente(cliente.copy(nome = nome.trim(), cognome = cognome.trim(), telefono = telefono.trim(), note = note.trim()))
                    onChiudi()
                }
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Chiudi") } },
    )

    if (confermaElimina) {
        DialogoConferma(
            titolo = "Eliminare ${cliente.nomeCompleto}?",
            messaggio = "Gli appuntamenti già presi restano in agenda.",
            azione = "Elimina",
            onOk = { scope.launch { repo.eliminaCliente(cliente.id); confermaElimina = false; onChiudi() } },
            onAnnulla = { confermaElimina = false },
        )
    }
}
