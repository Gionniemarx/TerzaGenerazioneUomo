package it.pino.barbiere.data

import android.accounts.AccountManager
import android.content.Context
import it.pino.barbiere.domain.Abilitazione
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class StatoAbilitazione { ABILITATA, DA_ATTIVARE }

enum class EsitoAttivazione { ABILITATA, NON_ABILITATA, SENZA_RETE }

/**
 * Attivazione dell'app su questo telefono con un account Google abilitato.
 * La lista online si legge solo all'attivazione; poi l'app funziona offline per sempre,
 * finché quell'account resta sul telefono.
 *
 * L'attivazione sta nelle SharedPreferences, che non finiscono nel backup né nella copia zip:
 * su un telefono nuovo (o dopo una reinstallazione) si attiva di nuovo.
 */
class GestoreAbilitazione(private val context: Context) {

    private val prefs = context.getSharedPreferences("abilitazione", Context.MODE_PRIVATE)

    private val _stato = MutableStateFlow(statoIniziale())
    val stato: StateFlow<StatoAbilitazione> = _stato.asStateFlow()

    /** Email dell'account con cui l'app è stata attivata (null = mai attivata). */
    val emailAttivata: String? get() = prefs.getString(EMAIL, null)

    private fun statoIniziale(): StatoAbilitazione {
        val email = prefs.getString(EMAIL, null) ?: return StatoAbilitazione.DA_ATTIVARE
        val impronta = prefs.getString(IMPRONTA, null)
        val valida = impronta == Abilitazione.impronta(email) && accountPresente(email)
        return if (valida) StatoAbilitazione.ABILITATA else StatoAbilitazione.DA_ATTIVARE
    }

    /** L'account è ancora sul telefono? (visibile all'app perché scelto con il selettore di Android) */
    private fun accountPresente(email: String): Boolean = try {
        AccountManager.get(context).getAccountsByType(TIPO_GOOGLE).any { it.name.equals(email, ignoreCase = true) }
    } catch (e: Exception) {
        false
    }

    /** Verifica [email] (appena scelta da Pino) e, se abilitata, attiva l'app. */
    suspend fun attiva(email: String): EsitoAttivazione {
        val impronta = Abilitazione.impronta(email)
        // già attivata con questo account (es. l'account era stato tolto e rimesso): niente rete
        val giaAttivata = prefs.getString(IMPRONTA, null) == impronta
        val esito = when {
            giaAttivata || impronta in Abilitazione.INTERNI -> EsitoAttivazione.ABILITATA
            else -> {
                val lista = scaricaLista() ?: return EsitoAttivazione.SENZA_RETE
                if (impronta in lista) EsitoAttivazione.ABILITATA else EsitoAttivazione.NON_ABILITATA
            }
        }
        if (esito == EsitoAttivazione.ABILITATA) {
            prefs.edit().putString(EMAIL, email.trim()).putString(IMPRONTA, impronta).apply()
            _stato.value = StatoAbilitazione.ABILITATA
        }
        return esito
    }

    /** Impronte della lista online, o null se la rete non c'è o il file non risponde. */
    private suspend fun scaricaLista(): Set<String>? = withContext(Dispatchers.IO) {
        try {
            // parametro casuale: evita copie vecchie della lista nelle cache
            val url = URL(Abilitazione.INDIRIZZO_LISTA + "?t=" + System.currentTimeMillis())
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.useCaches = false
            try {
                if (conn.responseCode != 200) null
                else Abilitazione.leggiLista(conn.inputStream.bufferedReader().use { it.readText() })
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        const val TIPO_GOOGLE = "com.google"
        private const val EMAIL = "email"
        private const val IMPRONTA = "impronta"
    }
}
