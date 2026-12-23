package it.pino.barbiere.domain

import it.pino.barbiere.model.Appuntamento

/** Un cliente in negozio adesso: se è in posa e quando finisce la fase in corso e il servizio. */
data class InCorso(val appuntamento: Appuntamento, val inPosa: Boolean, val fineFase: Int, val fine: Int)

/**
 * La situazione della giornata in questo momento:
 * [correnti] i clienti in negozio (anche due, sulle due poltrone), [precedente] l'ultimo
 * cliente iniziato prima, [successivo] il primo che deve ancora arrivare.
 */
data class Situazione(
    val precedente: Appuntamento?,
    val correnti: List<InCorso>,
    val successivo: Appuntamento?,
)

object Adesso {

    fun situazione(appuntamenti: List<Appuntamento>, adesso: Int): Situazione {
        val ordinati = appuntamenti.sortedWith(compareBy({ Orari.minuti(it.ora) }, { it.id }))
        val correnti = ordinati.mapNotNull { inCorso(it, adesso) }
        val idCorrenti = correnti.map { it.appuntamento.id }.toSet()
        val precedente = ordinati.lastOrNull { it.id !in idCorrenti && Orari.minuti(it.ora) <= adesso }
        val successivo = ordinati.firstOrNull { it.id !in idCorrenti && Orari.minuti(it.ora) > adesso }
        return Situazione(precedente, correnti, successivo)
    }

    /** Null se a [adesso] il cliente non è in negozio. */
    fun inCorso(app: Appuntamento, adesso: Int): InCorso? {
        var t = Orari.minuti(app.ora)
        val fine = t + app.fasi.sumOf { it.minuti }
        if (adesso < t || adesso >= fine) return null
        for (fase in app.fasi) {
            if (adesso < t + fase.minuti) return InCorso(app, !fase.attiva, t + fase.minuti, fine)
            t += fase.minuti
        }
        return null
    }
}
