package com.example.core

import com.example.data.CodeVersionEntry
import com.example.data.CodingProgressSummary
import com.example.data.SavedCodeItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Offline-first local JSON persistence for saved codes, version history snapshots,
 * and coding progress metrics inside app-private storage.
 */
class LocalCodeStore(private val baseDir: File) {
    private val codesFile get() = File(baseDir, "nextra_saved_codes.json")
    private val versionsFile get() = File(baseDir, "nextra_code_versions.json")
    private val progressFile get() = File(baseDir, "nextra_coding_progress.json")

    private fun ensureDir() {
        if (!baseDir.exists()) baseDir.mkdirs()
    }

    private fun writeAtomic(target: File, content: String) {
        ensureDir()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun loadSavedCodes(): List<SavedCodeItem> {
        if (!codesFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(codesFile.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { idx ->
                SavedCodeItem.fromJson(arr.optJSONObject(idx)?.toString().orEmpty())
            }.sortedByDescending { it.updatedEpochMs }
        }.getOrDefault(emptyList())
    }

    fun saveAllCodes(items: List<SavedCodeItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        writeAtomic(codesFile, arr.toString())
    }

    fun loadVersions(): List<CodeVersionEntry> {
        if (!versionsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(versionsFile.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { idx ->
                CodeVersionEntry.fromJson(arr.optJSONObject(idx)?.toString().orEmpty())
            }.sortedByDescending { it.versionNumber }
        }.getOrDefault(emptyList())
    }

    fun saveAllVersions(entries: List<CodeVersionEntry>) {
        val arr = JSONArray()
        // Cap total snapshots locally to keep storage lean
        entries.take(300).forEach { arr.put(it.toJson()) }
        writeAtomic(versionsFile, arr.toString())
    }

    fun loadProgress(): CodingProgressSummary {
        if (!progressFile.exists()) return CodingProgressSummary()
        return CodingProgressSummary.fromJson(runCatching {
            progressFile.readText(Charsets.UTF_8)
        }.getOrDefault("{}"))
    }

    fun saveProgress(summary: CodingProgressSummary) {
        writeAtomic(progressFile, summary.toJson().toString())
    }

    fun exportFullBackupJson(): String {
        val root = JSONObject()
        root.put("exportedAtEpochMs", System.currentTimeMillis())
        root.put("app", "NEXTRA SKILL")
        val codesArr = JSONArray().apply { loadSavedCodes().forEach { put(it.toJson()) } }
        val versionsArr = JSONArray().apply { loadVersions().forEach { put(it.toJson()) } }
        root.put("savedCodes", codesArr)
        root.put("versionHistory", versionsArr)
        root.put("codingProgress", loadProgress().toJson())
        return root.toString(2)
    }
}
