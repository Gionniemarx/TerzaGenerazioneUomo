package it.pino.barbiere.data.backup

import it.pino.barbiere.data.ArchivioFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Copia manuale di tutti i dati in un file zip (esporta) e ripristino da zip (importa).
 * Logica pura, senza Android: lo zip ha la stessa struttura della cartella dei dati
 * (config.json, clienti.json, giorni/AAAA/MM/…).
 */
object CopiaZip {

    /** Limiti contro file zip danneggiati o malevoli: i dati veri sono pochi MB. */
    private const val MAX_VOCI = 20_000
    private const val MAX_BYTE_TOTALI = 100L * 1024 * 1024

    fun nomeFile(oggi: LocalDate = LocalDate.now()) = "TerzaGenerazioneUomo-copia-$oggi.zip"

    /** Scrive in [uscita] lo zip di tutti i file di dati; restituisce quanti file contiene. */
    fun crea(archivio: ArchivioFile, uscita: OutputStream): Int {
        val file = archivio.fileDati()
        ZipOutputStream(uscita).use { zip ->
            for (relativo in file) {
                zip.putNextEntry(ZipEntry(relativo))
                archivio.file(relativo).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return file.size
    }

    /**
     * Estrae lo zip in [destinazione] (svuotata prima) senza toccare i dati attuali:
     * lo scambio delle cartelle lo fa il Repository. Accetta solo file .json con percorsi
     * semplici dentro la cartella; se manca config.json non è una copia di Terza Generazione Uomo.
     */
    fun estrai(ingresso: InputStream, destinazione: File): Int {
        destinazione.deleteRecursively()
        destinazione.mkdirs()
        val radice = destinazione.canonicalFile
        var estratti = 0
        var voci = 0
        var byteTotali = 0L
        ZipInputStream(ingresso).use { zip ->
            while (true) {
                val voce = zip.nextEntry ?: break
                if (++voci > MAX_VOCI) throw IOException("Il file contiene troppe voci: non è una copia di Terza Generazione Uomo")
                val nome = voce.name
                if (voce.isDirectory || !percorsoValido(nome)) continue
                val bersaglio = File(radice, nome).canonicalFile
                if (!bersaglio.path.startsWith(radice.path + File.separator)) continue
                bersaglio.parentFile?.mkdirs()
                bersaglio.outputStream().use { out ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val letti = zip.read(buffer)
                        if (letti < 0) break
                        byteTotali += letti
                        if (byteTotali > MAX_BYTE_TOTALI) throw IOException("Il file è troppo grande per essere una copia di Terza Generazione Uomo")
                        out.write(buffer, 0, letti)
                    }
                }
                estratti++
            }
        }
        if (!File(destinazione, ArchivioFile.CONFIG).exists()) {
            destinazione.deleteRecursively()
            throw IOException("Questo file non è una copia di Terza Generazione Uomo (manca ${ArchivioFile.CONFIG})")
        }
        return estratti
    }

    /** Solo "nome.json" o "giorni/AAAA/MM/nome.json": niente percorsi assoluti, "..", nomi nascosti. */
    private fun percorsoValido(nome: String): Boolean {
        if (!nome.endsWith(".json") || nome.startsWith("/") || nome.contains('\\') || nome.contains(':')) return false
        val parti = nome.split('/')
        return parti.none { it.isEmpty() || it == "." || it == ".." || it.startsWith(".") }
    }
}
