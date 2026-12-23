package it.pino.barbiere.domain

import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fase
import it.pino.barbiere.model.Fascia

/**
 * Calcola gli orari in cui un servizio può iniziare.
 * Vincoli:
 *  1. le fasi attive non si sovrappongono (Pino ha due mani sole);
 *  2. in ogni minuto i clienti presenti (in lavorazione o in posa) sono meno delle postazioni;
 *  3. il servizio inizia e finisce dentro la stessa fascia di apertura.
 */
object SlotCalculator {
    private const val MINUTI_GIORNO = 24 * 60

    /** Occupazione minuto per minuto della giornata. */
    class Occupazione(appuntamenti: List<Appuntamento>) {
        val pino = BooleanArray(MINUTI_GIORNO)
        val presenti = IntArray(MINUTI_GIORNO)

        init {
            for (app in appuntamenti) {
                var t = Orari.minuti(app.ora)
                for (fase in app.fasi) {
                    for (m in t until minOf(t + fase.minuti, MINUTI_GIORNO)) {
                        if (fase.attiva) pino[m] = true
                        presenti[m]++
                    }
                    t += fase.minuti
                }
            }
        }
    }

    /** Elenco dei problemi se il servizio iniziasse a [inizio]; lista vuota = si può prenotare. */
    fun problemi(
        inizio: Int,
        fasi: List<Fase>,
        esistenti: List<Appuntamento>,
        fasce: List<Fascia>,
        postazioni: Int,
    ): List<String> = problemi(inizio, fasi, Occupazione(esistenti), fasce, postazioni)

    private fun problemi(
        inizio: Int,
        fasi: List<Fase>,
        occ: Occupazione,
        fasce: List<Fascia>,
        postazioni: Int,
    ): List<String> {
        val risultato = mutableListOf<String>()
        val fine = inizio + fasi.sumOf { it.minuti }
        if (fine > MINUTI_GIORNO) return listOf("Il servizio finirebbe dopo mezzanotte")

        val dentroFascia = fasce.any { Orari.minuti(it.inizio) <= inizio && fine <= Orari.minuti(it.fine) }
        if (!dentroFascia) {
            val fasciaInizio = fasce.firstOrNull { Orari.minuti(it.inizio) <= inizio && inizio < Orari.minuti(it.fine) }
            risultato += if (fasciaInizio != null) {
                "Fuori dall'orario di apertura: finirebbe alle ${Orari.testo(fine)}, dopo le ${fasciaInizio.fine}"
            } else "Fuori dall'orario di apertura"
        }

        var manoOccupata = false
        var poltroneOccupate = false
        var t = inizio
        for (fase in fasi) {
            for (m in t until t + fase.minuti) {
                if (fase.attiva && occ.pino[m]) manoOccupata = true
                if (occ.presenti[m] >= postazioni) poltroneOccupate = true
            }
            t += fase.minuti
        }
        if (manoOccupata) risultato += "Pino è già impegnato con un altro cliente"
        if (poltroneOccupate) risultato += "Nessuna postazione libera"
        return risultato
    }

    /** Un orario della griglia: libero se non ha problemi e non è già passato. */
    data class OrarioGriglia(val minuti: Int, val problemi: List<String>, val passato: Boolean = false) {
        val libero: Boolean get() = problemi.isEmpty() && !passato
    }

    /** Orari di una fascia (es. Mattina 09:00–13:00). */
    data class SezioneGriglia(val nome: String, val fascia: Fascia, val orari: List<OrarioGriglia>)

    /**
     * Tutti gli orari di inizio di ogni fascia, a passi di [granularita], liberi e non:
     * a differenza di [orariLiberi] non nasconde niente, così la UI li colora.
     */
    fun griglia(
        fasi: List<Fase>,
        esistenti: List<Appuntamento>,
        fasce: List<Fascia>,
        postazioni: Int,
        granularita: Int = 15,
    ): List<SezioneGriglia> {
        if (fasi.isEmpty() || granularita <= 0) return emptyList()
        val occ = Occupazione(esistenti)
        return fasce.sortedBy { Orari.minuti(it.inizio) }.map { fascia ->
            val orari = mutableListOf<OrarioGriglia>()
            var t = Orari.minuti(fascia.inizio)
            while (t < Orari.minuti(fascia.fine)) {
                val p = if (postazioni <= 0) listOf("Nessuna postazione attiva")
                else problemi(t, fasi, occ, fasce, postazioni)
                orari += OrarioGriglia(t, p)
                t += granularita
            }
            SezioneGriglia(Fasce.nome(fascia), fascia, orari)
        }
    }

    /** Appuntamenti presenti in negozio (lavoro o posa) tra [inizio] e [inizio] + [durata]. */
    fun sovrapposti(inizio: Int, durata: Int, esistenti: List<Appuntamento>): List<Appuntamento> =
        esistenti.filter { app ->
            val a = Orari.minuti(app.ora)
            val b = a + app.fasi.sumOf { it.minuti }
            a < inizio + durata && inizio < b
        }.sortedBy { Orari.minuti(it.ora) }

    /** Orari di inizio validi (in minuti dalla mezzanotte), a passi di [granularita]. */
    fun orariLiberi(
        fasi: List<Fase>,
        esistenti: List<Appuntamento>,
        fasce: List<Fascia>,
        postazioni: Int,
        granularita: Int = 15,
    ): List<Int> {
        if (fasi.isEmpty() || postazioni <= 0 || granularita <= 0) return emptyList()
        val occ = Occupazione(esistenti)
        val durata = fasi.sumOf { it.minuti }
        val liberi = mutableListOf<Int>()
        for (fascia in fasce.sortedBy { Orari.minuti(it.inizio) }) {
            val fine = Orari.minuti(fascia.fine)
            var t = Orari.minuti(fascia.inizio)
            while (t + durata <= fine) {
                if (problemi(t, fasi, occ, fasce, postazioni).isEmpty()) liberi += t
                t += granularita
            }
        }
        return liberi
    }
}
