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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.InterviewSessionDoc
import com.example.data.LanguageLesson
import com.example.data.ResumeDoc
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.NextraLogoMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraViolet

/**
 * Beginner-friendly home dashboard prioritizing the 6 core learning journeys in clear order:
 * 1. AI Interview
 * 2. Language Learning
 * 3. Resume Builder
 * 4. My Study Plan
 * 5. AI Chat
 * 6. My Progress
 * Advanced controls (Voice Studio, Characters, Docs, Admin Monitor) stay tucked neatly below.
 */
@Composable
fun DashboardScreen(
    profile: UserProfile?,
    lessons: List<LanguageLesson>,
    interviews: List<InterviewSessionDoc>,
    resumes: List<ResumeDoc>,
    usageCount: Int,
    onOpenAcademy: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenInterview: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenCharacters: () -> Unit,
    onOpenResume: () -> Unit,
    onOpenCareer: () -> Unit,
    onOpenDocs: () -> Unit,
    onOpenLiveCall: () -> Unit = {},
    onOpenSmartHub: (tab: Int) -> Unit = {},
    onOpenStudyAcademy: (tab: Int) -> Unit = {},
    onOpenCodingStudio: () -> Unit = {}
) {
    var showProgressDetail by remember { mutableStateOf(false) }

    val completedLessons = remember(lessons) { lessons.count { it.completed } }
    val completedInterviews = remember(interviews) { interviews.filter { it.status == "COMPLETED" } }
    val avgInterviewScore = remember(completedInterviews) {
        if (completedInterviews.isEmpty()) null
        else completedInterviews.map { it.estimatedScore }.average().toInt()
    }
    val greetingName = remember(profile?.displayName) {
        profile?.displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "Learner"
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Friendly clean header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NextraLogoMark(size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hi, $greetingName",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "What would you like to practice today?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = profile?.cefrLevel ?: "A1",
                        color = NextraCyan
                    )
                }
            }

            // Complete Study Academy hero card (Class 1-12, College, Exams, Slow 0.85x AI Teacher)
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().testTag("home_card_study_academy"),
                    borderColor = ElectricBlue.copy(alpha = 0.72f),
                    contentPadding = PaddingValues(16.dp),
                    onClick = { onOpenStudyAcademy(0) }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(52.dp),
                                shape = CircleShape,
                                color = ElectricBlue.copy(alpha = 0.22f),
                                border = BorderStroke(1.5.dp, NextraCyan)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = "Open Study Academy",
                                        tint = NextraCyan,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Study Academy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill("Natural Voice", NextraCyan)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Class 1–12 • College • Exams • Patient AI Teacher & Notes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open Study Academy",
                                tint = NextraCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudyShortcutPill("AI Teacher", "study_shortcut_teacher", NextraEmerald, Modifier.weight(1f)) {
                                onOpenStudyAcademy(1)
                            }
                            StudyShortcutPill("Timer", "study_shortcut_timer", NextraCyan, Modifier.weight(1f)) {
                                onOpenStudyAcademy(2)
                            }
                            StudyShortcutPill("Alarms", "study_shortcut_alarms", NextraAmber, Modifier.weight(1f)) {
                                onOpenStudyAcademy(3)
                            }
                            StudyShortcutPill("Notes", "study_shortcut_notes", NextraViolet, Modifier.weight(1f)) {
                                onOpenStudyAcademy(4)
                            }
                        }
                    }
                }
            }

            // Advanced Coding Studio hero card (Multi-file IDE, Sandboxed Web Preview, AI Debugger)
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().testTag("home_card_coding_studio"),
                    borderColor = NextraViolet.copy(alpha = 0.72f),
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenCodingStudio
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = CircleShape,
                            color = NextraViolet.copy(alpha = 0.2f),
                            border = BorderStroke(1.5.dp, NextraViolet)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Code,
                                    contentDescription = "Open Advanced Coding Studio",
                                    tint = NextraViolet,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Coding Studio IDE",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                StatusPill("24 Langs", NextraViolet)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Multi-file editor • Live Web Preview • Syntax checks • ZIP export",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open Coding Studio",
                            tint = NextraViolet,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Live AI Voice Call hero banner (hands-free natural male/female voice)
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp).testTag("home_card_live_call"),
                    borderColor = NextraEmerald.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenLiveCall
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = CircleShape,
                            color = NextraEmerald.copy(alpha = 0.2f),
                            border = BorderStroke(1.5.dp, NextraEmerald)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Start Live AI Voice Call",
                                    tint = NextraEmerald,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Live AI Voice Call",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                StatusPill("Male / Female", NextraEmerald)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Talk live like a real human & learn anything hands-free",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open Live AI Voice Call",
                            tint = NextraEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // NEXTRA Smart Hub quick-launch 2x2 grid
            item {
                Text(
                    text = "NEXTRA Smart Hub",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NextraCyan,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartHubMiniCard(
                        title = "Problem Solver",
                        subtitle = "Text + Photo Vision",
                        icon = Icons.Rounded.Psychology,
                        accent = NextraCyan,
                        testTag = "home_card_solver",
                        onClick = { onOpenSmartHub(0) },
                        modifier = Modifier.weight(1f)
                    )
                    SmartHubMiniCard(
                        title = "Coding Academy",
                        subtitle = "13 language tracks",
                        icon = Icons.Rounded.Code,
                        accent = NextraViolet,
                        testTag = "home_card_coding",
                        onClick = { onOpenSmartHub(1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartHubMiniCard(
                        title = "Mock Exams",
                        subtitle = "Auto-scored MCQs",
                        icon = Icons.Rounded.Quiz,
                        accent = NextraAmber,
                        testTag = "home_card_exams",
                        onClick = { onOpenSmartHub(2) },
                        modifier = Modifier.weight(1f)
                    )
                    SmartHubMiniCard(
                        title = "Research & Notes",
                        subtitle = "Summaries & notes",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        accent = NextraEmerald,
                        testTag = "home_card_research",
                        onClick = { onOpenSmartHub(3) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 1. AI Interview
            item {
                BeginnerFeatureButton(
                    numberBadge = "1",
                    title = "AI Interview",
                    subtitle = "Practice real job interviews with voice & instant feedback",
                    icon = Icons.Rounded.RecordVoiceOver,
                    accent = NextraViolet,
                    tag = "home_card_interview",
                    onClick = onOpenInterview
                )
            }

            // 2. Language Learning
            item {
                BeginnerFeatureButton(
                    numberBadge = "2",
                    title = "Language Learning",
                    subtitle = "Learn English, Hindi & more step by step from beginner",
                    icon = Icons.Rounded.Translate,
                    accent = NextraCyan,
                    tag = "home_card_language",
                    onClick = onOpenAcademy
                )
            }

            // 3. Resume Builder
            item {
                BeginnerFeatureButton(
                    numberBadge = "3",
                    title = "Resume Builder",
                    subtitle = "Create ATS-friendly PDF & Word resumes in minutes",
                    icon = Icons.Rounded.Description,
                    accent = NextraEmerald,
                    tag = "home_card_resume",
                    onClick = onOpenResume
                )
            }

            // 4. My Study Plan
            item {
                BeginnerFeatureButton(
                    numberBadge = "4",
                    title = "My Study Plan",
                    subtitle = "Daily goals and a personal roadmap built from your progress",
                    icon = Icons.Rounded.School,
                    accent = NextraAmber,
                    tag = "home_card_study_plan",
                    onClick = onOpenCareer
                )
            }

            // 5. AI Chat
            item {
                BeginnerFeatureButton(
                    numberBadge = "5",
                    title = "AI Chat",
                    subtitle = "Talk freely with fast streaming replies and natural voice",
                    icon = Icons.Rounded.Forum,
                    accent = ElectricBlue,
                    tag = "home_card_chat",
                    onClick = onOpenChat
                )
            }

            // 6. My Progress
            item {
                BeginnerFeatureButton(
                    numberBadge = "6",
                    title = "My Progress",
                    subtitle = "$completedLessons lessons • ${completedInterviews.size} interviews • ${resumes.size} resumes",
                    icon = Icons.Rounded.Insights,
                    accent = NextraCyan,
                    tag = "home_card_progress",
                    onClick = { showProgressDetail = !showProgressDetail }
                )
            }

            if (showProgressDetail) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = NextraCyan.copy(alpha = 0.45f)
                    ) {
                        Text(
                            "Your Progress Summary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProgressStatTile(
                                label = "Lessons",
                                value = "$completedLessons/${lessons.size}",
                                color = NextraCyan,
                                modifier = Modifier.weight(1f)
                            )
                            ProgressStatTile(
                                label = "Interviews",
                                value = "${completedInterviews.size}",
                                color = NextraViolet,
                                modifier = Modifier.weight(1f)
                            )
                            ProgressStatTile(
                                label = "Avg Score",
                                value = avgInterviewScore?.let { "$it%" } ?: "--",
                                color = NextraEmerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        val lessonRatio = if (lessons.isNotEmpty()) {
                            (completedLessons.toFloat() / lessons.size.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Text(
                            "Lesson completion (${(lessonRatio * 100).toInt()}%) • $usageCount AI actions recorded",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { lessonRatio },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = NextraCyan,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }
            }

            // More Tools & Advanced Settings (keeps dashboard uncluttered)
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "More Tools & Settings",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactToolButton(
                        label = "Voice Studio",
                        icon = Icons.Rounded.GraphicEq,
                        onClick = onOpenVoiceStudio,
                        modifier = Modifier.weight(1f),
                        testTag = "home_tool_voices"
                    )
                    CompactToolButton(
                        label = "Characters",
                        icon = Icons.Rounded.Groups,
                        onClick = onOpenCharacters,
                        modifier = Modifier.weight(1f),
                        testTag = "home_tool_characters"
                    )
                }
            }
            item {
                CompactToolButton(
                    label = "Documents",
                    icon = Icons.AutoMirrored.Rounded.Article,
                    onClick = onOpenDocs,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_tool_docs"
                )
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun BeginnerFeatureButton(
    numberBadge: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).testTag(tag),
        borderColor = accent.copy(alpha = 0.42f),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = numberBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open $title",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ProgressStatTile(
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
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactToolButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1)
    }
}

@Composable
private fun SmartHubMiniCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.heightIn(min = 84.dp).testTag(testTag),
        borderColor = accent.copy(alpha = 0.5f),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StudyShortcutPill(
    label: String,
    testTag: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        onClick = onClick
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}


