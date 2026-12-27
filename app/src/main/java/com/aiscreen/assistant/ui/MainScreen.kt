package com.aiscreen.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AssistantStatus

@Composable
fun MainScreen(
    config: AiConfig,
    isRunning: Boolean,
    isOverlayVisible: Boolean,
    status: AssistantStatus,
    overlayGranted: Boolean,
    notificationGranted: Boolean,
    hasApiKey: Boolean,
    selectedOption: String?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onToggleOverlay: () -> Unit,
    onSelectSpeed: (Long) -> Unit,
    onSelectManualOption: (String) -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenConfig: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val (statusLabel, statusColor) = when {
        !isRunning -> "READY" to TextMuted
        status is AssistantStatus.Analyzing -> "ANALYZING" to AccentAmber
        status is AssistantStatus.Error -> "ERROR" to AccentRed
        status is AssistantStatus.Answered -> "ACTIVE" to AccentBlue
        else -> "MONITORING" to AccentEmerald
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCharcoal) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with redesigned BrandLogoMark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    BrandLogoMark(size = 38.dp)
                    Column {
                        Text(
                            "AI Screen Assistant",
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "v2.0 · Fast OCR + Overlay",
                            color = TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Rounded.History, contentDescription = "History", tint = TextMuted)
                    }
                    IconButton(onClick = onOpenConfig) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Config", tint = TextPrimary)
                    }
                }
            }

            // Hero control card
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, if (isRunning) AccentBlue.copy(alpha = 0.45f) else BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                statusLabel,
                                color = statusColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Text(
                            "${config.model}",
                            color = TextMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        when {
                            !isRunning -> "Ready to scan"
                            !isOverlayVisible -> "Running in background"
                            else -> "Floating assistant active"
                        },
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onStart,
                            enabled = !isRunning,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentBlue,
                                disabledContainerColor = SurfaceElevated
                            )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onStop,
                            enabled = isRunning,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isRunning) AccentRed.copy(alpha = 0.55f) else BorderHairline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = null,
                                tint = if (isRunning) AccentRed else TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Stop", color = if (isRunning) TextPrimary else TextMuted, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Independent Show/Hide floating overlay control (keeps background scanning running!)
                    OutlinedButton(
                        onClick = onToggleOverlay,
                        enabled = overlayGranted,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(
                            if (isOverlayVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = if (overlayGranted) AccentBlue else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isOverlayVisible) "Hide floating overlay" else "Show floating overlay",
                            color = if (overlayGranted) TextPrimary else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (isRunning && !isOverlayVisible) {
                        Text(
                            "Overlay is hidden. Scanning stays active in the background and answers update inside your notification.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // Latest Answer Card (with manual A/B/C/D selection)
            if (status is AssistantStatus.Answered) {
                val ans = status.answer
                val pct = (ans.confidence * 100).toInt().coerceIn(0, 100)
                Surface(
                    color = SurfaceGraphite,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (ans.isUncertain) AccentAmber.copy(alpha = 0.2f) else AccentBlue)
                                ) {
                                    Text(
                                        if (ans.isUncertain) "?" else ans.suggestedAnswer.take(2),
                                        color = if (ans.isUncertain) AccentAmber else BgCharcoal,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Column {
                                    Text(
                                        if (ans.isUncertain) "Uncertain" else "Suggested: ${ans.suggestedAnswer}",
                                        color = TextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "$pct% confidence · ${status.latencyMs}ms" + if (status.fromCache) " · cached" else "",
                                        color = TextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { ans.confidence.toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (ans.isUncertain) AccentAmber else AccentBlue,
                            trackColor = SurfaceElevated
                        )

                        if (ans.explanation.isNotBlank()) {
                            Text(
                                ans.explanation,
                                color = TextMuted,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }

                        // Manual choice confirmation (user stays in control)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("A", "B", "C", "D").forEach { opt ->
                                val picked = selectedOption == opt
                                val suggested = ans.suggestedAnswer.equals(opt, ignoreCase = true)
                                OutlinedButton(
                                    onClick = { onSelectManualOption(opt) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            picked -> AccentEmerald
                                            suggested -> AccentBlue.copy(alpha = 0.7f)
                                            else -> BorderHairline
                                        }
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (picked) AccentEmerald.copy(alpha = 0.16f) else Color.Transparent
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        opt,
                                        color = when {
                                            picked -> AccentEmerald
                                            suggested -> AccentBlue
                                            else -> TextPrimary
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (status is AssistantStatus.Error) {
                Surface(
                    color = AccentRed.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        status.message,
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Scan Speed Presets
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                        Text("Scan speed", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presets = listOf(
                            1_000L to "Fast · 1s",
                            1_500L to "Balanced",
                            2_500L to "Saver"
                        )
                        presets.forEach { (ms, label) ->
                            val active = kotlin.math.abs(config.captureIntervalMs - ms) <= 200L
                            Button(
                                onClick = { onSelectSpeed(ms) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) AccentBlue.copy(alpha = 0.18f) else SurfaceElevated,
                                    contentColor = if (active) AccentBlue else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) AccentBlue else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Setup Checklist Card
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    SetupRow(
                        label = "Floating overlay",
                        ok = overlayGranted,
                        actionLabel = "Allow",
                        onAction = onRequestOverlay
                    )
                    HorizontalDivider(color = BorderHairline)
                    SetupRow(
                        label = "Notifications",
                        ok = notificationGranted,
                        actionLabel = "Allow",
                        onAction = onRequestNotifications
                    )
                    HorizontalDivider(color = BorderHairline)
                    SetupRow(
                        label = "API key (Keystore)",
                        ok = hasApiKey,
                        actionLabel = "Configure",
                        onAction = onOpenConfig
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupRow(
    label: String,
    ok: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (ok) AccentEmerald else AccentAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(label, color = TextPrimary, fontSize = 13.sp)
        }
        if (ok) {
            Text("Ready", color = AccentEmerald, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        } else {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = AccentBlue, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}