package com.codingnerd.relay.data.sms

data class Conversation(
    val threadId: Long,
    val address: String,
    val snippet: String,
    val date: Long,
    val unreadCount: Int,
    val recipientName: String? = null
)

data class SmsMessage(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int, // 1 = inbox (received), 2 = sent
    val read: Int
)

data class SmsWebhookPayload(
    val external_id: String,
    val conversation_id: String,
    val sender: String,
    val body: String,
    val timestamp: String,
    val direction: String // "incoming" or "outgoing"
)

data class SyncRequest(
    val messages: List<SmsWebhookPayload>
)

data class QrPayload(
    val server_url: String,
    val session_id: String,
    val pairing_token: String
)

data class ClaimRequest(
    val session_id: String,
    val pairing_token: String,
    val device_name: String
)

data class ClaimResponse(
    val device_token: String,
    val device_id: String,
    val user_id: String
)

data class OutboxJob(
    val outbox_id: String,
    val recipient: String,
    val body: String,
    val created_at: String
)

data class OutboxAckRequest(
    val status: String, // "sent" or "failed"
    val external_id: String?,
    val error: String?
)
