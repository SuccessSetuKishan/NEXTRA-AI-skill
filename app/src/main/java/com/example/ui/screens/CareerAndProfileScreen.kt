package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.NextraExporter
import com.example.core.voice.NextraSttProvider
import com.example.data.CareerGoal
import com.example.data.InterviewSessionDoc
import com.example.data.LanguageLesson
import com.example.data.NextraCatalog
import com.example.data.StudioDocument
import com.example.data.UsageLog
import com.example.data.UserProfile
import com.example.ui.components.DeterministicQrCode
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState

@Composable
fun CareerAndProfileScreen(
    initialTab: Int = 0,
    profile: UserProfile?,
    goals: List<CareerGoal>,
    documents: List<StudioDocument>,
    usageLogs: List<UsageLog>,
    careerAiState: AiTaskState,
    documentAiState: AiTaskState,
    themeMode: String,
    reducedMotion: Boolean,
    onThemeChange: (String) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onUpdateProfile: (Map<String, Any?>) -> Unit,
    onGenerateCareerPlan: (bg: String, role: String) -> Unit,
    onSaveGoal: (CareerGoal) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onGenerateDocument: (type: String, title: String, facts: String, onDone: (String) -> Unit) -> Unit,
    onExportAllData: ((String) -> Unit) -> Unit,
    onDeleteAccountData: () -> Unit,
    onSignOut: () -> Unit,
    interviews: List<InterviewSessionDoc> = emptyList(),
    lessons: List<LanguageLesson> = emptyList(),
    studyPlanAiState: AiTaskState = AiTaskState.Idle,
    onGenerateStudyPlan: (String) -> Unit = {},
    graphicsQuality: String = "MEDIUM",
    onGraphicsQualityChange: (String) -> Unit = {},
    diagnosticsState: AiTaskState = AiTaskState.Idle,
    onRunAiDiagnostics: () -> Unit = {},
    onRetrySync: () -> Unit = {},
    deviceVoiceCount: Int = 0,
    ttsReady: Boolean = false,
    memoryEnabled: Boolean = true,
    savedMemories: List<String> = emptyList(),
    onSetMemoryEnabled: (Boolean) -> Unit = {},
    onUpdateMemories: (List<String>) -> Unit = {},
    onSaveRoadmapToDocs: (title: String, content: String) -> Unit = { _, _ -> },
    uiLanguage: String = "English",
    onUiLanguageChange: (String) -> Unit = {},
    connectionDiagnostics: com.example.core.ConnectionDiagnosticsState = com.example.core.ConnectionDiagnosticsState(),
    onRefreshConnectionHealth: () -> Unit = onRunAiDiagnostics,
    onOpenAdminPanel: () -> Unit = {},
    onSpeakRoadmap: (String) -> Unit = {},
    activeSentence: String = "",
    isSpeaking: Boolean = false,
    autoSpeakLive: Boolean = true,
    onToggleAutoSpeakLive: () -> Unit = {},
    onStopSpeak: () -> Unit = {},
    voiceTelemetry: com.example.core.voice.VoiceTelemetry = com.example.core.voice.VoiceTelemetry(),
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {}
) {
    val context = LocalContext.current
    var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
            PrimaryTabRow(
                selectedTabIndex = tab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Coach") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Docs") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Account") })
            }

            when (tab) {
                0 -> CareerCoachTab(
                    goals = goals,
                    interviews = interviews,
                    lessons = lessons,
                    aiState = careerAiState,
                    studyPlanAiState = studyPlanAiState,
                    onGeneratePlan = onGenerateCareerPlan,
                    onGenerateStudyPlan = onGenerateStudyPlan,
                    onSaveGoal = onSaveGoal,
                    onDeleteGoal = onDeleteGoal,
                    onSaveRoadmapToDocs = onSaveRoadmapToDocs,
                    onSpeakRoadmap = onSpeakRoadmap,
                    activeSentence = activeSentence,
                    isSpeaking = isSpeaking,
                    autoSpeakLive = autoSpeakLive,
                    onToggleAutoSpeakLive = onToggleAutoSpeakLive,
                    onStopSpeak = onStopSpeak,
                    voiceTelemetry = voiceTelemetry,
                    pendingVoiceFallback = pendingVoiceFallback,
                    onRetryVoiceFallback = onRetryVoiceFallback,
                    onConfirmDeviceFallback = onConfirmDeviceFallback,
                    onDismissVoiceFallback = onDismissVoiceFallback
                )

                1 -> DocumentStudioTab(
                    documents = documents,
                    aiState = documentAiState,
                    onGenerate = onGenerateDocument
                )

                else -> AccountAndPortfolioTab(
                    profile = profile,
                    usageLogs = usageLogs,
                    themeMode = themeMode,
                    reducedMotion = reducedMotion,
                    graphicsQuality = graphicsQuality,
                    diagnosticsState = diagnosticsState,
                    deviceVoiceCount = deviceVoiceCount,
                    ttsReady = ttsReady,
                    onThemeChange = onThemeChange,
                    onReducedMotionChange = onReducedMotionChange,
                    onGraphicsQualityChange = onGraphicsQualityChange,
                    onRunAiDiagnostics = onRunAiDiagnostics,
                    onRetrySync = onRetrySync,
                    uiLanguage = uiLanguage,
                    onUiLanguageChange = onUiLanguageChange,
                    connectionDiagnostics = connectionDiagnostics,
                    onRefreshConnectionHealth = onRefreshConnectionHealth,
                    memoryEnabled = memoryEnabled,
                    savedMemories = savedMemories,
                    onSetMemoryEnabled = onSetMemoryEnabled,
                    onUpdateMemories = onUpdateMemories,
                    onUpdateProfile = onUpdateProfile,
                    onExportAll = {
                        onExportAllData { json ->
                            NextraExporter.exportTextOrJson(context, "nextra_skill_export.json", json)
                                .onSuccess { file ->
                                    NextraExporter.shareFile(context, file, "application/json", "Export NEXTRA SKILL Data")
                                }
                        }
                    },
                    onRequestDelete = { showDeleteConfirm = true },
                    onSignOut = onSignOut,
                    onOpenAdminPanel = onOpenAdminPanel
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Cloud Data?") },
            text = {
                Text("This permanently deletes your saved profile, characters, lessons, conversations, interviews, resumes, documents, and goals from Firestore.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountData()
                    }
                ) {
                    Text("Delete Everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CareerCoachTab(
    goals: List<CareerGoal>,
    interviews: List<InterviewSessionDoc>,
    lessons: List<LanguageLesson>,
    aiState: AiTaskState,
    studyPlanAiState: AiTaskState,
    onGeneratePlan: (String, String) -> Unit,
    onGenerateStudyPlan: (String) -> Unit,
    onSaveGoal: (CareerGoal) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onSaveRoadmapToDocs: (String, String) -> Unit,
    onSpeakRoadmap: (String) -> Unit,
    activeSentence: String,
    isSpeaking: Boolean,
    autoSpeakLive: Boolean,
    onToggleAutoSpeakLive: () -> Unit,
    onStopSpeak: () -> Unit,
    voiceTelemetry: com.example.core.voice.VoiceTelemetry,
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback?,
    onRetryVoiceFallback: () -> Unit,
    onConfirmDeviceFallback: () -> Unit,
    onDismissVoiceFallback: () -> Unit
) {
    var currentBg by remember { mutableStateOf("") }
    var targetRole by remember { mutableStateOf("") }
    var newGoalTitle by remember { mutableStateOf("") }

    val completedInterviews = remember(interviews) { interviews.filter { it.status == "COMPLETED" } }
    val weakTopics = remember(completedInterviews) {
        completedInterviews.flatMap { it.weaknesses + it.missingPoints }.distinct().take(4)
    }
    val strongTopics = remember(completedInterviews) {
        completedInterviews.flatMap { it.strengths }.distinct().take(3)
    }
    val masteredLessons = remember(lessons) { lessons.count { it.completed } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Study Planner & Coach",
                subtitle = "Weak-topic analysis, daily schedule & 30-60-90 day career roadmap",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = autoSpeakLive,
                            onClick = onToggleAutoSpeakLive,
                            label = { Text(if (autoSpeakLive) "Live Voice" else "Muted") }
                        )
                        if (isSpeaking) {
                            OutlinedButton(onClick = onStopSpeak) { Text("Stop") }
                        }
                    }
                }
            )
        }
        if (pendingVoiceFallback != null || !voiceTelemetry.lastError.isNullOrBlank() || !voiceTelemetry.fallbackNotice.isNullOrBlank()) {
            item {
                com.example.ui.components.VoiceStatusBanner(
                    telemetry = voiceTelemetry,
                    pendingFallback = pendingVoiceFallback,
                    onConfirmDeviceFallback = onConfirmDeviceFallback,
                    onRetryNeural = onRetryVoiceFallback,
                    onDismiss = onDismissVoiceFallback
                )
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.School, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Intelligent Study Planner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Analyzes your real progress: ${completedInterviews.size} evaluated interviews • $masteredLessons/${lessons.size} lessons mastered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (strongTopics.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Strengths: ${strongTopics.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = NextraEmerald)
                }
                if (weakTopics.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Focus Areas: ${weakTopics.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = NextraAmber)
                }
                Spacer(Modifier.height(10.dp))
                val planning = studyPlanAiState is AiTaskState.Loading
                OutlinedButton(
                    onClick = { onGenerateStudyPlan(targetRole) },
                    enabled = !planning,
                    modifier = Modifier.fillMaxWidth().testTag("career_generate_study_plan_button")
                ) {
                    if (planning) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (planning) "Creating Study Plan..." else "Generate Daily & Weekly Study Plan")
                }
                when (studyPlanAiState) {
                    is AiTaskState.Streaming -> {
                        Spacer(Modifier.height(8.dp))
                        com.example.ui.components.SynchronizedSpokenText(
                            text = studyPlanAiState.text,
                            activeSentence = activeSentence,
                            style = MaterialTheme.typography.bodySmall,
                            highlightColor = NextraViolet
                        )
                    }
                    is AiTaskState.Success -> {
                        Spacer(Modifier.height(8.dp))
                        com.example.ui.components.SynchronizedSpokenText(
                            text = studyPlanAiState.text,
                            activeSentence = activeSentence,
                            style = MaterialTheme.typography.bodySmall,
                            highlightColor = NextraViolet
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onSpeakRoadmap(studyPlanAiState.text) }) {
                                Text("Listen")
                            }
                            if (isSpeaking) {
                                OutlinedButton(onClick = onStopSpeak) { Text("Stop") }
                            }
                            OutlinedButton(onClick = { onSaveRoadmapToDocs("Study Plan", studyPlanAiState.text) }) {
                                Text("Save")
                            }
                        }
                    }
                    is AiTaskState.Error -> {
                        Spacer(Modifier.height(8.dp))
                        Text(studyPlanAiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { onGenerateStudyPlan(targetRole) }) {
                            Text("Retry Study Plan")
                        }
                    }
                    else -> Unit
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Choose Career Field (20+ options)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(com.example.data.NextraCatalog.careerFields) { field ->
                        FilterChip(
                            selected = targetRole.equals(field, ignoreCase = true),
                            onClick = { targetRole = if (field == "Custom Career") "" else field },
                            label = { Text(field) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = currentBg,
                    onValueChange = { currentBg = it },
                    label = { Text("Current skills, daily time & budget") },
                    placeholder = { Text("e.g. Beginner, 2 hrs/day, free resources preferred") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = targetRole,
                    onValueChange = { targetRole = it },
                    label = { Text("Target role or career goal") },
                    modifier = Modifier.fillMaxWidth().testTag("career_target_role_input"),
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = if (aiState is AiTaskState.Loading) "Building roadmap..." else "Generate Full Career Roadmap",
                    onClick = { onGeneratePlan(currentBg, targetRole) },
                    enabled = aiState !is AiTaskState.Loading,
                    testTag = "career_generate_button",
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        if (aiState is AiTaskState.Loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                    }
                )
            }
        }
        if (aiState is AiTaskState.Streaming || aiState is AiTaskState.Success) {
            val text = if (aiState is AiTaskState.Streaming) aiState.text else (aiState as AiTaskState.Success).text
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.45f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Your Personalized Roadmap", style = MaterialTheme.typography.titleSmall, color = NextraCyan, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isSpeaking) {
                                OutlinedButton(onClick = onStopSpeak) { Text("Stop") }
                            }
                            if (aiState is AiTaskState.Success) {
                                OutlinedButton(onClick = { onSpeakRoadmap(text) }) {
                                    Text("Listen")
                                }
                                OutlinedButton(onClick = { onSaveRoadmapToDocs("${targetRole.ifBlank { "Career" }} Roadmap", text) }) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    com.example.ui.components.SynchronizedSpokenText(
                        text = text,
                        activeSentence = activeSentence,
                        style = MaterialTheme.typography.bodyMedium,
                        highlightColor = NextraCyan
                    )
                }
            }
        }
        if (aiState is AiTaskState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onGeneratePlan(currentBg, targetRole.ifBlank { "Software Development" }) }) {
                            Text("Retry Roadmap")
                        }
                    }
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Add Career Milestone", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newGoalTitle,
                        onValueChange = { newGoalTitle = it },
                        placeholder = { Text("e.g., Complete 5 mock interviews") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    IconButton(
                        onClick = {
                            if (newGoalTitle.isNotBlank()) {
                                onSaveGoal(CareerGoal(title = newGoalTitle.trim(), targetTimeline = "30 Days", progressPercent = 10L))
                                newGoalTitle = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add goal", tint = NextraCyan)
                    }
                }
            }
        }
        items(goals, key = { it.id }) { goal ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(goal.title, style = MaterialTheme.typography.titleMedium)
                        Text("${goal.category} • ${goal.targetTimeline} • ${goal.progressPercent}%", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                    }
                    IconButton(onClick = { onSaveGoal(goal.copy(completed = !goal.completed, progressPercent = if (!goal.completed) 100L else goal.progressPercent)) }) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Toggle complete", tint = if (goal.completed) NextraEmerald else MaterialTheme.colorScheme.outline)
                    }
                    IconButton(onClick = { onDeleteGoal(goal.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Slider(
                    value = goal.progressPercent.toFloat(),
                    onValueChange = {},
                    onValueChangeFinished = {},
                    valueRange = 0f..100f,
                    enabled = false
                )
            }
        }
    }
}

@Composable
private fun DocumentStudioTab(
    documents: List<StudioDocument>,
    aiState: AiTaskState,
    onGenerate: (String, String, String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var docType by remember { mutableStateOf(NextraCatalog.documentTypes.first()) }
    var title by remember { mutableStateOf("") }
    var facts by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DisclaimerBanner(stringResource(R.string.disclaimer_facts)) }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Document Type", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NextraCatalog.documentTypes) { type ->
                        FilterChip(selected = docType == type, onClick = { docType = type }, label = { Text(type) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title / Recipient") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = facts,
                    onValueChange = { facts = it },
                    label = { Text("Your confirmed facts & key points") },
                    modifier = Modifier.fillMaxWidth().testTag("doc_facts_input"),
                    minLines = 3,
                    maxLines = 6
                )
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = if (aiState is AiTaskState.Loading) "Drafting..." else "Generate $docType",
                    onClick = { onGenerate(docType, title, facts) { output = it } },
                    enabled = aiState !is AiTaskState.Loading,
                    testTag = "doc_generate_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        val liveText = when (aiState) {
            is AiTaskState.Streaming -> aiState.text
            is AiTaskState.Success -> output.ifBlank { aiState.text }
            else -> output
        }
        if (liveText.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.45f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Draft Preview", style = MaterialTheme.typography.titleSmall, color = NextraViolet)
                        IconButton(onClick = { NextraExporter.sharePlainText(context, title.ifBlank { docType }, liveText) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share document", tint = NextraCyan)
                        }
                    }
                    Text(liveText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (aiState is AiTaskState.Error) {
            item { Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        if (documents.isNotEmpty()) {
            item { Text("Saved Drafts", style = MaterialTheme.typography.titleMedium) }
            items(documents, key = { it.id }) { d ->
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { output = d.content; title = d.title; docType = d.docType }) {
                    Text(d.title, style = MaterialTheme.typography.titleSmall)
                    Text(d.docType, style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                    Text(d.content.take(120), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun AccountAndPortfolioTab(
    profile: UserProfile?,
    usageLogs: List<UsageLog>,
    themeMode: String,
    reducedMotion: Boolean,
    graphicsQuality: String,
    diagnosticsState: AiTaskState,
    deviceVoiceCount: Int,
    ttsReady: Boolean,
    onThemeChange: (String) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onGraphicsQualityChange: (String) -> Unit,
    onRunAiDiagnostics: () -> Unit,
    onRetrySync: () -> Unit,
    uiLanguage: String,
    onUiLanguageChange: (String) -> Unit,
    connectionDiagnostics: com.example.core.ConnectionDiagnosticsState,
    onRefreshConnectionHealth: () -> Unit,
    memoryEnabled: Boolean,
    savedMemories: List<String>,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onUpdateMemories: (List<String>) -> Unit,
    onUpdateProfile: (Map<String, Any?>) -> Unit,
    onExportAll: () -> Unit,
    onRequestDelete: () -> Unit,
    onSignOut: () -> Unit,
    onOpenAdminPanel: () -> Unit
) {
    var newMemoryInput by remember { mutableStateOf("") }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val isOwnerAdmin = remember(profile?.email) {
        com.example.core.AdminSecurityManager.isAuthorizedAdminEmail(profile?.email)
    }
    val sttAvailable = remember(context) { NextraSttProvider(context).isAvailable() }
    // Zero-permission Android Photo Picker per Play policy
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onUpdateProfile(mapOf("photoUrl" to uri.toString()))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Profile & Portfolio Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        if (profile != null && profile.photoUrl.isNotBlank()) {
                            AsyncImage(
                                model = profile.photoUrl,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(modifier = Modifier.size(64.dp), shape = CircleShape, color = NextraViolet.copy(alpha = 0.25f)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = profile?.displayName?.take(1)?.uppercase() ?: "N",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = NextraCyan
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.displayName ?: "Learner", style = MaterialTheme.typography.titleLarge)
                        Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        StatusPill(label = "PLAN: ${profile?.planTier ?: "FREE"}", color = NextraEmerald)
                    }
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "Choose profile photo", tint = NextraCyan)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeterministicQrCode(seed = profile?.userId ?: "nextra-skill")
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Portfolio Card", style = MaterialTheme.typography.titleMedium)
                        Text("Level ${profile?.cefrLevel ?: "A1"} • ${profile?.lessonsCompleted ?: 0} lessons • ${profile?.interviewsCompleted ?: 0} interviews", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Public profile", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(
                                checked = profile?.portfolioPublic ?: false,
                                onCheckedChange = { onUpdateProfile(mapOf("portfolioPublic" to it)) }
                            )
                        }
                    }
                }
            }
        }

        // Theme & Accessibility Preferences
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Appearance & Accessibility", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DARK" to "Dark", "LIGHT" to "Light", "SYSTEM" to "System").forEach { (k, label) ->
                        FilterChip(
                            selected = themeMode == k,
                            onClick = {
                                onThemeChange(k)
                                onUpdateProfile(mapOf("themeMode" to k))
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reduced Motion", style = MaterialTheme.typography.bodyMedium)
                        Text("Minimize waveform & logo pulse animations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = reducedMotion,
                        onCheckedChange = {
                            onReducedMotionChange(it)
                            onUpdateProfile(mapOf("reducedMotion" to it))
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Graphics & Ambient Effects Quality", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("HIGH" to "High", "MEDIUM" to "Medium", "LOW" to "Low (Battery)").forEach { (q, label) ->
                        FilterChip(
                            selected = graphicsQuality == q,
                            onClick = { onGraphicsQualityChange(q) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Interface Language", style = MaterialTheme.typography.titleSmall)
                Text("Default UI is English. Other languages remain selectable for lessons & conversations.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("English").forEach { lang ->
                        FilterChip(
                            selected = uiLanguage.equals(lang, ignoreCase = true),
                            onClick = { onUiLanguageChange(lang) },
                            label = { Text(lang) }
                        )
                    }
                }
            }
        }

        // Live System Health & Firebase App Check Diagnostics
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Connection Health & Diagnostics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text("Auth: ${if (profile != null && profile.email.isNotBlank()) "Signed in (${profile.email})" else "Connected"}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "App Check: ${connectionDiagnostics.appCheckStatus.label} (${connectionDiagnostics.buildMode} • ${connectionDiagnostics.providerName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = when (connectionDiagnostics.appCheckStatus) {
                        com.example.core.ConnectionStatus.VALID -> NextraEmerald
                        com.example.core.ConnectionStatus.UNKNOWN -> NextraCyan
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                Text(
                    "Cloud Database: ${connectionDiagnostics.firestoreStatus.label} — ${connectionDiagnostics.firestoreMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = when (connectionDiagnostics.firestoreStatus) {
                        com.example.core.ConnectionStatus.VALID -> NextraEmerald
                        com.example.core.ConnectionStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> NextraAmber
                    }
                )
                Text(
                    "Gemini AI Logic: ${connectionDiagnostics.aiLogicStatus.label} — ${connectionDiagnostics.aiLogicMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = when (connectionDiagnostics.aiLogicStatus) {
                        com.example.core.ConnectionStatus.VALID -> NextraEmerald
                        com.example.core.ConnectionStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                Text("On-Device TTS: ${if (ttsReady) "Ready ($deviceVoiceCount voices installed)" else "Initializing..."}", style = MaterialTheme.typography.bodySmall, color = if (ttsReady) NextraEmerald else NextraAmber)
                Text("Microphone STT: ${if (sttAvailable) "Available" else "Unavailable on this device"}", style = MaterialTheme.typography.bodySmall, color = if (sttAvailable) NextraEmerald else NextraAmber)
                if (connectionDiagnostics.lastMessage.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(connectionDiagnostics.lastMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onRefreshConnectionHealth,
                        enabled = !connectionDiagnostics.isRefreshing && diagnosticsState !is AiTaskState.Loading,
                        modifier = Modifier.weight(1f).testTag("diagnostics_ping_ai_button")
                    ) {
                        if (connectionDiagnostics.isRefreshing || diagnosticsState is AiTaskState.Loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh Token & Retest")
                    }
                    OutlinedButton(
                        onClick = onRetrySync,
                        modifier = Modifier.weight(0.75f).testTag("diagnostics_retry_sync_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry Sync")
                    }
                }
            }
        }

        // Subscription & Transparent Usage
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Plans & Transparent Usage", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Recorded AI runs in your account: ${usageLogs.size} (subject to provider limits; no unlimited free AI claim).",
                    style = MaterialTheme.typography.bodySmall,
                    color = NextraAmber
                )
                Spacer(Modifier.height(10.dp))
                NextraCatalog.plans.forEach { plan ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, if (plan.active) NextraCyan else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(plan.priceDisplay, if (plan.active) NextraEmerald else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(plan.monthlyAllowance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // User-Controlled Memory Manager
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.45f)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Personal Memory Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Stored privately on your device. Add preferences so your assistant remembers your style & goals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = memoryEnabled, onCheckedChange = onSetMemoryEnabled)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newMemoryInput,
                        onValueChange = { newMemoryInput = it },
                        placeholder = { Text("e.g. Prefer Hindi explanations") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("memory_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = newMemoryInput.trim()
                            if (clean.isNotEmpty()) {
                                onUpdateMemories(savedMemories + clean)
                                newMemoryInput = ""
                            }
                        },
                        enabled = newMemoryInput.isNotBlank()
                    ) { Text("Add") }
                }
                if (savedMemories.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    savedMemories.forEachIndexed { idx, itemText ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("• $itemText", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onUpdateMemories(savedMemories.filterIndexed { i, _ -> i != idx }) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Safety, Privacy, Export, Delete, Owner Admin & Sign Out
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.4f)) {
                Text("Safety, Privacy & Data Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Your data is isolated to your signed-in account. No ads, no broad storage access, and backups disabled for local security.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("account_privacy_policy_button")
                ) {
                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp), tint = NextraEmerald)
                    Spacer(Modifier.width(8.dp))
                    Text("Privacy Policy & Permissions Summary")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onExportAll,
                    modifier = Modifier.fillMaxWidth().testTag("account_export_data_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export My Data (JSON)")
                }
                if (isOwnerAdmin) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenAdminPanel,
                        border = BorderStroke(1.dp, NextraCyan.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("account_admin_console_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Admin Console (PIN Protected)", color = NextraCyan)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("account_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRequestDelete,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("account_delete_data_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Cloud Data", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy, Safety & Permissions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "1. Account & Cloud Data: Your profile, saved lessons, resumes, career roadmaps, study logs, and documents are stored in owner-isolated cloud collections accessible only to your verified account.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "2. Permissions Used: Internet (AI responses & cloud sync), Record Audio (only when you actively start voice input), and Notifications (optional study alarms). Zero broad storage permissions — images use the system Photo Picker.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "3. On-Device Security: Android auto-backup and cleartext HTTP are disabled. Admin security PINs are never stored in plain text or hardcoded in the app.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "4. AI Safety & Accuracy: Learning explanations, roadmaps, and mock interview feedback are AI-assisted educational tools. Verify medical, legal, financial, and official exam syllabus facts independently.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "5. Control & Deletion: You may export your data as JSON or permanently delete your cloud data anytime from this screen.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    NextraExporter.sharePlainText(
                        context,
                        "NEXTRA SKILL Safety Report",
                        "I would like to report a safety or accuracy issue in NEXTRA SKILL.\nApp Version: 1.0\nDetails: "
                    )
                }) {
                    Text("Report Issue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }
}
