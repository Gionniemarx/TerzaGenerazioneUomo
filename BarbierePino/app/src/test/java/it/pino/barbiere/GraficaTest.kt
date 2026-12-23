package it.pino.barbiere

import it.pino.barbiere.domain.ConfigPredefinita
import it.pino.barbiere.domain.Fasce
import it.pino.barbiere.domain.IconaServizio
import it.pino.barbiere.domain.IconeServizi
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.domain.SlotCalculator
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fascia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Logica dietro le novità grafiche: icone, fasce, griglia degli orari. */
class GraficaTest {
    private val cfg = ConfigPredefinita.crea()
    private val fasce = listOf(Fascia("09:00", "13:00"), Fascia("16:00", "20:00"))
    private val taglio = cfg.servizi.first { it.id == "taglio" }

    private fun app(ora: String, id: String = ora) =
        Appuntamento(id, ora, "c", taglio.id, taglio.nome, taglio.fasi)

    @Test fun iconeIndovinateDalNome() {
        assertEquals(IconaServizio.FORBICI, IconeServizi.indovina("Taglio"))
        assertEquals(IconaServizio.RASOIO, IconeServizi.indovina("Barba"))
        assertEquals(IconaServizio.FORBICI_RASOIO, IconeServizi.indovina("Taglio e barba"))
        assertEquals(IconaServizio.SHAMPOO, IconeServizi.indovina("Shampoo"))
        assertEquals(IconaServizio.SHAMPOO_FORBICI, IconeServizi.indovina("Shampoo e taglio"))
        assertEquals(IconaServizio.COLORE, IconeServizi.indovina("Tinta"))
        assertEquals(IconaServizio.PHON, IconeServizi.indovina("Piega"))
        assertEquals(IconaServizio.STELLA, IconeServizi.indovina("Pacchetto sposo"))
    }

    @Test fun iconaSceltaInAdminVinceSulNome() {
        assertEquals(IconaServizio.PETTINE, IconeServizi.per(taglio.copy(icona = "pettine")))
        assertEquals(IconaServizio.FORBICI, IconeServizi.per(taglio.copy(icona = "")))
        assertEquals(IconaServizio.FORBICI, IconeServizi.per(taglio.copy(icona = "sconosciuta")))
    }

    @Test fun nomiDelleFasce() {
        assertEquals("Mattina", Fasce.nome(Fascia("09:00", "13:00")))
        assertEquals("Pomeriggio", Fasce.nome(Fascia("16:00", "20:00")))
        assertEquals("Giornata", Fasce.nome(Fascia("09:00", "18:00")))
    }

    @Test fun agendaDivisaInMattinaPomeriggioEFuoriOrario() {
        val sezioni = Fasce.dividi(listOf(app("17:00"), app("09:30"), app("14:00"), app("10:00")), fasce)
        assertEquals(listOf("Mattina", "Pomeriggio", "Fuori orario"), sezioni.map { it.nome })
        assertEquals(listOf("09:30", "10:00"), sezioni[0].appuntamenti.map { it.ora })
        assertEquals(listOf("17:00"), sezioni[1].appuntamenti.map { it.ora })
        assertEquals(listOf("14:00"), sezioni[2].appuntamenti.map { it.ora })
        // senza appuntamenti fuori orario la sezione non c'è
        assertEquals(2, Fasce.dividi(emptyList(), fasce).size)
    }

    @Test fun grigliaMostraTuttiGliOrariConIlMotivo() {
        val esistenti = listOf(app("10:00", "a"), app("10:00", "b")) // due poltrone occupate
        val sezioni = SlotCalculator.griglia(taglio.fasi, esistenti, fasce, postazioni = 2)
        assertEquals(listOf("Mattina", "Pomeriggio"), sezioni.map { it.nome })
        val mattina = sezioni[0].orari
        assertEquals(16, mattina.size) // 09:00 … 12:45, ogni 15 minuti
        assertTrue(mattina.first { it.minuti == Orari.minuti("09:00") }.libero)
        assertFalse(mattina.first { it.minuti == Orari.minuti("10:00") }.libero)
        // 12:45 + 30' sfora la pausa: rosso con il motivo
        val tardi = mattina.first { it.minuti == Orari.minuti("12:45") }
        assertFalse(tardi.libero)
        assertTrue(tardi.problemi.single().contains("finirebbe alle 13:15"))
        // i liberi della griglia sono esattamente quelli di orariLiberi
        assertEquals(
            SlotCalculator.orariLiberi(taglio.fasi, esistenti, fasce, 2),
            sezioni.flatMap { s -> s.orari.filter { it.libero }.map { it.minuti } },
        )
    }

    @Test fun sovrappostiTrovaChiEInNegozio() {
        val esistenti = listOf(app("09:00"), app("10:00"), app("11:00"))
        val chi = SlotCalculator.sovrapposti(Orari.minuti("09:45"), 30, esistenti)
        assertEquals(listOf("10:00"), chi.map { it.ora })
        assertTrue(SlotCalculator.sovrapposti(Orari.minuti("09:30"), 30, esistenti).isEmpty())
    }

    @Test fun serviziMancantiAggiuntiAllaConfigEsistente() {
        val vecchia = cfg.copy(servizi = cfg.servizi.filter { it.id != "shampoo_taglio" })
        val aggiornata = ConfigPredefinita.aggiungiServiziMancanti(vecchia)
        assertTrue(aggiornata.servizi.any { it.id == "shampoo_taglio" })
        // un servizio modificato o disattivato da Pino resta com'è
        val modificata = cfg.copy(servizi = cfg.servizi.map { if (it.id == "taglio") it.copy(nome = "Taglio uomo", attivo = false) else it })
        assertEquals(modificata, ConfigPredefinita.aggiungiServiziMancanti(modificata))
    }
}
