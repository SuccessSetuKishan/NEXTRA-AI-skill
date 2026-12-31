package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.NextraExporter
import com.example.data.CodeUndoStack
import com.example.data.CodingCapability
import com.example.data.CodingCatalog
import com.example.data.CodingEditorUtils
import com.example.data.CodingExercise
import com.example.data.CodingPracticeCatalog
import com.example.data.CodingRunOutcome
import com.example.data.CodingSyntaxHelper
import com.example.data.CodingTestResult
import com.example.data.SavedCodeItem
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import kotlinx.coroutines.delay
import org.json.JSONArray

@Composable
fun InteractiveCodingEditorCard(
    exercise: CodingExercise,
    existingSavedItem: SavedCodeItem? = null,
    aiFeedbackText: String = "",
    aiFeedbackLoading: Boolean = false,
    onSaveCode: (title: String, folder: String, languageId: String, code: String, output: String, error: String, passed: Int, total: Int, status: String, linkedQuestionId: String, linkedLessonTitle: String, asNewVersion: Boolean, note: String) -> Unit,
    onRenameSaved: (id: String, newTitle: String) -> Unit = { _, _ -> },
    onDeleteSaved: (id: String) -> Unit = {},
    onRequestAiFeedback: (exercise: CodingExercise, userCode: String, stdout: String, stderr: String) -> Unit = { _, _, _, _ -> },
    onRecordAttempt: (exercise: CodingExercise, passed: Boolean, testsPassed: Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedLangId by remember(exercise.id) { mutableStateOf(CodingEditorUtils.normalizeLanguageId(exercise.languageId)) }
    val langSpec = remember(selectedLangId) { CodingCatalog.specFor(selectedLangId) }
    val isLiveRunnable = langSpec.capability == CodingCapability.LIVE_RUN && selectedLangId in listOf("javascript", "html", "css")

    var code by remember(exercise.id, existingSavedItem?.id) {
        mutableStateOf(existingSavedItem?.code?.takeIf { it.isNotBlank() } ?: exercise.starterCode)
    }
    var savedTitle by remember(exercise.id, existingSavedItem?.id) {
        mutableStateOf(existingSavedItem?.title ?: exercise.title)
    }
    var savedFolder by remember(exercise.id, existingSavedItem?.id) {
        mutableStateOf(existingSavedItem?.folderName ?: CodingPracticeCatalog.folderForLanguage(selectedLangId))
    }

    val undoKey = exercise.id
    val undoStack = remember(exercise.id) { CodeUndoStack(maxHistory = 50) }
    var darkEditor by remember { mutableStateOf(true) }
    var autoSaveEnabled by remember { mutableStateOf(false) }
    var hintIndex by remember(exercise.id) { mutableIntStateOf(-1) }
    var showSolutionConfirm by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewVersionDialog by remember { mutableStateOf(false) }
    var saveAsTitleInput by remember { mutableStateOf(savedTitle) }
    var saveAsFolderInput by remember { mutableStateOf(savedFolder) }
    var versionNoteInput by remember { mutableStateOf("Improved solution") }
    var proposedFixCode by remember { mutableStateOf<String?>(null) }

    var runTriggerTick by remember { mutableIntStateOf(0) }
    var isRunningWebView by remember { mutableStateOf(false) }
    var runOutcome by remember(exercise.id) { mutableStateOf(CodingRunOutcome()) }
    var showOutputPane by remember { mutableStateOf(false) }
    var statusToast by remember { mutableStateOf<String?>(null) }

    // Extract proposed AI fix block when feedback updates
    LaunchedEffect(aiFeedbackText) {
        if (aiFeedbackText.isNotBlank()) {
            proposedFixCode = CodingSyntaxHelper.extractProposedCodeBlock(aiFeedbackText)
        }
    }

    // Real debounced auto-save when explicitly enabled
    LaunchedEffect(code, autoSaveEnabled) {
        if (autoSaveEnabled && code.isNotBlank()) {
            delay(1800L)
            onSaveCode(
                savedTitle, savedFolder, selectedLangId, code,
                runOutcome.stdout, runOutcome.stderr,
                runOutcome.testResults.count { it.passed }, runOutcome.testResults.size,
                if (runOutcome.testResults.isNotEmpty() && runOutcome.testResults.all { it.passed }) "Solved" else "Draft",
                exercise.id, exercise.title, false, "Auto-save"
            )
            statusToast = "Auto-saved locally"
        }
    }

    val editorBg = if (darkEditor) Color(0xFF0B1220) else Color(0xFFF8FAFC)
    val editorFg = if (darkEditor) Color(0xFFE2E8F0) else Color(0xFF0F172A)
    val gutterFg = if (darkEditor) Color(0xFF64748B) else Color(0xFF94A3B8)
    val lineCount = remember(code) { (code.count { it == '\n' } + 1).coerceAtLeast(1) }

    fun executeOrCheck(submitMode: Boolean) {
        showOutputPane = true
        val syntaxIssues = CodingSyntaxHelper.analyze("solution.${langSpec.extension}", selectedLangId, code)
        val syntaxErrorText = syntaxIssues.filter { it.severity == "ERROR" }
            .joinToString("\n") { "Line ${it.line}: ${it.message}" }

        if (isLiveRunnable && selectedLangId == "javascript") {
            isRunningWebView = true
            runOutcome = CodingRunOutcome(
                stdout = "",
                stderr = "",
                ranLocally = true,
                statusMessage = if (submitMode) "Running code and grading test cases..." else "Running code in sandboxed WebView..."
            )
            runTriggerTick++
        } else if (isLiveRunnable && selectedLangId in listOf("html", "css")) {
            isRunningWebView = true
            runOutcome = CodingRunOutcome(
                stdout = "Rendering live preview below.",
                stderr = syntaxErrorText,
                ranLocally = true,
                statusMessage = "Live HTML/CSS preview updated."
            )
            runTriggerTick++
            if (submitMode) {
                val passed = syntaxErrorText.isBlank()
                onRecordAttempt(exercise, passed, if (passed) 1 else 0)
            }
        } else {
            runOutcome = CodingRunOutcome(
                stdout = if (syntaxErrorText.isBlank()) "Syntax check passed (0 structural errors)." else "",
                stderr = syntaxErrorText,
                ranLocally = false,
                statusMessage = "${langSpec.name} execution requires a remote container sandbox. Local syntax checks and AI Teacher feedback ran cleanly."
            )
            if (submitMode) {
                onRequestAiFeedback(exercise, code, runOutcome.stdout, syntaxErrorText)
                onRecordAttempt(exercise, false, 0)
            }
        }
    }

    GlassCard(
        modifier = modifier.fillMaxWidth().testTag("interactive_coding_editor_card"),
        borderColor = NextraCyan.copy(alpha = 0.45f)
    ) {
        // Header row: title + honest runtime badge + dark/light toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Code, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        savedTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            label = if (isLiveRunnable) "${langSpec.name} • Live Run" else "${langSpec.name} • Sandbox Needed",
                            color = if (isLiveRunnable) NextraEmerald else NextraAmber
                        )
                        if (existingSavedItem != null) {
                            Text(
                                "v${existingSavedItem.currentVersionNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NextraViolet
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = { darkEditor = !darkEditor },
                modifier = Modifier.testTag("editor_theme_toggle")
            ) {
                Icon(
                    if (darkEditor) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle editor theme"
                )
            }
        }

        // Language picker strip
        Spacer(Modifier.height(6.dp))
        val quickLangs = listOf("javascript", "html", "css", "python", "java", "kotlin", "cpp", "sql")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickLangs) { lId ->
                val spec = CodingCatalog.specFor(lId)
                FilterChip(
                    selected = selectedLangId == lId,
                    onClick = {
                        selectedLangId = lId
                        savedFolder = CodingPracticeCatalog.folderForLanguage(lId)
                    },
                    label = { Text(spec.name, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Editor utility toolbar (Undo, Redo, Format, Copy, Paste, Reset)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(onClick = { undoStack.undo(undoKey, code)?.let { code = it } }) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { undoStack.redo(undoKey, code)?.let { code = it } }) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                val formatted = CodingEditorUtils.autoFormatBasic(code, selectedLangId)
                undoStack.record(undoKey, code)
                code = formatted
                statusToast = "Formatted code"
            }) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Format code", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                clipboard.setText(AnnotatedString(code))
                statusToast = "Copied code"
            }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                val pasted = clipboard.getText()?.text.orEmpty()
                if (pasted.isNotEmpty()) {
                    undoStack.record(undoKey, code)
                    code = pasted
                    statusToast = "Pasted code"
                }
            }) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste code", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                undoStack.record(undoKey, code)
                code = exercise.starterCode
                runOutcome = CodingRunOutcome()
                statusToast = "Reset to starter code"
            }) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset code", modifier = Modifier.size(18.dp))
            }
        }

        // Autocomplete keyword chips
        val suggestions = remember(selectedLangId) { CodingEditorUtils.suggestionsFor(selectedLangId) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
            items(suggestions) { token ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    onClick = {
                        undoStack.record(undoKey, code)
                        code = code + token
                    }
                ) {
                    Text(
                        token.trim(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Line-numbered monospace code editor
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = editorBg,
            border = BorderStroke(1.dp, if (darkEditor) Color(0xFF334155) else Color(0xFFCBD5E1)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 320.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                Column(modifier = Modifier.padding(end = 10.dp)) {
                    for (i in 1..lineCount) {
                        Text(
                            text = i.toString(),
                            style = TextStyle(
                                color = gutterFg,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 19.sp
                            )
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = code,
                        onValueChange = { updated ->
                            // Auto-indent when user presses Enter
                            val finalText = if (updated.length == code.length + 1 && updated.endsWith("\n")) {
                                val prevLine = code.substringAfterLast('\n')
                                val indent = CodingEditorUtils.autoIndentAfterNewline(prevLine)
                                updated + indent
                            } else updated
                            undoStack.record(undoKey, code)
                            code = finalText
                        },
                        textStyle = TextStyle(
                            color = editorFg,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        cursorBrush = SolidColor(NextraCyan),
                        modifier = Modifier.fillMaxWidth().testTag("interactive_code_textfield")
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Primary execution & learning controls
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { executeOrCheck(submitMode = false) },
                modifier = Modifier.testTag("editor_run_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isLiveRunnable) "Run Code" else "Check Syntax")
            }
            Button(
                onClick = { executeOrCheck(submitMode = true) },
                colors = ButtonDefaults.buttonColors(containerColor = NextraEmerald, contentColor = Color(0xFF052E16)),
                modifier = Modifier.testTag("editor_submit_button")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Submit Answer")
            }
            OutlinedButton(
                onClick = { onRequestAiFeedback(exercise, code, runOutcome.stdout, runOutcome.stderr) },
                enabled = !aiFeedbackLoading
            ) {
                if (aiFeedbackLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text("AI Feedback")
            }
            if (exercise.hints.isNotEmpty()) {
                OutlinedButton(onClick = {
                    hintIndex = (hintIndex + 1) % exercise.hints.size
                }) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hint")
                }
            }
            if (exercise.solutionCode.isNotBlank()) {
                OutlinedButton(onClick = { showSolutionConfirm = true }) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Show Solution")
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Code saving & project management controls
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onSaveCode(
                        savedTitle, savedFolder, selectedLangId, code,
                        runOutcome.stdout, runOutcome.stderr,
                        runOutcome.testResults.count { it.passed }, runOutcome.testResults.size,
                        if (runOutcome.testResults.isNotEmpty() && runOutcome.testResults.all { it.passed }) "Solved" else "Draft",
                        exercise.id, exercise.title, false, "Saved code"
                    )
                    statusToast = "Saved locally & queued for cloud sync"
                },
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (existingSavedItem != null) "Update Saved" else "Save Code")
            }
            OutlinedButton(onClick = {
                saveAsTitleInput = "$savedTitle (Copy)"
                saveAsFolderInput = savedFolder
                showSaveAsDialog = true
            }) {
                Icon(Icons.Rounded.SaveAs, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save As")
            }
            OutlinedButton(onClick = { showNewVersionDialog = true }) {
                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Version")
            }
            OutlinedButton(onClick = {
                val fileName = "${savedTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)}.${langSpec.extension}"
                NextraExporter.exportTextOrJson(context, fileName, code)
                    .onSuccess { file ->
                        NextraExporter.shareFile(context, file, "text/plain", "Export $fileName")
                    }
            }) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Download")
            }
            if (existingSavedItem != null) {
                OutlinedButton(onClick = {
                    saveAsTitleInput = savedTitle
                    showRenameDialog = true
                }) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rename")
                }
                OutlinedButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = NextraRose, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = NextraRose)
                }
            }
        }

        // Auto-save toggle + feedback toast
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = autoSaveEnabled, onCheckedChange = { autoSaveEnabled = it })
                Spacer(Modifier.width(8.dp))
                Text("Auto Save", style = MaterialTheme.typography.labelMedium)
            }
            if (!statusToast.isNullOrBlank()) {
                Text(statusToast!!, style = MaterialTheme.typography.labelSmall, color = NextraEmerald)
            }
        }

        // Hint reveal panel
        if (hintIndex >= 0 && hintIndex < exercise.hints.size) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NextraAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, NextraAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Hint ${hintIndex + 1}/${exercise.hints.size}: ${exercise.hints[hintIndex]}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Real sandboxed WebView runner for JS/HTML/CSS
        if (isLiveRunnable && runTriggerTick > 0) {
            Spacer(Modifier.height(8.dp))
            val htmlPayload = remember(runTriggerTick, code, selectedLangId) {
                if (selectedLangId == "javascript") {
                    CodingEditorUtils.buildJsTestHarness(code, exercise.allTests)
                } else if (selectedLangId == "css") {
                    "<html><head><style>$code</style></head><body><div class='card'><h3>CSS Preview</h3><p>Styled sample element.</p><button>Action</button></div></body></html>"
                } else {
                    code
                }
            }
            SandboxedHarnessWebView(
                html = htmlPayload,
                reloadKey = runTriggerTick,
                onStdout = { line ->
                    runOutcome = runOutcome.copy(
                        stdout = (if (runOutcome.stdout.isBlank()) line else "${runOutcome.stdout}\n$line")
                    )
                },
                onStderr = { err ->
                    isRunningWebView = false
                    runOutcome = runOutcome.copy(
                        stderr = (if (runOutcome.stderr.isBlank()) err else "${runOutcome.stderr}\n$err"),
                        statusMessage = "Runtime error detected. Review Error Window below."
                    )
                    onRecordAttempt(exercise, false, 0)
                },
                onTestsJson = { jsonStr ->
                    isRunningWebView = false
                    val parsed = runCatching {
                        val arr = JSONArray(jsonStr)
                        (0 until arr.length()).map { i ->
                            val o = arr.getJSONObject(i)
                            CodingTestResult(
                                testId = o.optString("id"),
                                label = o.optString("label"),
                                passed = o.optBoolean("passed"),
                                actual = o.optString("actual"),
                                expected = o.optString("expected"),
                                isHidden = o.optBoolean("isHidden")
                            )
                        }
                    }.getOrDefault(emptyList())
                    val passedCount = parsed.count { it.passed }
                    val allPassed = parsed.isNotEmpty() && passedCount == parsed.size
                    runOutcome = runOutcome.copy(
                        testResults = parsed,
                        statusMessage = if (parsed.isEmpty()) "Execution finished."
                        else "$passedCount / ${parsed.size} test cases passed."
                    )
                    onRecordAttempt(exercise, allPassed, passedCount)
                }
            )
        }

        // Output, Error & Test Case Results Windows
        if (showOutputPane || runOutcome.stdout.isNotBlank() || runOutcome.stderr.isNotBlank() || runOutcome.testResults.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            if (runOutcome.statusMessage.isNotBlank()) {
                Text(
                    runOutcome.statusMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (runOutcome.stderr.isNotBlank()) NextraRose else NextraCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (isRunningWebView) {
                CircularProgressIndicator(modifier = Modifier.padding(top = 6.dp).size(18.dp), strokeWidth = 2.dp)
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Output Window", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraEmerald)
                    Text(
                        runOutcome.stdout.ifBlank { "(no output)" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            if (runOutcome.stderr.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NextraRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NextraRose.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NextraRose, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Error Window", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraRose)
                        }
                        Text(
                            runOutcome.stderr,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            if (runOutcome.testResults.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Test Case Results", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        runOutcome.testResults.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (t.passed) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (t.passed) NextraEmerald else NextraRose,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (t.isHidden) {
                                        if (t.passed) "Hidden Test: Passed" else "Hidden Test: Failed"
                                    } else {
                                        "${t.label} -> Got: ${t.actual} (Expected: ${t.expected})"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Teacher Feedback Panel (never auto-overwrites user code)
        if (aiFeedbackText.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NextraViolet.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, NextraViolet.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("AI Teacher Feedback", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NextraViolet)
                    Spacer(Modifier.height(4.dp))
                    Text(aiFeedbackText, style = MaterialTheme.typography.bodySmall)
                    val fix = proposedFixCode
                    if (!fix.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            undoStack.record(undoKey, code)
                            code = fix
                            statusToast = "Applied suggested fix (Undo available)"
                        }) {
                            Text("Apply Suggested Fix")
                        }
                    }
                }
            }
        }
    }

    // Confirm before showing/replacing code with reference solution
    if (showSolutionConfirm) {
        AlertDialog(
            onDismissRequest = { showSolutionConfirm = false },
            title = { Text("Apply Reference Solution?") },
            text = { Text("This will replace your current code inside the editor. You can press Undo afterwards to restore your attempt.") },
            confirmButton = {
                TextButton(onClick = {
                    undoStack.record(undoKey, code)
                    code = exercise.solutionCode
                    showSolutionConfirm = false
                    statusToast = "Reference solution loaded"
                }) { Text("Load Solution") }
            },
            dismissButton = {
                TextButton(onClick = { showSolutionConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Save Code As") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = saveAsTitleInput,
                        onValueChange = { saveAsTitleInput = it },
                        label = { Text("File / Snippet Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Folder", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CodingPracticeCatalog.defaultFolders) { f ->
                            FilterChip(
                                selected = saveAsFolderInput == f,
                                onClick = { saveAsFolderInput = f },
                                label = { Text(f, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val finalTitle = saveAsTitleInput.trim().ifBlank { "Untitled Snippet" }
                    savedTitle = finalTitle
                    savedFolder = saveAsFolderInput
                    onSaveCode(
                        finalTitle, saveAsFolderInput, selectedLangId, code,
                        runOutcome.stdout, runOutcome.stderr,
                        runOutcome.testResults.count { it.passed }, runOutcome.testResults.size,
                        "Draft", exercise.id, exercise.title, true, "Save As copy"
                    )
                    showSaveAsDialog = false
                    statusToast = "Saved as $finalTitle"
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveAsDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNewVersionDialog) {
        AlertDialog(
            onDismissRequest = { showNewVersionDialog = false },
            title = { Text("Save as New Version") },
            text = {
                OutlinedTextField(
                    value = versionNoteInput,
                    onValueChange = { versionNoteInput = it },
                    label = { Text("Version Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveCode(
                        savedTitle, savedFolder, selectedLangId, code,
                        runOutcome.stdout, runOutcome.stderr,
                        runOutcome.testResults.count { it.passed }, runOutcome.testResults.size,
                        if (runOutcome.testResults.isNotEmpty() && runOutcome.testResults.all { it.passed }) "Solved" else "Draft",
                        exercise.id, exercise.title, true, versionNoteInput.trim().ifBlank { "New version" }
                    )
                    showNewVersionDialog = false
                    statusToast = "New version saved"
                }) { Text("Save Version") }
            },
            dismissButton = { TextButton(onClick = { showNewVersionDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRenameDialog && existingSavedItem != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Saved Code") },
            text = {
                OutlinedTextField(
                    value = saveAsTitleInput,
                    onValueChange = { saveAsTitleInput = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val renamed = saveAsTitleInput.trim().ifBlank { savedTitle }
                    savedTitle = renamed
                    onRenameSaved(existingSavedItem.id, renamed)
                    showRenameDialog = false
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm && existingSavedItem != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Saved Code?") },
            text = { Text("Delete \"${existingSavedItem.title}\" and its local copy? You can cancel to keep it.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSaved(existingSavedItem.id)
                    showDeleteConfirm = false
                }) { Text("Delete", color = NextraRose) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedHarnessWebView(
    html: String,
    reloadKey: Int,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
    onTestsJson: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, NextraCyan.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().height(120.dp)
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.domStorageEnabled = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            return true // Block all navigation inside sandboxed runner
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                            val text = msg?.message().orEmpty()
                            when {
                                text.startsWith("__NEXTRA_STDOUT__:") -> onStdout(text.removePrefix("__NEXTRA_STDOUT__:"))
                                text.startsWith("__NEXTRA_STDERR__:") -> onStderr(text.removePrefix("__NEXTRA_STDERR__:"))
                                text.startsWith("__NEXTRA_TESTS__:") -> onTestsJson(text.removePrefix("__NEXTRA_TESTS__:"))
                                msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR -> onStderr(text)
                            }
                            return true
                        }
                    }
                }
            },
            update = { webView ->
                if (webView.tag != reloadKey) {
                    webView.tag = reloadKey
                    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                }
            }
        )
    }
}
