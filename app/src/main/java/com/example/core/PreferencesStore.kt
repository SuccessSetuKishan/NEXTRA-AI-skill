package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceFallbackMode
import com.example.core.voice.VoiceProviderType
import com.example.core.voice.VoiceSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.nextraPrefsDataStore by preferencesDataStore(name = "nextra_preferences")

data class LocalAppPreferences(
    val themeMode: String = "DARK",
    val uiLanguage: String = "English",
    val reducedMotion: Boolean = false,
    val graphicsQuality: String = "MEDIUM",
    val aiSpeedMode: String = "FAST",
    val memoryEnabled: Boolean = true,
    val savedMemories: List<String> = emptyList(),
    val voiceSettings: VoiceSettings = VoiceSettings(),
    val voiceRatings: Map<String, Int> = emptyMap()
)

class PreferencesStore(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val uiLanguageKey = stringPreferencesKey("ui_language")
    private val reducedMotionKey = booleanPreferencesKey("reduced_motion")
    private val graphicsQualityKey = stringPreferencesKey("graphics_quality")
    private val aiSpeedModeKey = stringPreferencesKey("ai_speed_mode")
    private val memoryEnabledKey = booleanPreferencesKey("memory_enabled")
    private val savedMemoriesKey = stringPreferencesKey("saved_memories_json")

    // Voice Engine preferences
    private val defaultVoiceIdKey = stringPreferencesKey("voice_default_id")
    private val teacherVoiceIdKey = stringPreferencesKey("voice_teacher_id")
    private val interviewerVoiceIdKey = stringPreferencesKey("voice_interviewer_id")
    private val chatVoiceIdKey = stringPreferencesKey("voice_chat_id")
    private val codingVoiceIdKey = stringPreferencesKey("voice_coding_id")
    private val voiceProviderKey = stringPreferencesKey("voice_provider")
    private val voiceFallbackModeKey = stringPreferencesKey("voice_fallback_mode")
    private val voiceLanguageTagKey = stringPreferencesKey("voice_language_tag")
    private val voiceSpeedKey = floatPreferencesKey("voice_speed")
    private val voiceTeachingSpeedKey = floatPreferencesKey("voice_teaching_speed")
    private val voicePitchKey = floatPreferencesKey("voice_pitch")
    private val voiceVolumeKey = floatPreferencesKey("voice_volume")
    private val voiceStyleKey = stringPreferencesKey("voice_style")
    private val voiceAutoSpeakKey = booleanPreferencesKey("voice_auto_speak")
    private val voiceRatingsKey = stringPreferencesKey("voice_quality_ratings_json")

    val preferences: Flow<LocalAppPreferences> = context.nextraPrefsDataStore.data.map { prefs ->
        val provider = runCatching {
            VoiceProviderType.valueOf(prefs[voiceProviderKey] ?: VoiceProviderType.AUTO.name)
        }.getOrDefault(VoiceProviderType.AUTO)

        val fallbackMode = runCatching {
            VoiceFallbackMode.valueOf(prefs[voiceFallbackModeKey] ?: VoiceFallbackMode.AUTO_BACKUP.name)
        }.getOrDefault(VoiceFallbackMode.AUTO_BACKUP)

        val style = runCatching {
            SpeakingStyle.valueOf(prefs[voiceStyleKey] ?: SpeakingStyle.NATURAL.name)
        }.getOrDefault(SpeakingStyle.NATURAL)

        val parsedMemories = runCatching {
            val raw = prefs[savedMemoriesKey].orEmpty()
            if (raw.isBlank()) emptyList()
            else {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())

        val parsedRatings = runCatching {
            val raw = prefs[voiceRatingsKey].orEmpty()
            if (raw.isBlank()) emptyMap()
            else {
                val obj = JSONObject(raw)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = obj.optInt(k, 0)
                        if (v in 1..5) put(k, v)
                    }
                }
            }
        }.getOrDefault(emptyMap())

        LocalAppPreferences(
            themeMode = prefs[themeModeKey] ?: "DARK",
            uiLanguage = prefs[uiLanguageKey]?.takeIf { it.isNotBlank() } ?: "English",
            reducedMotion = prefs[reducedMotionKey] ?: false,
            graphicsQuality = prefs[graphicsQualityKey]?.takeIf { it in listOf("HIGH", "MEDIUM", "LOW") } ?: "MEDIUM",
            aiSpeedMode = prefs[aiSpeedModeKey]?.takeIf { it in listOf("FAST", "BALANCED") } ?: "FAST",
            memoryEnabled = prefs[memoryEnabledKey] ?: true,
            savedMemories = parsedMemories,
            voiceSettings = VoiceSettings(
                defaultVoiceId = prefs[defaultVoiceIdKey] ?: "gem_f_indian_aria",
                teacherVoiceId = prefs[teacherVoiceIdKey] ?: "gem_f_indian_aria",
                interviewerVoiceId = prefs[interviewerVoiceIdKey] ?: "gem_m_pro_charon",
                chatVoiceId = prefs[chatVoiceIdKey] ?: "gem_f_indian_aria",
                codingVoiceId = prefs[codingVoiceIdKey] ?: "gem_m_indian_arjun",
                providerType = provider,
                fallbackMode = fallbackMode,
                languageTag = prefs[voiceLanguageTagKey] ?: "en-IN",
                speed = (prefs[voiceSpeedKey] ?: 1.00f).coerceIn(0.50f, 1.50f),
                teachingSpeed = (prefs[voiceTeachingSpeedKey] ?: 0.95f).coerceIn(0.50f, 1.50f),
                pitch = (prefs[voicePitchKey] ?: 1.0f).coerceIn(0.65f, 1.5f),
                volume = (prefs[voiceVolumeKey] ?: 0.95f).coerceIn(0.05f, 1.0f),
                style = style,
                autoSpeakReplies = prefs[voiceAutoSpeakKey] ?: true
            ),
            voiceRatings = parsedRatings
        )
    }

    suspend fun setThemeMode(mode: String) {
        val safeMode = if (mode in listOf("DARK", "LIGHT", "SYSTEM")) mode else "DARK"
        context.nextraPrefsDataStore.edit { it[themeModeKey] = safeMode }
    }

    suspend fun setUiLanguage(language: String) {
        val safe = language.trim().takeIf { it.isNotBlank() } ?: "English"
        context.nextraPrefsDataStore.edit { it[uiLanguageKey] = safe }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.nextraPrefsDataStore.edit { it[reducedMotionKey] = enabled }
    }

    suspend fun setGraphicsQuality(quality: String) {
        val safe = if (quality in listOf("HIGH", "MEDIUM", "LOW")) quality else "MEDIUM"
        context.nextraPrefsDataStore.edit { it[graphicsQualityKey] = safe }
    }

    suspend fun setAiSpeedMode(mode: String) {
        val safe = if (mode in listOf("FAST", "BALANCED")) mode else "FAST"
        context.nextraPrefsDataStore.edit { it[aiSpeedModeKey] = safe }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.nextraPrefsDataStore.edit { it[memoryEnabledKey] = enabled }
    }

    suspend fun setSavedMemories(items: List<String>) {
        val arr = JSONArray()
        items.map { it.trim() }.filter { it.isNotEmpty() }.take(30).forEach { arr.put(it) }
        context.nextraPrefsDataStore.edit { it[savedMemoriesKey] = arr.toString() }
    }

    suspend fun updateVoiceSettings(settings: VoiceSettings) {
        context.nextraPrefsDataStore.edit { prefs ->
            prefs[defaultVoiceIdKey] = settings.defaultVoiceId
            prefs[teacherVoiceIdKey] = settings.teacherVoiceId
            prefs[interviewerVoiceIdKey] = settings.interviewerVoiceId
            prefs[chatVoiceIdKey] = settings.chatVoiceId
            prefs[codingVoiceIdKey] = settings.codingVoiceId
            prefs[voiceProviderKey] = settings.providerType.name
            prefs[voiceFallbackModeKey] = settings.fallbackMode.name
            prefs[voiceLanguageTagKey] = settings.languageTag
            prefs[voiceSpeedKey] = settings.speed.coerceIn(0.50f, 1.50f)
            prefs[voiceTeachingSpeedKey] = settings.teachingSpeed.coerceIn(0.50f, 1.50f)
            prefs[voicePitchKey] = settings.pitch.coerceIn(0.65f, 1.5f)
            prefs[voiceVolumeKey] = settings.volume.coerceIn(0.05f, 1.0f)
            prefs[voiceStyleKey] = settings.style.name
            prefs[voiceAutoSpeakKey] = settings.autoSpeakReplies
        }
    }

    suspend fun setVoiceRating(ratingKey: String, stars: Int) {
        val clamped = stars.coerceIn(1, 5)
        context.nextraPrefsDataStore.edit { prefs ->
            val current = runCatching {
                val raw = prefs[voiceRatingsKey].orEmpty()
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }.getOrDefault(JSONObject())
            current.put(ratingKey.take(120), clamped)
            prefs[voiceRatingsKey] = current.toString()
        }
    }
}
