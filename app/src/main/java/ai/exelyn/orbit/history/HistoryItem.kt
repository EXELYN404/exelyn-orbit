package ai.exelyn.orbit.history

data class HistoryItem(
    val query: String,
    val title: String,
    val timestamp: Long = 0L
)
