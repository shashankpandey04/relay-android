package com.codingnerd.relay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.ui.theme.RelayBorder

@Composable
fun SmartFinanceCard(
    body: String,
    modifier: Modifier = Modifier
) {
    val isFinancial = body.contains("Rs.", ignoreCase = true) ||
            body.contains("INR", ignoreCase = true) ||
            body.contains("₹") ||
            body.contains("debited", ignoreCase = true) ||
            body.contains("credited", ignoreCase = true) ||
            body.contains("UPI", ignoreCase = true)

    if (!isFinancial) {
        Text(text = body, style = MaterialTheme.typography.bodyLarge)
        return
    }

    // Extract amount if possible (simple regex or heuristic)
    val amountRegex = Regex("(?:Rs\\.?|INR|₹)\\s*([0-9,]+\\.[0-9]{2}|[0-9,]+)", RegexOption.IGNORE_CASE)
    val match = amountRegex.find(body)
    val amountStr = match?.value ?: "Financial Alert"
    val isDebit = body.contains("debited", ignoreCase = true) || body.contains("spent", ignoreCase = true) || body.contains("paid", ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, RelayBorder, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = amountStr,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
            RelayBadge(text = if (isDebit) "DEBIT" else "CREDIT")
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
    }
}
