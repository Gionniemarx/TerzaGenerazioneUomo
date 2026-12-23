package it.pino.barbiere.domain

import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Fascia
import it.pino.barbiere.model.GiornoTipo
import it.pino.barbiere.model.ImpostazioniPromemoria
import java.time.LocalDate
import java.time.LocalDateTime

/** Invio della mattina (appuntamenti prima delle 13) o del pomeriggio (dalle 13 in poi). */
enum class Turno(val etichetta: String) { MATTINA("Mattina"), POMERIGGIO("Pomeriggio") }

/** Un invio programmato: giorno, turno e ora esatta. */
data class InvioProgrammato(val quando: LocalDateTime, val turno: Turno)

/** Logica pura dei promemoria ai clienti (testata in PromemoriaTest). */
object Promemoria {

    /** Confine tra mattina e pomeriggio, come nell'Agenda. */
    val INIZIO_POMERIGGIO = Orari.minuti("13:00")

    fun turnoDi(app: Appuntamento): Turno =
        if (Orari.minuti(app.ora) < INIZIO_POMERIGGIO) Turno.MATTINA else Turno.POMERIGGIO

    /** Turno da mostrare adesso: la mattina quello della mattina, poi quello del pomeriggio. */
    fun turnoCorrente(adesso: Int): Turno = if (adesso < INIZIO_POMERIGGIO) Turno.MATTINA else Turno.POMERIGGIO

    fun oraInvio(imp: ImpostazioniPromemoria, turno: Turno): Int =
        Orari.minuti(if (turno == Turno.MATTINA) imp.oraMattina else imp.oraPomeriggio)

    /**
     * Appuntamenti del [turno] a cui mandare ancora il promemoria, partendo dal minuto [riferimento]
     * (l'orario d'invio, o l'ora attuale se Pino apre l'elenco più tardi): si salta chi arriva
     * meno di [ImpostazioniPromemoria.saltaEntroMinuti] minuti dopo, chi è già passato e chi l'ha già ricevuto.
     */
    fun daAvvisare(
        appuntamenti: List<Appuntamento>,
        turno: Turno,
        riferimento: Int,
        saltaEntroMinuti: Int,
    ): List<Appuntamento> = appuntamenti
        .filter { turnoDi(it) == turno && !it.promemoriaInviato }
        .filter { Orari.minuti(it.ora) - riferimento >= saltaEntroMinuti }
        .sortedBy { Orari.minuti(it.ora) }

    /** Testo del messaggio con {nome}, {ora}, {servizio} sostituiti. */
    fun testo(modello: String, nome: String, ora: String, servizio: String): String = modello
        .replace("{nome}", nome.trim())
        .replace("{ora}", ora)
        .replace("{servizio}", servizio)
        .replace(Regex(" {2,}"), " ")
        .trim()

    /**
     * Numero di cellulare italiano nella forma internazionale senza "+" (es. "393331234567"),
     * oppure null se manca o è un fisso. Accetta anche numeri esteri già scritti con il prefisso.
     */
    fun cellulare(telefono: String): String? {
        if (telefono.isBlank()) return null
        val internazionale = telefono.trim().startsWith("+") || telefono.filter { it.isDigit() }.startsWith("00")
        val chiave = Rubrica.chiave(telefono)
        return when {
            chiave.startsWith("3") && chiave.length in 9..10 -> "39$chiave"
            // numero estero con prefisso (non italiano): lo si prende così com'è
            internazionale && !telefono.filter { it.isDigit() }.removePrefix("00").startsWith("39") &&
                chiave.length >= 8 -> chiave
            else -> null
        }
    }

    /** Quanti SMS servono per [testo] (160 caratteri, 70 con accenti o emoji; i messaggi lunghi si dividono). */
    fun numeroSms(testo: String): Int {
        if (testo.isEmpty()) return 1
        val base = testo.all { it in ALFABETO_GSM }
        val (singolo, parte) = if (base) 160 to 153 else 70 to 67
        return if (testo.length <= singolo) 1 else (testo.length + parte - 1) / parte
    }

    // Alfabeto GSM di base (semplificato): lettere, cifre, punteggiatura comune e le accentate previste.
    private val ALFABETO_GSM: Set<Char> =
        ("@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡" +
            "ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà").toSet()

    /**
     * Prossimo invio dopo [adesso], cercando nei prossimi [giorni] giorni: si saltano i giorni chiusi
     * e i turni senza una fascia di apertura ([fasceAperte] dà le fasce del giorno, vuoto = chiuso).
     */
    fun prossimoInvio(
        adesso: LocalDateTime,
        imp: ImpostazioniPromemoria,
        fasceAperte: (LocalDate) -> List<Fascia>,
        giorni: Int = 30,
    ): InvioProgrammato? {
        if (!imp.attivo) return null
        for (i in 0..giorni) {
            val data = adesso.toLocalDate().plusDays(i.toLong())
            val fasce = fasceAperte(data)
            for (turno in Turno.entries) {
                if (fasce.none { turnoHaFascia(it, turno) }) continue
                val quando = data.atStartOfDay().plusMinutes(oraInvio(imp, turno).toLong())
                if (quando.isAfter(adesso)) return InvioProgrammato(quando, turno)
            }
        }
        return null
    }

    /** Una fascia "appartiene" al turno se contiene almeno un minuto di quella metà della giornata. */
    private fun turnoHaFascia(f: Fascia, turno: Turno): Boolean = when (turno) {
        Turno.MATTINA -> Orari.minuti(f.inizio) < INIZIO_POMERIGGIO
        Turno.POMERIGGIO -> Orari.minuti(f.fine) > INIZIO_POMERIGGIO
    }

    /** Avvisi per Admin quando gli orari d'invio non hanno senso rispetto alla settimana tipo. */
    fun avvisi(imp: ImpostazioniPromemoria, settimana: List<GiornoTipo>): List<String> {
        val mattina = Orari.minuti(imp.oraMattina)
        val pomeriggio = Orari.minuti(imp.oraPomeriggio)
        val risultato = mutableListOf<String>()
        if (pomeriggio <= mattina) risultato += "L'invio del pomeriggio deve venire dopo quello della mattina."
        val fasce = settimana.filter { it.aperto }.flatMap { it.fasce }
        val fineMattina = fasce.filter { turnoHaFascia(it, Turno.MATTINA) }
            .maxOfOrNull { minOf(Orari.minuti(it.fine), INIZIO_POMERIGGIO) }
        val finePomeriggio = fasce.filter { turnoHaFascia(it, Turno.POMERIGGIO) }.maxOfOrNull { Orari.minuti(it.fine) }
        if (fineMattina != null && mattina >= fineMattina)
            risultato += "L'invio della mattina è dopo la chiusura della mattina (${Orari.testo(fineMattina)})."
        if (finePomeriggio != null && pomeriggio >= finePomeriggio)
            risultato += "L'invio del pomeriggio è dopo la chiusura (${Orari.testo(finePomeriggio)})."
        return risultato
    }
}
