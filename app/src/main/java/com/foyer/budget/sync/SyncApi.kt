package com.foyer.budget.sync

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Échange avec le script Google Apps Script (une requête = envoi + réception). */
fun interface SyncApi {
    fun exchange(url: String, body: JSONObject): JSONObject
}

/** [offline] : le serveur est injoignable (pas d'internet) ; les modifications restent en attente. */
class SyncException(message: String, val offline: Boolean = false) : Exception(message)

private const val OFFLINE = "Hors ligne"

class HttpSyncApi : SyncApi {
    override fun exchange(url: String, body: JSONObject): JSONObject {
        val conn = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw SyncException("Adresse du script invalide")
        }
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            // Apps Script répond par une redirection vers googleusercontent.com : on la suit.
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw SyncException("Le serveur a répondu « erreur $code »")
            return try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw SyncException(
                    "Réponse inattendue : vérifiez l'URL du déploiement et que l'accès est « Tout le monde »"
                )
            }
        } catch (e: SyncException) {
            throw e
        } catch (e: UnknownHostException) {
            throw SyncException(OFFLINE, offline = true)
        } catch (e: ConnectException) {
            throw SyncException(OFFLINE, offline = true)
        } catch (e: NoRouteToHostException) {
            throw SyncException(OFFLINE, offline = true)
        } catch (e: SocketTimeoutException) {
            throw SyncException("Le serveur ne répond pas (délai dépassé)", offline = true)
        } catch (e: IOException) {
            throw SyncException("Erreur réseau : ${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn.disconnect()
        }
    }
}
