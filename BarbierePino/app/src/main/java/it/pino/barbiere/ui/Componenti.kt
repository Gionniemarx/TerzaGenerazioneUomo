package it.pino.barbiere.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.font.FontWeight
import it.pino.barbiere.domain.IconeServizi
import it.pino.barbiere.domain.StatoGiorno
import java.time.format.DateTimeFormatter
import java.util.Locale
import it.pino.barbiere.model.Fascia
import it.pino.barbiere.model.Servizio
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Appuntamento
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Calendario; [selezionabile] decide quali giorni si possono toccare. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoData(
    iniziale: LocalDate,
    selezionabile: (LocalDate) -> Boolean = { true },
    onScelta: (LocalDate) -> Unit,
    onAnnulla: () -> Unit,
) {
    val stato = rememberDatePickerState(
        initialSelectedDateMillis = iniziale.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = selezionabile(daMillis(utcTimeMillis))
        },
    )
    DatePickerDialog(
        onDismissRequest = onAnnulla,
        confirmButton = {
            TextButton(onClick = { stato.selectedDateMillis?.let { onScelta(daMillis(it)) } }) { Text("Scegli") }
        },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    ) { DatePicker(state = stato) }
}

private fun daMillis(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
fun DialogoTesto(titolo: String, iniziale: String, onOk: (String) -> Unit, onAnnulla: () -> Unit) {
    var testo by remember { mutableStateOf(iniziale) }
    AlertDialog(
        onDismissRequest = onAnnulla,
        title = { Text(titolo) },
        text = { OutlinedTextField(testo, { testo = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onOk(testo.trim()) }, enabled = testo.isNotBlank()) { Text("Salva") } },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    )
}

@Composable
fun DialogoConferma(titolo: String, messaggio: String, azione: String, onOk: () -> Unit, onAnnulla: () -> Unit) {
    AlertDialog(
        onDismissRequest = onAnnulla,
        title = { Text(titolo) },
        text = { Text(messaggio) },
        confirmButton = { TextButton(onClick = onOk) { Text(azione) } },
        dismissButton = { TextButton(onClick = onAnnulla) { Text("Annulla") } },
    )
}

@Composable
fun TitoloSezione(testo: String) {
    Text(testo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

/** Orario libero (verde) e occupato (rosso) nella griglia di Prenota. */
val VerdeLibero = Color(0xFF2E7D32)
val RossoOccupato = Color(0xFFC62828)

/** Riquadro quadrato di un servizio: icona grande, nome e durata piccoli sotto. */
@Composable
fun RiquadroServizio(servizio: Servizio, selezionato: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colore = coloreDa(servizio.colore)
    val contenuto = if (selezionato) Color.White else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selezionato) colore else colore.copy(alpha = 0.12f),
        border = if (selezionato) null else BorderStroke(1.dp, colore.copy(alpha = 0.5f)),
        modifier = modifier.aspectRatio(1f),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(6.dp),
        ) {
            Icon(
                painterResource(IconeServizi.per(servizio).disegno()),
                contentDescription = null,
                tint = if (selezionato) Color.White else colore,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                servizio.nome, style = MaterialTheme.typography.labelMedium, color = contenuto,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text("${servizio.durata}'", style = MaterialTheme.typography.labelSmall, color = contenuto.copy(alpha = 0.75f))
        }
    }
}

private val formatoGiorno = DateTimeFormatter.ofPattern("EEEE", Locale.ITALIAN)
private val formatoData = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)

/**
 * Intestazione delle pagine a scorrimento (Agenda e Prenota): "Martedì" molto grande,
 * sotto "1 dicembre 2026" e gli orari di apertura. Toccando si apre il calendario.
 */
@Composable
fun IntestazioneGiorno(
    data: LocalDate,
    oggi: LocalDate,
    stato: StatoGiorno,
    onCalendario: () -> Unit,
    onOggi: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                data.format(formatoGiorno).replaceFirstChar { it.titlecase(Locale.ITALIAN) },
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = if (data == oggi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).clickable(onClick = onCalendario),
            )
            if (data != oggi) OutlinedButton(onClick = onOggi) { Text("Oggi") }
        }
        Text(
            data.format(formatoData),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.clickable(onClick = onCalendario),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (stato.aperto) "Aperto ${Orari.formatFasce(stato.fasce).replace("-", "–")}"
            else "Chiuso: ${stato.motivo}",
            style = MaterialTheme.typography.bodyMedium,
            color = if (stato.aperto) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
}

/** Intestazione di una parte della giornata, es. "Mattina   09:00–13:00". */
@Composable
fun TitoloFascia(nome: String, fascia: Fascia?) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Text(nome, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        if (fascia != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                "${fascia.inizio}–${fascia.fine}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun coloreDa(hex: String, predefinito: Color = Color(0xFF2E4A3F)): Color =
    try { Color(android.graphics.Color.parseColor(hex)) } catch (e: IllegalArgumentException) { predefinito }

/** "09:30–10:30" più le eventuali pose, es. "posa 09:45–10:15". */
fun descriviOrario(app: Appuntamento): Pair<String, String?> {
    val inizio = Orari.minuti(app.ora)
    var t = inizio
    val pose = mutableListOf<String>()
    for (fase in app.fasi) {
        if (!fase.attiva) pose += "posa ${Orari.testo(t)}–${Orari.testo(t + fase.minuti)}"
        t += fase.minuti
    }
    return "${app.ora}–${Orari.testo(t)}" to pose.takeIf { it.isNotEmpty() }?.joinToString(", ")
}

fun chiama(context: Context, numero: String) =
    avvia(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${numero.trim()}")))

fun apriWhatsApp(context: Context, numero: String) {
    var cifre = numero.filter { it.isDigit() }.removePrefix("00")
    if (cifre.length == 10 && cifre.startsWith("3")) cifre = "39$cifre" // cellulare italiano senza prefisso
    avvia(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cifre")))
}

private fun avvia(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Nessuna app disponibile per questa azione", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Limita l'ingrandimento del carattere di sistema a [massimo] dentro [contenuto]: serve dove
 * le altezze sono fisse in dp (griglia degli orari, barra in basso), altrimenti con il
 * carattere molto grande il testo va a capo o resta tagliato.
 */
@Composable
fun ScalaTestoMassima(massimo: Float, contenuto: @Composable () -> Unit) {
    val densita = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides
            Density(densita.density, densita.fontScale.coerceAtMost(massimo)),
        content = contenuto,
    )
}
