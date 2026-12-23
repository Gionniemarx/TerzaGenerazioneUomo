package it.pino.barbiere.ui

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import it.pino.barbiere.data.EsitoAttivazione
import it.pino.barbiere.data.GestoreAbilitazione
import it.pino.barbiere.domain.Abilitazione
import kotlinx.coroutines.launch

/**
 * Primo avvio (o account tolto dal telefono): Pino sceglie il suo account Google con il selettore
 * di Android e l'app controlla che sia tra gli abilitati.
 */
@Composable
fun SchermataAbilitazione(gestore: GestoreAbilitazione) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inCorso by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf<String?>(null) }
    var esito by remember { mutableStateOf<EsitoAttivazione?>(null) }

    fun verifica(scelta: String) {
        email = scelta
        inCorso = true
        esito = null
        scope.launch {
            esito = gestore.attiva(scelta)
            inCorso = false
        }
    }

    val selettore = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val scelta = r.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (r.resultCode == Activity.RESULT_OK && scelta != null) verifica(scelta)
    }
    fun scegliAccount() = selettore.launch(
        AccountManager.newChooseAccountIntent(
            null, null, arrayOf(GestoreAbilitazione.TIPO_GOOGLE), null, null, null, null,
        ),
    )

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Terza Generazione Uomo", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(
            if (gestore.emailAttivata != null)
                "L'account ${gestore.emailAttivata} non risulta più sul telefono. Sceglilo di nuovo per continuare."
            else "Per usare l'app scegli l'account Google di questo telefono.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        if (inCorso) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Controllo l'account…")
        } else {
            Button(onClick = { scegliAccount() }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Scegli l'account Google", style = MaterialTheme.typography.titleMedium)
            }
        }
        when (esito) {
            EsitoAttivazione.NON_ABILITATA -> {
                Spacer(Modifier.height(16.dp))
                Text(
                    "L'account $email non è abilitato a usare l'app.",
                    color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { chiediAccesso(context, email.orEmpty()) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Chiedi accesso") }
            }
            EsitoAttivazione.SENZA_RETE -> {
                Spacer(Modifier.height(16.dp))
                Text(
                    "Non riesco a controllare la lista degli account abilitati. " +
                        "Serve la connessione a Internet solo questa volta: controlla la rete e riprova.",
                    color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { email?.let { verifica(it) } },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Riprova") }
            }
            else -> Unit
        }
    }
}

/** Mail già scritta al gestore dell'app con l'account da abilitare. */
private fun chiediAccesso(context: android.content.Context, email: String) {
    val oggetto = "Richiesta accesso Terza Generazione Uomo"
    val testo = "Ciao, chiedo di abilitare questo account all'app Terza Generazione Uomo:\n$email\n"
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(Abilitazione.EMAIL_RICHIESTE))
        .putExtra(Intent.EXTRA_SUBJECT, oggetto)
        .putExtra(Intent.EXTRA_TEXT, testo)
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        android.widget.Toast.makeText(context, "Scrivi a ${Abilitazione.EMAIL_RICHIESTE}", android.widget.Toast.LENGTH_LONG).show()
    }
}
