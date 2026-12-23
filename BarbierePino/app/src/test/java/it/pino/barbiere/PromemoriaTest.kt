package it.pino.barbiere

import it.pino.barbiere.domain.Orari
import it.pino.barbiere.domain.Promemoria
import it.pino.barbiere.domain.Turno
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fascia
import it.pino.barbiere.model.Fase
import it.pino.barbiere.model.GiornoTipo
import it.pino.barbiere.model.ImpostazioniPromemoria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class PromemoriaTest {
    private fun app(id: String, ora: String, inviato: Boolean = false) =
        Appuntamento(id, ora, "c", "s", "Taglio", listOf(Fase(30, true)), promemoriaInviato = inviato)

    private val giornata = listOf(
        app("a", "09:00"), app("b", "09:15"), app("c", "11:00", inviato = true), app("d", "12:30"),
        app("e", "16:00"), app("f", "18:30"),
    )

    @Test fun mattinaSoloAppuntamentiDellaMattina() {
        val r = Promemoria.daAvvisare(giornata, Turno.MATTINA, Orari.minuti("08:30"), 30)
        assertEquals(listOf("a", "b", "d"), r.map { it.id }) // 09:00 esattamente 30' dopo: incluso; c già inviato
    }

    @Test fun saltaChiArrivaTroppoPresto() {
        val r = Promemoria.daAvvisare(giornata, Turno.MATTINA, Orari.minuti("08:50"), 30)
        assertEquals(listOf("d"), r.map { it.id })
    }

    @Test fun pomeriggio() {
        val r = Promemoria.daAvvisare(giornata, Turno.POMERIGGIO, Orari.minuti("15:30"), 30)
        assertEquals(listOf("e", "f"), r.map { it.id })
    }

    @Test fun testoConSegnaposto() {
        assertEquals(
            "Ciao Mario, alle 09:30 (Taglio)",
            Promemoria.testo("Ciao {nome}, alle {ora} ({servizio})", "Mario ", "09:30", "Taglio"),
        )
    }

    @Test fun cellulari() {
        assertEquals("393331234567", Promemoria.cellulare("333 123 4567"))
        assertEquals("393331234567", Promemoria.cellulare("+39 333 1234567"))
        assertEquals("393331234567", Promemoria.cellulare("0039 3331234567"))
        assertNull(Promemoria.cellulare("06 1234567"))
        assertNull(Promemoria.cellulare(""))
        assertEquals("447700900123", Promemoria.cellulare("+44 7700 900123"))
    }

    @Test fun contaSms() {
        assertEquals(1, Promemoria.numeroSms("a".repeat(160)))
        assertEquals(2, Promemoria.numeroSms("a".repeat(161)))
        assertEquals(1, Promemoria.numeroSms("Ciao è già"))  // è e à sono nell'alfabeto base
        assertEquals(2, Promemoria.numeroSms("✂".repeat(71)))
    }

    private val imp = ImpostazioniPromemoria(attivo = true)
    private val fasceNormali = listOf(Fascia("09:00", "13:00"), Fascia("16:00", "20:00"))
    // martedì–sabato aperto, lunedì e domenica chiusi
    private val fasce: (LocalDate) -> List<Fascia> = { d ->
        if (d.dayOfWeek == DayOfWeek.MONDAY || d.dayOfWeek == DayOfWeek.SUNDAY) emptyList() else fasceNormali
    }

    @Test fun prossimoInvioStessoGiorno() {
        val martedi = LocalDateTime.of(2026, 12, 22, 10, 0)
        val p = Promemoria.prossimoInvio(martedi, imp, fasce)!!
        assertEquals(LocalDateTime.of(2026, 12, 22, 15, 30), p.quando)
        assertEquals(Turno.POMERIGGIO, p.turno)
    }

    @Test fun prossimoInvioSaltaDomenicaELunedi() {
        val sabatoSera = LocalDateTime.of(2026, 12, 19, 21, 0)
        val p = Promemoria.prossimoInvio(sabatoSera, imp, fasce)!!
        assertEquals(LocalDateTime.of(2026, 12, 22, 8, 30), p.quando)
        assertEquals(Turno.MATTINA, p.turno)
    }

    @Test fun soloMattinaSeIlPomeriggioEChiuso() {
        val soloMattina: (LocalDate) -> List<Fascia> = { listOf(Fascia("09:00", "13:00")) }
        val p = Promemoria.prossimoInvio(LocalDateTime.of(2026, 12, 22, 10, 0), imp, soloMattina)!!
        assertEquals(LocalDateTime.of(2026, 12, 23, 8, 30), p.quando)
    }

    @Test fun disattivatoNessunInvio() {
        assertNull(Promemoria.prossimoInvio(LocalDateTime.now(), imp.copy(attivo = false), fasce))
    }

    @Test fun avvisiOrariSbagliati() {
        val settimana = listOf(GiornoTipo(2, true, fasceNormali))
        assertTrue(Promemoria.avvisi(imp, settimana).isEmpty())
        assertEquals(1, Promemoria.avvisi(imp.copy(oraMattina = "16:00", oraPomeriggio = "15:00"), settimana)
            .count { it.contains("dopo quello della mattina") })
        assertTrue(Promemoria.avvisi(imp.copy(oraMattina = "13:30"), settimana).any { it.contains("chiusura della mattina") })
        assertTrue(Promemoria.avvisi(imp.copy(oraPomeriggio = "20:30"), settimana).any { it.contains("dopo la chiusura") })
    }
}
