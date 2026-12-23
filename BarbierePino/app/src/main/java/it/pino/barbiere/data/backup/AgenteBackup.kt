package it.pino.barbiere.data.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Agente del backup automatico di Android (registrato nel manifest con fullBackupOnly="true").
 * Il backup lo fa Android come sempre, con le regole di res/xml/regole_*: qui si annota solo
 * quando è avvenuto, così Admin › Backup può mostrarlo.
 *
 * Android avvia l'agente "a parte", senza BarbiereApp: qui niente Repository, solo file.
 * Le annotazioni stanno in noBackupFilesDir, che non finisce mai nel backup.
 */
class AgenteBackup : BackupAgent() {

    override fun onFullBackup(data: FullBackupDataOutput) {
        super.onFullBackup(data) // backup automatico standard
        annota(this, ULTIMO_BACKUP)
    }

    override fun onRestoreFinished() {
        super.onRestoreFinished()
        annota(this, ULTIMO_RIPRISTINO)
    }

    override fun onQuotaExceeded(backupDataBytes: Long, quotaBytes: Long) {
        annota(this, QUOTA_SUPERATA)
    }

    // Backup a chiavi (vecchio sistema): non usato, c'è solo il backup automatico completo.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) {}
    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) {}

    companion object {
        private const val ULTIMO_BACKUP = "ultimo_backup_automatico"
        private const val ULTIMO_RIPRISTINO = "ultimo_ripristino_automatico"
        private const val QUOTA_SUPERATA = "quota_backup_superata"

        private fun file(context: Context, nome: String) = File(context.noBackupFilesDir, nome)

        private fun annota(context: Context, nome: String) {
            try {
                file(context, nome).writeText(System.currentTimeMillis().toString())
            } catch (e: Exception) {
                // un'annotazione persa non deve mai far fallire il backup
            }
        }

        private fun leggi(context: Context, nome: String): Long =
            try { file(context, nome).takeIf { it.exists() }?.readText()?.trim()?.toLong() ?: 0L } catch (e: Exception) { 0L }

        /** Millisecondi dell'ultimo backup automatico eseguito da Android (0 = mai visto). */
        fun ultimoBackup(context: Context): Long = leggi(context, ULTIMO_BACKUP)

        /** Millisecondi dell'ultimo ripristino automatico (telefono nuovo o reinstallazione), 0 = mai. */
        fun ultimoRipristino(context: Context): Long = leggi(context, ULTIMO_RIPRISTINO)

        /** True se Google ha rifiutato il backup perché i dati superano il limite (25 MB). */
        fun quotaSuperataDopoUltimoBackup(context: Context): Boolean =
            leggi(context, QUOTA_SUPERATA) > leggi(context, ULTIMO_BACKUP)
    }
}
