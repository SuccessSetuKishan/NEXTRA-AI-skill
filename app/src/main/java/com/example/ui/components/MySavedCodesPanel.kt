package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.NextraExporter
import com.example.data.CodeVersionEntry
import com.example.data.CodingCatalog
import com.example.data.CodingEditorUtils
import com.example.data.CodingPracticeCatalog
import com.example.data.CodingProgressSummary
import com.example.data.DiffLineType
import com.example.data.SavedCodeItem
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MySavedCodesPanel(
    savedCodes: List<SavedCodeItem>,
    versions: List<CodeVersionEntry>,
    progress: CodingProgressSummary,
    onOpenCode: (SavedCodeItem) -> Unit,
    onRenameCode: (id: String, newTitle: String) -> Unit,
    onDeleteCode: (id: String) -> Unit,
    onRestoreVersion: (savedItem: SavedCodeItem, version: CodeVersionEntry) -> Unit,
    onResolveConflict: (item: SavedCodeItem, choice: String) -> Unit, // KEEP_LOCAL | USE_CLOUD | SAVE_NEW_VERSION
    onExportAllBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf("All") }
    var sortBy by remember { mutableStateOf("Updated") }

    var historyTarget by remember { mutableStateOf<SavedCodeItem?>(null) }
    var compareVersion by remember { mutableStateOf<CodeVersionEntry?>(null) }
    var renameTarget by remember { mutableStateOf<SavedCodeItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<SavedCodeItem?>(null) }
    var conflictTarget by remember { mutableStateOf<SavedCodeItem?>(null) }

    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.ENGLISH) }

    val filtered = remember(savedCodes, query, selectedFolder, selectedStatus, sortBy) {
        savedCodes.filter { item ->
            val qMatch = query.isBlank() ||
                item.title.contains(query, true) ||
                item.languageId.contains(query, true) ||
                item.linkedLessonTitle.contains(query, true)
            val fMatch = selectedFolder == "All" || item.folderName == selectedFolder
            val sMatch = selectedStatus == "All" || item.status == selectedStatus
            qMatch && fMatch && sMatch
        }.let { list ->
            when (sortBy) {
                "Name" -> list.sortedBy { it.title.lowercase() }
                "Created" -> list.sortedByDescending { it.createdEpochMs }
                else -> list.sortedByDescending { it.updatedEpochMs }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Coding Progress Tracker Card
        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.45f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Coding Progress Tracker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onExportAllBackup) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Backup JSON")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ProgressMetric("Solved", "${progress.solvedCount}", NextraEmerald)
                ProgressMetric("Passed", "${progress.passedCount}", NextraCyan)
                ProgressMetric("Failed", "${progress.failedCount}", NextraRose)
                ProgressMetric("Tests", "${progress.testsPassedTotal}", NextraViolet)
            }
            if (progress.languagesUsed.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Languages practiced: ${progress.languagesUsed.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (progress.weakTopics.isNotEmpty()) {
                Text(
                    "Needs review: ${progress.weakTopics.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NextraAmber
                )
            }
        }

        // Search, Filter & Sort controls
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("Search saved code, language, or lesson...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val folders = listOf("All") + CodingPracticeCatalog.defaultFolders
            items(folders) { f ->
                FilterChip(
                    selected = selectedFolder == f,
                    onClick = { selectedFolder = f },
                    label = { Text(f, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("All") + CodingPracticeCatalog.savedStatusOptions) { s ->
                FilterChip(
                    selected = selectedStatus == s,
                    onClick = { selectedStatus = s },
                    label = { Text(s, style = MaterialTheme.typography.labelSmall) }
                )
            }
            items(listOf("Updated", "Created", "Name")) { s ->
                FilterChip(
                    selected = sortBy == s,
                    onClick = { sortBy = s },
                    label = { Text("Sort: $s", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        if (filtered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No saved codes match your filter yet. Save any code from Study Academy or Coding Studio to track versions and progress here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            filtered.forEach { item ->
                val itemVersions = versions.filter { it.savedCodeId == item.id }
                val langSpec = CodingCatalog.specFor(item.languageId)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (item.syncConflict) NextraAmber.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(13.dp), tint = NextraCyan)
                                Text("${item.folderName} • ${langSpec.name} • v${item.currentVersionNumber}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(item.status, if (item.status == "Solved") NextraEmerald else NextraCyan)
                            Icon(
                                if (item.isOfflinePending) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                                contentDescription = if (item.isOfflinePending) "Pending cloud sync" else "Synced",
                                tint = if (item.isOfflinePending) NextraAmber else NextraEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (item.linkedLessonTitle.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Lesson: ${item.linkedLessonTitle}", style = MaterialTheme.typography.labelSmall, color = NextraViolet)
                    }
                    Text(
                        "Created: ${dateFormat.format(Date(item.createdEpochMs))}  •  Updated: ${dateFormat.format(Date(item.updatedEpochMs))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.testTotalCount > 0) {
                        Text(
                            "Tests: ${item.testPassedCount}/${item.testTotalCount} passed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.testPassedCount == item.testTotalCount) NextraEmerald else NextraAmber
                        )
                    }
                    if (item.latestOutput.isNotBlank()) {
                        Text(
                            "Output: ${item.latestOutput.lines().firstOrNull().orEmpty().take(90)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (item.syncConflict) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { conflictTarget = item }) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = NextraAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resolve Sync Conflict", color = NextraAmber)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { onOpenCode(item) }) { Text("Open") }
                        OutlinedButton(onClick = {
                            historyTarget = item
                            compareVersion = itemVersions.firstOrNull()
                        }) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("History (${itemVersions.size})")
                        }
                        IconButton(onClick = {
                            renameTarget = item
                            renameInput = item.title
                        }) { Icon(Icons.Rounded.Edit, contentDescription = "Rename") }
                        IconButton(onClick = { deleteTarget = item }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = NextraRose)
                        }
                    }
                }
            }
        }
    }

    // Version history + simple diff + restore dialog
    val hTarget = historyTarget
    if (hTarget != null) {
        val hVersions = versions.filter { it.savedCodeId == hTarget.id }.sortedByDescending { it.versionNumber }
        val selected = compareVersion ?: hVersions.firstOrNull()
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Version History: ${hTarget.title}") },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hVersions.isEmpty()) {
                        Text("No version snapshots yet. Save as New Version inside the editor to create snapshots.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(hVersions, key = { it.versionId }) { v ->
                                FilterChip(
                                    selected = selected?.versionId == v.versionId,
                                    onClick = { compareVersion = v },
                                    label = { Text("v${v.versionNumber}") }
                                )
                            }
                        }
                        if (selected != null) {
                            Text("${selected.note} • ${dateFormat.format(Date(selected.createdEpochMs))}", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                            val diff = remember(selected.code, hTarget.code) {
                                CodingEditorUtils.computeSimpleDiff(selected.code, hTarget.code)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF0B1220),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Diff vs Current Code (- old / + current)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                    Spacer(Modifier.height(4.dp))
                                    diff.take(40).forEach { line ->
                                        val bg = when (line.type) {
                                            DiffLineType.ADDED -> Color(0x3310B981)
                                            DiffLineType.REMOVED -> Color(0x33F43F5E)
                                            DiffLineType.SAME -> Color.Transparent
                                        }
                                        val prefix = when (line.type) {
                                            DiffLineType.ADDED -> "+ "
                                            DiffLineType.REMOVED -> "- "
                                            DiffLineType.SAME -> "  "
                                        }
                                        Text(
                                            "$prefix${line.text}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = Color(0xFFE2E8F0)),
                                            modifier = Modifier.fillMaxWidth().background(bg)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    onRestoreVersion(hTarget, selected)
                                    historyTarget = null
                                }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore v${selected.versionNumber}")
                                }
                                OutlinedButton(onClick = {
                                    val name = "${hTarget.title.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_v${selected.versionNumber}.${CodingCatalog.specFor(hTarget.languageId).extension}"
                                    NextraExporter.exportTextOrJson(context, name, selected.code)
                                        .onSuccess { f -> NextraExporter.shareFile(context, f, "text/plain", "Export $name") }
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyTarget = null }) { Text("Close") } }
        )
    }

    val rTarget = renameTarget
    if (rTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Saved Code") },
            text = {
                OutlinedTextField(value = renameInput, onValueChange = { renameInput = it }, label = { Text("New Title") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameCode(rTarget.id, renameInput.trim().ifBlank { rTarget.title })
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    val dTarget = deleteTarget
    if (dTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Saved Code?") },
            text = { Text("Are you sure you want to delete \"${dTarget.title}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCode(dTarget.id)
                    deleteTarget = null
                }) { Text("Delete", color = NextraRose) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    val cTarget = conflictTarget
    if (cTarget != null) {
        AlertDialog(
            onDismissRequest = { conflictTarget = null },
            title = { Text("Sync Conflict Detected") },
            text = {
                Text("Both your local copy and cloud version of \"${cTarget.title}\" changed. Choose how to resolve without losing work.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onResolveConflict(cTarget, "SAVE_NEW_VERSION")
                    conflictTarget = null
                }) { Text("Save Both (New Version)") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onResolveConflict(cTarget, "USE_CLOUD")
                        conflictTarget = null
                    }) { Text("Use Cloud") }
                    TextButton(onClick = {
                        onResolveConflict(cTarget, "KEEP_LOCAL")
                        conflictTarget = null
                    }) { Text("Keep Local") }
                }
            }
        )
    }
}

@Composable
private fun ProgressMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
