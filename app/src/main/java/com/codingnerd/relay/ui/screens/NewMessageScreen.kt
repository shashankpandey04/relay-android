package com.codingnerd.relay.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.codingnerd.relay.data.sms.SmsRepository
import com.codingnerd.relay.ui.components.FloatingComposer
import com.codingnerd.relay.ui.theme.RelayBorder
import com.codingnerd.relay.ui.theme.RelayCanvas
import com.codingnerd.relay.ui.theme.RelayObsidian
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageScreen(
    context: Context,
    onBack: () -> Unit,
    onMessageSent: (Long, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val smsRepo = remember { SmsRepository(context) }
    var phoneNumber by remember { mutableStateOf("") }
    var messageBody by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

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
                        text = "New Message",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = RelayObsidian
                    )
                }
            }
        },
        bottomBar = {
            FloatingComposer(
                value = messageBody,
                onValueChange = { messageBody = it },
                onSend = {
                    val recipient = phoneNumber.trim()
                    val body = messageBody.trim()
                    if (recipient.isNotBlank() && body.isNotBlank()) {
                        isSending = true
                        scope.launch {
                            val success = smsRepo.sendSms(recipient, body)
                            isSending = false
                            if (success) {
                                onMessageSent(0L, recipient)
                            }
                        }
                    }
                },
                placeholder = "Type message...",
                subtitleInfo = if (phoneNumber.isNotBlank()) "Sending to $phoneNumber" else "Enter recipient number above"
            )
        },
        containerColor = RelayCanvas
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text("To (Phone number or SENDER ID)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = RelayBorder,
                    unfocusedBorderColor = RelayBorder
                )
            )
        }
    }
}
