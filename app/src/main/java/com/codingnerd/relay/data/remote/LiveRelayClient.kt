package com.codingnerd.relay.data.remote

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.sms.Conversation
import com.codingnerd.relay.data.sms.SmsMessage
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.*
import java.util.concurrent.TimeUnit

class LiveRelayClient private constructor(private val context: Context) {
    private val storage = SecureStorage(context)
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private var reconnectJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun start() {
        if (!storage.livePersonalSyncEnabled) return
        val serverUrl = storage.serverUrl
        val token = storage.deviceToken
        if (serverUrl.isBlank() || token.isBlank()) return

        val wsUrl = serverUrl
            .replace("http://", "ws://")
            .replace("https://", "wss://")
            .let { if (it.endsWith("/")) it else "$it/" } + "ws/device/live?token=$token"

        val request = Request.Builder().url(wsUrl).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _isConnected.value = true
                reconnectJob?.cancel()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    handleIncomingMessage(text)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _isConnected.value = false
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _isConnected.value = false
                scheduleReconnect()
            }
        })
    }

    fun stop() {
        reconnectJob?.cancel()
        webSocket?.close(1000, "App paused or stopped")
        webSocket = null
        _isConnected.value = false
    }

    private fun scheduleReconnect() {
        if (!storage.livePersonalSyncEnabled) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            delay(5000)
            start()
        }
    }

    fun sendLiveIncoming(sender: String, body: String, timestamp: String) {
        if (!_isConnected.value) return
        if (!isPersonalNumber(sender)) return

        val obj = JsonObject().apply {
            addProperty("type", "personal.incoming")
            addProperty("sender", sender)
            addProperty("body", body)
            addProperty("timestamp", timestamp)
        }
        webSocket?.send(obj.toString())
    }

    private suspend fun handleIncomingMessage(text: String) {
        try {
            val json = Gson().fromJson(text, JsonObject::class.java)
            val type = json.get("type")?.asString ?: return

            when (type) {
                "personal.sync_request" -> {
                    val target = json.get("target")?.asString ?: "conversations"
                    if (target == "conversations") {
                        sendPersonalConversations()
                    } else if (target == "messages") {
                        val threadId = json.get("thread_id")?.asLong ?: 0L
                        val recipient = json.get("recipient")?.asString ?: ""
                        sendPersonalMessages(threadId, recipient)
                    }
                }
                "personal.send" -> {
                    val requestId = json.get("request_id")?.asString ?: ""
                    val recipient = json.get("recipient")?.asString ?: ""
                    val body = json.get("body")?.asString ?: ""
                    sendPersonalSms(requestId, recipient, body)
                }
            }
        } catch (_: Exception) {}
    }

    private suspend fun sendPersonalConversations() = withContext(Dispatchers.IO) {
        val list = mutableListOf<Conversation>()
        val uri = Telephony.Sms.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ
        )

        try {
            context.contentResolver.query(uri, projection, null, null, "${Telephony.Sms.DATE} DESC")?.use { cursor ->
                val threadCol = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                val addressCol = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndex(Telephony.Sms.DATE)
                val readCol = cursor.getColumnIndex(Telephony.Sms.READ)

                val processedThreads = mutableSetOf<Long>()
                while (cursor.moveToNext()) {
                    val threadId = if (threadCol != -1) cursor.getLong(threadCol) else 0L
                    val address = if (addressCol != -1) cursor.getString(addressCol) ?: "" else ""
                    if (threadId == 0L || !isPersonalNumber(address)) continue

                    if (!processedThreads.contains(threadId)) {
                        processedThreads.add(threadId)
                        val body = if (bodyCol != -1) cursor.getString(bodyCol) ?: "" else ""
                        val date = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                        val read = if (readCol != -1) cursor.getInt(readCol) else 1

                        list.add(Conversation(threadId, address, body, date, if (read == 0) 1 else 0))
                    }
                }
            }
        } catch (_: Exception) {}

        val responseObj = JsonObject().apply {
            addProperty("type", "personal.conversations")
            add("conversations", Gson().toJsonTree(list))
        }
        webSocket?.send(responseObj.toString())
    }

    private suspend fun sendPersonalMessages(threadId: Long, recipient: String) = withContext(Dispatchers.IO) {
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
        val selection = if (threadId > 0L) "${Telephony.Sms.THREAD_ID} = ?" else "${Telephony.Sms.ADDRESS} = ?"
        val selectionArgs = arrayOf(if (threadId > 0L) threadId.toString() else recipient)

        try {
            context.contentResolver.query(uri, projection, selection, selectionArgs, "${Telephony.Sms.DATE} ASC")?.use { cursor ->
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
                    val address = if (addressCol != -1) cursor.getString(addressCol) ?: "" else ""
                    val body = if (bodyCol != -1) cursor.getString(bodyCol) ?: "" else ""
                    val date = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val type = if (typeCol != -1) cursor.getInt(typeCol) else 1
                    val read = if (readCol != -1) cursor.getInt(readCol) else 1

                    list.add(SmsMessage(id, tId, address, body, date, type, read))
                }
            }
        } catch (_: Exception) {}

        val responseObj = JsonObject().apply {
            addProperty("type", "personal.messages")
            addProperty("thread_id", threadId)
            addProperty("recipient", recipient)
            add("messages", Gson().toJsonTree(list))
        }
        webSocket?.send(responseObj.toString())
    }

    private suspend fun sendPersonalSms(requestId: String, recipient: String, body: String) = withContext(Dispatchers.IO) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            sendAck(requestId, "failed", "SEND_SMS permission missing")
            return@withContext
        }

        try {
            val smsManager = context.getSystemService(SmsManager::class.java)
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

            sendAck(requestId, "sent", null)
        } catch (e: Exception) {
            sendAck(requestId, "failed", e.localizedMessage ?: "SmsManager error")
        }
    }

    private fun sendAck(requestId: String, status: String, error: String?) {
        val obj = JsonObject().apply {
            addProperty("type", "personal.send_ack")
            addProperty("request_id", requestId)
            addProperty("status", status)
            if (error != null) addProperty("error", error) else add("error", null)
        }
        webSocket?.send(obj.toString())
    }

    fun isPersonalNumber(address: String): Boolean {
        if (address.isBlank()) return false
        val clean = address.replace(Regex("[^A-Za-z0-9]"), "")
        val hasLetters = clean.any { it in 'A'..'Z' || it in 'a'..'z' }
        if (hasLetters && clean.length <= 10) return false
        return !hasLetters || clean.length > 10
    }

    companion object {
        private var instance: LiveRelayClient? = null
        fun getInstance(context: Context): LiveRelayClient {
            if (instance == null) {
                instance = LiveRelayClient(context.applicationContext)
            }
            return instance!!
        }
    }
}
