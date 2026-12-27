package com.codingnerd.relay.ui.screens

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codingnerd.relay.ui.theme.RelayAcidLime
import com.codingnerd.relay.ui.theme.RelayDarkCanvas
import com.codingnerd.relay.ui.theme.RelayTextWhite
import kotlinx.coroutines.delay

@Composable
fun SplashAnimationScreen(
    context: Context,
    onAnimationFinished: (String) -> Unit
) {
    val scale = remember { Animatable(0.6f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 800)
        )
        alpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 600)
        )
        delay(600)
        // Always open inbox directly as an SMS app first!
        onAnimationFinished("conversations")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RelayDarkCanvas),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .scale(scale.value)
                    .clip(CircleShape)
                    .background(RelayAcidLime),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "R",
                    color = RelayDarkCanvas,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp
                )
            }
            Text(
                text = "Relay",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = RelayTextWhite,
                fontSize = 28.sp
            )
        }
    }
}
