package rita1337.chepuha.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.Parameters
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rita1337.chepuha.network.QuizServer

@Composable
fun QuizGameScreen(
    role: String,
    serverUrl: String? = null,
    serverInstance: QuizServer? = null,
    onFinish: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val questions = listOf("Кто?", "С кем?", "Когда?", "Где?", "Что делали?")
    var qIndex by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var isWaitingForOthers by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    // Используем remember, чтобы не создавать клиент на каждом рендере
    val client = remember { HttpClient(OkHttp) }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isWaitingForOthers) {
            CircularProgressIndicator(modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(16.dp))
            Text("Ждем, пока все игроки ответят...", style = MaterialTheme.typography.bodyLarge)

            // Запускаем цикл опроса сервера только ОДИН раз, когда экран перешел в режим ожидания
            LaunchedEffect(Unit) {
                scope.launch(Dispatchers.IO) {
                    var finalResults = ""
                    while (true) {
                        try {
                            if (role == "server") {
                                // Хост проверяет свою память
                                val allReady = serverInstance?.players?.all { p ->
                                    p.receivedAnswers.all { it.isNotBlank() }
                                } == true

                                if (allReady) {
                                    // Берем ответы для первого игрока (себя)
                                    finalResults = serverInstance?.players?.get(0)?.receivedAnswers?.joinToString("\n\n") ?: ""
                                    break
                                }
                            } else {
                                // Клиент опрашивает сервер по сети
                                val response = client.get("$serverUrl/results")
                                if (response.status == HttpStatusCode.OK) {
                                    finalResults = response.bodyAsText()
                                    break
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                        delay(2000) // Проверка каждые 2 секунды
                    }
                    withContext(Dispatchers.Main) {
                        onFinish(finalResults)
                    }
                }
            }
        } else {
            // ЭКРАН ВОПРОСОВ (ваш текущий код)
            Text("Вопрос ${qIndex + 1} из 5", style = MaterialTheme.typography.labelMedium)
            Text(questions[qIndex], style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))

            Button(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                onClick = {
                    val currentText = input
                    val currentQ = qIndex

                    scope.launch(Dispatchers.IO) {
                        try {
                            val success = if (role == "server") {
                                serverInstance?.processAnswer(0, currentQ, currentText)
                                true
                            } else {
                                val response = client.post("$serverUrl/send_answer") {
                                    setBody(FormDataContent(Parameters.build {
                                        append("text", currentText)
                                        append("qIndex", currentQ.toString())
                                    }))
                                }
                                response.status == HttpStatusCode.OK
                            }

                            if (success) {
                                withContext(Dispatchers.Main) {
                                    if (qIndex < 4) {
                                        qIndex++
                                        input = ""
                                    } else {
                                        isWaitingForOthers = true
                                        // Теперь LaunchedEffect подхватит это изменение и запустит цикл
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Ошибка сети", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                enabled = input.isNotBlank()
            ) {
                Text(if (qIndex < 4) "Далее" else "Готово")
            }
        }
    }
}