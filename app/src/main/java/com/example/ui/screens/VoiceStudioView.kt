package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import com.example.core.voice.PendingVoiceFallback
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceCatalog
import com.example.core.voice.VoiceFallbackMode
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoiceModuleSlot
import com.example.core.voice.VoicePlaybackState
import com.example.core.voice.VoiceProfile
import com.example.core.voice.VoiceProviderType
import com.example.core.voice.VoiceQualityTestCase
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceSpeedHelper
import com.example.core.voice.VoiceTelemetry
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VoicePlaybackBar
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.VoicePhase

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioView(
    voiceSettings: VoiceSettings,
    deviceVoices: List<VoiceProfile>,
    playbackState: VoicePlaybackState,
    voicePhase: VoicePhase,
    activeVoiceName: String,
    canResume: Boolean,
    telemetry: VoiceTelemetry,
    voiceRatings: Map<String, Int> = emptyMap(),
    pendingFallback: PendingVoiceFallback? = null,
    onUpdateSettings: (VoiceSettings) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onRunQualityTest: (VoiceQualityTestCase, VoiceProfile) -> Unit,
    onRateQualityTest: (String, Int) -> Unit = { _, _ -> },
    onConfirmFallback: () -> Unit = {},
    onRetryFallback: () -> Unit = {},
    onDismissFallback: () -> Unit = {},
    onInterrupt: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onRefreshDeviceVoices: () -> Unit,
    onLiveVolumeChange: (Float) -> Unit
) {
    var genderFilter by remember { mutableStateOf<VoiceGender?>(null) }

    val defaultProfile = remember(voiceSettings.defaultVoiceId, deviceVoices) {
        VoiceCatalog.resolveProfile(voiceSettings.defaultVoiceId, deviceVoices)
    }
    val teacherProfile = remember(voiceSettings.teacherVoiceId, deviceVoices) {
        VoiceCatalog.resolveProfile(voiceSettings.teacherVoiceId, deviceVoices)
    }
    val interviewerProfile = remember(voiceSettings.interviewerVoiceId, deviceVoices) {
        VoiceCatalog.resolveProfile(voiceSettings.interviewerVoiceId, deviceVoices)
    }
    val chatProfile = remember(voiceSettings.chatVoiceId, deviceVoices) {
        VoiceCatalog.resolveProfile(voiceSettings.chatVoiceId, deviceVoices)
    }
    val codingProfile = remember(voiceSettings.codingVoiceId, deviceVoices) {
        VoiceCatalog.resolveProfile(voiceSettings.codingVoiceId, deviceVoices)
    }

    val filteredVoices = remember(voiceSettings.providerType, deviceVoices, genderFilter) {
        val pool = when (voiceSettings.providerType) {
            VoiceProviderType.GEMINI_AI_TTS -> VoiceCatalog.geminiVoices
            VoiceProviderType.ANDROID_DEVICE -> deviceVoices
            VoiceProviderType.AUTO -> VoiceCatalog.geminiVoices + deviceVoices
        }
        if (genderFilter == null) pool else pool.filter { it.gender == genderFilter }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Voice Studio",
                    subtitle = "Realistic male & female multilingual AI voices with live preview & quality lab",
                    trailing = {
                        IconButton(onClick = onRefreshDeviceVoices, modifier = Modifier.testTag("voice_refresh_button")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh installed device voices", tint = NextraCyan)
                        }
                    }
                )
            }

            item {
                DisclaimerBanner(
                    "Voices marked Gemini AI use cloud-generated neural speech (not human recordings). On-Device TTS lists only voices genuinely installed on this device."
                )
            }

            // Live Playback & Telemetry
            item {
                VoicePlaybackBar(
                    playbackState = playbackState,
                    voicePhase = voicePhase,
                    activeVoiceName = activeVoiceName.ifBlank { defaultProfile.displayName },
                    canResume = canResume,
                    telemetry = telemetry,
                    onInterrupt = onInterrupt,
                    onResume = onResume,
                    onStop = onStop
                )
            }

            if (pendingFallback != null) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraRose.copy(alpha = 0.7f)) {
                        Text("Cloud Neural Voice Failed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NextraRose)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Reason: ${pendingFallback.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Because 'Ask First' is active, we did NOT silently switch to robotic On-Device TTS.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = onConfirmFallback, modifier = Modifier.testTag("voice_confirm_fallback")) {
                                Text("Use On-Device Backup")
                            }
                            OutlinedButton(onClick = onRetryFallback, modifier = Modifier.testTag("voice_retry_neural")) {
                                Text("Retry Neural")
                            }
                            TextButton(onClick = onDismissFallback, modifier = Modifier.testTag("voice_dismiss_fallback")) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            item {
                val quickMale = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.MALE } }
                val quickFemale = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.FEMALE } }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Instant Voice Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Tap below to verify both Male & Female speech immediately (Auto mode uses On-Device fallback if cloud AI is unreachable).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onPreviewVoice(quickMale) },
                            modifier = Modifier.weight(1f).testTag("quick_test_male_voice")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp), tint = ElectricBlue)
                            Spacer(Modifier.width(6.dp))
                            Text("Test Male")
                        }
                        OutlinedButton(
                            onClick = { onPreviewVoice(quickFemale) },
                            modifier = Modifier.weight(1f).testTag("quick_test_female_voice")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp), tint = NextraViolet)
                            Spacer(Modifier.width(6.dp))
                            Text("Test Female")
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Provider Telemetry", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${telemetry.lastProviderUsed}${if (telemetry.lastModelOrEngine.isNotBlank()) " • ${telemetry.lastModelOrEngine}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NextraCyan
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${telemetry.totalRequests} spoken", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("${telemetry.fallbackCount} fallbacks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Active Module Assignments", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("Default: ${defaultProfile.displayName}", NextraCyan)
                        StatusPill("Teacher: ${teacherProfile.displayName}", NextraEmerald)
                        StatusPill("Interviewer: ${interviewerProfile.displayName}", NextraViolet)
                        StatusPill("Chat: ${chatProfile.displayName}", ElectricBlue)
                        StatusPill("Coding: ${codingProfile.displayName}", NextraAmber)
                    }
                }
            }

            // Provider & Delivery Controls
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Engine & Delivery Controls", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Speech Provider", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VoiceProviderType.entries) { provider ->
                            FilterChip(
                                selected = voiceSettings.providerType == provider,
                                onClick = { onUpdateSettings(voiceSettings.copy(providerType = provider)) },
                                label = { Text(provider.label) }
                            )
                        }
                    }
                    Text(
                        voiceSettings.providerType.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))
                    Text("When Cloud Neural Voice Fails", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VoiceFallbackMode.entries) { mode ->
                            FilterChip(
                                selected = voiceSettings.fallbackMode == mode,
                                onClick = { onUpdateSettings(voiceSettings.copy(fallbackMode = mode)) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("fallback_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        voiceSettings.fallbackMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-speak AI replies", style = MaterialTheme.typography.bodyMedium)
                            Text("Automatically read new chat & interview replies aloud", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = voiceSettings.autoSpeakReplies,
                            onCheckedChange = { onUpdateSettings(voiceSettings.copy(autoSpeakReplies = it)) }
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Language & Accent", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VoiceCatalog.supportedLanguages, key = { it.id }) { lang ->
                            FilterChip(
                                selected = voiceSettings.languageTag == lang.localeTag,
                                onClick = { onUpdateSettings(voiceSettings.copy(languageTag = lang.localeTag)) },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Speaking Style", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SpeakingStyle.entries) { style ->
                            FilterChip(
                                selected = voiceSettings.style == style,
                                onClick = { onUpdateSettings(voiceSettings.copy(style = style)) },
                                label = { Text(style.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Teaching Speed (Study Academy): ${VoiceSpeedHelper.format(voiceSettings.teachingSpeed)} — ${VoiceSpeedHelper.paceLabel(voiceSettings.teachingSpeed)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NextraEmerald
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VoiceSpeedHelper.presets) { preset ->
                            val selected = kotlin.math.abs(voiceSettings.teachingSpeed - preset) < 0.03f
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings(voiceSettings.copy(teachingSpeed = preset)) },
                                label = { Text(VoiceSpeedHelper.format(preset)) },
                                modifier = Modifier.testTag("teaching_speed_${VoiceSpeedHelper.format(preset)}")
                            )
                        }
                    }
                    Slider(
                        value = voiceSettings.teachingSpeed,
                        onValueChange = { onUpdateSettings(voiceSettings.copy(teachingSpeed = VoiceSpeedHelper.clamp(it))) },
                        valueRange = 0.50f..1.50f
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Conversation Speed (Chat & Call): ${VoiceSpeedHelper.format(voiceSettings.speed)} — ${VoiceSpeedHelper.paceLabel(voiceSettings.speed)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NextraCyan
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VoiceSpeedHelper.presets) { preset ->
                            val selected = kotlin.math.abs(voiceSettings.speed - preset) < 0.03f
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings(voiceSettings.copy(speed = preset)) },
                                label = { Text(VoiceSpeedHelper.format(preset)) },
                                modifier = Modifier.testTag("chat_speed_${VoiceSpeedHelper.format(preset)}")
                            )
                        }
                    }
                    Slider(
                        value = voiceSettings.speed,
                        onValueChange = { onUpdateSettings(voiceSettings.copy(speed = VoiceSpeedHelper.clamp(it))) },
                        valueRange = 0.50f..1.50f
                    )
                    Text("Pitch (where supported): ${"%.2f".format(voiceSettings.pitch)}", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = voiceSettings.pitch,
                        onValueChange = { onUpdateSettings(voiceSettings.copy(pitch = it)) },
                        valueRange = 0.75f..1.35f
                    )
                    Text("Volume: ${(voiceSettings.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = voiceSettings.volume,
                        onValueChange = {
                            onLiveVolumeChange(it)
                            onUpdateSettings(voiceSettings.copy(volume = it))
                        },
                        valueRange = 0.1f..1.0f
                    )
                }
            }

            // Voice Profile Catalog
            item {
                Column {
                    SectionHeader(
                        title = "Available Voice Profiles",
                        subtitle = "${VoiceCatalog.geminiVoices.size} Gemini AI voices • ${deviceVoices.size} installed on device"
                    )
                    Spacer(Modifier.height(8.dp))
                    val providerPoolCount = when (voiceSettings.providerType) {
                        VoiceProviderType.GEMINI_AI_TTS -> VoiceCatalog.geminiVoices.size
                        VoiceProviderType.ANDROID_DEVICE -> deviceVoices.size
                        VoiceProviderType.AUTO -> VoiceCatalog.geminiVoices.size + deviceVoices.size
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = genderFilter == null,
                            onClick = { genderFilter = null },
                            label = { Text("All ($providerPoolCount)") }
                        )
                        FilterChip(
                            selected = genderFilter == VoiceGender.MALE,
                            onClick = { genderFilter = VoiceGender.MALE },
                            label = { Text("Male") }
                        )
                        FilterChip(
                            selected = genderFilter == VoiceGender.FEMALE,
                            onClick = { genderFilter = VoiceGender.FEMALE },
                            label = { Text("Female") }
                        )
                    }
                }
            }

            if (filteredVoices.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No installed voices match this filter on the selected provider. Switch provider to Auto or install TTS languages in Android Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredVoices, key = { it.id }) { profile ->
                    val isDefault = voiceSettings.defaultVoiceId == profile.id
                    val isTeacher = voiceSettings.teacherVoiceId == profile.id
                    val isInterviewer = voiceSettings.interviewerVoiceId == profile.id
                    val isChat = voiceSettings.chatVoiceId == profile.id
                    val isCoding = voiceSettings.codingVoiceId == profile.id
                    val accent = when (profile.gender) {
                        VoiceGender.FEMALE -> NextraViolet
                        VoiceGender.MALE -> ElectricBlue
                        VoiceGender.UNSPECIFIED -> NextraAmber
                    }

                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (isDefault || isTeacher || isInterviewer || isChat || isCoding) NextraCyan.copy(alpha = 0.55f) else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    StatusPill(profile.gender.label, accent)
                                }
                                Text(
                                    "${profile.personaTag} • ${profile.accentLabel} • ${profile.languageLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NextraCyan
                                )
                            }
                            StatusPill(
                                label = if (profile.providerType == VoiceProviderType.GEMINI_AI_TTS) "Gemini AI" else "Device TTS",
                                color = if (profile.providerType == VoiceProviderType.GEMINI_AI_TTS) NextraEmerald else NextraAmber
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            profile.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewVoice(profile) },
                                modifier = Modifier.testTag("preview_voice_${profile.id}")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview")
                            }
                            Text(
                                "Style: ${profile.recommendedStyle.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = isDefault,
                                    onClick = { onUpdateSettings(voiceSettings.copy(defaultVoiceId = profile.id)) },
                                    label = { Text(if (isDefault) "Default ✓" else "Set Default") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = isTeacher,
                                    onClick = { onUpdateSettings(voiceSettings.copy(teacherVoiceId = profile.id)) },
                                    label = { Text(if (isTeacher) "Teacher ✓" else "Teacher") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = isInterviewer,
                                    onClick = { onUpdateSettings(voiceSettings.copy(interviewerVoiceId = profile.id)) },
                                    label = { Text(if (isInterviewer) "Interviewer ✓" else "Interviewer") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = isChat,
                                    onClick = { onUpdateSettings(voiceSettings.copy(chatVoiceId = profile.id)) },
                                    label = { Text(if (isChat) "Chat ✓" else "Chat") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = isCoding,
                                    onClick = { onUpdateSettings(voiceSettings.copy(codingVoiceId = profile.id)) },
                                    label = { Text(if (isCoding) "Coding ✓" else "Coding") }
                                )
                            }
                        }
                    }
                }
            }

            // Built-in Voice Quality Test Lab
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "Voice Quality Test Lab",
                    subtitle = "Verify Hindi, English, Hinglish, numbers, names & rate clarity (1-5 stars saved locally) with ${defaultProfile.displayName}"
                )
            }
            items(VoiceCatalog.qualityTestCases, key = { it.id }) { testCase ->
                val ratingKey = "${testCase.id}_${defaultProfile.id}"
                val savedStars = voiceRatings[ratingKey] ?: 0
                val isLastTested = telemetry.lastTestId == testCase.id
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(testCase.category, style = MaterialTheme.typography.titleSmall)
                                if (isLastTested && telemetry.lastLatencyMs != null) {
                                    StatusPill("${telemetry.lastLatencyMs} ms", NextraEmerald)
                                }
                            }
                            Text(testCase.focusHint, style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        }
                        TextButton(
                            onClick = { onRunQualityTest(testCase, defaultProfile) },
                            modifier = Modifier.testTag("run_${testCase.id}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Run test", modifier = Modifier.size(18.dp))
                            Text("Test")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        testCase.sampleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Pronunciation:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        (1..5).forEach { star ->
                            IconButton(
                                onClick = { onRateQualityTest(ratingKey, star) },
                                modifier = Modifier.testTag("rate_${testCase.id}_$star")
                            ) {
                                Icon(
                                    imageVector = if (star <= savedStars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Rate $star stars",
                                    tint = if (star <= savedStars) NextraAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}
