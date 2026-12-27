package com.codingnerd.relay.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class WapPushDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) {
            // Minimal stub for WAP_PUSH_DELIVER required by RoleManager.ROLE_SMS
            val action = intent.action
            if (action == null) {
                // no-op
            }
        }
    }
}
