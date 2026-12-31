package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.NextraExporter
import com.example.core.study.StudyAlarmScheduler
import com.example.data.GeneratedExamQuestion
import com.example.data.StudyAlarmRecord
import com.example.data.StudyAnalyticsHelper
import com.example.data.StudyCatalog
import com.example.data.StudyDashboardStats
import com.example.data.StudyNoteRecord
import com.example.data.StudyPreferences
import com.example.data.StudySessionRecord
import com.example.data.StudyTestResultRecord
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState
import kotlinx.coroutines.delay

@Composable
internal fun StudyTrackerTab(
    prefs: StudyPreferences,
    sessions: List<StudySessionRecord>,
    stats: StudyDashboardStats,
    onRecordSession: (StudySessionRecord) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val subjects = remember(prefs) { StudyCatalog.subjectsFor(prefs) }
    var selectedSubject by remember(prefs.activeSubject) { mutableStateOf(prefs.activeSubject.ifBlank { subjects.first() }) }
    var chapter by remember { mutableStateOf(prefs.activeChapter) }
    var mode by remember { mutableStateOf("Focus Study") }

    // Reliable timestamp-based timer state (survives recompositions; guards against fake duration)
    var usePomodoro by rememberSaveable { mutableStateOf(false) }
    var pomodoroPhase by rememberSaveable { mutableStateOf("FOCUS") } // FOCUS (25m) | BREAK (5m)
    var pomodoroRound by rememberSaveable { mutableIntStateOf(1) }

    var running by rememberSaveable { mutableStateOf(false) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var startEpochMs by rememberSaveable { mutableLongStateOf(0L) }
    var pauseStartedMs by rememberSaveable { mutableLongStateOf(0L) }
    var accumulatedPausedMs by rememberSaveable { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var manualMinutesText by remember { mutableStateOf("30") }

    val targetPomodoroSeconds = if (pomodoroPhase == "FOCUS") 25L * 60L else 5L * 60L

    LaunchedEffect(running, paused, usePomodoro, pomodoroPhase) {
        while (running && !paused) {
            nowMs = System.currentTimeMillis()
            if (usePomodoro && startEpochMs > 0L) {
                val elapsed = ((nowMs - startEpochMs - accumulatedPausedMs).coerceAtLeast(0L) / 1000L)
                if (elapsed >= targetPomodoroSeconds) {
                    if (pomodoroPhase == "FOCUS") {
                        onRecordSession(
                            StudySessionRecord(
                                subject = selectedSubject,
                                chapter = chapter.trim(),
                                startEpochMs = startEpochMs,
                                endEpochMs = nowMs,
                                breakMinutes = (accumulatedPausedMs / 60_000L).toInt(),
                                durationMinutes = 25,
                                mode = "Pomodoro Focus #$pomodoroRound"
                            )
                        )
                        pomodoroPhase = "BREAK"
                    } else {
                        pomodoroPhase = "FOCUS"
                        pomodoroRound += 1
                    }
                    startEpochMs = nowMs
                    accumulatedPausedMs = 0L
                    pauseStartedMs = 0L
                }
            }
            delay(1000L)
        }
    }

    val activeSeconds = if (running && startEpochMs > 0L) {
        val effectiveNow = if (paused && pauseStartedMs > 0L) pauseStartedMs else nowMs
        ((effectiveNow - startEpochMs - accumulatedPausedMs).coerceAtLeast(0L) / 1000L)
    } else 0L
    val displaySeconds = if (usePomodoro) (targetPomodoroSeconds - activeSeconds).coerceAtLeast(0L) else activeSeconds
    val formattedTimer = if (usePomodoro) {
        "%02d:%02d".format(displaySeconds / 60, displaySeconds % 60)
    } else {
        "%02d:%02d:%02d".format(displaySeconds / 3600, (displaySeconds % 3600) / 60, displaySeconds % 60)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (usePomodoro && pomodoroPhase == "BREAK") NextraEmerald.copy(alpha = 0.55f) else NextraCyan.copy(alpha = 0.55f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (usePomodoro) "Pomodoro • ${if (pomodoroPhase == "FOCUS") "Focus #$pomodoroRound" else "Short Break"}" else "Live Study Timer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    StatusPill(
                        if (!running) "READY" else if (paused) "PAUSED" else "LIVE",
                        if (!running) NextraCyan else if (paused) NextraAmber else NextraEmerald
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !usePomodoro,
                        onClick = {
                            if (!running) usePomodoro = false
                        },
                        enabled = !running,
                        label = { Text("Stopwatch") },
                        modifier = Modifier.testTag("timer_mode_stopwatch")
                    )
                    FilterChip(
                        selected = usePomodoro,
                        onClick = {
                            if (!running) {
                                usePomodoro = true
                                pomodoroPhase = "FOCUS"
                            }
                        },
                        enabled = !running,
                        label = { Text("Pomodoro 25/5") },
                        modifier = Modifier.testTag("timer_mode_pomodoro")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    formattedTimer,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.testTag("study_timer_display")
                )
                if (usePomodoro) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (activeSeconds.toFloat() / targetPomodoroSeconds.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = if (pomodoroPhase == "FOCUS") NextraViolet else NextraEmerald,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    Text(
                        if (pomodoroPhase == "FOCUS") "25m focused study (auto-saves on completion)" else "5m recovery break (not counted as study minutes)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (!usePomodoro) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Focus Study", "Revision", "Homework", "Break Timer")) { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects) { s ->
                        FilterChip(selected = selectedSubject == s, onClick = { selectedSubject = s }, label = { Text(s) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Chapter / Topic (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!running) {
                        GradientButton(
                            text = if (usePomodoro) "Start ${if (pomodoroPhase == "FOCUS") "25m Focus" else "5m Break"}" else "Start Study",
                            onClick = {
                                val t = System.currentTimeMillis()
                                startEpochMs = t
                                nowMs = t
                                pauseStartedMs = 0L
                                accumulatedPausedMs = 0L
                                paused = false
                                running = true
                            },
                            testTag = "study_timer_start_button",
                            modifier = Modifier.weight(1f),
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White) }
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                val t = System.currentTimeMillis()
                                if (paused) {
                                    accumulatedPausedMs += (t - pauseStartedMs).coerceAtLeast(0L)
                                    pauseStartedMs = 0L
                                    paused = false
                                    nowMs = t
                                } else {
                                    pauseStartedMs = t
                                    paused = true
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("study_timer_pause_button")
                        ) {
                            Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (paused) "Resume" else "Pause")
                        }
                        if (usePomodoro) {
                            OutlinedButton(
                                onClick = {
                                    val t = System.currentTimeMillis()
                                    if (pomodoroPhase == "FOCUS") {
                                        pomodoroPhase = "BREAK"
                                    } else {
                                        pomodoroPhase = "FOCUS"
                                        pomodoroRound += 1
                                    }
                                    startEpochMs = t
                                    nowMs = t
                                    accumulatedPausedMs = 0L
                                    pauseStartedMs = 0L
                                    paused = false
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("pomodoro_skip_button")
                            ) {
                                Text("Skip")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val endMs = System.currentTimeMillis()
                                val extraPause = if (paused && pauseStartedMs > 0L) (endMs - pauseStartedMs).coerceAtLeast(0L) else 0L
                                val totalPaused = accumulatedPausedMs + extraPause
                                val shouldLog = !usePomodoro || pomodoroPhase == "FOCUS"
                                val mins = StudyAnalyticsHelper.computeDurationMinutes(startEpochMs, endMs, totalPaused)
                                if (shouldLog && mins >= 1) {
                                    onRecordSession(
                                        StudySessionRecord(
                                            subject = selectedSubject,
                                            chapter = chapter.trim(),
                                            startEpochMs = startEpochMs,
                                            endEpochMs = endMs,
                                            breakMinutes = (totalPaused / 60_000L).toInt(),
                                            durationMinutes = mins,
                                            mode = if (usePomodoro) "Pomodoro Focus #$pomodoroRound" else mode
                                        )
                                    )
                                }
                                running = false
                                paused = false
                                startEpochMs = 0L
                                accumulatedPausedMs = 0L
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("study_timer_end_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, tint = NextraRose)
                            Spacer(Modifier.width(6.dp))
                            Text(if (usePomodoro && pomodoroPhase == "BREAK") "End" else "End & Save", color = NextraRose)
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Real Study Analytics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudyMiniStat("Today", "${stats.todayMinutes}m", NextraCyan, Modifier.weight(1f))
                    StudyMiniStat("Week", "${stats.weekMinutes}m", NextraEmerald, Modifier.weight(1f))
                    StudyMiniStat("Month", "${stats.monthMinutes}m", NextraViolet, Modifier.weight(1f))
                    StudyMiniStat("Year", "${stats.yearMinutes}m", NextraAmber, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Daily Goal: ${stats.todayMinutes} / ${prefs.dailyTargetMinutes} min (${stats.dailyGoalPercent}%) • Streak: ${stats.streakDays} day(s)",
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
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Log Manual Study Session", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualMinutesText,
                        onValueChange = { s -> manualMinutesText = s.filter { it.isDigit() }.take(3) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val mins = manualMinutesText.toIntOrNull()?.coerceIn(1, 720) ?: return@OutlinedButton
                            val end = System.currentTimeMillis()
                            onRecordSession(
                                StudySessionRecord(
                                    subject = selectedSubject,
                                    chapter = chapter.trim(),
                                    startEpochMs = end - mins * 60_000L,
                                    endEpochMs = end,
                                    durationMinutes = mins,
                                    mode = "Manual Log"
                                )
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("study_manual_log_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Save Log")
                    }
                }
            }
        }

        if (sessions.isNotEmpty()) {
            item { Text("Recent Study Sessions (${sessions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(sessions.take(20), key = { it.docId.ifBlank { "${it.startEpochMs}_${it.subject}" } }) { s ->
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${s.durationMinutes} min • ${s.mode}${if (s.chapter.isNotBlank()) " • ${s.chapter}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (s.docId.isNotBlank()) {
                            IconButton(onClick = { onDeleteSession(s.docId) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete session", tint = NextraRose)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No study sessions recorded yet. Start the live timer above or log your first session — all progress is computed strictly from your real saved sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun StudyAlarmsTab(
    prefs: StudyPreferences,
    alarms: List<StudyAlarmRecord>,
    onSaveAlarm: (StudyAlarmRecord, (StudyAlarmRecord) -> Unit) -> Unit,
    onDeleteAlarm: (StudyAlarmRecord) -> Unit
) {
    val context = LocalContext.current
    val subjects = remember(prefs) { StudyCatalog.subjectsFor(prefs) }
    var subject by remember(prefs.activeSubject) { mutableStateOf(prefs.activeSubject.ifBlank { subjects.first() }) }
    var chapter by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(6) }
    var minute by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(45) }
    var snooze by remember { mutableIntStateOf(10) }
    var notifPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifPermissionGranted = granted
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraAmber.copy(alpha = 0.6f)) {
                    Text("Notification Permission Required", style = MaterialTheme.typography.titleSmall, color = NextraAmber, fontWeight = FontWeight.Bold)
                    Text(
                        "Enable notifications so your Android study alarms can alert you with snooze actions.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("Allow Notifications")
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraAmber.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AlarmAdd, contentDescription = null, tint = NextraAmber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Create Study Alarm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Uses Android idle-safe reminder scheduling (no restricted permissions). Exact timing may vary slightly under battery saver.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects) { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Chapter / Focus (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Hour: %02d".format(hour), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("-1h") }
                    TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1h") }
                    Spacer(Modifier.width(8.dp))
                    Text("Min: %02d".format(minute), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("-5m") }
                    TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("+5m") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 45, 60, 90).forEach { d ->
                        FilterChip(selected = duration == d, onClick = { duration = d }, label = { Text("${d}m") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                GradientButton(
                    text = "Save & Schedule Alarm (%02d:%02d)".format(hour, minute),
                    onClick = {
                        if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val alarm = StudyAlarmRecord(
                            subject = subject,
                            chapter = chapter.trim(),
                            hour = hour,
                            minute = minute,
                            durationMinutes = duration,
                            snoozeMinutes = snooze,
                            enabled = true
                        )
                        onSaveAlarm(alarm) { saved ->
                            StudyAlarmScheduler.schedule(context, saved)
                        }
                    },
                    testTag = "study_save_alarm_button",
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Rounded.Alarm, contentDescription = null, tint = Color.White) }
                )
            }
        }

        if (alarms.isNotEmpty()) {
            item { Text("Your Study Alarms (${alarms.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(alarms, key = { it.docId.ifBlank { "${it.alarmCode}" } }) { alarm ->
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(alarm.formattedTime(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = NextraAmber)
                            Text(
                                "${alarm.subject} • ${alarm.durationMinutes} min${if (alarm.chapter.isNotBlank()) " • ${alarm.chapter}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = alarm.enabled,
                            onCheckedChange = { enabled ->
                                val updated = alarm.copy(enabled = enabled)
                                onSaveAlarm(updated) { saved ->
                                    StudyAlarmScheduler.schedule(context, saved)
                                }
                            }
                        )
                        IconButton(onClick = {
                            StudyAlarmScheduler.cancel(context, alarm.alarmCode)
                            onDeleteAlarm(alarm)
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete alarm", tint = NextraRose)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudyNotesAndTestsTab(
    prefs: StudyPreferences,
    notes: List<StudyNoteRecord>,
    testResults: List<StudyTestResultRecord>,
    examState: AiTaskState,
    examQuestions: List<GeneratedExamQuestion>,
    onSaveNote: (StudyNoteRecord) -> Unit,
    onDeleteNote: (String) -> Unit,
    onGenerateTest: (subject: String, difficulty: String, lang: String) -> Unit,
    onRecordTestResult: (StudyTestResultRecord) -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableIntStateOf(0) } // 0=Notes & Notebook, 1=Tests & Results
    var search by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }

    var newTitle by remember { mutableStateOf("") }
    var newSubject by remember(prefs.activeSubject) { mutableStateOf(prefs.activeSubject.ifBlank { "Science" }) }
    var newContent by remember { mutableStateOf("") }

    var testDifficulty by remember { mutableStateOf("Intermediate") }
    val selectedOptions = remember(examQuestions) { mutableStateMapOf<Int, Int>() }
    var submitted by remember(examQuestions) { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Notebook (${notes.size})") })
                FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Study Tests (${testResults.size})") })
            }
        }

        if (mode == 0) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Add Manual Note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Note Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = newContent, onValueChange = { newContent = it }, label = { Text("Write notes, formulas, or revision points...") }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6)
                    Spacer(Modifier.height(8.dp))
                    GradientButton(
                        text = "Save to Cloud Notebook",
                        onClick = {
                            if (newContent.isNotBlank()) {
                                onSaveNote(StudyNoteRecord(subject = newSubject, chapter = prefs.activeChapter, noteType = "Detailed Notes", title = newTitle.ifBlank { "$newSubject Note" }, content = newContent))
                                newTitle = ""
                                newContent = ""
                            }
                        },
                        enabled = newContent.isNotBlank(),
                        testTag = "study_save_manual_note_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search notes...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    FilterChip(selected = favOnly, onClick = { favOnly = !favOnly }, label = { Text("Favorites") })
                }
            }

            val filtered = notes.filter { n ->
                val matchesFav = !favOnly || n.favorite
                val q = search.trim().lowercase()
                val matchesQ = q.isEmpty() || n.title.lowercase().contains(q) || n.subject.lowercase().contains(q) || n.content.lowercase().contains(q)
                matchesFav && matchesQ
            }

            if (filtered.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No saved notes yet. Ask your Personal AI Teacher to explain a topic and tap 'Save Notes', or write one above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.docId.ifBlank { it.title + it.updatedEpochMs } }) { note ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.35f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${note.subject} • ${note.noteType}", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                            }
                            IconButton(onClick = { onSaveNote(note.copy(favorite = !note.favorite)) }) {
                                Icon(if (note.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = "Toggle favorite", tint = if (note.favorite) NextraRose else Color.White)
                            }
                            IconButton(onClick = { onSpeak(note.content) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read note aloud slowly", tint = NextraEmerald)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(note.content.take(420), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            item {
                                OutlinedButton(
                                    onClick = {
                                        NextraExporter.exportStudyNotePdf(context, note.title, note.subject, note.chapter, note.noteType, note.content)
                                            .onSuccess { file -> NextraExporter.shareFile(context, file, "application/pdf", "Export Study Notes PDF") }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF")
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        NextraExporter.exportStudyNoteDocx(context, note.title, note.subject, note.chapter, note.noteType, note.content)
                                            .onSuccess { file ->
                                                NextraExporter.shareFile(
                                                    context,
                                                    file,
                                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                    "Export Study Notes DOCX"
                                                )
                                            }
                                    },
                                    modifier = Modifier.testTag("export_note_docx")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("DOCX")
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        NextraExporter.exportTextOrJson(context, "nextra_note_${System.currentTimeMillis()}.txt", "${note.title}\n${note.subject}\n\n${note.content}")
                                            .onSuccess { file -> NextraExporter.shareFile(context, file, "text/plain", "Export Study Notes TXT") }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("TXT")
                                }
                            }
                            if (note.docId.isNotBlank()) {
                                item {
                                    IconButton(onClick = { onDeleteNote(note.docId) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", tint = NextraRose)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Study MCQ & Revision Test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Subject: ${prefs.activeSubject} • ${prefs.contextSummary()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Beginner", "Intermediate", "Advanced").forEach { d ->
                            FilterChip(selected = testDifficulty == d, onClick = { testDifficulty = d }, label = { Text(d) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val loading = examState is AiTaskState.Loading
                    GradientButton(
                        text = if (loading) "Generating Test..." else "Generate 5-Question Test",
                        onClick = {
                            onGenerateTest("${prefs.contextSummary()} — ${prefs.activeSubject}", testDifficulty, prefs.explanationLanguage)
                        },
                        enabled = !loading,
                        testTag = "study_generate_test_button",
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            else Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White)
                        }
                    )
                }
            }

            if (examQuestions.isNotEmpty()) {
                items(examQuestions.size) { idx ->
                    val q = examQuestions[idx]
                    val picked = selectedOptions[idx]
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Q${idx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        q.options.forEachIndexed { oIdx, opt ->
                            val isSelected = picked == oIdx
                            val isCorrect = submitted && oIdx == q.answerIndex
                            val isWrongPick = submitted && isSelected && oIdx != q.answerIndex
                            val border = when {
                                isCorrect -> NextraEmerald
                                isWrongPick -> NextraRose
                                isSelected -> NextraCyan
                                else -> MaterialTheme.colorScheme.outline
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = border.copy(alpha = if (isCorrect || isWrongPick || isSelected) 0.16f else 0.04f),
                                border = BorderStroke(1.dp, border),
                                onClick = { if (!submitted) selectedOptions[idx] = oIdx }
                            ) {
                                Text(opt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                            }
                        }
                        if (submitted && q.explanation.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = NextraCyan)
                        }
                    }
                }
                item {
                    if (!submitted) {
                        GradientButton(
                            text = "Submit & Grade Test",
                            onClick = {
                                submitted = true
                                val score = examQuestions.indices.count { selectedOptions[it] == examQuestions[it].answerIndex }
                                val weak = examQuestions.indices
                                    .filter { selectedOptions[it] != examQuestions[it].answerIndex }
                                    .map { examQuestions[it].topicTag.ifBlank { prefs.activeSubject } }
                                    .distinct()
                                onRecordTestResult(
                                    StudyTestResultRecord(
                                        subject = prefs.activeSubject,
                                        chapter = prefs.activeChapter,
                                        testType = "MCQ ($testDifficulty)",
                                        score = score,
                                        total = examQuestions.size,
                                        weakTopics = weak
                                    )
                                )
                            },
                            enabled = selectedOptions.size == examQuestions.size,
                            testTag = "study_submit_test_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        val score = examQuestions.indices.count { selectedOptions[it] == examQuestions[it].answerIndex }
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.6f)) {
                            Text("Score: $score / ${examQuestions.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = NextraEmerald)
                            Text("Result saved to your cloud Study Academy records.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (testResults.isNotEmpty()) {
                item { Text("Saved Test History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                items(testResults.take(15), key = { it.docId.ifBlank { "${it.timestampEpochMs}" } }) { r ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${r.score}/${r.total} • ${r.testType}${if (r.weakTopics.isNotEmpty()) " • Weak: ${r.weakTopics.joinToString()}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill("${r.percent}%", if (r.percent >= 70) NextraEmerald else NextraAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudyMiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
