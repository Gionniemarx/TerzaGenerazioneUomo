package it.pino.barbiere

import it.pino.barbiere.data.ArchivioFile
import it.pino.barbiere.data.backup.CopiaZip
import it.pino.barbiere.model.GiornoAgenda
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Copia manuale (esporta / importa zip). */
class BackupTest {
    @get:Rule val cartella = TemporaryFolder()

    private fun archivio(nome: String = "barbiere") = ArchivioFile(File(cartella.root, nome))
    private val giorno = LocalDate.of(2026, 11, 25)

    private fun zipCon(vararg voci: Pair<String, String>): ByteArray {
        val uscita = ByteArrayOutputStream()
        ZipOutputStream(uscita).use { zip ->
            voci.forEach { (nome, testo) ->
                zip.putNextEntry(ZipEntry(nome))
                zip.write(testo.toByteArray())
                zip.closeEntry()
            }
        }
        return uscita.toByteArray()
    }

    @Test fun esportaEImportaRestituisconoGliStessiFile() {
        val a = archivio()
        a.scrivi(ArchivioFile.CONFIG, GiornoAgenda("config"))
        a.scrivi(ArchivioFile.CLIENTI, GiornoAgenda("clienti"))
        a.scrivi(a.percorsoGiorno(giorno), GiornoAgenda(giorno.toString()))
        val uscita = ByteArrayOutputStream()
        assertEquals(3, CopiaZip.crea(a, uscita))

        val dest = File(cartella.root, "ripristino")
        assertEquals(3, CopiaZip.estrai(ByteArrayInputStream(uscita.toByteArray()), dest))
        for (relativo in a.fileDati()) {
            assertEquals(a.file(relativo).readText(), File(dest, relativo).readText())
        }
    }

    @Test fun loZipHaLaStrutturaDelleCartelle() {
        val a = archivio()
        a.scrivi(ArchivioFile.CONFIG, GiornoAgenda("x"))
        a.scrivi(a.percorsoGiorno(giorno), GiornoAgenda(giorno.toString()))
        val uscita = ByteArrayOutputStream()
        CopiaZip.crea(a, uscita)
        val nomi = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(uscita.toByteArray())).use { z ->
            while (true) nomi += (z.nextEntry ?: break).name
        }
        assertEquals(listOf("config.json", "giorni/2026/11/2026-11-25.json"), nomi)
    }

    @Test fun percorsiPericolosiEFileNonJsonVengonoIgnorati() {
        val zip = zipCon(
            "config.json" to "{}",
            "../fuori.json" to "x",
            "/assoluto.json" to "x",
            "giorni/../../fuori2.json" to "x",
            "giorni\\win.json" to "x",
            ".nascosto.json" to "x",
            "virus.apk" to "x",
            "giorni/2026/11/2026-11-25.json" to "{}",
        )
        val dest = File(cartella.root, "ripristino")
        assertEquals(2, CopiaZip.estrai(ByteArrayInputStream(zip), dest))
        assertFalse(File(cartella.root, "fuori.json").exists())
        assertFalse(File(cartella.root, "fuori2.json").exists())
        assertTrue(File(dest, "giorni/2026/11/2026-11-25.json").exists())
        assertEquals(
            setOf("config.json", "giorni/2026/11/2026-11-25.json"),
            dest.walkTopDown().filter { it.isFile }.map { it.relativeTo(dest).invariantSeparatorsPath }.toSet(),
        )
    }

    @Test fun unoZipSenzaConfigNonEUnaCopiaValida() {
        val dest = File(cartella.root, "ripristino")
        try {
            CopiaZip.estrai(ByteArrayInputStream(zipCon("foto.json" to "{}")), dest)
            fail("doveva rifiutare lo zip")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("config.json"))
        }
        assertFalse(dest.exists())
    }

    @Test fun unFileCheNonEUnoZipVieneRifiutato() {
        val dest = File(cartella.root, "ripristino")
        try {
            CopiaZip.estrai(ByteArrayInputStream("non sono uno zip".toByteArray()), dest)
            fail("doveva rifiutare il file")
        } catch (e: IOException) {
            // atteso
        }
    }

    @Test fun nomeDelFileConLaData() {
        assertEquals("TerzaGenerazioneUomo-copia-2026-11-25.zip", CopiaZip.nomeFile(giorno))
    }
}
