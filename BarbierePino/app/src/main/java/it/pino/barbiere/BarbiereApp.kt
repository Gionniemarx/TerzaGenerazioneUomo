package it.pino.barbiere

import android.app.Application
import it.pino.barbiere.data.ArchivioFile
import it.pino.barbiere.data.GestoreAbilitazione
import it.pino.barbiere.data.ListaOnline
import it.pino.barbiere.data.Repository
import it.pino.barbiere.data.backup.ImpostazioniBackup
import it.pino.barbiere.data.StatoAvvio
import it.pino.barbiere.domain.Turno
import it.pino.barbiere.promemoria.InvioPromemoria
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class BarbiereApp : Application() {
    lateinit var archivio: ArchivioFile
        private set
    lateinit var repository: Repository
        private set
    lateinit var impostazioniBackup: ImpostazioniBackup
        private set
    lateinit var abilitazione: GestoreAbilitazione
        private set
    lateinit var listaOnline: ListaOnline
        private set

    override fun onCreate() {
        super.onCreate()
        impostazioniBackup = ImpostazioniBackup(this)
        abilitazione = GestoreAbilitazione(this)
        listaOnline = ListaOnline(this)
        // Il backup automatico di Android salva da solo questa cartella (vedi res/xml/regole_*).
        archivio = ArchivioFile(File(filesDir, "barbiere"))
        repository = Repository(archivio)
        val scope = MainScope()
        scope.launch { repository.carica() }
        // a ogni cambio di impostazioni, orari o chiusure (anche dopo un ripristino) riprogramma l'invio
        scope.launch {
            repository.avvio.first { it == StatoAvvio.PRONTO } // anche dopo il primo avvio o un ripristino
            combine(repository.config, repository.chiusure) { _, _ -> }
                .collect { InvioPromemoria.programma(this@BarbiereApp, repository) }
        }
    }

    /** Schermata da aprire chiesta da una notifica (es. "promemoria"); la UI la azzera dopo averla aperta. */
    val apertura = MutableStateFlow<Pair<String, Turno?>?>(null)
}
