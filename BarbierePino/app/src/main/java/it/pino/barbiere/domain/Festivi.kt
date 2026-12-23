package it.pino.barbiere.domain

import it.pino.barbiere.model.GiornoMese
import java.time.LocalDate

/** Festività nazionali italiane, calcolate senza bisogno di file. */
object Festivi {

    /** Domenica di Pasqua (algoritmo di Meeus/Jones/Butcher, calendario gregoriano). */
    fun pasqua(anno: Int): LocalDate {
        val a = anno % 19
        val b = anno / 100
        val c = anno % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val mese = (h + l - 7 * m + 114) / 31
        val giorno = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(anno, mese, giorno)
    }

    fun nazionali(anno: Int): Map<LocalDate, String> {
        val pasqua = pasqua(anno)
        val mappa = mutableMapOf(
            LocalDate.of(anno, 1, 1) to "Capodanno",
            LocalDate.of(anno, 1, 6) to "Epifania",
            pasqua to "Pasqua",
            pasqua.plusDays(1) to "Lunedì dell'Angelo",
            LocalDate.of(anno, 4, 25) to "Festa della Liberazione",
            LocalDate.of(anno, 5, 1) to "Festa del Lavoro",
            LocalDate.of(anno, 6, 2) to "Festa della Repubblica",
            LocalDate.of(anno, 8, 15) to "Ferragosto",
            LocalDate.of(anno, 11, 1) to "Ognissanti",
            LocalDate.of(anno, 12, 8) to "Immacolata",
            LocalDate.of(anno, 12, 25) to "Natale",
            LocalDate.of(anno, 12, 26) to "Santo Stefano",
        )
        // San Francesco, festa nazionale ripristinata dal 2026.
        if (anno >= 2026) mappa[LocalDate.of(anno, 10, 4)] = "San Francesco d'Assisi"
        return mappa
    }

    /** Nome della festività se [data] è festiva, altrimenti null. */
    fun nome(data: LocalDate, patrono: GiornoMese?): String? {
        if (patrono != null && data.dayOfMonth == patrono.giorno && data.monthValue == patrono.mese) {
            return patrono.nome.ifBlank { "Santo patrono" }
        }
        return nazionali(data.year)[data]
    }
}
