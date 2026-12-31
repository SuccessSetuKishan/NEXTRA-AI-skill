package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.voice.NextraSttProvider
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceCatalog
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoicePlaybackState
import com.example.core.voice.VoiceProfile
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceTelemetry
import com.example.data.NextraCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.VoicePhase
import kotlinx.coroutines.delay

/**
 * Full-screen hands-free Live Voice Call experience.
 * Provides natural Indian & international male/female voices, live human-like conversation,
 * automatic turn-taking (re-opens mic after AI finishes speaking), instant barge-in interrupt,
 * and universal "Learn Anything" mentoring.
 */
@Composable
fun LiveVoiceCallScreen(
    messages: List<Pair<String, String>>,
    aiState: AiTaskState,
    activeVoice: VoiceProfile,
    voiceSettings: VoiceSettings,
    playbackState: VoicePlaybackState,
    voicePhase: VoicePhase,
    telemetry: VoiceTelemetry,
    aiSpeechDoneTick: Int,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onStartGreeting: (speaker: VoiceProfile, mode: String, languageLabel: String, localeTag: String, style: SpeakingStyle) -> Unit,
    onSendLiveTurn: (userText: String, speaker: VoiceProfile, mode: String, languageLabel: String, localeTag: String, style: SpeakingStyle) -> Unit,
    onInterruptAndStop: () -> Unit,
    onEndCallClear: () -> Unit,
    onVoicePhaseChange: (VoicePhase) -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onBack: () -> Unit,
    onReplayText: (text: String, speaker: VoiceProfile, localeTag: String, style: SpeakingStyle) -> Unit = { _, _, _, _ -> },
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {}
) {
    val context = LocalContext.current
    val stt = remember(context) { NextraSttProvider(context) }
    DisposableEffect(Unit) {
        onDispose {
            stt.stop()
            onInterruptAndStop()
        }
    }

    // Curated most natural real-sounding Male & Female voices
    val featuredMaleVoices = remember {
        listOf(
            VoiceCatalog.geminiVoices.first { it.id == "gem_m_hindi_rohan" },
            VoiceCatalog.geminiVoices.first { it.id == "gem_m_indian_arjun" },
            VoiceCatalog.geminiVoices.first { it.id == "gem_m_pro_charon" },
            VoiceCatalog.geminiVoices.first { it.id == "gem_m_friendly_achird" }
        )
    }
    val featuredFemaleVoices = remember {
        listOf(
            VoiceCatalog.geminiVoices.first { it.id == "gem_f_hindi_ananya" },
            VoiceCatalog.geminiVoices.first { it.id == "gem_f_indian_aria" },
            VoiceCatalog.geminiVoices.first { it.id == "gem_f_friendly_aoede" },
            VoiceCatalog.geminiVoices.first { it.id == "gem_f_pro_kore" }
        )
    }

    var callActive by remember { mutableStateOf(false) }
    var micMuted by remember { mutableStateOf(false) }
    var callPaused by remember { mutableStateOf(false) }
    var showTypeInput by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }
    var partialSpeech by remember { mutableStateOf("") }
    var micError by remember { mutableStateOf<String?>(null) }
    var selectedMode by remember { mutableStateOf(NextraCatalog.liveCallModes.first().first) }
    var selectedLanguage by remember { mutableStateOf("English (India)" to "en-IN") }
    var lastHandledTick by remember { mutableIntStateOf(aiSpeechDoneTick) }
    var callSeconds by remember { mutableIntStateOf(0) }

    val selectedGender = activeVoice.gender
    val recommendedStyle = remember(selectedMode) {
        when (selectedMode) {
            "All-Problem Solver" -> SpeakingStyle.CALM
            "Friendly Talk" -> SpeakingStyle.FRIENDLY
            "Speaking Coach" -> SpeakingStyle.TEACHER
            "Mock Interview" -> SpeakingStyle.INTERVIEWER
            else -> SpeakingStyle.NATURAL
        }
    }

    LaunchedEffect(callActive, callPaused) {
        if (!callActive) {
            callSeconds = 0
            return@LaunchedEffect
        }
        while (callActive && !callPaused) {
            delay(1000L)
            callSeconds += 1
        }
    }
    val timerText = remember(callSeconds) { "%02d:%02d".format(callSeconds / 60, callSeconds % 60) }

    val listState = rememberLazyListState()
    val streamingLen = (aiState as? AiTaskState.Streaming)?.text?.length ?: 0
    LaunchedEffect(messages.size, streamingLen) {
        val total = messages.size + (if (aiState is AiTaskState.Streaming) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    fun startHandsFreeListening() {
        if (!callActive || micMuted || callPaused) return
        micError = null
        partialSpeech = ""
        stt.startListening(
            localeTag = selectedLanguage.second,
            onPartialResult = { partialSpeech = it },
            onFinalResult = { spoken ->
                partialSpeech = ""
                if (spoken.isNotBlank() && callActive && !callPaused) {
                    onSendLiveTurn(spoken, activeVoice, selectedMode, selectedLanguage.first, selectedLanguage.second, recommendedStyle)
                }
            },
            onError = { err ->
                partialSpeech = ""
                micError = err
                onVoicePhaseChange(VoicePhase.IDLE)
            },
            onListeningChanged = { listening ->
                onVoicePhaseChange(if (listening) VoicePhase.LISTENING else VoicePhase.IDLE)
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            callActive = true
            callPaused = false
            micMuted = false
            micError = null
            onStartGreeting(activeVoice, selectedMode, selectedLanguage.first, selectedLanguage.second, recommendedStyle)
        } else {
            micError = "Microphone permission denied. You can still start the call and type while listening to real AI voice."
            callActive = true
            micMuted = true
            showTypeInput = true
            onStartGreeting(activeVoice, selectedMode, selectedLanguage.first, selectedLanguage.second, recommendedStyle)
        }
    }

    // Automatically re-open microphone after AI finishes speaking each turn (true hands-free live call!)
    LaunchedEffect(aiSpeechDoneTick, callActive, micMuted, callPaused) {
        if (callActive && !micMuted && !callPaused && aiSpeechDoneTick > lastHandledTick) {
            lastHandledTick = aiSpeechDoneTick
            delay(380L)
            if (callActive && !micMuted && !callPaused &&
                playbackState != VoicePlaybackState.SPEAKING &&
                playbackState != VoicePlaybackState.SYNTHESIZING &&
                aiState !is AiTaskState.Loading &&
                aiState !is AiTaskState.Streaming
            ) {
                startHandsFreeListening()
            }
        }
    }

    fun triggerBeginCall() {
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            callActive = true
            callPaused = false
            micMuted = false
            micError = null
            onStartGreeting(activeVoice, selectedMode, selectedLanguage.first, selectedLanguage.second, recommendedStyle)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun interruptAndListenNow() {
        onInterruptAndStop()
        stt.stop()
        if (!callActive) {
            triggerBeginCall()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            micMuted = false
            callPaused = false
            startHandsFreeListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun endCall() {
        callActive = false
        callPaused = false
        partialSpeech = ""
        stt.stop()
        onInterruptAndStop()
        onEndCallClear()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        endCall()
                        onBack()
                    },
                    modifier = Modifier.testTag("live_call_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (callActive) "Live with ${activeVoice.displayName}" else "NEXTRA SKILL Live Voice",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        if (callActive) "$selectedMode • ${selectedLanguage.first} • $timerText"
                        else "Male & Female Assistant • All-Problem Solver",
                        style = MaterialTheme.typography.labelSmall,
                        color = NextraCyan
                    )
                }
                IconButton(onClick = onOpenVoiceStudio) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Voice Studio settings", tint = NextraViolet)
                }
            }
            if (pendingVoiceFallback != null || !telemetry.lastError.isNullOrBlank() || !telemetry.fallbackNotice.isNullOrBlank()) {
                com.example.ui.components.VoiceStatusBanner(
                    telemetry = telemetry,
                    pendingFallback = pendingVoiceFallback,
                    onConfirmDeviceFallback = onConfirmDeviceFallback,
                    onRetryNeural = onRetryVoiceFallback,
                    onDismiss = onDismissVoiceFallback,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            if (!callActive) {
                // Pre-call setup: Simple, inviting, instant Male/Female + Mode selection
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.5f)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LiveCallOrb(
                                    voicePhase = VoicePhase.IDLE,
                                    accent = if (selectedGender == VoiceGender.MALE) ElectricBlue else NextraViolet,
                                    sizeDp = 128,
                                    onClick = ::triggerBeginCall
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "Talk Live with Your NEXTRA SKILL Assistant",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Emotional, natural male & female voices ready to listen, solve every problem, teach anything, and talk like a caring human friend!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(14.dp))
                                GradientButton(
                                    text = "Start Live Call with ${activeVoice.displayName}",
                                    onClick = ::triggerBeginCall,
                                    testTag = "live_call_start_button",
                                    modifier = Modifier.fillMaxWidth(),
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White)
                                    }
                                )
                            }
                        }
                    }

                    // Instant Male / Female voice picker
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Choose Real Voice", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedGender == VoiceGender.MALE,
                                    onClick = { onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = featuredMaleVoices.first().id)) },
                                    label = { Text("Male Voices") },
                                    modifier = Modifier.testTag("live_gender_male_chip")
                                )
                                FilterChip(
                                    selected = selectedGender == VoiceGender.FEMALE,
                                    onClick = { onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = featuredFemaleVoices.first().id)) },
                                    label = { Text("Female Voices") },
                                    modifier = Modifier.testTag("live_gender_female_chip")
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            val pool = if (selectedGender == VoiceGender.MALE) featuredMaleVoices else featuredFemaleVoices
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(pool, key = { it.id }) { vp ->
                                    FilterChip(
                                        selected = activeVoice.id == vp.id,
                                        onClick = { onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = vp.id)) },
                                        label = { Text("${vp.displayName} • ${vp.personaTag}") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${activeVoice.displayName}: ${activeVoice.description}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Language selector
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Call Language", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            val langs = listOf(
                                "English (India)" to "en-IN",
                                "English (US)" to "en-US",
                                "Hindi" to "hi-IN",
                                "Hinglish" to "hi-IN"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(langs) { pair ->
                                    FilterChip(
                                        selected = selectedLanguage.first == pair.first,
                                        onClick = { selectedLanguage = pair },
                                        label = { Text(pair.first) }
                                    )
                                }
                            }
                        }
                    }

                    // Conversation & Universal Teacher Modes
                    item {
                        Text("What should we talk about?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    items(NextraCatalog.liveCallModes) { (mode, desc) ->
                        val selected = selectedMode == mode
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (selected) NextraCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            onClick = { selectedMode = mode }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (mode == "Learn Anything") Icons.Rounded.RecordVoiceOver else Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (selected) NextraCyan else NextraViolet,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) StatusPill("Selected", NextraEmerald)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            } else {
                // Active Live Call Screen
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Instant Mid-Call Male/Female Switch
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedGender == VoiceGender.MALE,
                            onClick = {
                                onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = featuredMaleVoices.first().id))
                            },
                            label = { Text("Male (${featuredMaleVoices.first().displayName})") }
                        )
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            selected = selectedGender == VoiceGender.FEMALE,
                            onClick = {
                                onUpdateVoiceSettings(voiceSettings.copy(chatVoiceId = featuredFemaleVoices.first().id))
                            },
                            label = { Text("Female (${featuredFemaleVoices.first().displayName})") }
                        )
                    }

                    // Glowing breathing orb — Tap to Interrupt & Speak immediately!
                    Spacer(Modifier.height(6.dp))
                    val effectivePhase = when {
                        playbackState == VoicePlaybackState.SPEAKING -> VoicePhase.SPEAKING
                        playbackState == VoicePlaybackState.SYNTHESIZING || aiState is AiTaskState.Loading -> VoicePhase.THINKING
                        else -> voicePhase
                    }
                    val statusLabel = when {
                        callPaused -> "Call paused — tap Resume"
                        effectivePhase == VoicePhase.LISTENING -> "Listening... speak freely"
                        playbackState == VoicePlaybackState.SYNTHESIZING -> "Preparing real ${activeVoice.gender.label} voice..."
                        effectivePhase == VoicePhase.THINKING -> "${activeVoice.displayName} is thinking..."
                        effectivePhase == VoicePhase.SPEAKING -> "${activeVoice.displayName} speaking • tap orb to interrupt"
                        micMuted -> "Mic muted • tap orb or type below"
                        else -> "Tap orb to speak anytime"
                    }

                    LiveCallOrb(
                        voicePhase = effectivePhase,
                        accent = if (selectedGender == VoiceGender.MALE) ElectricBlue else NextraViolet,
                        sizeDp = 154,
                        onClick = ::interruptAndListenNow
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(statusLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (telemetry.lastProviderUsed != "None yet") {
                            Text(
                                telemetry.lastProviderUsed + (telemetry.lastLatencyMs?.let { " • ${it}ms" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = NextraCyan
                            )
                        }
                    }
                    if (!telemetry.fallbackNotice.isNullOrBlank()) {
                        Text(telemetry.fallbackNotice, style = MaterialTheme.typography.labelSmall, color = NextraAmber, textAlign = TextAlign.Center)
                    }
                    if (!telemetry.lastError.isNullOrBlank()) {
                        Text(telemetry.lastError, style = MaterialTheme.typography.labelSmall, color = NextraRose, textAlign = TextAlign.Center)
                    }
                    if (partialSpeech.isNotBlank()) {
                        Text("You: $partialSpeech", style = MaterialTheme.typography.bodySmall, color = NextraEmerald, textAlign = TextAlign.Center)
                    }
                    if (!micError.isNullOrBlank()) {
                        Text(micError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = NextraAmber, textAlign = TextAlign.Center)
                    }

                    Spacer(Modifier.height(8.dp))

                    // Live conversation captions
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(messages.size) { i ->
                            val (who, text) = messages[i]
                            val isUser = who == "USER"
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, (if (isUser) NextraCyan else NextraViolet).copy(alpha = 0.4f)),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                        if (aiState is AiTaskState.Streaming) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, NextraViolet.copy(alpha = 0.6f)),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Text(aiState.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                        if (aiState is AiTaskState.Error) {
                            item {
                                Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    // Optional text input for quiet rooms
                    if (showTypeInput) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = typedText,
                                onValueChange = { typedText = it },
                                placeholder = { Text("Ask anything in Hindi/English...") },
                                modifier = Modifier.weight(1f).testTag("live_call_type_input"),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                            IconButton(
                                onClick = {
                                    val msg = typedText.trim()
                                    if (msg.isNotBlank()) {
                                        typedText = ""
                                        onSendLiveTurn(msg, activeVoice, selectedMode, selectedLanguage.first, selectedLanguage.second, recommendedStyle)
                                    }
                                },
                                enabled = typedText.isNotBlank()
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = NextraCyan)
                            }
                        }
                    }

                    // Quick speakable suggestion strip
                    if (messages.size <= 1) {
                        val quickPrompts = listOf(
                            "Help me solve a study problem",
                            "I'm feeling stuck, let's talk it through",
                            "Help me practice spoken English",
                            "Teach me Python from scratch",
                            "Practice a job interview intro"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                        ) {
                            items(quickPrompts) { p ->
                                OutlinedButton(
                                    onClick = {
                                        onSendLiveTurn(p, activeVoice, selectedMode, selectedLanguage.first, selectedLanguage.second, recommendedStyle)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(p, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }

                    // Call control dock
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (micMuted) NextraAmber.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (micMuted) NextraAmber else MaterialTheme.colorScheme.outline)
                        ) {
                            IconButton(
                                onClick = {
                                    micMuted = !micMuted
                                    if (micMuted) {
                                        stt.stop()
                                        onVoicePhaseChange(VoicePhase.IDLE)
                                    } else {
                                        interruptAndListenNow()
                                    }
                                },
                                modifier = Modifier.size(52.dp).testTag("live_call_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = if (micMuted) "Unmute microphone" else "Mute microphone",
                                    tint = if (micMuted) NextraAmber else NextraCyan
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (callPaused) NextraEmerald.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (callPaused) NextraEmerald else MaterialTheme.colorScheme.outline)
                        ) {
                            IconButton(
                                onClick = {
                                    callPaused = !callPaused
                                    if (callPaused) {
                                        stt.stop()
                                        onInterruptAndStop()
                                    } else if (!micMuted) {
                                        startHandsFreeListening()
                                    }
                                },
                                modifier = Modifier.size(52.dp).testTag("live_call_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (callPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (callPaused) "Resume call" else "Pause call",
                                    tint = if (callPaused) NextraEmerald else NextraViolet
                                )
                            }
                        }
                        val lastAssistantReply = messages.lastOrNull { it.first != "USER" }?.second
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, NextraEmerald.copy(alpha = if (lastAssistantReply != null) 0.7f else 0.3f))
                        ) {
                            IconButton(
                                onClick = {
                                    if (!lastAssistantReply.isNullOrBlank()) {
                                        onReplayText(lastAssistantReply, activeVoice, selectedLanguage.second, recommendedStyle)
                                    }
                                },
                                enabled = !lastAssistantReply.isNullOrBlank(),
                                modifier = Modifier.size(52.dp).testTag("live_call_replay_button")
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = "Replay voice reply", tint = NextraEmerald)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (showTypeInput) NextraCyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (showTypeInput) NextraCyan else MaterialTheme.colorScheme.outline)
                        ) {
                            IconButton(
                                onClick = { showTypeInput = !showTypeInput },
                                modifier = Modifier.size(52.dp).testTag("live_call_keyboard_button")
                            ) {
                                Icon(Icons.Rounded.Keyboard, contentDescription = "Toggle text input", tint = NextraCyan)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = NextraRose
                        ) {
                            IconButton(
                                onClick = ::endCall,
                                modifier = Modifier.size(56.dp).testTag("live_call_end_button")
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = "End live call", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCallOrb(
    voicePhase: VoicePhase,
    accent: Color,
    sizeDp: Int,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "live_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voicePhase) {
                    VoicePhase.SPEAKING -> 650
                    VoicePhase.LISTENING -> 900
                    VoicePhase.THINKING -> 1150
                    VoicePhase.IDLE -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val orbColor = when (voicePhase) {
        VoicePhase.LISTENING -> NextraEmerald
        VoicePhase.SPEAKING -> NextraCyan
        VoicePhase.THINKING -> NextraViolet
        VoicePhase.IDLE -> accent
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clickable(onClick = onClick)
            .testTag("live_call_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension / 2f
            drawCircle(
                color = orbColor.copy(alpha = 0.14f),
                radius = baseR * 0.96f * pulse,
                center = center
            )
            drawCircle(
                color = orbColor.copy(alpha = 0.28f),
                radius = baseR * 0.78f * pulse,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.9f), orbColor, accent.copy(alpha = 0.95f)),
                    center = center,
                    radius = baseR * 0.62f
                ),
                radius = baseR * 0.60f,
                center = center
            )
        }
        Icon(
            imageVector = when (voicePhase) {
                VoicePhase.LISTENING -> Icons.Rounded.Mic
                VoicePhase.SPEAKING -> Icons.Rounded.GraphicEq
                else -> Icons.Rounded.RecordVoiceOver
            },
            contentDescription = "Tap to speak or interrupt",
            tint = Color.White,
            modifier = Modifier.size((sizeDp / 3.4f).dp)
        )
    }
}
