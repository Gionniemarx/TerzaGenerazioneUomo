package it.pino.barbiere.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.content.ContextCompat
import it.pino.barbiere.domain.ContattoRubrica
import it.pino.barbiere.domain.Rubrica
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lettura della rubrica del telefono (solo lettura, permesso READ_CONTACTS).
 * I contatti non vengono copiati: diventano clienti solo quando Pino ne sceglie uno.
 */
object RubricaTelefono {

    fun permesso(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    private const val PREFERENZE = "rubrica"
    private const val CHIESTO = "permesso_chiesto"

    /** True se il permesso è già stato chiesto una volta (per non chiederlo a ogni prenotazione). */
    fun giaChiesto(context: Context): Boolean =
        context.getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE).getBoolean(CHIESTO, false)

    fun segnaChiesto(context: Context) =
        context.getSharedPreferences(PREFERENZE, Context.MODE_PRIVATE).edit().putBoolean(CHIESTO, true).apply()

    /** Contatti con numero il cui nome o numero contiene [testo]; esclusi i numeri in [esclusi]. */
    suspend fun cerca(
        context: Context,
        testo: String,
        esclusi: List<String> = emptyList(),
        limite: Int = 8,
    ): List<ContattoRubrica> = withContext(Dispatchers.IO) {
        if (testo.isBlank() || !permesso(context)) return@withContext emptyList()
        // CONTENT_FILTER_URI cerca sia nei nomi sia nei numeri, come il dialer
        val uri = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(testo.trim()))
        val righe = mutableListOf<Pair<String, String>>()
        try {
            context.contentResolver.query(
                uri,
                arrayOf(Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER),
                null, null,
                "${Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
            )?.use { c ->
                while (c.moveToNext() && righe.size < 200) {
                    righe += c.getString(0).orEmpty() to c.getString(1).orEmpty()
                }
            }
        } catch (e: SecurityException) {
            return@withContext emptyList()
        }
        Rubrica.contatti(righe, esclusi).take(limite)
    }
}
