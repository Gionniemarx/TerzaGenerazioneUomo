package it.pino.barbiere.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import it.pino.barbiere.data.ErroreLista
import it.pino.barbiere.data.FileLista
import it.pino.barbiere.data.ListaOnline
import it.pino.barbiere.domain.Abilitazione
import kotlinx.coroutines.launch

/**
 * Admin › Accessi (solo con l'account del gestore): elenco degli account abilitati nel Gist,
 * aggiunta e rimozione. Nel Gist finiscono solo impronta e nome, mai l'email.
 */
@Composable
fun AdminAccessi(lista: ListaOnline) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var conToken by remember { mutableStateOf(lista.token != null) }
    var file by remember { mutableStateOf<FileLista?>(null) }
    var inCorso by remember { mutableStateOf(false) }
    var errore by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf("") }
    var nome by remember { mutableStateOf("") }
    var daTogliere by remember { mutableStateOf<Abilitazione.Voce?>(null) }

    /** Esegue [azione] con la rotella e gli errori mostrati sotto. */
    fun lavora(azione: suspend () -> Unit) {
        inCorso = true
        errore = null
        scope.launch {
            try {
                azione()
            } catch (e: ErroreLista) {
                errore = e.message
            } finally {
                inCorso = false
            }
        }
    }

    fun ricarica() = lavora { file = lista.leggi() }

    LaunchedEffect(conToken) { if (conToken) ricarica() }

    Text(
        "Account abilitati ad attivare l'app (lista online). Togliere un account blocca solo le " +
            "attivazioni future: chi ha già attivato l'app continua a usarla.",
        style = MaterialTheme.typography.bodyMedium,
    )

    if (!conToken) {
        ImpostaToken(onSalva = { t -> lista.token = t; conToken = true })
        return
    }

    Spacer(Modifier.height(12.dp))
    Text("Aggiungi un account", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        email, { email = it.trim() }, label = { Text("Email dell'account Google") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        nome, { nome = it }, label = { Text("Nome (per riconoscerlo nella lista)") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
    Button(
        enabled = !inCorso,
        onClick = {
            if (!Abilitazione.emailValida(email)) {
                Toast.makeText(context, "Email non valida", Toast.LENGTH_SHORT).show()
                return@Button
            }
            if (nome.isBlank()) {
                Toast.makeText(context, "Scrivi un nome", Toast.LENGTH_SHORT).show()
                return@Button
            }
            lavora {
                val attuale = lista.leggi() // sempre l'ultima versione: la lista si può cambiare anche dal browser
                val nuovo = Abilitazione.aggiungi(attuale.testo, email, nome)
                if (nuovo == null) {
                    file = attuale
                    Toast.makeText(context, "Questo account è già abilitato", Toast.LENGTH_SHORT).show()
                } else {
                    val salvato = attuale.copy(testo = nuovo)
                    lista.salva(salvato)
                    file = salvato
                    Toast.makeText(context, "Account abilitato ($nome)", Toast.LENGTH_SHORT).show()
                    email = ""
                    nome = ""
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) { Text("Abilita") }

    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Abilitati", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (inCorso) CircularProgressIndicator(Modifier.padding(end = 8.dp))
        TextButton(onClick = { ricarica() }, enabled = !inCorso) { Text("Aggiorna") }
    }
    errore?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    file?.let { f ->
        val voci = Abilitazione.voci(f.testo)
        if (voci.isEmpty()) Text("Nessun account nella lista.")
        voci.forEach { v ->
            ListItem(
                headlineContent = { Text(v.nome.ifBlank { "(senza nome)" }) },
                supportingContent = {
                    Text(
                        if (v.impronta == Abilitazione.IMPRONTA_GESTORE) "tu (abilitato anche dentro l'app)"
                        else v.impronta.take(12) + "…",
                    )
                },
                trailingContent = {
                    IconButton(onClick = { daTogliere = v }, enabled = !inCorso) {
                        Icon(Icons.Default.Delete, contentDescription = "Togli")
                    }
                },
            )
            HorizontalDivider()
        }
    }

    Spacer(Modifier.height(24.dp))
    OutlinedButton(onClick = { lista.token = null; conToken = false; file = null }) { Text("Cambia token GitHub") }

    daTogliere?.let { v ->
        DialogoConferma(
            titolo = "Togliere ${v.nome.ifBlank { "questo account" }}?",
            messaggio = "Non potrà più attivare l'app (su un telefono nuovo o dopo una reinstallazione). " +
                "Se l'ha già attivata, continua a usarla.",
            azione = "Togli",
            onOk = {
                daTogliere = null
                lavora {
                    val attuale = lista.leggi()
                    val salvato = attuale.copy(testo = Abilitazione.togli(attuale.testo, v.impronta))
                    lista.salva(salvato)
                    file = salvato
                }
            },
            onAnnulla = { daTogliere = null },
        )
    }
}

/** Prima volta: spiegazione di come creare il token e campo per incollarlo. */
@Composable
private fun ImpostaToken(onSalva: (String) -> Unit) {
    val context = LocalContext.current
    var token by remember { mutableStateOf("") }
    Column(Modifier.padding(top = 12.dp)) {
        Text("Serve un token GitHub (una volta sola)", style = MaterialTheme.typography.titleMedium)
        Text(
            "1. Apri la pagina dei token con l'account Gionniemarx.\n" +
                "2. Note: \"Terza Generazione Uomo\", Expiration: No expiration.\n" +
                "3. Spunta solo \"gist\", poi Generate token.\n" +
                "4. Copia il token (inizia con ghp_) e incollalo qui sotto.\n" +
                "Il token resta solo su questo telefono.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(
            onClick = {
                val url = "https://github.com/settings/tokens/new?scopes=gist&description=Terza%20Generazione%20Uomo"
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (e: Exception) {
                    Toast.makeText(context, "Nessun browser disponibile", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.padding(vertical = 8.dp),
        ) { Text("Apri la pagina dei token") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                token, { token = it.trim() }, label = { Text("Token") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onSalva(token) }, enabled = token.length >= 20) { Text("Salva") }
        }
    }
}
