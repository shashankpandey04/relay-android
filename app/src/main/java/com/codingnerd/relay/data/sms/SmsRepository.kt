package com.codingnerd.relay.data.sms

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.util.Log
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class SmsRepository(private val context: Context) {
    private val storage = SecureStorage(context)

    fun getActiveSims(): List<SubscriptionInfo> {
        return try {
            val sm = context.getSystemService(SubscriptionManager::class.java)
            sm?.activeSubscriptionInfoList ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getConversations(): List<Conversation> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<Long, Conversation>()
        val uri = Telephony.Sms.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ,
            Telephony.Sms.TYPE
        )

        try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val threadCol = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                val addressCol = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndex(Telephony.Sms.DATE)
                val readCol = cursor.getColumnIndex(Telephony.Sms.READ)

                while (cursor.moveToNext()) {
                    val threadId = if (threadCol != -1) cursor.getLong(threadCol) else 0L
                    if (threadId == 0L) continue
                    if (!map.containsKey(threadId)) {
                        val address = if (addressCol != -1) cursor.getString(addressCol) ?: "Unknown" else "Unknown"
                        val body = if (bodyCol != -1) cursor.getString(bodyCol) ?: "" else ""
                        val date = if (dateCol != -1) cursor.getLong(dateCol) else System.currentTimeMillis()
                        val read = if (readCol != -1) cursor.getInt(readCol) else 1
                        val unread = if (read == 0) 1 else 0

                        map[threadId] = Conversation(
                            threadId = threadId,
                            address = address,
                            snippet = body,
                            date = date,
                            unreadCount = unread
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SmsRepository", "Error reading conversations", e)
        }
        map.values.sortedByDescending { it.date }
    }

    suspend fun getMessagesForThread(threadId: Long): List<SmsMessage> = withContext(Dispatchers.IO) {
        val list = mutableListOf<SmsMessage>()
        val uri = Telephony.Sms.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ
        )
        val selection = "${Telephony.Sms.THREAD_ID} = ?"
        val selectionArgs = arrayOf(threadId.toString())

        try {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                "${Telephony.Sms.DATE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(Telephony.Sms._ID)
                val threadCol = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                val addressCol = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndex(Telephony.Sms.DATE)
                val typeCol = cursor.getColumnIndex(Telephony.Sms.TYPE)
                val readCol = cursor.getColumnIndex(Telephony.Sms.READ)

                while (cursor.moveToNext()) {
                    val id = if (idCol != -1) cursor.getLong(idCol) else 0L
                    val tId = if (threadCol != -1) cursor.getLong(threadCol) else threadId
                    val address = if (addressCol != -1) cursor.getString(addressCol) ?: "Unknown" else "Unknown"
                    val body = if (bodyCol != -1) cursor.getString(bodyCol) ?: "" else ""
                    val date = if (dateCol != -1) cursor.getLong(dateCol) else System.currentTimeMillis()
                    val type = if (typeCol != -1) cursor.getInt(typeCol) else 1
                    val read = if (readCol != -1) cursor.getInt(readCol) else 1

                    list.add(SmsMessage(id, tId, address, body, date, type, read))
                }
            }
        } catch (e: Exception) {
            Log.e("SmsRepository", "Error reading messages for thread $threadId", e)
        }
        list
    }

    suspend fun sendSms(address: String, body: String, subscriptionId: Int? = null): Boolean = withContext(Dispatchers.IO) {
        try {
            val baseSmsManager = context.getSystemService(SmsManager::class.java)
            val smsManager = if (subscriptionId != null && subscriptionId != -1) {
                baseSmsManager.createForSubscriptionId(subscriptionId)
            } else {
                baseSmsManager
            }

            if (body.length > 160) {
                val parts = smsManager.divideMessage(body)
                smsManager.sendMultipartTextMessage(address, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(address, null, body, null, null)
            }

            // Insert into Telephony Sent folder so it appears immediately
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, System.currentTimeMillis())
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                put(Telephony.Sms.READ, 1)
            }
            context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)

            // Push webhook if paired
            pushOutgoingWebhook(address, body)
            true
        } catch (e: Exception) {
            Log.e("SmsRepository", "Failed to send SMS", e)
            false
        }
    }

    suspend fun pushOutgoingWebhook(address: String, body: String) {
        val serverUrl = storage.serverUrl
        val token = storage.deviceToken
        if (serverUrl.isBlank() || token.isBlank()) return

        try {
            val api = RetrofitClient.createService(serverUrl)
            val isoDate = getIsoTimestamp(System.currentTimeMillis())
            val payload = SmsWebhookPayload(
                external_id = "out_${System.currentTimeMillis()}_${address.hashCode()}",
                conversation_id = address,
                sender = address,
                body = body,
                timestamp = isoDate,
                direction = "outgoing"
            )
            api.sendWebhook("Bearer $token", payload)
        } catch (e: Exception) {
            Log.e("SmsRepository", "Failed to push outgoing webhook", e)
        }
    }

    suspend fun syncAllMessages(): Boolean = withContext(Dispatchers.IO) {
        val serverUrl = storage.serverUrl
        val token = storage.deviceToken
        if (serverUrl.isBlank() || token.isBlank()) return@withContext false

        try {
            val allMessages = mutableListOf<SmsWebhookPayload>()
            val uri = Telephony.Sms.CONTENT_URI
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE
            )

            context.contentResolver.query(uri, projection, null, null, "${Telephony.Sms.DATE} DESC")?.use { cursor ->
                val idCol = cursor.getColumnIndex(Telephony.Sms._ID)
                val addressCol = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndex(Telephony.Sms.DATE)
                val typeCol = cursor.getColumnIndex(Telephony.Sms.TYPE)

                while (cursor.moveToNext()) {
                    val id = if (idCol != -1) cursor.getLong(idCol) else 0L
                    val address = if (addressCol != -1) cursor.getString(addressCol) ?: "Unknown" else "Unknown"
                    val body = if (bodyCol != -1) cursor.getString(bodyCol) ?: "" else ""
                    val date = if (dateCol != -1) cursor.getLong(dateCol) else System.currentTimeMillis()
                    val type = if (typeCol != -1) cursor.getInt(typeCol) else 1
                    val direction = if (type == Telephony.Sms.MESSAGE_TYPE_INBOX) "incoming" else "outgoing"

                    allMessages.add(
                        SmsWebhookPayload(
                            external_id = "sms_$id",
                            conversation_id = address,
                            sender = address,
                            body = body,
                            timestamp = getIsoTimestamp(date),
                            direction = direction
                        )
                    )
                }
            }

            val api = RetrofitClient.createService(serverUrl)
            // Send in chunks of 50
            for (chunk in allMessages.chunked(50)) {
                val req = SyncRequest(messages = chunk)
                val resp = api.syncMessages("Bearer $token", req)
                if (!resp.isSuccessful) {
                    Log.w("SmsRepository", "Sync chunk failed: ${resp.code()}")
                }
            }

            storage.lastSyncAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            true
        } catch (e: Exception) {
            Log.e("SmsRepository", "Sync failed", e)
            false
        }
    }

    private fun getIsoTimestamp(timeMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(timeMillis))
    }
}
