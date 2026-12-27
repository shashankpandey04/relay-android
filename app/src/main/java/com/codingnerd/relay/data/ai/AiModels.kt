package com.codingnerd.relay.data.ai

enum class LocalAiStatus {
    AVAILABLE,
    DOWNLOADABLE,
    UNSUPPORTED,
    DISABLED
}

data class AiReminderSuggestion(
    val title: String,
    val dueText: String,
    val confidence: Float
)
