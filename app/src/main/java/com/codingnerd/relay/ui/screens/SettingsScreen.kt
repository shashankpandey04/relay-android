package com.codingnerd.relay.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.codingnerd.relay.data.ai.LocalAiEngine
import com.codingnerd.relay.data.ai.LocalAiStatus
import com.codingnerd.relay.data.ai.MlKitGeminiNanoEngine
import com.codingnerd.relay.data.ai.NoOpLocalAiEngine
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.LiveRelayClient
import com.codingnerd.relay.data.sms.OutboxProcessor
import com.codingnerd.relay.data.sms.SmsRepository
import com.codingnerd.relay.ui.theme.RelayBorder
import com.codingnerd.relay.ui.theme.RelayCanvas
import com.codingnerd.relay.ui.theme.RelayObsidian
import com.codingnerd.relay.ui.theme.RelayVermilion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    context: Context,
    onBack: () -> Unit,
    onNavigateToQrScan: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val storage = remember { SecureStorage(context) }
    val smsRepo = remember { SmsRepository(context) }
    val outboxProcessor = remember { OutboxProcessor(context) }
    val liveClient = remember { LiveRelayClient.getInstance(context) }
    val isWsConnected by liveClient.isConnected.collectAsState()
    val aiEngine: LocalAiEngine = remember { MlKitGeminiNanoEngine(context) }

    var serverUrl by remember { mutableStateOf(storage.serverUrl) }
    var deviceToken by remember { mutableStateOf(storage.deviceToken) }
    var lastSyncAt by remember { mutableStateOf(storage.lastSyncAt) }
    var crossDeviceEnabled by remember { mutableStateOf(storage.crossDeviceSendingEnabled) }
    var livePersonalEnabled by remember { mutableStateOf(storage.livePersonalSyncEnabled) }
    var aiBoostEnabled by remember { mutableStateOf(storage.aiBoostEnabled) }
    var aiSummaryEnabled by remember { mutableStateOf(storage.aiSummaryEnabled) }
    var aiRemindersEnabled by remember { mutableStateOf(storage.aiRemindersEnabled) }

    var aiStatus by remember { mutableStateOf(LocalAiStatus.UNSUPPORTED) }
    var lastOutboxCheck by remember { mutableStateOf(storage.lastOutboxCheckAt) }
    var outboxSentCount by remember { mutableStateOf(storage.outboxProcessedCount) }
    var outboxFailedCount by remember { mutableStateOf(storage.outboxFailedCount) }

    var isDefaultSms by remember { mutableStateOf(true) }
    var hasSendSmsPermission by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }

    val roleManager = context.getSystemService(RoleManager::class.java)

    fun checkStatus() {
        if (roleManager != null) {
            try {
                isDefaultSms = roleManager.isRoleHeld(RoleManager.ROLE_SMS)
            } catch (_: Exception) {
                val defaultSmsPkg = Telephony.Sms.getDefaultSmsPackage(context)
                isDefaultSms = defaultSmsPkg == context.packageName
            }
        } else {
            val defaultSmsPkg = Telephony.Sms.getDefaultSmsPackage(context)
            isDefaultSms = defaultSmsPkg == context.packageName
        }

        hasSendSmsPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        checkStatus()
        aiStatus = aiEngine.checkAvailability()
    }

    val isPaired = deviceToken.isNotBlank()

    Scaffold(
        topBar = {
            Surface(
                color = RelayCanvas,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                border = BorderStroke(0.5.dp, RelayBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = RelayObsidian)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Settings & Pairing",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = RelayObsidian
                    )
                }
            }
        },
        containerColor = RelayCanvas
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Relay Connection Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, RelayBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPaired) "Backend Connected" else "Not Paired",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RelayObsidian
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPaired) Color(0xFFE7F6EC) else Color(0xFFFCECE8)
                        ) {
                            Text(
                                text = if (isPaired) "PAIRED" else "OFFLINE",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isPaired) Color(0xFF0F6A3A) else RelayVermilion
                            )
                        }
                    }

                    if (isPaired) {
                        Text(
                            text = "Server: $serverUrl",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Last Sync: $lastSyncAt",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Link your Android device with your self-hosted FastAPI backend by scanning the QR code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Server URL manual edit
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = {
                            serverUrl = it
                            storage.serverUrl = it
                        },
                        label = { Text("Server URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            IconButton(onClick = {
                                storage.serverUrl = serverUrl
                                syncStatusMessage = "Server URL saved."
                            }) {
                                Icon(Icons.Default.Save, contentDescription = "Save URL", tint = RelayObsidian)
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (!isPaired) {
                        Button(
                            onClick = onNavigateToQrScan,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = RelayVermilion),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Pairing QR", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    isSyncing = true
                                    syncStatusMessage = "Syncing & checking outbox..."
                                    scope.launch {
                                        val syncSuccess = smsRepo.syncAllMessages()
                                        val outboxSuccess = outboxProcessor.processOutbox()
                                        isSyncing = false
                                        lastSyncAt = storage.lastSyncAt
                                        lastOutboxCheck = storage.lastOutboxCheckAt
                                        outboxSentCount = storage.outboxProcessedCount
                                        outboxFailedCount = storage.outboxFailedCount
                                        syncStatusMessage = if (syncSuccess || outboxSuccess) "Sync & Outbox check successful!" else "Sync completed with warnings."
                                    }
                                },
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = RelayObsidian),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSyncing) "Syncing..." else "Sync Now")
                            }

                            OutlinedButton(
                                onClick = {
                                    storage.clear()
                                    serverUrl = ""
                                    deviceToken = ""
                                    lastSyncAt = "Never"
                                    syncStatusMessage = "Disconnected from backend."
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, RelayBorder)
                            ) {
                                Text("Disconnect", color = RelayObsidian)
                            }
                        }
                    }
                }
            }

            // 2. On-Device AI Boost Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, RelayBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "On-Device AI Boost",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RelayObsidian
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when (aiStatus) {
                                LocalAiStatus.AVAILABLE -> Color(0xFFE7F6EC)
                                LocalAiStatus.DOWNLOADABLE -> Color(0xFFFEF3DC)
                                else -> Color(0xFFEAEAE5)
                            }
                        ) {
                            Text(
                                text = when (aiStatus) {
                                    LocalAiStatus.AVAILABLE -> "Gemini Nano"
                                    LocalAiStatus.DOWNLOADABLE -> "Download Ready"
                                    LocalAiStatus.DISABLED -> "Disabled"
                                    LocalAiStatus.UNSUPPORTED -> "Rule-Based Mode"
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (aiStatus) {
                                    LocalAiStatus.AVAILABLE -> Color(0xFF0F6A3A)
                                    LocalAiStatus.DOWNLOADABLE -> Color(0xFF9A5B06)
                                    else -> Color(0xFF3F3F3B)
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable On-Device AI",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = RelayObsidian
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Runs locally on your phone's NPU. Zero cloud calls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = aiBoostEnabled && aiStatus != LocalAiStatus.UNSUPPORTED,
                            enabled = aiStatus != LocalAiStatus.UNSUPPORTED,
                            onCheckedChange = {
                                aiBoostEnabled = it
                                storage.aiBoostEnabled = it
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RelayVermilion)
                        )
                    }

                    if (aiBoostEnabled && aiStatus == LocalAiStatus.AVAILABLE) {
                        HorizontalDivider(color = RelayBorder, thickness = 0.5.dp)

                        // Thread Summaries Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Thread Summaries",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RelayObsidian
                            )
                            Switch(
                                checked = aiSummaryEnabled,
                                onCheckedChange = {
                                    aiSummaryEnabled = it
                                    storage.aiSummaryEnabled = it
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RelayVermilion)
                            )
                        }

                        // Smart Reminder Suggestions Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Smart Reminder Suggestions",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RelayObsidian
                            )
                            Switch(
                                checked = aiRemindersEnabled,
                                onCheckedChange = {
                                    aiRemindersEnabled = it
                                    storage.aiRemindersEnabled = it
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RelayVermilion)
                            )
                        }
                    }
                }
            }

            // 3. Sync & Privacy Controls (Live Personal Chats & Outbox)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, RelayBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = "Sync & Privacy Controls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RelayObsidian
                    )

                    // Personal Chats (Live Only) Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Personal Chats (Live Only)",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RelayObsidian
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isWsConnected) RelayVermilion else Color.Gray)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Sync & send personal chats live in the browser. Never saved on the server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = livePersonalEnabled,
                            onCheckedChange = {
                                livePersonalEnabled = it
                                storage.livePersonalSyncEnabled = it
                                if (it) liveClient.start() else liveClient.stop()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RelayVermilion)
                        )
                    }

                    HorizontalDivider(color = RelayBorder, thickness = 0.5.dp)

                    // Cross-Device Sending (Web Outbox) Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Cross-Device Sending",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = RelayObsidian
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Polls web outbox queue for queued A2P SMS jobs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = crossDeviceEnabled,
                            onCheckedChange = {
                                crossDeviceEnabled = it
                                storage.crossDeviceSendingEnabled = it
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RelayVermilion)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Outbox Check: $lastOutboxCheck | Sent: $outboxSentCount | Failed: $outboxFailedCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
