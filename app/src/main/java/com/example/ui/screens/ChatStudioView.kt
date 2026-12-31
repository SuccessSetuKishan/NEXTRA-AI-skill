package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.NextraExporter
import com.example.core.voice.NextraSttProvider
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceCatalog
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoiceModuleSlot
import com.example.core.voice.VoicePlaybackState
import com.example.core.voice.VoiceProfile
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceTelemetry
import com.example.data.AiCharacter
import com.example.data.ChatMessageDoc
import com.example.data.ConversationThread
import com.example.data.NextraCatalog
import com.example.ui.components.AnimatedVoiceWaveform
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.QuickVoiceSwitcherSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.VoiceSwitcherChip
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.VoicePhase

@Composable
fun ChatStudioView(
    conversations: List<ConversationThread>,
    activeConversationId: String?,
    messages: List<ChatMessageDoc>,
    characters: List<AiCharacter>,
    defaultCharacter: AiCharacter,
    aiState: AiTaskState,
    voicePhase: VoicePhase,
    chatVoice: VoiceProfile,
    voiceSettings: VoiceSettings,
    deviceVoices: List<VoiceProfile>,
    playbackState: VoicePlaybackState,
    canResume: Boolean,
    telemetry: VoiceTelemetry,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onVoicePhaseChange: (VoicePhase) -> Unit,
    onStartConversation: (AiCharacter, String, String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onCloseConversation: () -> Unit,
    onSendMessage: (conversationId: String, AiCharacter, String, String, String, Boolean) -> Unit,
    onCancelAi: () -> Unit = {},
    onRegenerateLast: (conversationId: String, AiCharacter, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDeleteConversation: (String) -> Unit,
    onSpeak: (text: String, localeTag: String, pitch: Float, speed: Float) -> Unit,
    onInterruptSpeak: () -> Unit,
    onResumeSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    activeSentence: String = "",
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val speechInput = remember(context) { NextraSttProvider(context) }
    DisposableEffect(Unit) {
        onDispose { speechInput.stop() }
    }

    var selectedChar by remember(defaultCharacter.id) { mutableStateOf(defaultCharacter) }
    var selectedScenario by remember { mutableStateOf(NextraCatalog.chatScenarios.first()) }
    var selectedLang by remember { mutableStateOf("English") }
    var includeTips by remember { mutableStateOf(true) }
    var draftText by remember { mutableStateOf("") }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var partialSpeech by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    val maleChatVoice = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.MALE && it.id == "gem_m_friendly_achird" } }
    val femaleChatVoice = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.FEMALE && it.id == "gem_f_indian_aria" } }

    val activeThread = conversations.firstOrNull { it.id == activeConversationId }
    val localeTag = remember(activeThread?.language, selectedLang) {
        val langName = activeThread?.language ?: selectedLang
        NextraCatalog.supportedLanguages.firstOrNull { it.name == langName }?.localeTag ?: voiceSettings.languageTag
    }

    val listState = rememberLazyListState()
    val streamingLen = (aiState as? AiTaskState.Streaming)?.text?.length ?: 0
    LaunchedEffect(activeConversationId, messages.size, streamingLen, imeVisible) {
        if (activeConversationId != null) {
            val total = messages.size + (if (aiState is AiTaskState.Streaming || aiState is AiTaskState.Loading) 1 else 0)
            if (total > 0) {
                listState.animateScrollToItem((total - 1).coerceAtLeast(0))
            }
        }
    }

    // Zero-permission Android Photo Picker for image attachment context
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            attachedLabel = uri.lastPathSegment?.take(28)?.ifBlank { "Image attached" } ?: "Image attached"
        }
    }

    fun startMicCapture() {
        micNotice = null
        partialSpeech = ""
        onStopSpeak()
        speechInput.startListening(
            localeTag = localeTag,
            onPartialResult = { partial -> partialSpeech = partial },
            onFinalResult = { spoken ->
                partialSpeech = ""
                draftText = if (draftText.isBlank()) spoken else "$draftText $spoken"
            },
            onError = { err ->
                partialSpeech = ""
                micNotice = err
            },
            onListeningChanged = { listening ->
                onVoicePhaseChange(if (listening) VoicePhase.LISTENING else VoicePhase.IDLE)
            }
        )
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startMicCapture()
        else micNotice = "Microphone permission denied. You can continue chatting by text."
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (activeConversationId == null || activeThread == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Start Natural Conversation", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Speak or type naturally with live gentle grammar coaching and voice playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Choose AI Partner", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(characters, key = { it.id }) { char ->
                                FilterChip(
                                    selected = selectedChar.id == char.id,
                                    onClick = { selectedChar = char },
                                    label = { Text("${char.name} • ${char.personality.substringBefore(" ")}") }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Scenario", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(NextraCatalog.chatScenarios) { sc ->
                                FilterChip(selected = selectedScenario == sc, onClick = { selectedScenario = sc }, label = { Text(sc) })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Language", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(NextraCatalog.supportedLanguages) { lang ->
                                FilterChip(selected = selectedLang == lang.name, onClick = { selectedLang = lang.name }, label = { Text(lang.name) })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Assistant Voice", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = chatVoice.gender == VoiceGender.MALE,
                                onClick = { onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = maleChatVoice.id)) },
                                label = { Text("Male Voice") }
                            )
                            FilterChip(
                                selected = chatVoice.gender == VoiceGender.FEMALE,
                                onClick = { onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = femaleChatVoice.id)) },
                                label = { Text("Female Voice") }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        val creating = aiState is AiTaskState.Loading
                        GradientButton(
                            text = if (creating) "Starting conversation..." else "Start Conversation with ${selectedChar.name}",
                            onClick = { onStartConversation(selectedChar, selectedScenario, selectedLang) },
                            enabled = !creating,
                            testTag = "chat_start_button",
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                if (creating) CircularProgressIndicator(Modifier.size(18.dp), color = androidx.compose.ui.graphics.Color.White, strokeWidth = 2.dp)
                                else Icon(Icons.Rounded.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
                            }
                        )
                        if (aiState is AiTaskState.Error) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(aiState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (conversations.isNotEmpty()) {
                    item {
                        Text("Conversation History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(conversations, key = { it.id }) { thread ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenConversation(thread.id) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(thread.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${thread.language} • ${thread.messageCount} messages",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NextraCyan
                                    )
                                    if (thread.lastMessagePreview.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            thread.lastMessagePreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteConversation(thread.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete conversation", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val activeChar = characters.firstOrNull { it.id == activeThread.characterId } ?: defaultCharacter
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).padding(horizontal = 16.dp)) {
                // Partner header + waveform
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CharacterAvatar(activeChar.avatarKey, activeChar.name, size = 44.dp, voicePhase = voicePhase)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeChar.name, style = MaterialTheme.typography.titleMedium)
                            Text("${activeThread.scenario} • ${activeThread.language}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            val transcript = messages.joinToString("\n\n") { "${it.sender}: ${it.text}" }
                            NextraExporter.sharePlainText(context, activeThread.title, transcript)
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Export transcript", tint = NextraCyan)
                        }
                        TextButton(onClick = onCloseConversation) { Text("Back") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceSwitcherChip(
                            profile = chatVoice,
                            onClick = { showVoiceSheet = true },
                            testTag = "chat_voice_switcher"
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (playbackState == VoicePlaybackState.SPEAKING || playbackState == VoicePlaybackState.SYNTHESIZING) {
                                IconButton(onClick = onInterruptSpeak, modifier = Modifier.testTag("chat_interrupt_voice")) {
                                    Icon(Icons.Rounded.Pause, contentDescription = "Interrupt AI speech", tint = NextraAmber)
                                }
                            } else if (canResume) {
                                IconButton(onClick = onResumeSpeak, modifier = Modifier.testTag("chat_resume_voice")) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume AI speech", tint = NextraCyan)
                                }
                            }
                            Text("Tips", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = includeTips, onCheckedChange = { includeTips = it })
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    AnimatedVoiceWaveform(phase = voicePhase)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = when {
                                playbackState == VoicePlaybackState.SYNTHESIZING -> "Generating voice..."
                                voicePhase == VoicePhase.LISTENING -> "Listening..."
                                voicePhase == VoicePhase.THINKING -> "${activeChar.name} thinking..."
                                voicePhase == VoicePhase.SPEAKING -> "Speaking (${chatVoice.displayName})..."
                                canResume -> "Paused • Tap resume"
                                else -> "Ready • ${chatVoice.gender.label} voice"
                            },
                            color = when {
                                voicePhase == VoicePhase.LISTENING -> NextraCyan
                                voicePhase == VoicePhase.THINKING || playbackState == VoicePlaybackState.SYNTHESIZING -> NextraViolet
                                voicePhase == VoicePhase.SPEAKING -> ElectricBlue
                                canResume -> NextraAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (telemetry.lastLatencyMs != null) {
                            Text("${telemetry.lastLatencyMs} ms", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        }
                    }
                    if (pendingVoiceFallback != null || !telemetry.fallbackNotice.isNullOrBlank() || !telemetry.lastError.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        com.example.ui.components.VoiceStatusBanner(
                            telemetry = telemetry,
                            pendingFallback = pendingVoiceFallback,
                            onConfirmDeviceFallback = onConfirmDeviceFallback,
                            onRetryNeural = onRetryVoiceFallback,
                            onDismiss = onDismissVoiceFallback
                        )
                    }
                }

                // Messages list (auto-scrolls smoothly above open keyboard)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    if (messages.isEmpty() && aiState !is AiTaskState.Streaming) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Say hello in ${activeThread.language}! Tap a quick starter below, use the mic, or type a message.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                val starters = listOf(
                                    "Hi! Let's practice English speaking",
                                    "Teach me Python loops with an exercise",
                                    "Let's do a quick HR introduction",
                                    "Explain OOP simply with examples"
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(starters) { prompt ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                onSendMessage(activeThread.id, activeChar, activeThread.language, activeThread.scenario, prompt, includeTips)
                                            },
                                            label = { Text(prompt) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.sender == "USER"
                        val isLastAi = !isUser && msg.id == messages.lastOrNull { it.sender != "USER" }?.id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (!isUser && isLastAi && activeSentence.isNotBlank()) {
                                        com.example.ui.components.SynchronizedSpokenText(
                                            text = msg.text,
                                            activeSentence = activeSentence,
                                            style = MaterialTheme.typography.bodyMedium,
                                            highlightColor = NextraCyan
                                        )
                                    } else {
                                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (!isUser) {
                                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                            if (isLastAi && aiState !is AiTaskState.Loading && aiState !is AiTaskState.Streaming) {
                                                IconButton(
                                                    onClick = {
                                                        onRegenerateLast(activeThread.id, activeChar, activeThread.language, activeThread.scenario, includeTips)
                                                    },
                                                    modifier = Modifier.testTag("chat_regenerate_button")
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate reply", tint = NextraViolet, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    onSpeak(
                                                        msg.text,
                                                        localeTag,
                                                        activeChar.voicePitch.toFloat(),
                                                        activeChar.voiceSpeed.toFloat()
                                                    )
                                                }
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Replay reply", tint = NextraCyan, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (aiState is AiTaskState.Loading) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NextraCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("${activeChar.name} is replying...", style = MaterialTheme.typography.bodySmall, color = NextraCyan)
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = onCancelAi, modifier = Modifier.testTag("chat_cancel_ai_button")) {
                                    Text("Stop", color = NextraRose)
                                }
                            }
                        }
                    }
                    if (aiState is AiTaskState.Streaming) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, NextraViolet.copy(alpha = 0.5f)),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    com.example.ui.components.SynchronizedSpokenText(
                                        text = aiState.text,
                                        activeSentence = activeSentence,
                                        style = MaterialTheme.typography.bodyMedium,
                                        highlightColor = NextraCyan
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = onCancelAi) { Text("Stop", color = NextraRose) }
                                    }
                                }
                            }
                        }
                    }
                    if (aiState is AiTaskState.Error) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = { onRegenerateLast(activeThread.id, activeChar, activeThread.language, activeThread.scenario, includeTips) }
                                ) {
                                    Text("Retry", color = NextraCyan)
                                }
                            }
                        }
                    }
                }

                if (partialSpeech.isNotBlank()) {
                    Text("Hearing: $partialSpeech", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                }
                if (micNotice != null) {
                    Text(micNotice.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }

                if (attachedLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NextraViolet.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NextraViolet.copy(alpha = 0.4f)),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(attachedLabel.orEmpty(), style = MaterialTheme.typography.labelSmall)
                            IconButton(onClick = { attachedLabel = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Composer (stays pinned above Android keyboard via Scaffold safeDrawing insets)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            attachmentPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("chat_attach_button")
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "Attach image", tint = NextraViolet)
                    }
                    IconButton(
                        onClick = {
                            if (voicePhase == VoicePhase.LISTENING) {
                                speechInput.stop()
                                partialSpeech = ""
                                onVoicePhaseChange(VoicePhase.IDLE)
                            } else if (voicePhase == VoicePhase.SPEAKING) {
                                onInterruptSpeak()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startMicCapture()
                                } else {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier.testTag("chat_mic_button")
                    ) {
                        Icon(
                            imageVector = when (voicePhase) {
                                VoicePhase.LISTENING -> Icons.Rounded.MicOff
                                VoicePhase.SPEAKING -> Icons.Rounded.Stop
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = "Voice input",
                            tint = if (voicePhase == VoicePhase.LISTENING) MaterialTheme.colorScheme.error else NextraCyan
                        )
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = { Text("Message ${activeChar.name}...") },
                        modifier = Modifier.weight(1f).testTag("chat_input_field"),
                        shape = RoundedCornerShape(16.dp),
                        maxLines = 3
                    )
                    Spacer(Modifier.width(4.dp))
                    val busy = aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming
                    IconButton(
                        onClick = {
                            if (busy) {
                                onCancelAi()
                                onStopSpeak()
                            } else {
                                val raw = draftText.trim()
                                val toSend = if (attachedLabel != null && raw.isNotBlank()) {
                                    "[Attached image: $attachedLabel] $raw"
                                } else raw
                                if (toSend.isNotBlank()) {
                                    draftText = ""
                                    attachedLabel = null
                                    onSendMessage(activeThread.id, activeChar, activeThread.language, activeThread.scenario, toSend, includeTips)
                                }
                            }
                        },
                        enabled = busy || draftText.isNotBlank(),
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = if (busy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = if (busy) "Stop generation" else "Send message",
                            tint = if (busy) NextraRose else NextraCyan
                        )
                    }
                }
            }
        }
    }

    if (showVoiceSheet) {
        QuickVoiceSwitcherSheet(
            slot = VoiceModuleSlot.CHAT,
            voiceSettings = voiceSettings,
            deviceVoices = deviceVoices,
            onDismiss = { showVoiceSheet = false },
            onSelectVoice = { profile ->
                onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = profile.id))
            },
            onPreviewVoice = onPreviewVoice,
            onChangeStyle = { style: SpeakingStyle ->
                onUpdateVoiceSettings(voiceSettings.copy(style = style))
            }
        )
    }
}
