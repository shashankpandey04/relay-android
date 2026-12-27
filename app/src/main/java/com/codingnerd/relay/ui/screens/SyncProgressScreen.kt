package com.codingnerd.relay.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.data.sms.SmsRepository
import com.codingnerd.relay.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncProgressScreen(
    context: Context,
    onSyncComplete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val smsRepo = remember { SmsRepository(context) }
    var progress by remember { mutableStateOf(0.2f) }
    var statusText by remember { mutableStateOf("Connecting to SMS provider...") }

    LaunchedEffect(Unit) {
        scope.launch {
            delay(400)
            progress = 0.5f
            statusText = "Syncing local message threads..."
            smsRepo.syncAllMessages()
            progress = 1.0f
            statusText = "Sync completed successfully!"
            delay(600)
            onSyncComplete()
        }
    }

    Scaffold(
        containerColor = RelayDarkCanvas
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Welcome",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = RelayTextWhite,
                fontSize = 32.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = RelayTextMuted
            )

            Spacer(modifier = Modifier.height(36.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = RelayAcidLime,
                trackColor = RelayDarkSurface,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = RelayAcidLime
            )

            Spacer(modifier = Modifier.height(48.dp))

            OutlinedButton(
                onClick = onSyncComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, RelayDarkBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RelayTextWhite)
            ) {
                Text(
                    text = "Skip to Inbox",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
