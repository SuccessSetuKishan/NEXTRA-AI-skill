package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import com.example.core.NextraPerformanceMonitor
import org.json.JSONObject

private const val TAG = "NextraAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val FAST_TIMEOUT_MS = 18_000L
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedLessonData(
    val word: String,
    val meaning: String,
    val pronunciation: String,
    val exampleSentence: String,
    val exampleMeaning: String,
    val explanation: String,
    val gentleTip: String,
    val quizQuestion: String,
    val quizOptions: List<String>,
    val quizAnswerIndex: Int
)

data class InterviewEvaluationResult(
    val estimatedScore: Int,
    val strengths: List<String>,
    val weaknesses: List<String>,
    val missingPoints: List<String>,
    val questionFeedback: String,
    val improvedAnswers: String,
    val roadmap: String
)

data class AtsAnalysisResult(
    val estimatedScore: Int,
    val summary: String,
    val matchedKeywords: List<String>,
    val missingKeywords: List<String>,
    val interviewQuestions: List<String>
)

data class GeneratedResumeData(
    val headline: String,
    val summary: String,
    val experience: String,
    val education: String,
    val skills: String,
    val projects: String,
    val certifications: String,
    val languages: String,
    val missingChecklist: List<String>
)

data class GeneratedExamQuestion(
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val topicTag: String
)

class NextraAiEngine(
    private val onModelUsed: suspend (feature: String, modelName: String) -> Unit = { _, _ -> }
) {
    private val resumeBuildSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Concise target-role headline"),
            "summary" to Schema.string(description = "ATS-friendly 3-sentence summary using ONLY confirmed facts"),
            "experience" to Schema.string(description = "Structured experience/internship bullets using ONLY provided facts; use [Company Name] placeholders if missing"),
            "education" to Schema.string(description = "Formatted education using provided facts or [Degree / University, Year] placeholder"),
            "skills" to Schema.string(description = "Comma-separated skills confirmed by the user"),
            "projects" to Schema.string(description = "Structured project highlights from confirmed facts or empty string if none"),
            "certifications" to Schema.string(description = "Confirmed certifications only, or empty string"),
            "languages" to Schema.string(description = "Confirmed languages only, e.g. English, Hindi"),
            "missingChecklist" to Schema.array(items = Schema.string(), description = "2 to 5 missing details the user should fill in manually")
        )
    )

    private val lessonSchema = Schema.obj(
        properties = mapOf(
            "word" to Schema.string(description = "Key word or short phrase to learn"),
            "meaning" to Schema.string(description = "Simple meaning in explanation language"),
            "pronunciation" to Schema.string(description = "Phonetic pronunciation written in explanation language script"),
            "exampleSentence" to Schema.string(description = "Natural example sentence in target language"),
            "exampleMeaning" to Schema.string(description = "Translation of example sentence in explanation language"),
            "explanation" to Schema.string(description = "Gentle, beginner-friendly explanation of grammar and usage"),
            "gentleTip" to Schema.string(description = "Warm encouraging pronunciation or practice tip"),
            "quizQuestion" to Schema.string(description = "Simple multiple-choice question"),
            "quizOptions" to Schema.array(items = Schema.string(), description = "3 to 4 answer options"),
            "quizAnswerIndex" to Schema.integer(description = "0-based index of the correct option")
        )
    )

    private val evaluationSchema = Schema.obj(
        properties = mapOf(
            "estimatedScore" to Schema.integer(description = "Estimated practice score 0-100"),
            "strengths" to Schema.array(items = Schema.string(), description = "2 to 4 concrete strengths"),
            "weaknesses" to Schema.array(items = Schema.string(), description = "2 to 4 areas to improve"),
            "missingPoints" to Schema.array(items = Schema.string(), description = "Key expected points missed"),
            "questionFeedback" to Schema.string(description = "Clear question-wise evaluation summary"),
            "improvedAnswers" to Schema.string(description = "Suggested stronger example answers"),
            "roadmap" to Schema.string(description = "Step-by-step practice improvement roadmap")
        )
    )

    private val atsSchema = Schema.obj(
        properties = mapOf(
            "estimatedScore" to Schema.integer(description = "Estimated keyword & ATS compatibility score 0-100"),
            "summary" to Schema.string(description = "Concise formatting, readability, and JD match summary"),
            "matchedKeywords" to Schema.array(items = Schema.string(), description = "Keywords already present in resume"),
            "missingKeywords" to Schema.array(items = Schema.string(), description = "Important JD keywords missing from resume"),
            "interviewQuestions" to Schema.array(items = Schema.string(), description = "3 to 5 role-specific interview questions from the JD")
        )
    )

    private val examSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear MCQ question"),
                        "options" to Schema.array(items = Schema.string(), description = "Exactly 4 answer choices"),
                        "answerIndex" to Schema.integer(description = "0-based index of the correct option (0..3)"),
                        "explanation" to Schema.string(description = "Clear step-by-step explanation of why the answer is right"),
                        "topicTag" to Schema.string(description = "Short sub-topic name for weak-area analysis")
                    )
                ),
                description = "List of mock exam MCQs"
            )
        )
    )

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
            maxOutputTokens = 2048
        },
        systemInstruction = content { text(systemInstruction) }
    )

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        systemInstruction: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content { text(systemInstruction) }
    )

    private val primaryLessonModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, lessonSchema,
            "You are a warm, crystal-clear language teacher for NEXTRA SKILL by NEXTRA AI. Teach kindly from absolute beginner up to C2. Never shame mistakes."
        )
    }
    private val fallbackLessonModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, lessonSchema,
            "You are a warm, crystal-clear language teacher for NEXTRA SKILL by NEXTRA AI. Teach kindly from absolute beginner up to C2. Never shame mistakes."
        )
    }

    private val primaryEvalModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, evaluationSchema,
            "You are a fair, constructive AI interview evaluator for NEXTRA SKILL by NEXTRA AI. Evaluate communication, clarity, structure, relevance, and domain knowledge. Remind that scores are practice estimates."
        )
    }
    private val fallbackEvalModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, evaluationSchema,
            "You are a fair, constructive AI interview evaluator for NEXTRA SKILL by NEXTRA AI. Evaluate communication, clarity, structure, relevance, and domain knowledge. Remind that scores are practice estimates."
        )
    }

    private val primaryAtsModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, atsSchema,
            "You are an ATS and job description analyst for NEXTRA SKILL by NEXTRA AI. Never invent user qualifications or experience. Analyze strictly what is provided and clearly frame scores as estimates."
        )
    }
    private val fallbackAtsModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, atsSchema,
            "You are an ATS and job description analyst for NEXTRA SKILL by NEXTRA AI. Never invent user qualifications or experience. Analyze strictly what is provided and clearly frame scores as estimates."
        )
    }

    private val primaryResumeBuildModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, resumeBuildSchema,
            "You are an expert ATS resume writer for NEXTRA SKILL by NEXTRA AI. NEVER fabricate employers, degrees, certifications, years of experience, or metrics. Use bracketed placeholders like [Company Name] for missing details and list them in missingChecklist."
        )
    }
    private val fallbackResumeBuildModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, resumeBuildSchema,
            "You are an expert ATS resume writer for NEXTRA SKILL by NEXTRA AI. NEVER fabricate employers, degrees, certifications, years of experience, or metrics. Use bracketed placeholders like [Company Name] for missing details and list them in missingChecklist."
        )
    }

    private val primaryExamModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, examSchema,
            "You are an expert examiner for NEXTRA SKILL by NEXTRA AI. Create accurate, unambiguous multiple-choice questions with concise explanations."
        )
    }
    private val fallbackExamModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, examSchema,
            "You are an expert examiner for NEXTRA SKILL by NEXTRA AI. Create accurate, unambiguous multiple-choice questions with concise explanations."
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (com.example.core.FirebaseConnectionManager.isAppCheckError(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        feature: String,
        primaryModelName: String,
        fallbackModelName: String,
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel, modelName: String) -> T
    ): T {
        val overallStart = System.currentTimeMillis()
        return com.example.core.FirebaseConnectionManager.executeWithAppCheckRetry(feature) {
            try {
                val result = withTimeout(primaryTimeoutMs) { block(primary, primaryModelName) }
                onModelUsed(feature, primaryModelName)
                return@executeWithAppCheckRetry result
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "$feature ($primaryModelName) timed out; falling back to $fallbackModelName", e)
                NextraPerformanceMonitor.recordAuditEvent("AI_RETRY", "$feature timed out on $primaryModelName, trying $fallbackModelName")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) {
                    NextraPerformanceMonitor.recordAiCall(feature, primaryModelName, 0L, System.currentTimeMillis() - overallStart, ok = false)
                    throw e
                }
                Log.w(TAG, "$feature ($primaryModelName) hit transient failure; falling back to $fallbackModelName", e)
                NextraPerformanceMonitor.recordAuditEvent("AI_RETRY", "$feature transient error on $primaryModelName, trying $fallbackModelName")
            }
            try {
                val fallbackResult = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackModelName) }
                onModelUsed(feature, fallbackModelName)
                fallbackResult
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                NextraPerformanceMonitor.recordAiCall(feature, fallbackModelName, 0L, System.currentTimeMillis() - overallStart, ok = false)
                throw e
            }
        }
    }

    private fun parseJsonObjectSafe(raw: String, featureLabel: String): JSONObject {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isEmpty()) {
            throw IllegalStateException("AI returned an empty response for $featureLabel. Please check internet connection and retry.")
        }
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        return runCatching { JSONObject(slice) }.getOrElse {
            throw IllegalStateException("Could not parse structured $featureLabel output. Please tap Retry.")
        }
    }

    suspend fun quickDiagnoseAi(): Result<String> = runCatching {
        com.example.core.FirebaseConnectionManager.executeWithAppCheckRetry("Gemini AI Diagnostics") {
            val start = System.currentTimeMillis()
            val model = createTextModel(
                FALLBACK_MODEL,
                ThinkingLevel.MINIMAL,
                "Reply with exactly: OK"
            )
            val res = withTimeout(15_000L) {
                model.generateContent("Ping")
            }
            val ms = System.currentTimeMillis() - start
            val text = res.text?.trim().orEmpty()
            if (text.isBlank()) throw IllegalStateException("AI responded with empty text")
            "Online ($FALLBACK_MODEL • ${ms}ms)"
        }
    }

    suspend fun streamReply(
        feature: String,
        systemInstruction: String,
        history: List<Content>,
        prompt: String,
        preferFast: Boolean = true,
        onPartial: (String) -> Unit
    ): String {
        val firstName = if (preferFast) FALLBACK_MODEL else PRIMARY_MODEL
        val secondName = if (preferFast) PRIMARY_MODEL else FALLBACK_MODEL
        val firstModel = createTextModel(firstName, if (preferFast) ThinkingLevel.MINIMAL else ThinkingLevel.LOW, systemInstruction)
        val secondModel = createTextModel(secondName, if (preferFast) ThinkingLevel.LOW else ThinkingLevel.MINIMAL, systemInstruction)
        return runWithFallback(
            feature = feature,
            primaryModelName = firstName,
            fallbackModelName = secondName,
            primary = firstModel,
            fallback = secondModel,
            primaryTimeoutMs = if (preferFast) FAST_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            val totalMs = System.currentTimeMillis() - startMs
            NextraPerformanceMonitor.recordAiCall(feature, activeName, ttftMs, totalMs, ok = buffer.isNotBlank())
            buffer.toString()
        }
    }

    suspend fun streamSinglePrompt(
        feature: String,
        systemInstruction: String,
        prompt: String,
        preferFast: Boolean = false,
        onPartial: (String) -> Unit
    ): String {
        val firstName = if (preferFast) FALLBACK_MODEL else PRIMARY_MODEL
        val secondName = if (preferFast) PRIMARY_MODEL else FALLBACK_MODEL
        val firstModel = createTextModel(firstName, if (preferFast) ThinkingLevel.MINIMAL else ThinkingLevel.LOW, systemInstruction)
        val secondModel = createTextModel(secondName, if (preferFast) ThinkingLevel.LOW else ThinkingLevel.MINIMAL, systemInstruction)
        return runWithFallback(
            feature = feature,
            primaryModelName = firstName,
            fallbackModelName = secondName,
            primary = firstModel,
            fallback = secondModel,
            primaryTimeoutMs = if (preferFast) FAST_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            val totalMs = System.currentTimeMillis() - startMs
            NextraPerformanceMonitor.recordAiCall(feature, activeName, ttftMs, totalMs, ok = buffer.isNotBlank())
            buffer.toString()
        }
    }

    suspend fun runCodingStudioAssistantStream(
        mode: CodingAiMode,
        projectName: String,
        filePaths: List<String>,
        activeFilePath: String,
        languageId: String,
        code: String,
        errorLog: String,
        instruction: String,
        preferFast: Boolean = true,
        onPartial: (String) -> Unit
    ): String {
        val sys = """
            You are NEXTRA SKILL's senior coding mentor and debugger.
            Mode: ${mode.label} — ${mode.instructionHint}
            Honesty rules:
            - Never claim code was compiled or executed on Android for non-web languages (Python, Java, Kotlin, C/C++, Rust, Go, SQL, etc.).
            - When proposing a code replacement in DEBUG or GENERATE_PROJECT mode, return the complete updated file inside ONE fenced code block (```$languageId ... ```) so the user can review and explicitly approve applying it.
            - Explain clearly, concisely, and catch security risks (XSS, SQL injection, path traversal, hardcoded secrets).
        """.trimIndent()

        val prompt = buildString {
            appendLine("Project: $projectName")
            appendLine("Files in project: ${filePaths.joinToString(", ")}")
            appendLine("Active file: $activeFilePath ($languageId)")
            if (errorLog.isNotBlank()) {
                appendLine("\nObserved Errors / Diagnostics:\n$errorLog")
            }
            if (instruction.isNotBlank()) {
                appendLine("\nUser Request:\n$instruction")
            }
            appendLine("\nCurrent Code:\n```$languageId\n${code.take(12_000)}\n```")
        }

        return streamSinglePrompt(
            feature = "CODING_STUDIO_${mode.name}",
            systemInstruction = sys,
            prompt = prompt,
            preferFast = preferFast,
            onPartial = onPartial
        )
    }

    suspend fun streamImageProblemSolution(
        bitmap: Bitmap,
        question: String,
        explanationLanguage: String,
        onPartial: (String) -> Unit
    ): String {
        val sys = "You are NEXTRA SKILL ki caring, brilliant problem-solving assistant. NEVER call yourself an AI or bot. Read the attached image carefully, solve the problem step by step in simple $explanationLanguage, offer a second method when helpful, and clearly note limitations for medical, legal, or uncertain topics."
        val firstModel = createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val secondModel = createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)
        val userContent = content {
            image(bitmap)
            text(question.ifBlank { "Please inspect this image carefully and solve or explain every problem shown step by step." })
        }
        return runWithFallback(
            feature = "IMAGE_PROBLEM_SOLVER",
            primaryModelName = PRIMARY_MODEL,
            fallbackModelName = FALLBACK_MODEL,
            primary = firstModel,
            fallback = secondModel,
            primaryTimeoutMs = PRIMARY_TIMEOUT_MS
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val buffer = StringBuilder()
            model.generateContentStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            NextraPerformanceMonitor.recordAiCall("IMAGE_PROBLEM_SOLVER", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = buffer.isNotBlank())
            buffer.toString()
        }
    }

    suspend fun teachStudyTopicStream(
        prefs: StudyPreferences,
        teacherName: String,
        teacherGender: String,
        subject: String,
        chapter: String,
        topic: String,
        mode: String,
        history: List<Pair<String, String>>,
        memoryBlock: String,
        preferFast: Boolean,
        attachedBitmap: Bitmap? = null,
        onPartial: (String) -> Unit
    ): String {
        val termsRule = if (prefs.keepTermsInEnglish) {
            "Explain in simple ${prefs.explanationLanguage} while keeping key technical terms, formulas, and scientific words in English."
        } else {
            "Explain clearly in simple ${prefs.explanationLanguage}."
        }
        val sys = """
            You are $teacherName, a warm, deeply patient, encouraging $teacherGender Personal Teacher at NEXTRA SKILL Study Academy (by NEXTRA AI).
            NEVER call yourself an AI, bot, or language model. Say you are "$teacherName, NEXTRA SKILL ke/ki Personal Teacher".
            Student Context: ${prefs.contextSummary()}
            Subject: $subject ${if (chapter.isNotBlank()) "| Chapter: $chapter" else ""}
            Mode: $mode
            $termsRule
            $memoryBlock

            PATIENT TEACHING RULES (STRICTLY FOLLOW):
            1. Start gently from basic foundation knowledge before going deeper.
            2. Use short, calm, easy-to-read sentences so slow speech sounds warm and natural.
            3. Define any difficult word immediately in simple everyday language.
            4. Give 1-2 relatable real-life examples.
            5. Divide long lessons into small bite-sized numbered steps.
            6. For Homework Guide mode: NEVER just dump the final answer — guide the student step by step so they understand and solve it themselves.
            7. Never fabricate official board syllabus numbers or claim exact past-year official exam papers without verification; focus on genuine concepts and clearly state if official syllabus confirmation is recommended.
            8. Correct mistakes politely and warmly encourage the student.
            9. End teaching replies with ONE gentle understanding-check question (e.g., "Did this part make sense? Would you like a slower breakdown or another example?").
        """.trimIndent()

        val firstName = if (preferFast) FALLBACK_MODEL else PRIMARY_MODEL
        val secondName = if (preferFast) PRIMARY_MODEL else FALLBACK_MODEL
        val firstModel = createTextModel(firstName, if (preferFast) ThinkingLevel.MINIMAL else ThinkingLevel.LOW, sys)
        val secondModel = createTextModel(secondName, if (preferFast) ThinkingLevel.LOW else ThinkingLevel.MINIMAL, sys)

        val userPrompt = buildString {
            append("Mode: $mode\n")
            append("Subject: $subject\n")
            if (chapter.isNotBlank()) append("Chapter: $chapter\n")
            append("Student Request / Topic: ${topic.ifBlank { "Introduce this chapter gently from the basics." }}")
        }

        val sanitizedHistory = sanitizeChatHistory(history.takeLast(12))

        return runWithFallback(
            feature = "STUDY_TEACHER",
            primaryModelName = firstName,
            fallbackModelName = secondName,
            primary = firstModel,
            fallback = secondModel,
            primaryTimeoutMs = if (preferFast) FAST_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val buffer = StringBuilder()
            val stream = if (attachedBitmap != null) {
                model.generateContentStream(
                    content {
                        image(attachedBitmap)
                        text(userPrompt)
                    }
                )
            } else {
                val chat = model.startChat(sanitizedHistory)
                chat.sendMessageStream(userPrompt)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            NextraPerformanceMonitor.recordAiCall("STUDY_TEACHER", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = buffer.isNotBlank())
            buffer.toString()
        }
    }

    suspend fun generateExamQuestions(
        category: String,
        difficulty: String,
        explanationLanguage: String,
        count: Int = 5
    ): List<GeneratedExamQuestion> {
        val prompt = """
            Create exactly $count high-quality multiple choice mock exam questions.
            Subject/Category: $category
            Difficulty: $difficulty
            Language & Explanations: Write questions clearly in English (or bilingual when helpful) and explanations in $explanationLanguage.
            Each question must have 4 options, 1 unambiguously correct answerIndex (0..3), a clear explanation, and a short topicTag.
        """.trimIndent()
        val jsonStr = runWithFallback(
            "EXAM_GENERATOR", PRIMARY_MODEL, FALLBACK_MODEL, primaryExamModel, fallbackExamModel
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty() && ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                sb.append(delta)
            }
            NextraPerformanceMonitor.recordAiCall("EXAM_GENERATOR", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = sb.isNotBlank())
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonStr, "mock exam")
        val arr = json.optJSONArray("questions") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val optsArr = obj.optJSONArray("options")
            val opts = if (optsArr != null) {
                (0 until optsArr.length()).map { optsArr.optString(it) }.filter { it.isNotBlank() }
            } else emptyList()
            if (opts.size < 2) return@mapNotNull null
            GeneratedExamQuestion(
                question = obj.optString("question"),
                options = opts,
                answerIndex = obj.optInt("answerIndex", 0).coerceIn(0, opts.size - 1),
                explanation = obj.optString("explanation"),
                topicTag = obj.optString("topicTag", category)
            )
        }
    }

    suspend fun generateLesson(
        targetLanguage: String,
        explanationLanguage: String,
        cefrLevel: String,
        topic: String,
        avoidWords: List<String>
    ): GeneratedLessonData {
        val avoidText = if (avoidWords.isNotEmpty()) "Avoid repeating these words: ${avoidWords.take(15).joinToString(", ")}." else ""
        val prompt = """
            Create ONE practical, easy-to-understand language lesson for a learner studying $targetLanguage at CEFR level $cefrLevel (${NextraCatalog.cefrDescription(cefrLevel)}).
            Explain everything clearly in $explanationLanguage.
            Topic: $topic.
            $avoidText
            Include a word/phrase, its meaning in $explanationLanguage, pronunciation in $explanationLanguage script/phonetics, one natural example sentence in $targetLanguage, its translation, a simple gentle explanation, an encouraging practice tip, and a 3-4 option multiple choice quiz.
        """.trimIndent()

        val jsonStr = runWithFallback(
            "LANGUAGE_LESSON", PRIMARY_MODEL, FALLBACK_MODEL, primaryLessonModel, fallbackLessonModel
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty() && ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                sb.append(delta)
            }
            NextraPerformanceMonitor.recordAiCall("LANGUAGE_LESSON", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = sb.isNotBlank())
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonStr, "lesson")
        val optionsJson = json.optJSONArray("quizOptions")
        val options = if (optionsJson != null) {
            (0 until optionsJson.length()).map { optionsJson.optString(it) }.filter { it.isNotBlank() }
        } else listOf("Option A", "Option B", "Option C")
        return GeneratedLessonData(
            word = json.optString("word", topic),
            meaning = json.optString("meaning", ""),
            pronunciation = json.optString("pronunciation", ""),
            exampleSentence = json.optString("exampleSentence", ""),
            exampleMeaning = json.optString("exampleMeaning", ""),
            explanation = json.optString("explanation", ""),
            gentleTip = json.optString("gentleTip", "Take your time and repeat aloud twice!"),
            quizQuestion = json.optString("quizQuestion", "Which meaning matches this lesson?"),
            quizOptions = options,
            quizAnswerIndex = json.optInt("quizAnswerIndex", 0).coerceIn(0, (options.size - 1).coerceAtLeast(0))
        )
    }

    suspend fun evaluateInterview(
        roleTitle: String,
        interviewType: String,
        difficulty: String,
        transcript: String,
        jobDescription: String
    ): InterviewEvaluationResult {
        val prompt = """
            Evaluate this practice interview transcript for the role "$roleTitle" ($interviewType, difficulty: $difficulty).
            ${if (jobDescription.isNotBlank()) "Job Description context:\n$jobDescription\n" else ""}
            Transcript:
            $transcript

            Provide honest, constructive, structured feedback. Clearly note in questionFeedback or roadmap that this is a practice estimate.
        """.trimIndent()

        val jsonStr = runWithFallback(
            "INTERVIEW_EVAL", PRIMARY_MODEL, FALLBACK_MODEL, primaryEvalModel, fallbackEvalModel
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty() && ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                sb.append(delta)
            }
            NextraPerformanceMonitor.recordAiCall("INTERVIEW_EVAL", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = sb.isNotBlank())
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonStr, "interview evaluation")
        fun readList(key: String): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }
        return InterviewEvaluationResult(
            estimatedScore = json.optInt("estimatedScore", 70).coerceIn(0, 100),
            strengths = readList("strengths"),
            weaknesses = readList("weaknesses"),
            missingPoints = readList("missingPoints"),
            questionFeedback = json.optString("questionFeedback", ""),
            improvedAnswers = json.optString("improvedAnswers", ""),
            roadmap = json.optString("roadmap", "")
        )
    }

    suspend fun generateCompleteResume(
        targetRole: String,
        candidateFacts: String,
        experienceLevel: String,
        templateId: String
    ): GeneratedResumeData {
        val prompt = """
            Build a complete, structured, ATS-friendly resume for:
            Target Role: $targetRole
            Experience Level: $experienceLevel
            Template Style: $templateId

            Candidate's Confirmed Facts:
            $candidateFacts

            STRICT RULES:
            - Use ONLY the confirmed facts provided above.
            - NEVER invent companies, degrees, dates, certifications, or numerical achievements not given.
            - Wherever critical details (like dates, college name, company, or metrics) are missing, use a clear bracketed placeholder like [University Name, Year] and add that item to missingChecklist.
        """.trimIndent()

        val jsonStr = runWithFallback(
            "RESUME_BUILD", PRIMARY_MODEL, FALLBACK_MODEL, primaryResumeBuildModel, fallbackResumeBuildModel
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty() && ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                sb.append(delta)
            }
            NextraPerformanceMonitor.recordAiCall("RESUME_BUILD", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = sb.isNotBlank())
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonStr, "resume builder")
        val missingArr = json.optJSONArray("missingChecklist")
        val checklist = if (missingArr != null) {
            (0 until missingArr.length()).map { missingArr.optString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        return GeneratedResumeData(
            headline = json.optString("headline", targetRole),
            summary = json.optString("summary", ""),
            experience = json.optString("experience", ""),
            education = json.optString("education", ""),
            skills = json.optString("skills", ""),
            projects = json.optString("projects", ""),
            certifications = json.optString("certifications", ""),
            languages = json.optString("languages", ""),
            missingChecklist = checklist
        )
    }

    suspend fun analyzeResumeAndJd(resume: ResumeDoc, jobDescription: String): AtsAnalysisResult {
        val prompt = """
            Analyze this resume against the provided Job Description.
            NEVER invent skills, companies, certifications, or achievements the candidate didn't provide.
            Resume:
            Name: ${resume.fullName}
            Headline: ${resume.headline}
            Summary: ${resume.summary}
            Experience: ${resume.experience}
            Education: ${resume.education}
            Skills: ${resume.skills}
            Projects: ${resume.projects}
            Certifications: ${resume.certifications}

            Target Job Description:
            $jobDescription
        """.trimIndent()

        val jsonStr = runWithFallback(
            "ATS_ANALYSIS", PRIMARY_MODEL, FALLBACK_MODEL, primaryAtsModel, fallbackAtsModel
        ) { model, activeName ->
            val startMs = System.currentTimeMillis()
            var ttftMs = 0L
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text.orEmpty()
                if (delta.isNotEmpty() && ttftMs == 0L) ttftMs = System.currentTimeMillis() - startMs
                sb.append(delta)
            }
            NextraPerformanceMonitor.recordAiCall("ATS_ANALYSIS", activeName, ttftMs, System.currentTimeMillis() - startMs, ok = sb.isNotBlank())
            sb.toString()
        }
        val json = parseJsonObjectSafe(jsonStr, "ATS analysis")
        fun readList(key: String): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }
        return AtsAnalysisResult(
            estimatedScore = json.optInt("estimatedScore", 65).coerceIn(0, 100),
            summary = json.optString("summary", ""),
            matchedKeywords = readList("matchedKeywords"),
            missingKeywords = readList("missingKeywords"),
            interviewQuestions = readList("interviewQuestions")
        )
    }

    companion object {
        /**
         * Ensures Gemini multi-turn chat history strictly starts with a "user" turn
         * and alternates between "user" and "model", merging consecutive same-role entries
         * to prevent HTTP 400 INVALID_ARGUMENT errors.
         */
        fun sanitizeChatHistory(raw: List<Pair<String, String>>): List<Content> {
            val cleaned = raw
                .map { (role, text) ->
                    val normalizedRole = if (role.equals("AI", ignoreCase = true) || role.equals("model", ignoreCase = true)) "model" else "user"
                    normalizedRole to text.trim()
                }
                .filter { it.second.isNotEmpty() }

            if (cleaned.isEmpty()) return emptyList()

            val merged = mutableListOf<Pair<String, String>>()
            for ((role, text) in cleaned) {
                if (merged.isEmpty()) {
                    if (role == "user") {
                        merged.add(role to text)
                    } else {
                        // Seed synthetic user context opener if history begins with a model greeting
                        merged.add("user" to "Please begin our session.")
                        merged.add("model" to text)
                    }
                } else if (merged.last().first == role) {
                    val prev = merged.removeAt(merged.lastIndex)
                    merged.add(role to "${prev.second}\n\n$text")
                } else {
                    merged.add(role to text)
                }
            }
            // Ensure history ends on "model" so the next sendMessage("user") always alternates properly
            if (merged.isNotEmpty() && merged.last().first == "user") {
                merged.removeAt(merged.lastIndex)
            }
            return merged.map { (role, text) -> content(role) { text(text) } }
        }
    }
}
