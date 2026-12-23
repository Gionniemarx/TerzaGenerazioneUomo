package it.pino.barbiere.domain

import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fascia

/** Una parte della giornata (Mattina / Pomeriggio) con i suoi appuntamenti. */
data class SezioneAgenda(val nome: String, val fascia: Fascia?, val appuntamenti: List<Appuntamento>)

/** Nomi delle fasce e divisione dell'agenda in mattina e pomeriggio. */
object Fasce {

    private val INIZIO_POMERIGGIO = Orari.minuti("13:00")
    private val PAUSA_PRANZO = Orari.minuti("14:00")

    /** "Mattina" se inizia prima delle 13, "Pomeriggio" dopo; orario continuato = "Giornata". */
    fun nome(fascia: Fascia): String {
        val inizio = Orari.minuti(fascia.inizio)
        val fine = Orari.minuti(fascia.fine)
        return when {
            inizio >= INIZIO_POMERIGGIO -> "Pomeriggio"
            fine > PAUSA_PRANZO -> "Giornata"
            else -> "Mattina"
        }
    }

    /**
     * Divide gli appuntamenti nelle fasce del giorno in base all'ora di inizio.
     * Gli appuntamenti forzati fuori dalle fasce vanno in "Fuori orario" (solo se ce ne sono).
     */
    fun dividi(appuntamenti: List<Appuntamento>, fasce: List<Fascia>): List<SezioneAgenda> {
        val ordinati = appuntamenti.sortedBy { Orari.minuti(it.ora) }
        fun dentro(app: Appuntamento, f: Fascia): Boolean {
            val t = Orari.minuti(app.ora)
            return t >= Orari.minuti(f.inizio) && t < Orari.minuti(f.fine)
        }
        val sezioni = fasce.sortedBy { Orari.minuti(it.inizio) }
            .map { f -> SezioneAgenda(nome(f), f, ordinati.filter { dentro(it, f) }) }
        val fuori = ordinati.filter { app -> fasce.none { dentro(app, it) } }
        return if (fuori.isEmpty()) sezioni else sezioni + SezioneAgenda("Fuori orario", null, fuori)
    }
}
