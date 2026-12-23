package it.pino.barbiere

import it.pino.barbiere.domain.Orari
import it.pino.barbiere.model.Fascia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Orari scritti con la tastiera numerica, che non ha i due punti. */
class OrariTest {

    @Test fun orariSenzaDuePunti() {
        assertEquals("12:50", Orari.daDigitato("1250"))
        assertEquals("09:50", Orari.daDigitato("950"))
        assertEquals("09:00", Orari.daDigitato("9"))
        assertEquals("12:00", Orari.daDigitato("12"))
        assertEquals("00:05", Orari.daDigitato("005"))
    }

    @Test fun separatoriDiversi() {
        assertEquals("12:50", Orari.daDigitato("12.50"))
        assertEquals("12:50", Orari.daDigitato("12,50"))
        assertEquals("12:50", Orari.daDigitato("12 50"))
        assertEquals("12:50", Orari.daDigitato("12:50"))
        assertEquals("09:05", Orari.daDigitato(" 9.05 "))
        assertEquals("12:00", Orari.daDigitato("12."))
    }

    @Test fun orariNonValidi() {
        listOf("", "  ", "2460", "1275", "12345", "ab", "1:2:3", ":30", "12:5x", "25")
            .forEach { assertNull(it, Orari.daDigitato(it)) }
    }

    @Test fun fasceScritteVeloci() {
        val attese = listOf(Fascia("09:00", "13:00"), Fascia("16:00", "20:00"))
        assertEquals(attese, Orari.parseFasce("09:00-13:00, 16:00-20:00"))
        assertEquals(attese, Orari.parseFasce("9-13, 16-20"))
        assertEquals(attese, Orari.parseFasce("0900-1300,1600-2000"))
        assertEquals(attese, Orari.parseFasce("16.00-20.00, 9.00-13.00")) // riordinate
        assertNull(Orari.parseFasce("13-9"))
        assertNull(Orari.parseFasce("9-13, 12-15")) // sovrapposte
    }
}
