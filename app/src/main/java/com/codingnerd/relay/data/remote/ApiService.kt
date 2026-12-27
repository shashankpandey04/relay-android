package com.codingnerd.relay.data.remote

import com.codingnerd.relay.data.sms.ClaimRequest
import com.codingnerd.relay.data.sms.ClaimResponse
import com.codingnerd.relay.data.sms.OutboxAckRequest
import com.codingnerd.relay.data.sms.SmsWebhookPayload
import com.codingnerd.relay.data.sms.SyncRequest
import com.google.gson.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {
    @POST("/api/pairing/claim")
    suspend fun claimPairing(
        @Body request: ClaimRequest
    ): Response<ClaimResponse>

    @POST("/api/sms/webhook")
    suspend fun sendWebhook(
        @Header("Authorization") token: String,
        @Body payload: SmsWebhookPayload
    ): Response<ResponseBody>

    @POST("/api/sms/sync")
    suspend fun syncMessages(
        @Header("Authorization") token: String,
        @Body request: SyncRequest
    ): Response<ResponseBody>

    @GET("/api/sms/outbox/pending")
    suspend fun getPendingOutbox(
        @Header("Authorization") token: String
    ): Response<JsonElement>

    @POST("/api/sms/outbox/{outbox_id}/ack")
    suspend fun ackOutbox(
        @Header("Authorization") token: String,
        @Path("outbox_id") outboxId: String,
        @Body request: OutboxAckRequest
    ): Response<ResponseBody>
}
