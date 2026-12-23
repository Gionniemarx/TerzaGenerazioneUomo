package it.pino.barbiere.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import it.pino.barbiere.data.RubricaTelefono
import it.pino.barbiere.domain.ContattoRubrica
import kotlinx.coroutines.delay

/** Caratteri minimi prima di cercare nella rubrica. */
private const val MIN_CARATTERI = 2

/**
 * Contatti della rubrica che corrispondono a [ricerca] e non sono ancora clienti.
 * Senza permesso mostra il pulsante "Cerca anche nella rubrica", che lo chiede.
 * Con [chiediSubito] il permesso viene chiesto appena si apre la schermata (solo la prima volta).
 */
@Composable
fun RisultatiRubrica(ricerca: String, chiediSubito: Boolean = false, onScelta: (ContattoRubrica) -> Unit) {
    val context = LocalContext.current
    val repo = LocalRepository.current
    val clienti by repo.clienti.collectAsState()
    var concesso by remember { mutableStateOf(RubricaTelefono.permesso(context)) }
    var negato by remember { mutableStateOf(false) }
    var contatti by remember { mutableStateOf<List<ContattoRubrica>>(emptyList()) }
    val richiesta = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        concesso = ok
        negato = !ok
    }
    val testo = ricerca.trim()

    LaunchedEffect(Unit) {
        if (chiediSubito && !concesso && !RubricaTelefono.giaChiesto(context)) {
            RubricaTelefono.segnaChiesto(context)
            richiesta.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    LaunchedEffect(testo, concesso, clienti) {
        contatti = emptyList()
        if (!concesso || testo.length < MIN_CARATTERI) return@LaunchedEffect
        delay(250) // aspetta che Pino smetta di digitare
        contatti = RubricaTelefono.cerca(context, testo, esclusi = clienti.map { it.telefono })
    }

    if (testo.length < MIN_CARATTERI) return
    Column {
        when {
            !concesso -> {
                TextButton(onClick = { richiesta.launch(Manifest.permission.READ_CONTACTS) }) {
                    Icon(Icons.Default.Person, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Cerca anche nella rubrica")
                }
                if (negato) {
                    Text(
                        "Accesso alla rubrica negato. Si attiva da Impostazioni › App › Terza Generazione Uomo › Autorizzazioni.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            contatti.isNotEmpty() -> {
                Text(
                    "Dalla rubrica",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
                contatti.forEach { c ->
                    ListItem(
                        leadingContent = { Icon(Icons.Default.Person, contentDescription = null) },
                        headlineContent = { Text(c.nomeCompleto) },
                        supportingContent = { Text(c.telefono) },
                        modifier = Modifier.clickable { onScelta(c) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
