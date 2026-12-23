package it.pino.barbiere.data

import it.pino.barbiere.data.ArchivioFile.Companion.CHIUSURE
import it.pino.barbiere.data.ArchivioFile.Companion.CLIENTI
import it.pino.barbiere.data.ArchivioFile.Companion.CONFIG
import it.pino.barbiere.domain.CalendarioLavorativo
import it.pino.barbiere.domain.ConfigPredefinita
import it.pino.barbiere.domain.Orari
import it.pino.barbiere.domain.Rubrica
import it.pino.barbiere.domain.SlotCalculator
import it.pino.barbiere.domain.StatoGiorno
import it.pino.barbiere.model.Anagrafica
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Chiusure
import it.pino.barbiere.model.Cliente
import it.pino.barbiere.model.Config
import it.pino.barbiere.model.GiornoAgenda
import it.pino.barbiere.model.Servizio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

enum class StatoAvvio { CARICAMENTO, PRIMO_AVVIO, PRONTO }

/**
 * Unico punto di accesso ai dati. Config, chiusure e clienti stanno in memoria
 * (caricati all'avvio); i giorni si leggono dai file quando servono.
 */
class Repository(private val archivio: ArchivioFile) {

    private val mutex = Mutex()

    private val _avvio = MutableStateFlow(StatoAvvio.CARICAMENTO)
    val avvio: StateFlow<StatoAvvio> = _avvio.asStateFlow()

    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> = _config.asStateFlow()

    private val _chiusure = MutableStateFlow(Chiusure())
    val chiusure: StateFlow<Chiusure> = _chiusure.asStateFlow()

    private val _clienti = MutableStateFlow<List<Cliente>>(emptyList())
    val clienti: StateFlow<List<Cliente>> = _clienti.asStateFlow()

    /** Incrementato a ogni modifica dell'agenda, così le schermate si ricaricano. */
    private val _versioneAgenda = MutableStateFlow(0)
    val versioneAgenda: StateFlow<Int> = _versioneAgenda.asStateFlow()

    /** Attende la fine del caricamento; true se i dati sono pronti (false = primo avvio senza dati). */
    suspend fun attendiPronto(): Boolean = avvio.first { it != StatoAvvio.CARICAMENTO } == StatoAvvio.PRONTO

    /** Su un telefono nuovo non crea niente: la UI chiede se ripristinare da Drive o iniziare da zero. */
    suspend fun carica() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (archivio.vuoto()) {
                _avvio.value = StatoAvvio.PRIMO_AVVIO
                return@withLock
            }
            archivio.file(ArchivioFile.VECCHIA_CODA).delete()
            leggiTutto()
            _avvio.value = StatoAvvio.PRONTO
        }
    }

    /** Primo avvio senza backup: servizi e orari predefiniti. */
    suspend fun iniziaDaZero() = withContext(Dispatchers.IO) {
        mutex.withLock { leggiTutto() }
        _avvio.value = StatoAvvio.PRONTO
    }

    /**
     * Sostituisce tutti i dati con quelli di [scaricati] (cartella appena estratta da una copia zip).
     * I dati precedenti restano in "barbiere_prima_del_ripristino" fino al ripristino successivo.
     */
    suspend fun sostituisciDati(scaricati: File) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val radice = archivio.radice
            val precedenti = File(radice.parentFile, "barbiere_prima_del_ripristino")
            precedenti.deleteRecursively()
            if (radice.exists()) check(radice.renameTo(precedenti)) { "Impossibile mettere da parte i dati attuali" }
            if (!scaricati.renameTo(radice)) {
                precedenti.renameTo(radice)
                error("Impossibile sostituire i dati con quelli scaricati")
            }
            leggiTutto()
        }
        _avvio.value = StatoAvvio.PRONTO
        _versioneAgenda.value++
    }

    private fun leggiTutto() {
        val letta = archivio.leggi<Config>(CONFIG)
        _config.value = when {
            letta == null -> ConfigPredefinita.crea().also { archivio.scrivi(CONFIG, it) }
            else -> ConfigPredefinita.aggiungiServiziMancanti(letta).also { if (it != letta) archivio.scrivi(CONFIG, it) }
        }
        _chiusure.value = archivio.leggi<Chiusure>(CHIUSURE)
            ?: Chiusure().also { archivio.scrivi(CHIUSURE, it) }
        _clienti.value = archivio.leggi<Anagrafica>(CLIENTI)?.clienti.orEmpty()
    }

    // ---------- Calendario ----------

    fun statoGiorno(data: LocalDate): StatoGiorno =
        CalendarioLavorativo(_config.value, _chiusure.value).stato(data)

    suspend fun giorno(data: LocalDate): GiornoAgenda = withContext(Dispatchers.IO) {
        archivio.leggi<GiornoAgenda>(archivio.percorsoGiorno(data)) ?: GiornoAgenda(data.toString())
    }

    /** Orari di inizio liberi per [servizio]; oggi esclude gli orari già passati. */
    suspend fun orariLiberi(data: LocalDate, servizio: Servizio): List<Int> {
        val stato = statoGiorno(data)
        if (!stato.aperto) return emptyList()
        val cfg = _config.value
        val liberi = SlotCalculator.orariLiberi(
            servizio.fasi, giorno(data).appuntamenti, stato.fasce, cfg.postazioniAttive, cfg.granularitaMinuti,
        )
        if (data != LocalDate.now()) return liberi
        val adesso = LocalTime.now().let { it.hour * 60 + it.minute }
        return liberi.filter { it >= adesso }
    }

    /**
     * Tutti gli orari del giorno per [servizio], divisi per fascia, con i problemi di ciascuno;
     * oggi gli orari già passati sono segnati come passati. Restituisce anche gli appuntamenti del giorno.
     */
    suspend fun griglia(data: LocalDate, servizio: Servizio): Pair<List<SlotCalculator.SezioneGriglia>, List<Appuntamento>> {
        val stato = statoGiorno(data)
        val appuntamenti = giorno(data).appuntamenti
        if (!stato.aperto) return emptyList<SlotCalculator.SezioneGriglia>() to appuntamenti
        val cfg = _config.value
        val sezioni = SlotCalculator.griglia(
            servizio.fasi, appuntamenti, stato.fasce, cfg.postazioniAttive, cfg.granularitaMinuti,
        )
        if (data != LocalDate.now()) return sezioni to appuntamenti
        val adesso = LocalTime.now().let { it.hour * 60 + it.minute }
        return sezioni.map { s -> s.copy(orari = s.orari.map { it.copy(passato = it.minuti < adesso) }) } to appuntamenti
    }

    suspend fun verifica(data: LocalDate, inizio: Int, servizio: Servizio): List<String> {
        val stato = statoGiorno(data)
        val problemi = SlotCalculator.problemi(
            inizio, servizio.fasi, giorno(data).appuntamenti, stato.fasce, _config.value.postazioniAttive,
        )
        return if (stato.aperto) problemi
        else listOf("Giorno chiuso: ${stato.motivo}") + problemi.filter { !it.startsWith("Fuori") }
    }

    /** Ultimo controllo prima di salvare; con [forzato] = true si prenota comunque. */
    suspend fun prenota(
        data: LocalDate,
        inizio: Int,
        servizio: Servizio,
        cliente: Cliente,
        note: String,
        forzato: Boolean,
    ) {
        if (!forzato) {
            val problemi = verifica(data, inizio, servizio)
            check(problemi.isEmpty()) { problemi.joinToString("\n") }
        }
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val percorso = archivio.percorsoGiorno(data)
                val giorno = archivio.leggi<GiornoAgenda>(percorso) ?: GiornoAgenda(data.toString())
                val nuovo = Appuntamento(
                    id = nuovoId(),
                    ora = Orari.testo(inizio),
                    clienteId = cliente.id,
                    servizioId = servizio.id,
                    nomeServizio = servizio.nome,
                    fasi = servizio.fasi,
                    note = note.trim(),
                    forzato = forzato,
                )
                archivio.scrivi(percorso, giorno.copy(appuntamenti = (giorno.appuntamenti + nuovo).sortedBy { it.ora }))
                aggiornaIndiceCliente(cliente.id, data, presente = true)
            }
        }
        _versioneAgenda.value++
    }

    suspend fun elimina(data: LocalDate, appuntamento: Appuntamento) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val percorso = archivio.percorsoGiorno(data)
                val giorno = archivio.leggi<GiornoAgenda>(percorso) ?: return@withLock
                val rimasti = giorno.appuntamenti.filter { it.id != appuntamento.id }
                archivio.scrivi(percorso, giorno.copy(appuntamenti = rimasti))
                val ancoraPresente = rimasti.any { it.clienteId == appuntamento.clienteId }
                aggiornaIndiceCliente(appuntamento.clienteId, data, presente = ancoraPresente)
            }
        }
        _versioneAgenda.value++
    }

    /** Segna come inviato il promemoria degli appuntamenti [ids] del giorno [data]. */
    suspend fun segnaPromemoriaInviato(data: LocalDate, ids: Collection<String>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val percorso = archivio.percorsoGiorno(data)
                val giorno = archivio.leggi<GiornoAgenda>(percorso) ?: return@withLock
                val aggiornati = giorno.appuntamenti.map { if (it.id in ids) it.copy(promemoriaInviato = true) else it }
                archivio.scrivi(percorso, giorno.copy(appuntamenti = aggiornati))
            }
        }
        _versioneAgenda.value++
    }

    /** Appuntamenti in un intervallo di date (es. per avvisare i clienti prima delle ferie). */
    suspend fun appuntamentiNelPeriodo(dal: LocalDate, al: LocalDate): List<Pair<LocalDate, Appuntamento>> =
        withContext(Dispatchers.IO) {
            generateSequence(dal) { it.plusDays(1) }
                .takeWhile { !it.isAfter(al) }
                .flatMap { data ->
                    val giorno = archivio.leggi<GiornoAgenda>(archivio.percorsoGiorno(data))
                    giorno?.appuntamenti.orEmpty().map { data to it }.asSequence()
                }
                .toList()
        }

    // ---------- Clienti ----------

    fun cliente(id: String): Cliente? = _clienti.value.firstOrNull { it.id == id }

    /** Cliente con lo stesso numero (scritto anche in modo diverso, es. con +39). */
    fun clientePerTelefono(numero: String): Cliente? =
        _clienti.value.firstOrNull { Rubrica.stessoNumero(it.telefono, numero) }

    fun cerca(testo: String): List<Cliente> {
        val t = testo.trim().lowercase()
        if (t.isEmpty()) return _clienti.value.sortedBy { it.nomeCompleto.lowercase() }
        return _clienti.value
            .filter { it.nomeCompleto.lowercase().contains(t) || it.telefono.contains(t) }
            .sortedBy { it.nomeCompleto.lowercase() }
    }

    /** Aggiunge o aggiorna un cliente; restituisce il cliente salvato. */
    suspend fun salvaCliente(cliente: Cliente): Cliente {
        val daSalvare = if (cliente.id.isBlank()) cliente.copy(id = nuovoId()) else cliente
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val esistente = _clienti.value.firstOrNull { it.id == daSalvare.id }
                // l'indice delle date lo gestisce solo il repository
                val conIndice = daSalvare.copy(dateAppuntamenti = esistente?.dateAppuntamenti.orEmpty())
                salvaClienti(_clienti.value.filter { it.id != daSalvare.id } + conIndice)
            }
        }
        return daSalvare
    }

    suspend fun eliminaCliente(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock { salvaClienti(_clienti.value.filter { it.id != id }) }
    }

    /** Storico appuntamenti: apre solo i file delle date presenti nell'indice. */
    suspend fun storico(cliente: Cliente): List<Pair<LocalDate, Appuntamento>> = withContext(Dispatchers.IO) {
        cliente.dateAppuntamenti.sortedDescending().flatMap { iso ->
            val data = LocalDate.parse(iso)
            archivio.leggi<GiornoAgenda>(archivio.percorsoGiorno(data))
                ?.appuntamenti.orEmpty()
                .filter { it.clienteId == cliente.id }
                .map { data to it }
        }
    }

    private fun aggiornaIndiceCliente(clienteId: String, data: LocalDate, presente: Boolean) {
        val iso = data.toString()
        val aggiornati = _clienti.value.map { c ->
            if (c.id != clienteId) c
            else {
                val date = if (presente) (c.dateAppuntamenti + iso).distinct() else c.dateAppuntamenti - iso
                c.copy(dateAppuntamenti = date.sorted())
            }
        }
        salvaClienti(aggiornati)
    }

    private fun salvaClienti(clienti: List<Cliente>) {
        archivio.scrivi(CLIENTI, Anagrafica(clienti))
        _clienti.value = clienti
    }

    // ---------- Admin ----------

    suspend fun salvaConfig(config: Config) = withContext(Dispatchers.IO) {
        mutex.withLock {
            archivio.scrivi(CONFIG, config)
            _config.value = config
        }
        _versioneAgenda.value++
    }

    suspend fun salvaChiusure(chiusure: Chiusure) = withContext(Dispatchers.IO) {
        mutex.withLock {
            archivio.scrivi(CHIUSURE, chiusure)
            _chiusure.value = chiusure
        }
        _versioneAgenda.value++
    }

    companion object {
        fun nuovoId(): String = UUID.randomUUID().toString().substring(0, 8)
    }
}
