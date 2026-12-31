package com.example.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LatencySample(
    val id: Long,
    val feature: String,
    val model: String,
    val ttftMs: Long,
    val totalMs: Long,
    val ok: Boolean,
    val timestamp: String
)

data class AuditEvent(
    val id: Long,
    val category: String,
    val message: String,
    val timestamp: String
)

data class PerformanceSnapshot(
    val totalAiCalls: Int = 0,
    val lastTtftMs: Long? = null,
    val avgTtftMs: Long? = null,
    val lastTotalAiMs: Long? = null,
    val avgTotalAiMs: Long? = null,
    val lastFirstAudioMs: Long? = null,
    val avgFirstAudioMs: Long? = null,
    val audioFailureCount: Int = 0,
    val audioFallbackCount: Int = 0,
    val aiErrorCount: Int = 0,
    val firestoreErrorCount: Int = 0,
    val currentFps: Float? = null,
    val usedMemoryMb: Long = 0L,
    val maxMemoryMb: Long = 0L,
    val latencyHistory: List<LatencySample> = emptyList(),
    val auditEvents: List<AuditEvent> = emptyList()
)

/**
 * Collects real in-session telemetry for NEXTRA SKILL with zero fabricated numbers.
 * All latencies, error counts, memory readings, and FPS updates come from real runtime events.
 */
object NextraPerformanceMonitor {
    private const val MAX_HISTORY = 24
    private const val MAX_AUDIO_SAMPLES = 24
    private const val MAX_AUDIT_EVENTS = 40

    private var seqId = 1L
    private val ttftSamples = ArrayDeque<Long>()
    private val totalSamples = ArrayDeque<Long>()
    private val audioSamples = ArrayDeque<Long>()

    private val _snapshot = MutableStateFlow(refreshMemorySnapshot(PerformanceSnapshot()))
    val snapshot: StateFlow<PerformanceSnapshot> = _snapshot.asStateFlow()

    private fun nowFormatted(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    private fun refreshMemorySnapshot(base: PerformanceSnapshot): PerformanceSnapshot {
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).coerceAtLeast(0L)
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).coerceAtLeast(1L)
        return base.copy(usedMemoryMb = usedMb, maxMemoryMb = maxMb)
    }

    @Synchronized
    fun recordAiCall(
        feature: String,
        model: String,
        ttftMs: Long,
        totalMs: Long,
        ok: Boolean
    ) {
        val safeTtft = ttftMs.coerceAtLeast(0L)
        val safeTotal = totalMs.coerceAtLeast(safeTtft)
        if (ok) {
            if (safeTtft > 0L) {
                if (ttftSamples.size >= MAX_HISTORY) ttftSamples.removeFirst()
                ttftSamples.addLast(safeTtft)
            }
            if (safeTotal > 0L) {
                if (totalSamples.size >= MAX_HISTORY) totalSamples.removeFirst()
                totalSamples.addLast(safeTotal)
            }
        }
        val sample = LatencySample(
            id = seqId++,
            feature = feature,
            model = model,
            ttftMs = safeTtft,
            totalMs = safeTotal,
            ok = ok,
            timestamp = nowFormatted()
        )
        _snapshot.update { prev ->
            val updatedHistory = (listOf(sample) + prev.latencyHistory).take(MAX_HISTORY)
            refreshMemorySnapshot(
                prev.copy(
                    totalAiCalls = prev.totalAiCalls + 1,
                    lastTtftMs = if (ok && safeTtft > 0L) safeTtft else prev.lastTtftMs,
                    avgTtftMs = if (ttftSamples.isNotEmpty()) ttftSamples.average().toLong() else prev.avgTtftMs,
                    lastTotalAiMs = if (ok) safeTotal else prev.lastTotalAiMs,
                    avgTotalAiMs = if (totalSamples.isNotEmpty()) totalSamples.average().toLong() else prev.avgTotalAiMs,
                    aiErrorCount = if (!ok) prev.aiErrorCount + 1 else prev.aiErrorCount,
                    latencyHistory = updatedHistory
                )
            )
        }
        if (!ok) {
            recordAuditEvent("AI_ERROR", "$feature failed on $model (${safeTotal}ms)")
        }
    }

    @Synchronized
    fun recordFirstAudioLatency(latencyMs: Long, provider: String, wasFallback: Boolean) {
        val safeMs = latencyMs.coerceAtLeast(0L)
        if (audioSamples.size >= MAX_AUDIO_SAMPLES) audioSamples.removeFirst()
        audioSamples.addLast(safeMs)
        _snapshot.update { prev ->
            refreshMemorySnapshot(
                prev.copy(
                    lastFirstAudioMs = safeMs,
                    avgFirstAudioMs = if (audioSamples.isNotEmpty()) audioSamples.average().toLong() else prev.avgFirstAudioMs,
                    audioFallbackCount = if (wasFallback) prev.audioFallbackCount + 1 else prev.audioFallbackCount
                )
            )
        }
        if (wasFallback) {
            recordAuditEvent("VOICE_FALLBACK", "Switched to $provider (${safeMs}ms)")
        }
    }

    @Synchronized
    fun recordAudioFailure(reason: String) {
        _snapshot.update { prev ->
            refreshMemorySnapshot(prev.copy(audioFailureCount = prev.audioFailureCount + 1))
        }
        recordAuditEvent("VOICE_ERROR", reason.take(140))
    }

    @Synchronized
    fun recordFirestoreError(flowOrAction: String, reason: String) {
        _snapshot.update { prev ->
            refreshMemorySnapshot(prev.copy(firestoreErrorCount = prev.firestoreErrorCount + 1))
        }
        recordAuditEvent("DB_ERROR", "$flowOrAction: ${reason.take(110)}")
    }

    @Synchronized
    fun recordFps(fps: Float) {
        if (fps.isNaN() || fps.isInfinite() || fps <= 0f) return
        _snapshot.update { prev ->
            refreshMemorySnapshot(prev.copy(currentFps = fps.coerceAtMost(240f)))
        }
    }

    @Synchronized
    fun refreshMemory() {
        _snapshot.update { refreshMemorySnapshot(it) }
    }

    @Synchronized
    fun recordAuditEvent(category: String, message: String) {
        val evt = AuditEvent(
            id = seqId++,
            category = category,
            message = message.take(180),
            timestamp = nowFormatted()
        )
        _snapshot.update { prev ->
            prev.copy(auditEvents = (listOf(evt) + prev.auditEvents).take(MAX_AUDIT_EVENTS))
        }
    }

    @Synchronized
    fun resetForTest() {
        ttftSamples.clear()
        totalSamples.clear()
        audioSamples.clear()
        seqId = 1L
        _snapshot.value = refreshMemorySnapshot(PerformanceSnapshot())
    }
}
