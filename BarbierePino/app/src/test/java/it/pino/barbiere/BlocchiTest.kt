package it.pino.barbiere

import it.pino.barbiere.domain.Blocchi
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Un riquadro per appuntamento accanto agli orari, affiancati quando i clienti sono insieme. */
class BlocchiTest {
    private val mattina = Orari.minuti("09:00") to Orari.minuti("13:00")

    private fun app(id: String, ora: String, vararg fasi: Fase) = Appuntamento(id, ora, "c", "s", "S", fasi.toList())
    private fun m(ora: String) = Orari.minuti(ora)
    private fun disponi(vararg a: Appuntamento) = Blocchi.disponi(a.toList(), mattina.first, mattina.second)

    @Test fun unTaglioDiTrentaMinutiEUnSoloRiquadro() {
        val b = disponi(app("t", "10:00", Fase(30, true))).single()
        assertEquals(m("10:00") to m("10:30"), b.inizio to b.fine)
        assertEquals(0 to 1, b.colonna to b.colonne)
        assertEquals(emptyList<Pair<Int, Int>>(), b.pose)
    }

    @Test fun clientiInsiemeStannoAffiancati() {
        val colore = app("c", "10:00", Fase(15, true), Fase(30, false), Fase(15, true))
        val barba = app("b", "10:15", Fase(15, true))
        val dopo = app("d", "11:00", Fase(30, true))
        val blocchi = disponi(colore, barba, dopo).associateBy { it.appuntamento.id }

        assertEquals(0 to 2, blocchi.getValue("c").let { it.colonna to it.colonne })
        assertEquals(1 to 2, blocchi.getValue("b").let { it.colonna to it.colonne })
        // l'appuntamento successivo, da solo, torna a tutta larghezza
        assertEquals(0 to 1, blocchi.getValue("d").let { it.colonna to it.colonne })
        // la posa del colore è segnata dentro il suo riquadro
        assertEquals(listOf(m("10:15") to m("10:45")), blocchi.getValue("c").pose)
    }

    @Test fun laColonnaLiberataVieneRiusata() {
        // A 09:00-10:00, B 09:00-09:30, C 09:30-10:00: C prende la colonna lasciata da B
        val blocchi = disponi(
            app("a", "09:00", Fase(60, true)),
            app("b", "09:00", Fase(30, true)),
            app("c", "09:30", Fase(30, true)),
        ).associateBy { it.appuntamento.id }
        assertEquals(0, blocchi.getValue("a").colonna)
        assertEquals(1, blocchi.getValue("b").colonna)
        assertEquals(1, blocchi.getValue("c").colonna)
        assertEquals(setOf(2), blocchi.values.map { it.colonne }.toSet())
    }

    @Test fun appuntamentiTagliatiAiBordiDellaFascia() {
        // forzato a cavallo della chiusura: si vede solo fino alle 13:00; quello del pomeriggio non c'è
        val blocchi = disponi(app("f", "12:45", Fase(45, true)), app("p", "16:00", Fase(30, true)))
        assertEquals(listOf(m("12:45") to m("13:00")), blocchi.map { it.inizio to it.fine })
    }
}
