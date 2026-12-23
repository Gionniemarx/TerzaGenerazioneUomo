package it.pino.barbiere.domain

import it.pino.barbiere.model.Config
import it.pino.barbiere.model.Fascia
import it.pino.barbiere.model.Fase
import it.pino.barbiere.model.GiornoTipo
import it.pino.barbiere.model.Postazione
import it.pino.barbiere.model.Servizio

/** Configurazione creata al primo avvio; Pino la modifica poi dal menù Admin. */
object ConfigPredefinita {
    fun crea(): Config {
        val orarioNormale = listOf(Fascia("09:00", "13:00"), Fascia("16:00", "20:00"))
        return Config(
            granularitaMinuti = 15,
            servizi = serviziPredefiniti(),
            postazioni = listOf(Postazione("p1", "Poltrona 1"), Postazione("p2", "Poltrona 2")),
            settimanaTipo = (1..7).map { giorno ->
                val aperto = giorno in 2..6 // da martedì a sabato
                GiornoTipo(giorno, aperto, if (aperto) orarioNormale else emptyList())
            },
        )
    }

    fun serviziPredefiniti(): List<Servizio> = listOf(
        Servizio("taglio", "Taglio", colore = "#2E4A3F", fasi = listOf(Fase(30, true)), icona = "forbici"),
        Servizio("barba", "Barba", colore = "#8A5A2B", fasi = listOf(Fase(15, true)), icona = "rasoio"),
        Servizio(
            "taglio_barba", "Taglio e barba", colore = "#3D5A80",
            fasi = listOf(Fase(45, true)), icona = "forbici_rasoio",
        ),
        Servizio(
            "colore", "Colore", colore = "#7A3E48",
            fasi = listOf(Fase(15, true), Fase(30, false), Fase(15, true)), icona = "colore",
        ),
        Servizio(
            "shampoo_taglio", "Shampoo e taglio", colore = "#5B5F97",
            fasi = listOf(Fase(45, true)), icona = "shampoo_forbici",
        ),
    )

    /**
     * Aggiunge i servizi predefiniti che mancano in una config già esistente (per id),
     * così i servizi introdotti con un aggiornamento compaiono anche sul telefono di Pino.
     * I servizi non si cancellano mai (solo disattivati), quindi non si ripresentano a sorpresa.
     */
    fun aggiungiServiziMancanti(config: Config): Config {
        val mancanti = serviziPredefiniti().filter { p -> config.servizi.none { it.id == p.id } }
        return if (mancanti.isEmpty()) config else config.copy(servizi = config.servizi + mancanti)
    }
}
