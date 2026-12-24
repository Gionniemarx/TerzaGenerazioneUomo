package it.pino.barbiere

import it.pino.barbiere.domain.Abilitazione
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilitazioneTest {

    @Test fun maiuscoleESpaziNonContano() {
        assertEquals(Abilitazione.impronta("mario.rossi@gmail.com"), Abilitazione.impronta("  Mario.Rossi@Gmail.com "))
    }

    @Test fun gestoreAbilitatoAncheSenzaRete() {
        assertTrue(Abilitazione.abilitata("gionniemarx@gmail.com", Abilitazione.INTERNI))
        assertFalse(Abilitazione.abilitata("qualcuno@gmail.com", Abilitazione.INTERNI))
    }

    @Test fun letturaDellaLista() {
        val mario = Abilitazione.impronta("mario@gmail.com")
        val testo = """
            # account abilitati
            $mario   # Mario
            riga sbagliata
            ${Abilitazione.impronta("luca@gmail.com").uppercase()}

        """.trimIndent()
        val lista = Abilitazione.leggiLista(testo)
        assertTrue(Abilitazione.abilitata("Mario@gmail.com", lista))
        assertTrue(Abilitazione.abilitata("luca@gmail.com", lista))
        assertEquals(2, lista.size) // anche la riga in maiuscolo vale
        assertTrue(Abilitazione.leggiLista("# vuota\n").isEmpty())
        assertTrue(Abilitazione.leggiLista("404: Not Found").isEmpty())
    }

    @Test fun soloIlGestore() {
        assertTrue(Abilitazione.gestore("GionnieMarx@gmail.com "))
        assertFalse(Abilitazione.gestore("pinointurr@gmail.com"))
        assertFalse(Abilitazione.gestore(null))
    }

    private val lista = """
        # account abilitati
        ${Abilitazione.impronta("gionniemarx@gmail.com")}   # Gionnie
        ${Abilitazione.impronta("pinointurr@gmail.com")}   # Pino
    """.trimIndent()

    @Test fun vociConNome() {
        val voci = Abilitazione.voci(lista)
        assertEquals(listOf("Gionnie", "Pino"), voci.map { it.nome })
    }

    @Test fun aggiungiSenzaScrivereLEmail() {
        val nuovo = Abilitazione.aggiungi(lista, "Marco@Gmail.com", "Marco #2")!!
        assertTrue(Abilitazione.abilitata("marco@gmail.com", Abilitazione.leggiLista(nuovo)))
        assertFalse(nuovo.contains("marco@gmail.com", ignoreCase = true))
        assertTrue(nuovo.startsWith(lista)) // il resto della lista non cambia
        assertEquals("Marco  2", Abilitazione.voci(nuovo).last().nome)
        assertEquals(null, Abilitazione.aggiungi(nuovo, "marco@gmail.com", "di nuovo"))
    }

    @Test fun aggiungiAListaVuota() {
        val nuovo = Abilitazione.aggiungi("", "a@b.it", "A")!!
        assertTrue(nuovo.startsWith("# account abilitati\n"))
        assertEquals(1, Abilitazione.voci(nuovo).size)
    }

    @Test fun togli() {
        val pino = Abilitazione.impronta("pinointurr@gmail.com")
        val nuovo = Abilitazione.togli(lista, pino)
        assertEquals(listOf("Gionnie"), Abilitazione.voci(nuovo).map { it.nome })
        assertTrue(nuovo.startsWith("# account abilitati"))
    }

    @Test fun email() {
        assertTrue(Abilitazione.emailValida(" mario.rossi@gmail.com "))
        assertFalse(Abilitazione.emailValida("mario"))
        assertFalse(Abilitazione.emailValida("mario@gmail"))
    }
}
