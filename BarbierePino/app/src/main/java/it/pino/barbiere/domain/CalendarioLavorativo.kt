package it.pino.barbiere.domain

import it.pino.barbiere.model.Chiusure
import it.pino.barbiere.model.Config
import it.pino.barbiere.model.Fascia
import java.time.LocalDate

data class StatoGiorno(val aperto: Boolean, val fasce: List<Fascia>, val motivo: String? = null)

/**
 * Priorità: eccezione (ferie / orario speciale) > festivo > settimana tipo.
 * Un'eccezione "aperto" permette anche un'apertura straordinaria in un giorno festivo.
 */
class CalendarioLavorativo(private val config: Config, private val chiusure: Chiusure) {

    fun stato(data: LocalDate): StatoGiorno {
        val iso = data.toString()
        chiusure.eccezioni.lastOrNull { iso >= it.dal && iso <= it.al }?.let { ecc ->
            return if (ecc.aperto && ecc.fasce.isNotEmpty()) {
                StatoGiorno(true, ecc.fasce, ecc.descrizione.ifBlank { "Orario speciale" })
            } else {
                StatoGiorno(false, emptyList(), ecc.descrizione.ifBlank { "Chiusura straordinaria" })
            }
        }
        Festivi.nome(data, chiusure.patrono)?.let { return StatoGiorno(false, emptyList(), it) }

        val tipo = config.settimanaTipo.firstOrNull { it.giorno == data.dayOfWeek.value }
        if (tipo == null || !tipo.aperto || tipo.fasce.isEmpty()) {
            return StatoGiorno(false, emptyList(), "Giorno di chiusura")
        }
        return StatoGiorno(true, tipo.fasce)
    }
}
