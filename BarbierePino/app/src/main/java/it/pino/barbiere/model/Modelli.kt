package it.pino.barbiere.model

import kotlinx.serialization.Serializable

/** Una fase di un servizio: "attiva" = Pino lavora, "passiva" = cliente in posa, Pino libero. */
@Serializable
data class Fase(val minuti: Int, val attiva: Boolean)

@Serializable
data class Servizio(
    val id: String,
    val nome: String,
    val prezzo: Double = 0.0,
    val colore: String = "#2E4A3F",
    val fasi: List<Fase>,
    val attivo: Boolean = true,
    /** Nome dell'icona (vedi IconaServizio); vuoto = scelta in automatico dal nome. */
    val icona: String = "",
) {
    val durata: Int get() = fasi.sumOf { it.minuti }
}

@Serializable
data class Postazione(val id: String, val nome: String, val attiva: Boolean = true)

/** Fascia oraria, es. 09:00–13:00. */
@Serializable
data class Fascia(val inizio: String, val fine: String)

/** giorno: 1 = lunedì … 7 = domenica (come java.time.DayOfWeek). */
@Serializable
data class GiornoTipo(val giorno: Int, val aperto: Boolean, val fasce: List<Fascia> = emptyList())

/** config.json */
@Serializable
data class Config(
    val granularitaMinuti: Int = 15,
    val servizi: List<Servizio> = emptyList(),
    val postazioni: List<Postazione> = emptyList(),
    val settimanaTipo: List<GiornoTipo> = emptyList(),
    val promemoria: ImpostazioniPromemoria = ImpostazioniPromemoria(),
) {
    val postazioniAttive: Int get() = postazioni.count { it.attiva }
}

/** Come mandare i promemoria ai clienti. */
@Serializable
enum class CanalePromemoria {
    /** Gli SMS partono da soli all'orario dell'invio. */
    SMS_AUTOMATICO,
    /** All'orario arriva una notifica; Pino preme "Invia" e partono tutti gli SMS. */
    SMS_CON_CONFERMA,
    /** All'orario arriva una notifica; le chat WhatsApp si aprono una dopo l'altra. */
    WHATSAPP,
}

/**
 * Promemoria ai clienti (Admin › Promemoria): due invii al giorno, uno per gli appuntamenti
 * della mattina e uno per quelli del pomeriggio.
 */
@Serializable
data class ImpostazioniPromemoria(
    val attivo: Boolean = false,
    val canale: CanalePromemoria = CanalePromemoria.SMS_AUTOMATICO,
    val oraMattina: String = "08:30",
    val oraPomeriggio: String = "15:30",
    /** Chi arriva meno di questi minuti dopo l'invio non riceve il promemoria. */
    val saltaEntroMinuti: Int = 30,
    val testo: String = TESTO_PREDEFINITO,
    /** SIM da cui mandare gli SMS (subscriptionId); -1 = quella predefinita del telefono. */
    val sim: Int = -1,
) {
    companion object {
        const val TESTO_PREDEFINITO =
            "Ciao {nome}, ti ricordiamo l'appuntamento di oggi alle {ora} da Terza Generazione Uomo ({servizio}). A presto!"
    }
}

@Serializable
data class GiornoMese(val giorno: Int, val mese: Int, val nome: String = "")

/**
 * Chiusura straordinaria (ferie, malattia…) oppure giorno con orario speciale.
 * Date in formato ISO "AAAA-MM-GG", [al] incluso.
 */
@Serializable
data class Eccezione(
    val id: String,
    val dal: String,
    val al: String = dal,
    val descrizione: String = "",
    val aperto: Boolean = false,
    val fasce: List<Fascia> = emptyList(),
)

/** chiusure.json */
@Serializable
data class Chiusure(
    val patrono: GiornoMese? = null,
    val eccezioni: List<Eccezione> = emptyList(),
)

@Serializable
data class Cliente(
    val id: String,
    val nome: String,
    val cognome: String = "",
    val telefono: String = "",
    val note: String = "",
    /** Indice delle date con appuntamenti: lo storico apre solo questi file. */
    val dateAppuntamenti: List<String> = emptyList(),
) {
    val nomeCompleto: String get() = listOf(nome, cognome).filter { it.isNotBlank() }.joinToString(" ")
}

/** clienti.json */
@Serializable
data class Anagrafica(val clienti: List<Cliente> = emptyList())

/**
 * Le fasi sono copiate dal servizio al momento della prenotazione:
 * se Pino cambia le durate in Admin, gli appuntamenti già presi non cambiano.
 */
@Serializable
data class Appuntamento(
    val id: String,
    val ora: String,
    val clienteId: String,
    val servizioId: String,
    val nomeServizio: String,
    val fasi: List<Fase>,
    val note: String = "",
    val forzato: Boolean = false,
    /** True quando il promemoria al cliente è stato inviato (non si manda due volte). */
    val promemoriaInviato: Boolean = false,
) {
    val durata: Int get() = fasi.sumOf { it.minuti }
}

/** giorni/AAAA/MM/AAAA-MM-GG.json */
@Serializable
data class GiornoAgenda(val data: String, val appuntamenti: List<Appuntamento> = emptyList())

