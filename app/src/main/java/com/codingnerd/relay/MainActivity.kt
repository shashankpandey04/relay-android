package com.codingnerd.relay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.codingnerd.relay.data.local.SecureStorage
import com.codingnerd.relay.data.remote.LiveRelayClient
import com.codingnerd.relay.data.sms.OutboxProcessor
import com.codingnerd.relay.ui.screens.*
import com.codingnerd.relay.ui.theme.RelayTheme
import com.codingnerd.relay.workers.OutboxWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private var outboxPollingJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Enqueue periodic background work (every 15 minutes)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<OutboxWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "RelayOutboxPeriodicWork",
            androidx.work.ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        setContent {
            RelayTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = "splash"
                    ) {
                        composable("splash") {
                            SplashAnimationScreen(
                                context = this@MainActivity,
                                onAnimationFinished = { nextRoute ->
                                    navController.navigate(nextRoute) {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable("onboarding") {
                            OnboardingPairScreen(
                                context = this@MainActivity,
                                onNavigateToQrScan = {
                                    navController.navigate("scan_qr")
                                },
                                onNavigateToInbox = {
                                    navController.navigate("sync_progress") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable("sync_progress") {
                            SyncProgressScreen(
                                context = this@MainActivity,
                                onSyncComplete = {
                                    navController.navigate("conversations") {
                                        popUpTo("sync_progress") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable("conversations") {
                            InboxScreen(
                                context = this@MainActivity,
                                onNavigateToThread = { threadId, address ->
                                    val encodedAddress = URLEncoder.encode(address, StandardCharsets.UTF_8.toString())
                                    navController.navigate("thread/$threadId/$encodedAddress")
                                },
                                onNavigateToNew = {
                                    navController.navigate("new")
                                },
                                onNavigateToSettings = {
                                    navController.navigate("settings")
                                }
                            )
                        }

                        composable(
                            route = "thread/{threadId}/{address}",
                            arguments = listOf(
                                navArgument("threadId") { type = NavType.LongType },
                                navArgument("address") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val threadId = backStackEntry.arguments?.getLong("threadId") ?: 0L
                            val encodedAddress = backStackEntry.arguments?.getString("address") ?: ""
                            val address = URLDecoder.decode(encodedAddress, StandardCharsets.UTF_8.toString())

                            ThreadScreen(
                                context = this@MainActivity,
                                threadId = threadId,
                                address = address,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("new") {
                            NewMessageScreen(
                                context = this@MainActivity,
                                onBack = { navController.popBackStack() },
                                onMessageSent = { threadId, address ->
                                    navController.popBackStack()
                                    val encoded = URLEncoder.encode(address, StandardCharsets.UTF_8.toString())
                                    navController.navigate("thread/$threadId/$encoded") {
                                        popUpTo("conversations")
                                    }
                                }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                context = this@MainActivity,
                                onBack = { navController.popBackStack() },
                                onNavigateToQrScan = {
                                    navController.navigate("scan_qr")
                                }
                            )
                        }

                        composable("scan_qr") {
                            QrScanScreen(
                                context = this@MainActivity,
                                onBack = { navController.popBackStack() },
                                onPairingSuccess = {
                                    navController.navigate("sync_progress") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val storage = SecureStorage(applicationContext)
        if (storage.livePersonalSyncEnabled && storage.deviceToken.isNotBlank()) {
            LiveRelayClient.getInstance(applicationContext).start()
        }

        // Foreground polling loop every 15 seconds while app is open & active
        outboxPollingJob = lifecycleScope.launch {
            val processor = OutboxProcessor(applicationContext)
            while (isActive) {
                try {
                    processor.processOutbox()
                } catch (_: Exception) {}
                delay(15_000)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        LiveRelayClient.getInstance(applicationContext).stop()
        outboxPollingJob?.cancel()
        outboxPollingJob = null
    }
}
