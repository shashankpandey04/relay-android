package com.codingnerd.relay.ui.screens

import android.Manifest
import android.app.Activity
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.data.remote.LiveRelayClient
import com.codingnerd.relay.data.sms.Conversation
import com.codingnerd.relay.data.sms.SmsRepository
import com.codingnerd.relay.ui.components.RelayBadge
import com.codingnerd.relay.ui.components.SenderAvatar
import com.codingnerd.relay.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    context: Context,
    onNavigateToThread: (Long, String) -> Unit,
    onNavigateToNew: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val smsRepo = remember { SmsRepository(context) }
    val liveClient = remember { LiveRelayClient.getInstance(context) }
    val isWsConnected by liveClient.isConnected.collectAsState()

    var conversations by remember { mutableStateOf<List<Conversation>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var isLoading by remember { mutableStateOf(true) }
    var hasSmsPermission by remember { mutableStateOf(false) }
    var isDefaultSms by remember { mutableStateOf(true) }

    val roleManager = context.getSystemService(RoleManager::class.java)

    fun checkDefaultSms() {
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
    }

    val defaultSmsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(context, "Relay set as default SMS app!", Toast.LENGTH_SHORT).show()
            checkDefaultSms()
        } else {
            // RoleManager returned RESULT_CANCELED — fallback to ACTION_CHANGE_DEFAULT
            try {
                val fallbackIntent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                    putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                }
                context.startActivity(fallbackIntent)
            } catch (e: Exception) {
                Toast.makeText(context, "Default SMS role request was cancelled", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun requestDefaultSmsRole() {
        Toast.makeText(context, "Requesting Default SMS App...", Toast.LENGTH_SHORT).show()
        Log.d("RelaySMS", "requestDefaultSmsRole invoked. roleManager=${roleManager != null}")

        if (roleManager == null) {
            Toast.makeText(context, "RoleManager not available", Toast.LENGTH_LONG).show()
            return
        }

        try {
            val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
            defaultSmsLauncher.launch(intent)
        } catch (e: Exception) {
            Log.e("RelaySMS", "Error launching createRequestRoleIntent", e)
            try {
                val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                    putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                }
                defaultSmsLauncher.launch(intent)
            } catch (e2: Exception) {
                Toast.makeText(context, "Error: ${e2.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasSmsPermission = permissions[Manifest.permission.READ_SMS] == true ||
                permissions[Manifest.permission.RECEIVE_SMS] == true
        if (hasSmsPermission) {
            scope.launch {
                isLoading = true
                conversations = smsRepo.getConversations()
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        checkDefaultSms()
        val permGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

        hasSmsPermission = permGranted
        if (permGranted) {
            isLoading = true
            conversations = smsRepo.getConversations()
            isLoading = false
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.READ_CONTACTS
                )
            )
        }
    }

    val folders = listOf("All", "Personal", "Bank / UPI", "Recharge", "Service", "Govt")

    // Find real upcoming reminder / bill / recharge from conversations
    val reminderConvo = conversations.firstOrNull { convo ->
        val upper = convo.snippet.uppercase()
        upper.contains("DUE") || upper.contains("BILL") || upper.contains("EXPIRES") || upper.contains("PAYMENT") || upper.contains("RECHARGE") || upper.contains("VALIDITY")
    }

    val filteredConversations = conversations.filter { convo ->
        val matchesSearch = convo.address.contains(searchQuery, ignoreCase = true) ||
                convo.snippet.contains(searchQuery, ignoreCase = true)

        val isPersonal = liveClient.isPersonalNumber(convo.address)
        val upperSnippet = convo.snippet.uppercase()

        val matchesFolder = when (selectedFolder) {
            "Personal" -> isPersonal
            "Bank / UPI" -> upperSnippet.contains("UPI") || upperSnippet.contains("BANK") || upperSnippet.contains("INR") || upperSnippet.contains("₹")
            "Recharge" -> upperSnippet.contains("RECHARGE") || upperSnippet.contains("PLAN") || upperSnippet.contains("EXPIRES")
            "Service" -> convo.address.contains("-S") || upperSnippet.contains("SERVICE")
            "Govt" -> convo.address.contains("-G") || upperSnippet.contains("GOVT")
            else -> true
        }
        matchesSearch && matchesFolder
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .background(RelayDarkCanvas)
                    .statusBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(RelayAcidLime),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("R", color = RelayDarkCanvas, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Text(
                            text = "Relay",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = RelayTextWhite,
                            fontSize = 24.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = RelayDarkSurface,
                            border = BorderStroke(1.dp, RelayDarkBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isWsConnected) RelayAcidLime else Color.Gray)
                                )
                                Text(
                                    text = if (isWsConnected) "Live" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RelayTextWhite
                                )
                            }
                        }

                        IconButton(
                            onClick = onNavigateToSettings,
                            colors = IconButtonDefaults.iconButtonColors(containerColor = RelayDarkSurface)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = RelayTextWhite)
                        }
                    }
                }

                // Default SMS warning card (clickable)
                if (!isDefaultSms) {
                    Surface(
                        onClick = { requestDefaultSmsRole() },
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Relay is not your default SMS app",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Tap here to set as default",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                )
                            }
                            TextButton(onClick = { requestDefaultSmsRole() }) {
                                Text("Set Default", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search messages...", color = RelayTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RelayTextMuted) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RelayDarkSurface,
                        unfocusedContainerColor = RelayDarkSurface,
                        focusedBorderColor = RelayAcidLime,
                        unfocusedBorderColor = RelayDarkBorder,
                        focusedTextColor = RelayTextWhite,
                        unfocusedTextColor = RelayTextWhite
                    )
                )

                // Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folders.forEach { folder ->
                        val isSelected = selectedFolder == folder
                        Surface(
                            onClick = { selectedFolder = folder },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) RelayAcidLime else RelayDarkSurface,
                            border = BorderStroke(1.dp, if (isSelected) RelayAcidLime else RelayDarkBorder)
                        ) {
                            Text(
                                text = folder,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = if (isSelected) RelayDarkCanvas else RelayTextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        bottomBar = {
            Surface(
                color = RelayDarkSurface,
                border = BorderStroke(0.5.dp, RelayDarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home (Highlighted as Active)
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Home, contentDescription = "Home", tint = RelayAcidLime)
                    }
                    // Center Raised Compose Button
                    FloatingActionButton(
                        onClick = onNavigateToNew,
                        containerColor = RelayAcidLime,
                        contentColor = RelayDarkCanvas,
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New Message")
                    }
                    // Settings
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = RelayTextMuted)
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
            if (!hasSmsPermission) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("SMS Permission required to view messages.", color = RelayTextWhite)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        // Request permission
                    }, colors = ButtonDefaults.buttonColors(containerColor = RelayAcidLime, contentColor = RelayDarkCanvas)) {
                        Text("Grant Permissions")
                    }
                }
            } else if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = RelayAcidLime
                )
            } else if (filteredConversations.isEmpty()) {
                Text(
                    "No conversations found",
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.bodyLarge,
                    color = RelayTextMuted
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredConversations) { convo ->
                        DarkConversationRow(convo, liveClient.isPersonalNumber(convo.address)) {
                            onNavigateToThread(convo.threadId, convo.address)
                        }
                        HorizontalDivider(color = RelayDarkBorder, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun DarkConversationRow(convo: Conversation, isPersonal: Boolean, onClick: () -> Unit) {
    val formattedDate = remember(convo.date) {
        val sdf = SimpleDateFormat("MMM dd", Locale.getDefault())
        sdf.format(Date(convo.date))
    }

    val badgeText = when {
        isPersonal -> "Personal"
        convo.address.contains("-G") -> "Govt"
        convo.address.contains("-S") -> "Service"
        convo.address.contains("-T") -> "Alert"
        convo.snippet.uppercase().contains("UPI") -> "UPI"
        else -> "A2P"
    }

    Surface(
        onClick = onClick,
        color = RelayDarkCanvas,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SenderAvatar(nameOrNumber = convo.address, size = 46.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = convo.address,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (convo.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                        color = RelayTextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = RelayTextMuted
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = convo.snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RelayTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RelayBadge(text = badgeText)
                        if (convo.unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(RelayCoralUnread)
                            )
                        }
                    }
                }
            }
        }
    }
}
