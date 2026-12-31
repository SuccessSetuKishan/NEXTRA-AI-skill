package com.example.core.voice

import android.content.Context
import android.util.Log
import com.example.core.NextraPerformanceMonitor
import com.example.viewmodel.VoicePhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "NextraVoiceEngine"

/**
 * Unified coordinator for NEXTRA SKILL's Realistic Human Voice Engine.
 * Routes synthesis to Gemini AI TTS (`gemini-3.1-flash-tts-preview`) or On-Device Android TTS,
 * supports transparent fallback on transient failures in AUTO mode, real Interrupt/Pause/Resume,
 * live telemetry & usage tracking, and dynamic voice switching across all modules.
 */
class NextraVoiceEngine(
    context: Context,
    private val onUsageEvent: ((provider: String, model: String, latencyMs: Long) -> Unit)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val geminiProvider = GeminiAiTtsProvider(context)
    private val deviceProvider = AndroidDeviceTtsProvider(context)
    val sttProvider = NextraSttProvider(context)

    private var activeJob: Job? = null
    private var streamQueueChannel: Channel<String>? = null
    private var streamSessionStartMs: Long = 0L
    private var streamFirstAudioRecorded: Boolean = false
    private var lastActiveProvider: VoiceProviderType? = null

    private val _playbackState = MutableStateFlow(VoicePlaybackState.IDLE)
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    private val _voicePhase = MutableStateFlow(VoicePhase.IDLE)
    val voicePhase: StateFlow<VoicePhase> = _voicePhase.asStateFlow()

    private val _deviceVoices = MutableStateFlow<List<VoiceProfile>>(emptyList())
    val deviceVoices: StateFlow<List<VoiceProfile>> = _deviceVoices.asStateFlow()

    private val _currentText = MutableStateFlow("")
    val currentText: StateFlow<String> = _currentText.asStateFlow()

    private val _activeSentence = MutableStateFlow("")
    val activeSentence: StateFlow<String> = _activeSentence.asStateFlow()

    private val _activeSentenceIndex = MutableStateFlow(-1)
    val activeSentenceIndex: StateFlow<Int> = _activeSentenceIndex.asStateFlow()

    private val _activeVoiceName = MutableStateFlow("")
    val activeVoiceName: StateFlow<String> = _activeVoiceName.asStateFlow()

    private val _canResume = MutableStateFlow(false)
    val canResume: StateFlow<Boolean> = _canResume.asStateFlow()

    private val _telemetry = MutableStateFlow(VoiceTelemetry())
    val telemetry: StateFlow<VoiceTelemetry> = _telemetry.asStateFlow()

    private val _pendingFallbackPrompt = MutableStateFlow<PendingVoiceFallback?>(null)
    val pendingFallbackPrompt: StateFlow<PendingVoiceFallback?> = _pendingFallbackPrompt.asStateFlow()

    init {
        refreshDeviceVoices()
    }

    fun refreshDeviceVoices() {
        scope.launch(Dispatchers.IO) {
            val ready = deviceProvider.awaitReady()
            if (ready) {
                _deviceVoices.value = deviceProvider.getAvailableDeviceVoiceProfiles()
            }
        }
    }

    fun resolveProfile(voiceId: String, fallbackGender: VoiceGender? = null): VoiceProfile =
        VoiceCatalog.resolveProfile(voiceId, _deviceVoices.value, fallbackGender)

    fun speak(
        text: String,
        profile: VoiceProfile,
        settings: VoiceSettings,
        localeOverride: String? = null,
        styleOverride: SpeakingStyle? = null,
        pitchOverride: Float? = null,
        speedOverride: Float? = null,
        testCaseId: String? = null
    ) {
        val clean = SentenceStreamBuffer.cleanForSpeech(text)
        if (clean.isEmpty()) return

        activeJob?.cancel()
        streamQueueChannel?.close()
        streamQueueChannel = null
        geminiProvider.stop(clearResumeBuffer = true)
        deviceProvider.stop(clearQueue = true)
        _pendingFallbackPrompt.value = null

        val localeTag = localeOverride?.takeIf { it.isNotBlank() } ?: profile.localeTag
        val style = styleOverride ?: settings.style
        val pitch = (pitchOverride ?: settings.pitch).coerceIn(0.65f, 1.5f)
        val speed = VoiceSpeedHelper.clamp(speedOverride ?: settings.effectiveSpeedFor(style))
        val volume = settings.volume.coerceIn(0.25f, 1.0f)

        _currentText.value = clean
        _activeSentence.value = clean
        _activeSentenceIndex.value = 0
        _activeVoiceName.value = profile.displayName
        _canResume.value = false
        _telemetry.update { it.copy(lastError = null, fallbackNotice = null, lastTestId = testCaseId) }

        val shouldUseDeviceOnly = settings.providerType == VoiceProviderType.ANDROID_DEVICE ||
            profile.providerType == VoiceProviderType.ANDROID_DEVICE

        activeJob = scope.launch {
            val reqStart = System.currentTimeMillis()
            if (shouldUseDeviceOnly) {
                speakViaDevice(
                    text = clean,
                    profile = profile,
                    localeTag = localeTag,
                    pitch = pitch,
                    speed = speed,
                    volume = volume,
                    fallbackReason = null,
                    requestStartMs = reqStart,
                    testCaseId = testCaseId
                )
            } else {
                speakViaGeminiWithOptionalFallback(
                    text = clean,
                    profile = profile,
                    providerMode = settings.providerType,
                    fallbackMode = settings.fallbackMode,
                    localeTag = localeTag,
                    style = style,
                    pitch = pitch,
                    speed = speed,
                    volume = volume,
                    requestStartMs = reqStart,
                    testCaseId = testCaseId
                )
            }
        }
    }

    private data class PrefetchedChunk(
        val text: String,
        val deferredAudio: Deferred<Result<Pair<DecodedPcmAudio, Long>?>>
    )

    /**
     * Starts a progressive sentence-queued TTS session synchronized with AI text streaming.
     * Uses a bounded 2-sentence lookahead prefetch pipeline in neural mode so sentence N+1
     * synthesizes in parallel while sentence N plays sequentially — eliminating awkward pauses.
     */
    fun startStreamingSession(
        profile: VoiceProfile,
        settings: VoiceSettings,
        localeOverride: String? = null,
        styleOverride: SpeakingStyle? = null,
        pitchOverride: Float? = null,
        speedOverride: Float? = null,
        onQueueCompleted: (() -> Unit)? = null
    ) {
        activeJob?.cancel()
        streamQueueChannel?.close()
        geminiProvider.stop(clearResumeBuffer = true)
        deviceProvider.stop(clearQueue = true)

        val channel = Channel<String>(Channel.UNLIMITED)
        streamQueueChannel = channel
        streamSessionStartMs = System.currentTimeMillis()
        streamFirstAudioRecorded = false

        val localeTag = localeOverride?.takeIf { it.isNotBlank() } ?: profile.localeTag
        val style = styleOverride ?: settings.style
        val pitch = (pitchOverride ?: settings.pitch).coerceIn(0.65f, 1.5f)
        val speed = VoiceSpeedHelper.clamp(speedOverride ?: settings.effectiveSpeedFor(style))
        val rawPauseMs = VoiceSpeedHelper.interSentencePauseMs(speed, isTeaching = style == SpeakingStyle.TEACHER)
        val pauseMs = rawPauseMs.coerceIn(45L, if (style == SpeakingStyle.TEACHER) 140L else 95L)
        val volume = settings.volume.coerceIn(0.25f, 1.0f)

        _currentText.value = ""
        _activeSentence.value = ""
        _activeSentenceIndex.value = -1
        _activeVoiceName.value = profile.displayName
        _canResume.value = false
        _telemetry.update { it.copy(lastError = null, fallbackNotice = null) }

        val shouldUseDeviceOnly = settings.providerType == VoiceProviderType.ANDROID_DEVICE ||
            profile.providerType == VoiceProviderType.ANDROID_DEVICE

        activeJob = scope.launch {
            var completedNormally = true
            var idx = 0
            var pausedByUser = false
            try {
                if (shouldUseDeviceOnly) {
                    for (sentence in channel) {
                        val clean = SentenceStreamBuffer.cleanForSpeech(sentence)
                        if (clean.isEmpty()) continue
                        if (idx > 0) delay(pauseMs)
                        _currentText.value = clean
                        _activeSentence.value = clean
                        _activeSentenceIndex.value = idx
                        val finished = CompletableDeferred<Unit>()
                        speakViaDevice(
                            text = clean,
                            profile = profile,
                            localeTag = localeTag,
                            pitch = pitch,
                            speed = speed,
                            volume = volume,
                            fallbackReason = null,
                            requestStartMs = streamSessionStartMs,
                            pauseBetweenSentencesMs = pauseMs,
                            onChunkDone = { finished.complete(Unit) }
                        )
                        finished.await()
                        idx += 1
                    }
                } else {
                    lastActiveProvider = VoiceProviderType.GEMINI_AI_TTS
                    coroutineScope {
                        // Bounded lookahead of 2 chunks avoids rate-limit spikes while keeping audio gapless
                        val prefetchChannel = Channel<PrefetchedChunk>(capacity = 2)
                        val producer = launch(Dispatchers.IO) {
                            try {
                                for (sentence in channel) {
                                    val clean = SentenceStreamBuffer.cleanForSpeech(sentence)
                                    if (clean.isEmpty()) continue
                                    val job = async(Dispatchers.IO) {
                                        runCatching {
                                            geminiProvider.synthesizeToAudio(
                                                text = clean,
                                                profile = profile,
                                                localeTag = localeTag,
                                                style = style,
                                                speed = speed
                                            )
                                        }.onFailure { err ->
                                            if (err is CancellationException) throw err
                                        }
                                    }
                                    prefetchChannel.send(PrefetchedChunk(clean, job))
                                }
                            } finally {
                                prefetchChannel.close()
                            }
                        }

                        try {
                            for (chunk in prefetchChannel) {
                                if (pausedByUser) {
                                    chunk.deferredAudio.cancel()
                                    continue
                                }
                                if (idx == 0) {
                                    _playbackState.value = VoicePlaybackState.SYNTHESIZING
                                    _voicePhase.value = VoicePhase.THINKING
                                }
                                val synthResult = chunk.deferredAudio.await()
                                if (pausedByUser) continue
                                if (idx > 0) delay(pauseMs)

                                _currentText.value = chunk.text
                                _activeSentence.value = chunk.text
                                _activeSentenceIndex.value = idx

                                val finished = CompletableDeferred<Unit>()
                                val audioPair = synthResult.getOrNull()
                                val failure = synthResult.exceptionOrNull()

                                if (failure != null) {
                                    handleGeminiChunkFailure(
                                        err = failure,
                                        text = chunk.text,
                                        profile = profile,
                                        providerMode = settings.providerType,
                                        fallbackMode = settings.fallbackMode,
                                        localeTag = localeTag,
                                        style = style,
                                        pitch = pitch,
                                        speed = speed,
                                        volume = volume,
                                        requestStartMs = streamSessionStartMs,
                                        onChunkDone = { finished.complete(Unit) }
                                    )
                                } else if (audioPair != null) {
                                    val (decoded, latencyMs) = audioPair
                                    lastActiveProvider = VoiceProviderType.GEMINI_AI_TTS
                                    geminiProvider.playDecodedAudio(
                                        decoded = decoded,
                                        latencyMs = latencyMs,
                                        speed = speed,
                                        pitch = pitch,
                                        volume = volume,
                                        onStarted = { ms ->
                                            if (!streamFirstAudioRecorded) {
                                                streamFirstAudioRecorded = true
                                                NextraPerformanceMonitor.recordFirstAudioLatency(
                                                    latencyMs = System.currentTimeMillis() - streamSessionStartMs,
                                                    provider = "Gemini AI Voice",
                                                    wasFallback = false
                                                )
                                            }
                                            _playbackState.value = VoicePlaybackState.SPEAKING
                                            _voicePhase.value = VoicePhase.SPEAKING
                                            _telemetry.update {
                                                it.copy(
                                                    lastProviderUsed = "Gemini AI Voice",
                                                    lastModelOrEngine = "${VoiceCatalog.GEMINI_TTS_MODEL} (${profile.providerVoiceName})",
                                                    lastLatencyMs = ms,
                                                    totalRequests = it.totalRequests + 1,
                                                    lastError = null,
                                                    fallbackNotice = null
                                                )
                                            }
                                            onUsageEvent?.invoke("Gemini AI Voice", VoiceCatalog.GEMINI_TTS_MODEL, ms)
                                        },
                                        onPaused = {
                                            pausedByUser = true
                                            _playbackState.value = VoicePlaybackState.INTERRUPTED
                                            _voicePhase.value = VoicePhase.IDLE
                                            _canResume.value = geminiProvider.hasResumableAudio()
                                            finished.complete(Unit)
                                        },
                                        onFinished = { completed ->
                                            if (!completed) {
                                                pausedByUser = true
                                                _playbackState.value = VoicePlaybackState.INTERRUPTED
                                                _canResume.value = geminiProvider.hasResumableAudio()
                                            } else {
                                                _playbackState.value = VoicePlaybackState.IDLE
                                                _canResume.value = false
                                            }
                                            _voicePhase.value = VoicePhase.IDLE
                                            finished.complete(Unit)
                                        }
                                    )
                                } else {
                                    finished.complete(Unit)
                                }

                                finished.await()
                                if (pausedByUser) break
                                idx += 1
                            }
                        } finally {
                            producer.cancel()
                        }
                    }
                }
            } catch (e: CancellationException) {
                completedNormally = false
                throw e
            } finally {
                if (streamQueueChannel === channel) streamQueueChannel = null
                if (!pausedByUser) _activeSentenceIndex.value = -1
                if (completedNormally && !pausedByUser) onQueueCompleted?.invoke()
            }
        }
    }

    private suspend fun handleGeminiChunkFailure(
        err: Throwable,
        text: String,
        profile: VoiceProfile,
        providerMode: VoiceProviderType,
        fallbackMode: VoiceFallbackMode,
        localeTag: String,
        style: SpeakingStyle,
        pitch: Float,
        speed: Float,
        volume: Float,
        requestStartMs: Long,
        onChunkDone: () -> Unit
    ) {
        if (err is CancellationException) throw err
        Log.e(TAG, "Gemini streaming TTS chunk failed (mode=$providerMode, fallback=$fallbackMode): ${err.message}")
        val errMsg = err.message ?: "Cloud neural voice unavailable."
        NextraPerformanceMonitor.recordAudioFailure(errMsg)

        when (fallbackMode) {
            VoiceFallbackMode.NEURAL_ONLY -> {
                _playbackState.value = VoicePlaybackState.ERROR
                _voicePhase.value = VoicePhase.IDLE
                _telemetry.update {
                    it.copy(
                        lastProviderUsed = "Gemini AI Voice (Failed)",
                        lastError = "Neural voice unavailable ($errMsg). Fallback disabled by user setting.",
                        fallbackNotice = "Switched off in Neural Only mode."
                    )
                }
                onChunkDone()
            }
            VoiceFallbackMode.ASK_FIRST -> {
                _playbackState.value = VoicePlaybackState.ERROR
                _voicePhase.value = VoicePhase.IDLE
                _pendingFallbackPrompt.value = PendingVoiceFallback(
                    text = text,
                    profile = profile,
                    localeTag = localeTag,
                    style = style,
                    pitch = pitch,
                    speed = speed,
                    volume = volume,
                    reason = errMsg
                )
                _telemetry.update {
                    it.copy(
                        lastProviderUsed = "Gemini AI Voice (Failed)",
                        lastError = errMsg,
                        fallbackNotice = "Neural voice failed — choose Retry or On-Device backup below."
                    )
                }
                onChunkDone()
            }
            VoiceFallbackMode.AUTO_BACKUP -> {
                val reason = "Auto-backup active: On-Device ${profile.gender.label} voice ($errMsg)"
                speakViaDevice(
                    text = text,
                    profile = profile,
                    localeTag = localeTag,
                    pitch = pitch,
                    speed = speed,
                    volume = volume,
                    fallbackReason = reason,
                    requestStartMs = requestStartMs,
                    onChunkDone = onChunkDone
                )
            }
        }
    }

    fun speakSentences(
        sentences: List<String>,
        profile: VoiceProfile,
        settings: VoiceSettings,
        localeOverride: String? = null,
        styleOverride: SpeakingStyle? = SpeakingStyle.TEACHER,
        speedOverride: Float? = null,
        startIndex: Int = 0
    ) {
        val cleaned = sentences.map { SentenceStreamBuffer.cleanForSpeech(it) }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        val from = startIndex.coerceIn(0, cleaned.lastIndex)
        startStreamingSession(
            profile = profile,
            settings = settings,
            localeOverride = localeOverride,
            styleOverride = styleOverride,
            speedOverride = speedOverride
        )
        for (i in from until cleaned.size) {
            enqueueSentence(cleaned[i])
        }
        finishStreamingSession()
    }

    fun enqueueSentence(sentence: String) {
        val clean = SentenceStreamBuffer.cleanForSpeech(sentence)
        if (clean.isEmpty()) return
        streamQueueChannel?.trySend(clean)
    }

    fun finishStreamingSession() {
        streamQueueChannel?.close()
    }

    fun previewVoice(profile: VoiceProfile, settings: VoiceSettings) {
        val sample = VoiceCatalog.previewSentenceFor(profile, settings.languageTag.takeIf { profile.providerType == VoiceProviderType.GEMINI_AI_TTS })
        speak(
            text = sample,
            profile = profile,
            settings = settings,
            styleOverride = profile.recommendedStyle
        )
    }

    fun pauseOrInterrupt() {
        when (lastActiveProvider) {
            VoiceProviderType.GEMINI_AI_TTS -> {
                geminiProvider.pause()
                _canResume.value = geminiProvider.hasResumableAudio()
            }
            VoiceProviderType.ANDROID_DEVICE -> {
                deviceProvider.pause()
                _canResume.value = deviceProvider.hasResumableQueue()
            }
            else -> {
                activeJob?.cancel()
            }
        }
        _playbackState.value = if (_canResume.value) VoicePlaybackState.INTERRUPTED else VoicePlaybackState.IDLE
        _voicePhase.value = VoicePhase.IDLE
    }

    fun resumeSpeaking() {
        if (!_canResume.value) return
        activeJob?.cancel()

        when (lastActiveProvider) {
            VoiceProviderType.GEMINI_AI_TTS -> {
                activeJob = scope.launch {
                    val resumed = runCatching {
                        geminiProvider.resume(
                            onResumed = {
                                _playbackState.value = VoicePlaybackState.SPEAKING
                                _voicePhase.value = VoicePhase.SPEAKING
                            },
                            onPaused = {
                                _playbackState.value = VoicePlaybackState.INTERRUPTED
                                _voicePhase.value = VoicePhase.IDLE
                                _canResume.value = geminiProvider.hasResumableAudio()
                            },
                            onFinished = { completed ->
                                _playbackState.value = if (completed) VoicePlaybackState.IDLE else VoicePlaybackState.INTERRUPTED
                                _voicePhase.value = VoicePhase.IDLE
                                _canResume.value = !completed && geminiProvider.hasResumableAudio()
                            }
                        )
                    }.getOrElse { e ->
                        if (e is CancellationException) throw e
                        _playbackState.value = VoicePlaybackState.ERROR
                        _voicePhase.value = VoicePhase.IDLE
                        _telemetry.update { it.copy(lastError = "Could not resume audio: ${e.message}") }
                        false
                    }
                    if (!resumed) _canResume.value = false
                }
            }
            VoiceProviderType.ANDROID_DEVICE -> {
                val resumed = deviceProvider.resume(
                    onStarted = {
                        _playbackState.value = VoicePlaybackState.SPEAKING
                        _voicePhase.value = VoicePhase.SPEAKING
                    },
                    onFinished = { completed ->
                        _playbackState.value = if (completed) VoicePlaybackState.IDLE else VoicePlaybackState.INTERRUPTED
                        _voicePhase.value = VoicePhase.IDLE
                        _canResume.value = !completed && deviceProvider.hasResumableQueue()
                    },
                    onError = { err ->
                        _playbackState.value = VoicePlaybackState.ERROR
                        _voicePhase.value = VoicePhase.IDLE
                        _telemetry.update { it.copy(lastError = err) }
                    }
                )
                if (!resumed) _canResume.value = false
            }
            else -> _canResume.value = false
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        streamQueueChannel?.close()
        streamQueueChannel = null
        geminiProvider.stop(clearResumeBuffer = true)
        deviceProvider.stop(clearQueue = true)
        _canResume.value = false
        _activeSentence.value = ""
        _activeSentenceIndex.value = -1
        _playbackState.value = VoicePlaybackState.IDLE
        _voicePhase.value = VoicePhase.IDLE
    }

    fun updateVolume(volume: Float) {
        geminiProvider.updateLiveVolume(volume)
    }

    fun setListeningPhase(listening: Boolean) {
        if (listening) {
            stop()
            _voicePhase.value = VoicePhase.LISTENING
        } else if (_voicePhase.value == VoicePhase.LISTENING) {
            _voicePhase.value = VoicePhase.IDLE
        }
    }

    fun setThinkingPhase(thinking: Boolean) {
        if (thinking && _voicePhase.value != VoicePhase.SPEAKING && _voicePhase.value != VoicePhase.LISTENING) {
            _voicePhase.value = VoicePhase.THINKING
        } else if (!thinking && _voicePhase.value == VoicePhase.THINKING) {
            _voicePhase.value = VoicePhase.IDLE
        }
    }

    fun shutdown() {
        activeJob?.cancel()
        geminiProvider.stop(clearResumeBuffer = true)
        deviceProvider.shutdown()
        sttProvider.stop()
        scope.cancel()
    }

    fun confirmFallbackToDevice() {
        val pending = _pendingFallbackPrompt.value ?: return
        _pendingFallbackPrompt.value = null
        activeJob?.cancel()
        activeJob = scope.launch {
            speakViaDevice(
                text = pending.text,
                profile = pending.profile,
                localeTag = pending.localeTag,
                pitch = pending.pitch,
                speed = pending.speed,
                volume = pending.volume,
                fallbackReason = "User-approved On-Device backup (${pending.reason})",
                requestStartMs = System.currentTimeMillis(),
                testCaseId = pending.testCaseId
            )
        }
    }

    fun retryPendingFallback(settings: VoiceSettings) {
        val pending = _pendingFallbackPrompt.value ?: return
        _pendingFallbackPrompt.value = null
        speak(
            text = pending.text,
            profile = pending.profile,
            settings = settings,
            localeOverride = pending.localeTag,
            styleOverride = pending.style,
            pitchOverride = pending.pitch,
            speedOverride = pending.speed,
            testCaseId = pending.testCaseId
        )
    }

    fun dismissPendingFallback() {
        _pendingFallbackPrompt.value = null
    }

    private suspend fun speakViaGeminiWithOptionalFallback(
        text: String,
        profile: VoiceProfile,
        providerMode: VoiceProviderType,
        fallbackMode: VoiceFallbackMode,
        localeTag: String,
        style: SpeakingStyle,
        pitch: Float,
        speed: Float,
        volume: Float,
        requestStartMs: Long = System.currentTimeMillis(),
        testCaseId: String? = null,
        onChunkDone: (() -> Unit)? = null
    ) {
        lastActiveProvider = VoiceProviderType.GEMINI_AI_TTS
        try {
            val latencyMs = geminiProvider.synthesizeAndPlay(
                text = text,
                profile = profile,
                localeTag = localeTag,
                style = style,
                speed = speed,
                pitch = pitch,
                volume = volume,
                onSynthesizing = {
                    _playbackState.value = VoicePlaybackState.SYNTHESIZING
                    _voicePhase.value = VoicePhase.THINKING
                },
                onStarted = { ms ->
                    if (!streamFirstAudioRecorded) {
                        streamFirstAudioRecorded = true
                        NextraPerformanceMonitor.recordFirstAudioLatency(
                            latencyMs = System.currentTimeMillis() - requestStartMs,
                            provider = "Gemini AI Voice",
                            wasFallback = false
                        )
                    }
                    _playbackState.value = VoicePlaybackState.SPEAKING
                    _voicePhase.value = VoicePhase.SPEAKING
                    _telemetry.update {
                        it.copy(
                            lastProviderUsed = "Gemini AI Voice",
                            lastModelOrEngine = "${VoiceCatalog.GEMINI_TTS_MODEL} (${profile.providerVoiceName})",
                            lastLatencyMs = ms,
                            totalRequests = it.totalRequests + 1,
                            lastError = null,
                            fallbackNotice = null,
                            lastTestId = testCaseId ?: it.lastTestId
                        )
                    }
                    onUsageEvent?.invoke("Gemini AI Voice", VoiceCatalog.GEMINI_TTS_MODEL, ms)
                },
                onPaused = {
                    _playbackState.value = VoicePlaybackState.INTERRUPTED
                    _voicePhase.value = VoicePhase.IDLE
                    _canResume.value = geminiProvider.hasResumableAudio()
                    onChunkDone?.invoke()
                },
                onFinished = { completed ->
                    _playbackState.value = if (completed) VoicePlaybackState.IDLE else VoicePlaybackState.INTERRUPTED
                    _voicePhase.value = VoicePhase.IDLE
                    _canResume.value = !completed && geminiProvider.hasResumableAudio()
                    onChunkDone?.invoke()
                }
            )
            Log.d(TAG, "Gemini TTS completed with latency=${latencyMs}ms")
        } catch (e: CancellationException) {
            onChunkDone?.invoke()
            throw e
        } catch (e: GeminiTtsException) {
            Log.e(TAG, "Gemini TTS failed (transient=${e.isTransient}, mode=$providerMode, fallback=$fallbackMode): ${e.message}")
            NextraPerformanceMonitor.recordAudioFailure(e.message)
            val errMsg = e.message ?: "Cloud neural voice unavailable."

            when (fallbackMode) {
                VoiceFallbackMode.NEURAL_ONLY -> {
                    _playbackState.value = VoicePlaybackState.ERROR
                    _voicePhase.value = VoicePhase.IDLE
                    _telemetry.update {
                        it.copy(
                            lastProviderUsed = "Gemini AI Voice (Failed)",
                            lastError = "Neural voice unavailable ($errMsg). Fallback disabled by user setting.",
                            fallbackNotice = "Switched off in Neural Only mode.",
                            lastTestId = testCaseId ?: it.lastTestId
                        )
                    }
                    onChunkDone?.invoke()
                }
                VoiceFallbackMode.ASK_FIRST -> {
                    _playbackState.value = VoicePlaybackState.ERROR
                    _voicePhase.value = VoicePhase.IDLE
                    _pendingFallbackPrompt.value = PendingVoiceFallback(
                        text = text,
                        profile = profile,
                        localeTag = localeTag,
                        style = style,
                        pitch = pitch,
                        speed = speed,
                        volume = volume,
                        reason = errMsg,
                        testCaseId = testCaseId
                    )
                    _telemetry.update {
                        it.copy(
                            lastProviderUsed = "Gemini AI Voice (Failed)",
                            lastError = errMsg,
                            fallbackNotice = "Neural voice failed — choose Retry or On-Device backup below.",
                            lastTestId = testCaseId ?: it.lastTestId
                        )
                    }
                    onChunkDone?.invoke()
                }
                VoiceFallbackMode.AUTO_BACKUP -> {
                    val reason = if (providerMode == VoiceProviderType.AUTO) {
                        "Backup active: On-Device ${profile.gender.label} voice ($errMsg)"
                    } else {
                        "Auto-backup active: On-Device ${profile.gender.label} voice ($errMsg)"
                    }
                    speakViaDevice(
                        text = text,
                        profile = profile,
                        localeTag = localeTag,
                        pitch = pitch,
                        speed = speed,
                        volume = volume,
                        fallbackReason = reason,
                        requestStartMs = requestStartMs,
                        testCaseId = testCaseId,
                        onChunkDone = onChunkDone
                    )
                }
            }
        }
    }

    fun isDeviceTtsReady(): Boolean = deviceProvider.isReadyNow()

    private suspend fun speakViaDevice(
        text: String,
        profile: VoiceProfile,
        localeTag: String,
        pitch: Float,
        speed: Float,
        volume: Float,
        fallbackReason: String?,
        requestStartMs: Long = System.currentTimeMillis(),
        pauseBetweenSentencesMs: Long = VoiceSpeedHelper.interSentencePauseMs(speed, isTeaching = false),
        testCaseId: String? = null,
        onChunkDone: (() -> Unit)? = null
    ) {
        val ready = deviceProvider.awaitReady()
        if (!ready) {
            NextraPerformanceMonitor.recordAudioFailure("On-device TTS unavailable")
            _playbackState.value = VoicePlaybackState.ERROR
            _voicePhase.value = VoicePhase.IDLE
            _telemetry.update {
                it.copy(
                    lastError = "On-device TTS engine is not available on this device.",
                    fallbackNotice = fallbackReason,
                    lastTestId = testCaseId ?: it.lastTestId
                )
            }
            onChunkDone?.invoke()
            return
        }

        val startMs = System.currentTimeMillis()
        lastActiveProvider = VoiceProviderType.ANDROID_DEVICE
        val preferredVoice = if (profile.providerType == VoiceProviderType.ANDROID_DEVICE) {
            profile.providerVoiceName
        } else {
            null
        }

        val started = deviceProvider.speak(
            text = text,
            localeTag = localeTag,
            preferredVoiceName = preferredVoice,
            preferredGender = profile.gender,
            pitch = pitch,
            speed = speed,
            volume = volume,
            pauseBetweenSentencesMs = pauseBetweenSentencesMs,
            onSentenceChanged = { sentenceIdx, sentenceText ->
                _activeSentenceIndex.value = sentenceIdx
                _activeSentence.value = sentenceText
            },
            onStarted = {
                val ms = System.currentTimeMillis() - startMs
                if (!streamFirstAudioRecorded) {
                    streamFirstAudioRecorded = true
                    NextraPerformanceMonitor.recordFirstAudioLatency(
                        latencyMs = System.currentTimeMillis() - requestStartMs,
                        provider = "On-Device TTS",
                        wasFallback = fallbackReason != null
                    )
                }
                val deviceNote = deviceProvider.getLastLocaleFallbackNote()
                val combinedNotice = listOfNotNull(fallbackReason, deviceNote).joinToString(" • ").ifBlank { null }
                _playbackState.value = VoicePlaybackState.SPEAKING
                _voicePhase.value = VoicePhase.SPEAKING
                _telemetry.update {
                    it.copy(
                        lastProviderUsed = if (fallbackReason != null) "On-Device TTS (Fallback)" else "On-Device TTS",
                        lastModelOrEngine = preferredVoice ?: "${profile.gender.label} • $localeTag",
                        lastLatencyMs = ms,
                        totalRequests = it.totalRequests + 1,
                        fallbackCount = if (fallbackReason != null) it.fallbackCount + 1 else it.fallbackCount,
                        lastError = null,
                        fallbackNotice = combinedNotice,
                        lastTestId = testCaseId ?: it.lastTestId
                    )
                }
                onUsageEvent?.invoke("On-Device TTS", preferredVoice ?: localeTag, ms)
            },
            onFinished = { completed ->
                _playbackState.value = if (completed) VoicePlaybackState.IDLE else VoicePlaybackState.INTERRUPTED
                _voicePhase.value = VoicePhase.IDLE
                _canResume.value = !completed && deviceProvider.hasResumableQueue()
                onChunkDone?.invoke()
            },
            onError = { err ->
                NextraPerformanceMonitor.recordAudioFailure(err)
                _playbackState.value = VoicePlaybackState.ERROR
                _voicePhase.value = VoicePhase.IDLE
                _telemetry.update { it.copy(lastError = err, fallbackNotice = fallbackReason) }
                onChunkDone?.invoke()
            }
        )

        if (!started) {
            NextraPerformanceMonitor.recordAudioFailure("Failed to start On-Device TTS for $localeTag")
            _playbackState.value = VoicePlaybackState.ERROR
            _voicePhase.value = VoicePhase.IDLE
            _telemetry.update {
                it.copy(
                    lastError = "Unable to start On-Device TTS for locale $localeTag.",
                    fallbackNotice = fallbackReason
                )
            }
            onChunkDone?.invoke()
        }
    }
}
