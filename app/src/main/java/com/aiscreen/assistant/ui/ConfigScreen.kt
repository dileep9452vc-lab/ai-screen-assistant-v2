package com.aiscreen.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AiProviderType
import com.aiscreen.assistant.domain.OcrLanguageMode

@Composable
fun ConfigScreen(
    config: AiConfig,
    hasSavedKey: Boolean,
    connectionTest: ConnectionTestState,
    onTestConnection: (AiConfig, String) -> Unit,
    onBack: () -> Unit,
    onSave: (AiConfig, String?) -> Unit
) {
    var selected by remember { mutableStateOf(config.provider) }
    var model by remember { mutableStateOf(config.model) }
    var baseUrl by remember { mutableStateOf(config.baseUrl) }
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var interval by remember { mutableStateOf(config.captureIntervalMs.toString()) }
    var langMode by remember { mutableStateOf(config.languageMode) }
    var autoMinimize by remember { mutableStateOf(config.autoMinimizeWhenIdle) }
    var saveHistory by remember { mutableStateOf(config.saveHistory) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = BorderHairline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = AccentBlue,
        unfocusedLabelColor = TextMuted
    )

    fun buildDraft(): AiConfig = config.copy(
        provider = selected,
        model = model.trim().ifBlank { selected.defaultModel },
        baseUrl = baseUrl.trim().ifBlank { selected.defaultBaseUrl },
        captureIntervalMs = interval.toLongOrNull()?.coerceIn(800L, 10_000L) ?: 1_200L,
        languageMode = langMode,
        autoMinimizeWhenIdle = autoMinimize,
        saveHistory = saveHistory
    )

    Surface(modifier = Modifier.fillMaxSize(), color = BgCharcoal) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("Configuration", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }

            // Provider selector
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Provider", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    val providers = listOf(
                        AiProviderType.GEMINI to "Gemini",
                        AiProviderType.OPENAI_COMPATIBLE to "OpenAI",
                        AiProviderType.ANTHROPIC to "Claude",
                        AiProviderType.CUSTOM to "Custom"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        providers.forEach { (provider, label) ->
                            val active = selected == provider
                            Button(
                                onClick = {
                                    selected = provider
                                    model = provider.defaultModel
                                    baseUrl = provider.defaultBaseUrl
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) AccentBlue.copy(alpha = 0.2f) else SurfaceElevated,
                                    contentColor = if (active) AccentBlue else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) AccentBlue else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = {
                            Text(if (hasSavedKey) "API Key (leave blank to keep saved)" else "API Key (Android Keystore)")
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility",
                                    tint = TextMuted
                                )
                            }
                        },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (selected == AiProviderType.GEMINI) {
                        Text("Quick model presets", color = TextMuted, fontSize = 11.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                "gemini-2.5-flash-lite" to "Flash-Lite (Fastest)",
                                "gemini-2.5-flash" to "2.5 Flash (Smart)"
                            ).forEach { (m, label) ->
                                val active = model == m
                                OutlinedButton(
                                    onClick = { model = m },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (active) AccentBlue else BorderHairline),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, fontSize = 11.sp, color = if (active) AccentBlue else TextMuted, maxLines = 1)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onTestConnection(buildDraft(), apiKey) },
                            enabled = connectionTest !is ConnectionTestState.Testing,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            if (connectionTest is ConnectionTestState.Testing) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentBlue)
                                Spacer(Modifier.width(6.dp))
                                Text("Testing…", fontSize = 12.sp, color = TextPrimary)
                            } else {
                                Text("Test connection", fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        when (connectionTest) {
                            is ConnectionTestState.Success -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("OK · ${connectionTest.latencyMs}ms", color = AccentEmerald, fontSize = 12.sp)
                            }
                            is ConnectionTestState.Error -> Text(
                                connectionTest.message.take(40),
                                color = AccentRed,
                                fontSize = 11.5.sp
                            )
                            else -> {}
                        }
                    }
                }
            }

            // OCR & Behavior card
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OCR Language", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OcrLanguageMode.entries.forEach { mode ->
                            val active = langMode == mode
                            Button(
                                onClick = { langMode = mode },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) AccentBlue.copy(alpha = 0.2f) else SurfaceElevated,
                                    contentColor = if (active) AccentBlue else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) AccentBlue else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (mode == OcrLanguageMode.BILINGUAL) "Hi+En" else mode.label,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = interval,
                        onValueChange = { interval = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Scan interval (ms, e.g. 1000 = fast)") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-minimize when idle", color = TextPrimary, fontSize = 13.sp)
                            Text("Collapse overlay when no question is visible", color = TextMuted, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = autoMinimize,
                            onCheckedChange = { autoMinimize = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = AccentBlue)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Save answer history", color = TextPrimary, fontSize = 13.sp)
                            Text("Cache answers locally for instant repeats", color = TextMuted, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = saveHistory,
                            onCheckedChange = { saveHistory = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = AccentBlue)
                        )
                    }
                }
            }

            Text(
                "Only recognized question text is sent to your AI provider. Raw screenshots are never saved or uploaded. Answer selection remains manual.",
                color = TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )

            Button(
                onClick = {
                    onSave(buildDraft(), apiKey.takeIf { it.isNotBlank() })
                    onBack()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
            ) {
                Text("Save configuration", color = BgCharcoal, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}