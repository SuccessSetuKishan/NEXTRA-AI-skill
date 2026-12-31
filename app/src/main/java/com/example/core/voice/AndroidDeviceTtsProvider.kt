package com.example.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidTtsVoice
import android.util.Log
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Real on-device Android TextToSpeech provider adapter.
 * Enumerates genuinely installed device voices and splits text into sentences
 * so Interrupt and Resume work deterministically.
 */
private const val DEVICE_TTS_TAG = "AndroidDeviceTts"

class AndroidDeviceTtsProvider(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false
    private val readyWaiters = mutableListOf<() -> Unit>()

    private var sentenceQueue: List<String> = emptyList()
    private var currentSentenceIndex: Int = 0
    private var lastLocaleTag: String = "en-US"
    private var lastDeviceVoiceName: String? = null
    private var lastPitch: Float = 1.0f
    private var lastSpeed: Float = VoiceSpeedHelper.DEFAULT_SPEED
    private var lastVolume: Float = 0.95f
    private var lastPauseMs: Long = 120L
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingPauseRunnable: Runnable? = null
    @Volatile
    private var pausedOrInterrupted: Boolean = false

    private var onStartCallback: (() -> Unit)? = null
    private var onSentenceChangedCallback: ((index: Int, sentence: String) -> Unit)? = null
    private var onDoneCallback: ((completedAll: Boolean) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                runCatching {
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        Log.d(DEVICE_TTS_TAG, "Speaking utterance=$utteranceId")
                        onStartCallback?.invoke()
                    }

                    override fun onDone(utteranceId: String?) {
                        if (pausedOrInterrupted) return
                        currentSentenceIndex += 1
                        if (currentSentenceIndex < sentenceQueue.size) {
                            val r = Runnable {
                                if (!pausedOrInterrupted) speakCurrentSentence()
                            }
                            pendingPauseRunnable = r
                            mainHandler.postDelayed(r, lastPauseMs)
                        } else {
                            sentenceQueue = emptyList()
                            currentSentenceIndex = 0
                            abandonAudioFocus()
                            onDoneCallback?.invoke(true)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        Log.e(DEVICE_TTS_TAG, "TTS error on utterance=$utteranceId")
                        abandonAudioFocus()
                        onErrorCallback?.invoke("On-device speech synthesis failed for this sentence.")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        Log.e(DEVICE_TTS_TAG, "TTS error code=$errorCode utterance=$utteranceId")
                        abandonAudioFocus()
                        onErrorCallback?.invoke("On-device TTS error (code $errorCode).")
                    }
                })
            } else {
                Log.e(DEVICE_TTS_TAG, "TextToSpeech init failed with status=$status")
            }
            val waiters = synchronized(readyWaiters) {
                val copy = readyWaiters.toList()
                readyWaiters.clear()
                copy
            }
            waiters.forEach { it() }
        }
    }

    suspend fun awaitReady(): Boolean {
        if (isReady) return true
        return suspendCancellableCoroutine { cont ->
            synchronized(readyWaiters) {
                if (isReady) {
                    if (cont.isActive) cont.resume(true)
                    return@suspendCancellableCoroutine
                }
                readyWaiters.add {
                    if (cont.isActive) cont.resume(isReady)
                }
            }
        }
    }

    fun getAvailableDeviceVoiceProfiles(): List<VoiceProfile> {
        val engine = tts ?: return emptyList()
        if (!isReady) return emptyList()
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        return voices
            .filter { it.locale != null }
            .sortedWith(compareBy({ it.locale.language }, { it.isNetworkConnectionRequired }, { it.name }))
            .take(36)
            .map { v -> toVoiceProfile(v) }
    }

    fun hasResumableQueue(): Boolean =
        sentenceQueue.isNotEmpty() && currentSentenceIndex < sentenceQueue.size

    private var lastPreferredGender: VoiceGender = VoiceGender.UNSPECIFIED
    private var lastLocaleFallbackNote: String? = null

    fun isReadyNow(): Boolean = isReady

    fun getLastLocaleFallbackNote(): String? = lastLocaleFallbackNote

    fun speak(
        text: String,
        localeTag: String,
        preferredVoiceName: String?,
        preferredGender: VoiceGender = VoiceGender.UNSPECIFIED,
        pitch: Float,
        speed: Float,
        volume: Float,
        pauseBetweenSentencesMs: Long = VoiceSpeedHelper.interSentencePauseMs(speed, isTeaching = false),
        onSentenceChanged: ((index: Int, sentence: String) -> Unit)? = null,
        onStarted: () -> Unit,
        onFinished: (completedAll: Boolean) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        val engine = tts ?: return false
        if (!isReady) {
            onError("On-device TTS engine is still initializing. Please try again.")
            return false
        }
        val cleanText = text.trim().take(3800)
        if (cleanText.isEmpty()) {
            onFinished(true)
            return true
        }

        cancelPendingPause()
        pausedOrInterrupted = false
        sentenceQueue = splitIntoSentences(cleanText)
        currentSentenceIndex = 0
        lastLocaleTag = localeTag
        lastDeviceVoiceName = preferredVoiceName
        lastPreferredGender = preferredGender
        lastPitch = pitch.coerceIn(0.55f, 1.8f)
        lastSpeed = VoiceSpeedHelper.clamp(speed)
        lastVolume = volume.coerceIn(0.05f, 1.0f)
        lastPauseMs = pauseBetweenSentencesMs.coerceIn(40L, 900L)
        lastLocaleFallbackNote = null

        onStartCallback = onStarted
        onSentenceChangedCallback = onSentenceChanged
        onDoneCallback = onFinished
        onErrorCallback = onError

        applyVoiceAndParams(engine)
        return speakCurrentSentence()
    }

    fun resume(
        onStarted: () -> Unit,
        onFinished: (completedAll: Boolean) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        if (!hasResumableQueue()) return false
        val engine = tts ?: return false
        if (!isReady) return false
        pausedOrInterrupted = false
        onStartCallback = onStarted
        onDoneCallback = onFinished
        onErrorCallback = onError
        applyVoiceAndParams(engine)
        return speakCurrentSentence()
    }

    fun pause() {
        pausedOrInterrupted = true
        cancelPendingPause()
        runCatching { tts?.stop() }
        abandonAudioFocus()
    }

    fun stop(clearQueue: Boolean = true) {
        pausedOrInterrupted = true
        cancelPendingPause()
        runCatching { tts?.stop() }
        abandonAudioFocus()
        if (clearQueue) {
            sentenceQueue = emptyList()
            currentSentenceIndex = 0
        }
    }

    private fun cancelPendingPause() {
        pendingPauseRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingPauseRunnable = null
    }

    fun shutdown() {
        stop(clearQueue = true)
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
    }

    private fun applyVoiceAndParams(engine: TextToSpeech) {
        val targetLocale = Locale.forLanguageTag(lastLocaleTag)
        val installedVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        var matchedGenderVoice = false

        val chosenVoice: AndroidTtsVoice? = if (!lastDeviceVoiceName.isNullOrBlank()) {
            installedVoices.firstOrNull { it.name == lastDeviceVoiceName }
        } else {
            val exactLocaleVoices = installedVoices.filter {
                it.locale != null &&
                    it.locale.language == targetLocale.language &&
                    it.locale.country.equals(targetLocale.country, ignoreCase = true)
            }
            val sameLangVoices = if (exactLocaleVoices.isNotEmpty()) {
                exactLocaleVoices
            } else {
                installedVoices.filter { it.locale != null && it.locale.language == targetLocale.language }
            }
            val englishVoices = installedVoices.filter { it.locale != null && it.locale.language == "en" }
            val candidatePool = when {
                sameLangVoices.isNotEmpty() -> sameLangVoices
                englishVoices.isNotEmpty() -> {
                    lastLocaleFallbackNote = "Device pack for $lastLocaleTag not installed; using English TTS."
                    englishVoices
                }
                else -> installedVoices.toList()
            }
            val genderMatches = if (lastPreferredGender != VoiceGender.UNSPECIFIED) {
                candidatePool.filter { inferGender(it.name) == lastPreferredGender }
            } else emptyList()
            val genderMatch = genderMatches.maxByOrNull { it.quality }
            if (genderMatch != null) {
                matchedGenderVoice = true
                genderMatch
            } else {
                candidatePool.maxByOrNull { it.quality } ?: candidatePool.firstOrNull()
            }
        }

        if (chosenVoice != null) {
            runCatching { engine.voice = chosenVoice }
        } else {
            val avail = runCatching { engine.isLanguageAvailable(targetLocale) }.getOrDefault(TextToSpeech.LANG_MISSING_DATA)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                runCatching { engine.language = targetLocale }
            } else {
                val enAvail = runCatching { engine.isLanguageAvailable(Locale.ENGLISH) }.getOrDefault(TextToSpeech.LANG_MISSING_DATA)
                if (enAvail >= TextToSpeech.LANG_AVAILABLE) {
                    runCatching { engine.language = Locale.ENGLISH }
                    lastLocaleFallbackNote = "Device pack for $lastLocaleTag not installed; using English TTS."
                } else {
                    runCatching { engine.language = Locale.getDefault() }
                }
            }
        }

        // Apply distinct acoustic male/female pitch & pace tuning when no explicit gender-matched voice exists
        val effectivePitch: Float
        val effectiveSpeed: Float
        if (lastDeviceVoiceName.isNullOrBlank() && !matchedGenderVoice && lastPreferredGender != VoiceGender.UNSPECIFIED) {
            if (lastPreferredGender == VoiceGender.MALE) {
                effectivePitch = (lastPitch * 0.78f).coerceIn(0.62f, 1.30f)
                effectiveSpeed = (lastSpeed * 0.97f).coerceIn(0.50f, 1.50f)
                val note = "Acoustic male tuning applied on installed device voice."
                lastLocaleFallbackNote = listOfNotNull(lastLocaleFallbackNote, note).joinToString(" ")
            } else {
                effectivePitch = (lastPitch * 1.16f).coerceIn(0.80f, 1.48f)
                effectiveSpeed = (lastSpeed * 1.01f).coerceIn(0.50f, 1.50f)
                val note = "Acoustic female tuning applied on installed device voice."
                lastLocaleFallbackNote = listOfNotNull(lastLocaleFallbackNote, note).joinToString(" ")
            }
        } else {
            effectivePitch = lastPitch
            effectiveSpeed = lastSpeed
        }

        runCatching { engine.setPitch(effectivePitch) }
        runCatching { engine.setSpeechRate(effectiveSpeed) }
        Log.d(DEVICE_TTS_TAG, "Selected voice=${chosenVoice?.name ?: "default"} matchedGender=$matchedGenderVoice targetGender=$lastPreferredGender pitch=$effectivePitch speed=$effectiveSpeed")
    }

    private fun inferGender(voiceName: String): VoiceGender {
        val lower = voiceName.lowercase(Locale.ROOT)
        return when {
            listOf(
                "female", "-f-", "_f_", "sfg", "sfb", "tpf", "tpc", "iob", "hie", "hia", "hic", "hcf",
                "ena", "end", "enf", "eng", "ene", "enc", "ahp", "gba", "gbc", "fis",
                "wavenet-a", "wavenet-c", "wavenet-e", "wavenet-f",
                "neural2-a", "neural2-c", "neural2-e", "neural2-f",
                "joanna", "salli", "kendra", "kimberly", "ivy", "amy", "emma", "raveena", "aditi", "aria", "samantha", "karen", "moira", "tessa"
            ).any { lower.contains(it) } -> VoiceGender.FEMALE
            listOf(
                "male", "-m-", "_m_", "iom", "iog", "iol", "sfd", "hid", "hib", "enb", "enm",
                "rjs", "gbb", "gbd", "tpd",
                "wavenet-b", "wavenet-d", "neural2-b", "neural2-d",
                "matthew", "joey", "justin", "brian", "russell", "daniel", "oliver", "arjun", "vikram", "alex", "fred"
            ).any { lower.contains(it) } -> VoiceGender.MALE
            else -> VoiceGender.UNSPECIFIED
        }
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
        }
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

    private fun speakCurrentSentence(): Boolean {
        val engine = tts ?: return false
        val sentence = sentenceQueue.getOrNull(currentSentenceIndex) ?: return false
        onSentenceChangedCallback?.invoke(currentSentenceIndex, sentence)
        requestAudioFocus()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, lastVolume.coerceIn(0.25f, 1.0f))
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val result = engine.speak(sentence, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        if (result != TextToSpeech.SUCCESS) {
            Log.e(DEVICE_TTS_TAG, "engine.speak returned $result for sentence len=${sentence.length}")
        }
        return result == TextToSpeech.SUCCESS
    }

    private fun splitIntoSentences(text: String): List<String> {
        val parts = text.split(Regex("(?<=[.!?।\\n])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.isEmpty()) listOf(text) else parts
    }

    private fun toVoiceProfile(v: AndroidTtsVoice): VoiceProfile {
        val inferredGender = inferGender(v.name)
        val localeTag = v.locale.toLanguageTag()
        val langLabel = v.locale.displayLanguage.ifBlank { localeTag }
        val countryLabel = v.locale.displayCountry.ifBlank { "Device" }
        val shortName = v.name.substringAfterLast("-").take(12).replaceFirstChar { it.uppercase() }
        val mode = if (v.isNetworkConnectionRequired) "Network" else "Offline"

        return VoiceProfile(
            id = "dev_${v.name}",
            displayName = "$langLabel ($shortName)",
            gender = inferredGender,
            providerType = VoiceProviderType.ANDROID_DEVICE,
            providerVoiceName = v.name,
            localeTag = localeTag,
            accentLabel = "$countryLabel • $mode",
            languageLabel = v.locale.displayName.ifBlank { localeTag },
            personaTag = "Installed $mode",
            description = if (inferredGender == VoiceGender.UNSPECIFIED) {
                "Installed Android TTS voice (${v.name}). Gender is not reported by the engine."
            } else {
                "Installed Android TTS voice (${v.name}). Gender label inferred from voice name."
            },
            recommendedStyle = SpeakingStyle.NATURAL,
            isInstalledOnDevice = true,
            requiresNetwork = v.isNetworkConnectionRequired,
            genderIsHeuristic = true
        )
    }
}
