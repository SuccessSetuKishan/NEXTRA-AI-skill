package com.example.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min

private const val TAG = "GeminiAiTtsProvider"
private const val SYNTHESIS_TIMEOUT_MS = 20_000L
private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val RATE_MIME_REGEX = Regex("rate=(\\d+)")

data class DecodedPcmAudio(
    val pcmBytes: ByteArray,
    val sampleRate: Int,
    val channels: Int = 1,
    val bitDepth: Int = 16
)

class GeminiTtsException(
    override val message: String,
    val isTransient: Boolean,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Real cloud neural TTS adapter powered by Firebase AI Logic (`gemini-3.1-flash-tts-preview`).
 * Supports chunked AudioTrack playback with real Interrupt, Pause, and Resume from byte offset,
 * plus speed/pitch/volume controls and style-aware multilingual delivery instructions.
 */
class GeminiAiTtsProvider(context: Context? = null) {

    private val audioManager: AudioManager? =
        context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var activeTrack: AudioTrack? = null
    @Volatile
    private var stopped = false
    @Volatile
    private var paused = false

    private var savedAudio: DecodedPcmAudio? = null
    private var savedOffsetBytes: Int = 0
    private var savedSpeed: Float = 1.0f
    private var savedPitch: Float = 1.0f
    private var savedVolume: Float = 0.95f

    fun hasResumableAudio(): Boolean {
        val audio = savedAudio ?: return false
        return savedOffsetBytes < audio.pcmBytes.size - 16
    }

    /**
     * Synthesizes a sentence into decoded PCM audio without touching the active AudioTrack,
     * allowing lookahead prefetching of sentence N+1 while sentence N plays on speaker.
     */
    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeToAudio(
        text: String,
        profile: VoiceProfile,
        localeTag: String,
        style: SpeakingStyle,
        speed: Float
    ): Pair<DecodedPcmAudio, Long>? {
        val cleanText = SentenceStreamBuffer.cleanForSpeech(text).take(2400)
        if (cleanText.isEmpty()) return null

        val startMs = System.currentTimeMillis()
        val clampedSpeed = VoiceSpeedHelper.clamp(speed)
        val isTeaching = style == SpeakingStyle.TEACHER
        val prompt = buildExpressivePrompt(cleanText, profile, localeTag, style, clampedSpeed, isTeaching)

        suspend fun runAttempt(includeLanguageCode: Boolean) = try {
            val model = Firebase.ai.generativeModel(
                modelName = VoiceCatalog.GEMINI_TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = if (includeLanguageCode) {
                        SpeechConfig(
                            voice = Voice(voiceName = profile.providerVoiceName),
                            languageCode = localeTag
                        )
                    } else {
                        SpeechConfig(
                            voice = Voice(voiceName = profile.providerVoiceName)
                        )
                    }
                }
            )
            withTimeout(SYNTHESIS_TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    model.generateContent(prompt)
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw GeminiTtsException(
                "Gemini AI voice synthesis timed out. Please retry or select a backup voice option.",
                isTransient = true,
                cause = e
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            throw GeminiTtsException("Gemini voice quota temporarily reached (429).", isTransient = true, cause = e)
        } catch (e: RequestTimeoutException) {
            throw GeminiTtsException("Gemini voice request timed out.", isTransient = true, cause = e)
        } catch (e: ServerException) {
            val msg = e.message.orEmpty()
            val isAppCheck = com.example.core.FirebaseConnectionManager.isAppCheckError(e)
            val nonTransient = isAppCheck || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)
            val transient = !nonTransient && (
                TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                    msg.contains("unavailable", true) ||
                    msg.contains("overloaded", true) ||
                    msg.contains("high demand", true) ||
                    msg.contains("resource exhausted", true)
                )
            Log.e(TAG, "ServerException during TTS synthesis (includeLang=$includeLanguageCode, appCheck=$isAppCheck, transient=$transient)", e)
            throw GeminiTtsException(
                if (isAppCheck) {
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Gemini AI Voice", e)
                } else {
                    "Gemini voice error: ${msg.ifBlank { "service unavailable" }}"
                },
                isTransient = transient,
                cause = e
            )
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            val isAppCheck = com.example.core.FirebaseConnectionManager.isAppCheckError(e)
            val isNetwork = !isAppCheck && (
                msg.contains("unable to resolve host", true) ||
                    msg.contains("network", true) ||
                    msg.contains("connect", true) ||
                    msg.contains("socket", true)
                )
            Log.e(TAG, "Unexpected error during Gemini TTS synthesis (includeLang=$includeLanguageCode, appCheck=$isAppCheck)", e)
            throw GeminiTtsException(
                if (isAppCheck) {
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Gemini AI Voice", e)
                } else {
                    "Gemini voice error: ${msg.ifBlank { e::class.simpleName ?: "unknown" }}"
                },
                isTransient = isNetwork,
                cause = e
            )
        }

        val response = com.example.core.FirebaseConnectionManager.executeWithAppCheckRetry("Gemini AI Voice") {
            try {
                runAttempt(includeLanguageCode = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiTtsException) {
                val msg = e.message.lowercase()
                val isAppCheck = com.example.core.FirebaseConnectionManager.isAppCheckError(e)
                val shouldRetryWithoutLang = !isAppCheck && (
                    msg.contains("400") ||
                        msg.contains("language") ||
                        msg.contains("unsupported") ||
                        msg.contains("locale")
                    )
                if (shouldRetryWithoutLang) {
                    Log.w(TAG, "Retrying Gemini TTS without explicit languageCode after error: ${e.message}")
                    runAttempt(includeLanguageCode = false)
                } else {
                    throw e
                }
            }
        }

        val audioPart = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
            ?: throw GeminiTtsException(
                "Gemini TTS returned no audio data for this prompt.",
                isTransient = false
            )

        val decoded = decodeAudioBytes(audioPart.inlineData, audioPart.mimeType)
        if (decoded.pcmBytes.isEmpty()) {
            throw GeminiTtsException("Decoded audio stream was empty.", isTransient = false)
        }

        val latencyMs = System.currentTimeMillis() - startMs
        return decoded to latencyMs
    }

    /**
     * Plays a pre-synthesized PCM chunk sequentially through AudioTrack with pause/resume support.
     */
    suspend fun playDecodedAudio(
        decoded: DecodedPcmAudio,
        latencyMs: Long,
        speed: Float,
        pitch: Float,
        volume: Float,
        onStarted: (latencyMs: Long) -> Unit,
        onPaused: () -> Unit,
        onFinished: (completedNormally: Boolean) -> Unit
    ) {
        stop(clearResumeBuffer = true)
        stopped = false
        paused = false

        val clampedSpeed = VoiceSpeedHelper.clamp(speed)
        savedAudio = decoded
        savedOffsetBytes = 0
        savedSpeed = VoiceSpeedHelper.geminiPlaybackRateAdjustment(clampedSpeed)
        savedPitch = pitch.coerceIn(0.65f, 1.5f)
        savedVolume = volume.coerceIn(0.25f, 1.0f)

        onStarted(latencyMs)
        playFromSavedOffset(onPaused = onPaused, onFinished = onFinished)
    }

    suspend fun synthesizeAndPlay(
        text: String,
        profile: VoiceProfile,
        localeTag: String,
        style: SpeakingStyle,
        speed: Float,
        pitch: Float,
        volume: Float,
        onSynthesizing: () -> Unit,
        onStarted: (latencyMs: Long) -> Unit,
        onPaused: () -> Unit,
        onFinished: (completedNormally: Boolean) -> Unit
    ): Long {
        stop(clearResumeBuffer = true)
        stopped = false
        paused = false

        onSynthesizing()
        val result = synthesizeToAudio(
            text = text,
            profile = profile,
            localeTag = localeTag,
            style = style,
            speed = speed
        ) ?: run {
            onFinished(true)
            return 0L
        }

        val (decoded, latencyMs) = result
        playDecodedAudio(
            decoded = decoded,
            latencyMs = latencyMs,
            speed = speed,
            pitch = pitch,
            volume = volume,
            onStarted = onStarted,
            onPaused = onPaused,
            onFinished = onFinished
        )
        return latencyMs
    }

    suspend fun resume(
        onResumed: () -> Unit,
        onPaused: () -> Unit,
        onFinished: (completedNormally: Boolean) -> Unit
    ): Boolean {
        if (!hasResumableAudio()) return false
        stopped = false
        paused = false
        onResumed()
        playFromSavedOffset(onPaused = onPaused, onFinished = onFinished)
        return true
    }

    fun pause() {
        paused = true
        runCatching { activeTrack?.pause() }
    }

    fun stop(clearResumeBuffer: Boolean = false) {
        stopped = true
        paused = false
        releaseActiveTrack()
        if (clearResumeBuffer) {
            savedAudio = null
            savedOffsetBytes = 0
        }
    }

    fun updateLiveVolume(volume: Float) {
        val clamped = volume.coerceIn(0.25f, 1.0f)
        savedVolume = clamped
        runCatching { activeTrack?.setVolume(clamped) }
    }

    private suspend fun playFromSavedOffset(
        onPaused: () -> Unit,
        onFinished: (completedNormally: Boolean) -> Unit
    ) = withContext(Dispatchers.IO) {
        val audio = savedAudio ?: run {
            onFinished(true)
            return@withContext
        }

        val channelMask = if (audio.channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val encoding = if (audio.bitDepth == 8) AudioFormat.ENCODING_PCM_8BIT else AudioFormat.ENCODING_PCM_16BIT
        val minBuffer = AudioTrack.getMinBufferSize(audio.sampleRate, channelMask, encoding)
            .coerceAtLeast(4096)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(audio.sampleRate)
                        .setChannelMask(channelMask)
                        .setEncoding(encoding)
                        .build()
                )
                .setBufferSizeInBytes(minBuffer * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to construct AudioTrack", e)
            throw GeminiTtsException("Audio playback device could not start: ${e.message}", isTransient = false, cause = e)
        }

        activeTrack = track
        runCatching { track.setVolume(savedVolume) }
        requestAudioFocus()

        var completed = false
        try {
            track.play()
            // Apply PlaybackParams AFTER play() so Fire OS / older AudioTrack builds do not stall or mute
            if (abs(savedSpeed - 1.0f) > 0.025f || abs(savedPitch - 1.0f) > 0.04f) {
                runCatching {
                    val params = PlaybackParams()
                        .setSpeed(savedSpeed.coerceIn(0.50f, 1.50f))
                        .setPitch(savedPitch.coerceIn(0.65f, 1.5f))
                    track.playbackParams = params
                }.onFailure { err ->
                    Log.w(TAG, "PlaybackParams ignored on this device: ${err.message}")
                }
            }
            Log.d(TAG, "Playing neural audio: ${audio.pcmBytes.size} bytes @ ${audio.sampleRate}Hz, vol=$savedVolume, speed=$savedSpeed")
            val frameAlign = (audio.channels * (audio.bitDepth / 8)).coerceAtLeast(2)
            val chunkSize = ((audio.sampleRate / 25) * frameAlign).coerceAtLeast(1024)
            var offset = (savedOffsetBytes / frameAlign) * frameAlign

            while (offset < audio.pcmBytes.size) {
                currentCoroutineContext().ensureActive()
                if (stopped) {
                    savedOffsetBytes = offset
                    break
                }
                if (paused) {
                    savedOffsetBytes = offset
                    onPaused()
                    return@withContext
                }
                val toWrite = min(chunkSize, audio.pcmBytes.size - offset)
                val written = track.write(audio.pcmBytes, offset, toWrite)
                if (written < 0) {
                    Log.e(TAG, "AudioTrack write error code: $written")
                    break
                }
                offset += written
                savedOffsetBytes = offset
            }

            if (!stopped && !paused && offset >= audio.pcmBytes.size) {
                // Allow tail buffer to drain briefly before releasing AudioTrack
                val tailMs = ((minBuffer.toLong() * 1000L) / (audio.sampleRate * frameAlign).coerceAtLeast(1)).coerceIn(80L, 450L)
                delay(tailMs)
                completed = true
                savedOffsetBytes = 0
                savedAudio = null
            }
        } catch (e: CancellationException) {
            savedOffsetBytes = savedOffsetBytes.coerceAtMost(audio.pcmBytes.size)
            throw e
        } finally {
            if (activeTrack === track) {
                releaseActiveTrack()
            } else {
                runCatching { track.release() }
            }
        }

        if (!paused) {
            onFinished(completed)
        }
    }

    private fun releaseActiveTrack() {
        val t = activeTrack
        activeTrack = null
        if (t != null) {
            runCatching { t.pause() }
            runCatching { t.flush() }
            runCatching { t.stop() }
            runCatching { t.release() }
        }
        abandonAudioFocus()
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener { }
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }.onFailure { Log.w(TAG, "AudioFocus request skipped: ${it.message}") }
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                am.abandonAudioFocus(null)
            }
        }
    }

    private fun buildExpressivePrompt(
        text: String,
        profile: VoiceProfile,
        localeTag: String,
        style: SpeakingStyle,
        speed: Float,
        isTeaching: Boolean
    ): String {
        val accentLine = when {
            localeTag.equals("en-IN", ignoreCase = true) -> "warm, natural Indian English accent"
            localeTag.startsWith("hi", ignoreCase = true) -> "authentic, warm, conversational Indian Hindi and Hinglish pronunciation"
            localeTag.equals("en-GB", ignoreCase = true) -> "warm, natural British English accent"
            localeTag.equals("en-AU", ignoreCase = true) -> "warm, natural Australian English accent"
            else -> profile.accentLabel
        }
        val feelingHint = when (style) {
            SpeakingStyle.FRIENDLY -> "genuine heartfelt warmth, smiling affectionate tone, natural human breath pauses, and deep empathy"
            SpeakingStyle.TEACHER -> "caring, proud, ultra-patient human teacher tone with crystal-clear pronunciation, joyful encouragement, and supportive warmth"
            SpeakingStyle.INTERVIEWER -> "calm, respectful, attentive human interviewer presence with realistic thoughtful pauses and rising question intonation"
            SpeakingStyle.CALM -> "soft, comforting, reassuring, deeply empathetic human voice that makes the listener feel safe and heard"
            SpeakingStyle.EMOTIONAL -> "deeply expressive, heartfelt human delivery with natural warmth, tenderness, and genuine emotional nuance"
            SpeakingStyle.EMPATHETIC -> "caring, gentle, attentive listening tone that deeply reassures the listener with soft natural pauses"
            SpeakingStyle.ENTHUSIASTIC -> "uplifting, joyful, genuinely encouraging human energy with bright expressive cadence"
            SpeakingStyle.EDUCATIONAL -> "structured, crystal-clear, patient instructional delivery ideal for step-by-step explanations"
            SpeakingStyle.INTERVIEW_PROFESSIONAL -> "poised, realistic corporate interviewer cadence with crisp articulation and natural question rise"
            SpeakingStyle.ENERGETIC -> "bright, motivating, genuinely excited human inflection, uplifting energy, and expressive emphasis"
            SpeakingStyle.PROFESSIONAL -> "confident, grounded, warm executive human presence with crisp natural rhythm"
            SpeakingStyle.NATURAL -> "real, soulful, unscripted everyday human emotion — gentle care on worries, genuine smile on greetings, curiosity on questions, pride on wins, and natural conversational breathing rhythm"
        }
        val paceDirective = VoiceSpeedHelper.geminiPaceInstruction(speed, isTeaching)
        return buildString {
            append("You are voicing ${profile.displayName}, a real, warm, naturally expressive ${profile.gender.label.lowercase()} companion and assistant at NEXTRA SKILL ")
            append("with a $accentLine. Speak the transcript below with $feelingHint. ")
            append("PACING: $paceDirective ")
            append("Sound 100% genuine, lively, and human — with natural pitch variation, gentle smile, real breath rhythm, and soft conversational intonation (never monotone, robotic, or overly dragged out). ")
            append("Pronounce Hindi, Sanskrit, Devanagari, regional Indian words, Hinglish, English words, names, and numbers smoothly and naturally. ")
            append("Speak ONLY the exact words inside TRANSCRIPT — never read instructions aloud.\n\n")
            append("TRANSCRIPT:\n")
            append(text)
        }
    }

    private fun decodeAudioBytes(raw: ByteArray, mimeType: String): DecodedPcmAudio {
        // Detect standard WAV (RIFF....WAVE) container header
        if (raw.size >= 44 &&
            raw[0] == 'R'.code.toByte() &&
            raw[1] == 'I'.code.toByte() &&
            raw[2] == 'F'.code.toByte() &&
            raw[3] == 'F'.code.toByte() &&
            raw[8] == 'W'.code.toByte() &&
            raw[9] == 'A'.code.toByte() &&
            raw[10] == 'V'.code.toByte() &&
            raw[11] == 'E'.code.toByte()
        ) {
            var pos = 12
            var sampleRate = 24000
            var channels = 1
            var bitDepth = 16
            while (pos + 8 <= raw.size) {
                val chunkId = String(raw, pos, 4, Charsets.US_ASCII)
                val chunkSize = ByteBuffer.wrap(raw, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val dataStart = pos + 8
                if (chunkSize < 0 || dataStart > raw.size) break
                when (chunkId) {
                    "fmt " -> if (chunkSize >= 16 && dataStart + 16 <= raw.size) {
                        val bb = ByteBuffer.wrap(raw, dataStart, 16).order(ByteOrder.LITTLE_ENDIAN)
                        bb.short // audioFormat (1 = PCM)
                        channels = bb.short.toInt().coerceIn(1, 2)
                        sampleRate = bb.int.coerceIn(8000, 48000)
                        bb.int // byteRate
                        bb.short // blockAlign
                        bitDepth = bb.short.toInt().let { if (it == 8) 8 else 16 }
                    }
                    "data" -> {
                        val end = min(raw.size, dataStart + chunkSize)
                        return DecodedPcmAudio(
                            pcmBytes = raw.copyOfRange(dataStart, end),
                            sampleRate = sampleRate,
                            channels = channels,
                            bitDepth = bitDepth
                        )
                    }
                }
                pos = dataStart + chunkSize + (chunkSize and 1)
            }
        }

        // Raw PCM fallback (e.g. audio/L16;codec=pcm;rate=24000)
        val parsedRate = RATE_MIME_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
        return DecodedPcmAudio(
            pcmBytes = raw,
            sampleRate = parsedRate.coerceIn(8000, 48000),
            channels = 1,
            bitDepth = 16
        )
    }
}
