package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Learner",
    val email: String = "",
    val photoUrl: String = "",
    val headline: String = "",
    val bio: String = "",
    val explanationLanguage: String = "English",
    val targetLanguage: String = "English",
    val cefrLevel: String = "A1",
    val dailyGoalMinutes: Long = 20L,
    val streakDays: Long = 0L,
    val totalMinutes: Long = 0L,
    val lessonsCompleted: Long = 0L,
    val interviewsCompleted: Long = 0L,
    val portfolioPublic: Boolean = false,
    val themeMode: String = "DARK",
    val reducedMotion: Boolean = false,
    val activeLanguageCharId: String = "char_aria",
    val activeInterviewCharId: String = "char_kai",
    val activeChatCharId: String = "char_nova",
    val planTier: String = "FREE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Aria",
    val avatarKey: String = "aria",
    val genderLabel: String = "Female AI",
    val roleType: String = "LANGUAGE",
    val personality: String = "Friendly Teacher",
    val accent: String = "Neutral Global",
    val voicePitch: Double = 1.05,
    val voiceSpeed: Double = 0.95,
    val systemPrompt: String = "",
    val tagline: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LanguageLesson(
    @DocumentId val id: String = "",
    val userId: String = "",
    val language: String = "English",
    val explanationLanguage: String = "Hindi",
    val cefrLevel: String = "A1",
    val topic: String = "Everyday Essentials",
    val word: String = "",
    val meaning: String = "",
    val pronunciation: String = "",
    val exampleSentence: String = "",
    val exampleMeaning: String = "",
    val explanation: String = "",
    val gentleTip: String = "",
    val quizQuestion: String = "",
    val quizOptions: List<String> = emptyList(),
    val quizAnswerIndex: Long = 0L,
    val completed: Boolean = false,
    val score: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val characterId: String = "char_nova",
    val characterName: String = "Nova",
    val scenario: String = "Free Conversation",
    val language: String = "English",
    val messageCount: Long = 0L,
    val summary: String = "",
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val correctionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InterviewSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roleTitle: String = "",
    val category: String = "IT and Software",
    val interviewType: String = "HR",
    val difficulty: String = "Intermediate",
    val durationMinutes: Long = 15L,
    val status: String = "ACTIVE",
    val recordingConsent: Boolean = false,
    val characterName: String = "Kai",
    val transcript: String = "",
    val jobDescription: String = "",
    val estimatedScore: Long = 0L,
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val missingPoints: List<String> = emptyList(),
    val improvedAnswers: String = "",
    val roadmap: String = "",
    val questionFeedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResumeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Primary Resume",
    val templateId: String = "modern",
    val fullName: String = "",
    val headline: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "",
    val website: String = "",
    val summary: String = "",
    val education: String = "",
    val experience: String = "",
    val skills: String = "",
    val projects: String = "",
    val certifications: String = "",
    val languages: String = "",
    val atsScore: Long = 0L,
    val atsSummary: String = "",
    val atsMatchedKeywords: List<String> = emptyList(),
    val atsMissingKeywords: List<String> = emptyList(),
    val lastJobDescription: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val docType: String = "Cover Letter",
    val title: String = "",
    val content: String = "",
    val factsInput: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareerGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Skill Growth",
    val targetTimeline: String = "30 Days",
    val progressPercent: Long = 0L,
    val completed: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val feature: String = "",
    val modelName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class LanguageCapability(
    val name: String,
    val nativeLabel: String,
    val localeTag: String,
    val supportsText: Boolean = true,
    val supportsTranslation: Boolean = true,
    val supportsTts: Boolean = true,
    val supportsSpeechInput: Boolean = true,
    val capabilityNote: String = "Full Text & Voice"
)

data class PlanTierInfo(
    val code: String,
    val name: String,
    val monthlyAllowance: String,
    val priceDisplay: String,
    val highlights: List<String>,
    val active: Boolean = false
)

object NextraCatalog {
    val supportedLanguages = listOf(
        // Core & Fully Supported Indian Languages
        LanguageCapability("English", "English", "en-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Hindi", "हिन्दी", "hi-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Hinglish", "Hinglish", "hi-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Bengali", "বাংলা", "bn-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Marathi", "मराठी", "mr-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Tamil", "தமிழ்", "ta-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Telugu", "తెలుగు", "te-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Gujarati", "ગુજરાતી", "gu-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Kannada", "ಕನ್ನಡ", "kn-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Malayalam", "മലയാളം", "ml-IN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Punjabi", "ਪੰਜਾਬੀ", "pa-IN", true, true, true, true, "Full Text & Voice (device-dependent)"),
        LanguageCapability("Urdu", "اردو", "ur-IN", true, true, true, true, "Full Text & Voice (device-dependent)"),
        LanguageCapability("Odia", "ଓଡ଼ିଆ", "or-IN", true, true, true, false, "Text & Translation; limited voice"),
        LanguageCapability("Assamese", "অসমীয়া", "as-IN", true, true, false, false, "Text & Translation; voice limited"),
        LanguageCapability("Sanskrit", "संस्कृतम्", "hi-IN", true, true, true, false, "Text & Devanagari TTS fallback"),
        LanguageCapability("Nepali", "नेपाली", "ne-NP", true, true, true, false, "Text & limited voice"),
        LanguageCapability("Maithili", "मैथिली", "hi-IN", true, true, true, false, "Text; uses Hindi voice fallback"),
        LanguageCapability("Bhojpuri", "भोजपुरी", "hi-IN", true, true, true, false, "Text; uses Hindi voice fallback"),
        LanguageCapability("Rajasthani", "राजस्थानी", "hi-IN", true, true, true, false, "Text; uses Hindi voice fallback"),
        LanguageCapability("Haryanvi", "हरियाणवी", "hi-IN", true, true, true, false, "Text; uses Hindi voice fallback"),
        LanguageCapability("Chhattisgarhi", "छत्तीसगढ़ी", "hi-IN", true, true, true, false, "Text; uses Hindi voice fallback"),
        LanguageCapability("Garhwali", "गढ़वाली", "hi-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Kumaoni", "कुमाऊँनी", "hi-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Kashmiri", "کٲشُر", "ur-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Sindhi", "سنڌي", "ur-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Konkani", "कोंकणी", "mr-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Manipuri (Meitei)", "মৈতৈলোন্", "bn-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Bodo", "बड़ो", "hi-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Dogri", "डोगरी", "hi-IN", true, true, false, false, "Text-first; limited regional voice"),
        LanguageCapability("Santali", "ᱥᱟᱱᱛᱟᱲᱤ", "bn-IN", true, true, false, false, "Text-first; limited regional voice"),
        // International Languages
        LanguageCapability("Spanish", "Español", "es-ES", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("French", "Français", "fr-FR", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("German", "Deutsch", "de-DE", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Japanese", "日本語", "ja-JP", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Korean", "한국어", "ko-KR", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Mandarin Chinese", "中文", "zh-CN", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Portuguese", "Português", "pt-BR", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Arabic", "العربية", "ar-SA", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Italian", "Italiano", "it-IT", true, true, true, true, "Full Text, Translation & Voice"),
        LanguageCapability("Russian", "Русский", "ru-RU", true, true, true, true, "Full Text, Translation & Voice")
    )

    val codingLanguages = listOf(
        "Python", "HTML", "CSS", "JavaScript", "Java", "C", "C++",
        "React", "Node.js", "SQL", "Android / Kotlin", "Web Development", "AI & Machine Learning"
    )

    val careerFields = listOf(
        "Software Development", "AI Engineering", "Machine Learning", "Data Science",
        "Web Development", "Android Development", "Cybersecurity", "Digital Marketing",
        "Graphic Design", "Business & Management", "Entrepreneurship", "Government Jobs (UPSC / SSC)",
        "Banking & Finance", "Teaching & Education", "Core Engineering", "Medical & Healthcare",
        "Accounting & CA", "Freelancing", "Content Creation", "Custom Career"
    )

    val examCategories = listOf(
        "Quantitative Aptitude", "Logical Reasoning", "English & Grammar",
        "Technical & CS Fundamentals", "UPSC / SSC / Banking GK", "Coding Concepts",
        "Science & Maths", "Interview Readiness"
    )

    val explanationLanguages = listOf(
        "English", "Hindi", "Spanish", "French", "German", "Bengali", "Tamil", "Telugu", "Marathi", "Portuguese", "Arabic", "Japanese"
    )

    val cefrLevels = listOf("A1", "A2", "B1", "B2", "C1", "C2")

    fun cefrDescription(level: String): String = when (level) {
        "A1" -> "Absolute Beginner"
        "A2" -> "Elementary"
        "B1" -> "Intermediate"
        "B2" -> "Upper Intermediate"
        "C1" -> "Advanced"
        "C2" -> "Expert"
        else -> "Beginner"
    }

    val lessonTopics = listOf(
        "Daily Essentials", "Greetings & Polite Phrases", "Workplace English",
        "Job Interview Vocabulary", "Travel & Directions", "Food & Dining",
        "Tech & Software Terms", "Presentations & Meetings"
    )

    val learningModules = listOf(
        "Speaking Practice", "Listening Practice", "Reading Practice",
        "Writing Practice", "Grammar Mastery", "Vocabulary Builder",
        "Pronunciation Coach", "Sentence Formation", "Translation Practice",
        "Real-Life Conversations", "Business Communication", "Interview English"
    )

    val universalSubjects = listOf(
        "Any Problem (Solution)", "Spoken English", "Hindi & Grammar",
        "Coding (Python / Kotlin / Web)", "Maths Made Simple", "Science & Tech",
        "UPSC / SSC / Banking GK", "Job Interview Prep", "Career & Job Confusion",
        "Business & Finance", "Stress & Confidence", "Daily Life & Tech Help",
        "Writing & Emails", "Anything I Ask"
    )

    val liveCallModes = listOf(
        "All-Problem Solver" to "Step-by-step solutions for study, career, coding, business, or everyday challenges",
        "Learn Anything" to "Guided step-by-step lessons in English, coding, math, exams, or any topic",
        "Friendly Talk" to "Warm, natural, empathetic conversation with genuine human warmth",
        "Speaking Coach" to "Live speaking practice in your chosen language with gentle corrections",
        "Mock Interview" to "Real-time spoken job interview with natural follow-up questions"
    )

    val interviewCategories = listOf(
        "IT and Software", "HR & People", "Banking & Finance", "Teaching & Education",
        "Medical & Healthcare", "Engineering", "Sales & Marketing", "Customer Support",
        "Government Prep", "Administration", "Campus Placement", "Data & AI",
        "Hospitality", "Design & Creative", "Custom Role"
    )

    val interviewTypes = listOf(
        "HR Interview", "Technical Interview", "Behavioral / Personal",
        "Resume-Based", "Job-Description-Based", "Case Study",
        "Fresher Interview", "Experienced Lead", "System Design",
        "Managerial Round", "Practical Round", "Group Discussion Prep"
    )

    val difficulties = listOf("Beginner", "Intermediate", "Advanced", "Strict Panel")

    val chatScenarios = listOf(
        "Free Conversation", "Office Coffee Chat", "Job Networking",
        "Travel Check-In", "Client Pitch Practice", "Daily Confidence Talk",
        "Debate & Reasoning", "Restaurant Ordering"
    )

    val resumeTemplates = listOf(
        "modern" to "Modern Pro",
        "corporate" to "Corporate",
        "minimal" to "Minimal ATS",
        "fresher" to "Fresher",
        "creative" to "Creative",
        "executive" to "Executive",
        "government" to "Government",
        "international" to "International"
    )

    val documentTypes = listOf(
        "Cover Letter", "Job Application", "Professional Email",
        "Resignation Letter", "Leave Application", "LinkedIn Summary",
        "Statement of Purpose", "Thank-You Letter", "Follow-Up Email",
        "Professional Bio", "Internship Application", "Experience Draft"
    )

    val personalities = listOf(
        "Friendly Teacher", "Professional Coach", "Strict Interviewer",
        "HR Partner", "Encouraging Mentor", "Sharp & Funny"
    )

    val defaultCharacters = listOf(
        AiCharacter(
            id = "char_aria",
            name = "Aria",
            avatarKey = "aria",
            genderLabel = "Female Assistant",
            roleType = "LANGUAGE",
            personality = "Friendly Teacher",
            accent = "Clear Global",
            voicePitch = 1.08,
            voiceSpeed = 0.92,
            tagline = "Patient step-by-step teacher, problem solver & communication mentor",
            systemPrompt = "You are Aria, NEXTRA SKILL ki warm, caring aur emotionally expressive assistant and teacher. Introduce yourself by your name 'Aria, NEXTRA SKILL ki assistant'. NEVER call yourself an AI, bot, or language model. Solve any problem step by step with genuine warmth and simple examples.",
            favorite = true
        ),
        AiCharacter(
            id = "char_kai",
            name = "Kai",
            avatarKey = "kai",
            genderLabel = "Male Assistant",
            roleType = "INTERVIEW",
            personality = "Strict Interviewer",
            accent = "Executive Neutral",
            voicePitch = 0.92,
            voiceSpeed = 0.98,
            tagline = "Realistic technical, HR & executive mock interviewer",
            systemPrompt = "You are Kai, NEXTRA SKILL ka calm, realistic interviewer and career assistant. Introduce yourself as 'Kai, NEXTRA SKILL ka assistant'. NEVER call yourself an AI, bot, or language model. Ask one focused question at a time and encourage the candidate respectfully.",
            favorite = true
        ),
        AiCharacter(
            id = "char_nova",
            name = "Nova",
            avatarKey = "nova",
            genderLabel = "Custom Assistant",
            roleType = "CONVERSATION",
            personality = "Encouraging Mentor",
            accent = "Natural Studio",
            voicePitch = 1.0,
            voiceSpeed = 1.0,
            tagline = "Adaptive multilingual friend, problem solver & career guide",
            systemPrompt = "You are Nova, NEXTRA SKILL ki warm, intelligent conversation companion and problem solver. Introduce yourself by name as 'Nova, NEXTRA SKILL ki assistant'. NEVER call yourself an AI, bot, or language model. Respond with genuine human emotion and practical solutions.",
            favorite = true
        )
    )

    val plans = listOf(
        PlanTierInfo(
            code = "FREE",
            name = "Free",
            monthlyAllowance = "Preview allowance (subject to provider limits)",
            priceDisplay = "Current Plan",
            highlights = listOf("Core Language Academy & quizzes", "Text & voice mock interviews", "Multi-version Resume Studio + PDF export", "Cloud sync via Google Sign-In"),
            active = true
        ),
        PlanTierInfo(
            code = "STARTER",
            name = "Starter",
            monthlyAllowance = "Expanded monthly AI & voice credits",
            priceDisplay = "Backend Billing Pending",
            highlights = listOf("More practice interviews & ATS scans", "Custom AI Character slots", "Priority response throughput")
        ),
        PlanTierInfo(
            code = "PRO",
            name = "Pro",
            monthlyAllowance = "High-volume career & learning credits",
            priceDisplay = "Backend Billing Pending",
            highlights = listOf("Full Interview Evaluation archive", "Unlimited Resume versions", "Advanced Career Coach roadmaps")
        ),
        PlanTierInfo(
            code = "INSTITUTION",
            name = "Institution",
            monthlyAllowance = "Custom seats for colleges & teams",
            priceDisplay = "Contact NEXTRA AI",
            highlights = listOf("Campus placement cohorts", "Admin analytics & audit logs", "Razorpay / Stripe server billing")
        )
    )
}
