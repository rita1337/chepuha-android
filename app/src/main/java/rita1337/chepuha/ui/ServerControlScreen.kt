package rita1337.chepuha.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import rita1337.chepuha.network.QuizServer
import rita1337.chepuha.network.getLocalIpAddress

@Composable
fun ServerControlScreen(server: QuizServer, onStartGame: () -> Unit) {
    val myIp = remember { getLocalIpAddress() ?: "" }
    // Формируем URL с учетом динамического порта
    val serverUrl = "http://$myIp:${server.port}"

    // Генерируем QR-код, который ведет на http://ip:port/join
    val qrBitmap = remember(myIp, server.port) {
        if (myIp.isNotEmpty()) generateQrCode("$serverUrl/join") else null
    }

    val scope = rememberCoroutineScope()

    var isRunning by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ожидание запуска сервера...") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "РЕЖИМ ХОСТА", style = MaterialTheme.typography.labelMedium)

        Spacer(modifier = Modifier.height(16.dp))

        if (isRunning) {
            // Отображаем QR-код для подключения
            qrBitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "QR Code",
                    modifier = Modifier.size(200.dp)
                )
            }

            Text("Сканируйте, чтобы войти в игру", style = MaterialTheme.typography.bodySmall)
            Text(text = myIp, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

            Spacer(modifier = Modifier.height(24.dp))

            // СПИСОК ИГРОКОВ
            Text("Игроки в лобби (${server.players.size}):", style = MaterialTheme.typography.titleMedium)

            // Список будет обновляться автоматически, так как server.players — это mutableStateListOf
            Column(modifier = Modifier.fillMaxWidth().weight(1f).padding(8.dp)) {
                server.players.forEach { player ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = "🎮 ${player.name} ${if (player.ip == null) "(Вы)" else ""}",
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Кнопка НАЧАТЬ ИГРУ
            Button(onClick = {
                server.isGameStarted = true // Теперь все клиенты при следующем опросе увидят STARTED
                onStartGame() // Переключает экран самого хоста на game_server
            }) {
                Text("Начать игру")
            }

        } else {
            // Кнопка первичного запуска
            Spacer(modifier = Modifier.height(100.dp))
            Button(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        try {
                            server.start { msg -> statusText = msg }
                            isRunning = true
                        } catch (e: Exception) {
                            statusText = "Ошибка: ${e.message}"
                        }
                    }
                },
                modifier = Modifier.size(200.dp),
                shape = androidx.compose.foundation.shape.CircleShape
            ) {
                Text("ЗАПУСТИТЬ\nСЕРВЕР", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(text = statusText, style = MaterialTheme.typography.bodySmall)

        if (isRunning) {
            TextButton(onClick = {
                scope.launch(Dispatchers.IO) {
                    server.stop()
                    isRunning = false
                }
            }) {
                Text("Остановить сервер", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

fun generateQrCode(text: String): Bitmap {
    val size = 512 // Размер картинки
    val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    return Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).apply {
        for (x in 0 until size) {
            for (y in 0 until size) {
                setPixel(x, y, if (bits[x, y]) Color.BLACK else Color.WHITE)
            }
        }
    }
}
