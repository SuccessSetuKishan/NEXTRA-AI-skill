package com.example.ui.screens

import android.view.Choreographer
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.NextraPerformanceMonitor
import com.example.data.InterviewSessionDoc
import com.example.data.LanguageLesson
import com.example.data.NextraCatalog
import com.example.data.ResumeDoc
import com.example.data.UsageLog
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet

/**
 * Operations, Admin Overview & Real Performance Monitoring Console.
 *
 * SECURITY BOUNDARY:
 * - Zero hardcoded passwords or client-side admin credentials are embedded in this APK.
 * - Cross-user Admin operations require server-side verification (Firebase Admin SDK Custom Claims
 *   or a dedicated FastAPI/PostgreSQL backend with bcrypt password hashes in env vars).
 * - Every metric displayed here is measured in real time from this session (no fabricated stats).
 */
@Composable
fun AdminMonitoringScreen(
    profile: UserProfile?,
    lessons: List<LanguageLesson>,
    interviews: List<InterviewSessionDoc>,
    resumes: List<ResumeDoc>,
    usageLogs: List<UsageLog>,
    aiSpeedMode: String,
    deviceVoiceCount: Int,
    onAiSpeedModeChange: (String) -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onBack: () -> Unit
) {
    val perf by NextraPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var feedbackNote by remember { mutableStateOf("") }
    var feedbackSavedMsg by remember { mutableStateOf<String?>(null) }

    // Real live FPS measurement via Choreographer while this monitor is visible
    DisposableEffect(Unit) {
        val choreographer = Choreographer.getInstance()
        var frameCount = 0
        var windowStartNs = System.nanoTime()
        var running = true
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!running) return
                frameCount++
                val elapsedNs = frameTimeNanos - windowStartNs
                if (elapsedNs >= 1_000_000_000L) {
                    val fps = frameCount * (1_000_000_000f / elapsedNs.toFloat())
                    NextraPerformanceMonitor.recordFps(fps)
                    frameCount = 0
                    windowStartNs = frameTimeNanos
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose {
            running = false
            choreographer.removeFrameCallback(callback)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Admin Panel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("NEXTRA SKILL • Live monitoring & controls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill("LIVE", NextraEmerald)
            }

            // Matching User Panel | Admin Panel switcher
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_switch_user"),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        onClick = onBack
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("User Panel", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_switch_admin"),
                        shape = RoundedCornerShape(10.dp),
                        color = NextraViolet,
                        onClick = {}
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Admin Panel", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent, contentColor = Color.White) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Performance", color = Color.White) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Modules", color = Color.White) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Security", color = Color.White) })
            }

            when (tab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Live AI & Audio Latency", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile("Last TTFT", perf.lastTtftMs?.let { "${it}ms" } ?: "--", NextraCyan, Modifier.weight(1f))
                                MetricTile("Avg Total AI", perf.avgTotalAiMs?.let { "${it}ms" } ?: "--", NextraViolet, Modifier.weight(1f))
                                MetricTile("First Audio", perf.lastFirstAudioMs?.let { "${it}ms" } ?: "--", NextraEmerald, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile("Audio Fails", "${perf.audioFailureCount}", if (perf.audioFailureCount > 0) NextraRose else NextraEmerald, Modifier.weight(1f))
                                MetricTile("Fallbacks", "${perf.audioFallbackCount}", if (perf.audioFallbackCount > 0) NextraAmber else NextraCyan, Modifier.weight(1f))
                                MetricTile("API/DB Errs", "${perf.aiErrorCount + perf.firestoreErrorCount}", if (perf.aiErrorCount + perf.firestoreErrorCount > 0) NextraRose else NextraEmerald, Modifier.weight(1f))
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = NextraViolet, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Live Rendering & Memory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile("Frame Rate", perf.currentFps?.let { "${it.toInt()} fps" } ?: "Measuring", NextraCyan, Modifier.weight(1f))
                                MetricTile("Heap Used", "${perf.usedMemoryMb} MB", NextraViolet, Modifier.weight(1f))
                                MetricTile("Heap Max", "${perf.maxMemoryMb} MB", NextraEmerald, Modifier.weight(1f))
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("AI Speed Routing Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Fast Mode uses gemini-3.5-flash-lite (MINIMAL thinking) for quick replies. Balanced uses gemini-4-hydrogen first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = aiSpeedMode == "FAST",
                                    onClick = { onAiSpeedModeChange("FAST") },
                                    label = { Text("Fast (Low Latency)") },
                                    modifier = Modifier.testTag("admin_speed_fast_chip")
                                )
                                FilterChip(
                                    selected = aiSpeedMode == "BALANCED",
                                    onClick = { onAiSpeedModeChange("BALANCED") },
                                    label = { Text("Balanced (Deep)") },
                                    modifier = Modifier.testTag("admin_speed_balanced_chip")
                                )
                            }
                        }
                    }
                    item {
                        Text("Recent Real AI Calls (${perf.latencyHistory.size})", style = MaterialTheme.typography.titleSmall)
                    }
                    if (perf.latencyHistory.isEmpty()) {
                        item {
                            Text(
                                "Send a message or start an interview to measure real TTFT and response times.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(perf.latencyHistory, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, (if (s.ok) NextraCyan else NextraRose).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${s.feature} • ${s.model}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("${s.timestamp} • TTFT ${s.ttftMs}ms • Total ${s.totalMs}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(if (s.ok) "OK" else "ERR", if (s.ok) NextraEmerald else NextraRose)
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraAmber.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NextraAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Owner-Scoped Data View", style = MaterialTheme.typography.titleSmall, color = NextraAmber)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "This Android build enforces strict per-user Firestore rules. Cross-user admin management requires a separate server backend with Firebase Admin Custom Claims.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val modules = listOf(
                        "1. Analytics Dashboard" to "${lessons.size} lessons • ${interviews.size} interviews • ${resumes.size} resumes • ${usageLogs.size} AI logs (your account)",
                        "2. User Management" to "Signed-in: ${profile?.email ?: "Unknown"} (multi-user CRUD requires backend admin SDK)",
                        "3. Interview Management" to "${interviews.count { it.status == "COMPLETED" }} evaluated • ${NextraCatalog.interviewCategories.size} categories configured",
                        "4. Language Management" to "${NextraCatalog.supportedLanguages.size} languages • CEFR A1–C2 active",
                        "5. Resume Templates" to "Standard, Modern, Fresher, Government & International templates ready",
                        "6. AI Model Settings" to "Active speed mode: $aiSpeedMode (switch in Performance tab)",
                        "7. Voice Settings" to "$deviceVoiceCount on-device voices detected + Gemini AI TTS",
                        "8. API Usage & Cost" to "${usageLogs.size} logged runs • ${perf.totalAiCalls} this session",
                        "9. Chat Performance" to "Avg TTFT: ${perf.avgTtftMs?.let { "${it}ms" } ?: "No samples yet"}",
                        "10. Subscriptions" to "Current tier: ${profile?.planTier ?: "FREE"}",
                        "11. Notifications" to "In-app snackbar status alerts active (server push requires FCM backend)",
                        "12. Feedback Queue" to "Use the local audit note box below to log issues",
                        "13. Security Logs" to "${perf.auditEvents.size} live runtime events captured",
                        "14. Website Management" to "Managed outside Android APK in your separate web deployment"
                    )
                    items(modules) { (title, detail) ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onOpenVoiceStudio,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open Voice Studio Controls") }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Log Feedback / Issue Note", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = feedbackNote,
                                onValueChange = { feedbackNote = it },
                                placeholder = { Text("Describe a bug or improvement...") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (feedbackNote.isNotBlank()) {
                                        NextraPerformanceMonitor.recordAuditEvent("USER_FEEDBACK", feedbackNote.trim())
                                        feedbackNote = ""
                                        feedbackSavedMsg = "Logged to session audit trail."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Submit Feedback Note") }
                            feedbackSavedMsg?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(it, style = MaterialTheme.typography.labelSmall, color = NextraEmerald)
                            }
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = NextraEmerald, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Security & Auth Architecture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "• No admin email, username, or password is hardcoded inside the Android APK.\n" +
                                    "• User sessions use Google Sign-In via Jetpack Credential Manager.\n" +
                                    "• Firestore security rules enforce strict owner-only read/write isolation.\n" +
                                    "• To enable full multi-user Super Admin login with RBAC, rate limiting, and forced password rotation, deploy a dedicated backend (e.g., FastAPI + PostgreSQL or Cloud Functions) configured via server-side environment secrets (SUPER_ADMIN_EMAIL, Argon2id/bcrypt hash) and Firebase Admin Custom Claims (role == \"admin\").",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item {
                        Text("Live Audit & Security Events (${perf.auditEvents.size})", style = MaterialTheme.typography.titleSmall)
                    }
                    if (perf.auditEvents.isEmpty()) {
                        item {
                            Text(
                                "No errors, retries, or audit events logged yet in this session.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NextraEmerald
                            )
                        }
                    } else {
                        items(perf.auditEvents, key = { it.id }) { evt ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(evt.category, style = MaterialTheme.typography.labelSmall, color = NextraCyan, fontWeight = FontWeight.Bold)
                                        Text(evt.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(evt.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
