package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.AtsAnalysisResult
import com.example.data.GeneratedResumeData
import com.example.data.NextraCatalog
import com.example.data.ResumeDoc
import com.example.data.UserProfile
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.AiTaskState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeStudioScreen(
    profile: UserProfile?,
    resumes: List<ResumeDoc>,
    aiState: AiTaskState,
    atsResult: AtsAnalysisResult?,
    onSaveResume: (ResumeDoc) -> Unit,
    onDeleteResume: (String) -> Unit,
    onImproveSummary: (ResumeDoc, (String) -> Unit) -> Unit,
    onAnalyzeAts: (ResumeDoc, String, (ResumeDoc) -> Unit) -> Unit,
    onImproveExperience: (ResumeDoc, (String) -> Unit) -> Unit = { _, _ -> },
    onBuildCompleteResume: (role: String, level: String, facts: String, templateId: String, onBuilt: (GeneratedResumeData) -> Unit) -> Unit = { _, _, _, _, _ -> },
    missingChecklist: List<String> = emptyList()
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) } // 0=Editor, 1=Preview, 2=ATS & JD

    var draft by remember(resumes.size) {
        mutableStateOf(
            resumes.firstOrNull() ?: ResumeDoc(
                title = "Primary Resume",
                templateId = "modern",
                fullName = profile?.displayName.orEmpty(),
                headline = profile?.headline.orEmpty(),
                email = profile?.email.orEmpty(),
                languages = profile?.let { "${it.targetLanguage}, ${it.explanationLanguage}" }.orEmpty()
            )
        )
    }
    var jdInput by remember(draft.id) { mutableStateOf(draft.lastJobDescription) }
    var exportNotice by remember { mutableStateOf<String?>(null) }
    var builderRole by remember { mutableStateOf(draft.headline.ifBlank { "Software Engineer" }) }
    var builderLevel by remember { mutableStateOf("Fresher") }
    var builderFacts by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                SectionHeader(
                    title = "Resume Builder Studio",
                    subtitle = "Multi-version editor, live A4 preview & ATS estimate"
                )
                if (resumes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(resumes, key = { it.id }) { res ->
                            FilterChip(
                                selected = draft.id == res.id,
                                onClick = { draft = res },
                                label = { Text(res.title.take(18)) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = draft.id.isBlank(),
                                onClick = {
                                    draft = ResumeDoc(
                                        title = "Resume v${resumes.size + 1}",
                                        templateId = "modern",
                                        fullName = profile?.displayName.orEmpty(),
                                        email = profile?.email.orEmpty()
                                    )
                                },
                                label = { Text("+ New") }
                            )
                        }
                    }
                }
            }

            PrimaryTabRow(
                selectedTabIndex = subTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Edit") })
                Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Preview") })
                Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("ATS & JD") })
            }

            when (subTab) {
                0 -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { DisclaimerBanner(stringResource(R.string.disclaimer_facts)) }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.45f)) {
                            Text("AI Build Complete Resume", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Enter your target role and a few real facts — AI structures every section automatically with [Placeholder] markers for anything missing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            ResumeField("Target Role", builderRole) { builderRole = it }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("Fresher", "1-3 Years", "3-7 Years", "Senior / Lead")) { lvl ->
                                    FilterChip(selected = builderLevel == lvl, onClick = { builderLevel = lvl }, label = { Text(lvl) })
                                }
                            }
                            ResumeField(
                                "Your real education, skills, projects & experience",
                                builderFacts,
                                minLines = 3
                            ) { builderFacts = it }
                            Spacer(Modifier.height(8.dp))
                            val building = aiState is AiTaskState.Loading
                            GradientButton(
                                text = if (building) "Building Resume..." else "AI Build Complete Resume",
                                onClick = {
                                    onBuildCompleteResume(builderRole, builderLevel, builderFacts, draft.templateId) { built ->
                                        draft = draft.copy(
                                            headline = built.headline.ifBlank { draft.headline },
                                            summary = built.summary.ifBlank { draft.summary },
                                            experience = built.experience.ifBlank { draft.experience },
                                            education = built.education.ifBlank { draft.education },
                                            skills = built.skills.ifBlank { draft.skills },
                                            projects = built.projects.ifBlank { draft.projects },
                                            certifications = built.certifications.ifBlank { draft.certifications },
                                            languages = built.languages.ifBlank { draft.languages }
                                        )
                                    }
                                },
                                enabled = !building && builderRole.isNotBlank() && builderFacts.isNotBlank(),
                                testTag = "resume_ai_build_complete_button",
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    if (building) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                                }
                            )
                            if (aiState is AiTaskState.Success) {
                                Spacer(Modifier.height(6.dp))
                                Text(aiState.text, style = MaterialTheme.typography.labelSmall, color = NextraEmerald)
                            }
                        }
                    }
                    if (missingChecklist.isNotEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraAmber.copy(alpha = 0.5f)) {
                                Text("Missing Details Checklist (fill before exporting)", style = MaterialTheme.typography.titleSmall, color = NextraAmber)
                                Spacer(Modifier.height(4.dp))
                                missingChecklist.forEach { missing ->
                                    Text("• $missing", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Template Theme", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(NextraCatalog.resumeTemplates) { (id, label) ->
                                    FilterChip(
                                        selected = draft.templateId == id,
                                        onClick = { draft = draft.copy(templateId = id) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            ResumeField("Resume Version Name", draft.title) { draft = draft.copy(title = it) }
                            ResumeField("Full Name", draft.fullName) { draft = draft.copy(fullName = it) }
                            ResumeField("Headline / Target Title", draft.headline) { draft = draft.copy(headline = it) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { ResumeField("Email", draft.email) { draft = draft.copy(email = it) } }
                                Box(Modifier.weight(1f)) { ResumeField("Phone", draft.phone) { draft = draft.copy(phone = it) } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { ResumeField("Location", draft.location) { draft = draft.copy(location = it) } }
                                Box(Modifier.weight(1f)) { ResumeField("Portfolio / URL", draft.website) { draft = draft.copy(website = it) } }
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Professional Summary", style = MaterialTheme.typography.titleSmall)
                                OutlinedButton(
                                    onClick = {
                                        onImproveSummary(draft) { generated ->
                                            draft = draft.copy(summary = generated)
                                        }
                                    },
                                    enabled = aiState !is AiTaskState.Loading,
                                    modifier = Modifier.testTag("resume_ai_summary_button")
                                ) {
                                    if (aiState is AiTaskState.Loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Polish")
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            ResumeField("Summary (confirmed facts only)", draft.summary, minLines = 3) { draft = draft.copy(summary = it) }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Experience Bullets", style = MaterialTheme.typography.labelMedium, color = NextraCyan)
                                OutlinedButton(
                                    onClick = { onImproveExperience(draft) { improved -> draft = draft.copy(experience = improved) } },
                                    enabled = aiState !is AiTaskState.Loading && draft.experience.isNotBlank(),
                                    modifier = Modifier.testTag("resume_ai_experience_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Improve")
                                }
                            }
                            ResumeField("Work Experience / Internships", draft.experience, minLines = 4) { draft = draft.copy(experience = it) }
                            ResumeField("Education", draft.education, minLines = 2) { draft = draft.copy(education = it) }
                            ResumeField("Skills (comma-separated)", draft.skills, minLines = 2) { draft = draft.copy(skills = it) }
                            ResumeField("Projects & Achievements", draft.projects, minLines = 3) { draft = draft.copy(projects = it) }
                            ResumeField("Certifications", draft.certifications, minLines = 2) { draft = draft.copy(certifications = it) }
                            ResumeField("Languages", draft.languages, minLines = 1) { draft = draft.copy(languages = it) }
                        }
                    }
                    if (aiState is AiTaskState.Error) {
                        item { Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GradientButton(
                                text = "Save Version",
                                onClick = { onSaveResume(draft) },
                                testTag = "resume_save_button",
                                modifier = Modifier.weight(1f),
                                leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                            )
                            if (draft.id.isNotBlank()) {
                                IconButton(onClick = { onDeleteResume(draft.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete resume", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }

                1 -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ResumeA4PreviewCard(draft)
                    }
                    if (exportNotice != null) {
                        item { Text(exportNotice.orEmpty(), color = NextraCyan, style = MaterialTheme.typography.bodySmall) }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GradientButton(
                                text = "Export Multi-Page PDF & Share",
                                onClick = {
                                    NextraExporter.exportResumePdf(context, draft)
                                        .onSuccess { file ->
                                            exportNotice = "PDF ready: ${file.name}"
                                            NextraExporter.shareFile(context, file, "application/pdf", "Share Resume PDF")
                                        }
                                        .onFailure { exportNotice = "PDF export failed: ${it.localizedMessage}" }
                                },
                                testTag = "resume_export_pdf_button",
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White) }
                            )
                            OutlinedButton(
                                onClick = {
                                    NextraExporter.exportResumeDocx(context, draft)
                                        .onSuccess { file ->
                                            exportNotice = "Word DOCX ready: ${file.name}"
                                            NextraExporter.shareFile(
                                                context,
                                                file,
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "Share Resume DOCX"
                                            )
                                        }
                                        .onFailure { exportNotice = "DOCX export failed: ${it.localizedMessage}" }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("resume_export_docx_button")
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Export Editable Word (.DOCX) & Share")
                            }
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { DisclaimerBanner(stringResource(R.string.disclaimer_ats)) }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Paste Target Job Description", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = jdInput,
                                onValueChange = { jdInput = it },
                                placeholder = { Text("Paste required skills, responsibilities, and qualifications...") },
                                modifier = Modifier.fillMaxWidth().testTag("resume_jd_input"),
                                minLines = 5,
                                maxLines = 10
                            )
                            Spacer(Modifier.height(12.dp))
                            GradientButton(
                                text = if (aiState is AiTaskState.Loading) "Analyzing..." else "Run ATS & JD Check",
                                onClick = {
                                    onAnalyzeAts(draft, jdInput) { updated -> draft = updated }
                                },
                                enabled = aiState !is AiTaskState.Loading,
                                testTag = "resume_run_ats_button",
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    if (aiState is AiTaskState.Loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    else Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = Color.White)
                                }
                            )
                        }
                    }
                    if (aiState is AiTaskState.Error) {
                        item { Text(aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    }
                    val score = atsResult?.estimatedScore?.toLong() ?: draft.atsScore
                    val matched = atsResult?.matchedKeywords ?: draft.atsMatchedKeywords
                    val missing = atsResult?.missingKeywords ?: draft.atsMissingKeywords
                    val summary = atsResult?.summary?.ifBlank { draft.atsSummary } ?: draft.atsSummary
                    if (score > 0L || summary.isNotBlank()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.45f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "$score",
                                        style = MaterialTheme.typography.displayLarge,
                                        color = if (score >= 75) NextraEmerald else NextraAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("/ 100 Estimated ATS Match", style = MaterialTheme.typography.titleMedium)
                                        Text("Keyword & structure estimate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (summary.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(summary, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (matched.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("Matched Keywords", style = MaterialTheme.typography.labelMedium, color = NextraEmerald)
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        matched.forEach { StatusPill(it, NextraEmerald) }
                                    }
                                }
                                if (missing.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("Missing / Recommended Skills", style = MaterialTheme.typography.labelMedium, color = NextraRose)
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        missing.forEach { StatusPill(it, NextraRose) }
                                    }
                                }
                                val qs = atsResult?.interviewQuestions.orEmpty()
                                if (qs.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Predicted Role Interview Questions", style = MaterialTheme.typography.labelMedium, color = NextraViolet)
                                    qs.forEach { q ->
                                        Text("• $q", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                                    }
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
private fun ResumeField(
    label: String,
    value: String,
    minLines: Int = 1,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        minLines = minLines,
        maxLines = if (minLines == 1) 1 else 8,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun ResumeA4PreviewCard(resume: ResumeDoc) {
    val headerBg = when (resume.templateId) {
        "corporate" -> Color(0xFF1E3A8A)
        "minimal" -> Color(0xFFF8FAFC)
        "creative" -> Color(0xFF5B21B6)
        "executive" -> Color(0xFF0F172A)
        "government" -> Color(0xFF14532D)
        "international" -> Color(0xFF0369A1)
        else -> Color(0xFF1D4ED8)
    }
    val headerText = if (resume.templateId == "minimal") Color(0xFF0F172A) else Color.White

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        shadowElevation = 4.dp
    ) {
        Column {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(20.dp)
            ) {
                Text(
                    text = resume.fullName.ifBlank { resume.title },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = headerText
                )
                Text(
                    text = resume.headline.ifBlank { "Your Target Role" },
                    style = MaterialTheme.typography.titleSmall,
                    color = headerText.copy(alpha = 0.85f)
                )
                val contact = listOf(resume.email, resume.phone, resume.location, resume.website)
                    .filter { it.isNotBlank() }
                    .joinToString("  •  ")
                if (contact.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(contact, style = MaterialTheme.typography.labelSmall, color = headerText.copy(alpha = 0.8f))
                }
            }

            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PreviewBlock("PROFESSIONAL SUMMARY", resume.summary, headerBg)
                PreviewBlock("EXPERIENCE", resume.experience, headerBg)
                PreviewBlock("EDUCATION", resume.education, headerBg)
                PreviewBlock("SKILLS", resume.skills, headerBg)
                PreviewBlock("PROJECTS", resume.projects, headerBg)
                PreviewBlock("CERTIFICATIONS", resume.certifications, headerBg)
                PreviewBlock("LANGUAGES", resume.languages, headerBg)
                if (listOf(resume.summary, resume.experience, resume.education, resume.skills).all { it.isBlank() }) {
                    Text(
                        "Fill in your sections in the Edit tab to watch your live A4 resume render here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewBlock(title: String, body: String, accent: Color) {
    if (body.isBlank()) return
    val color = if (accent == Color(0xFFF8FAFC)) Color(0xFF0F172A) else accent
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
        HorizontalDivider(color = color.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 3.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = Color(0xFF1E293B))
    }
}
