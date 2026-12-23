package it.pino.barbiere.data.backup

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Quando è stata fatta l'ultima copia manuale (zip). Sta nelle SharedPreferences, che non
 * finiscono né nel backup automatico né nella copia: è un'informazione di questo telefono.
 */
class ImpostazioniBackup(context: Context) {

    private val prefs = context.getSharedPreferences("copia_manuale", Context.MODE_PRIVATE)

    private val _ultimaCopia = MutableStateFlow(prefs.getLong(ULTIMA_COPIA, 0))
    /** Millisecondi dell'ultima copia esportata (0 = mai). */
    val ultimaCopia: StateFlow<Long> = _ultimaCopia.asStateFlow()

    fun copiaFatta() {
        val adesso = System.currentTimeMillis()
        prefs.edit().putLong(ULTIMA_COPIA, adesso).apply()
        _ultimaCopia.value = adesso
    }

    private companion object {
        const val ULTIMA_COPIA = "ultimaCopia"
    }
}
