package rita1337.chepuha

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.ktor.client.engine.okhttp.*
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.withContext
import rita1337.chepuha.network.QuizServer
import rita1337.chepuha.ui.ChoiceScreen
import rita1337.chepuha.ui.ClientConnectScreen
import rita1337.chepuha.ui.QuizGameScreen
import rita1337.chepuha.ui.ResultsScreen
import rita1337.chepuha.ui.ServerControlScreen
import rita1337.chepuha.ui.WaitingScreen

class MainActivity : ComponentActivity() {
    private val server = QuizServer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val scope = rememberCoroutineScope()
            val context = androidx.compose.ui.platform.LocalContext.current

            var screen by remember { mutableStateOf("choice") }
            var serverUrl by remember { mutableStateOf("") }
            var results by remember { mutableStateOf("") }
            val client = remember { HttpClient(OkHttp) }

            when (screen) {
                "choice" -> ChoiceScreen { role -> screen = role }

                "server" -> ServerControlScreen(server) { screen = "game_server" }

                "client" -> ClientConnectScreen { url ->
                    scope.launch(Dispatchers.IO) {
                        try {
                            val response = client.get("$url/join").bodyAsText()
                            if (response == "OK") {
                                withContext(Dispatchers.Main) {
                                    serverUrl = url
                                    screen = "waiting_for_start" // ПЕРЕХОДИМ В РЕЖИМ ОЖИДАНИЯ
                                }
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Ошибка подключения", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                "waiting_for_start" -> WaitingScreen(serverUrl, client) {
                    screen = "game_client" // Переходим к вопросам, когда сервер даст отмашку
                }

                "game_server" -> QuizGameScreen("server", serverInstance = server) {
                    results = it
                    screen = "results"
                }

                "game_client" -> QuizGameScreen("client", serverUrl = serverUrl) {
                    results = it
                    screen = "results"
                }

                "results" -> ResultsScreen(results) {
                    server.stop()
                    screen = "choice"
                }
            }
        }
    }
}
