package com.codingnerd.relay.data.ai

interface LocalAiEngine {
    suspend fun checkAvailability(): LocalAiStatus
    suspend fun summarizeThread(messages: List<String>): Result<String>
    suspend fun extractReminder(text: String): Result<AiReminderSuggestion?>
    suspend fun categorizeAmbiguousMessage(text: String): Result<String?>
}
