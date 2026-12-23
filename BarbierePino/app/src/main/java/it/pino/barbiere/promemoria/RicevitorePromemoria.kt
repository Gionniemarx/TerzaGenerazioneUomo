package it.pino.barbiere.promemoria

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import it.pino.barbiere.BarbiereApp
import it.pino.barbiere.data.StatoAbilitazione
import it.pino.barbiere.domain.Promemoria
import it.pino.barbiere.domain.Turno
import it.pino.barbiere.model.CanalePromemoria
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Riceve l'allarme dell'invio (e riavvio del telefono, aggiornamento dell'app, cambio d'ora)
 * e riprogramma sempre l'invio successivo.
 */
class RicevitorePromemoria : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as BarbiereApp
        val attesa = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val repo = app.repository
                if (!repo.attendiPronto()) return@launch
                if (intent.action == AZIONE_INVIO) {
                    val turno = intent.getStringExtra(InvioPromemoria.EXTRA_TURNO)
                        ?.let { runCatching { Turno.valueOf(it) }.getOrNull() }
                    if (turno != null) invia(context, app, turno)
                }
                InvioPromemoria.programma(context, repo)
            } finally {
                attesa.finish()
            }
        }
    }

    private suspend fun invia(context: Context, app: BarbiereApp, turno: Turno) {
        val repo = app.repository
        val imp = repo.config.value.promemoria
        if (!imp.attivo) return
        if (app.abilitazione.stato.value != StatoAbilitazione.ABILITATA) return // app non attivata: nessun invio
        val oggi = LocalDate.now()
        val voci = InvioPromemoria.elenco(repo, oggi, turno, Promemoria.oraInvio(imp, turno))
        if (voci.isEmpty()) return
        val titoloTurno = turno.etichetta.lowercase()
        when (imp.canale) {
            CanalePromemoria.SMS_AUTOMATICO -> {
                val inviati = InvioPromemoria.inviaTuttiSms(context, repo, oggi, voci)
                val mancati = voci.size - inviati
                InvioPromemoria.notifica(
                    context,
                    "Promemoria $titoloTurno: inviati $inviati SMS",
                    if (mancati == 0) voci.joinToString(", ") { it.cliente?.nome ?: "?" }
                    else "$mancati non inviati (nessun cellulare o SMS non partito): tocca per vedere",
                    turno,
                )
            }
            else -> InvioPromemoria.notifica(
                context,
                "Promemoria $titoloTurno: ${voci.size} clienti da avvisare",
                "Tocca per inviare: " + voci.joinToString(", ") { "${it.cliente?.nome ?: "?"} ${it.appuntamento.ora}" },
                turno,
            )
        }
    }

    companion object {
        const val AZIONE_INVIO = "it.pino.barbiere.PROMEMORIA"
    }
}
