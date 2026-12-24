package it.pino.barbiere.data

import android.content.Context
import it.pino.barbiere.domain.Abilitazione
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** Il Gist letto con il token: nome del file (unico) e contenuto. */
data class FileLista(val nome: String, val testo: String)

class ErroreLista(messaggio: String) : Exception(messaggio)

/**
 * Lettura e modifica della lista degli abilitati (Gist) dall'app, per Admin › Accessi.
 * Il token GitHub (permesso "gist") lo incolla il gestore sul suo telefono: sta solo nelle
 * SharedPreferences di quel telefono, fuori dal backup e dalla copia zip, mai nell'APK.
 */
class ListaOnline(context: Context) {

    private val prefs = context.getSharedPreferences("accessi", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    var token: String?
        get() = prefs.getString(TOKEN, null)
        set(valore) {
            prefs.edit().apply { if (valore.isNullOrBlank()) remove(TOKEN) else putString(TOKEN, valore.trim()) }.apply()
        }

    suspend fun leggi(): FileLista = withContext(Dispatchers.IO) {
        val corpo = esegui(richiesta().get().build())
        val files = json.parseToJsonElement(corpo).jsonObject["files"]?.jsonObject
            ?: throw ErroreLista("Risposta di GitHub non valida")
        if (files.size != 1) throw ErroreLista("Il Gist deve contenere un solo file (ora ne ha ${files.size})")
        val (nome, file) = files.entries.single()
        FileLista(nome, file.jsonObject["content"]?.jsonPrimitive?.content.orEmpty())
    }

    suspend fun salva(file: FileLista) = withContext(Dispatchers.IO) {
        val corpo = buildJsonObject {
            putJsonObject("files") { putJsonObject(file.nome) { put("content", file.testo) } }
        }.toString()
        esegui(richiesta().patch(corpo.toRequestBody("application/json".toMediaType())).build())
        Unit
    }

    private fun richiesta(): Request.Builder {
        val t = token ?: throw ErroreLista("Manca il token GitHub")
        return Request.Builder()
            .url("https://api.github.com/gists/${Abilitazione.ID_GIST}")
            .header("Authorization", "Bearer $t")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
    }

    private fun esegui(r: Request): String = try {
        client.newCall(r).execute().use { risposta ->
            val corpo = risposta.body?.string().orEmpty()
            when (risposta.code) {
                in 200..299 -> corpo
                401 -> throw ErroreLista("Token GitHub non valido o scaduto: incollane uno nuovo")
                403, 404 -> throw ErroreLista("Il token non può modificare il Gist (serve il permesso \"gist\" dell'account Gionniemarx)")
                else -> throw ErroreLista("GitHub ha risposto con errore ${risposta.code}")
            }
        }
    } catch (e: ErroreLista) {
        throw e
    } catch (e: Exception) {
        throw ErroreLista("Nessuna connessione a GitHub: controlla la rete")
    }

    private companion object {
        const val TOKEN = "token_github"
    }
}
