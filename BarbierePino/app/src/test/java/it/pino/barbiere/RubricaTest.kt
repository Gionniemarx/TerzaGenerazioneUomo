package it.pino.barbiere

import it.pino.barbiere.domain.ContattoRubrica
import it.pino.barbiere.domain.Rubrica
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubricaTest {

    @Test
    fun `numeri scritti in modi diversi hanno la stessa chiave`() {
        val attesa = "3331234567"
        listOf("+39 333 123 4567", "0039 3331234567", "333-123.4567", "393331234567", "(333) 1234567")
            .forEach { assertEquals(it, attesa, Rubrica.chiave(it)) }
    }

    @Test
    fun `numeri fissi e stranieri restano distinti`() {
        assertEquals("0612345678", Rubrica.chiave("06 1234 5678"))
        assertEquals("0612345678", Rubrica.chiave("+39 06 1234 5678"))
        assertEquals("447700900123", Rubrica.chiave("+44 7700 900123"))
        assertFalse(Rubrica.stessoNumero("+44 7700 900123", "7700900123"))
        assertFalse(Rubrica.stessoNumero("", ""))
        assertTrue(Rubrica.stessoNumero("+393331234567", "333 1234567"))
    }

    @Test
    fun `nome diviso in nome e cognome`() {
        assertEquals("Mario" to "Rossi", Rubrica.dividiNome("Mario Rossi"))
        assertEquals("Gian" to "Luca De Santis", Rubrica.dividiNome("  Gian  Luca De Santis "))
        assertEquals("Mario" to "", Rubrica.dividiNome("Mario"))
    }

    @Test
    fun `contatti senza doppioni e senza clienti gia presenti`() {
        val righe = listOf(
            "Mario Rossi" to "+39 333 1234567",
            "Mario Rossi" to "3331234567",        // stesso numero, altra forma
            "Luca Bianchi" to "347 7654321",      // già cliente
            "Senza numero" to "",
            "" to "320 1112223",                  // senza nome: si usa il numero
        )
        val esito = Rubrica.contatti(righe, esclusi = listOf("+393477654321"))
        assertEquals(
            listOf(
                ContattoRubrica("Mario", "Rossi", "+39 333 1234567"),
                ContattoRubrica("320", "1112223", "320 1112223"),
            ),
            esito,
        )
    }
}
