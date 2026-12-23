package it.pino.barbiere.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.domain.Promemoria
import it.pino.barbiere.model.CanalePromemoria
import it.pino.barbiere.model.ImpostazioniPromemoria
import it.pino.barbiere.promemoria.InvioPromemoria
import it.pino.barbiere.promemoria.Sim
import kotlinx.coroutines.launch

private val nomiCanali = mapOf(
    CanalePromemoria.SMS_AUTOMATICO to ("SMS automatico" to "Partono da soli all'orario dell'invio."),
    CanalePromemoria.SMS_CON_CONFERMA to ("SMS con conferma" to "Arriva una notifica: premi Invia e partono tutti."),
    CanalePromemoria.WHATSAPP to ("WhatsApp" to "Arriva una notifica: le chat si aprono una dopo l'altra, premi Invia in ognuna."),
)

/** Admin › Promemoria: attivazione, canale, orari degli invii, testo, SIM. */
@Composable
fun AdminPromemoria() {
    val repo = LocalRepository.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by repo.config.collectAsState()
    val imp = config.promemoria

    var attivo by remember(imp) { mutableStateOf(imp.attivo) }
    var canale by remember(imp) { mutableStateOf(imp.canale) }
    var oraMattina by remember(imp) { mutableStateOf(imp.oraMattina) }
    var oraPomeriggio by remember(imp) { mutableStateOf(imp.oraPomeriggio) }
    var salta by remember(imp) { mutableStateOf(imp.saltaEntroMinuti.toString()) }
    var testo by remember(imp) { mutableStateOf(imp.testo) }
    var sim by remember(imp) { mutableStateOf(imp.sim) }
    var simDisponibili by remember { mutableStateOf(InvioPromemoria.sim(context)) }

    val permessi = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { esito ->
        if (esito[Manifest.permission.SEND_SMS] == false)
            Toast.makeText(context, "Senza il permesso SMS i promemoria non partono", Toast.LENGTH_LONG).show()
        if (esito[Manifest.permission.READ_PHONE_STATE] == true) simDisponibili = InvioPromemoria.sim(context)
    }

    val mattinaOk = Orari.daDigitato(oraMattina)
    val pomeriggioOk = Orari.daDigitato(oraPomeriggio)
    val saltaOk = salta.toIntOrNull()?.takeIf { it in 0..240 }
    val anteprima = Promemoria.testo(testo, "Mario", "09:30", "Taglio")
    val bozza = ImpostazioniPromemoria(
        attivo, canale, mattinaOk ?: imp.oraMattina, pomeriggioOk ?: imp.oraPomeriggio, saltaOk ?: 30, testo, sim,
    )
    val avvisi = Promemoria.avvisi(bozza, config.settimanaTipo)

    Text(
        "Due invii al giorno: la mattina ai clienti della mattina, il pomeriggio a quelli del pomeriggio. " +
            "Nei giorni chiusi non parte nulla.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Text("Promemoria ai clienti", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(checked = attivo, onCheckedChange = { attivo = it })
    }

    Text("Come inviarli", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    CanalePromemoria.entries.forEach { c ->
        val (nome, spiegazione) = nomiCanali.getValue(c)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().selectable(selected = canale == c, onClick = { canale = c }),
        ) {
            RadioButton(selected = canale == c, onClick = { canale = c })
            Column {
                Text(nome)
                Text(spiegazione, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    Row(Modifier.padding(top = 12.dp)) {
        OutlinedTextField(
            oraMattina, { oraMattina = it }, label = { Text("Invio mattina") }, singleLine = true,
            isError = mattinaOk == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            oraPomeriggio, { oraPomeriggio = it }, label = { Text("Invio pomeriggio") }, singleLine = true,
            isError = pomeriggioOk == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }
    OutlinedTextField(
        salta, { salta = it.filter(Char::isDigit) }, singleLine = true,
        label = { Text("Non avvisare chi arriva entro (minuti dall'invio)") },
        isError = saltaOk == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    avvisi.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

    OutlinedTextField(
        testo, { testo = it }, label = { Text("Testo del messaggio") },
        supportingText = { Text("{nome}, {ora} e {servizio} vengono sostituiti") },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    Text("Esempio: $anteprima", style = MaterialTheme.typography.bodySmall)
    if (canale != CanalePromemoria.WHATSAPP) {
        val n = Promemoria.numeroSms(anteprima)
        Text(
            if (n == 1) "1 SMS per cliente" else "$n SMS per cliente (testo lungo o con simboli speciali)",
            style = MaterialTheme.typography.bodySmall,
            color = if (n == 1) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        SceltaSim(sim, simDisponibili, onScelta = { sim = it }) {
            permessi.launch(arrayOf(Manifest.permission.READ_PHONE_STATE))
        }
    }

    Button(
        onClick = {
            if (mattinaOk == null || pomeriggioOk == null || saltaOk == null) {
                Toast.makeText(context, "Controlla gli orari", Toast.LENGTH_SHORT).show()
                return@Button
            }
            if (testo.isBlank()) {
                Toast.makeText(context, "Scrivi il testo del messaggio", Toast.LENGTH_SHORT).show()
                return@Button
            }
            if (avvisi.isNotEmpty()) {
                Toast.makeText(context, avvisi.first(), Toast.LENGTH_LONG).show()
                return@Button
            }
            if (attivo) {
                val richiesti = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
                    if (canale != CanalePromemoria.WHATSAPP) add(Manifest.permission.SEND_SMS)
                }
                if (richiesti.isNotEmpty()) permessi.launch(richiesti.toTypedArray())
            }
            scope.launch {
                repo.salvaConfig(config.copy(promemoria = bozza.copy(oraMattina = mattinaOk, oraPomeriggio = pomeriggioOk)))
                Toast.makeText(context, "Promemoria salvati", Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) { Text("Salva promemoria") }

    OutlinedButton(onClick = { apriPromemoria(context) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("Apri l'elenco di oggi")
    }
}

@Composable
private fun SceltaSim(scelta: Int, disponibili: List<Sim>, onScelta: (Int) -> Unit, onChiediPermesso: () -> Unit) {
    Text("SIM per gli SMS", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
    if (disponibili.size < 2) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (disponibili.isEmpty()) "Quella predefinita del telefono" else disponibili.single().nome,
                modifier = Modifier.weight(1f),
            )
            if (disponibili.isEmpty()) OutlinedButton(onClick = onChiediPermesso) { Text("Cerca SIM") }
        }
        return
    }
    (listOf(Sim(-1, "Quella predefinita del telefono")) + disponibili).forEach { s ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().selectable(selected = scelta == s.id, onClick = { onScelta(s.id) }),
        ) {
            RadioButton(selected = scelta == s.id, onClick = { onScelta(s.id) })
            Text(s.nome)
        }
    }
}
