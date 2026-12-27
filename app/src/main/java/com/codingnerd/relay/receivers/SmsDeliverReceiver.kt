package com.codingnerd.relay.receivers

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.LiveRelayClient
import com.codingnerd.relay.data.remote.RetrofitClient
import com.codingnerd.relay.data.sms.SmsWebhookPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_DELIVER_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isNullOrEmpty()) return

            val address = messages[0]?.originatingAddress ?: "Unknown"
            val fullBody = buildString {
                for (msg in messages) {
                    append(msg?.messageBody ?: "")
                }
            }
            val timestamp = System.currentTimeMillis()

            // 1. Insert into Telephony Provider Inbox
            try {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, fullBody)
                    put(Telephony.Sms.DATE, timestamp)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                    put(Telephony.Sms.READ, 0)
                }
                context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
            } catch (e: Exception) {
                Log.e("SmsDeliverReceiver", "Failed to insert incoming SMS", e)
            }

            // 2. Handle Personal vs A2P routing
            val liveClient = LiveRelayClient.getInstance(context)
            val isPersonal = liveClient.isPersonalNumber(address)

            CoroutineScope(Dispatchers.IO).launch {
                val storage = SecureStorage(context)
                val serverUrl = storage.serverUrl
                val token = storage.deviceToken

                val isoDate = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date(timestamp))

                if (isPersonal) {
                    // Core Privacy Rule: Personal chats are never queued or saved on the backend database.
                    // Push live over WebSocket only if enabled and connected.
                    if (storage.livePersonalSyncEnabled) {
                        try {
                            liveClient.sendLiveIncoming(address, fullBody, isoDate)
                        } catch (e: Exception) {
                            Log.e("SmsDeliverReceiver", "Failed to send live personal incoming SMS", e)
                        }
                    }
                } else {
                    // A2P / Business message -> push webhook to backend DB
                    if (serverUrl.isNotBlank() && token.isNotBlank()) {
                        try {
                            val api = RetrofitClient.createService(serverUrl)
                            val payload = SmsWebhookPayload(
                                external_id = "inc_${timestamp}_${address.hashCode()}",
                                conversation_id = address,
                                sender = address,
                                body = fullBody,
                                timestamp = isoDate,
                                direction = "incoming"
                            )
                            api.sendWebhook("Bearer $token", payload)
                        } catch (e: Exception) {
                            Log.e("SmsDeliverReceiver", "Failed to push incoming A2P webhook", e)
                        }
                    }
                }
            }
        }
    }
}
