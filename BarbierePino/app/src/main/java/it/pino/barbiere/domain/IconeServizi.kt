package it.pino.barbiere.domain

import it.pino.barbiere.model.Servizio

/** Icone disponibili per i servizi; [codice] è quello salvato in config.json. */
enum class IconaServizio(val codice: String, val etichetta: String) {
    FORBICI("forbici", "Forbici"),
    RASOIO("rasoio", "Rasoio"),
    FORBICI_RASOIO("forbici_rasoio", "Forbici e rasoio"),
    SHAMPOO("shampoo", "Shampoo"),
    SHAMPOO_FORBICI("shampoo_forbici", "Shampoo e forbici"),
    COLORE("colore", "Colore"),
    PETTINE("pettine", "Pettine"),
    PHON("phon", "Phon"),
    FOGLIA("foglia", "Trattamento"),
    STELLA("stella", "Altro"),
}

object IconeServizi {

    /** Icona scelta in Admin; se manca, indovinata dal nome del servizio. */
    fun per(servizio: Servizio): IconaServizio =
        IconaServizio.entries.firstOrNull { it.codice == servizio.icona } ?: indovina(servizio.nome)

    fun indovina(nome: String): IconaServizio {
        val n = nome.lowercase()
        fun c(vararg parole: String) = parole.any { it in n }
        val taglio = c("taglio", "taglia", "bimb", "bambin", "ragazz")
        val barba = c("barba", "rasatura", "baff", "pizzetto")
        val shampoo = c("shamp", "lavaggio", "lavare")
        return when {
            taglio && barba -> IconaServizio.FORBICI_RASOIO
            taglio && shampoo -> IconaServizio.SHAMPOO_FORBICI
            barba -> IconaServizio.RASOIO
            shampoo -> IconaServizio.SHAMPOO
            c("colore", "tinta", "meches", "méches", "colpi di sole", "decolor", "riflessi", "grigio") -> IconaServizio.COLORE
            c("piega", "phon", "asciug", "styling", "messa in piega") -> IconaServizio.PHON
            c("trattament", "maschera", "cheratina", "massagg", "viso", "cute", "anticaduta") -> IconaServizio.FOGLIA
            c("sfumatura", "rifinitura", "contorn", "pettin", "riga") -> IconaServizio.PETTINE
            taglio || c("rasato", "capelli") -> IconaServizio.FORBICI
            else -> IconaServizio.STELLA
        }
    }
}
