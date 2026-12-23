package it.pino.barbiere.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.util.Locale

/**
 * Lettura/scrittura dei file JSON nella memoria interna dell'app.
 * Ogni scrittura passa da un file temporaneo + rename atomico:
 * se il telefono si spegne a metà, il file originale resta integro.
 */
class ArchivioFile(val radice: File) {

    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun file(relativo: String) = File(radice, relativo)

    /** giorni/2026/11/2026-11-25.json */
    fun percorsoGiorno(data: LocalDate): String =
        String.format(Locale.ROOT, "giorni/%04d/%02d/%s.json", data.year, data.monthValue, data)

    /** true su un telefono nuovo (mai configurato o appena reinstallato). */
    fun vuoto(): Boolean = !file(CONFIG).exists()

    inline fun <reified T> leggi(relativo: String): T? {
        val f = file(relativo)
        if (!f.exists()) return null
        return try {
            json.decodeFromString<T>(f.readText())
        } catch (e: Exception) {
            // File illeggibile: lo mettiamo da parte invece di perderlo.
            f.copyTo(File(f.parentFile, "${f.name}.corrotto-${System.currentTimeMillis()}"), overwrite = true)
            null
        }
    }

    inline fun <reified T> scrivi(relativo: String, valore: T) {
        scriviTesto(relativo, json.encodeToString(valore))
    }

    fun scriviTesto(relativo: String, testo: String) {
        val destinazione = file(relativo)
        destinazione.parentFile?.mkdirs()
        val temporaneo = File(destinazione.parentFile, destinazione.name + ".tmp")
        temporaneo.writeText(testo)
        Files.move(
            temporaneo.toPath(), destinazione.toPath(),
            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE,
        )
    }

    /** Tutti i file di dati (percorsi relativi), esclusi temporanei e copie corrotte. */
    fun fileDati(): List<String> =
        if (!radice.exists()) emptyList()
        else radice.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".json") && it.name != VECCHIA_CODA }
            .map { it.relativeTo(radice).invariantSeparatorsPath }
            .sorted()
            .toList()

    companion object {
        const val CONFIG = "config.json"
        const val CHIUSURE = "chiusure.json"
        const val CLIENTI = "clienti.json"
        /** Coda del vecchio backup su Drive: non serve più, viene cancellata all'avvio. */
        const val VECCHIA_CODA = "da_sincronizzare.json"
    }
}
