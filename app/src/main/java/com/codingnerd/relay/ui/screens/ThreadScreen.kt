package com.codingnerd.relay.ui.screens

import android.content.Context
import android.telephony.SubscriptionInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.data.ai.MlKitGeminiNanoEngine
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.LiveRelayClient
import com.codingnerd.relay.data.sms.SmsMessage
import com.codingnerd.relay.data.sms.SmsRepository
import com.codingnerd.relay.ui.components.FloatingComposer
import com.codingnerd.relay.ui.components.RelayBadge
import com.codingnerd.relay.ui.components.SenderAvatar
import com.codingnerd.relay.ui.components.SmartFinanceCard
import com.codingnerd.relay.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
    context: Context,
    threadId: Long,
    address: String,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val storage = remember { SecureStorage(context) }
    val smsRepo = remember { SmsRepository(context) }
    val liveClient = remember { LiveRelayClient.getInstance(context) }
    val aiEngine = remember { MlKitGeminiNanoEngine(context) }

    val isPersonal = liveClient.isPersonalNumber(address)
    val canReply = isReplyableAddress(address)

    var messages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var aiSummary by remember { mutableStateOf<String?>(null) }
    var isSummarizing by remember { mutableStateOf(false) }

    var activeSims by remember { mutableStateOf<List<SubscriptionInfo>>(emptyList()) }
    var selectedSimId by remember { mutableStateOf<Int?>(null) }

    val listState = rememberLazyListState()

    suspend fun loadMessages() {
        messages = smsRepo.getMessagesForThread(threadId)
        isLoading = false
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(threadId) {
        isLoading = true
        activeSims = smsRepo.getActiveSims()
        if (activeSims.isNotEmpty()) {
            selectedSimId = activeSims.first().subscriptionId
        }
        loadMessages()
    }

    Scaffold(
        topBar = {
            Surface(
                color = RelayDarkCanvas,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                border = BorderStroke(0.5.dp, RelayDarkBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = RelayTextWhite)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SenderAvatar(nameOrNumber = address, size = 38.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = address,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RelayTextWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPersonal) "Personal · Live Only" else "A2P / Business",
                                style = MaterialTheme.typography.labelSmall,
                                color = RelayTextMuted,
                                fontSize = 11.sp
                            )
                            RelayBadge(text = if (isPersonal) "Live" else "Service")
                        }
                    }

                    // On-Device AI Summarize Pill Chip
                    if (storage.aiBoostEnabled && storage.aiSummaryEnabled && messages.size >= 2) {
                        Surface(
                            onClick = {
                                if (!isSummarizing) {
                                    isSummarizing = true
                                    scope.launch {
                                        val result = aiEngine.summarizeThread(messages.map { it.body })
                                        isSummarizing = false
                                        aiSummary = result.getOrNull()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = RelayAcidLime
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = RelayDarkCanvas, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isSummarizing) "Summarizing..." else "Summarize",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = RelayDarkCanvas,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (canReply) {
                FloatingComposer(
                    value = inputText,
                    onValueChange = { inputText = it },
                    onSend = {
                        val textToSend = inputText.trim()
                        if (textToSend.isNotBlank()) {
                            inputText = ""
                            scope.launch {
                                smsRepo.sendSms(address, textToSend, selectedSimId)
                                loadMessages()
                            }
                        }
                    },
                    placeholder = "Message $address...",
                    subtitleInfo = if (isPersonal) "Synced live · Never saved on server" else null,
                    activeSims = activeSims,
                    selectedSimId = selectedSimId,
                    onSimSelected = { selectedSimId = it }
                )
            } else {
                Surface(
                    color = RelayDarkSurface,
                    border = BorderStroke(0.5.dp, RelayDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sender does not support replies · Automated message",
                            style = MaterialTheme.typography.bodySmall,
                            color = RelayTextMuted
                        )
                    }
                }
            }
        },
        containerColor = RelayDarkCanvas
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = RelayAcidLime
                )
            } else if (messages.isEmpty()) {
                Text(
                    "No messages in this thread",
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.bodyLarge,
                    color = RelayTextMuted
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Display AI Summary card if generated
                    aiSummary?.let { summary ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = RelayDarkSurface,
                            border = BorderStroke(1.dp, RelayAcidLime.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "On-device summary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RelayAcidLime,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(onClick = { aiSummary = null }) {
                                        Text("Dismiss", fontSize = 11.sp, color = RelayTextMuted)
                                    }
                                }
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RelayTextWhite
                                )
                                Text(
                                    text = "Never leaves your phone",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RelayTextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 16.dp)
                    ) {
                        items(messages) { msg ->
                            MessageBubbleItem(msg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageBubbleItem(msg: SmsMessage) {
    val isOutgoing = msg.type == 2 // 2 = sent
    val alignment = if (isOutgoing) Alignment.End else Alignment.Start
    val bgColor = if (isOutgoing) RelayAcidLime else RelayDarkSurface
    val textColor = if (isOutgoing) RelayDarkCanvas else RelayTextWhite
    val timeStr = remember(msg.date) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.date))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isOutgoing) 16.dp else 4.dp,
                        bottomEnd = if (isOutgoing) 4.dp else 16.dp
                    )
                )
                .background(bgColor)
                .then(
                    if (!isOutgoing) Modifier.border(1.dp, RelayDarkBorder, RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 16.dp
                    )) else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isOutgoing) {
                    SmartFinanceCard(body = msg.body)
                } else {
                    Text(
                        text = msg.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                    if (isOutgoing) {
                        Text(
                            text = "· Sent",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.7f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

fun isReplyableAddress(address: String): Boolean {
    if (address.isBlank()) return false
    val hasLetters = address.any { it in 'A'..'Z' || it in 'a'..'z' }
    if (hasLetters) return false
    val digitsOnly = address.filter { it.isDigit() }
    return digitsOnly.length in 7..15
}
