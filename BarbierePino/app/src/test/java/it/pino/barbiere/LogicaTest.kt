package it.pino.barbiere

import it.pino.barbiere.domain.CalendarioLavorativo
import it.pino.barbiere.domain.ConfigPredefinita
import it.pino.barbiere.domain.Festivi
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.domain.SlotCalculator
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Chiusure
import it.pino.barbiere.model.Eccezione
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogicaTest {
    private val cfg = ConfigPredefinita.crea()
    private val fasce = cfg.settimanaTipo[1].fasce // martedì
    private val taglio = cfg.servizi.first { it.id == "taglio" }
    private val barba = cfg.servizi.first { it.id == "barba" }
    private val colore = cfg.servizi.first { it.id == "colore" }

    private fun app(ora: String, s: it.pino.barbiere.model.Servizio) =
        Appuntamento(ora, ora, "c", s.id, s.nome, s.fasi)

    private fun liberi(s: it.pino.barbiere.model.Servizio, vararg esistenti: Appuntamento) =
        SlotCalculator.orariLiberi(s.fasi, esistenti.toList(), fasce, 2).map(Orari::testo)

    @Test fun giornataVuotaHa30OrariPerUnTaglio() {
        val orari = liberi(taglio)
        assertEquals(30, orari.size)
        assertTrue("12:30" in orari && "19:30" in orari)
        assertFalse("12:45" in orari)
    }

    @Test fun durantePosaSiPuoFareUnTaglio() {
        val orari = liberi(taglio, app("10:00", colore))
        assertTrue("10:15" in orari)
        assertFalse("10:00" in orari)
        assertFalse("10:30" in orari) // si sovrapporrebbe al risciacquo delle 10:45
    }

    @Test fun dueClientiInPosaRiempionoLePoltrone() {
        val problemi = SlotCalculator.problemi(
            Orari.minuti("10:30"), barba.fasi, listOf(app("10:00", colore), app("10:15", colore)), fasce, 2,
        )
        assertTrue("Nessuna postazione libera" in problemi)
    }

    @Test fun festiviEChiusure() {
        assertEquals(LocalDate.of(2026, 4, 5), Festivi.pasqua(2026))
        val cal = CalendarioLavorativo(cfg, Chiusure(eccezioni = listOf(Eccezione("f", "2026-08-10", "2026-08-22", "Ferie"))))
        assertFalse(cal.stato(LocalDate.of(2026, 4, 6)).aperto)   // Pasquetta
        assertFalse(cal.stato(LocalDate.of(2026, 11, 30)).aperto) // lunedì
        assertTrue(cal.stato(LocalDate.of(2026, 11, 24)).aperto)  // martedì
        assertEquals("Ferie", cal.stato(LocalDate.of(2026, 8, 12)).motivo)
    }
}
