package com.codingnerd.relay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.ui.theme.*

@Composable
fun RelayBadge(text: String, modifier: Modifier = Modifier) {
    val upper = text.uppercase()
    val (bgColor, textColor) = when {
        upper.contains("UPI") || upper.contains("BANK") || upper.contains("DEBIT") || upper.contains("CREDIT") ->
            CategoryUpiBg to CategoryUpiText
        upper.contains("RECHARGE") || upper.contains("PLAN") || upper.contains("EXPIRES") ->
            CategoryRechargeBg to CategoryRechargeText
        upper.contains("-G") || upper.contains("GOVT") ->
            CategoryGovtBg to CategoryGovtText
        upper.contains("-S") || upper.contains("SERVICE") ->
            CategoryServiceBg to CategoryServiceText
        upper.contains("-T") || upper.contains("TXN") || upper.contains("ALERT") ->
            CategoryTxnBg to CategoryTxnText
        else ->
            CategoryServiceBg to CategoryServiceText
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
    }
}
