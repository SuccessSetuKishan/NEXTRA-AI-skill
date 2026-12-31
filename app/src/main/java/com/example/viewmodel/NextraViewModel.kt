package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.FirebaseConnectionManager
import com.example.core.LocalCodeStore
import com.example.core.NextraPerformanceMonitor
import com.example.core.friendlyFirestoreMessage
import com.example.core.voice.SentenceStreamBuffer
import com.example.data.AiCharacter
import com.example.data.AtsAnalysisResult
import com.example.data.CODING_PROJECT_DOC_TYPE
import com.example.data.CODING_PROJECT_MAX_CHARS
import com.example.data.CareerGoal
import com.example.data.ChatMessageDoc
import com.example.data.CodeVersionEntry
import com.example.data.CodingAiMode
import com.example.data.CodingDocTypes
import com.example.data.CodingEditorUtils
import com.example.data.CodingExercise
import com.example.data.CodingFile
import com.example.data.CodingProgressSummary
import com.example.data.CodingProject
import com.example.data.ConversationThread
import com.example.data.GeneratedExamQuestion
import com.example.data.GeneratedResumeData
import com.example.data.InterviewSessionDoc
import com.example.data.LanguageLesson
import com.example.data.NextraAiEngine
import com.example.data.NextraCatalog
import com.example.data.NextraRepository
import com.example.data.ResumeDoc
import com.example.data.SavedCodeItem
import com.example.data.StudioDocument
import java.io.File
import java.util.UUID
import com.example.data.StudyAlarmRecord
import com.example.data.StudyDocTypes
import com.example.data.StudyNoteRecord
import com.example.data.StudyPreferences
import com.example.data.StudySessionRecord
import com.example.data.StudyTestResultRecord
import com.example.data.UsageLog
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NextraViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

enum class VoicePhase { IDLE, LISTENING, THINKING, SPEAKING }

class NextraViewModel(
    private val repository: NextraRepository
) : ViewModel() {

    private val aiEngine = NextraAiEngine { feature, modelName ->
        repository.logAiUsage(feature, modelName)
    }

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _voicePhase = MutableStateFlow(VoicePhase.IDLE)
    val voicePhase: StateFlow<VoicePhase> = _voicePhase.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private fun <T> unwrapFirestoreError(
        flowName: String,
        error: Throwable,
        fallbackValue: T
    ): T {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.e(TAG, "Stream error in $flowName", fsError ?: error)
        val msg = friendlyFirestoreMessage(fsError ?: error)
        NextraPerformanceMonitor.recordFirestoreError(flowName, msg)
        _syncError.value = msg
        return fallbackValue
    }

    val profile: StateFlow<UserProfile?> = repository.observeProfile()
        .catch { e -> emit(unwrapFirestoreError("profile", e, null)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val characters: StateFlow<List<AiCharacter>> = repository.observeCharacters()
        .map { it.ifEmpty { NextraCatalog.defaultCharacters } }
        .catch { e -> emit(unwrapFirestoreError("characters", e, NextraCatalog.defaultCharacters)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NextraCatalog.defaultCharacters)

    val lessons: StateFlow<List<LanguageLesson>> = repository.observeLessons()
        .catch { e -> emit(unwrapFirestoreError("lessons", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<ConversationThread>> = repository.observeConversations()
        .catch { e -> emit(unwrapFirestoreError("conversations", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val interviews: StateFlow<List<InterviewSessionDoc>> = repository.observeInterviews()
        .catch { e -> emit(unwrapFirestoreError("interviews", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val resumes: StateFlow<List<ResumeDoc>> = repository.observeResumes()
        .catch { e -> emit(unwrapFirestoreError("resumes", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val documents: StateFlow<List<StudioDocument>> = repository.observeDocuments()
        .catch { e -> emit(unwrapFirestoreError("documents", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val goals: StateFlow<List<CareerGoal>> = repository.observeGoals()
        .catch { e -> emit(unwrapFirestoreError("goals", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val usageLogs: StateFlow<List<UsageLog>> = repository.observeUsageLogs()
        .catch { e -> emit(unwrapFirestoreError("usage", e, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Active conversation messages
    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<ChatMessageDoc>>(emptyList())
    val activeMessages: StateFlow<List<ChatMessageDoc>> = _activeMessages.asStateFlow()
    private var messageJob: Job? = null

    // AI Task States
    private val _lessonAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val lessonAiState: StateFlow<AiTaskState> = _lessonAiState.asStateFlow()

    private val _chatAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val chatAiState: StateFlow<AiTaskState> = _chatAiState.asStateFlow()

    private val _interviewAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val interviewAiState: StateFlow<AiTaskState> = _interviewAiState.asStateFlow()

    private val _resumeAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val resumeAiState: StateFlow<AiTaskState> = _resumeAiState.asStateFlow()

    private val _atsResult = MutableStateFlow<AtsAnalysisResult?>(null)
    val atsResult: StateFlow<AtsAnalysisResult?> = _atsResult.asStateFlow()

    private val _careerAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val careerAiState: StateFlow<AiTaskState> = _careerAiState.asStateFlow()

    private val _documentAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val documentAiState: StateFlow<AiTaskState> = _documentAiState.asStateFlow()

    private val _studyPlanAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val studyPlanAiState: StateFlow<AiTaskState> = _studyPlanAiState.asStateFlow()

    private val _doubtAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val doubtAiState: StateFlow<AiTaskState> = _doubtAiState.asStateFlow()

    private val _problemAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val problemAiState: StateFlow<AiTaskState> = _problemAiState.asStateFlow()

    private val _codingAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val codingAiState: StateFlow<AiTaskState> = _codingAiState.asStateFlow()

    private val _researchAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val researchAiState: StateFlow<AiTaskState> = _researchAiState.asStateFlow()

    private val _examAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val examAiState: StateFlow<AiTaskState> = _examAiState.asStateFlow()

    private val _examQuestions = MutableStateFlow<List<GeneratedExamQuestion>>(emptyList())
    val examQuestions: StateFlow<List<GeneratedExamQuestion>> = _examQuestions.asStateFlow()

    // --- Study Academy (REAL cloud-persisted records via owner-only `documents` collection) ---
    val studyPrefs: StateFlow<StudyPreferences> = documents
        .map { list ->
            val raw = list.firstOrNull { it.docType == StudyDocTypes.PREFS }?.content
            if (raw.isNullOrBlank()) StudyPreferences()
            else StudyPreferences.fromJsonString(raw) ?: StudyPreferences()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudyPreferences())

    val studySessions: StateFlow<List<StudySessionRecord>> = documents
        .map { list ->
            list.filter { it.docType == StudyDocTypes.SESSION }
                .mapNotNull { StudySessionRecord.fromDoc(it) }
                .sortedByDescending { it.endEpochMs }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyAlarms: StateFlow<List<StudyAlarmRecord>> = documents
        .map { list ->
            list.filter { it.docType == StudyDocTypes.ALARM }
                .mapNotNull { StudyAlarmRecord.fromDoc(it) }
                .sortedWith(compareBy({ it.hour }, { it.minute }))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyNotes: StateFlow<List<StudyNoteRecord>> = documents
        .map { list ->
            list.filter { it.docType == StudyDocTypes.NOTE }
                .map { StudyNoteRecord.fromDoc(it) }
                .sortedByDescending { it.updatedEpochMs }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyTestResults: StateFlow<List<StudyTestResultRecord>> = documents
        .map { list ->
            list.filter { it.docType == StudyDocTypes.TEST_RESULT }
                .mapNotNull { StudyTestResultRecord.fromDoc(it) }
                .sortedByDescending { it.timestampEpochMs }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _studyTeacherMessages = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val studyTeacherMessages: StateFlow<List<Pair<String, String>>> = _studyTeacherMessages.asStateFlow()

    private val _studyTeacherAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val studyTeacherAiState: StateFlow<AiTaskState> = _studyTeacherAiState.asStateFlow()

    private var activeStudyTeacherJob: Job? = null

    // --- Advanced Coding Studio (persisted in owner-only `documents` collection with docType = CODING_PROJECT) ---
    val codingProjects: StateFlow<List<CodingProject>> = documents
        .map { list ->
            list.filter { it.docType == CODING_PROJECT_DOC_TYPE }
                .mapNotNull { CodingProject.fromDocument(it) }
                .sortedByDescending { it.updatedEpochMs }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _codingStudioAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val codingStudioAiState: StateFlow<AiTaskState> = _codingStudioAiState.asStateFlow()

    private val _codingStudioAiOutput = MutableStateFlow("")
    val codingStudioAiOutput: StateFlow<String> = _codingStudioAiOutput.asStateFlow()

    private var activeCodingStudioJob: Job? = null

    // --- Unified Interactive Coding Practice & Offline-First Saved Codes ---
    private var localCodeStore: LocalCodeStore? = null

    private val _savedCodes = MutableStateFlow<List<SavedCodeItem>>(emptyList())
    val savedCodes: StateFlow<List<SavedCodeItem>> = _savedCodes.asStateFlow()

    private val _codeVersions = MutableStateFlow<List<CodeVersionEntry>>(emptyList())
    val codeVersions: StateFlow<List<CodeVersionEntry>> = _codeVersions.asStateFlow()

    private val _codingProgress = MutableStateFlow(CodingProgressSummary())
    val codingProgress: StateFlow<CodingProgressSummary> = _codingProgress.asStateFlow()

    private val _codeFeedbackLoading = MutableStateFlow(false)
    val codeFeedbackLoading: StateFlow<Boolean> = _codeFeedbackLoading.asStateFlow()

    private val _codeFeedbackText = MutableStateFlow("")
    val codeFeedbackText: StateFlow<String> = _codeFeedbackText.asStateFlow()

    val connectionDiagnostics = FirebaseConnectionManager.state

    private val _diagnosticsState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val diagnosticsState: StateFlow<AiTaskState> = _diagnosticsState.asStateFlow()

    private val _resumeMissingChecklist = MutableStateFlow<List<String>>(emptyList())
    val resumeMissingChecklist: StateFlow<List<String>> = _resumeMissingChecklist.asStateFlow()

    private var activeMemoriesEnabled: Boolean = true
    private var activeUserMemories: List<String> = emptyList()

    fun setMemoryContext(enabled: Boolean, memories: List<String>) {
        activeMemoriesEnabled = enabled
        activeUserMemories = memories.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
    }

    private fun memoryBlockForPrompt(): String {
        if (!activeMemoriesEnabled || activeUserMemories.isEmpty()) return ""
        return "\nUser-approved personal memory (respect carefully):\n- " + activeUserMemories.joinToString("\n- ")
    }

    private var activeChatJob: Job? = null
    private var activeInterviewJob: Job? = null
    private var activeLiveJob: Job? = null

    private val _liveCallMessages = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val liveCallMessages: StateFlow<List<Pair<String, String>>> = _liveCallMessages.asStateFlow()

    private val _liveCallAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val liveCallAiState: StateFlow<AiTaskState> = _liveCallAiState.asStateFlow()

    private val _preferFastAi = MutableStateFlow(true)
    val preferFastAi: StateFlow<Boolean> = _preferFastAi.asStateFlow()

    private var lastChatPromptContext: Pair<String, String>? = null // convId to prompt

    private val _activeInterview = MutableStateFlow<InterviewSessionDoc?>(null)
    val activeInterview: StateFlow<InterviewSessionDoc?> = _activeInterview.asStateFlow()

    private val _activeInterviewMessages = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val activeInterviewMessages: StateFlow<List<Pair<String, String>>> = _activeInterviewMessages.asStateFlow()

    init {
        retrySyncProfile()
    }

    fun setPreferFastAi(fast: Boolean) {
        _preferFastAi.value = fast
    }

    fun cancelActiveChat() {
        activeChatJob?.cancel()
        activeChatJob = null
        _chatAiState.value = AiTaskState.Idle
        if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
        NextraPerformanceMonitor.recordAuditEvent("AI_CANCEL", "User cancelled active chat reply")
    }

    fun cancelActiveInterview() {
        activeInterviewJob?.cancel()
        activeInterviewJob = null
        _interviewAiState.value = AiTaskState.Idle
        if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
        NextraPerformanceMonitor.recordAuditEvent("AI_CANCEL", "User cancelled active interview reply")
    }

    fun cancelActiveLiveCall() {
        activeLiveJob?.cancel()
        activeLiveJob = null
        _liveCallAiState.value = AiTaskState.Idle
        if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
    }

    fun clearLiveCallSession() {
        cancelActiveLiveCall()
        _liveCallMessages.value = emptyList()
    }

    fun sendLiveVoiceGreeting(
        speakerName: String,
        speakerGender: String,
        mode: String,
        languageLabel: String,
        onStreamVoiceStart: () -> Unit,
        onStreamSentence: (String) -> Unit,
        onStreamVoiceFinish: () -> Unit
    ) {
        val isMale = speakerGender.equals("Male", ignoreCase = true)
        val kaKi = if (isMale) "का" else "की"
        val saktaSakti = if (isMale) "सकता" else "सकती"
        val rahaRahi = if (isMale) "रहा" else "रही"
        val aapkaAapki = if (isMale) "आपका" else "आपकी"
        val greeting = when {
            languageLabel.equals("Hindi", ignoreCase = true) || languageLabel.equals("Hinglish", ignoreCase = true) -> when (mode) {
                "All-Problem Solver" -> "नमस्ते दोस्त! मैं $speakerName हूँ, NEXTRA SKILL $kaKi assistant। अरे, दिल से बात करो — पढ़ाई, career, coding, business या ज़िंदगी की कोई भी problem हो, मैं उसका आसान solution ढूँढने में पूरी मदद कर $saktaSakti हूँ। बताओ, आज क्या चल रहा है?"
                "Friendly Talk" -> "अरे वाह! नमस्ते दोस्त, मैं $speakerName बोल $rahaRahi हूँ — NEXTRA SKILL $kaKi assistant। सच में बहुत अच्छा लगा तुमसे बात करके! बताओ, आज दिल कैसा महसूस कर रहा है? कुछ भी खुलकर शेयर करो।"
                "Speaking Coach" -> "नमस्ते! मैं $speakerName हूँ, NEXTRA SKILL $kaKi assistant और $aapkaAapki live speaking partner। बिल्कुल झिझक मत करना दोस्त — चलो आराम से, पूरे emotion और confidence के साथ बोलते हैं। आज किस topic से शुरू करें?"
                "Mock Interview" -> "नमस्ते, मैं $speakerName हूँ, NEXTRA SKILL $kaKi assistant। आज का interview बड़े आराम से और पूरे confidence के साथ करते हैं। सबसे पहले अपने बारे में दो-तीन आसान वाक्यों में बताइए।"
                else -> "नमस्ते दोस्त! मैं $speakerName हूँ, NEXTRA SKILL $kaKi assistant। आज आप जो भी सीखना चाहते हो — English, coding, math, exam prep, या कोई भी नई skill — बस बोलकर पूछ लो, मैं सब प्यार से और आसान भाषा में सिखा $saktaSakti हूँ!"
            }
            else -> when (mode) {
                "All-Problem Solver" -> "Hello! I'm $speakerName, your assistant at NEXTRA SKILL. Whether it's study, career, coding, business, or anything on your mind today, we'll work through it together step by step. What would you like to solve?"
                "Friendly Talk" -> "Hello! I'm $speakerName, your assistant at NEXTRA SKILL. It's great to talk with you. How is your day going right now?"
                "Speaking Coach" -> "Hi there! I'm $speakerName, your speaking coach at NEXTRA SKILL. No pressure at all — let's practice speaking naturally and build real confidence. What topic would you like to start with?"
                "Mock Interview" -> "Hello, I'm $speakerName, your assistant at NEXTRA SKILL. Take a deep breath — let's practice your interview calmly. First, tell me a little about yourself."
                else -> "Hello! I'm $speakerName, your assistant at NEXTRA SKILL. Ask me to teach or walk through anything — languages, coding, math, career skills, or daily productivity. Where should we begin?"
            }
        }
        _liveCallMessages.value = listOf("AI" to greeting)
        _liveCallAiState.value = AiTaskState.Success(greeting)
        onStreamVoiceStart()
        val buf = SentenceStreamBuffer()
        buf.pushCumulative(greeting).forEach { onStreamSentence(it) }
        buf.flush()?.let { onStreamSentence(it) }
        onStreamVoiceFinish()
    }

    fun sendLiveVoiceTurn(
        userText: String,
        speakerName: String,
        speakerGender: String,
        mode: String,
        languageLabel: String,
        onStreamVoiceStart: () -> Unit,
        onStreamSentence: (String) -> Unit,
        onStreamVoiceFinish: () -> Unit
    ) {
        val clean = userText.trim()
        if (clean.isEmpty()) return
        activeLiveJob?.cancel()
        activeLiveJob = viewModelScope.launch {
            _liveCallAiState.value = AiTaskState.Loading
            _voicePhase.value = VoicePhase.THINKING
            val sentenceBuffer = SentenceStreamBuffer(minClauseCharsForEarlyEmit = 22, earlyFirstClauseEmit = true)
            var voiceStarted = false
            try {
                val prior = _liveCallMessages.value
                val history = NextraAiEngine.sanitizeChatHistory(prior.takeLast(12))
                val updatedWithUser = prior + ("USER" to clean)
                _liveCallMessages.value = updatedWithUser

                val isMale = speakerGender.equals("Male", ignoreCase = true)
                val genderRule = if (isMale) {
                    "Your name is $speakerName. You are a MALE assistant at NEXTRA SKILL. If speaking a gendered language, consistently use masculine forms."
                } else {
                    "Your name is $speakerName. You are a FEMALE assistant at NEXTRA SKILL. If speaking a gendered language, consistently use feminine forms."
                }
                val modeGuidance = when (mode) {
                    "All-Problem Solver" -> "Act as a deeply caring, wise, ultra-capable all-in-one problem solver. Solve any problem the user brings — studies, exams, coding errors, math, career confusion, job search, business ideas, writing, tech issues, stress, or daily decisions — with clear, practical steps. For serious medical, legal, or mental-health crises, comfort warmly and gently suggest contacting a qualified professional or trusted person."
                    "Friendly Talk" -> "Talk like a warm, caring, emotionally attentive human friend. React naturally, share encouragement, comfort difficult moments, and keep the conversation genuine and respectful."
                    "Speaking Coach" -> "Act as a warm, encouraging live speaking coach. Gently polish any phrasing slip in one brief sentence, celebrate effort, and ask the next easy speaking prompt."
                    "Mock Interview" -> "Act as a realistic, calm, attentive human interviewer. React briefly and empathetically in one natural sentence, then ask ONE thoughtful follow-up interview question."
                    else -> "Act as a brilliant, patient universal teacher who can teach anything step by step — languages, spoken English, coding, math, science, competitive exams, business, finance, writing, interview skills, or daily life. Use simple real-life examples and check understanding warmly."
                }
                val sys = """
                    $genderRule
                    STRICT IDENTITY RULE:
                    - Whenever asked who you are, always answer warmly with your name and role: "I'm $speakerName, your assistant at NEXTRA SKILL."
                    $modeGuidance
                    Default conversation language: $languageLabel. Respond in professional, clear $languageLabel unless the user explicitly asks to switch languages.
                    ${memoryBlockForPrompt()}
                    EMOTION & REAL HUMAN VOICE RULES:
                    - Speak with genuine human feelings: warmth on greetings, soft empathy when the user is worried or stressed, joyful excitement on wins, gentle reassurance when something feels hard.
                    - Keep replies concise, natural, and speakable: 2 to 4 heartfelt conversational sentences so audio plays fast and feels like a real live call.
                    - NEVER use markdown symbols (*, **, #, bullets, backticks, numbered lists) because your words are spoken aloud directly by voice!
                    - End with a caring, natural question or warm next step.
                """.trimIndent()

                val reply = aiEngine.streamReply(
                    feature = "LIVE_VOICE_CALL",
                    systemInstruction = sys,
                    history = history,
                    prompt = clean,
                    preferFast = true,
                    onPartial = { cumulative ->
                        val cleanedText = SentenceStreamBuffer.cleanForSpeech(cumulative)
                        _liveCallAiState.value = AiTaskState.Streaming(cleanedText)
                        val ready = sentenceBuffer.pushCumulative(cleanedText)
                        if (ready.isNotEmpty()) {
                            if (!voiceStarted) {
                                voiceStarted = true
                                onStreamVoiceStart()
                            }
                            ready.forEach { onStreamSentence(it) }
                        }
                    }
                )
                val finalClean = SentenceStreamBuffer.cleanForSpeech(reply)
                val tail = sentenceBuffer.flush()
                if (!tail.isNullOrBlank()) {
                    if (!voiceStarted) {
                        voiceStarted = true
                        onStreamVoiceStart()
                    }
                    onStreamSentence(tail)
                }
                if (voiceStarted) onStreamVoiceFinish()

                if (finalClean.isNotBlank()) {
                    _liveCallMessages.value = updatedWithUser + ("AI" to finalClean)
                    _liveCallAiState.value = AiTaskState.Success(finalClean)
                } else {
                    _liveCallAiState.value = AiTaskState.Error("Couldn't hear a reply — please speak again.")
                }
            } catch (e: TimeoutCancellationException) {
                if (voiceStarted) onStreamVoiceFinish()
                _liveCallAiState.value = AiTaskState.Error("Reply timed out. Please try speaking again.")
            } catch (e: CancellationException) {
                if (voiceStarted) onStreamVoiceFinish()
                throw e
            } catch (e: Exception) {
                if (voiceStarted) onStreamVoiceFinish()
                Log.e(TAG, "Live voice turn failed", e)
                _liveCallAiState.value = AiTaskState.Error(e.localizedMessage ?: "Live call connection error.")
            } finally {
                if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
            }
        }
    }

    fun retrySyncProfile() {
        viewModelScope.launch {
            repository.ensureBootstrapProfile()
                .onSuccess { _syncError.value = null }
                .onFailure { e -> _syncError.value = friendlyFirestoreMessage(e) }
        }
    }

    fun clearToast() { _toastMessage.value = null }
    fun clearSyncError() { _syncError.value = null }
    fun setVoicePhase(phase: VoicePhase) { _voicePhase.value = phase }
    fun resetResumeAi() { _resumeAiState.value = AiTaskState.Idle }
    fun resetDocumentAi() { _documentAiState.value = AiTaskState.Idle }
    fun resetCareerAi() { _careerAiState.value = AiTaskState.Idle }
    fun resetStudyPlanAi() { _studyPlanAiState.value = AiTaskState.Idle }
    fun resetDoubtAi() { _doubtAiState.value = AiTaskState.Idle }
    fun resetChatAi() { _chatAiState.value = AiTaskState.Idle }
    fun resetInterviewAi() { _interviewAiState.value = AiTaskState.Idle }

    fun runAiDiagnostics() {
        viewModelScope.launch {
            _diagnosticsState.value = AiTaskState.Loading
            aiEngine.quickDiagnoseAi()
                .onSuccess { info -> _diagnosticsState.value = AiTaskState.Success(info) }
                .onFailure { e -> _diagnosticsState.value = AiTaskState.Error(e.localizedMessage ?: "AI unreachable") }
        }
    }

    fun updateProfile(updates: Map<String, Any?>) {
        viewModelScope.launch {
            repository.updateProfile(updates)
                .onSuccess { _toastMessage.value = "Preferences saved" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    // --- AI Character Studio ---
    fun saveCharacter(character: AiCharacter, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCharacter(character)
                .onSuccess {
                    _toastMessage.value = "${character.name} saved to your studio"
                    onSaved()
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun toggleFavorite(character: AiCharacter) {
        viewModelScope.launch {
            repository.toggleCharacterFavorite(character.id, !character.favorite)
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteCharacter(characterId: String) {
        viewModelScope.launch {
            repository.deleteCharacter(characterId)
                .onSuccess { _toastMessage.value = "Character removed" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    // --- AI Language Learning Academy ---
    fun generateLanguageLesson(
        targetLanguage: String,
        explanationLanguage: String,
        cefrLevel: String,
        topic: String,
        onGenerated: (LanguageLesson) -> Unit = {}
    ) {
        viewModelScope.launch {
            _lessonAiState.value = AiTaskState.Loading
            try {
                val existingWords = lessons.value.map { it.word }
                val generated = aiEngine.generateLesson(
                    targetLanguage = targetLanguage,
                    explanationLanguage = explanationLanguage,
                    cefrLevel = cefrLevel,
                    topic = topic,
                    avoidWords = existingWords
                )
                val lessonDoc = LanguageLesson(
                    language = targetLanguage,
                    explanationLanguage = explanationLanguage,
                    cefrLevel = cefrLevel,
                    topic = topic,
                    word = generated.word,
                    meaning = generated.meaning,
                    pronunciation = generated.pronunciation,
                    exampleSentence = generated.exampleSentence,
                    exampleMeaning = generated.exampleMeaning,
                    explanation = generated.explanation,
                    gentleTip = generated.gentleTip,
                    quizQuestion = generated.quizQuestion,
                    quizOptions = generated.quizOptions,
                    quizAnswerIndex = generated.quizAnswerIndex.toLong(),
                    completed = false,
                    score = 0L
                )
                repository.saveLesson(lessonDoc)
                    .onSuccess { id ->
                        _lessonAiState.value = AiTaskState.Success(generated.word)
                        onGenerated(lessonDoc.copy(id = id))
                    }
                    .onFailure { e ->
                        _syncError.value = "Lesson shown locally (cloud sync pending): ${friendlyFirestoreMessage(e)}"
                        _lessonAiState.value = AiTaskState.Success(generated.word)
                        onGenerated(lessonDoc.copy(id = "local_${System.currentTimeMillis()}"))
                    }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Lesson generation timed out", e)
                _lessonAiState.value = AiTaskState.Error("Lesson generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lesson generation failed", e)
                _lessonAiState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate lesson.")
            }
        }
    }

    fun markLessonCompleted(lessonId: String, correct: Boolean) {
        viewModelScope.launch {
            val score = if (correct) 100L else 50L
            repository.completeLesson(lessonId, score)
                .onSuccess {
                    _toastMessage.value = if (correct) "Great job! Lesson mastered (+5 min)" else "Lesson practiced! Review anytime."
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun explainWordEvenSimpler(lesson: LanguageLesson) {
        viewModelScope.launch {
            _lessonAiState.value = AiTaskState.Loading
            try {
                val prompt = "Re-explain the ${lesson.language} word '${lesson.word}' (${lesson.meaning}) and sentence '${lesson.exampleSentence}' in the simplest possible way using ${lesson.explanationLanguage}. Add 2 extra everyday examples and encourage the learner gently."
                val text = aiEngine.streamSinglePrompt(
                    feature = "LANGUAGE_REEXPLAIN",
                    systemInstruction = "You are Aria, NEXTRA SKILL ki patient, caring assistant and language teacher. NEVER call yourself an AI or bot. Explain gently with genuine warmth.",
                    prompt = prompt,
                    onPartial = { _lessonAiState.value = AiTaskState.Streaming(it) }
                )
                _lessonAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("Empty explanation.")
            } catch (e: TimeoutCancellationException) {
                _lessonAiState.value = AiTaskState.Error("Timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Re-explain failed", e)
                _lessonAiState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to explain.")
            }
        }
    }

    fun askTeacherDoubt(
        subject: String,
        question: String,
        explanationLanguage: String,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        if (question.isBlank()) {
            _doubtAiState.value = AiTaskState.Error("Please type your question first.")
            return
        }
        viewModelScope.launch {
            _doubtAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val prompt = """
                    Subject / Language: $subject
                    Student Question: $question
                    Explain clearly in $explanationLanguage with simple step-by-step reasoning, 1 real-life example, and 1 quick practice check.
                """.trimIndent()
                val reply = aiEngine.streamSinglePrompt(
                    feature = "DOUBT_SOLVER",
                    systemInstruction = "You are NEXTRA SKILL ki caring, brilliant assistant and all-problem solver. Always respond warmly with real human empathy, NEVER call yourself an AI or bot, introduce yourself by name if asked, and solve any study, career, coding, math, exam, business, or daily-life problem clearly step by step.",
                    prompt = prompt,
                    preferFast = _preferFastAi.value,
                    onPartial = {
                        _doubtAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _doubtAiState.value = if (reply.isNotBlank()) AiTaskState.Success(reply) else AiTaskState.Error("No answer received. Please retry.")
            } catch (e: TimeoutCancellationException) {
                _doubtAiState.value = AiTaskState.Error("Timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Doubt solver failed", e)
                _doubtAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Doubt Solver", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    private class StreamVoiceRelay(
        private val onStart: (() -> Unit)?,
        private val onSentence: ((String) -> Unit)?,
        private val onFinish: (() -> Unit)?
    ) {
        private val buffer = SentenceStreamBuffer(minClauseCharsForEarlyEmit = 18, earlyFirstClauseEmit = true)
        private var started = false
        private var finished = false

        fun onPartial(cumulative: String) {
            if (onSentence == null) return
            val ready = buffer.pushCumulative(cumulative)
            if (ready.isNotEmpty()) {
                ensureStarted()
                ready.forEach { onSentence.invoke(it) }
            }
        }

        fun flush() {
            if (onSentence == null) return
            val tail = buffer.flush()
            if (!tail.isNullOrBlank()) {
                ensureStarted()
                onSentence.invoke(tail)
            }
        }

        fun finish() {
            if (started && !finished) {
                finished = true
                onFinish?.invoke()
            }
        }

        private fun ensureStarted() {
            if (!started) {
                started = true
                onStart?.invoke()
            }
        }
    }

    // --- AI Natural Conversation Partner ---
    fun openConversation(conversationId: String) {
        _activeConversationId.value = conversationId
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            repository.observeMessages(conversationId)
                .catch { e -> emit(unwrapFirestoreError("messages", e, emptyList())) }
                .collect { _activeMessages.value = it }
        }
    }

    fun closeConversation() {
        messageJob?.cancel()
        _activeConversationId.value = null
        _activeMessages.value = emptyList()
        _chatAiState.value = AiTaskState.Idle
    }

    fun startNewConversation(character: AiCharacter, scenario: String, language: String) {
        viewModelScope.launch {
            _chatAiState.value = AiTaskState.Loading
            repository.createConversation(
                title = "$scenario • ${character.name}",
                characterId = character.id.ifBlank { "char_nova" },
                characterName = character.name,
                scenario = scenario,
                language = language
            ).onSuccess { convId ->
                _chatAiState.value = AiTaskState.Idle
                openConversation(convId)
            }.onFailure { e ->
                val msg = friendlyFirestoreMessage(e)
                _syncError.value = msg
                _chatAiState.value = AiTaskState.Error(msg)
                _toastMessage.value = msg
            }
        }
    }

    fun sendChatMessage(
        conversationId: String,
        character: AiCharacter,
        language: String,
        scenario: String,
        userText: String,
        includeGrammarTips: Boolean,
        persistUserMessage: Boolean = true,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null,
        onAiComplete: (String) -> Unit = {}
    ) {
        val cleanText = userText.trim()
        if (cleanText.isEmpty()) return
        activeChatJob?.cancel()
        lastChatPromptContext = conversationId to cleanText
        activeChatJob = viewModelScope.launch {
            _chatAiState.value = AiTaskState.Loading
            _voicePhase.value = VoicePhase.THINKING
            val sentenceBuffer = SentenceStreamBuffer(minClauseCharsForEarlyEmit = 18, earlyFirstClauseEmit = true)
            var voiceStarted = false
            try {
                // Capture sanitized history BEFORE launching async Firestore write
                val historyRaw = _activeMessages.value.takeLast(14).map { it.sender to it.text }
                val history = NextraAiEngine.sanitizeChatHistory(historyRaw)

                // Persist user message in parallel instead of blocking Gemini TTFT!
                if (persistUserMessage) {
                    launch {
                        repository.addMessage(conversationId, "USER", cleanText)
                            .onFailure { e ->
                                NextraPerformanceMonitor.recordFirestoreError("addMessage(USER)", friendlyFirestoreMessage(e))
                            }
                    }
                }

                val sys = """
                    ${character.systemPrompt}
                    IDENTITY RULE: Your name is ${character.name}. You are NEXTRA SKILL ki/ka assistant (say "NEXTRA SKILL ka assistant" for male or "NEXTRA SKILL ki assistant" for female). NEVER call yourself "AI", "an AI", "bot", "language model", or "Gemini".
                    Role scenario: $scenario.
                    Primary conversation language: $language.
                    ${memoryBlockForPrompt()}
                    Speak with genuine human emotion, warmth, care, empathy, and encouragement. Help solve ANY problem the user brings with clear practical steps.
                    Keep replies natural, warm, concise (2-4 sentences), and ask one caring follow-up question.
                    ${if (includeGrammarTips) "If the learner made a grammar or phrasing slip, add ONE brief gentle section starting with 'Tip:' at the end." else ""}
                """.trimIndent()

                val reply = aiEngine.streamReply(
                    feature = "NATURAL_CHAT",
                    systemInstruction = sys,
                    history = history,
                    prompt = cleanText,
                    preferFast = _preferFastAi.value,
                    onPartial = { cumulative ->
                        _chatAiState.value = AiTaskState.Streaming(cumulative)
                        if (onStreamSentence != null) {
                            val ready = sentenceBuffer.pushCumulative(cumulative)
                            if (ready.isNotEmpty()) {
                                if (!voiceStarted) {
                                    voiceStarted = true
                                    onStreamVoiceStart?.invoke()
                                }
                                ready.forEach { onStreamSentence(it) }
                            }
                        }
                    }
                )
                if (onStreamSentence != null) {
                    val tail = sentenceBuffer.flush()
                    if (!tail.isNullOrBlank()) {
                        if (!voiceStarted) {
                            voiceStarted = true
                            onStreamVoiceStart?.invoke()
                        }
                        onStreamSentence(tail)
                    }
                }
                if (reply.isNotBlank()) {
                    launch {
                        repository.addMessage(conversationId, "AI", reply)
                            .onFailure { e ->
                                NextraPerformanceMonitor.recordFirestoreError("addMessage(AI)", friendlyFirestoreMessage(e))
                            }
                    }
                    _chatAiState.value = AiTaskState.Success(reply)
                    onAiComplete(reply)
                } else {
                    _chatAiState.value = AiTaskState.Error("No response received. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatAiState.value = AiTaskState.Error("Response timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Chat Partner", e)
                )
            } finally {
                if (voiceStarted) onStreamVoiceFinish?.invoke()
                if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
            }
        }
    }

    fun regenerateLastChatReply(
        conversationId: String,
        character: AiCharacter,
        language: String,
        scenario: String,
        includeGrammarTips: Boolean,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val lastUserPrompt = _activeMessages.value.lastOrNull { it.sender == "USER" }?.text
            ?: lastChatPromptContext?.takeIf { it.first == conversationId }?.second
            ?: return
        sendChatMessage(
            conversationId = conversationId,
            character = character,
            language = language,
            scenario = scenario,
            userText = lastUserPrompt,
            includeGrammarTips = includeGrammarTips,
            persistUserMessage = false,
            onStreamVoiceStart = onStreamVoiceStart,
            onStreamSentence = onStreamSentence,
            onStreamVoiceFinish = onStreamVoiceFinish
        )
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) closeConversation()
            repository.deleteConversation(conversationId)
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    // --- AI Interview Master & Evaluation ---
    fun startInterviewSession(
        roleTitle: String,
        category: String,
        interviewType: String,
        difficulty: String,
        durationMinutes: Long,
        recordingConsent: Boolean,
        jobDescription: String,
        interviewer: AiCharacter,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null,
        onStarted: (String) -> Unit = {}
    ) {
        activeInterviewJob?.cancel()
        activeInterviewJob = viewModelScope.launch {
            _interviewAiState.value = AiTaskState.Loading
            _activeInterviewMessages.value = emptyList()
            val session = InterviewSessionDoc(
                roleTitle = roleTitle.ifBlank { "Software Engineer" },
                category = category,
                interviewType = interviewType,
                difficulty = difficulty,
                durationMinutes = durationMinutes,
                status = "ACTIVE",
                recordingConsent = recordingConsent,
                characterName = interviewer.name,
                transcript = "",
                jobDescription = jobDescription
            )
            // Start interview immediately with local id so AI opening question has ZERO Firestore delay
            val localTempId = "local_${System.currentTimeMillis()}"
            val createdLocal = session.copy(id = localTempId)
            _activeInterview.value = createdLocal
            onStarted(localTempId)

            var activeId = localTempId
            var cloudCreateJob = launch {
                repository.createInterview(session)
                    .onSuccess { remoteId ->
                        activeId = remoteId
                        _activeInterview.value = _activeInterview.value?.copy(id = remoteId)
                    }
                    .onFailure { e ->
                        val msg = friendlyFirestoreMessage(e)
                        NextraPerformanceMonitor.recordFirestoreError("createInterview", msg)
                        _syncError.value = "Interview running locally (cloud sync pending): $msg"
                    }
            }

            val sentenceBuffer = SentenceStreamBuffer(minClauseCharsForEarlyEmit = 18, earlyFirstClauseEmit = true)
            var voiceStarted = false
            try {
                val opening = aiEngine.streamSinglePrompt(
                    feature = "INTERVIEW_START",
                    systemInstruction = "${interviewer.systemPrompt} Conduct a realistic $interviewType ($difficulty) for '$roleTitle' ($category). Ask ONE sharp opening question and do not answer it yourself.",
                    prompt = "Greet the candidate briefly by role and ask your first interview question.${if (jobDescription.isNotBlank()) " Base it on this job description:\n$jobDescription" else ""}",
                    preferFast = _preferFastAi.value,
                    onPartial = { cumulative ->
                        _interviewAiState.value = AiTaskState.Streaming(cumulative)
                        if (onStreamSentence != null) {
                            val ready = sentenceBuffer.pushCumulative(cumulative)
                            if (ready.isNotEmpty()) {
                                if (!voiceStarted) {
                                    voiceStarted = true
                                    onStreamVoiceStart?.invoke()
                                }
                                ready.forEach { onStreamSentence(it) }
                            }
                        }
                    }
                )
                if (onStreamSentence != null) {
                    val tail = sentenceBuffer.flush()
                    if (!tail.isNullOrBlank()) {
                        if (!voiceStarted) {
                            voiceStarted = true
                            onStreamVoiceStart?.invoke()
                        }
                        onStreamSentence(tail)
                    }
                }
                val transcript = "${interviewer.name}: $opening"
                _activeInterviewMessages.value = listOf("AI" to opening)
                cloudCreateJob.join()
                _activeInterview.value = _activeInterview.value?.copy(transcript = transcript)
                    ?: createdLocal.copy(id = activeId, transcript = transcript)
                if (!activeId.startsWith("local_")) {
                    launch { repository.updateInterviewTranscript(activeId, transcript) }
                }
                _interviewAiState.value = AiTaskState.Success(opening)
            } catch (e: TimeoutCancellationException) {
                _interviewAiState.value = AiTaskState.Error("Interviewer timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Interview opening failed", e)
                _interviewAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Mock Interview", e)
                )
            } finally {
                if (voiceStarted) onStreamVoiceFinish?.invoke()
            }
        }
    }

    fun sendInterviewAnswer(
        answerText: String,
        interviewer: AiCharacter,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null,
        onAiReply: (String) -> Unit = {}
    ) {
        val session = _activeInterview.value ?: return
        val cleanAnswer = answerText.trim()
        if (cleanAnswer.isEmpty() || session.status == "COMPLETED") return
        activeInterviewJob?.cancel()
        activeInterviewJob = viewModelScope.launch {
            _interviewAiState.value = AiTaskState.Loading
            _voicePhase.value = VoicePhase.THINKING
            val sentenceBuffer = SentenceStreamBuffer(minClauseCharsForEarlyEmit = 18, earlyFirstClauseEmit = true)
            var voiceStarted = false
            try {
                val prior = _activeInterviewMessages.value
                val history = NextraAiEngine.sanitizeChatHistory(prior.takeLast(14))
                val updatedWithUser = prior + ("USER" to cleanAnswer)
                _activeInterviewMessages.value = updatedWithUser

                val sys = """
                    ${interviewer.systemPrompt}
                    You are interviewing for: ${session.roleTitle} (${session.category}, ${session.interviewType}, ${session.difficulty}).
                    Give a brief 1-sentence reaction and ask ONE adaptive follow-up or next question. Keep it realistic and focused.
                """.trimIndent()
                val reply = aiEngine.streamReply(
                    feature = "INTERVIEW_TURN",
                    systemInstruction = sys,
                    history = history,
                    prompt = cleanAnswer,
                    preferFast = _preferFastAi.value,
                    onPartial = { cumulative ->
                        _interviewAiState.value = AiTaskState.Streaming(cumulative)
                        if (onStreamSentence != null) {
                            val ready = sentenceBuffer.pushCumulative(cumulative)
                            if (ready.isNotEmpty()) {
                                if (!voiceStarted) {
                                    voiceStarted = true
                                    onStreamVoiceStart?.invoke()
                                }
                                ready.forEach { onStreamSentence(it) }
                            }
                        }
                    }
                )
                if (onStreamSentence != null) {
                    val tail = sentenceBuffer.flush()
                    if (!tail.isNullOrBlank()) {
                        if (!voiceStarted) {
                            voiceStarted = true
                            onStreamVoiceStart?.invoke()
                        }
                        onStreamSentence(tail)
                    }
                }
                val fullList = updatedWithUser + ("AI" to reply)
                _activeInterviewMessages.value = fullList
                val transcript = fullList.joinToString("\n\n") { (w, m) ->
                    if (w == "AI") "${interviewer.name}: $m" else "Candidate: $m"
                }
                _activeInterview.value = session.copy(transcript = transcript)
                if (!session.id.startsWith("local_")) {
                    launch { repository.updateInterviewTranscript(session.id, transcript) }
                }
                _interviewAiState.value = AiTaskState.Success(reply)
                onAiReply(reply)
            } catch (e: TimeoutCancellationException) {
                _interviewAiState.value = AiTaskState.Error("Timed out. Retry your answer.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Interview turn failed", e)
                _interviewAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Mock Interview", e)
                )
            } finally {
                if (voiceStarted) onStreamVoiceFinish?.invoke()
                if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
            }
        }
    }

    fun regenerateLastInterviewQuestion(
        interviewer: AiCharacter,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val lastUserAns = _activeInterviewMessages.value.lastOrNull { it.first == "USER" }?.second ?: return
        // Trim back to before the last user+AI pair so history stays clean
        val idx = _activeInterviewMessages.value.indexOfLast { it.first == "USER" }
        if (idx >= 0) {
            _activeInterviewMessages.value = _activeInterviewMessages.value.take(idx)
        }
        sendInterviewAnswer(
            answerText = lastUserAns,
            interviewer = interviewer,
            onStreamVoiceStart = onStreamVoiceStart,
            onStreamSentence = onStreamSentence,
            onStreamVoiceFinish = onStreamVoiceFinish
        )
    }

    fun finishAndEvaluateInterview(onEvaluated: (InterviewSessionDoc) -> Unit = {}) {
        val session = _activeInterview.value ?: return
        viewModelScope.launch {
            _interviewAiState.value = AiTaskState.Loading
            try {
                val transcript = session.transcript.ifBlank {
                    _activeInterviewMessages.value.joinToString("\n") { "${it.first}: ${it.second}" }
                }
                val eval = aiEngine.evaluateInterview(
                    roleTitle = session.roleTitle,
                    interviewType = session.interviewType,
                    difficulty = session.difficulty,
                    transcript = transcript,
                    jobDescription = session.jobDescription
                )
                val completed = session.copy(
                    status = "COMPLETED",
                    transcript = transcript,
                    estimatedScore = eval.estimatedScore.toLong(),
                    strengths = eval.strengths,
                    weaknesses = eval.weaknesses,
                    missingPoints = eval.missingPoints,
                    improvedAnswers = eval.improvedAnswers,
                    roadmap = eval.roadmap,
                    questionFeedback = eval.questionFeedback
                )
                if (!session.id.startsWith("local_")) {
                    repository.completeInterview(
                        interviewId = session.id,
                        transcript = transcript,
                        score = eval.estimatedScore.toLong(),
                        strengths = eval.strengths,
                        weaknesses = eval.weaknesses,
                        missingPoints = eval.missingPoints,
                        improvedAnswers = eval.improvedAnswers,
                        roadmap = eval.roadmap,
                        questionFeedback = eval.questionFeedback
                    ).onFailure { e ->
                        _syncError.value = "Report ready locally (cloud save pending): ${friendlyFirestoreMessage(e)}"
                    }
                }
                _activeInterview.value = completed
                _interviewAiState.value = AiTaskState.Success("Evaluation ready")
                onEvaluated(completed)
            } catch (e: TimeoutCancellationException) {
                _interviewAiState.value = AiTaskState.Error("Evaluation timed out. Try finishing again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Interview evaluation failed", e)
                _interviewAiState.value = AiTaskState.Error(e.localizedMessage ?: "Evaluation failed.")
            }
        }
    }

    fun exitActiveInterview() {
        _activeInterview.value = null
        _activeInterviewMessages.value = emptyList()
        _interviewAiState.value = AiTaskState.Idle
    }

    // --- Resume Builder & ATS Analyzer ---
    fun saveResume(resume: ResumeDoc, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveResume(resume)
                .onSuccess { id ->
                    _toastMessage.value = "Resume saved"
                    onSaved(id)
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteResume(resumeId: String) {
        viewModelScope.launch {
            repository.deleteResume(resumeId)
                .onSuccess { _toastMessage.value = "Resume deleted" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun aiImproveResumeSummary(resume: ResumeDoc, onResult: (String) -> Unit) {
        viewModelScope.launch {
            _resumeAiState.value = AiTaskState.Loading
            try {
                val prompt = """
                    Write a crisp, ATS-friendly 3-sentence professional summary using ONLY the confirmed facts below.
                    NEVER invent years of experience, employers, degrees, certificates, or metrics not listed here.
                    Headline: ${resume.headline}
                    Experience: ${resume.experience}
                    Education: ${resume.education}
                    Skills: ${resume.skills}
                    Projects: ${resume.projects}
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "RESUME_SUMMARY",
                    systemInstruction = "You are a senior career writer for NEXTRA SKILL. Strictly use only user-confirmed facts.",
                    prompt = prompt,
                    onPartial = { _resumeAiState.value = AiTaskState.Streaming(it) }
                )
                if (text.isNotBlank()) {
                    _resumeAiState.value = AiTaskState.Success(text)
                    onResult(text)
                } else {
                    _resumeAiState.value = AiTaskState.Error("Empty summary returned.")
                }
            } catch (e: TimeoutCancellationException) {
                _resumeAiState.value = AiTaskState.Error("Timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Resume summary failed", e)
                _resumeAiState.value = AiTaskState.Error(e.localizedMessage ?: "AI rewrite failed.")
            }
        }
    }

    fun aiImproveResumeExperience(resume: ResumeDoc, onResult: (String) -> Unit) {
        if (resume.experience.isBlank()) {
            _resumeAiState.value = AiTaskState.Error("Enter your experience notes first so AI can polish them.")
            return
        }
        viewModelScope.launch {
            _resumeAiState.value = AiTaskState.Loading
            try {
                val prompt = """
                    Polish the experience bullet points below for the role "${resume.headline.ifBlank { resume.title }}".
                    Make them strong, crisp, ATS-friendly action-verb bullets.
                    STRICT: Never invent numbers, employers, dates, or achievements not already stated!
                    Current Experience:
                    ${resume.experience}
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "RESUME_EXPERIENCE",
                    systemInstruction = "You are a senior resume editor for NEXTRA SKILL. Strictly preserve factual accuracy.",
                    prompt = prompt,
                    onPartial = { _resumeAiState.value = AiTaskState.Streaming(it) }
                )
                if (text.isNotBlank()) {
                    _resumeAiState.value = AiTaskState.Success("Experience bullets improved")
                    onResult(text)
                } else {
                    _resumeAiState.value = AiTaskState.Error("Empty response returned.")
                }
            } catch (e: TimeoutCancellationException) {
                _resumeAiState.value = AiTaskState.Error("Timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Resume experience improve failed", e)
                _resumeAiState.value = AiTaskState.Error(e.localizedMessage ?: "AI edit failed.")
            }
        }
    }

    fun aiBuildCompleteResume(
        targetRole: String,
        experienceLevel: String,
        candidateFacts: String,
        templateId: String,
        onBuilt: (GeneratedResumeData) -> Unit
    ) {
        if (targetRole.isBlank() || candidateFacts.isBlank()) {
            _resumeAiState.value = AiTaskState.Error("Please enter both your target role and a few real facts about yourself.")
            return
        }
        viewModelScope.launch {
            _resumeAiState.value = AiTaskState.Loading
            try {
                val built = aiEngine.generateCompleteResume(
                    targetRole = targetRole.trim(),
                    candidateFacts = candidateFacts.trim(),
                    experienceLevel = experienceLevel,
                    templateId = templateId
                )
                _resumeMissingChecklist.value = built.missingChecklist
                _resumeAiState.value = AiTaskState.Success("Complete resume generated! Review placeholders before exporting.")
                onBuilt(built)
            } catch (e: TimeoutCancellationException) {
                _resumeAiState.value = AiTaskState.Error("Resume builder timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Complete resume build failed", e)
                _resumeAiState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to build resume.")
            }
        }
    }

    fun analyzeResumeAts(resume: ResumeDoc, jobDescription: String, onUpdated: (ResumeDoc) -> Unit = {}) {
        if (jobDescription.isBlank()) {
            _resumeAiState.value = AiTaskState.Error("Please paste a target Job Description first.")
            return
        }
        viewModelScope.launch {
            _resumeAiState.value = AiTaskState.Loading
            try {
                val res = aiEngine.analyzeResumeAndJd(resume, jobDescription)
                _atsResult.value = res
                val updated = resume.copy(
                    atsScore = res.estimatedScore.toLong(),
                    atsSummary = res.summary,
                    atsMatchedKeywords = res.matchedKeywords,
                    atsMissingKeywords = res.missingKeywords,
                    lastJobDescription = jobDescription.take(10000)
                )
                if (updated.id.isNotBlank()) {
                    repository.saveResume(updated)
                }
                _resumeAiState.value = AiTaskState.Success("ATS Estimate Ready: ${res.estimatedScore}/100")
                onUpdated(updated)
            } catch (e: TimeoutCancellationException) {
                _resumeAiState.value = AiTaskState.Error("Analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "ATS analysis failed", e)
                _resumeAiState.value = AiTaskState.Error(e.localizedMessage ?: "ATS check failed.")
            }
        }
    }

    // --- AI Document & Writing Studio ---
    fun generateStudioDocument(docType: String, title: String, facts: String, onGenerated: (String) -> Unit) {
        if (facts.isBlank()) {
            _documentAiState.value = AiTaskState.Error("Enter the facts/details you want included first.")
            return
        }
        viewModelScope.launch {
            _documentAiState.value = AiTaskState.Loading
            try {
                val prompt = """
                    Draft a polished, professional $docType titled "${title.ifBlank { docType }}".
                    Use ONLY the user-provided facts below. If a detail like a date or company name is missing, use a clear bracketed placeholder like [Company Name] instead of inventing facts.
                    Confirmed Facts:
                    $facts
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "DOCUMENT_DRAFT",
                    systemInstruction = "You are a professional writing assistant for NEXTRA SKILL by NEXTRA AI. Never fabricate facts.",
                    prompt = prompt,
                    onPartial = { _documentAiState.value = AiTaskState.Streaming(it) }
                )
                if (text.isNotBlank()) {
                    repository.saveDocument(
                        StudioDocument(docType = docType, title = title.ifBlank { docType }, content = text, factsInput = facts)
                    )
                    _documentAiState.value = AiTaskState.Success(text)
                    onGenerated(text)
                } else {
                    _documentAiState.value = AiTaskState.Error("Empty draft returned.")
                }
            } catch (e: TimeoutCancellationException) {
                _documentAiState.value = AiTaskState.Error("Generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document generation failed", e)
                _documentAiState.value = AiTaskState.Error(e.localizedMessage ?: "Draft failed.")
            }
        }
    }

    // --- AI Career Coach & Goals ---
    fun generateCareerPlan(
        currentBackground: String,
        targetRole: String,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val cleanRole = targetRole.trim()
        if (cleanRole.isBlank()) {
            _careerAiState.value = AiTaskState.Error("Select a career field chip or enter your target role first.")
            return
        }
        viewModelScope.launch {
            _careerAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val prompt = """
                    Build a realistic, personalized, step-by-step Career Roadmap for "$cleanRole".
                    Current background / time / budget context: ${currentBackground.ifBlank { "Starting from beginner level, 1-2 hours/day, free resources preferred" }}.
                    ${memoryBlockForPrompt()}
                    Structure clearly with short bullet points:
                    1. Starting requirements & core foundations
                    2. Priority skills & learning sequence (Beginner -> Intermediate -> Job-Ready)
                    3. Free & trusted learning resources, tools & software
                    4. 30-60-90 Day milestone plan & daily study timetable
                    5. 3 hands-on portfolio projects
                    6. Resume, interview prep & realistic job strategy
                    7. Long-term growth path.
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "CAREER_COACH",
                    systemInstruction = "You are NEXTRA SKILL's practical career mentor. Respond in clear, structured, motivating English. Give honest, realistic guidance without promising guaranteed salaries or jobs.",
                    prompt = prompt,
                    preferFast = _preferFastAi.value,
                    onPartial = {
                        _careerAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _careerAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("Empty roadmap returned. Please tap Retry.")
            } catch (e: TimeoutCancellationException) {
                _careerAiState.value = AiTaskState.Error("Roadmap generation timed out. Check your connection and tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Career coach failed", e)
                _careerAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Career Roadmap", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    fun generateStudyPlan(
        focusArea: String = "",
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _studyPlanAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val completedInterviews = interviews.value.filter { it.status == "COMPLETED" }
                val avgScore = completedInterviews.map { it.estimatedScore }.average().takeIf { !it.isNaN() }?.toInt()
                val weakPoints = completedInterviews.flatMap { it.weaknesses + it.missingPoints }.distinct().take(6)
                val strongPoints = completedInterviews.flatMap { it.strengths }.distinct().take(4)
                val lessonCount = lessons.value.size
                val masteredCount = lessons.value.count { it.completed }
                val prompt = """
                    Build a realistic, motivating Daily + Weekly + Monthly Study Plan for a NEXTRA SKILL learner.
                    Target Goal: ${focusArea.ifBlank { profile.value?.headline?.takeIf { it.isNotBlank() } ?: "Career & Communication Excellence" }}
                    Interview Summary: ${completedInterviews.size} completed${if (avgScore != null) ", avg estimate $avgScore/100" else ""}
                    Strengths observed: ${strongPoints.ifEmpty { listOf("Getting started") }.joinToString(", ")}
                    Weak areas observed: ${weakPoints.ifEmpty { listOf("General fluency & structured answers") }.joinToString(", ")}
                    Language Academy: $masteredCount / $lessonCount lessons completed.

                    Structure clearly into:
                    1. Priority Focus Areas (Weak vs Strong)
                    2. Daily 30-Minute Schedule
                    3. Weekly Milestones (Weeks 1-4)
                    4. Next Recommended Action inside NEXTRA SKILL
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "STUDY_PLANNER",
                    systemInstruction = "You are NEXTRA SKILL's Intelligent Study Planner & Performance Coach by NEXTRA AI. Write clear, actionable, motivating English.",
                    prompt = prompt,
                    preferFast = _preferFastAi.value,
                    onPartial = {
                        _studyPlanAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _studyPlanAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("Empty plan returned. Please tap Retry.")
            } catch (e: TimeoutCancellationException) {
                _studyPlanAiState.value = AiTaskState.Error("Study plan timed out. Check your connection and tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study planner failed", e)
                _studyPlanAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Study Planner", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    fun saveGoal(goal: CareerGoal) {
        viewModelScope.launch {
            repository.saveGoal(goal)
                .onSuccess { _toastMessage.value = "Goal updated" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(goalId)
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun exportAllData(onReady: (String) -> Unit) {
        viewModelScope.launch {
            repository.exportUserDataJson()
                .onSuccess(onReady)
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun saveCloudDocument(docType: String, title: String, content: String, factsInput: String = "") {
        val safeTitle = title.trim().take(150).ifBlank { docType }
        val safeContent = content.trim().take(24_000)
        if (safeContent.isEmpty()) return
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    docType = docType.take(75),
                    title = safeTitle,
                    content = safeContent,
                    factsInput = factsInput.take(7_500)
                )
            )
                .onSuccess { _toastMessage.value = "Saved '$safeTitle' to cloud Docs" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun solveProblemText(
        subject: String,
        question: String,
        explanationLanguage: String,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val clean = question.trim()
        if (clean.isEmpty()) {
            _problemAiState.value = AiTaskState.Error("Please enter your problem first.")
            return
        }
        viewModelScope.launch {
            _problemAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val prompt = """
                    Problem Area: $subject
                    Problem / Question: $clean
                    Respond in $explanationLanguage with:
                    1. Simple direct answer
                    2. Clear step-by-step explanation
                    3. An alternative method or real-world example
                    4. Next practical tip or follow-up check
                    Note: If this involves serious medical, legal, or financial decisions, clearly mention limitations and suggest consulting a qualified professional.
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "PROBLEM_SOLVER",
                    systemInstruction = "You are NEXTRA SKILL ki caring, brilliant problem-solving assistant. NEVER call yourself an AI or bot. Explain clearly with warmth and real-world practicality.",
                    prompt = prompt,
                    preferFast = _preferFastAi.value,
                    onPartial = {
                        _problemAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _problemAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("No solution returned. Please retry.")
            } catch (e: TimeoutCancellationException) {
                _problemAiState.value = AiTaskState.Error("Request timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _problemAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Problem Solver", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    fun solveProblemImage(
        bitmap: Bitmap,
        question: String,
        explanationLanguage: String,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _problemAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val text = aiEngine.streamImageProblemSolution(
                    bitmap = bitmap,
                    question = question,
                    explanationLanguage = explanationLanguage,
                    onPartial = {
                        _problemAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _problemAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("Couldn't read the image. Try a clearer photo.")
            } catch (e: TimeoutCancellationException) {
                _problemAiState.value = AiTaskState.Error("Image analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _problemAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Image Solver", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    fun runCodingTask(
        language: String,
        taskMode: String,
        input: String,
        explanationLanguage: String,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val clean = input.trim().ifBlank { "Step-by-step beginner guide, first real-world program, and practice exercise in $language" }
        val langTag = com.example.data.CodingEditorUtils.normalizeLanguageId(language)
        viewModelScope.launch {
            _codingAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val prompt = """
                    Programming Language / Track: $language
                    Teaching Mode: $taskMode
                    Topic / Code / Error: $clean
                    Respond clearly in $explanationLanguage.
                    Structure your lesson as:
                    1. Concept in Simple Words (with a real-life analogy)
                    2. Clean Working Code Example inside one fenced block (```$langTag ... ```)
                    3. Line-by-line Explanation
                    4. Common Beginner Mistakes to Avoid
                    5. Practice Question (ask the learner to modify or write a short function)
                    6. One Mini-Project Idea
                    Honesty rule: Explain clearly that non-web languages (Python, Java, C/C++, Kotlin, SQL, Go, Rust) provide educational guidance & syntax checks on Android rather than server-side execution.
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "CODING_ACADEMY",
                    systemInstruction = "You are NEXTRA SKILL's senior programming instructor. Teach step by step with patience, clarity, and accurate annotated code examples.",
                    prompt = prompt,
                    preferFast = _preferFastAi.value,
                    onPartial = {
                        _codingAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _codingAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("Empty reply returned. Please tap Retry.")
            } catch (e: TimeoutCancellationException) {
                _codingAiState.value = AiTaskState.Error("Coding lesson timed out. Check your connection and tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coding mentor failed", e)
                _codingAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Coding Academy", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    fun runResearchTask(
        mode: String,
        input: String,
        explanationLanguage: String,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val clean = input.trim()
        if (clean.isEmpty()) {
            _researchAiState.value = AiTaskState.Error("Enter a topic or paste notes/text first.")
            return
        }
        viewModelScope.launch {
            _researchAiState.value = AiTaskState.Loading
            val relay = StreamVoiceRelay(onStreamVoiceStart, onStreamSentence, onStreamVoiceFinish)
            try {
                val prompt = """
                    Task Mode: $mode
                    Input / Topic / Pasted Notes:
                    $clean
                    Respond clearly in $explanationLanguage with clean structured headings, key takeaways, action points, and honest note if live web/source verification is needed for time-sensitive facts.
                """.trimIndent()
                val text = aiEngine.streamSinglePrompt(
                    feature = "RESEARCH_CENTER",
                    systemInstruction = "You are NEXTRA SKILL ki research and study notes assistant. NEVER call yourself an AI or bot. Be accurate, structured, and clearly flag uncertainty when live web sources are not attached.",
                    prompt = prompt,
                    preferFast = _preferFastAi.value,
                    onPartial = {
                        _researchAiState.value = AiTaskState.Streaming(it)
                        relay.onPartial(it)
                    }
                )
                relay.flush()
                _researchAiState.value = if (text.isNotBlank()) AiTaskState.Success(text) else AiTaskState.Error("No summary returned.")
            } catch (e: TimeoutCancellationException) {
                _researchAiState.value = AiTaskState.Error("Timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Research Center", e)
                )
            } finally {
                relay.finish()
            }
        }
    }

    fun generateMockExam(category: String, difficulty: String, explanationLanguage: String, count: Int = 5) {
        viewModelScope.launch {
            _examAiState.value = AiTaskState.Loading
            _examQuestions.value = emptyList()
            try {
                val qs = aiEngine.generateExamQuestions(category, difficulty, explanationLanguage, count)
                if (qs.isNotEmpty()) {
                    _examQuestions.value = qs
                    _examAiState.value = AiTaskState.Success("Generated ${qs.size} questions")
                } else {
                    _examAiState.value = AiTaskState.Error("No questions generated. Please retry.")
                }
            } catch (e: TimeoutCancellationException) {
                _examAiState.value = AiTaskState.Error("Timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _examAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Mock Exam", e)
                )
            }
        }
    }

    // --- Study Academy Actions (100% Real Cloud Persistence + Slow Patient AI Teacher) ---
    fun saveStudyPrefs(prefs: StudyPreferences) {
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    id = "study_prefs_singleton",
                    docType = StudyDocTypes.PREFS,
                    title = prefs.contextSummary().take(150),
                    content = prefs.toJsonString(),
                    factsInput = ""
                )
            ).onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun recordStudySession(session: StudySessionRecord) {
        if (session.durationMinutes < 1) {
            _toastMessage.value = "Study session must be at least 1 minute to save."
            return
        }
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    docType = StudyDocTypes.SESSION,
                    title = "${session.subject} (${session.durationMinutes} min)",
                    content = session.toJsonString(),
                    factsInput = session.chapter.take(200)
                )
            )
                .onSuccess { _toastMessage.value = "Saved ${session.durationMinutes} min study session!" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun saveStudyAlarm(alarm: StudyAlarmRecord, onSaved: (StudyAlarmRecord) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    id = alarm.docId,
                    docType = StudyDocTypes.ALARM,
                    title = "${alarm.subject} • ${alarm.formattedTime()}",
                    content = alarm.toJsonString(),
                    factsInput = alarm.chapter.take(200)
                )
            )
                .onSuccess { id ->
                    val saved = alarm.copy(docId = id)
                    _toastMessage.value = "Study alarm saved for ${saved.formattedTime()}"
                    onSaved(saved)
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteStudyAlarm(docId: String) {
        if (docId.isBlank()) return
        viewModelScope.launch {
            repository.deleteDocument(docId)
                .onSuccess { _toastMessage.value = "Alarm deleted" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun saveStudyNote(note: StudyNoteRecord) {
        val safeTitle = note.title.trim().take(150).ifBlank { "${note.subject} Notes" }
        val safeContent = note.content.trim().take(24_000)
        if (safeContent.isEmpty()) return
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    id = note.docId,
                    docType = StudyDocTypes.NOTE,
                    title = safeTitle,
                    content = safeContent,
                    factsInput = note.copy(updatedEpochMs = System.currentTimeMillis()).toMetadataJson()
                )
            )
                .onSuccess { _toastMessage.value = "Saved '$safeTitle' to Study Notes" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteStudyDocument(docId: String, label: String = "Item deleted") {
        if (docId.isBlank()) return
        viewModelScope.launch {
            repository.deleteDocument(docId)
                .onSuccess { _toastMessage.value = label }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun recordStudyTestResult(result: StudyTestResultRecord) {
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    docType = StudyDocTypes.TEST_RESULT,
                    title = "${result.subject}: ${result.score}/${result.total} (${result.percent}%)",
                    content = result.toJsonString(),
                    factsInput = result.chapter.take(200)
                )
            )
                .onSuccess { _toastMessage.value = "Test result saved (${result.percent}%)" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun clearStudyTeacherChat() {
        activeStudyTeacherJob?.cancel()
        _studyTeacherMessages.value = emptyList()
        _studyTeacherAiState.value = AiTaskState.Idle
    }

    fun cancelStudyTeacher() {
        activeStudyTeacherJob?.cancel()
        activeStudyTeacherJob = null
        _studyTeacherAiState.value = AiTaskState.Idle
        if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
    }

    fun askStudyTeacher(
        prefs: StudyPreferences,
        teacherName: String,
        teacherGender: String,
        subject: String,
        chapter: String,
        topic: String,
        mode: String,
        attachedBitmap: Bitmap? = null,
        onStreamVoiceStart: (() -> Unit)? = null,
        onStreamSentence: ((String) -> Unit)? = null,
        onStreamVoiceFinish: (() -> Unit)? = null
    ) {
        val cleanTopic = topic.trim().ifBlank { "Please teach $subject ${if (chapter.isNotBlank()) "chapter $chapter" else ""} from basics slowly." }
        activeStudyTeacherJob?.cancel()
        activeStudyTeacherJob = viewModelScope.launch {
            _studyTeacherAiState.value = AiTaskState.Loading
            _voicePhase.value = VoicePhase.THINKING
            val sentenceBuffer = SentenceStreamBuffer(minClauseCharsForEarlyEmit = 18, earlyFirstClauseEmit = true)
            var voiceStarted = false
            try {
                val prior = _studyTeacherMessages.value
                val label = if (attachedBitmap != null) "[Image/PDF] $cleanTopic" else cleanTopic
                _studyTeacherMessages.value = prior + ("USER" to label)

                val reply = aiEngine.teachStudyTopicStream(
                    prefs = prefs,
                    teacherName = teacherName,
                    teacherGender = teacherGender,
                    subject = subject,
                    chapter = chapter,
                    topic = cleanTopic,
                    mode = mode,
                    history = prior,
                    memoryBlock = memoryBlockForPrompt(),
                    preferFast = _preferFastAi.value,
                    attachedBitmap = attachedBitmap,
                    onPartial = { cumulative ->
                        _studyTeacherAiState.value = AiTaskState.Streaming(cumulative)
                        if (onStreamSentence != null) {
                            val ready = sentenceBuffer.pushCumulative(cumulative)
                            if (ready.isNotEmpty()) {
                                if (!voiceStarted) {
                                    voiceStarted = true
                                    onStreamVoiceStart?.invoke()
                                }
                                ready.forEach { onStreamSentence(it) }
                            }
                        }
                    }
                )
                if (onStreamSentence != null) {
                    val tail = sentenceBuffer.flush()
                    if (!tail.isNullOrBlank()) {
                        if (!voiceStarted) {
                            voiceStarted = true
                            onStreamVoiceStart?.invoke()
                        }
                        onStreamSentence(tail)
                    }
                }
                _studyTeacherMessages.value = _studyTeacherMessages.value + ("AI" to reply)
                _studyTeacherAiState.value = AiTaskState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                _studyTeacherAiState.value = AiTaskState.Error("Teacher response timed out. Tap to retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study teacher failed", e)
                _studyTeacherAiState.value = AiTaskState.Error(
                    com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Study Teacher", e)
                )
            } finally {
                if (voiceStarted) onStreamVoiceFinish?.invoke()
                if (_voicePhase.value == VoicePhase.THINKING) _voicePhase.value = VoicePhase.IDLE
            }
        }
    }

    // --- Advanced Coding Studio Actions ---
    fun saveCodingProject(project: CodingProject) {
        val json = project.toJsonString()
        if (json.length > CODING_PROJECT_MAX_CHARS) {
            _toastMessage.value = "Project too large for cloud save (${json.length}/$CODING_PROJECT_MAX_CHARS chars). Export as ZIP instead."
            return
        }
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    id = project.docId,
                    docType = CODING_PROJECT_DOC_TYPE,
                    title = project.name.trim().take(150).ifBlank { "Untitled Project" },
                    content = json,
                    factsInput = project.primaryLanguageId.take(40)
                )
            )
                .onSuccess { _toastMessage.value = "Saved '${project.name}' to cloud workspace" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteCodingProject(docId: String) {
        if (docId.isBlank()) return
        viewModelScope.launch {
            repository.deleteDocument(docId)
                .onSuccess { _toastMessage.value = "Coding project deleted" }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun cancelCodingStudioAssistant() {
        activeCodingStudioJob?.cancel()
        activeCodingStudioJob = null
        _codingStudioAiState.value = AiTaskState.Idle
    }

    fun askCodingStudioAssistant(
        mode: CodingAiMode,
        project: CodingProject,
        activeFile: CodingFile,
        errorLog: String,
        instruction: String
    ) {
        activeCodingStudioJob?.cancel()
        activeCodingStudioJob = viewModelScope.launch {
            _codingStudioAiState.value = AiTaskState.Loading
            _codingStudioAiOutput.value = ""
            try {
                val reply = aiEngine.runCodingStudioAssistantStream(
                    mode = mode,
                    projectName = project.name,
                    filePaths = project.files.map { it.path },
                    activeFilePath = activeFile.path,
                    languageId = activeFile.languageId,
                    code = activeFile.content,
                    errorLog = errorLog,
                    instruction = instruction,
                    preferFast = _preferFastAi.value,
                    onPartial = { cumulative ->
                        _codingStudioAiOutput.value = cumulative
                        _codingStudioAiState.value = AiTaskState.Streaming(cumulative)
                    }
                )
                _codingStudioAiOutput.value = reply
                _codingStudioAiState.value = if (reply.isNotBlank()) AiTaskState.Success(reply) else AiTaskState.Error("Empty AI response.")
            } catch (e: TimeoutCancellationException) {
                _codingStudioAiState.value = AiTaskState.Error("AI coding analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coding Studio AI failed", e)
                _codingStudioAiState.value = AiTaskState.Error(e.localizedMessage ?: "AI coding error.")
            }
        }
    }

    fun showInfoToast(message: String) {
        _toastMessage.value = message
    }

    fun attachCodeStore(filesDir: File) {
        if (localCodeStore != null) return
        val store = LocalCodeStore(filesDir)
        localCodeStore = store
        _savedCodes.value = store.loadSavedCodes()
        _codeVersions.value = store.loadVersions()
        _codingProgress.value = store.loadProgress()
        // Reconcile cloud copies without silently overwriting conflicting local edits
        viewModelScope.launch {
            documents.collect { docs ->
                val cloudItems = docs.filter { it.docType == CodingDocTypes.SAVED_CODE }
                    .mapNotNull { doc ->
                        SavedCodeItem.fromJson(doc.content)?.copy(
                            cloudUpdatedEpochMs = doc.updatedAt?.toDate()?.time ?: 0L
                        )
                    }
                if (cloudItems.isEmpty()) return@collect
                val merged = _savedCodes.value.associateBy { it.id }.toMutableMap()
                var changed = false
                for (cloud in cloudItems) {
                    val local = merged[cloud.id]
                    if (local == null) {
                        merged[cloud.id] = cloud.copy(isOfflinePending = false, lastSyncedCloudMs = cloud.cloudUpdatedEpochMs)
                        changed = true
                    } else if (CodingEditorUtils.hasSyncConflict(local.updatedEpochMs, local.lastSyncedCloudMs, cloud.cloudUpdatedEpochMs)) {
                        merged[cloud.id] = local.copy(
                            syncConflict = true,
                            cloudUpdatedEpochMs = cloud.cloudUpdatedEpochMs,
                            cloudCodeSnapshot = cloud.code
                        )
                        changed = true
                    } else if (cloud.cloudUpdatedEpochMs > local.updatedEpochMs && !local.isOfflinePending) {
                        merged[cloud.id] = cloud.copy(isOfflinePending = false, lastSyncedCloudMs = cloud.cloudUpdatedEpochMs)
                        changed = true
                    }
                }
                if (changed) {
                    val updatedList = merged.values.sortedByDescending { it.updatedEpochMs }
                    _savedCodes.value = updatedList
                    store.saveAllCodes(updatedList)
                }
            }
        }
    }

    fun savePracticeCode(
        title: String,
        folderName: String,
        languageId: String,
        code: String,
        output: String,
        error: String,
        testPassedCount: Int,
        testTotalCount: Int,
        status: String,
        linkedQuestionId: String,
        linkedLessonTitle: String,
        asNewVersion: Boolean,
        note: String
    ) {
        val now = System.currentTimeMillis()
        val currentList = _savedCodes.value
        val existing = currentList.firstOrNull {
            (linkedQuestionId.isNotBlank() && it.linkedQuestionId == linkedQuestionId && it.title == title) ||
                it.title.equals(title, ignoreCase = true)
        }
        val itemId = if (asNewVersion && existing != null && note == "Save As copy") {
            UUID.randomUUID().toString()
        } else existing?.id ?: UUID.randomUUID().toString()

        val nextVersionNum = when {
            existing == null || itemId != existing.id -> 1
            asNewVersion -> existing.currentVersionNumber + 1
            else -> existing.currentVersionNumber
        }
        val savedItem = SavedCodeItem(
            id = itemId,
            title = title.trim().ifBlank { "Untitled Snippet" },
            folderName = folderName.ifBlank { "My Practice Questions" },
            languageId = languageId,
            code = code,
            linkedQuestionId = linkedQuestionId,
            linkedLessonTitle = linkedLessonTitle,
            createdEpochMs = existing?.takeIf { it.id == itemId }?.createdEpochMs ?: now,
            updatedEpochMs = now,
            latestOutput = output,
            latestError = error,
            testPassedCount = testPassedCount,
            testTotalCount = testTotalCount,
            status = status,
            currentVersionNumber = nextVersionNum,
            isOfflinePending = true,
            lastSyncedCloudMs = existing?.takeIf { it.id == itemId }?.lastSyncedCloudMs ?: 0L,
            syncConflict = false
        )

        val updatedCodes = (currentList.filterNot { it.id == itemId } + savedItem).sortedByDescending { it.updatedEpochMs }
        _savedCodes.value = updatedCodes
        localCodeStore?.saveAllCodes(updatedCodes)

        if (asNewVersion || existing == null || itemId != existing.id) {
            val entry = CodeVersionEntry(
                savedCodeId = itemId,
                versionNumber = nextVersionNum,
                code = code,
                note = note.ifBlank { "Saved version v$nextVersionNum" },
                createdEpochMs = now,
                outputSnapshot = output
            )
            val updatedVersions = listOf(entry) + _codeVersions.value
            _codeVersions.value = updatedVersions
            localCodeStore?.saveAllVersions(updatedVersions)
        }

        // Sync to owner-only Firestore `documents` collection
        viewModelScope.launch {
            val payload = savedItem.copy(isOfflinePending = false).toJson().toString()
            if (payload.length <= 24_500) {
                repository.saveDocument(
                    StudioDocument(
                        id = "code_$itemId",
                        docType = CodingDocTypes.SAVED_CODE,
                        title = savedItem.title.take(150),
                        content = payload
                    )
                ).onSuccess {
                    val synced = _savedCodes.value.map {
                        if (it.id == itemId) it.copy(isOfflinePending = false, lastSyncedCloudMs = now, cloudUpdatedEpochMs = now) else it
                    }
                    _savedCodes.value = synced
                    localCodeStore?.saveAllCodes(synced)
                    FirebaseConnectionManager.recordFirestoreOutcome(true, "Code synced to cloud.")
                }.onFailure { err ->
                    FirebaseConnectionManager.recordFirestoreOutcome(false, FirebaseConnectionManager.formatUserFriendlyError("Code Sync", err), err)
                }
            }
        }
    }

    fun renameSavedCode(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val updated = _savedCodes.value.map {
            if (it.id == id) it.copy(title = clean, updatedEpochMs = System.currentTimeMillis(), isOfflinePending = true) else it
        }
        _savedCodes.value = updated
        localCodeStore?.saveAllCodes(updated)
        updated.firstOrNull { it.id == id }?.let { item ->
            viewModelScope.launch {
                repository.saveDocument(
                    StudioDocument(
                        id = "code_${item.id}",
                        docType = CodingDocTypes.SAVED_CODE,
                        title = item.title.take(150),
                        content = item.copy(isOfflinePending = false).toJson().toString().take(24_500)
                    )
                )
            }
        }
    }

    fun deleteSavedCode(id: String) {
        val updated = _savedCodes.value.filterNot { it.id == id }
        val updatedVersions = _codeVersions.value.filterNot { it.savedCodeId == id }
        _savedCodes.value = updated
        _codeVersions.value = updatedVersions
        localCodeStore?.saveAllCodes(updated)
        localCodeStore?.saveAllVersions(updatedVersions)
        viewModelScope.launch {
            repository.deleteDocument("code_$id")
        }
        _toastMessage.value = "Saved code deleted"
    }

    fun restoreCodeVersion(item: SavedCodeItem, version: CodeVersionEntry) {
        val now = System.currentTimeMillis()
        val nextNum = item.currentVersionNumber + 1
        // Backup current state before restoring old version so no work is ever lost
        val backup = CodeVersionEntry(
            savedCodeId = item.id,
            versionNumber = nextNum,
            code = item.code,
            note = "Backup before restoring v${version.versionNumber}",
            createdEpochMs = now,
            outputSnapshot = item.latestOutput
        )
        val updatedVersions = listOf(backup) + _codeVersions.value
        _codeVersions.value = updatedVersions
        localCodeStore?.saveAllVersions(updatedVersions)

        val restored = item.copy(
            code = version.code,
            updatedEpochMs = now,
            currentVersionNumber = nextNum,
            isOfflinePending = true
        )
        val updatedCodes = (_savedCodes.value.filterNot { it.id == item.id } + restored).sortedByDescending { it.updatedEpochMs }
        _savedCodes.value = updatedCodes
        localCodeStore?.saveAllCodes(updatedCodes)
        _toastMessage.value = "Restored v${version.versionNumber} (previous code backed up as v$nextNum)"
    }

    fun resolveCodeSyncConflict(item: SavedCodeItem, choice: String) {
        val now = System.currentTimeMillis()
        when (choice) {
            "USE_CLOUD" -> if (item.cloudCodeSnapshot.isNotBlank()) {
                val backup = CodeVersionEntry(
                    savedCodeId = item.id,
                    versionNumber = item.currentVersionNumber + 1,
                    code = item.code,
                    note = "Local copy backup before using cloud",
                    createdEpochMs = now
                )
                val nextVersions = listOf(backup) + _codeVersions.value
                _codeVersions.value = nextVersions
                localCodeStore?.saveAllVersions(nextVersions)
                val updated = _savedCodes.value.map {
                    if (it.id == item.id) it.copy(
                        code = item.cloudCodeSnapshot,
                        syncConflict = false,
                        isOfflinePending = false,
                        lastSyncedCloudMs = item.cloudUpdatedEpochMs,
                        currentVersionNumber = item.currentVersionNumber + 1
                    ) else it
                }
                _savedCodes.value = updated
                localCodeStore?.saveAllCodes(updated)
                _toastMessage.value = "Updated from cloud (local copy saved to Version History)"
            }
            "SAVE_NEW_VERSION" -> {
                savePracticeCode(
                    title = "${item.title} (Local Copy)",
                    folderName = item.folderName,
                    languageId = item.languageId,
                    code = item.code,
                    output = item.latestOutput,
                    error = item.latestError,
                    testPassedCount = item.testPassedCount,
                    testTotalCount = item.testTotalCount,
                    status = item.status,
                    linkedQuestionId = item.linkedQuestionId,
                    linkedLessonTitle = item.linkedLessonTitle,
                    asNewVersion = true,
                    note = "Save As copy"
                )
                val updated = _savedCodes.value.map {
                    if (it.id == item.id && item.cloudCodeSnapshot.isNotBlank()) {
                        it.copy(code = item.cloudCodeSnapshot, syncConflict = false, isOfflinePending = false, lastSyncedCloudMs = item.cloudUpdatedEpochMs)
                    } else it
                }
                _savedCodes.value = updated
                localCodeStore?.saveAllCodes(updated)
                _toastMessage.value = "Both versions preserved safely"
            }
            else -> { // KEEP_LOCAL
                val resolved = item.copy(syncConflict = false, isOfflinePending = true, updatedEpochMs = now)
                val updated = _savedCodes.value.map { if (it.id == item.id) resolved else it }
                _savedCodes.value = updated
                localCodeStore?.saveAllCodes(updated)
                _toastMessage.value = "Kept local copy and queued sync"
            }
        }
    }

    fun recordCodingAttempt(exercise: CodingExercise, passed: Boolean, testsPassed: Int) {
        val cur = _codingProgress.value
        val updated = cur.copy(
            attemptedCount = cur.attemptedCount + 1,
            solvedCount = if (passed && exercise.topic !in cur.completedTopics) cur.solvedCount + 1 else cur.solvedCount,
            passedCount = cur.passedCount + if (passed) 1 else 0,
            failedCount = cur.failedCount + if (!passed) 1 else 0,
            testsPassedTotal = cur.testsPassedTotal + testsPassed,
            languagesUsed = (cur.languagesUsed + exercise.languageId).distinct(),
            completedTopics = if (passed) (cur.completedTopics + exercise.topic).distinct() else cur.completedTopics,
            weakTopics = if (passed) cur.weakTopics - exercise.topic else (cur.weakTopics + exercise.topic).distinct()
        )
        _codingProgress.value = updated
        localCodeStore?.saveProgress(updated)
        viewModelScope.launch {
            repository.saveDocument(
                StudioDocument(
                    id = "coding_progress_summary",
                    docType = CodingDocTypes.CODING_PROGRESS,
                    title = "Coding Progress Summary",
                    content = updated.toJson().toString()
                )
            )
        }
    }

    fun requestCodingFeedback(exercise: CodingExercise, userCode: String, stdout: String, stderr: String) {
        viewModelScope.launch {
            _codeFeedbackLoading.value = true
            _codeFeedbackText.value = ""
            try {
                val sys = """
                    You are a patient, expert programming teacher for NEXTRA SKILL by NEXTRA AI.
                    Review the student's code clearly in professional English:
                    1. State what is working well.
                    2. Identify exact line-level bugs or logic issues (if any).
                    3. Give ONE clear hint toward fixing it.
                    4. Only include a corrected fenced code block (```${exercise.languageId} ... ```) so the user can review and choose whether to apply it.
                """.trimIndent()
                val prompt = """
                    Exercise: ${exercise.title}
                    Prompt: ${exercise.prompt}
                    Language: ${exercise.languageId}
                    Output: ${stdout.ifBlank { "(none)" }}
                    Error: ${stderr.ifBlank { "(none)" }}
                    Student Code:
                    ```${exercise.languageId}
                    ${userCode.take(4000)}
                    ```
                """.trimIndent()
                val reply = aiEngine.streamSinglePrompt(
                    feature = "CODING_FEEDBACK",
                    systemInstruction = sys,
                    prompt = prompt,
                    preferFast = true,
                    onPartial = { _codeFeedbackText.value = it }
                )
                _codeFeedbackText.value = reply
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _codeFeedbackText.value = FirebaseConnectionManager.formatUserFriendlyError("AI Teacher Feedback", e)
            } finally {
                _codeFeedbackLoading.value = false
            }
        }
    }

    fun exportSavedCodesBackupJson(): String {
        return localCodeStore?.exportFullBackupJson() ?: "{}"
    }

    fun refreshConnectionHealth() {
        viewModelScope.launch {
            _diagnosticsState.value = AiTaskState.Loading
            FirebaseConnectionManager.runFullHealthCheck(
                aiPing = { aiEngine.quickDiagnoseAi() },
                firestorePing = {
                    val count = documents.value.size
                    Result.success("Connected ($count cloud records loaded)")
                }
            )
            val snap = FirebaseConnectionManager.state.value
            if (snap.aiLogicStatus == com.example.core.ConnectionStatus.VALID) {
                _diagnosticsState.value = AiTaskState.Success(snap.lastMessage)
            } else {
                _diagnosticsState.value = AiTaskState.Error(snap.aiLogicMessage.ifBlank { snap.lastMessage })
            }
        }
    }

    fun deleteAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess {
                    _toastMessage.value = "Cloud data deleted"
                    onDone()
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }
}
