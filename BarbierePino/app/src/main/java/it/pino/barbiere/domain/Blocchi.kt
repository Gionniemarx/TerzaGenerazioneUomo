package it.pino.barbiere.domain

import it.pino.barbiere.model.Appuntamento

/**
 * Un appuntamento disegnato come un unico riquadro accanto agli orari di una fascia.
 * [inizio] e [fine] sono in minuti, già tagliati ai bordi della fascia; [colonna] va da 0 a
 * [colonne] - 1: due clienti in negozio insieme (due poltrone) stanno affiancati.
 * [pose] sono gli intervalli (inizio, fine) in cui il cliente è in posa, anch'essi tagliati.
 */
data class Blocco(
    val appuntamento: Appuntamento,
    val inizio: Int,
    val fine: Int,
    val colonna: Int,
    val colonne: Int,
    val pose: List<Pair<Int, Int>>,
)

object Blocchi {

    /** Riquadri degli appuntamenti che toccano la fascia [inizioFascia, fineFascia). */
    fun disponi(appuntamenti: List<Appuntamento>, inizioFascia: Int, fineFascia: Int): List<Blocco> {
        data class Pezzo(val app: Appuntamento, val inizio: Int, val fine: Int, val pose: List<Pair<Int, Int>>)

        val pezzi = appuntamenti.mapNotNull { app ->
            val a = Orari.minuti(app.ora)
            val b = a + app.fasi.sumOf { it.minuti }
            val inizio = maxOf(a, inizioFascia)
            val fine = minOf(b, fineFascia)
            if (inizio >= fine) return@mapNotNull null
            val pose = mutableListOf<Pair<Int, Int>>()
            var t = a
            for (fase in app.fasi) {
                if (!fase.attiva) {
                    val p = maxOf(t, inizio) to minOf(t + fase.minuti, fine)
                    if (p.first < p.second) pose += p
                }
                t += fase.minuti
            }
            Pezzo(app, inizio, fine, pose)
        }.sortedWith(compareBy({ it.inizio }, { -it.fine }))

        // Gruppi di appuntamenti che si sovrappongono a catena: dentro un gruppo ognuno prende
        // la prima colonna libera, e tutti hanno la stessa larghezza (numero di colonne del gruppo).
        val risultato = mutableListOf<Blocco>()
        var gruppo = mutableListOf<Pair<Pezzo, Int>>()
        var fineGruppo = Int.MIN_VALUE

        fun chiudiGruppo() {
            val colonne = (gruppo.maxOfOrNull { it.second } ?: -1) + 1
            gruppo.forEach { (p, c) -> risultato += Blocco(p.app, p.inizio, p.fine, c, colonne, p.pose) }
            gruppo = mutableListOf()
        }

        for (p in pezzi) {
            if (p.inizio >= fineGruppo) {
                chiudiGruppo()
                fineGruppo = Int.MIN_VALUE
            }
            val occupate = gruppo.filter { (q, _) -> q.fine > p.inizio }.map { it.second }.toSet()
            val colonna = generateSequence(0) { it + 1 }.first { it !in occupate }
            gruppo += p to colonna
            fineGruppo = maxOf(fineGruppo, p.fine)
        }
        chiudiGruppo()
        return risultato
    }
}
