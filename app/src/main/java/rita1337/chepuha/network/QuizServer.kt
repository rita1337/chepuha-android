package rita1337.chepuha.network

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.netty.NettyApplicationEngine
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.NetworkInterface
import java.util.Collections
import kotlin.text.toInt
import rita1337.chepuha.models.Player
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class QuizServer {
    val port: Int = (27000..57000).random()
    private var server: NettyApplicationEngine? = null
    val players = mutableStateListOf<Player>()
    private val TOTAL_QUESTIONS = 5
    var isGameStarted by mutableStateOf(false)

    fun start(onLog: (String) -> Unit) {
        // Добавляем хоста
        if (players.isEmpty()) {
            players.add(Player(0, "Я (Хост)", null))
        }

        server = embeddedServer(Netty, port = port) {
            routing {
                get("/join") {
                    val ip = call.request.local.remoteHost
                    if (players.none { it.ip == ip }) {
                        val newId = players.size
                        // Используем Dispatchers.Main для обновления списка
                        withContext(Dispatchers.Main) {
                            players.add(Player(newId, "Игрок $newId", ip))
                        }
                        onLog("Подключился Игрок $newId ($ip)")
                    }
                    call.respondText("OK")
                }

                get("/status") {
                    if (isGameStarted) {
                        call.respondText("STARTED")
                    } else {
                        call.respondText("WAITING")
                    }
                }

                post("/send_answer") {
                    val params = call.receiveParameters()
                    val text = params["text"] ?: ""
                    val qIndex = params["qIndex"]?.toInt() ?: 0

                    val ip = call.request.local.remoteHost
                    val sender = players.find { it.ip == ip }

                    if (sender != null) {
                        processAnswer(sender.id, qIndex, text)
                        call.respondText("OK")
                    } else {
                        call.respond(HttpStatusCode.NotFound)
                    }
                }

                get("/results") {
                    val isEveryoneFinished = players.all { p -> p.receivedAnswers.all { it.isNotBlank() } }

                    if (isEveryoneFinished) {
                        val ip = call.request.local.remoteHost
                        // Если IP не найден (это хост), берем первого игрока
                        val player = players.find { it.ip == ip } ?: players.firstOrNull()
                        call.respondText(player?.receivedAnswers?.joinToString("\n\n") ?: "")
                    } else {
                        call.respond(HttpStatusCode.Accepted, "WAIT")
                    }
                }
            }
        }.start(wait = false)

        onLog("Сервер запущен на порту: $port")
    }

    fun processAnswer(senderId: Int, qIndex: Int, text: String) {
        val targetPlayerId = (senderId + qIndex) % players.size

        // Выполняем в Main потоке, чтобы Compose State List гарантированно увидел изменения
        // и чтобы избежать конфликтов при одновременной записи
        synchronized(players) {
            val targetPlayer = players.find { it.id == targetPlayerId }
            targetPlayer?.let {
                if (qIndex in 0 until TOTAL_QUESTIONS) {
                    it.receivedAnswers[qIndex] = text
                    // Маленький хак для Compose: если мы меняем содержимое объекта ВНУТРИ списка,
                    // список не всегда понимает, что он изменился.
                    // Но для логики 'all { isNotBlank() }' на сервере это сработает.
                }
            }
        }
    }

    fun stop() {
        server?.stop(500, 1000)
        players.clear()
    }
}

fun getLocalIpAddress(): String? {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        for (networkInterface in Collections.list(interfaces)) {
            val addresses = networkInterface.inetAddresses
            for (inetAddress in Collections.list(addresses)) {
                // Нам нужен IPv4 и не loopback (не внутренний адрес 127.0.0.1)
                if (!inetAddress.isLoopbackAddress &&
                    inetAddress is java.net.Inet4Address) {
                    return inetAddress.hostAddress
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return null
}