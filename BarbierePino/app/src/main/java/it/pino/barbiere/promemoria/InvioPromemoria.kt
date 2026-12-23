package it.pino.barbiere.promemoria

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import it.pino.barbiere.MainActivity
import it.pino.barbiere.R
import it.pino.barbiere.data.Repository
import it.pino.barbiere.domain.Promemoria
import it.pino.barbiere.domain.Turno
import it.pino.barbiere.model.Appuntamento
import it.pino.barbiere.model.Cliente
import it.pino.barbiere.model.ImpostazioniPromemoria
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Un cliente da avvisare: [cellulare] null = nessun cellulare, si salta. */
data class VocePromemoria(
    val appuntamento: Appuntamento,
    val cliente: Cliente?,
    val cellulare: String?,
    val testo: String,
)

/** SIM del telefono, per la scelta in Admin quando ce ne sono due. */
data class Sim(val id: Int, val nome: String)

/**
 * Parte Android dei promemoria: allarme dell'invio, elenco dei clienti, invio degli SMS,
 * notifiche e apertura di WhatsApp. La logica pura è in domain/Promemoria.kt.
 */
object InvioPromemoria {

    private const val CANALE = "promemoria"
    private const val ID_NOTIFICA = 4201
    const val EXTRA_APRI = "apri"
    const val EXTRA_TURNO = "turno"
    const val APRI_PROMEMORIA = "promemoria"

    // ---------- Elenco ----------

    /** Clienti ancora da avvisare per [turno] del giorno [data], a partire dal minuto [riferimento]. */
    suspend fun elenco(repo: Repository, data: LocalDate, turno: Turno, riferimento: Int): List<VocePromemoria> {
        val imp = repo.config.value.promemoria
        if (!repo.statoGiorno(data).aperto) return emptyList()
        val appuntamenti = repo.giorno(data).appuntamenti
        return Promemoria.daAvvisare(appuntamenti, turno, riferimento, imp.saltaEntroMinuti).map { voce(repo, imp, it) }
    }

    fun voce(repo: Repository, imp: ImpostazioniPromemoria, app: Appuntamento): VocePromemoria {
        val cliente = repo.cliente(app.clienteId)
        return VocePromemoria(
            appuntamento = app,
            cliente = cliente,
            cellulare = cliente?.let { Promemoria.cellulare(it.telefono) },
            testo = Promemoria.testo(imp.testo, cliente?.nome.orEmpty(), app.ora, app.nomeServizio),
        )
    }

    // ---------- Allarme ----------

    /** Programma (o annulla, se i promemoria sono spenti) l'allarme del prossimo invio. */
    fun programma(context: Context, repo: Repository) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = intentAllarme(context, null)
        alarm.cancel(pi)
        val prossimo = Promemoria.prossimoInvio(
            LocalDateTime.now(), repo.config.value.promemoria,
            { d -> repo.statoGiorno(d).let { if (it.aperto) it.fasce else emptyList() } },
        ) ?: return
        val millis = prossimo.quando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val conTurno = intentAllarme(context, prossimo.turno)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, conTurno)
        } else {
            // senza permesso per gli allarmi esatti: Android può ritardarlo di qualche minuto
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, conTurno)
        }
    }

    private fun intentAllarme(context: Context, turno: Turno?): PendingIntent {
        val intent = Intent(context, RicevitorePromemoria::class.java).setAction(RicevitorePromemoria.AZIONE_INVIO)
        if (turno != null) intent.putExtra(EXTRA_TURNO, turno.name)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    // ---------- SMS ----------

    fun puoInviareSms(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY_MESSAGING)

    /** Invia l'SMS (diviso in più parti se lungo); false se non è partito. */
    fun inviaSms(context: Context, sim: Int, cellulare: String, testo: String): Boolean = try {
        if (!puoInviareSms(context)) false
        else {
            val sms = gestoreSms(context, sim)
            val parti = sms.divideMessage(testo)
            sms.sendMultipartTextMessage("+$cellulare", null, parti, null, null)
            true
        }
    } catch (e: Exception) {
        false
    }

    @Suppress("DEPRECATION")
    private fun gestoreSms(context: Context, sim: Int): SmsManager {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = context.getSystemService(SmsManager::class.java)
            return if (sim >= 0) base.createForSubscriptionId(sim) else base
        }
        return if (sim >= 0) SmsManager.getSmsManagerForSubscriptionId(sim) else SmsManager.getDefault()
    }

    /** SIM attive (serve il permesso READ_PHONE_STATE; senza, elenco vuoto). */
    fun sim(context: Context): List<Sim> = try {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            emptyList()
        } else {
            context.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList.orEmpty()
                .map { Sim(it.subscriptionId, "SIM ${it.simSlotIndex + 1} – ${it.carrierName ?: it.displayName}") }
        }
    } catch (e: Exception) {
        emptyList()
    }

    /** Invia tutti gli SMS dell'elenco e segna gli inviati; restituisce quanti sono partiti. */
    suspend fun inviaTuttiSms(context: Context, repo: Repository, data: LocalDate, voci: List<VocePromemoria>): Int {
        val sim = repo.config.value.promemoria.sim
        val inviati = voci.filter { v -> v.cellulare != null && inviaSms(context, sim, v.cellulare, v.testo) }
        repo.segnaPromemoriaInviato(data, inviati.map { it.appuntamento.id })
        return inviati.size
    }

    // ---------- WhatsApp ----------

    fun apriWhatsApp(context: Context, cellulare: String, testo: String): Boolean = try {
        val uri = Uri.parse("https://wa.me/$cellulare?text=" + Uri.encode(testo))
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        true
    } catch (e: Exception) {
        false
    }

    // ---------- Notifiche ----------

    fun notifica(context: Context, titolo: String, testo: String, turno: Turno?) {
        val gestore = context.getSystemService(NotificationManager::class.java) ?: return
        gestore.createNotificationChannel(
            NotificationChannel(CANALE, "Promemoria ai clienti", NotificationManager.IMPORTANCE_HIGH),
        )
        val apri = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_APRI, APRI_PROMEMORIA)
        if (turno != null) apri.putExtra(EXTRA_TURNO, turno.name)
        val pi = PendingIntent.getActivity(
            context, 1, apri, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CANALE)
            .setSmallIcon(R.drawable.ic_adesso)
            .setContentTitle(titolo)
            .setContentText(testo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(testo))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(ID_NOTIFICA, n)
        }
    }
}
