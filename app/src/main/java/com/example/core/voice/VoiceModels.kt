package com.example.core.voice

enum class VoiceGender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    UNSPECIFIED("Unspecified")
}

enum class VoiceProviderType(val label: String, val subtitle: String) {
    AUTO("Auto (AI + Fallback)", "Uses Gemini AI neural voices with automatic on-device fallback on network issues."),
    GEMINI_AI_TTS("Gemini AI Voice", "Natural cloud neural speech via Firebase AI Logic (requires internet)."),
    ANDROID_DEVICE("On-Device TTS", "Uses only speech voices currently installed on this Android device.")
}

enum class VoicePlaybackState(val label: String) {
    IDLE("Ready"),
    SYNTHESIZING("Generating audio..."),
    SPEAKING("Speaking"),
    PAUSED("Paused"),
    INTERRUPTED("Interrupted"),
    ERROR("Audio error")
}

enum class VoiceFallbackMode(val label: String, val subtitle: String) {
    ASK_FIRST("Ask First", "Ask before switching to robotic on-device TTS when cloud neural speech fails."),
    AUTO_BACKUP("Auto Backup", "Switch to on-device TTS on failure with a visible notice banner."),
    NEURAL_ONLY("Neural Only", "Never fall back to on-device TTS; show the exact error with Retry.")
}

enum class SpeakingStyle(
    val label: String,
    val deliveryHint: String,
    val defaultSpeed: Float = 1.0f,
    val defaultPitch: Float = 1.0f
) {
    NATURAL("Natural", "warm, expressive, conversational human rhythm with natural pauses and gentle breathing cadence", 1.00f, 1.0f),
    PROFESSIONAL("Professional", "clear, confident, well-paced executive tone with crisp articulation", 1.00f, 0.98f),
    FRIENDLY("Friendly", "smiling, lively, approachable everyday tone with natural expressive intonation", 1.00f, 1.03f),
    CALM("Calm", "gentle, soothing, relaxed pace with soft pauses between ideas", 0.90f, 0.96f),
    EMOTIONAL("Emotional", "heartfelt, deeply expressive human delivery with natural warmth and emotional nuance", 0.96f, 1.01f),
    EMPATHETIC("Empathetic", "supportive, caring, gentle listening tone that reassures the listener with soft pauses", 0.93f, 0.98f),
    ENTHUSIASTIC("Enthusiastic", "uplifting, joyful, encouraging delivery with crisp dynamic energy", 1.04f, 1.04f),
    EDUCATIONAL("Educational", "clear, structured, step-by-step instructional tone ideal for learning new concepts", 0.95f, 1.00f),
    INTERVIEW_PROFESSIONAL("Interview Pro", "poised, realistic corporate interviewer cadence with sharp articulation and natural question rise", 1.00f, 0.98f),
    ENERGETIC("Energetic", "bright, motivating, dynamic inflection with crisp natural articulation", 1.05f, 1.04f),
    TEACHER("Teacher", "patient, clear, encouraging human teacher delivery with crisp pronunciation and short helpful pauses", 0.95f, 1.0f),
    INTERVIEWER("Interviewer", "composed, polite, realistic corporate interviewer delivery with natural question intonation", 1.00f, 0.98f)
}

enum class VoiceModuleSlot(val label: String) {
    DEFAULT("Default"),
    TEACHER("Teacher"),
    INTERVIEWER("Interviewer"),
    CHAT("Chat"),
    CODING("Coding")
}

data class VoiceLanguageOption(
    val id: String,
    val label: String,
    val localeTag: String,
    val accentLabel: String,
    val sampleGreeting: String
)

data class VoiceProfile(
    val id: String,
    val displayName: String,
    val gender: VoiceGender,
    val providerType: VoiceProviderType,
    val providerVoiceName: String,
    val localeTag: String,
    val accentLabel: String,
    val languageLabel: String,
    val personaTag: String,
    val description: String,
    val recommendedStyle: SpeakingStyle,
    val isInstalledOnDevice: Boolean = false,
    val requiresNetwork: Boolean = true,
    val genderIsHeuristic: Boolean = false
)

object VoiceSpeedHelper {
    const val DEFAULT_SPEED: Float = 1.00f
    const val DEFAULT_TEACHING_SPEED: Float = 0.95f
    val presets: List<Float> = listOf(0.50f, 0.75f, 0.85f, 1.00f, 1.25f, 1.50f)

    fun clamp(speed: Float): Float = speed.coerceIn(0.50f, 1.50f)

    fun format(speed: Float): String = "%.2fx".format(clamp(speed))

    fun paceLabel(speed: Float): String = when {
        speed <= 0.55f -> "Extra Slow (0.50x)"
        speed <= 0.78f -> "Slow & Clear (0.75x)"
        speed <= 0.90f -> "Gentle (0.85x)"
        speed <= 1.08f -> "Natural (1.00x)"
        speed <= 1.32f -> "Brisk (1.25x)"
        else -> "Fast (1.50x)"
    }

    /**
     * Generates native pacing instructions sent straight into Gemini AI TTS
     * so the neural voice speaks at a genuine human speed without robotic audio stretching.
     */
    fun geminiPaceInstruction(speed: Float, isTeaching: Boolean): String {
        val s = clamp(speed)
        val extraTeacherNote = if (isTeaching) {
            " Use brief, natural breath pauses after key terms so a student can follow easily without dragging."
        } else ""
        return when {
            s <= 0.55f -> "Speak VERY SLOWLY and deliberately at roughly half normal speed. Articulate every syllable cleanly with generous pauses between phrases and sentences.$extraTeacherNote"
            s <= 0.78f -> "Speak SLOWLY and patiently (~105-120 words per minute). Take soft natural breath pauses between sentences and emphasize important words clearly.$extraTeacherNote"
            s <= 0.90f -> "Speak at a relaxed, calm, clear human pace (~130-140 words per minute) with smooth flow and gentle pauses.$extraTeacherNote"
            s <= 1.08f -> "Speak at a crisp, warm, natural everyday human conversational pace (~145-160 words per minute) — lively, fluid, and effortless to listen to.$extraTeacherNote"
            s <= 1.32f -> "Speak at a brisk, energetic, crisp pace (~170-185 words per minute) while keeping every word crystal clear."
            else -> "Speak at a fast, lively pace (~195-215 words per minute) while keeping pronunciation distinct."
        }
    }

    /**
     * Keep PlaybackParams untouched (1.00f) around normal/gentle speeds so neural female/male
     * voices retain 100% pure studio quality without any pitch or metallic artifacts.
     */
    fun geminiPlaybackRateAdjustment(requestedSpeed: Float): Float {
        val s = clamp(requestedSpeed)
        return when {
            s <= 0.55f -> 0.85f
            s <= 0.78f -> 0.93f
            s <= 1.08f -> 1.00f
            s <= 1.32f -> 1.12f
            else -> 1.24f
        }
    }

    fun interSentencePauseMs(speed: Float, isTeaching: Boolean): Long {
        val s = clamp(speed)
        val base = when {
            s <= 0.55f -> 450L
            s <= 0.78f -> 300L
            s <= 0.90f -> 180L
            s <= 1.08f -> 110L
            s <= 1.32f -> 70L
            else -> 40L
        }
        return if (isTeaching) (base + 70L).coerceAtMost(550L) else base
    }
}

data class VoiceSettings(
    val defaultVoiceId: String = "gem_f_indian_aria",
    val teacherVoiceId: String = "gem_f_indian_aria",
    val interviewerVoiceId: String = "gem_m_pro_charon",
    val chatVoiceId: String = "gem_f_indian_aria",
    val codingVoiceId: String = "gem_m_indian_arjun",
    val providerType: VoiceProviderType = VoiceProviderType.AUTO,
    val fallbackMode: VoiceFallbackMode = VoiceFallbackMode.AUTO_BACKUP,
    val languageTag: String = "en-IN",
    val speed: Float = VoiceSpeedHelper.DEFAULT_SPEED,
    val teachingSpeed: Float = VoiceSpeedHelper.DEFAULT_TEACHING_SPEED,
    val pitch: Float = 1.0f,
    val volume: Float = 0.95f,
    val style: SpeakingStyle = SpeakingStyle.NATURAL,
    val autoSpeakReplies: Boolean = true
) {
    fun voiceIdFor(slot: VoiceModuleSlot): String = when (slot) {
        VoiceModuleSlot.DEFAULT -> defaultVoiceId
        VoiceModuleSlot.TEACHER -> teacherVoiceId
        VoiceModuleSlot.INTERVIEWER -> interviewerVoiceId
        VoiceModuleSlot.CHAT -> chatVoiceId
        VoiceModuleSlot.CODING -> codingVoiceId
    }

    fun effectiveSpeedFor(style: SpeakingStyle): Float =
        if (style == SpeakingStyle.TEACHER || style == SpeakingStyle.EDUCATIONAL) teachingSpeed else speed
}

data class PendingVoiceFallback(
    val text: String,
    val profile: VoiceProfile,
    val localeTag: String,
    val style: SpeakingStyle,
    val pitch: Float,
    val speed: Float,
    val volume: Float,
    val reason: String,
    val testCaseId: String? = null
)

data class VoiceTelemetry(
    val lastProviderUsed: String = "None yet",
    val lastModelOrEngine: String = "",
    val lastLatencyMs: Long? = null,
    val totalRequests: Int = 0,
    val fallbackCount: Int = 0,
    val lastError: String? = null,
    val fallbackNotice: String? = null,
    val lastTestId: String? = null
)

data class VoiceQualityTestCase(
    val id: String,
    val category: String,
    val localeTag: String,
    val sampleText: String,
    val focusHint: String
)

object VoiceCatalog {
    const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"

    val supportedLanguages: List<VoiceLanguageOption> = listOf(
        VoiceLanguageOption(
            id = "en-IN",
            label = "English (India)",
            localeTag = "en-IN",
            accentLabel = "Indian English",
            sampleGreeting = "Namaste! I am your AI coach at NEXTRA SKILL. Shall we practice speaking clearly today?"
        ),
        VoiceLanguageOption(
            id = "hi-IN",
            label = "Hindi (हिंदी)",
            localeTag = "hi-IN",
            accentLabel = "Natural Hindi",
            sampleGreeting = "नमस्ते! मैं नेक्स्त्रा स्किल से आपकी AI आवाज़ हूँ। चलिए आज सहजता से अभ्यास करते हैं।"
        ),
        VoiceLanguageOption(
            id = "hinglish",
            label = "Hinglish",
            localeTag = "hi-IN",
            accentLabel = "Conversational Hinglish",
            sampleGreeting = "Hi! Aaj hum interview aur daily English speaking ki practice karenge. Ready ho?"
        ),
        VoiceLanguageOption(
            id = "en-US",
            label = "English (US)",
            localeTag = "en-US",
            accentLabel = "American English",
            sampleGreeting = "Hi there! I'm your AI practice partner at NEXTRA SKILL. Ready to build confidence today?"
        ),
        VoiceLanguageOption(
            id = "en-GB",
            label = "English (UK)",
            localeTag = "en-GB",
            accentLabel = "British English",
            sampleGreeting = "Hello! Let's work together on fluent communication and clear pronunciation today."
        ),
        VoiceLanguageOption(
            id = "en-AU",
            label = "English (AU)",
            localeTag = "en-AU",
            accentLabel = "Australian English",
            sampleGreeting = "G'day! Excited to help you sharpen your interview answers and everyday speaking."
        ),
        VoiceLanguageOption(
            id = "es-ES",
            label = "Spanish",
            localeTag = "es-ES",
            accentLabel = "Spanish",
            sampleGreeting = "¡Hola! Hoy practicaremos conversación natural y pronunciación clara."
        ),
        VoiceLanguageOption(
            id = "fr-FR",
            label = "French",
            localeTag = "fr-FR",
            accentLabel = "French",
            sampleGreeting = "Bonjour ! Pratiquons ensemble votre expression orale avec naturel."
        ),
        VoiceLanguageOption(
            id = "de-DE",
            label = "German",
            localeTag = "de-DE",
            accentLabel = "German",
            sampleGreeting = "Hallo! Lass uns heute gemeinsam flüssiges und klares Sprechen üben."
        ),
        VoiceLanguageOption(
            id = "ja-JP",
            label = "Japanese",
            localeTag = "ja-JP",
            accentLabel = "Japanese",
            sampleGreeting = "こんにちは！今日も自然な会話と発音を一緒に練習しましょう。"
        )
    )

    /**
     * Curated male & female AI-generated neural voices mapped to verified Gemini prebuilt voices.
     * Accent/language guidance is supplied via SpeechConfig languageCode and style prompting.
     */
    val geminiVoices: List<VoiceProfile> = listOf(
        // Male Voices
        VoiceProfile(
            id = "gem_m_indian_arjun",
            displayName = "Arjun",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Sadaltager",
            localeTag = "en-IN",
            accentLabel = "Indian English",
            languageLabel = "English / Hinglish",
            personaTag = "Indian Male",
            description = "Warm, knowledgeable Indian-accented mentor voice ideal for tutoring and career coaching.",
            recommendedStyle = SpeakingStyle.TEACHER
        ),
        VoiceProfile(
            id = "gem_m_hindi_rohan",
            displayName = "Rohan",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Achird",
            localeTag = "hi-IN",
            accentLabel = "Hindi & Hinglish",
            languageLabel = "Hindi / Hinglish",
            personaTag = "Hindi Male",
            description = "Friendly, natural Hindi and Hinglish conversational delivery with smooth code-switching.",
            recommendedStyle = SpeakingStyle.FRIENDLY
        ),
        VoiceProfile(
            id = "gem_m_pro_charon",
            displayName = "Vikram",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Charon",
            localeTag = "en-US",
            accentLabel = "International English",
            languageLabel = "English",
            personaTag = "Professional Male",
            description = "Composed, lower-register informative voice built for realistic mock interviews.",
            recommendedStyle = SpeakingStyle.INTERVIEWER
        ),
        VoiceProfile(
            id = "gem_m_friendly_achird",
            displayName = "Liam",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Puck",
            localeTag = "en-US",
            accentLabel = "American English",
            languageLabel = "English",
            personaTag = "Friendly Male",
            description = "Upbeat, relatable conversational partner voice for everyday speaking practice.",
            recommendedStyle = SpeakingStyle.FRIENDLY
        ),
        VoiceProfile(
            id = "gem_m_calm_orus",
            displayName = "Oliver",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Orus",
            localeTag = "en-GB",
            accentLabel = "British English",
            languageLabel = "English",
            personaTag = "Calm Male",
            description = "Steady, reassuring British English delivery suited for focused explanations.",
            recommendedStyle = SpeakingStyle.CALM
        ),
        VoiceProfile(
            id = "gem_m_energetic_fenrir",
            displayName = "Marcus",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Fenrir",
            localeTag = "en-AU",
            accentLabel = "Australian English",
            languageLabel = "English",
            personaTag = "Energetic Male",
            description = "Expressive, motivating male voice great for roleplay and presentation energy.",
            recommendedStyle = SpeakingStyle.ENERGETIC
        ),
        VoiceProfile(
            id = "gem_m_exec_alnilam",
            displayName = "Kabir",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Alnilam",
            localeTag = "en-IN",
            accentLabel = "Global Executive",
            languageLabel = "English / Hindi",
            personaTag = "Executive Male",
            description = "Clear, firm leadership tone for behavioral and panel interview simulations.",
            recommendedStyle = SpeakingStyle.PROFESSIONAL
        ),
        VoiceProfile(
            id = "gem_m_casual_zuben",
            displayName = "Devon",
            gender = VoiceGender.MALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Zubenelgenubi",
            localeTag = "en-US",
            accentLabel = "American English",
            languageLabel = "English",
            personaTag = "Casual Male",
            description = "Relaxed, natural everyday cadence for informal dialogues and quick drills.",
            recommendedStyle = SpeakingStyle.NATURAL
        ),

        // Female Voices
        VoiceProfile(
            id = "gem_f_indian_aria",
            displayName = "Aria",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Sulafat",
            localeTag = "en-IN",
            accentLabel = "Indian English",
            languageLabel = "English / Hinglish",
            personaTag = "Indian Female",
            description = "Warm, expressive Indian English coach voice for lessons, Q&A, and daily confidence.",
            recommendedStyle = SpeakingStyle.FRIENDLY
        ),
        VoiceProfile(
            id = "gem_f_hindi_ananya",
            displayName = "Ananya",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Callirrhoe",
            localeTag = "hi-IN",
            accentLabel = "Hindi & Hinglish",
            languageLabel = "Hindi / Hinglish",
            personaTag = "Hindi Female",
            description = "Easy-going, clear Hindi and Hinglish teacher voice with gentle pacing.",
            recommendedStyle = SpeakingStyle.TEACHER
        ),
        VoiceProfile(
            id = "gem_f_pro_kore",
            displayName = "Elena",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Kore",
            localeTag = "en-US",
            accentLabel = "American English",
            languageLabel = "English",
            personaTag = "Professional Female",
            description = "Articulate, confident corporate voice ideal for technical and HR mock interviews.",
            recommendedStyle = SpeakingStyle.PROFESSIONAL
        ),
        VoiceProfile(
            id = "gem_f_friendly_aoede",
            displayName = "Maya",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Aoede",
            localeTag = "en-US",
            accentLabel = "International English",
            languageLabel = "English",
            personaTag = "Friendly Female",
            description = "Breezy, natural conversational rhythm with lifelike pauses and warmth.",
            recommendedStyle = SpeakingStyle.NATURAL
        ),
        VoiceProfile(
            id = "gem_f_calm_vindemiatrix",
            displayName = "Claire",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Vindemiatrix",
            localeTag = "en-GB",
            accentLabel = "British English",
            languageLabel = "English",
            personaTag = "Calm Female",
            description = "Gentle, composed British English voice perfect for pronunciation coaching.",
            recommendedStyle = SpeakingStyle.CALM
        ),
        VoiceProfile(
            id = "gem_f_energetic_zephyr",
            displayName = "Sophia",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Zephyr",
            localeTag = "en-AU",
            accentLabel = "Australian English",
            languageLabel = "English",
            personaTag = "Energetic Female",
            description = "Bright, crisp voice that keeps speaking drills engaging and energetic.",
            recommendedStyle = SpeakingStyle.ENERGETIC
        ),
        VoiceProfile(
            id = "gem_f_mature_gacrux",
            displayName = "Meera",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Gacrux",
            localeTag = "en-IN",
            accentLabel = "Indian Executive",
            languageLabel = "English / Hindi",
            personaTag = "Senior Female",
            description = "Mature, authoritative mentor tone suited for senior-level interview prep.",
            recommendedStyle = SpeakingStyle.INTERVIEWER
        ),
        VoiceProfile(
            id = "gem_f_youthful_leda",
            displayName = "Zara",
            gender = VoiceGender.FEMALE,
            providerType = VoiceProviderType.GEMINI_AI_TTS,
            providerVoiceName = "Leda",
            localeTag = "en-US",
            accentLabel = "American English",
            languageLabel = "English",
            personaTag = "Bright Female",
            description = "Youthful, encouraging voice great for beginner learners and friendly chat.",
            recommendedStyle = SpeakingStyle.FRIENDLY
        )
    )

    val qualityTestCases: List<VoiceQualityTestCase> = listOf(
        VoiceQualityTestCase(
            id = "test_hindi",
            category = "Hindi Sentence",
            localeTag = "hi-IN",
            sampleText = "नमस्ते! आत्मविश्वास के साथ बोलने के लिए रोज़ सिर्फ दस मिनट का अभ्यास काफी है। चलिए शुरू करते हैं!",
            focusHint = "Devanagari pronunciation, warmth & natural pauses"
        ),
        VoiceQualityTestCase(
            id = "test_english",
            category = "English Sentence",
            localeTag = "en-US",
            sampleText = "Clear communication isn't about sounding perfect; it's about sharing your ideas calmly, concisely, and with genuine confidence.",
            focusHint = "Rhythm, stress, contractions & sentence melody"
        ),
        VoiceQualityTestCase(
            id = "test_hinglish",
            category = "Hinglish Mix",
            localeTag = "hi-IN",
            sampleText = "Aaj hum ek real HR interview practice karenge. Tell me about your biggest project — aur thoda impact numbers ke saath explain karna!",
            focusHint = "Smooth Hindi-English code switching"
        ),
        VoiceQualityTestCase(
            id = "test_question",
            category = "Question Intonation",
            localeTag = "en-IN",
            sampleText = "Could you walk me through how you handled that deadline? What would you do differently next time, and why?",
            focusHint = "Natural rising/falling question pitch"
        ),
        VoiceQualityTestCase(
            id = "test_long",
            category = "Long Paragraph",
            localeTag = "en-US",
            sampleText = "Welcome to your NEXTRA SKILL executive readiness briefing. Great leaders pause briefly before answering tough questions, structure their thoughts into clear points, and finish with a measurable outcome. Use the Interrupt button halfway through this paragraph, then tap Resume to confirm playback picks up right where you stopped.",
            focusHint = "Sustained cadence, Interrupt & Resume verification"
        ),
        VoiceQualityTestCase(
            id = "test_numbers",
            category = "Numbers & Dates",
            localeTag = "en-IN",
            sampleText = "Your interview is scheduled for Monday, 14th August 2026 at 10:30 AM IST. Expected cohort growth is 42.5%, serving over 1,250 learners with a ₹15,000 scholarship pool.",
            focusHint = "Dates, times, decimals, currency & ordinals"
        ),
        VoiceQualityTestCase(
            id = "test_names",
            category = "Common Names",
            localeTag = "en-IN",
            sampleText = "Today's panel includes Priya Sharma, Arjun Mehta, Siddharth Iyer, Elena Rostova, and Kenji Takahashi. Please greet each interviewer warmly.",
            focusHint = "Indian & international proper nouns"
        ),
        VoiceQualityTestCase(
            id = "test_switch",
            category = "Language Switch",
            localeTag = "en-US",
            sampleText = "Good morning everyone! नमस्ते, आप सभी का स्वागत है। ¡Bienvenidos a nuestra sesión de práctica! Let's build fluency together.",
            focusHint = "Multilingual transitions inside one response"
        )
    )

    fun resolveProfile(
        voiceId: String,
        deviceVoices: List<VoiceProfile>,
        fallbackGender: VoiceGender? = null
    ): VoiceProfile {
        val all = geminiVoices + deviceVoices
        all.firstOrNull { it.id == voiceId }?.let { return it }
        if (fallbackGender != null) {
            geminiVoices.firstOrNull { it.gender == fallbackGender }?.let { return it }
        }
        return geminiVoices.first { it.id == "gem_f_indian_aria" }
    }

    fun previewSentenceFor(profile: VoiceProfile, overrideLocaleTag: String? = null): String {
        val tag = overrideLocaleTag ?: profile.localeTag
        val lang = supportedLanguages.firstOrNull { it.localeTag == tag }
        if (tag.startsWith("hi", ignoreCase = true)) {
            return "नमस्ते, मैं ${profile.displayName} हूँ। ${lang?.sampleGreeting ?: "आज हम साथ में अभ्यास करेंगे।"}"
        }
        return "Hello, I'm ${profile.displayName}, an AI-generated ${profile.accentLabel} voice on NEXTRA SKILL. How would you like to practice today?"
    }
}
