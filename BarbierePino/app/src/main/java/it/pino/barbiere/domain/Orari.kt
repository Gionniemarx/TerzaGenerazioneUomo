package it.pino.barbiere.domain

import it.pino.barbiere.model.Fascia
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Orari {
    private val regexOra = Regex("""^([01]?\d|2[0-3]):[0-5]\d$""")
    private val formatoLungo = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ITALIAN)

    /** "09:30" -> 570 */
    fun minuti(hhmm: String): Int {
        val (h, m) = hhmm.trim().split(":").map { it.toInt() }
        return h * 60 + m
    }

    /** 570 -> "09:30" */
    fun testo(minuti: Int): String = String.format(Locale.ROOT, "%02d:%02d", minuti / 60, minuti % 60)

    fun valida(hhmm: String): Boolean = regexOra.matches(hhmm.trim())

    /**
     * Orario scritto con la tastiera numerica (che non ha i due punti) -> "HH:MM", o null.
     * Accetta "1250", "950", "12.50", "12,50", "12 50", "12:50", e solo l'ora: "9" = 09:00, "12" = 12:00.
     */
    fun daDigitato(testo: String): String? {
        val t = testo.trim().replace('.', ':').replace(',', ':').replace(' ', ':')
        val (h, m) = when {
            t.isEmpty() -> return null
            ':' in t -> {
                val parti = t.split(':')
                if (parti.size != 2 || parti[0].isEmpty()) return null
                parti[0] to parti[1].ifEmpty { "0" }
            }
            t.length <= 2 -> t to "0"
            t.length <= 4 -> t.dropLast(2) to t.takeLast(2)
            else -> return null
        }
        if (h.length > 2 || m.length > 2 || !h.all(Char::isDigit) || !m.all(Char::isDigit)) return null
        val ore = h.toInt()
        val minuti = m.toInt()
        if (ore > 23 || minuti > 59) return null
        return testo(ore * 60 + minuti)
    }

    /** "09:00-13:00, 16:00-20:00" -> fasce; null se il testo non è valido. */
    fun parseFasce(testo: String): List<Fascia>? {
        if (testo.isBlank()) return emptyList()
        val fasce = testo.split(",").map { pezzo ->
            val parti = pezzo.split("-")
            if (parti.size != 2) return null
            // come per "Altro orario": anche "9-13" o "0900-1300", senza i due punti
            val inizio = daDigitato(parti[0]) ?: return null
            val fine = daDigitato(parti[1]) ?: return null
            if (minuti(inizio) >= minuti(fine)) return null
            Fascia(inizio, fine)
        }.sortedBy { minuti(it.inizio) }
        // le fasce non devono sovrapporsi
        if (fasce.zipWithNext().any { (a, b) -> minuti(a.fine) > minuti(b.inizio) }) return null
        return fasce
    }

    fun formatFasce(fasce: List<Fascia>): String = fasce.joinToString(", ") { "${it.inizio}-${it.fine}" }

    fun dataLunga(data: LocalDate): String =
        data.format(formatoLungo).replaceFirstChar { it.titlecase(Locale.ITALIAN) }
}
