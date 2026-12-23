package it.pino.barbiere

import it.pino.barbiere.domain.Adesso
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Schermata Adesso: precedente sopra, cliente corrente al centro, successivo sotto. */
class AdessoTest {
    private fun app(id: String, ora: String, vararg fasi: Fase) = Appuntamento(id, ora, "c", "s", "S", fasi.toList())
    private fun m(ora: String) = Orari.minuti(ora)

    private val mario = app("mario", "09:00", Fase(30, true))
    private val luca = app("luca", "10:00", Fase(15, true), Fase(30, false), Fase(15, true))
    private val giorgio = app("giorgio", "10:15", Fase(15, true))
    private val anna = app("anna", "11:30", Fase(30, true))
    private val giornata = listOf(anna, giorgio, mario, luca) // in disordine apposta

    @Test fun clienteInLavorazioneConPrecedenteESuccessivo() {
        val s = Adesso.situazione(giornata, m("10:05"))
        assertEquals(listOf("luca"), s.correnti.map { it.appuntamento.id })
        assertEquals(false, s.correnti.single().inPosa)
        assertEquals(m("10:15"), s.correnti.single().fineFase)
        assertEquals(m("11:00"), s.correnti.single().fine)
        assertEquals("mario", s.precedente?.id)
        assertEquals("giorgio", s.successivo?.id)
    }

    @Test fun dueClientiInsiemeUnoInPosa() {
        val s = Adesso.situazione(giornata, m("10:20"))
        assertEquals(listOf("luca", "giorgio"), s.correnti.map { it.appuntamento.id })
        assertTrue(s.correnti[0].inPosa)
        assertEquals(m("10:45"), s.correnti[0].fineFase)
        assertEquals("mario", s.precedente?.id)
        assertEquals("anna", s.successivo?.id)
    }

    @Test fun nessunoInNegozio() {
        // 11:10: Luca e Giorgio sono andati via, Anna arriva alle 11:30
        val s = Adesso.situazione(giornata, m("11:10"))
        assertTrue(s.correnti.isEmpty())
        assertEquals("giorgio", s.precedente?.id) // l'ultimo iniziato
        assertEquals("anna", s.successivo?.id)
        // un appuntamento finisce esattamente all'ora indicata: non è più corrente
        assertTrue(Adesso.situazione(giornata, m("09:30")).correnti.isEmpty())
    }

    @Test fun inizioEFineGiornata() {
        val prima = Adesso.situazione(giornata, m("08:00"))
        assertNull(prima.precedente)
        assertEquals("mario", prima.successivo?.id)
        val dopo = Adesso.situazione(giornata, m("19:00"))
        assertEquals("anna", dopo.precedente?.id)
        assertNull(dopo.successivo)
        val vuota = Adesso.situazione(emptyList(), m("10:00"))
        assertEquals(null to null, vuota.precedente to vuota.successivo)
    }
}
