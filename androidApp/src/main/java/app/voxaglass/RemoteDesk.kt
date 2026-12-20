package app.voxaglass

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.voxaglass.core.codec
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.net.Inet4Address
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID

/** Opt-in LAN session. The capability lives only in the fragment and a custom request header. */
class RemoteDesk(private val studio: Studio, private val binding: String) : AutoCloseable {
    private val secret = UUID.randomUUID().toString().replace("-", "")
    private val jobs = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var running: ServerSocket? = null

    suspend fun start(): String = withContext(Dispatchers.IO) {
        val cm = studio.app.getSystemService(ConnectivityManager::class.java)
        val network = requireNotNull(cm.activeNetwork)
        val caps = requireNotNull(cm.getNetworkCapabilities(network))
        require(
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),
        )
        val addr = requireNotNull(cm.getLinkProperties(network)).linkAddresses.map { it.address }
            .first { it is Inet4Address && it.isSiteLocalAddress }
        val server = ServerSocket(0, 4, addr)
        running = server
        if (!jobs.isActive) server.close()
        jobs.launch {
            try {
                while (isActive) {
                    val client = server.accept()
                    client.use { runCatching { request(it) } }
                }
            } catch (failure: java.io.IOException) {
                if (isActive) {
                    withContext(Dispatchers.Main) {
                        android.util.Log.w("RemoteDesk", failure.javaClass.simpleName)
                        if (studio.deskUrl.endsWith("#$secret")) studio.disconnect()
                    }
                }
            } finally {
                server.close()
            }
        }
        "http://${addr.hostAddress}:${server.localPort}/#$secret"
    }

    private suspend fun request(socket: Socket) {
        socket.soTimeout = 2000
        val input = socket.getInputStream().buffered()
        fun line() = buildString {
            while (true) {
                val n = input.read()
                require(n >= 0 && length < 4096)
                if (n == 10) break
                if (n != 13) append(n.toChar())
            }
        }
        val path = line().split(' ')
        val headers = mutableMapOf<String, String>()
        for (i in 0..40) {
            val h = line()
            if (h.isEmpty()) break
            headers[h.substringBefore(':').lowercase()] = h.substringAfter(':').trim()
        }
        val host = "${socket.localAddress.hostAddress}:${socket.localPort}"
        require(headers["host"] == host)
        val body = when {
            path.take(2) == listOf("GET", "/") -> studio.app.assets.open("desk.html").bufferedReader().use { it.readText() }
            path.take(2) == listOf("POST", "/cue") &&
                headers["x-session"] == secret &&
                headers["origin"] == "http://$host" -> {
                val bytes = ByteArray(requireNotNull(headers["content-length"]?.toIntOrNull()).also { require(it in 1..4096) })
                java.io.DataInputStream(input).readFully(bytes)
                val command = codec.parseToJsonElement(bytes.decodeToString()).jsonObject
                withContext(Dispatchers.Main) { respond(command) }
            }
            else -> return
        }.toByteArray()
        val type = if (path.first() == "GET") "text/html" else "application/json"
        socket.getOutputStream().apply {
            write(
                (
                    "HTTP/1.1 200 OK\r\nConnection: close\r\nCache-Control: no-store\r\nX-Frame-Options: DENY\r\n" +
                        "Content-Type: $type; charset=utf-8\r\nContent-Length: ${body.size}\r\n\r\n"
                    ).toByteArray(),
            )
            write(body)
            flush()
        }
    }

    private fun respond(data: JsonObject): String = with(studio) {
        val b = requireNotNull(book)
        check(b.id == binding && jobs.isActive)
        val op = data.getValue("op").jsonPrimitive.content
        when (op) {
            "toggle" -> trigger()
            "repeat" -> repeatPhrase()
            "speed" -> changeSpeed(data.getValue("value").jsonPrimitive.float)
            "whisper" -> whisper(data.getValue("value").jsonPrimitive.content)
            "go" -> {
                val i = data.getValue("cell").jsonPrimitive.int
                val j = data.getValue("word").jsonPrimitive.int
                require(j in b.cells[i].words.indices)
                play(b, i, j)
            }
        }
        buildJsonObject {
            put("at", index)
            put("word", word)
            put("speed", speed)
            put("playing", playing)
            put("waiting", waiting)
            if (op == "load") {
                put("title", b.title)
                put("ru", ru)
                put(
                    "cells",
                    buildJsonArray {
                        b.cells.forEach { c ->
                            add(
                                buildJsonObject {
                                    put("title", c.heading)
                                    put("text", c.text)
                                    put("words", buildJsonArray { c.words.forEach { add(it.start) } })
                                },
                            )
                        }
                    },
                )
            }
        }.toString()
    }

    override fun close() {
        jobs.cancel()
        running?.close()
    }
}
