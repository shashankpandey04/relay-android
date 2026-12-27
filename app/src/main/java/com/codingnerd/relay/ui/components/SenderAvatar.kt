package com.codingnerd.relay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.ui.theme.RelayBorder
import com.codingnerd.relay.ui.theme.RelayObsidian

@Composable
fun SenderAvatar(
    nameOrNumber: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val initial = nameOrNumber.takeLast(2).uppercase()

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (initial.isNotBlank()) initial else "#",
            color = RelayObsidian,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
