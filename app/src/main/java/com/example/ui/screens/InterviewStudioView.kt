package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Assessment
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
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
import com.example.data.InterviewSessionDoc
import com.example.data.NextraCatalog
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.QuickVoiceSwitcherSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.VoicePlaybackBar
import com.example.ui.components.VoiceSwitcherChip
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.VoicePhase

@Composable
fun InterviewStudioView(
    interviews: List<InterviewSessionDoc>,
    activeInterview: InterviewSessionDoc?,
    liveMessages: List<Pair<String, String>>,
    interviewer: AiCharacter,
    aiState: AiTaskState,
    voicePhase: VoicePhase,
    interviewerVoice: VoiceProfile,
    voiceSettings: VoiceSettings,
    deviceVoices: List<VoiceProfile>,
    playbackState: VoicePlaybackState,
    canResume: Boolean,
    telemetry: VoiceTelemetry,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onVoicePhaseChange: (VoicePhase) -> Unit,
    onInterruptSpeak: () -> Unit,
    onResumeSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    onStartInterview: (
        roleTitle: String,
        category: String,
        type: String,
        difficulty: String,
        durationMinutes: Long,
        consent: Boolean,
        jd: String
    ) -> Unit,
    onSendAnswer: (String) -> Unit,
    onCancelAi: () -> Unit = {},
    onRegenerateLast: () -> Unit = {},
    onFinishEvaluate: () -> Unit,
    onExitInterview: () -> Unit,
    onSpeak: (text: String, localeTag: String, pitch: Float, speed: Float) -> Unit,
    onBuildStudyPlan: (String) -> Unit = {},
    activeSentence: String = "",
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val stt = remember(context) { NextraSttProvider(context) }
    DisposableEffect(Unit) { onDispose { stt.stop() } }

    var roleTitle by remember { mutableStateOf("Android Software Engineer") }
    var category by remember { mutableStateOf(NextraCatalog.interviewCategories.first()) }
    var interviewType by remember { mutableStateOf(NextraCatalog.interviewTypes.first()) }
    var difficulty by remember { mutableStateOf("Intermediate") }
    var jobDescription by remember { mutableStateOf("") }
    var recordingConsent by remember { mutableStateOf(false) }
    var answerInput by remember { mutableStateOf("") }
    var partialAnswer by remember { mutableStateOf("") }
    var micError by remember { mutableStateOf<String?>(null) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var viewedReport by remember { mutableStateOf<InterviewSessionDoc?>(null) }
    var elapsedSeconds by remember(activeInterview?.id) { mutableStateOf(0) }
    var interviewPaused by remember(activeInterview?.id) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val streamingLen = (aiState as? AiTaskState.Streaming)?.text?.length ?: 0
    LaunchedEffect(activeInterview?.id, liveMessages.size, streamingLen, imeVisible) {
        if (activeInterview != null && activeInterview.status == "ACTIVE") {
            val total = liveMessages.size + (if (aiState is AiTaskState.Streaming || aiState is AiTaskState.Loading) 1 else 0)
            if (total > 0) {
                listState.animateScrollToItem((total - 1).coerceAtLeast(0))
            }
        }
    }

    val maleInterviewerVoice = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.MALE && it.id == "gem_m_pro_charon" } }
    val femaleInterviewerVoice = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.FEMALE && it.id == "gem_f_pro_kore" } }

    LaunchedEffect(activeInterview?.id, activeInterview?.status, interviewPaused) {
        while (activeInterview != null && activeInterview.status == "ACTIVE" && !interviewPaused) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }
    val formattedTimer = remember(elapsedSeconds) {
        val m = elapsedSeconds / 60
        val s = elapsedSeconds % 60
        "%02d:%02d".format(m, s)
    }
    val questionCount = remember(liveMessages) { liveMessages.count { it.first != "USER" } }

    fun startMic() {
        micError = null
        partialAnswer = ""
        onStopSpeak()
        stt.startListening(
            localeTag = voiceSettings.languageTag,
            onPartialResult = { partialAnswer = it },
            onFinalResult = { spoken ->
                partialAnswer = ""
                answerInput = if (answerInput.isBlank()) spoken else "$answerInput $spoken"
            },
            onError = { err ->
                partialAnswer = ""
                micError = err
            },
            onListeningChanged = { listening ->
                onVoicePhaseChange(if (listening) VoicePhase.LISTENING else VoicePhase.IDLE)
            }
        )
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startMic()
        else micError = "Microphone permission denied. Type your answer below."
    }

    val reportToShow = viewedReport ?: activeInterview?.takeIf { it.status == "COMPLETED" }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when {
            reportToShow != null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Evaluation Report", style = MaterialTheme.typography.headlineMedium)
                            TextButton(onClick = {
                                viewedReport = null
                                onExitInterview()
                            }) { Text("Done") }
                        }
                    }
                    item {
                        DisclaimerBanner(stringResource(R.string.disclaimer_interview))
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.5f)) {
                            Text(reportToShow.roleTitle, style = MaterialTheme.typography.titleLarge)
                            Text("${reportToShow.interviewType} • ${reportToShow.difficulty}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${reportToShow.estimatedScore}",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = if (reportToShow.estimatedScore >= 75) NextraEmerald else NextraAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("/ 100 Estimated Score", style = MaterialTheme.typography.titleSmall)
                                    Text("Practice benchmark only", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            GradientButton(
                                text = "Export PDF Report",
                                onClick = {
                                    NextraExporter.exportInterviewReportPdf(context, reportToShow)
                                        .onSuccess { file ->
                                            NextraExporter.shareFile(context, file, "application/pdf", "Share Interview Report PDF")
                                        }
                                },
                                testTag = "interview_export_pdf_button",
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White) }
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onBuildStudyPlan(reportToShow.roleTitle) },
                                modifier = Modifier.fillMaxWidth().testTag("interview_build_study_plan_button")
                            ) {
                                Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Build AI Study Plan from Evaluation")
                            }
                        }
                    }
                    if (reportToShow.strengths.isNotEmpty()) {
                        item {
                            BulletCard("Strengths", reportToShow.strengths, NextraEmerald)
                        }
                    }
                    if (reportToShow.weaknesses.isNotEmpty()) {
                        item {
                            BulletCard("Areas to Improve", reportToShow.weaknesses, NextraAmber)
                        }
                    }
                    if (reportToShow.missingPoints.isNotEmpty()) {
                        item {
                            BulletCard("Missing Key Points", reportToShow.missingPoints, NextraRose)
                        }
                    }
                    if (reportToShow.questionFeedback.isNotBlank()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Question-Wise Feedback", style = MaterialTheme.typography.titleSmall, color = NextraCyan)
                                Spacer(Modifier.height(6.dp))
                                Text(reportToShow.questionFeedback, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (reportToShow.improvedAnswers.isNotBlank()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Suggested Stronger Answers", style = MaterialTheme.typography.titleSmall, color = NextraViolet)
                                Spacer(Modifier.height(6.dp))
                                Text(reportToShow.improvedAnswers, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (reportToShow.roadmap.isNotBlank()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Improvement Roadmap", style = MaterialTheme.typography.titleSmall, color = NextraEmerald)
                                Spacer(Modifier.height(6.dp))
                                Text(reportToShow.roadmap, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            activeInterview != null -> {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).padding(horizontal = 16.dp)) {
                    GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(interviewer.avatarKey, interviewer.name, size = 44.dp, voicePhase = voicePhase)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeInterview.roleTitle, style = MaterialTheme.typography.titleMedium)
                                Text("${activeInterview.interviewType} • ${activeInterview.difficulty}", style = MaterialTheme.typography.bodySmall, color = NextraCyan)
                            }
                            TextButton(onClick = onExitInterview) { Text("Leave") }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill("Q$questionCount", NextraViolet)
                            StatusPill(formattedTimer, if (interviewPaused) NextraAmber else NextraEmerald)
                            IconButton(
                                onClick = {
                                    interviewPaused = !interviewPaused
                                    if (interviewPaused) onInterruptSpeak()
                                },
                                modifier = Modifier.testTag("interview_pause_resume_button")
                            ) {
                                Icon(
                                    imageVector = if (interviewPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (interviewPaused) "Resume interview" else "Pause interview",
                                    tint = if (interviewPaused) NextraEmerald else NextraAmber
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            VoiceSwitcherChip(
                                profile = interviewerVoice,
                                onClick = { showVoiceSheet = true },
                                testTag = "interview_voice_switcher"
                            )
                        }
                    }
                    if (playbackState != VoicePlaybackState.IDLE || canResume || !telemetry.lastError.isNullOrBlank()) {
                        VoicePlaybackBar(
                            playbackState = playbackState,
                            voicePhase = voicePhase,
                            activeVoiceName = interviewerVoice.displayName,
                            canResume = canResume,
                            telemetry = telemetry,
                            onInterrupt = onInterruptSpeak,
                            onResume = onResumeSpeak,
                            onStop = onStopSpeak,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    if (pendingVoiceFallback != null || !telemetry.fallbackNotice.isNullOrBlank() || !telemetry.lastError.isNullOrBlank()) {
                        com.example.ui.components.VoiceStatusBanner(
                            telemetry = telemetry,
                            pendingFallback = pendingVoiceFallback,
                            onConfirmDeviceFallback = onConfirmDeviceFallback,
                            onRetryNeural = onRetryVoiceFallback,
                            onDismiss = onDismissVoiceFallback,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(liveMessages.size) { i ->
                            val (who, msg) = liveMessages[i]
                            val isUser = who == "USER"
                            val isLastAi = !isUser && i == liveMessages.indexOfLast { it.first != "USER" }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, if (isUser) NextraCyan.copy(alpha = 0.5f) else NextraViolet.copy(alpha = 0.4f)),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(if (isUser) "You" else interviewer.name, style = MaterialTheme.typography.labelSmall, color = if (isUser) NextraCyan else NextraViolet)
                                        Spacer(Modifier.height(4.dp))
                                        if (!isUser && isLastAi && activeSentence.isNotBlank()) {
                                            com.example.ui.components.SynchronizedSpokenText(
                                                text = msg,
                                                activeSentence = activeSentence,
                                                style = MaterialTheme.typography.bodyMedium,
                                                highlightColor = NextraViolet
                                            )
                                        } else {
                                            Text(msg, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        if (!isUser) {
                                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                                if (isLastAi && liveMessages.any { it.first == "USER" } && aiState !is AiTaskState.Loading && aiState !is AiTaskState.Streaming) {
                                                    IconButton(onClick = onRegenerateLast, modifier = Modifier.testTag("interview_regenerate_button")) {
                                                        Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate question", tint = NextraViolet, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                IconButton(onClick = { onSpeak(msg, voiceSettings.languageTag, voiceSettings.pitch, voiceSettings.speed) }) {
                                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Replay question aloud", tint = NextraCyan, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (aiState is AiTaskState.Streaming) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        com.example.ui.components.SynchronizedSpokenText(
                                            text = aiState.text,
                                            activeSentence = activeSentence,
                                            style = MaterialTheme.typography.bodyMedium,
                                            highlightColor = NextraViolet
                                        )
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(onClick = onCancelAi) { Text("Stop", color = NextraRose) }
                                        }
                                    }
                                }
                            }
                        }
                        if (aiState is AiTaskState.Loading) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${interviewer.name} is preparing the next step...", style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = onCancelAi) { Text("Stop", color = NextraRose) }
                                }
                            }
                        }
                        if (aiState is AiTaskState.Error) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    if (liveMessages.any { it.first == "USER" }) {
                                        TextButton(onClick = onRegenerateLast) { Text("Retry", color = NextraCyan) }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onFinishEvaluate,
                        enabled = liveMessages.isNotEmpty() && aiState !is AiTaskState.Loading,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("interview_finish_eval_button")
                    ) {
                        Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Finish & Generate AI Evaluation")
                    }

                    if (partialAnswer.isNotBlank()) {
                        Text("Hearing: $partialAnswer", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                    }
                    if (micError != null) {
                        Text(micError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (voicePhase == VoicePhase.LISTENING) {
                                    stt.stop()
                                    partialAnswer = ""
                                    onVoicePhaseChange(VoicePhase.IDLE)
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startMic() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("interview_mic_button")
                        ) {
                            Icon(
                                imageVector = if (voicePhase == VoicePhase.LISTENING) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = "Speak answer",
                                tint = if (voicePhase == VoicePhase.LISTENING) MaterialTheme.colorScheme.error else NextraCyan
                            )
                        }
                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = { answerInput = it },
                            placeholder = { Text("Speak or type your answer...") },
                            modifier = Modifier.weight(1f).testTag("interview_answer_field"),
                            shape = RoundedCornerShape(16.dp),
                            maxLines = 4
                        )
                        val busy = aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming
                        IconButton(
                            onClick = {
                                if (busy) {
                                    onCancelAi()
                                    onStopSpeak()
                                } else {
                                    val text = answerInput.trim()
                                    if (text.isNotBlank()) {
                                        answerInput = ""
                                        onSendAnswer(text)
                                    }
                                }
                            },
                            enabled = busy || answerInput.isNotBlank(),
                            modifier = Modifier.testTag("interview_send_answer_button")
                        ) {
                            Icon(
                                imageVector = if (busy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (busy) "Stop generation" else "Submit answer",
                                tint = if (busy) NextraRose else NextraCyan
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { DisclaimerBanner(stringResource(R.string.disclaimer_interview)) }
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth().testTag("interview_human_setup_card"),
                            borderColor = NextraAmber.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = "Live Human Interview status",
                                    tint = NextraAmber,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Live Human Interview",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        StatusPill("Setup Needed", NextraAmber)
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "Real-time human interviewer calling and slot booking require a dedicated WebRTC signaling & scheduling backend. Use the live voice Mock Interview below for instant realistic practice.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CharacterAvatar(interviewer.avatarKey, interviewer.name, size = 48.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Mock Interview with ${interviewer.name}", style = MaterialTheme.typography.titleLarge)
                                    Text(interviewer.personality, style = MaterialTheme.typography.bodySmall, color = NextraViolet)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            VoiceSwitcherChip(
                                profile = interviewerVoice,
                                onClick = { showVoiceSheet = true },
                                testTag = "interview_setup_voice_switcher"
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = interviewerVoice.gender == VoiceGender.MALE,
                                    onClick = { onUpdateVoiceSettings(voiceSettings.copy(interviewerVoiceId = maleInterviewerVoice.id)) },
                                    label = { Text("Male Voice") }
                                )
                                FilterChip(
                                    selected = interviewerVoice.gender == VoiceGender.FEMALE,
                                    onClick = { onUpdateVoiceSettings(voiceSettings.copy(interviewerVoiceId = femaleInterviewerVoice.id)) },
                                    label = { Text("Female Voice") }
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = roleTitle,
                                onValueChange = { roleTitle = it },
                                label = { Text("Target Job Role") },
                                modifier = Modifier.fillMaxWidth().testTag("interview_role_field"),
                                singleLine = true
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("Field / Category", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(NextraCatalog.interviewCategories) { c ->
                                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Interview Type", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(NextraCatalog.interviewTypes) { t ->
                                    FilterChip(selected = interviewType == t, onClick = { interviewType = t }, label = { Text(t) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Difficulty", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(NextraCatalog.difficulties) { d ->
                                    FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = jobDescription,
                                onValueChange = { jobDescription = it },
                                label = { Text("Optional Job Description context") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = recordingConsent, onCheckedChange = { recordingConsent = it })
                                Text(
                                    "I consent to saving this session's transcript in my private account for evaluation.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            val starting = aiState is AiTaskState.Loading
                            GradientButton(
                                text = if (starting) "Starting Interview..." else "Start Mock Interview",
                                onClick = {
                                    onStartInterview(roleTitle, category, interviewType, difficulty, 15L, recordingConsent, jobDescription)
                                },
                                enabled = !starting,
                                testTag = "interview_start_button",
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    if (starting) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    else Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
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
                                    Text(
                                        aiState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            if (aiState is AiTaskState.Streaming) {
                                Spacer(Modifier.height(8.dp))
                                Text(aiState.text, style = MaterialTheme.typography.bodySmall, color = NextraCyan)
                            }
                        }
                    }

                    if (interviews.isNotEmpty()) {
                        item { Text("Past Practice Interviews", style = MaterialTheme.typography.titleMedium) }
                        items(interviews, key = { it.id }) { session ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { if (session.status == "COMPLETED") viewedReport = session }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(session.roleTitle, style = MaterialTheme.typography.titleMedium)
                                        Text("${session.interviewType} • ${session.difficulty}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        label = if (session.status == "COMPLETED") "Est. ${session.estimatedScore}%" else "Active",
                                        color = if (session.status == "COMPLETED") NextraEmerald else NextraAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVoiceSheet) {
        QuickVoiceSwitcherSheet(
            slot = VoiceModuleSlot.INTERVIEWER,
            voiceSettings = voiceSettings,
            deviceVoices = deviceVoices,
            onDismiss = { showVoiceSheet = false },
            onSelectVoice = { profile ->
                onUpdateVoiceSettings(voiceSettings.copy(interviewerVoiceId = profile.id))
            },
            onPreviewVoice = onPreviewVoice,
            onChangeStyle = { style: SpeakingStyle ->
                onUpdateVoiceSettings(voiceSettings.copy(style = style))
            }
        )
    }
}

@Composable
private fun BulletCard(title: String, items: List<String>, color: Color) {
    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = color.copy(alpha = 0.4f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = color)
        Spacer(Modifier.height(6.dp))
        items.forEach {
            Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}
