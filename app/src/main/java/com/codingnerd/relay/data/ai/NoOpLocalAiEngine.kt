package com.codingnerd.relay.data.ai

class NoOpLocalAiEngine : LocalAiEngine {
    override suspend fun checkAvailability(): LocalAiStatus = LocalAiStatus.UNSUPPORTED

    override suspend fun summarizeThread(messages: List<String>): Result<String> =
        Result.failure(Exception("AI not available"))

    override suspend fun extractReminder(text: String): Result<AiReminderSuggestion?> =
        Result.success(null)

    override suspend fun categorizeAmbiguousMessage(text: String): Result<String?> =
        Result.success(null)
}
