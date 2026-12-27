package com.codingnerd.relay.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.codingnerd.relay.data.sms.OutboxProcessor

class OutboxWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val processor = OutboxProcessor(applicationContext)
        val success = processor.processOutbox()
        return if (success) Result.success() else Result.retry()
    }
}
