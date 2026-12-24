package it.pino.barbiere.domain

import java.security.MessageDigest

/**
 * Chi può usare l'app: l'account Google scelto sul telefono deve essere nella lista degli
 * abilitati. Nelle liste ci sono solo "impronte" (SHA-256) delle email, mai gli indirizzi:
 * chi apre l'APK o il file online non scopre chi è abilitato. Logica pura, testata in AbilitazioneTest.
 *
 * L'impronta di una nuova email si calcola con strumenti/impronta-email.ps1.
 */
object Abilitazione {

    /** Id del Gist con la lista (account Gionniemarx). */
    const val ID_GIST = "6b604e54da0adec82750f8cea199c967"

    /**
     * Lista online (Gist secret dell'account Gionniemarx): si legge solo all'attivazione.
     * Senza nome del file: con un solo file nel Gist dà sempre l'ultima versione, qualunque nome abbia.
     */
    const val INDIRIZZO_LISTA =
        "https://gist.githubusercontent.com/Gionniemarx/$ID_GIST/raw"

    /** A chi chiedere l'accesso dalla schermata di blocco. */
    const val EMAIL_RICHIESTE = "gionniemarx@gmail.com"

    /** Prefisso fisso: le impronte valgono solo per questa app. Non cambiarlo, o le liste non valgono più. */
    private const val SALE = "terza-generazione-uomo:"

    /**
     * Abilitati anche senza rete: servono se il telefono è offline all'attivazione
     * o se la lista online non risponde.
     */
    val INTERNI: Set<String> = setOf(IMPRONTA_GESTORE)

    /** Impronta di gionniemarx@gmail.com: solo con questo account compare Admin › Accessi. */
    const val IMPRONTA_GESTORE = "2c46fa44280b54e795c0f08ecde5651e273d574746f29dacb53e4d31bf078940"

    fun gestore(email: String?): Boolean = email != null && impronta(email) == IMPRONTA_GESTORE

    /** Email -> impronta; maiuscole e spazi non contano. */
    fun impronta(email: String): String {
        val byte = MessageDigest.getInstance("SHA-256").digest((SALE + email.trim().lowercase()).toByteArray())
        return byte.joinToString("") { "%02x".format(it) }
    }

    /** Righe del file della lista -> impronte valide (righe vuote, commenti "#" e righe sbagliate ignorate). */
    fun leggiLista(testo: String): Set<String> = testo.lineSequence()
        .map { it.substringBefore('#').trim().lowercase() }
        .filter { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
        .toSet()

    fun abilitata(email: String, lista: Set<String>): Boolean = impronta(email) in lista

    // ---------- Modifica della lista (Admin › Accessi) ----------

    /** Una riga della lista: impronta e nome scritto dopo il "#" (può essere vuoto). */
    data class Voce(val impronta: String, val nome: String)

    fun voci(testo: String): List<Voce> = testo.lineSequence().mapNotNull { riga ->
        val impronta = riga.substringBefore('#').trim().lowercase()
        if (impronta.length != 64 || !impronta.all { c -> c in '0'..'9' || c in 'a'..'f' }) null
        else Voce(impronta, riga.substringAfter('#', "").trim())
    }.distinctBy { it.impronta }.toList()

    /**
     * Aggiunge [email] in fondo al testo della lista, con [nome] dopo il "#" (mai l'email).
     * Restituisce null se l'account è già nella lista.
     */
    fun aggiungi(testo: String, email: String, nome: String): String? {
        val impronta = impronta(email)
        if (voci(testo).any { it.impronta == impronta }) return null
        val pulito = nome.replace('\n', ' ').replace('#', ' ').trim()
        val base = testo.trimEnd().ifEmpty { "# account abilitati" }
        return base + "\n" + impronta + "   # " + pulito
    }

    /** Toglie dalla lista tutte le righe con [impronta]; il resto (commenti, ordine) resta com'è. */
    fun togli(testo: String, impronta: String): String = testo.lines()
        .filter { it.substringBefore('#').trim().lowercase() != impronta }
        .joinToString("\n").trimEnd()

    fun emailValida(email: String): Boolean = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""").matches(email.trim())
}
