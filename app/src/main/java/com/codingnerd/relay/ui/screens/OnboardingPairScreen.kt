package com.codingnerd.relay.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingPairScreen(
    context: Context,
    onNavigateToQrScan: () -> Unit,
    onNavigateToInbox: () -> Unit
) {
    val storage = remember { SecureStorage(context) }
    var serverUrl by remember { mutableStateOf(storage.serverUrl.ifBlank { "http://10.0.2.2:8000" }) }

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
                text = "Link Relay",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = RelayTextWhite,
                fontSize = 32.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Connect your Android SMS device to your self-hosted FastAPI personal-agent backend.",
                style = MaterialTheme.typography.bodyMedium,
                color = RelayTextMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = serverUrl,
                onValueChange = {
                    serverUrl = it
                    storage.serverUrl = it
                },
                label = { Text("Server URL", color = RelayTextMuted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RelayDarkSurface,
                    unfocusedContainerColor = RelayDarkSurface,
                    focusedBorderColor = RelayAcidLime,
                    unfocusedBorderColor = RelayDarkBorder,
                    focusedTextColor = RelayTextWhite,
                    unfocusedTextColor = RelayTextWhite
                )
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onNavigateToQrScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RelayAcidLime, contentColor = RelayDarkCanvas),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(
                    text = "Scan Pairing QR",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onNavigateToInbox,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, RelayDarkBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RelayTextWhite)
            ) {
                Text(
                    text = "Already paired? Open Inbox",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
