package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.NextraExporter
import com.example.data.CODING_PROJECT_MAX_CHARS
import com.example.data.CodeUndoStack
import com.example.data.CodingAiMode
import com.example.data.CodingCapability
import com.example.data.CodingCatalog
import com.example.data.CodingFile
import com.example.data.CodingPreviewBundler
import com.example.data.CodingProject
import com.example.data.CodingSyntaxHelper
import com.example.data.ConsoleLogEntry
import com.example.ui.components.DisclaimerBanner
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CodingStudioScreen(
    projects: List<CodingProject>,
    aiState: AiTaskState,
    aiOutput: String,
    onSaveProject: (CodingProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onAskAi: (mode: CodingAiMode, project: CodingProject, activeFile: CodingFile, errorLog: String, instruction: String) -> Unit,
    onCancelAi: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    savedCodes: List<com.example.data.SavedCodeItem> = emptyList(),
    codeVersions: List<com.example.data.CodeVersionEntry> = emptyList(),
    codingProgress: com.example.data.CodingProgressSummary = com.example.data.CodingProgressSummary(),
    codeFeedbackText: String = "",
    codeFeedbackLoading: Boolean = false,
    onSavePracticeCode: (String, String, String, String, String, String, Int, Int, String, String, String, Boolean, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onRenameSavedCode: (String, String) -> Unit = { _, _ -> },
    onDeleteSavedCode: (String) -> Unit = {},
    onRestoreVersion: (com.example.data.SavedCodeItem, com.example.data.CodeVersionEntry) -> Unit = { _, _ -> },
    onResolveConflict: (com.example.data.SavedCodeItem, String) -> Unit = { _, _ -> },
    onRequestCodeFeedback: (com.example.data.CodingExercise, String, String, String) -> Unit = { _, _, _, _ -> },
    onRecordCodingAttempt: (com.example.data.CodingExercise, Boolean, Int) -> Unit = { _, _, _ -> },
    onExportCodesBackup: () -> String = { "{}" }
) {
    val context = LocalContext.current
    val tabs = listOf("Files", "Editor", "Preview", "Checks", "AI Tutor", "Runtimes", "Practice & Saved")
    var selectedTab by remember { mutableIntStateOf(1) }
    var activeExercise by remember { mutableStateOf(com.example.data.CodingPracticeCatalog.guidedLessons.first()) }
    var activeSavedItem by remember { mutableStateOf<com.example.data.SavedCodeItem?>(null) }

    var activeProject by remember {
        mutableStateOf(
            projects.firstOrNull() ?: CodingCatalog.createProjectFromTemplate(CodingCatalog.starterTemplates.first())
        )
    }
    var activeFilePath by remember(activeProject.docId, activeProject.name) {
        mutableStateOf(activeProject.files.firstOrNull()?.path.orEmpty())
    }
    val activeFile = remember(activeProject, activeFilePath) {
        activeProject.files.firstOrNull { it.path == activeFilePath } ?: activeProject.files.firstOrNull()
    }

    var editorValue by remember {
        mutableStateOf(TextFieldValue(activeFile?.content.orEmpty()))
    }
    LaunchedEffect(activeFile?.path, activeProject.docId, activeProject.name) {
        val fresh = activeFile?.content.orEmpty()
        if (editorValue.text != fresh) {
            editorValue = TextFieldValue(fresh, selection = TextRange(fresh.length))
        }
    }

    val undoStack = remember(activeProject.name) { CodeUndoStack() }
    var dirty by remember { mutableStateOf(false) }

    var showSearchBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }

    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("notes.js") }
    var showRenameProjectDialog by remember { mutableStateOf(false) }
    var projectNameInput by remember { mutableStateOf(activeProject.name) }

    var previewRefreshToken by remember { mutableIntStateOf(1) }
    var viewportMode by remember { mutableStateOf("Mobile") } // Mobile | Tablet | Desktop
    val consoleLogs = remember { mutableStateListOf<ConsoleLogEntry>() }

    var selectedAiMode by remember { mutableStateOf(CodingAiMode.EXPLAIN) }
    var aiPromptText by remember { mutableStateOf("") }
    var dismissedAiProposal by remember { mutableStateOf(false) }

    val diagnostics = remember(activeFile?.path, activeFile?.languageId, editorValue.text) {
        activeFile?.let { CodingSyntaxHelper.analyze(it.path, it.languageId, editorValue.text) } ?: emptyList()
    }
    val proposedCode = remember(aiOutput, dismissedAiProposal) {
        if (dismissedAiProposal) null else CodingSyntaxHelper.extractProposedCodeBlock(aiOutput)
    }

    fun updateActiveFileContent(newText: String, pushUndo: Boolean = true) {
        val file = activeFile ?: return
        if (pushUndo) undoStack.record(file.path, file.content)
        val updatedFiles = activeProject.files.map {
            if (it.path == file.path) it.copy(content = newText) else it
        }
        activeProject = activeProject.copy(files = updatedFiles, updatedEpochMs = System.currentTimeMillis())
        dirty = true
    }

    fun saveCurrentProjectToCloud() {
        val size = activeProject.serializedLength()
        if (size > CODING_PROJECT_MAX_CHARS) {
            onShowMessage("Project exceeds Firestore 24,500-char limit ($size chars). Export ZIP or split files.")
            return
        }
        onSaveProject(activeProject)
        dirty = false
    }

    val serializedChars = remember(activeProject) { activeProject.serializedLength() }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF070D1D)),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("coding_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                title = {
                    Column {
                        Text(activeProject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        Text(
                            "${activeProject.files.size} files • ${if (dirty) "Unsaved" else "Synced"} • $serializedChars/$CODING_PROJECT_MAX_CHARS chars",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (serializedChars > CODING_PROJECT_MAX_CHARS) NextraRose else NextraCyan
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { saveCurrentProjectToCloud() },
                        modifier = Modifier.testTag("coding_save_cloud_btn")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save project to cloud", tint = if (dirty) NextraAmber else NextraEmerald)
                    }
                    IconButton(
                        onClick = {
                            val pairs = activeProject.files.map { it.path to it.content }
                            NextraExporter.exportProjectZip(context, activeProject.name, pairs)
                                .onSuccess { file ->
                                    NextraExporter.shareFile(context, file, "application/zip", "Export Coding Project ZIP")
                                }
                                .onFailure { err ->
                                    onShowMessage(err.message ?: "ZIP export failed")
                                }
                        },
                        modifier = Modifier.testTag("coding_export_zip_btn")
                    ) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = "Export project as ZIP", tint = NextraCyan)
                    }
                }
            )
        },
        containerColor = Color(0xFF050A18)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF0B1224),
                contentColor = NextraCyan,
                edgePadding = 8.dp
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = {
                            selectedTab = idx
                            if (idx == 2) {
                                previewRefreshToken += 1
                            }
                        },
                        modifier = Modifier.testTag("coding_tab_${label.lowercase().replace(" ", "_")}"),
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == idx) NextraCyan else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> { // FILES & TEMPLATES
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Active Project: ${activeProject.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Cloud storage cap: $serializedChars / $CODING_PROJECT_MAX_CHARS chars", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                                    }
                                    TextButton(onClick = {
                                        projectNameInput = activeProject.name
                                        showRenameProjectDialog = true
                                    }) { Text("Rename") }
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { showNewFileDialog = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("coding_new_file_btn")) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("New File")
                                    }
                                    OutlinedButton(onClick = { saveCurrentProjectToCloud() }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cloud Save")
                                    }
                                    if (activeProject.docId.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                onDeleteProject(activeProject.docId)
                                                activeProject = CodingCatalog.createProjectFromTemplate(CodingCatalog.starterTemplates.first())
                                                dirty = false
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = NextraRose, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete", color = NextraRose)
                                        }
                                    }
                                }
                            }
                        }

                        item { Text("Project Files (${activeProject.files.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White) }
                        items(activeProject.files, key = { it.path }) { f ->
                            val isSelected = f.path == activeFile?.path
                            val langSpec = CodingCatalog.specFor(f.languageId)
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(12.dp),
                                borderColor = if (isSelected) NextraCyan.copy(alpha = 0.7f) else null
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, tint = if (isSelected) NextraCyan else Color.White)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(f.path, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text("${langSpec.name} • ${f.content.lines().size} lines • ${langSpec.capability.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = {
                                        activeFilePath = f.path
                                        editorValue = TextFieldValue(f.content, TextRange(f.content.length))
                                        selectedTab = 1
                                    }) { Text("Edit") }
                                    if (activeProject.files.size > 1) {
                                        IconButton(onClick = {
                                            val remaining = activeProject.files.filterNot { it.path == f.path }
                                            activeProject = activeProject.copy(files = remaining)
                                            if (activeFilePath == f.path) activeFilePath = remaining.first().path
                                            dirty = true
                                        }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove file", tint = NextraRose)
                                        }
                                    }
                                }
                            }
                        }

                        if (projects.isNotEmpty()) {
                            item { Text("Saved Cloud Projects (${projects.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White) }
                            items(projects, key = { it.docId.ifBlank { it.name } }) { saved ->
                                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(saved.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                            Text("${saved.files.size} files", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                                        }
                                        TextButton(onClick = {
                                            activeProject = saved
                                            activeFilePath = saved.files.firstOrNull()?.path.orEmpty()
                                            dirty = false
                                            selectedTab = 1
                                        }) { Text("Open") }
                                    }
                                }
                            }
                        }

                        item { Text("Starter Templates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White) }
                        items(CodingCatalog.starterTemplates, key = { it.id }) { tpl ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tpl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(tpl.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(onClick = {
                                        activeProject = CodingCatalog.createProjectFromTemplate(tpl)
                                        activeFilePath = activeProject.files.first().path
                                        dirty = true
                                        consoleLogs.clear()
                                        selectedTab = 1
                                    }) { Text("Load") }
                                }
                            }
                        }
                    }
                }

                1 -> { // EDITOR
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Open file tabs
                        LazyRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(activeProject.files, key = { it.path }) { f ->
                                FilterChip(
                                    selected = f.path == activeFile?.path,
                                    onClick = {
                                        activeFilePath = f.path
                                        editorValue = TextFieldValue(f.content, TextRange(f.content.length))
                                    },
                                    label = { Text(f.path, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                                )
                            }
                        }

                        // Toolbar: Undo, Redo, Find, Diagnostics badge
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currentPath = activeFile?.path.orEmpty()
                            IconButton(
                                onClick = {
                                    val prev = undoStack.undo(currentPath, editorValue.text)
                                    if (prev != null) {
                                        editorValue = TextFieldValue(prev, TextRange(prev.length))
                                        updateActiveFileContent(prev, pushUndo = false)
                                    }
                                },
                                enabled = undoStack.canUndo(currentPath),
                                modifier = Modifier.testTag("coding_undo_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = if (undoStack.canUndo(currentPath)) Color.White else Color.Gray)
                            }
                            IconButton(
                                onClick = {
                                    val next = undoStack.redo(currentPath, editorValue.text)
                                    if (next != null) {
                                        editorValue = TextFieldValue(next, TextRange(next.length))
                                        updateActiveFileContent(next, pushUndo = false)
                                    }
                                },
                                enabled = undoStack.canRedo(currentPath),
                                modifier = Modifier.testTag("coding_redo_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (undoStack.canRedo(currentPath)) Color.White else Color.Gray)
                            }
                            IconButton(
                                onClick = { showSearchBar = !showSearchBar },
                                modifier = Modifier.testTag("coding_toggle_find_btn")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Find and replace", tint = if (showSearchBar) NextraCyan else Color.White)
                            }
                            Spacer(Modifier.weight(1f))
                            val errorCount = diagnostics.count { it.severity == "ERROR" }
                            StatusPill(
                                label = if (errorCount == 0) "0 errors" else "$errorCount error(s)",
                                color = if (errorCount == 0) NextraEmerald else NextraRose
                            )
                        }

                        if (showSearchBar) {
                            CodingSearchReplaceBar(
                                findQuery = findQuery,
                                replaceQuery = replaceQuery,
                                onFindChange = { findQuery = it },
                                onReplaceChange = { replaceQuery = it },
                                onReplaceAll = {
                                    if (findQuery.isNotEmpty()) {
                                        val replaced = editorValue.text.replace(findQuery, replaceQuery)
                                        if (replaced != editorValue.text) {
                                            editorValue = TextFieldValue(replaced, TextRange(replaced.length))
                                            updateActiveFileContent(replaced)
                                            onShowMessage("Replaced all matches.")
                                        }
                                    }
                                },
                                onClose = { showSearchBar = false }
                            )
                        }

                        LineNumberedCodeEditor(
                            value = editorValue,
                            onValueChange = { updated ->
                                val textChanged = updated.text != editorValue.text
                                editorValue = updated
                                if (textChanged) updateActiveFileContent(updated.text)
                            },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 4.dp)
                        )

                        CodingQuickSymbolBar(
                            onInsert = { sym ->
                                val sel = editorValue.selection
                                val t = editorValue.text
                                val safeStart = sel.min.coerceIn(0, t.length)
                                val safeEnd = sel.max.coerceIn(0, t.length)
                                val newText = t.substring(0, safeStart) + sym + t.substring(safeEnd)
                                val newCursor = safeStart + sym.length
                                editorValue = TextFieldValue(newText, TextRange(newCursor))
                                updateActiveFileContent(newText)
                            }
                        )
                    }
                }

                2 -> { // SANDBOXED LIVE PREVIEW
                    val bundledHtml = remember(activeProject.files, previewRefreshToken) {
                        CodingPreviewBundler.bundleHtml(activeProject.files)
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Mobile", "Tablet", "Desktop").forEach { vp ->
                                FilterChip(selected = viewportMode == vp, onClick = { viewportMode = vp }, label = { Text(vp) })
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = {
                                consoleLogs.clear()
                                previewRefreshToken += 1
                            }, modifier = Modifier.testTag("coding_preview_refresh")) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reload preview", tint = NextraCyan)
                            }
                        }

                        if (bundledHtml == null) {
                            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("Live Preview Supports HTML / CSS / JS Only", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NextraAmber)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Add an index.html file to run inside our hardened sandboxed WebView. Languages like Python, Java, Kotlin, C/C++, and SQL require a remote isolated container sandbox (see Runtimes tab).",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        } else {
                            val vpWidth = when (viewportMode) {
                                "Mobile" -> 360
                                "Tablet" -> 768
                                else -> null
                            }
                            SandboxedWebPreview(
                                bundledHtml = bundledHtml,
                                refreshToken = previewRefreshToken,
                                viewportWidthDp = vpWidth,
                                onConsoleLog = { entry ->
                                    if (consoleLogs.size > 120) consoleLogs.removeAt(0)
                                    consoleLogs.add(entry)
                                },
                                modifier = Modifier.weight(1f)
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 175.dp),
                                color = Color(0xFF070D1D),
                                border = BorderStroke(1.dp, Color(0xFF1E293B))
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Console (${consoleLogs.size})", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.weight(1f))
                                        val lastErr = consoleLogs.lastOrNull { it.level == "ERROR" }
                                        if (lastErr != null && activeFile != null) {
                                            TextButton(onClick = {
                                                selectedAiMode = CodingAiMode.DEBUG
                                                dismissedAiProposal = false
                                                selectedTab = 4
                                                onAskAi(CodingAiMode.DEBUG, activeProject, activeFile, "Line ${lastErr.lineNumber}: ${lastErr.message}", "Fix this runtime error.")
                                            }) {
                                                Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(15.dp), tint = NextraRose)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Debug AI", color = NextraRose)
                                            }
                                        }
                                        TextButton(onClick = { consoleLogs.clear() }) { Text("Clear") }
                                    }
                                    if (consoleLogs.isEmpty()) {
                                        Text("No console output yet. Interact with the preview or use console.log().", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            items(consoleLogs) { entry ->
                                                Text(
                                                    "[${entry.level}${if (entry.lineNumber > 0) ":${entry.lineNumber}" else ""}] ${entry.message}",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp,
                                                    color = consoleColorFor(entry.level)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> { // SYNTAX CHECKS & DIAGNOSTICS
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            DisclaimerBanner("Honest On-Device Checks: We validate JSON via JSONObject, bracket/quote balance with line numbers, and HTML/XML tag pairing. Server-side compilers are NOT faked on Android.")
                        }
                        if (diagnostics.isEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.55f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NextraEmerald)
                                        Spacer(Modifier.width(8.dp))
                                        Text("No syntax or balance issues found in ${activeFile?.path ?: "file"}!", style = MaterialTheme.typography.titleSmall, color = NextraEmerald, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            items(diagnostics) { d ->
                                val col = when (d.severity) {
                                    "ERROR" -> NextraRose
                                    "WARNING" -> NextraAmber
                                    else -> NextraCyan
                                }
                                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = col.copy(alpha = 0.5f), contentPadding = PaddingValues(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = col)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text("Line ${d.line} • ${d.severity}", style = MaterialTheme.typography.labelMedium, color = col, fontWeight = FontWeight.Bold)
                                            Text(d.message, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> { // AI CODING TUTOR & DEBUGGER
                    val loading = aiState is AiTaskState.Loading
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.5f)) {
                                Text("AI Coding Teacher & Debugger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Active file: ${activeFile?.path ?: "none"} • Proposed code fixes always require your explicit review before replacing code.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(CodingAiMode.entries) { m ->
                                        FilterChip(selected = selectedAiMode == m, onClick = { selectedAiMode = m }, label = { Text(m.label) })
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = aiPromptText,
                                    onValueChange = { aiPromptText = it },
                                    label = { Text("Extra instruction or error message (optional)") },
                                    modifier = Modifier.fillMaxWidth().testTag("coding_ai_prompt_input"),
                                    minLines = 2,
                                    maxLines = 4
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GradientButton(
                                        text = if (loading) "Analyzing..." else "Ask AI (${selectedAiMode.label})",
                                        onClick = {
                                            val file = activeFile ?: return@GradientButton
                                            dismissedAiProposal = false
                                            val errSummary = consoleLogs.filter { it.level == "ERROR" }
                                                .joinToString("\n") { "Line ${it.lineNumber}: ${it.message}" }
                                                .ifBlank { diagnostics.filter { it.severity == "ERROR" }.joinToString("\n") { "Line ${it.line}: ${it.message}" } }
                                            onAskAi(selectedAiMode, activeProject, file, errSummary, aiPromptText)
                                        },
                                        enabled = !loading && activeFile != null,
                                        testTag = "coding_ai_send_btn",
                                        modifier = Modifier.weight(1f),
                                        leadingIcon = {
                                            if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                            else Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                        }
                                    )
                                    if (loading) {
                                        OutlinedButton(onClick = onCancelAi, modifier = Modifier.heightIn(min = 48.dp)) {
                                            Icon(Icons.Rounded.Stop, contentDescription = "Cancel", tint = NextraRose)
                                        }
                                    }
                                }
                            }
                        }

                        if (proposedCode != null && activeFile != null) {
                            item {
                                AiDiffReviewCard(
                                    targetFilePath = activeFile.path,
                                    proposedCode = proposedCode,
                                    onApplyFix = {
                                        editorValue = TextFieldValue(proposedCode, TextRange(proposedCode.length))
                                        updateActiveFileContent(proposedCode, pushUndo = true)
                                        dismissedAiProposal = true
                                        onShowMessage("Applied AI fix to ${activeFile.path} (previous version saved to Undo).")
                                    },
                                    onDismiss = { dismissedAiProposal = true }
                                )
                            }
                        }

                        if (aiOutput.isNotBlank()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("AI Guidance", style = MaterialTheme.typography.titleSmall, color = NextraCyan, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(6.dp))
                                    Text(aiOutput, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                }
                            }
                        } else if (aiState is AiTaskState.Error) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraRose.copy(alpha = 0.6f)) {
                                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = NextraRose)
                                }
                            }
                        }
                    }
                }

                5 -> { // 24-LANGUAGE HONEST RUNTIME MATRIX
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            DisclaimerBanner("Honest Runtime Matrix (24 Languages): Only HTML, CSS, and JavaScript execute locally via sandboxed WebView. Server-side languages require an isolated Docker/cgroups sandbox container (see docs/BACKEND_AND_SANDBOX_SPEC.md).")
                        }
                        items(CodingCatalog.languages, key = { it.id }) { spec ->
                            val badgeColor = when (spec.capability) {
                                CodingCapability.LIVE_RUN -> NextraEmerald
                                CodingCapability.SYNTAX_CHECK -> NextraCyan
                                CodingCapability.SANDBOX_REQUIRED -> NextraAmber
                                CodingCapability.EDIT -> ElectricBlue
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${spec.name} (.${spec.extension})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text(spec.runtimeNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(spec.capability.label, badgeColor)
                                }
                            }
                        }
                    }
                }

                6 -> { // UNIFIED INTERACTIVE PRACTICE LESSONS + MY SAVED CODES + PROGRESS TRACKER
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                "Interactive Coding Lessons",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Learn step by step: Explanation → Example → Question → Live Editor → Tests → Homework → Assessment",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(com.example.data.CodingPracticeCatalog.guidedLessons, key = { it.id }) { ex ->
                                    FilterChip(
                                        selected = activeExercise.id == ex.id,
                                        onClick = {
                                            activeExercise = ex
                                            activeSavedItem = savedCodes.firstOrNull { it.linkedQuestionId == ex.id }
                                        },
                                        label = { Text(ex.title, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(activeExercise.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill("${activeExercise.difficulty} • ${activeExercise.topic}", NextraCyan)
                                Spacer(Modifier.height(6.dp))
                                Text("Explanation", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraEmerald)
                                Text(activeExercise.explanation, style = MaterialTheme.typography.bodySmall)
                                if (activeExercise.exampleCode.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("Example", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraCyan)
                                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF0B1220), modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            activeExercise.exampleCode,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = Color(0xFFE2E8F0)),
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Practice Question", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraAmber)
                                Text(activeExercise.prompt, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        item {
                            com.example.ui.components.InteractiveCodingEditorCard(
                                exercise = activeExercise,
                                existingSavedItem = activeSavedItem,
                                aiFeedbackText = codeFeedbackText,
                                aiFeedbackLoading = codeFeedbackLoading,
                                onSaveCode = onSavePracticeCode,
                                onRenameSaved = onRenameSavedCode,
                                onDeleteSaved = onDeleteSavedCode,
                                onRequestAiFeedback = onRequestCodeFeedback,
                                onRecordAttempt = onRecordCodingAttempt
                            )
                        }
                        if (activeExercise.homeworkPrompt.isNotBlank() || activeExercise.assessmentPrompt.isNotBlank()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    if (activeExercise.homeworkPrompt.isNotBlank()) {
                                        Text("Homework", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraViolet)
                                        Text(activeExercise.homeworkPrompt, style = MaterialTheme.typography.bodySmall)
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    if (activeExercise.assessmentPrompt.isNotBlank()) {
                                        Text("Final Assessment", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraCyan)
                                        Text(activeExercise.assessmentPrompt, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        item {
                            Spacer(Modifier.height(6.dp))
                            Text("My Saved Codes & Projects", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        item {
                            com.example.ui.components.MySavedCodesPanel(
                                savedCodes = savedCodes,
                                versions = codeVersions,
                                progress = codingProgress,
                                onOpenCode = { item ->
                                    activeSavedItem = item
                                    activeExercise = com.example.data.CodingExercise(
                                        id = item.linkedQuestionId.ifBlank { item.id },
                                        title = item.title,
                                        explanation = "Opened from My Saved Codes (${item.folderName}).",
                                        exampleCode = "",
                                        prompt = item.linkedLessonTitle.ifBlank { "Saved code snippet" },
                                        languageId = item.languageId,
                                        starterCode = item.code,
                                        hints = emptyList(),
                                        solutionCode = "",
                                        topic = item.folderName
                                    )
                                    onShowMessage("Loaded \"${item.title}\" into the editor above")
                                },
                                onRenameCode = onRenameSavedCode,
                                onDeleteCode = onDeleteSavedCode,
                                onRestoreVersion = onRestoreVersion,
                                onResolveConflict = onResolveConflict,
                                onExportAllBackup = {
                                    val json = onExportCodesBackup()
                                    NextraExporter.exportTextOrJson(context, "nextra_saved_codes_backup.json", json)
                                        .onSuccess { f -> NextraExporter.shareFile(context, f, "application/json", "Export Saved Codes Backup") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text("Filename (e.g. script.js, main.py)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = newFileName.trim().replace('\\', '/').trimStart('/')
                    if (clean.isNotBlank() && !clean.contains("..") && activeProject.files.none { it.path.equals(clean, true) }) {
                        val added = CodingFile(path = clean, content = "")
                        activeProject = activeProject.copy(files = activeProject.files + added)
                        activeFilePath = added.path
                        editorValue = TextFieldValue("")
                        dirty = true
                        showNewFileDialog = false
                        selectedTab = 1
                    } else {
                        onShowMessage("Enter a unique, valid relative filename.")
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameProjectDialog) {
        AlertDialog(
            onDismissRequest = { showRenameProjectDialog = false },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = projectNameInput,
                    onValueChange = { projectNameInput = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = projectNameInput.trim().take(80)
                    if (clean.isNotBlank()) {
                        activeProject = activeProject.copy(name = clean)
                        dirty = true
                        showRenameProjectDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameProjectDialog = false }) { Text("Cancel") }
            }
        )
    }
}
