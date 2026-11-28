package fr.colombain.matv

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

// Petit formulaire web servi par le boîtier sur le réseau de la maison :
// on remplit la source depuis le Mac ou le téléphone au lieu de la télécommande.
// Actif seulement pendant que l'écran « Ajouter une source » est ouvert.
class RemoteForm(private val onReceived: (Map<String, String>) -> Unit) {

    private var server: ServerSocket? = null
    val port = 8765

    fun start() {
        val s = try { ServerSocket(port) } catch (e: Exception) { return }
        server = s
        thread(isDaemon = true) {
            while (!s.isClosed) {
                val client = try { s.accept() } catch (e: Exception) { break }
                thread(isDaemon = true) { handle(client) }
            }
        }
    }

    fun stop() { try { server?.close() } catch (_: Exception) {} }

    private fun handle(sock: Socket) {
        sock.use { so -> serve(so) }
    }

    private fun serve(so: Socket) {
        so.soTimeout = 10_000
        val input = so.getInputStream().buffered()
        val request = readLine(input) ?: return
        var length = 0
        while (true) {
            val h = readLine(input) ?: break
            if (h.isEmpty()) break
            if (h.lowercase().startsWith("content-length:")) length = h.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        val page = if (request.startsWith("POST") && length in 1..20_000) {
            val body = ByteArray(length)
            var read = 0
            while (read < length) { val n = input.read(body, read, length - read); if (n < 0) break; read += n }
            onReceived(parse(String(body, 0, read, Charsets.UTF_8)))
            DONE
        } else FORM
        val bytes = page.toByteArray(Charsets.UTF_8)
        so.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(bytes); flush()
        }
    }

    private fun readLine(i: java.io.InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = i.read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8000) return null
            sb.append(c.toChar())
        }
    }

    private fun parse(body: String) = body.split('&').mapNotNull {
        val k = it.substringBefore('=', "")
        if (k.isEmpty()) null else URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8")
    }.toMap()

    companion object {
        /**
         * Adresses du boîtier sur le réseau de la maison, la plus probable d'abord.
         * On écarte les interfaces internes (Wi-Fi Direct, point d'accès…) qui ont
         * aussi une adresse « locale » mais ne sont pas joignables depuis le Mac.
         */
        fun localIps(): List<String> = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .filter { n -> listOf("p2p", "ap", "dummy", "rmnet", "tun", "docker", "rndis", "swlan").none { n.name.startsWith(it) } }
                .sortedBy { n -> when { n.name.startsWith("eth") -> 0; n.name.startsWith("wlan") -> 1; else -> 2 } }
                .flatMap { n -> n.inetAddresses.toList().filter { it is Inet4Address && it.isSiteLocalAddress }.map { it.hostAddress!! } }
                .distinct()
        } catch (e: Exception) { emptyList() }

        fun localIp(): String? = localIps().firstOrNull()

        private const val STYLE = "<meta name=viewport content='width=device-width,initial-scale=1'><style>" +
            "body{margin:0;background:#0E1116;color:#F2F4F8;font:16px -apple-system,system-ui,sans-serif;display:flex;justify-content:center}" +
            "main{width:100%;max-width:520px;padding:32px 20px}h1{font-size:26px;margin:0 0 6px}p{color:#8A93A3;margin:0 0 24px}" +
            "label{display:block;color:#8A93A3;font-size:14px;margin:16px 0 6px}" +
            "input{box-sizing:border-box;width:100%;padding:14px;border-radius:12px;border:0;background:#171B22;color:#F2F4F8;font-size:16px}" +
            "fieldset{border:0;padding:0;margin:0 0 8px}legend{font-weight:600;margin-top:20px}" +
            "button{margin-top:24px;width:100%;padding:16px;border:0;border-radius:12px;background:#5B8CFF;color:#0E1116;font-size:17px;font-weight:600}" +
            "</style>"

        private val FORM = "<!doctype html><html lang=fr><head><meta charset=utf-8><title>Ma TV — source</title>$STYLE</head><body><main>" +
            "<h1>Ma TV — source</h1><p>Remplis <b>l'un des deux</b> blocs, puis Envoyer. La télé se connecte toute seule.</p>" +
            "<form method=post><fieldset><legend>Lien M3U</legend>" +
            "<label for=m3u>Lien de la playlist</label><input id=m3u name=m3u placeholder='https://…'></fieldset>" +
            "<fieldset><legend>Ou Xtream</legend>" +
            "<label for=server>Adresse du serveur</label><input id=server name=server placeholder='http://exemple.com:8080'>" +
            "<label for=user>Identifiant</label><input id=user name=user autocapitalize=off>" +
            "<label for=pass>Mot de passe</label><input id=pass name=pass type=password></fieldset>" +
            "<button type=submit>Envoyer à la télé</button></form></main></body></html>"

        private val DONE = "<!doctype html><html lang=fr><head><meta charset=utf-8><title>Envoyé</title>$STYLE</head><body><main>" +
            "<h1>Envoyé ✓</h1><p>Regarde ta télé : la connexion est en cours. Tu peux fermer cette page.</p></main></body></html>"
    }
}
