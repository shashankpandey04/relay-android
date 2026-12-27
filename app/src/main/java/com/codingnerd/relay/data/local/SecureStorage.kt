package com.codingnerd.relay.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureStorage(context: Context) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "relay_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            context.getSharedPreferences("relay_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SERVER_URL, value).apply()

    var deviceToken: String
        get() = prefs.getString(KEY_DEVICE_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_DEVICE_TOKEN, value).apply()

    var deviceName: String
        get() = prefs.getString(KEY_DEVICE_NAME, Build.MODEL ?: "Android Device") ?: ""
        set(value) = prefs.edit().putString(KEY_DEVICE_NAME, value).apply()

    var lastSyncAt: String
        get() = prefs.getString(KEY_LAST_SYNC_AT, "Never") ?: "Never"
        set(value) = prefs.edit().putString(KEY_LAST_SYNC_AT, value).apply()

    var crossDeviceSendingEnabled: Boolean
        get() = prefs.getBoolean(KEY_CROSS_DEVICE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_CROSS_DEVICE_ENABLED, value).apply()

    var livePersonalSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIVE_PERSONAL_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_LIVE_PERSONAL_ENABLED, value).apply()

    var aiBoostEnabled: Boolean
        get() = prefs.getBoolean(KEY_AI_BOOST_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AI_BOOST_ENABLED, value).apply()

    var aiSummaryEnabled: Boolean
        get() = prefs.getBoolean(KEY_AI_SUMMARY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AI_SUMMARY_ENABLED, value).apply()

    var aiRemindersEnabled: Boolean
        get() = prefs.getBoolean(KEY_AI_REMINDERS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AI_REMINDERS_ENABLED, value).apply()

    var lastOutboxCheckAt: String
        get() = prefs.getString(KEY_LAST_OUTBOX_CHECK, "Never") ?: "Never"
        set(value) = prefs.edit().putString(KEY_LAST_OUTBOX_CHECK, value).apply()

    var outboxProcessedCount: Int
        get() = prefs.getInt(KEY_OUTBOX_PROCESSED_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_OUTBOX_PROCESSED_COUNT, value).apply()

    var outboxFailedCount: Int
        get() = prefs.getInt(KEY_OUTBOX_FAILED_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_OUTBOX_FAILED_COUNT, value).apply()

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_DEVICE_TOKEN = "device_token"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        private const val KEY_CROSS_DEVICE_ENABLED = "cross_device_sending_enabled"
        private const val KEY_LIVE_PERSONAL_ENABLED = "live_personal_sync_enabled"
        private const val KEY_AI_BOOST_ENABLED = "ai_boost_enabled"
        private const val KEY_AI_SUMMARY_ENABLED = "ai_summary_enabled"
        private const val KEY_AI_REMINDERS_ENABLED = "ai_reminders_enabled"
        private const val KEY_LAST_OUTBOX_CHECK = "last_outbox_check_at"
        private const val KEY_OUTBOX_PROCESSED_COUNT = "outbox_processed_count"
        private const val KEY_OUTBOX_FAILED_COUNT = "outbox_failed_count"
    }
}
