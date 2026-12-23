package it.pino.barbiere.domain

/** Un contatto della rubrica del telefono (non ancora cliente). */
data class ContattoRubrica(val nome: String, val cognome: String, val telefono: String) {
    val nomeCompleto: String get() = listOf(nome, cognome).filter { it.isNotBlank() }.joinToString(" ")
}

/** Logica pura per confrontare numeri e trasformare le righe della rubrica in contatti. */
object Rubrica {

    /**
     * Chiave di confronto di un numero: solo cifre, senza prefisso italiano.
     * "+39 333 123 4567", "0039 3331234567" e "333-1234567" danno tutti "3331234567".
     */
    fun chiave(numero: String): String {
        val cifre = numero.filter { it.isDigit() }
        return when {
            numero.trim().startsWith("+") -> cifre.removePrefix("39")
            cifre.startsWith("0039") -> cifre.removePrefix("0039")
            cifre.startsWith("39") && cifre.length >= 12 -> cifre.removePrefix("39")
            else -> cifre
        }
    }

    fun stessoNumero(a: String, b: String): Boolean {
        val ka = chiave(a)
        return ka.isNotEmpty() && ka == chiave(b)
    }

    /** "Mario Rossi Bianchi" -> nome "Mario", cognome "Rossi Bianchi". */
    fun dividiNome(nomeVisualizzato: String): Pair<String, String> {
        val parti = nomeVisualizzato.trim().split(Regex("\\s+"), limit = 2)
        return parti[0] to parti.getOrElse(1) { "" }
    }

    /**
     * Righe (nome visualizzato, numero) lette dalla rubrica -> contatti senza doppioni
     * (stesso numero scritto in modi diversi) e senza i numeri in [esclusi].
     */
    fun contatti(righe: List<Pair<String, String>>, esclusi: List<String> = emptyList()): List<ContattoRubrica> {
        val chiaviEscluse = esclusi.map { chiave(it) }.filter { it.isNotEmpty() }.toSet()
        return righe
            .filter { (_, numero) -> chiave(numero).isNotEmpty() }
            .filter { (_, numero) -> chiave(numero) !in chiaviEscluse }
            .distinctBy { (_, numero) -> chiave(numero) }
            .map { (nome, numero) ->
                val (n, c) = dividiNome(nome.ifBlank { numero })
                ContattoRubrica(n, c, numero.trim())
            }
    }
}
