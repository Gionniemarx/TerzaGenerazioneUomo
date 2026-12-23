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
}
