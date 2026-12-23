package it.pino.barbiere

import android.content.Intent
import android.os.Bundle
import it.pino.barbiere.domain.Turno
import it.pino.barbiere.promemoria.InvioPromemoria
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import it.pino.barbiere.data.StatoAbilitazione
import it.pino.barbiere.data.StatoAvvio
import it.pino.barbiere.ui.SchermataAbilitazione
import it.pino.barbiere.ui.LocalRepository
import it.pino.barbiere.ui.Navigazione
import it.pino.barbiere.ui.SchermataBenvenuto
import it.pino.barbiere.ui.TemaBarbiere

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        leggiApertura(intent)
        val app = application as BarbiereApp
        val repository = app.repository
        setContent {
            TemaBarbiere {
                CompositionLocalProvider(LocalRepository provides repository) {
                    val avvio by repository.avvio.collectAsState()
                    val abilitazione by app.abilitazione.stato.collectAsState()
                    if (abilitazione != StatoAbilitazione.ABILITATA) SchermataAbilitazione(app.abilitazione)
                    else when (avvio) {
                        StatoAvvio.PRONTO -> Navigazione()
                        StatoAvvio.PRIMO_AVVIO -> SchermataBenvenuto()
                        StatoAvvio.CARICAMENTO -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leggiApertura(intent)
    }

    /** Notifica dei promemoria: apre la schermata Promemoria. */
    private fun leggiApertura(intent: Intent?) {
        val rotta = intent?.getStringExtra(InvioPromemoria.EXTRA_APRI) ?: return
        val turno = intent.getStringExtra(InvioPromemoria.EXTRA_TURNO)?.let { runCatching { Turno.valueOf(it) }.getOrNull() }
        (application as BarbiereApp).apertura.value = rotta to turno
        intent.removeExtra(InvioPromemoria.EXTRA_APRI)
    }
}
