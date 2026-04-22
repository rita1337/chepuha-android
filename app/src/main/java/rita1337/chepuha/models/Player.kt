package rita1337.chepuha.models

data class Player(
    val id: Int,
    val name: String,
    val ip: String?,
    val receivedAnswers: MutableList<String> = MutableList(5) { "" } // Должно быть так!
)