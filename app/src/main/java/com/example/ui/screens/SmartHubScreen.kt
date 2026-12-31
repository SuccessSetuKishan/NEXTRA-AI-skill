package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GeneratedExamQuestion
import com.example.data.NextraCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState

/**
 * Unified Smart Learning & Problem-Solving Hub:
 * 0 = Problem Solver (Text + Multimodal Photo Picker Vision)
 * 1 = Coding Academy (13 languages, safe educational mentoring)
 * 2 = Exam & Test Center (Real generated MCQs, auto-scoring, weak-topic report)
 * 3 = Research & Notes Center (Summarize, Study Notes, Fact-Check guidance)
 */
@Composable
fun SmartHubScreen(
    initialTab: Int = 0,
    explanationLanguage: String,
    problemState: AiTaskState,
    codingState: AiTaskState,
    examState: AiTaskState,
    examQuestions: List<GeneratedExamQuestion>,
    researchState: AiTaskState,
    onSolveText: (subject: String, question: String, explainLang: String) -> Unit,
    onSolveImage: (bitmap: Bitmap, question: String, explainLang: String) -> Unit,
    onRunCoding: (language: String, mode: String, input: String, explainLang: String) -> Unit,
    onGenerateExam: (category: String, difficulty: String, explainLang: String, count: Int) -> Unit,
    onRunResearch: (mode: String, input: String, explainLang: String) -> Unit,
    onSaveToDocs: (docType: String, title: String, content: String) -> Unit,
    onSpeak: (text: String) -> Unit,
    onBack: () -> Unit,
    voiceTelemetry: com.example.core.voice.VoiceTelemetry = com.example.core.voice.VoiceTelemetry(),
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {},
    savedCodes: List<com.example.data.SavedCodeItem> = emptyList(),
    codeFeedbackText: String = "",
    codeFeedbackLoading: Boolean = false,
    onSavePracticeCode: (String, String, String, String, String, String, Int, Int, String, String, String, Boolean, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onRenameSavedCode: (String, String) -> Unit = { _, _ -> },
    onDeleteSavedCode: (String) -> Unit = {},
    onRequestCodeFeedback: (com.example.data.CodingExercise, String, String, String) -> Unit = { _, _, _, _ -> },
    onRecordCodingAttempt: (com.example.data.CodingExercise, Boolean, Int) -> Unit = { _, _, _ -> },
    activeSentence: String = "",
    isSpeaking: Boolean = false,
    autoSpeakLive: Boolean = true,
    onToggleAutoSpeakLive: () -> Unit = {},
    onStopSpeak: () -> Unit = {}
) {
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("smart_hub_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("NEXTRA Smart Hub", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Problem Solver • Coding • Mock Exams • Research", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                }
                FilterChip(
                    selected = autoSpeakLive,
                    onClick = onToggleAutoSpeakLive,
                    label = { Text(if (autoSpeakLive) "Live Voice" else "Muted") }
                )
                if (isSpeaking) {
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = onStopSpeak) {
                        Text("Stop", color = NextraRose)
                    }
                }
            }
            if (pendingVoiceFallback != null || !voiceTelemetry.lastError.isNullOrBlank() || !voiceTelemetry.fallbackNotice.isNullOrBlank()) {
                com.example.ui.components.VoiceStatusBanner(
                    telemetry = voiceTelemetry,
                    pendingFallback = pendingVoiceFallback,
                    onConfirmDeviceFallback = onConfirmDeviceFallback,
                    onRetryNeural = onRetryVoiceFallback,
                    onDismiss = onDismissVoiceFallback,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Solver", maxLines = 1) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Coding", maxLines = 1) })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Exams", maxLines = 1) })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("Research", maxLines = 1) })
            }

            when (activeTab) {
                0 -> ProblemSolverTab(explanationLanguage, problemState, onSolveText, onSolveImage, onSaveToDocs, onSpeak, activeSentence, isSpeaking, onStopSpeak)
                1 -> CodingAcademyTab(
                    explainLang = explanationLanguage,
                    state = codingState,
                    onRunCoding = onRunCoding,
                    onSaveToDocs = onSaveToDocs,
                    onSpeak = onSpeak,
                    activeSentence = activeSentence,
                    isSpeaking = isSpeaking,
                    onStopSpeak = onStopSpeak,
                    savedCodes = savedCodes,
                    codeFeedbackText = codeFeedbackText,
                    codeFeedbackLoading = codeFeedbackLoading,
                    onSavePracticeCode = onSavePracticeCode,
                    onRenameSavedCode = onRenameSavedCode,
                    onDeleteSavedCode = onDeleteSavedCode,
                    onRequestCodeFeedback = onRequestCodeFeedback,
                    onRecordCodingAttempt = onRecordCodingAttempt
                )
                2 -> ExamCenterTab(explanationLanguage, examState, examQuestions, onGenerateExam, onSaveToDocs)
                else -> ResearchCenterTab(explanationLanguage, researchState, onRunResearch, onSaveToDocs, onSpeak, activeSentence, isSpeaking, onStopSpeak)
            }
        }
    }
}

@Composable
private fun ProblemSolverTab(
    explainLang: String,
    state: AiTaskState,
    onSolveText: (String, String, String) -> Unit,
    onSolveImage: (Bitmap, String, String) -> Unit,
    onSaveToDocs: (String, String, String) -> Unit,
    onSpeak: (String) -> Unit,
    activeSentence: String,
    isSpeaking: Boolean,
    onStopSpeak: () -> Unit
) {
    val context = LocalContext.current
    var subject by remember { mutableStateOf(NextraCatalog.universalSubjects.first()) }
    var question by remember { mutableStateOf("") }
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }?.let { bmp ->
                    val maxDim = 1024
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height).coerceAtLeast(1))
                    pickedBitmap = if (scale < 1f) {
                        Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true)
                    } else bmp
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("All-in-One Problem Solver", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Type any question OR attach a photo (math, science, code error, notes, daily-life problem) for step-by-step solutions in $explainLang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NextraCatalog.universalSubjects) { subj ->
                        FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Describe your problem or question") },
                    placeholder = { Text("e.g. Solve 2x + 5 = 17 / Fix my career confusion / Explain gravity simply") },
                    modifier = Modifier.fillMaxWidth().testTag("solver_input"),
                    minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                pickedBitmap?.let { bmp ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached problem photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                        )
                        IconButton(
                            onClick = { pickedBitmap = null },
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("solver_photo_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedBitmap == null) "Photo" else "Change")
                    }
                    val loading = state is AiTaskState.Loading
                    GradientButton(
                        text = if (loading) "Solving..." else "Solve Step by Step",
                        onClick = {
                            val bmp = pickedBitmap
                            if (bmp != null) onSolveImage(bmp, question, explainLang)
                            else onSolveText(subject, question, explainLang)
                        },
                        enabled = !loading && (question.isNotBlank() || pickedBitmap != null),
                        testTag = "solver_submit_button",
                        modifier = Modifier.weight(1f),
                        leadingIcon = {
                            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    )
                }
            }
        }
        item {
            AiOutputCard(
                title = "Solution",
                state = state,
                accent = NextraEmerald,
                onSpeak = onSpeak,
                onSave = { content -> onSaveToDocs("Problem Solution", "$subject Solution", content) },
                onRetry = {
                    val bmp = pickedBitmap
                    if (bmp != null) onSolveImage(bmp, question, explainLang)
                    else onSolveText(subject, question, explainLang)
                },
                activeSentence = activeSentence,
                isSpeaking = isSpeaking,
                onStopSpeak = onStopSpeak
            )
        }
    }
}

@Composable
private fun CodingAcademyTab(
    explainLang: String,
    state: AiTaskState,
    onRunCoding: (String, String, String, String) -> Unit,
    onSaveToDocs: (String, String, String) -> Unit,
    onSpeak: (String) -> Unit,
    activeSentence: String,
    isSpeaking: Boolean,
    onStopSpeak: () -> Unit,
    savedCodes: List<com.example.data.SavedCodeItem>,
    codeFeedbackText: String,
    codeFeedbackLoading: Boolean,
    onSavePracticeCode: (String, String, String, String, String, String, Int, Int, String, String, String, Boolean, String) -> Unit,
    onRenameSavedCode: (String, String) -> Unit,
    onDeleteSavedCode: (String) -> Unit,
    onRequestCodeFeedback: (com.example.data.CodingExercise, String, String, String) -> Unit,
    onRecordCodingAttempt: (com.example.data.CodingExercise, Boolean, Int) -> Unit
) {
    var language by remember { mutableStateOf(NextraCatalog.codingLanguages.first()) }
    var mode by remember { mutableStateOf("Interactive Lesson") }
    var input by remember { mutableStateOf("") }
    val modes = listOf("Interactive Lesson", "Explain Code", "Debug & Fix", "Coding Challenge", "Interview Questions")
    val quickTopics = listOf("Basics & Hello World", "Variables & Data Types", "Loops & Conditions", "Functions", "OOP Concepts", "Arrays & Lists", "Error Handling", "Mini Project")

    val responseText = when (state) {
        is AiTaskState.Success -> state.text
        else -> ""
    }
    val detectedExercise = remember(responseText, language) {
        if (responseText.isNotBlank()) com.example.data.CodingEditorUtils.detectExerciseFromText(responseText, language)
        else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Programming Language Academy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Pick any language and topic for step-by-step teaching, clean code examples, and an interactive editor right below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text("1. Choose Language", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NextraCatalog.codingLanguages) { lang ->
                        FilterChip(selected = language == lang, onClick = { language = lang }, label = { Text(lang) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("2. Choose Mode", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(modes) { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("3. Quick Lesson Topics (Tap to teach instantly)", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickTopics) { topic ->
                        FilterChip(
                            selected = input == topic,
                            onClick = {
                                input = topic
                                onRunCoding(language, mode, topic, explainLang)
                            },
                            label = { Text(topic) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Custom topic, code snippet, or error") },
                    placeholder = { Text("e.g. Loops in Python / Fix NullPointerException in Kotlin") },
                    modifier = Modifier.fillMaxWidth().testTag("coding_input"),
                    minLines = 3
                )
                Spacer(Modifier.height(10.dp))
                val loading = state is AiTaskState.Loading
                GradientButton(
                    text = if (loading) "Preparing $language lesson..." else "Teach $language ($mode)",
                    onClick = { onRunCoding(language, mode, input, explainLang) },
                    enabled = !loading,
                    testTag = "coding_submit_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            AiOutputCard(
                title = "$language • $mode",
                state = state,
                accent = NextraViolet,
                onSpeak = onSpeak,
                onSave = { content -> onSaveToDocs("Coding Notes", "$language - $mode", content) },
                onRetry = { onRunCoding(language, mode, input, explainLang) },
                activeSentence = activeSentence,
                isSpeaking = isSpeaking,
                onStopSpeak = onStopSpeak
            )
        }
        if (detectedExercise != null) {
            item(key = "coding_practice_${detectedExercise.id}") {
                com.example.ui.components.InteractiveCodingEditorCard(
                    exercise = detectedExercise,
                    existingSavedItem = savedCodes.firstOrNull { it.linkedQuestionId == detectedExercise.id },
                    aiFeedbackText = codeFeedbackText,
                    aiFeedbackLoading = codeFeedbackLoading,
                    onSaveCode = onSavePracticeCode,
                    onRenameSaved = onRenameSavedCode,
                    onDeleteSaved = onDeleteSavedCode,
                    onRequestAiFeedback = onRequestCodeFeedback,
                    onRecordAttempt = onRecordCodingAttempt
                )
            }
        }
    }
}

@Composable
private fun ExamCenterTab(
    explainLang: String,
    state: AiTaskState,
    questions: List<GeneratedExamQuestion>,
    onGenerateExam: (String, String, String, Int) -> Unit,
    onSaveToDocs: (String, String, String) -> Unit
) {
    var category by remember { mutableStateOf(NextraCatalog.examCategories.first()) }
    var difficulty by remember { mutableStateOf("Intermediate") }
    var submitted by remember(questions) { mutableStateOf(false) }
    val selections = remember(questions) { mutableStateMapOf<Int, Int>() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraAmber.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = NextraAmber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Test & Examination Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Generate real 5-question MCQ mock tests with automatic scoring, explanations, and weak-topic analysis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NextraCatalog.examCategories) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Beginner", "Intermediate", "Advanced").forEach { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                val loading = state is AiTaskState.Loading
                GradientButton(
                    text = if (loading) "Generating Exam..." else "Generate 5-Question Mock Test",
                    onClick = { onGenerateExam(category, difficulty, explainLang, 5) },
                    enabled = !loading,
                    testTag = "exam_generate_button",
                    modifier = Modifier.fillMaxWidth()
                )
                if (state is AiTaskState.Error) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (questions.isNotEmpty()) {
            questions.forEachIndexed { idx, q ->
                item(key = "exam_q_$idx") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Q${idx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(q.topicTag, NextraCyan)
                        }
                        Spacer(Modifier.height(8.dp))
                        q.options.forEachIndexed { optIdx, opt ->
                            val picked = selections[idx] == optIdx
                            val isCorrect = optIdx == q.answerIndex
                            val border = when {
                                !submitted && picked -> NextraCyan
                                submitted && isCorrect -> NextraEmerald
                                submitted && picked && !isCorrect -> NextraRose
                                else -> MaterialTheme.colorScheme.outline
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (picked || (submitted && isCorrect)) border.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable(enabled = !submitted) { selections[idx] = optIdx }
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(opt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    if (submitted && isCorrect) Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = NextraEmerald, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (submitted) {
                            Spacer(Modifier.height(6.dp))
                            Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = NextraCyan)
                        }
                    }
                }
            }
            item {
                if (!submitted) {
                    GradientButton(
                        text = "Submit & Grade Test",
                        onClick = { submitted = true },
                        enabled = selections.size == questions.size,
                        testTag = "exam_submit_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val correct = questions.indices.count { selections[it] == questions[it].answerIndex }
                    val weakTopics = questions.indices
                        .filter { selections[it] != questions[it].answerIndex }
                        .map { questions[it].topicTag }
                        .distinct()
                    val pct = (correct * 100) / questions.size.coerceAtLeast(1)
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = (if (pct >= 60) NextraEmerald else NextraAmber).copy(alpha = 0.6f)) {
                        Text("Score: $correct / ${questions.size} ($pct%)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (pct >= 60) NextraEmerald else NextraAmber)
                        Text(
                            if (weakTopics.isEmpty()) "Perfect score! No weak topics detected."
                            else "Weak topics to revise: ${weakTopics.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val report = buildString {
                                    appendLine("Category: $category ($difficulty)")
                                    appendLine("Score: $correct/${questions.size} ($pct%)")
                                    appendLine("Weak topics: ${weakTopics.ifEmpty { listOf("None") }.joinToString(", ")}")
                                    questions.forEachIndexed { i, q ->
                                        appendLine("\nQ${i + 1}: ${q.question}")
                                        appendLine("Correct: ${q.options.getOrNull(q.answerIndex).orEmpty()}")
                                        appendLine("Explanation: ${q.explanation}")
                                    }
                                }
                                onSaveToDocs("Test Report", "$category Test ($pct%)", report)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Report to Cloud Docs")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResearchCenterTab(
    explainLang: String,
    state: AiTaskState,
    onRunResearch: (String, String, String) -> Unit,
    onSaveToDocs: (String, String, String) -> Unit,
    onSpeak: (String) -> Unit,
    activeSentence: String,
    isSpeaking: Boolean,
    onStopSpeak: () -> Unit
) {
    var mode by remember { mutableStateOf("Study Notes") }
    var input by remember { mutableStateOf("") }
    val modes = listOf("Study Notes", "Summarize Text", "Topic Research", "Fact-Check Guidance", "Presentation Outline")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = NextraEmerald, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Research & Knowledge Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Paste notes/articles or enter any topic for clean summaries, revision notes, outlines, and fact-check guidance. Time-sensitive claims should always be verified with live web sources.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(modes) { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Enter topic or paste text/notes") },
                    modifier = Modifier.fillMaxWidth().testTag("research_input"),
                    minLines = 4
                )
                Spacer(Modifier.height(10.dp))
                val loading = state is AiTaskState.Loading
                GradientButton(
                    text = if (loading) "Generating..." else "Run $mode",
                    onClick = { onRunResearch(mode, input, explainLang) },
                    enabled = !loading && input.isNotBlank(),
                    testTag = "research_submit_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            AiOutputCard(
                title = mode,
                state = state,
                accent = NextraCyan,
                onSpeak = onSpeak,
                onSave = { content -> onSaveToDocs("Research Notes", "$mode Notes", content) },
                onRetry = { onRunResearch(mode, input, explainLang) },
                activeSentence = activeSentence,
                isSpeaking = isSpeaking,
                onStopSpeak = onStopSpeak
            )
        }
    }
}

@Composable
private fun AiOutputCard(
    title: String,
    state: AiTaskState,
    accent: Color,
    onSpeak: (String) -> Unit,
    onSave: (String) -> Unit,
    onRetry: (() -> Unit)? = null,
    activeSentence: String = "",
    isSpeaking: Boolean = false,
    onStopSpeak: () -> Unit = {}
) {
    when (state) {
        is AiTaskState.Idle -> Unit
        is AiTaskState.Loading -> GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Preparing $title...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        is AiTaskState.Streaming -> GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.6f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
                if (isSpeaking) {
                    TextButton(onClick = onStopSpeak) { Text("Stop", color = NextraRose) }
                }
            }
            Spacer(Modifier.height(6.dp))
            com.example.ui.components.SynchronizedSpokenText(
                text = state.text,
                activeSentence = activeSentence,
                style = MaterialTheme.typography.bodyMedium,
                highlightColor = accent
            )
        }
        is AiTaskState.Success -> GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.6f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSpeaking) {
                        TextButton(onClick = onStopSpeak) { Text("Stop", color = NextraRose) }
                    }
                    IconButton(onClick = { onSpeak(state.text) }) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Listen", tint = NextraCyan)
                    }
                    IconButton(onClick = { onSave(state.text) }) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save to Docs", tint = NextraEmerald)
                    }
                }
            }
            com.example.ui.components.SynchronizedSpokenText(
                text = state.text,
                activeSentence = activeSentence,
                style = MaterialTheme.typography.bodyMedium,
                highlightColor = accent
            )
        }
        is AiTaskState.Error -> Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (onRetry != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onRetry) {
                        Text("Retry")
                    }
                }
            }
        }
    }
}
