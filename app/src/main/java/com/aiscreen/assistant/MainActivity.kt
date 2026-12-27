package com.aiscreen.assistant

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aiscreen.assistant.capture.FrameBus
import com.aiscreen.assistant.capture.ScreenCaptureService
import com.aiscreen.assistant.overlay.OverlayService
import com.aiscreen.assistant.ui.AssistantTheme
import com.aiscreen.assistant.ui.AssistantViewModel
import com.aiscreen.assistant.ui.ConfigScreen
import com.aiscreen.assistant.ui.HistoryScreen
import com.aiscreen.assistant.ui.MainScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AssistantViewModel by viewModels()
    private val overlayGrantedState = mutableStateOf(false)
    private val notificationGrantedState = mutableStateOf(true)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val cfg = viewModel.config.value
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenCaptureService.EXTRA_INTERVAL_MS, cfg.captureIntervalMs)
                putExtra(ScreenCaptureService.EXTRA_DIFF_THRESHOLD, cfg.frameDiffThresholdPct)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            if (Settings.canDrawOverlays(this) && viewModel.isOverlayVisible.value) {
                startService(Intent(this, OverlayService::class.java).apply {
                    action = OverlayService.ACTION_SHOW
                })
            }
            viewModel.setRunning(true)
        }
    }

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGrantedState.value = granted
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    override fun onResume() {
        super.onResume()
        overlayGrantedState.value = Settings.canDrawOverlays(this)
        notificationGrantedState.value = checkNotificationPermission()
        viewModel.syncRuntimeState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overlayGrantedState.value = Settings.canDrawOverlays(this)
        notificationGrantedState.value = checkNotificationPermission()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGrantedState.value) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        FrameBus.setOverlayToggleRequestListener { visible ->
            mainHandler.post { viewModel.setOverlayVisible(visible) }
        }

        setContent {
            AssistantTheme {
                var screen by remember { mutableStateOf("main") }
                val config by viewModel.config.collectAsState()
                val running by viewModel.isRunning.collectAsState()
                val overlayVisible by viewModel.isOverlayVisible.collectAsState()
                val status by viewModel.status.collectAsState()
                val history by viewModel.history.collectAsState()
                val selectedOption by viewModel.selectedOption.collectAsState()
                val connectionTest by viewModel.connectionTest.collectAsState()
                val overlayGranted by overlayGrantedState
                val notificationGranted by notificationGrantedState

                when (screen) {
                    "config" -> ConfigScreen(
                        config = config,
                        hasSavedKey = viewModel.hasKeyFor(config.provider),
                        connectionTest = connectionTest,
                        onTestConnection = { draft, key -> viewModel.testConnection(draft, key) },
                        onBack = {
                            viewModel.resetConnectionTest()
                            screen = "main"
                        },
                        onSave = { updated, key ->
                            viewModel.saveConfig(updated, key)
                            viewModel.resetConnectionTest()
                        }
                    )
                    "history" -> HistoryScreen(
                        items = history,
                        onVerify = { id, verified -> viewModel.setVerified(id, verified) },
                        onBack = { screen = "main" },
                        onClear = { viewModel.clearHistory() }
                    )
                    else -> MainScreen(
                        config = config,
                        isRunning = running,
                        isOverlayVisible = overlayVisible,
                        status = status,
                        overlayGranted = overlayGranted,
                        notificationGranted = notificationGranted,
                        hasApiKey = viewModel.hasKeyFor(config.provider),
                        selectedOption = selectedOption,
                        onStart = { requestCapture() },
                        onStop = { stopAssistant() },
                        onToggleOverlay = {
                            if (Settings.canDrawOverlays(this)) {
                                viewModel.setOverlayVisible(!overlayVisible)
                            }
                        },
                        onSelectSpeed = { ms -> viewModel.updateCaptureInterval(ms) },
                        onSelectManualOption = { opt -> viewModel.selectManualOption(opt) },
                        onRequestOverlay = {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenConfig = { screen = "config" },
                        onOpenHistory = { screen = "history" }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        FrameBus.setOverlayToggleRequestListener(null)
        super.onDestroy()
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopAssistant() {
        startService(Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        })
        startService(Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_HIDE
        })
        viewModel.setRunning(false)
    }
}