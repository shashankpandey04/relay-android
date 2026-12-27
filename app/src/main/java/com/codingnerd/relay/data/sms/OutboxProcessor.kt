package com.codingnerd.relay.data.sms

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.RetrofitClient
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OutboxProcessor(private val context: Context) {
    private val storage = SecureStorage(context)
    private val smsRepository = SmsRepository(context)

    // In-memory deduplication set for the current process lifecycle
    companion object {
        private val processedIds = mutableSetOf<String>()
    }

    suspend fun processOutbox(): Boolean = withContext(Dispatchers.IO) {
        if (!storage.crossDeviceSendingEnabled) return@withContext false
        val serverUrl = storage.serverUrl
        val token = storage.deviceToken
        if (serverUrl.isBlank() || token.isBlank()) return@withContext false

        val hasSendPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSendPermission) return@withContext false

        try {
            val api = RetrofitClient.createService(serverUrl)
            val resp = api.getPendingOutbox("Bearer $token")
            if (!resp.isSuccessful || resp.body() == null) return@withContext false

            val jsonElement = resp.body()!!
            val jobs = mutableListOf<OutboxJob>()

            try {
                if (jsonElement.isJsonArray) {
                    val array = jsonElement.asJsonArray
                    for (element in array) {
                        val job = Gson().fromJson(element, OutboxJob::class.java)
                        if (job != null && !job.outbox_id.isNullOrBlank()) {
                            jobs.add(job)
                        }
                    }
                } else if (jsonElement.isJsonObject) {
                    val obj = jsonElement.asJsonObject
                    if (obj.has("items") && obj.get("items").isJsonArray) {
                        val array = obj.getAsJsonArray("items")
                        for (element in array) {
                            val job = Gson().fromJson(element, OutboxJob::class.java)
                            if (job != null && !job.outbox_id.isNullOrBlank()) {
                                jobs.add(job)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("OutboxProcessor", "Failed to parse pending outbox response")
            }

            var successCount = 0
            var failCount = 0

            val smsManager = context.getSystemService(SmsManager::class.java)

            for (job in jobs) {
                if (processedIds.contains(job.outbox_id)) continue

                val recipient = job.recipient
                val body = job.body

                if (recipient.isBlank() || body.isBlank()) {
                    // Ack as failed due to invalid data
                    try {
                        api.ackOutbox(
                            "Bearer $token",
                            job.outbox_id,
                            OutboxAckRequest("failed", null, "Invalid recipient or body")
                        )
                        processedIds.add(job.outbox_id)
                        failCount++
                    } catch (_: Exception) {}
                    continue
                }

                try {
                    val externalId = "outbox_${System.currentTimeMillis()}_${job.outbox_id.hashCode()}"

                    // Send SMS via SmsManager (supporting multipart if > 160 chars)
                    if (body.length > 160) {
                        val parts = smsManager.divideMessage(body)
                        smsManager.sendMultipartTextMessage(recipient, null, parts, null, null)
                    } else {
                        smsManager.sendTextMessage(recipient, null, body, null, null)
                    }

                    // Insert into Telephony Sent folder
                    try {
                        val values = ContentValues().apply {
                            put(Telephony.Sms.ADDRESS, recipient)
                            put(Telephony.Sms.BODY, body)
                            put(Telephony.Sms.DATE, System.currentTimeMillis())
                            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                            put(Telephony.Sms.READ, 1)
                        }
                        context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
                    } catch (_: Exception) {}

                    // Push outgoing webhook
                    try {
                        smsRepository.pushOutgoingWebhook(recipient, body)
                    } catch (_: Exception) {}

                    // Acknowledge success back to backend
                    try {
                        api.ackOutbox(
                            "Bearer $token",
                            job.outbox_id,
                            OutboxAckRequest("sent", externalId, null)
                        )
                        processedIds.add(job.outbox_id)
                        successCount++
                    } catch (ackEx: Exception) {
                        // Handle offline/timeout failures cleanly without marking a job failed if network call dropped
                        Log.w("OutboxProcessor", "Ack network call dropped for success job")
                    }

                } catch (sendEx: Exception) {
                    Log.e("OutboxProcessor", "Failed to send outbox job")
                    // Only mark failed when SMS send itself fails
                    try {
                        api.ackOutbox(
                            "Bearer $token",
                            job.outbox_id,
                            OutboxAckRequest("failed", null, sendEx.localizedMessage ?: "SmsManager send error")
                        )
                        processedIds.add(job.outbox_id)
                        failCount++
                    } catch (_: Exception) {}
                }
            }

            storage.lastOutboxCheckAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            storage.outboxProcessedCount += successCount
            storage.outboxFailedCount += failCount
            true
        } catch (e: Exception) {
            Log.e("OutboxProcessor", "Error processing outbox")
            false
        }
    }
}
