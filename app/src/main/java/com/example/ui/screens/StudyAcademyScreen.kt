package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoicePlaybackState
import com.example.core.voice.VoiceProfile
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceSpeedHelper
import com.example.data.GeneratedExamQuestion
import com.example.data.StudyAlarmRecord
import com.example.data.StudyAnalyticsHelper
import com.example.data.StudyCatalog
import com.example.data.StudyDashboardStats
import com.example.data.StudyNoteRecord
import com.example.data.StudyPreferences
import com.example.data.StudySessionRecord
import com.example.data.StudyTestResultRecord
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.VoicePhase

/**
 * Complete AI Study Academy:
 * 0 = Dashboard (Real DB-backed progress, Class/Board/Course/Exam setup, subject cards)
 * 1 = AI Teacher (Animated patient teacher, 0.50x-1.50x speed chips, sentence highlighting & replay, Photo+PDF)
 * 2 = Tracker (Live timestamped study timer, manual log, Daily/Weekly/Monthly/Yearly stats)
 * 3 = Alarms (Play-compliant Android reminders with snooze, cloud-synced)
 * 4 = Notes & Tests (Automatic Notes, PDF/TXT export, auto-scored MCQ tests)
 */
@Composable
fun StudyAcademyScreen(
    initialTab: Int = 0,
    prefs: StudyPreferences,
    sessions: List<StudySessionRecord>,
    alarms: List<StudyAlarmRecord>,
    notes: List<StudyNoteRecord>,
    testResults: List<StudyTestResultRecord>,
    teacherMessages: List<Pair<String, String>>,
    teacherAiState: AiTaskState,
    examState: AiTaskState,
    examQuestions: List<GeneratedExamQuestion>,
    teacherVoice: VoiceProfile,
    voiceSettings: VoiceSettings,
    playbackState: VoicePlaybackState,
    voicePhase: VoicePhase,
    activeSentence: String,
    activeSentenceIndex: Int,
    canResume: Boolean,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onSavePrefs: (StudyPreferences) -> Unit,
    onAskTeacher: (subject: String, chapter: String, topic: String, mode: String, bitmap: Bitmap?) -> Unit,
    onCancelTeacher: () -> Unit,
    onClearTeacherChat: () -> Unit,
    onSpeakSentences: (sentences: List<String>, startIndex: Int, speedOverride: Float?) -> Unit,
    onPauseVoice: () -> Unit,
    onResumeVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onRecordSession: (StudySessionRecord) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSaveAlarm: (StudyAlarmRecord, (StudyAlarmRecord) -> Unit) -> Unit,
    onDeleteAlarm: (StudyAlarmRecord) -> Unit,
    onSaveNote: (StudyNoteRecord) -> Unit,
    onDeleteNote: (String) -> Unit,
    onGenerateTest: (category: String, difficulty: String, lang: String) -> Unit,
    onRecordTestResult: (StudyTestResultRecord) -> Unit,
    onSpeakText: (text: String, speedOverride: Float?) -> Unit,
    onBack: () -> Unit,
    savedCodes: List<com.example.data.SavedCodeItem> = emptyList(),
    codeFeedbackText: String = "",
    codeFeedbackLoading: Boolean = false,
    onSavePracticeCode: (String, String, String, String, String, String, Int, Int, String, String, String, Boolean, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onRenameSavedCode: (String, String) -> Unit = { _, _ -> },
    onDeleteSavedCode: (String) -> Unit = {},
    onRequestCodeFeedback: (com.example.data.CodingExercise, String, String, String) -> Unit = { _, _, _, _ -> },
    onRecordCodingAttempt: (com.example.data.CodingExercise, Boolean, Int) -> Unit = { _, _, _ -> },
    voiceTelemetry: com.example.core.voice.VoiceTelemetry = com.example.core.voice.VoiceTelemetry(),
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback? = null,
    onRetryVoiceFallback: () -> Unit = {},
    onConfirmDeviceFallback: () -> Unit = {},
    onDismissVoiceFallback: () -> Unit = {}
) {
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    val stats = remember(sessions, notes, testResults, prefs.dailyTargetMinutes) {
        StudyAnalyticsHelper.computeStats(sessions, notes, testResults, prefs.dailyTargetMinutes)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("study_academy_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Icon(Icons.Rounded.School, contentDescription = null, tint = NextraEmerald, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Study Academy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        "${prefs.contextSummary()} • Speed ${VoiceSpeedHelper.format(voiceSettings.teachingSpeed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NextraCyan,
                        maxLines = 1
                    )
                }
                StatusPill(VoiceSpeedHelper.format(voiceSettings.teachingSpeed), NextraEmerald)
            }

            PrimaryScrollableTabRow(
                selectedTabIndex = activeTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                edgePadding = 8.dp
            ) {
                listOf("Dashboard", "AI Teacher", "Tracker", "Alarms", "Notes & Tests").forEachIndexed { idx, label ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("study_tab_$idx")
                    )
                }
            }

            when (activeTab) {
                0 -> StudyDashboardTab(
                    prefs = prefs,
                    stats = stats,
                    onSavePrefs = onSavePrefs,
                    onStartTeachingSubject = { subj ->
                        onSavePrefs(prefs.copy(activeSubject = subj))
                        activeTab = 1
                    },
                    onOpenTab = { activeTab = it }
                )
                1 -> StudyAiTeacherTab(
                    prefs = prefs,
                    teacherVoice = teacherVoice,
                    voiceSettings = voiceSettings,
                    messages = teacherMessages,
                    aiState = teacherAiState,
                    playbackState = playbackState,
                    voicePhase = voicePhase,
                    activeSentence = activeSentence,
                    activeSentenceIndex = activeSentenceIndex,
                    canResume = canResume,
                    onUpdateVoiceSettings = onUpdateVoiceSettings,
                    onSavePrefs = onSavePrefs,
                    onAskTeacher = onAskTeacher,
                    onCancelTeacher = onCancelTeacher,
                    onClearChat = onClearTeacherChat,
                    onSpeakSentences = onSpeakSentences,
                    onPauseVoice = onPauseVoice,
                    onResumeVoice = onResumeVoice,
                    onStopVoice = onStopVoice,
                    onSaveNote = onSaveNote,
                    savedCodes = savedCodes,
                    codeFeedbackText = codeFeedbackText,
                    codeFeedbackLoading = codeFeedbackLoading,
                    onSavePracticeCode = onSavePracticeCode,
                    onRenameSavedCode = onRenameSavedCode,
                    onDeleteSavedCode = onDeleteSavedCode,
                    onRequestCodeFeedback = onRequestCodeFeedback,
                    onRecordCodingAttempt = onRecordCodingAttempt,
                    voiceTelemetry = voiceTelemetry,
                    pendingVoiceFallback = pendingVoiceFallback,
                    onRetryVoiceFallback = onRetryVoiceFallback,
                    onConfirmDeviceFallback = onConfirmDeviceFallback,
                    onDismissVoiceFallback = onDismissVoiceFallback,
                    onTestVoice = {
                        val sample = "Hello! I am ${teacherVoice.displayName}, your ${prefs.activeSubject} teacher at NEXTRA SKILL. Let's learn step by step!"
                        onSpeakText(sample, voiceSettings.teachingSpeed)
                    }
                )
                2 -> StudyTrackerTab(
                    prefs = prefs,
                    sessions = sessions,
                    stats = stats,
                    onRecordSession = onRecordSession,
                    onDeleteSession = onDeleteSession
                )
                3 -> StudyAlarmsTab(
                    prefs = prefs,
                    alarms = alarms,
                    onSaveAlarm = onSaveAlarm,
                    onDeleteAlarm = onDeleteAlarm
                )
                else -> StudyNotesAndTestsTab(
                    prefs = prefs,
                    notes = notes,
                    testResults = testResults,
                    examState = examState,
                    examQuestions = examQuestions,
                    onSaveNote = onSaveNote,
                    onDeleteNote = onDeleteNote,
                    onGenerateTest = onGenerateTest,
                    onRecordTestResult = onRecordTestResult,
                    onSpeak = { txt -> onSpeakText(txt, voiceSettings.teachingSpeed) }
                )
            }
        }
    }
}

@Composable
private fun StudyDashboardTab(
    prefs: StudyPreferences,
    stats: StudyDashboardStats,
    onSavePrefs: (StudyPreferences) -> Unit,
    onStartTeachingSubject: (String) -> Unit,
    onOpenTab: (Int) -> Unit
) {
    var universityInput by remember(prefs.university) { mutableStateOf(prefs.university) }
    val subjects = remember(prefs) { StudyCatalog.subjectsFor(prefs) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.55f)) {
                Text("Your Real Study Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudyMiniStat("Today", "${stats.todayMinutes}m", NextraCyan, Modifier.weight(1f))
                    StudyMiniStat("Streak", "${stats.streakDays}d", NextraEmerald, Modifier.weight(1f))
                    StudyMiniStat("Notes", "${stats.savedNotesCount}", NextraViolet, Modifier.weight(1f))
                    StudyMiniStat("Avg Test", stats.avgTestPercent?.let { "$it%" } ?: "--", NextraAmber, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Daily Goal: ${stats.todayMinutes} / ${prefs.dailyTargetMinutes} min (${stats.dailyGoalPercent}%) • ${stats.completedSessions} saved session(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { stats.dailyGoalPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = NextraEmerald,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
                if (stats.weakSubjects.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Weak topics to revise: ${stats.weakSubjects.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NextraAmber
                    )
                }
            }
        }

        // Quick navigation actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(text = "Ask AI Teacher", onClick = { onOpenTab(1) }, testTag = "study_dash_teacher", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { onOpenTab(2) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Start Timer") }
            }
        }

        // Education Track & Curriculum Selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Class / Board / Course / Exam", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "We never fabricate official board syllabus numbers — enter your exact chapter or upload a PDF page to study accurately.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudyCatalog.educationTracks) { tr ->
                        FilterChip(selected = prefs.track == tr, onClick = { onSavePrefs(prefs.copy(track = tr)) }, label = { Text(tr) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (prefs.track) {
                    "College / University" -> {
                        Text("Degree / Program", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudyCatalog.collegeDegrees) { d ->
                                FilterChip(selected = prefs.degree == d, onClick = { onSavePrefs(prefs.copy(degree = d)) }, label = { Text(d) })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudyCatalog.semesters) { sem ->
                                FilterChip(selected = prefs.semester == sem, onClick = { onSavePrefs(prefs.copy(semester = sem)) }, label = { Text(sem) })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = universityInput,
                                onValueChange = { universityInput = it },
                                label = { Text("University (optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onSavePrefs(prefs.copy(university = universityInput.trim())) }) { Text("Save") }
                        }
                    }
                    "Competitive Exams" -> {
                        Text("Target Exam", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudyCatalog.competitiveExams) { ex ->
                                FilterChip(selected = prefs.examName == ex, onClick = { onSavePrefs(prefs.copy(examName = ex)) }, label = { Text(ex) })
                            }
                        }
                    }
                    else -> {
                        Text("Class", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudyCatalog.schoolClasses) { cls ->
                                FilterChip(selected = prefs.classLevel == cls, onClick = { onSavePrefs(prefs.copy(classLevel = cls)) }, label = { Text(cls) })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Board", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudyCatalog.schoolBoards) { b ->
                                FilterChip(selected = prefs.board == b, onClick = { onSavePrefs(prefs.copy(board = b)) }, label = { Text(b) })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Stream", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudyCatalog.schoolStreams) { st ->
                                FilterChip(selected = prefs.stream == st, onClick = { onSavePrefs(prefs.copy(stream = st)) }, label = { Text(st) })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Explanation Language", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudyCatalog.studyLanguageNames) { lang ->
                        FilterChip(selected = prefs.explanationLanguage == lang, onClick = { onSavePrefs(prefs.copy(explanationLanguage = lang)) }, label = { Text(lang) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep technical terms in English", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("e.g., Physics in Hindi with English formulas & terms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = prefs.keepTermsInEnglish,
                        onCheckedChange = { onSavePrefs(prefs.copy(keepTermsInEnglish = it)) }
                    )
                }
            }
        }

        item { Text("Subjects — Tap to Start Studying", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
        items(subjects.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { subj ->
                    val mins = stats.subjectMinutes.firstOrNull { it.first == subj }?.second ?: 0
                    val selected = prefs.activeSubject == subj
                    GlassCard(
                        modifier = Modifier.weight(1f).heightIn(min = 68.dp),
                        borderColor = if (selected) NextraEmerald else NextraCyan.copy(alpha = 0.35f),
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onStartTeachingSubject(subj) }
                    ) {
                        Text(subj, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(if (mins > 0) "$mins min studied" else "Tap to learn", style = MaterialTheme.typography.labelSmall, color = if (selected) NextraEmerald else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StudyAiTeacherTab(
    prefs: StudyPreferences,
    teacherVoice: VoiceProfile,
    voiceSettings: VoiceSettings,
    messages: List<Pair<String, String>>,
    aiState: AiTaskState,
    playbackState: VoicePlaybackState,
    voicePhase: VoicePhase,
    activeSentence: String,
    activeSentenceIndex: Int,
    canResume: Boolean,
    onUpdateVoiceSettings: (VoiceSettings) -> Unit,
    onSavePrefs: (StudyPreferences) -> Unit,
    onAskTeacher: (subject: String, chapter: String, topic: String, mode: String, bitmap: Bitmap?) -> Unit,
    onCancelTeacher: () -> Unit,
    onClearChat: () -> Unit,
    onSpeakSentences: (sentences: List<String>, startIndex: Int, speedOverride: Float?) -> Unit,
    onPauseVoice: () -> Unit,
    onResumeVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onSaveNote: (StudyNoteRecord) -> Unit,
    savedCodes: List<com.example.data.SavedCodeItem>,
    codeFeedbackText: String,
    codeFeedbackLoading: Boolean,
    onSavePracticeCode: (String, String, String, String, String, String, Int, Int, String, String, String, Boolean, String) -> Unit,
    onRenameSavedCode: (String, String) -> Unit,
    onDeleteSavedCode: (String) -> Unit,
    onRequestCodeFeedback: (com.example.data.CodingExercise, String, String, String) -> Unit,
    onRecordCodingAttempt: (com.example.data.CodingExercise, Boolean, Int) -> Unit,
    voiceTelemetry: com.example.core.voice.VoiceTelemetry,
    pendingVoiceFallback: com.example.core.voice.PendingVoiceFallback?,
    onRetryVoiceFallback: () -> Unit,
    onConfirmDeviceFallback: () -> Unit,
    onDismissVoiceFallback: () -> Unit,
    onTestVoice: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    val listState = rememberLazyListState()

    var chapter by remember(prefs.activeChapter) { mutableStateOf(prefs.activeChapter) }
    var selectedMode by remember { mutableStateOf(StudyCatalog.teachingModes.first().first) }
    var questionInput by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedLabel by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { bmp ->
                attachedBitmap = bmp
                attachedLabel = "Photo attached"
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            renderPdfFirstPage(context, uri)?.let { bmp ->
                attachedBitmap = bmp
                attachedLabel = "PDF Page 1 attached"
            }
        }
    }

    val streamingText = (aiState as? AiTaskState.Streaming)?.text.orEmpty()
    LaunchedEffect(messages.size, streamingText.length, imeOpen) {
        val total = messages.size + (if (aiState is AiTaskState.Streaming || aiState is AiTaskState.Loading) 1 else 0)
        if (total > 0) listState.animateScrollToItem((total - 1).coerceAtLeast(0))
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        // Patient Teacher header + 0.50x–1.50x speed control bar
        GlassCard(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            contentPadding = PaddingValues(10.dp),
            borderColor = NextraEmerald.copy(alpha = 0.45f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(
                    avatarKey = if (teacherVoice.gender == VoiceGender.MALE) "kai" else "aria",
                    name = teacherVoice.displayName,
                    size = 42.dp,
                    voicePhase = voicePhase
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${teacherVoice.displayName} • ${prefs.activeSubject}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${prefs.explanationLanguage}${if (prefs.keepTermsInEnglish) " (+EN terms)" else ""} • ${VoiceSpeedHelper.paceLabel(voiceSettings.teachingSpeed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NextraEmerald
                    )
                }
                if (messages.isNotEmpty()) {
                    TextButton(onClick = onClearChat) { Text("Clear") }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = teacherVoice.gender == VoiceGender.FEMALE,
                    onClick = {
                        onUpdateVoiceSettings(
                            voiceSettings.copy(
                                teacherVoiceId = if (prefs.explanationLanguage.contains("Hindi", true)) "gem_f_hindi_ananya" else "gem_f_indian_aria"
                            )
                        )
                    },
                    label = { Text("Female") },
                    modifier = Modifier.testTag("teacher_voice_female")
                )
                FilterChip(
                    selected = teacherVoice.gender == VoiceGender.MALE,
                    onClick = {
                        onUpdateVoiceSettings(
                            voiceSettings.copy(
                                teacherVoiceId = if (prefs.explanationLanguage.contains("Hindi", true)) "gem_m_hindi_rohan" else "gem_m_indian_arjun"
                            )
                        )
                    },
                    label = { Text("Male") },
                    modifier = Modifier.testTag("teacher_voice_male")
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onTestVoice,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("teacher_test_voice_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test")
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(VoiceSpeedHelper.presets) { preset ->
                    val selected = kotlin.math.abs(voiceSettings.teachingSpeed - preset) < 0.03f
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateVoiceSettings(voiceSettings.copy(teachingSpeed = preset)) },
                        label = { Text(VoiceSpeedHelper.format(preset)) },
                        modifier = Modifier.testTag("teacher_speed_${VoiceSpeedHelper.format(preset)}")
                    )
                }
            }
            if (playbackState != VoicePlaybackState.IDLE || canResume) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(playbackState.label, if (playbackState == VoicePlaybackState.SPEAKING) NextraEmerald else NextraAmber)
                    Spacer(Modifier.weight(1f))
                    if (playbackState == VoicePlaybackState.SPEAKING) {
                        IconButton(onClick = onPauseVoice) { Icon(Icons.Rounded.Pause, contentDescription = "Pause teacher", tint = NextraAmber) }
                    } else if (canResume) {
                        IconButton(onClick = onResumeVoice) { Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume teacher", tint = NextraEmerald) }
                    }
                    IconButton(onClick = onStopVoice) { Icon(Icons.Rounded.Stop, contentDescription = "Stop teacher", tint = NextraRose) }
                }
            }
            if (pendingVoiceFallback != null || !voiceTelemetry.lastError.isNullOrBlank() || !voiceTelemetry.fallbackNotice.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                com.example.ui.components.VoiceStatusBanner(
                    telemetry = voiceTelemetry,
                    pendingFallback = pendingVoiceFallback,
                    onConfirmDeviceFallback = onConfirmDeviceFallback,
                    onRetryNeural = onRetryVoiceFallback,
                    onDismiss = onDismissVoiceFallback
                )
            }
        }

        // Mode chips (compact when keyboard is closed)
        if (!imeOpen) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                items(StudyCatalog.teachingModes) { (modeLabel, _) ->
                    FilterChip(selected = selectedMode == modeLabel, onClick = { selectedMode = modeLabel }, label = { Text(modeLabel) })
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            if (messages.isEmpty() && aiState !is AiTaskState.Streaming && aiState !is AiTaskState.Loading) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Hello! I'm ${teacherVoice.displayName}, your ${prefs.activeSubject} teacher. I explain step by step at a comfortable pace (${VoiceSpeedHelper.format(voiceSettings.teachingSpeed)}) using simple language and real-life examples. Type a topic below, ask for a coding exercise, or attach a photo!",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            items(messages.size) { i ->
                val (who, text) = messages[i]
                val isUser = who == "USER"
                val isLastAi = !isUser && i == messages.indexOfLast { it.first != "USER" }
                val sentences = remember(text) {
                    text.split(Regex("(?<=[.!?।\\n])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (isUser) NextraCyan.copy(alpha = 0.5f) else NextraEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.widthIn(max = 360.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(if (isUser) "You" else teacherVoice.displayName, style = MaterialTheme.typography.labelSmall, color = if (isUser) NextraCyan else NextraEmerald)
                            Spacer(Modifier.height(4.dp))
                            if (!isUser && sentences.isNotEmpty()) {
                                sentences.forEachIndexed { sIdx, sentence ->
                                    val isSpeakingThis = isLastAi && playbackState == VoicePlaybackState.SPEAKING &&
                                        (activeSentenceIndex == sIdx || (activeSentence.isNotBlank() && sentence.contains(activeSentence.take(24))))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSpeakingThis) NextraEmerald.copy(alpha = 0.24f) else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSpeakSentences(listOf(sentence), 0, voiceSettings.teachingSpeed) }
                                    ) {
                                        Text(
                                            text = sentence,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isSpeakingThis) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(vertical = 2.dp, horizontal = 3.dp)
                                        )
                                    }
                                }
                            } else {
                                Text(text, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (!isUser) {
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    item {
                                        TextButton(onClick = { onSpeakSentences(sentences, 0, voiceSettings.teachingSpeed) }) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Replay")
                                        }
                                    }
                                    item {
                                        TextButton(onClick = { onSpeakSentences(sentences, 0, 0.75f) }) {
                                            Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Slower 0.75x")
                                        }
                                    }
                                    item {
                                        TextButton(onClick = { onAskTeacher(prefs.activeSubject, chapter, "Please explain the last lesson again even more slowly and simply with a new real-life example.", "Explain Simpler", null) }) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Re-explain")
                                        }
                                    }
                                    item {
                                        TextButton(onClick = {
                                            onSaveNote(
                                                StudyNoteRecord(
                                                    subject = prefs.activeSubject,
                                                    chapter = chapter.trim(),
                                                    noteType = selectedMode,
                                                    title = "${prefs.activeSubject}: ${chapter.ifBlank { selectedMode }}",
                                                    content = text
                                                )
                                            )
                                        }) {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save Note")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val detectedExercise = if (!isUser) {
                    remember(text, prefs.activeSubject) {
                        com.example.data.CodingEditorUtils.detectExerciseFromText(text, prefs.activeSubject)
                    }
                } else null
                if (detectedExercise != null) {
                    Spacer(Modifier.height(8.dp))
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
            if (aiState is AiTaskState.Streaming) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.widthIn(max = 360.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(aiState.text, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = onCancelTeacher) { Text("Stop", color = NextraRose) }
                        }
                    }
                }
            }
            if (aiState is AiTaskState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("${teacherVoice.displayName} is preparing your gentle explanation...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (aiState is AiTaskState.Error) {
                item { Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }

        // Attachment preview chip
        attachedBitmap?.let { bmp ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Attached study image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(8.dp))
                Text(attachedLabel, style = MaterialTheme.typography.labelSmall, color = NextraCyan, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null; attachedLabel = "" }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = NextraRose)
                }
            }
        }

        // Keyboard-safe composer
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Rounded.Image, contentDescription = "Attach photo doubt", tint = NextraCyan)
            }
            IconButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Attach PDF page", tint = NextraAmber)
            }
            OutlinedTextField(
                value = questionInput,
                onValueChange = { questionInput = it },
                placeholder = { Text("Topic, doubt, or homework...") },
                modifier = Modifier.weight(1f).testTag("study_teacher_input"),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3
            )
            val busy = aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming
            IconButton(
                onClick = {
                    if (busy) {
                        onCancelTeacher()
                        onStopVoice()
                    } else {
                        val txt = questionInput.trim()
                        if (txt.isNotEmpty() || attachedBitmap != null) {
                            val bmp = attachedBitmap
                            questionInput = ""
                            attachedBitmap = null
                            attachedLabel = ""
                            onSavePrefs(prefs.copy(activeChapter = chapter.trim()))
                            onAskTeacher(prefs.activeSubject, chapter.trim(), txt, selectedMode, bmp)
                        }
                    }
                },
                modifier = Modifier.testTag("study_teacher_send")
            ) {
                Icon(
                    imageVector = if (busy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                    contentDescription = if (busy) "Stop" else "Ask Teacher",
                    tint = if (busy) NextraRose else NextraEmerald
                )
            }
        }
    }
}

private fun renderPdfFirstPage(context: Context, uri: Uri): Bitmap? = runCatching {
    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            if (renderer.pageCount <= 0) return@runCatching null
            renderer.openPage(0).use { page ->
                val bmp = Bitmap.createBitmap(
                    (page.width * 2).coerceIn(400, 1600),
                    (page.height * 2).coerceIn(400, 2200),
                    Bitmap.Config.ARGB_8888
                )
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }
}.getOrNull()
