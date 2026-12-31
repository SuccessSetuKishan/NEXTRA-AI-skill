package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceCatalog
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoiceModuleSlot
import com.example.core.voice.VoicePlaybackState
import com.example.core.voice.VoiceProfile
import com.example.core.voice.VoiceProviderType
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceTelemetry
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.VoicePhase

@Composable
fun VoicePlaybackBar(
    playbackState: VoicePlaybackState,
    voicePhase: VoicePhase,
    activeVoiceName: String,
    canResume: Boolean,
    telemetry: VoiceTelemetry,
    onInterrupt: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor = when (playbackState) {
        VoicePlaybackState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        VoicePlaybackState.SYNTHESIZING -> NextraViolet
        VoicePlaybackState.SPEAKING -> ElectricBlue
        VoicePlaybackState.PAUSED, VoicePlaybackState.INTERRUPTED -> NextraAmber
        VoicePlaybackState.ERROR -> NextraRose
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = pillColor.copy(alpha = 0.45f),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPill(
                label = if (activeVoiceName.isNotBlank() && playbackState != VoicePlaybackState.IDLE) {
                    "$activeVoiceName • ${playbackState.label}"
                } else {
                    playbackState.label
                },
                color = pillColor
            )
            if (telemetry.lastLatencyMs != null) {
                Text(
                    text = "${telemetry.lastLatencyMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = NextraCyan
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        AnimatedVoiceWaveform(phase = voicePhase)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onInterrupt,
                enabled = playbackState == VoicePlaybackState.SPEAKING || playbackState == VoicePlaybackState.SYNTHESIZING,
                modifier = Modifier.weight(1f).testTag("voice_interrupt_button"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Pause, contentDescription = "Interrupt speech", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Interrupt", maxLines = 1)
            }
            OutlinedButton(
                onClick = onResume,
                enabled = canResume && playbackState != VoicePlaybackState.SPEAKING,
                modifier = Modifier.weight(1f).testTag("voice_resume_button"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume speech", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Resume", maxLines = 1)
            }
            IconButton(
                onClick = onStop,
                enabled = playbackState != VoicePlaybackState.IDLE || canResume,
                modifier = Modifier.testTag("voice_stop_button")
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = "Stop speech", tint = NextraRose)
            }
        }
        if (!telemetry.fallbackNotice.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = telemetry.fallbackNotice,
                style = MaterialTheme.typography.labelSmall,
                color = NextraAmber
            )
        }
        if (!telemetry.lastError.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = telemetry.lastError,
                style = MaterialTheme.typography.labelSmall,
                color = NextraRose
            )
        }
    }
}

@Composable
fun VoiceSwitcherChip(
    profile: VoiceProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "voice_switcher_chip"
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, NextraCyan.copy(alpha = 0.5f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = "Active voice",
                tint = NextraCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${profile.displayName} • ${profile.gender.label}",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = "Switch voice",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickVoiceSwitcherSheet(
    slot: VoiceModuleSlot,
    voiceSettings: VoiceSettings,
    deviceVoices: List<VoiceProfile>,
    onDismiss: () -> Unit,
    onSelectVoice: (VoiceProfile) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onChangeStyle: (SpeakingStyle) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var genderFilter by remember { mutableStateOf<VoiceGender?>(null) }
    val selectedVoiceId = voiceSettings.voiceIdFor(slot)

    val voices = remember(voiceSettings.providerType, deviceVoices, genderFilter) {
        val base = when (voiceSettings.providerType) {
            VoiceProviderType.GEMINI_AI_TTS -> VoiceCatalog.geminiVoices
            VoiceProviderType.ANDROID_DEVICE -> deviceVoices
            VoiceProviderType.AUTO -> VoiceCatalog.geminiVoices + deviceVoices
        }
        if (genderFilter == null) base else base.filter { it.gender == genderFilter }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Switch ${slot.label} Voice",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "AI-generated neural voices & installed device voices. Tap Preview to listen before selecting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = genderFilter == null,
                    onClick = { genderFilter = null },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = genderFilter == VoiceGender.FEMALE,
                    onClick = { genderFilter = VoiceGender.FEMALE },
                    label = { Text("Female") }
                )
                FilterChip(
                    selected = genderFilter == VoiceGender.MALE,
                    onClick = { genderFilter = VoiceGender.MALE },
                    label = { Text("Male") }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("Speaking Style", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SpeakingStyle.entries) { st ->
                    FilterChip(
                        selected = voiceSettings.style == st,
                        onClick = { onChangeStyle(st) },
                        label = { Text(st.label) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (voices.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No voices match this filter from the selected provider. Switch provider to Auto in Voice Studio or install TTS voice packs on your device.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                items(voices, key = { it.id }) { profile ->
                    val isSelected = profile.id == selectedVoiceId
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (isSelected) NextraCyan else null,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        label = profile.gender.label,
                                        color = when (profile.gender) {
                                            VoiceGender.FEMALE -> NextraViolet
                                            VoiceGender.MALE -> ElectricBlue
                                            VoiceGender.UNSPECIFIED -> NextraAmber
                                        }
                                    )
                                }
                                Text(
                                    "${profile.personaTag} • ${profile.accentLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = NextraEmerald)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onPreviewVoice(profile) }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Preview")
                            }
                            TextButton(
                                onClick = {
                                    onSelectVoice(profile)
                                    onDismiss()
                                }
                            ) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isSelected) "Active" else "Use Voice")
                            }
                        }
                    }
                }
            }
        }
    }
}
