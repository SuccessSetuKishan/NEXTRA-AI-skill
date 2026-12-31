package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceCatalog
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoiceModuleSlot
import com.example.core.voice.VoicePlaybackState
import com.example.core.voice.VoiceProfile
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceTelemetry
import com.example.data.AiCharacter
import com.example.data.LanguageLesson
import com.example.data.NextraCatalog
import com.example.data.UserProfile
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.QuickVoiceSwitcherSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VoicePlaybackBar
import com.example.ui.components.VoiceSwitcherChip
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.VoicePhase

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AcademyScreen(
    profile: UserProfile?,
    lessons: List<LanguageLesson>,
    activeTeacher: AiCharacter,
    aiState: AiTaskState,
    teacherVoice: VoiceProfile,
    voiceSettings: VoiceSettings,
    deviceVoices: List<VoiceProfile>,
    playbackState: VoicePlaybackState,
    voicePhase: VoicePhase,
    canResume: Boolean,
    telemetry: VoiceTelemetry,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onInterruptVoice: () -> Unit,
    onResumeVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onGenerateLesson: (targetLang: String, explainLang: String, cefr: String, topic: String, onCreated: (LanguageLesson) -> Unit) -> Unit,
    onCompleteLesson: (lessonId: String, correct: Boolean) -> Unit,
    onExplainSimpler: (LanguageLesson) -> Unit,
    onSpeak: (text: String, localeTag: String, pitch: Float, speed: Float) -> Unit,
    onSavePreferences: (targetLang: String, explainLang: String, cefr: String) -> Unit,
    doubtAiState: AiTaskState = AiTaskState.Idle,
    onAskDoubt: (subject: String, question: String, explainLang: String) -> Unit = { _, _, _ -> },
    activeSentence: String = "",
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {}
) {
    var targetLang by remember(profile?.targetLanguage) { mutableStateOf(profile?.targetLanguage ?: "English") }
    var explainLang by remember(profile?.explanationLanguage) { mutableStateOf(profile?.explanationLanguage ?: "Hindi") }
    var cefrLevel by remember(profile?.cefrLevel) { mutableStateOf(profile?.cefrLevel ?: "A1") }
    var selectedTopic by remember { mutableStateOf(NextraCatalog.lessonTopics.first()) }
    var selectedModule by remember { mutableStateOf(NextraCatalog.learningModules.first()) }
    var localLatestLesson by remember { mutableStateOf<LanguageLesson?>(null) }
    var activeLesson by remember(lessons, localLatestLesson) { mutableStateOf(localLatestLesson ?: lessons.firstOrNull()) }
    var selectedOption by remember(activeLesson?.id) { mutableStateOf<Int?>(null) }
    var doubtSubject by remember { mutableStateOf(NextraCatalog.universalSubjects.first()) }
    var doubtInput by remember { mutableStateOf("") }
    var showVoiceSheet by remember { mutableStateOf(false) }

    val maleTeacherVoice = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.MALE && it.id == "gem_m_indian_arjun" } }
    val femaleTeacherVoice = remember { VoiceCatalog.geminiVoices.first { it.gender == VoiceGender.FEMALE && it.id == "gem_f_hindi_ananya" } }

    val capability = remember(targetLang) {
        NextraCatalog.supportedLanguages.firstOrNull { it.name == targetLang }
            ?: NextraCatalog.supportedLanguages.first()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Language Academy",
                    subtitle = "Zero-judgment tutoring from A1 Beginner to C2 Expert",
                    trailing = {
                        CharacterAvatar(
                            avatarKey = activeTeacher.avatarKey,
                            name = activeTeacher.name,
                            size = 44.dp,
                            voicePhase = voicePhase
                        )
                    }
                )
            }
            if (pendingVoiceFallback != null || !telemetry.lastError.isNullOrBlank() || !telemetry.fallbackNotice.isNullOrBlank()) {
                item {
                    com.example.ui.components.VoiceStatusBanner(
                        telemetry = telemetry,
                        pendingFallback = pendingVoiceFallback,
                        onConfirmDeviceFallback = onConfirmDeviceFallback,
                        onRetryNeural = onRetryVoiceFallback,
                        onDismiss = onDismissVoiceFallback
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceSwitcherChip(
                            profile = teacherVoice,
                            onClick = { showVoiceSheet = true },
                            testTag = "academy_voice_switcher"
                        )
                        StatusPill(voiceSettings.style.label, NextraViolet)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = teacherVoice.gender == VoiceGender.MALE,
                            onClick = { onUpdateVoiceSettings(voiceSettings.copy(teacherVoiceId = maleTeacherVoice.id)) },
                            label = { Text("Male Teacher") }
                        )
                        FilterChip(
                            selected = teacherVoice.gender == VoiceGender.FEMALE,
                            onClick = { onUpdateVoiceSettings(voiceSettings.copy(teacherVoiceId = femaleTeacherVoice.id)) },
                            label = { Text("Female Teacher") }
                        )
                    }
                }
            }

            if (playbackState != VoicePlaybackState.IDLE || canResume || !telemetry.lastError.isNullOrBlank()) {
                item {
                    VoicePlaybackBar(
                        playbackState = playbackState,
                        voicePhase = voicePhase,
                        activeVoiceName = teacherVoice.displayName,
                        canResume = canResume,
                        telemetry = telemetry,
                        onInterrupt = onInterruptVoice,
                        onResume = onResumeVoice,
                        onStop = onStopVoice
                    )
                }
            }

            // Language & Capability Registry
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("I want to learn", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NextraCatalog.supportedLanguages) { lang ->
                            FilterChip(
                                selected = targetLang == lang.name,
                                onClick = {
                                    targetLang = lang.name
                                    onSavePreferences(targetLang, explainLang, cefrLevel)
                                },
                                label = { Text("${lang.name} (${lang.nativeLabel})") }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("Text ✓", NextraEmerald)
                        StatusPill("Translation ✓", NextraEmerald)
                        StatusPill(if (capability.supportsTts) "TTS Speech ✓" else "Voice Limited", if (capability.supportsTts) NextraCyan else NextraRose)
                        StatusPill(if (capability.supportsSpeechInput) "Voice Input ✓" else "Mic Limited", if (capability.supportsSpeechInput) NextraViolet else NextraRose)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${NextraCatalog.supportedLanguages.size} Indian & Global languages • ${capability.capabilityNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(14.dp))
                    Text("Explain lessons in", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NextraCatalog.explanationLanguages) { lang ->
                            FilterChip(
                                selected = explainLang == lang,
                                onClick = {
                                    explainLang = lang
                                    onSavePreferences(targetLang, explainLang, cefrLevel)
                                },
                                label = { Text(lang) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Level: $cefrLevel — ${NextraCatalog.cefrDescription(cefrLevel)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NextraCatalog.cefrLevels) { level ->
                            FilterChip(
                                selected = cefrLevel == level,
                                onClick = {
                                    cefrLevel = level
                                    onSavePreferences(targetLang, explainLang, cefrLevel)
                                },
                                label = { Text(level) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Learning Module", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NextraCatalog.learningModules) { mod ->
                            FilterChip(
                                selected = selectedModule == mod,
                                onClick = { selectedModule = mod },
                                label = { Text(mod) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Lesson Topic", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NextraCatalog.lessonTopics) { topic ->
                            FilterChip(
                                selected = selectedTopic == topic,
                                onClick = { selectedTopic = topic },
                                label = { Text(topic) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    val loading = aiState is AiTaskState.Loading
                    GradientButton(
                        text = if (loading) "Creating your lesson..." else "Generate Interactive Lesson",
                        onClick = {
                            onGenerateLesson(targetLang, explainLang, cefrLevel, "$selectedModule — $selectedTopic") { created ->
                                localLatestLesson = created
                                activeLesson = created
                                selectedOption = null
                            }
                        },
                        enabled = !loading,
                        testTag = "academy_generate_lesson_button",
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    )
                }
            }

            // Universal AI Teacher (Sab Kuch Sikho)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Universal AI Teacher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Sab kuch sikho — English, Hindi, Coding, Maths, Science, UPSC/SSC/Banking GK, Interviews, Business ya koi bhi sawal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill("All Subjects", NextraViolet)
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NextraCatalog.universalSubjects) { subj ->
                            FilterChip(
                                selected = doubtSubject == subj,
                                onClick = { doubtSubject = subj },
                                label = { Text(subj) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = doubtInput,
                        onValueChange = { doubtInput = it },
                        label = { Text("Ask anything about $doubtSubject") },
                        placeholder = { Text("e.g. Python loops aasaan bhasha mein sikhao / Difference between 'since' and 'for'") },
                        modifier = Modifier.fillMaxWidth().testTag("academy_doubt_input"),
                        maxLines = 3
                    )
                    Spacer(Modifier.height(8.dp))
                    val asking = doubtAiState is AiTaskState.Loading
                    OutlinedButton(
                        onClick = { onAskDoubt(doubtSubject, doubtInput, explainLang) },
                        enabled = doubtInput.isNotBlank() && !asking,
                        modifier = Modifier.fillMaxWidth().testTag("academy_ask_doubt_button")
                    ) {
                        if (asking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (asking) "Teaching..." else "Ask ${activeTeacher.name}")
                    }
                    when (doubtAiState) {
                        is AiTaskState.Streaming -> {
                            Spacer(Modifier.height(8.dp))
                            com.example.ui.components.SynchronizedSpokenText(
                                text = doubtAiState.text,
                                activeSentence = activeSentence,
                                style = MaterialTheme.typography.bodyMedium,
                                highlightColor = NextraCyan
                            )
                        }
                        is AiTaskState.Success -> {
                            Spacer(Modifier.height(8.dp))
                            com.example.ui.components.SynchronizedSpokenText(
                                text = doubtAiState.text,
                                activeSentence = activeSentence,
                                style = MaterialTheme.typography.bodyMedium,
                                highlightColor = NextraCyan
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                IconButton(onClick = { onSpeak(doubtAiState.text, capability.localeTag, voiceSettings.pitch, voiceSettings.speed) }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read answer aloud", tint = NextraCyan)
                                }
                            }
                        }
                        is AiTaskState.Error -> {
                            Spacer(Modifier.height(8.dp))
                            Text(doubtAiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        else -> Unit
                    }
                }
            }

            if (aiState is AiTaskState.Error) {
                item {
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

            if (aiState is AiTaskState.Streaming || (aiState is AiTaskState.Success && aiState.text.length > 60)) {
                val streamText = if (aiState is AiTaskState.Streaming) aiState.text else (aiState as AiTaskState.Success).text
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${activeTeacher.name}'s Extra Simple Explanation", style = MaterialTheme.typography.titleSmall, color = NextraViolet)
                        }
                        Spacer(Modifier.height(8.dp))
                        com.example.ui.components.SynchronizedSpokenText(
                            text = streamText,
                            activeSentence = activeSentence,
                            style = MaterialTheme.typography.bodyMedium,
                            highlightColor = NextraViolet
                        )
                    }
                }
            }

            // Active Lesson Card
            val current = activeLesson
            if (current != null) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("active_lesson_card"),
                        borderColor = NextraCyan.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill("${current.language} • ${current.cefrLevel} • ${current.topic}", NextraCyan)
                            if (current.completed) {
                                StatusPill("Mastered ✓", NextraEmerald)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(current.word, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Meaning (${current.explanationLanguage}): ${current.meaning}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NextraCyan
                                )
                                Text(
                                    "Pronunciation: ${current.pronunciation}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    onSpeak(
                                        current.word,
                                        capability.localeTag,
                                        activeTeacher.voicePitch.toFloat(),
                                        activeTeacher.voiceSpeed.toFloat()
                                    )
                                },
                                modifier = Modifier.testTag("lesson_speak_word_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Listen to pronunciation", tint = NextraCyan)
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Example Sentence", style = MaterialTheme.typography.labelMedium, color = NextraViolet, modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            onSpeak(
                                                current.exampleSentence,
                                                capability.localeTag,
                                                activeTeacher.voicePitch.toFloat(),
                                                activeTeacher.voiceSpeed.toFloat()
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, contentDescription = "Listen to sentence", tint = NextraViolet, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Text(current.exampleSentence, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text(current.exampleMeaning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(current.explanation, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Tip: ${current.gentleTip}", style = MaterialTheme.typography.bodySmall, color = NextraEmerald)

                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { onExplainSimpler(current) },
                            modifier = Modifier.fillMaxWidth().testTag("lesson_explain_simpler_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Re-explain even simpler")
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("Quick Practice Quiz", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(current.quizQuestion, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        current.quizOptions.forEachIndexed { idx, opt ->
                            val isSelected = selectedOption == idx
                            val isCorrect = idx.toLong() == current.quizAnswerIndex
                            val border = when {
                                selectedOption == null -> MaterialTheme.colorScheme.outline
                                isSelected && isCorrect -> NextraEmerald
                                isSelected && !isCorrect -> NextraRose
                                isCorrect -> NextraEmerald.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) border.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        selectedOption = idx
                                        if (!current.completed) {
                                            onCompleteLesson(current.id, isCorrect)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(opt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    if (selectedOption != null && isCorrect) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = NextraEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        if (selectedOption != null) {
                            val right = selectedOption?.toLong() == current.quizAnswerIndex
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (right) "Awesome! You got it right!" else "No worries — learning happens step by step. Tap Listen and try again anytime!",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (right) NextraEmerald else NextraCyan
                            )
                        }
                    }
                }
            } else {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Your First AI Lesson Awaits", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pick your target language, explanation language, and CEFR level above, then tap Generate Interactive Lesson. Aria will teach you word-by-word with pronunciation, examples, and a quiz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Saved Lessons History
            if (lessons.isNotEmpty()) {
                item { SectionHeader("Saved Lessons", "${lessons.size} lessons synced in your cloud academy") }
                items(lessons, key = { it.id }) { item ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            activeLesson = item
                            selectedOption = null
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.word, style = MaterialTheme.typography.titleMedium)
                                Text("${item.meaning} • ${item.language} (${item.cefrLevel})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                label = if (item.completed) "Done" else "Practice",
                                color = if (item.completed) NextraEmerald else NextraCyan
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showVoiceSheet) {
        QuickVoiceSwitcherSheet(
            slot = VoiceModuleSlot.TEACHER,
            voiceSettings = voiceSettings,
            deviceVoices = deviceVoices,
            onDismiss = { showVoiceSheet = false },
            onSelectVoice = { profile ->
                onUpdateVoiceSettings(voiceSettings.copy(teacherVoiceId = profile.id))
            },
            onPreviewVoice = onPreviewVoice,
            onChangeStyle = { style: SpeakingStyle ->
                onUpdateVoiceSettings(voiceSettings.copy(style = style))
            }
        )
    }
}
