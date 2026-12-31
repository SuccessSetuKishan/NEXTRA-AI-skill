package com.example

import com.example.core.NextraPerformanceMonitor
import com.example.core.voice.SentenceStreamBuffer
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceCatalog
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoiceSettings
import com.example.core.voice.VoiceSpeedHelper
import com.example.data.NextraAiEngine
import com.example.data.NextraCatalog
import com.example.data.StudyAnalyticsHelper
import com.example.data.StudyCatalog
import com.example.data.StudyNoteRecord
import com.example.data.StudySessionRecord
import com.example.data.StudyTestResultRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextraCoreLogicTest {

    @Test
    fun sentenceStreamBuffer_splitsEnglishSentencesIncrementally() {
        val buf = SentenceStreamBuffer()
        assertTrue(buf.pushCumulative("Hello there").isEmpty())
        val first = buf.pushCumulative("Hello there! How are ")
        assertEquals(listOf("Hello there!"), first)

        val second = buf.pushCumulative("Hello there! How are you today? I am ready")
        assertEquals(listOf("How are you today?"), second)

        val tail = buf.flush()
        assertEquals("I am ready", tail)
        assertNull(buf.flush())
    }

    @Test
    fun sentenceStreamBuffer_handlesHindiDandaAndDecimals() {
        val buf = SentenceStreamBuffer()
        val out = buf.pushCumulative("नमस्ते दोस्त। आज हम Gemini 3.5 सीखेंगे। अगले भाग में ")
        assertEquals(listOf("नमस्ते दोस्त।", "आज हम Gemini 3.5 सीखेंगे।"), out)
        assertEquals("अगले भाग में", buf.flush())
    }

    @Test
    fun sentenceStreamBuffer_doesNotSplitAbbreviations() {
        val buf = SentenceStreamBuffer()
        assertTrue(buf.pushCumulative("Dr. Sharma said hi").isEmpty())
        val out = buf.pushCumulative("Dr. Sharma said hi. Next sentence ")
        assertEquals(listOf("Dr. Sharma said hi."), out)
        assertEquals("Next sentence", buf.flush())
    }

    @Test
    fun sentenceStreamBuffer_resetsGracefullyWhenFallbackModelRestarts() {
        val buf = SentenceStreamBuffer()
        assertEquals(listOf("First try."), buf.pushCumulative("First try. partial"))
        val retry = buf.pushCumulative("Retry text! ")
        assertEquals(listOf("Retry text!"), retry)
    }

    @Test
    fun performanceMonitor_recordsRealLatenciesAndErrors() {
        NextraPerformanceMonitor.resetForTest()
        NextraPerformanceMonitor.recordAiCall("NATURAL_CHAT", "gemini-3.5-flash-lite", ttftMs = 420, totalMs = 1200, ok = true)
        NextraPerformanceMonitor.recordAiCall("NATURAL_CHAT", "gemini-3.5-flash-lite", ttftMs = 380, totalMs = 1000, ok = true)
        NextraPerformanceMonitor.recordAiCall("INTERVIEW_TURN", "gemini-4-hydrogen", ttftMs = 0, totalMs = 2000, ok = false)
        NextraPerformanceMonitor.recordFirstAudioLatency(650, "Gemini AI Voice", wasFallback = false)
        NextraPerformanceMonitor.recordFirstAudioLatency(900, "On-Device TTS", wasFallback = true)
        NextraPerformanceMonitor.recordAudioFailure("Transient TTS timeout")
        NextraPerformanceMonitor.recordFirestoreError("messages", "Unavailable")

        val snap = NextraPerformanceMonitor.snapshot.value
        assertEquals(3, snap.totalAiCalls)
        assertEquals(400L, snap.avgTtftMs)
        assertEquals(1100L, snap.avgTotalAiMs)
        assertEquals(1, snap.aiErrorCount)
        assertEquals(1, snap.firestoreErrorCount)
        assertEquals(1, snap.audioFailureCount)
        assertEquals(1, snap.audioFallbackCount)
        assertEquals(775L, snap.avgFirstAudioMs)
        assertEquals(3, snap.latencyHistory.size)
        assertTrue(snap.auditEvents.isNotEmpty())
        assertTrue(snap.maxMemoryMb > 0L)
    }

    @Test
    fun sanitizeChatHistory_handlesLeadingModelAndMergesSameRole() {
        val empty = NextraAiEngine.sanitizeChatHistory(emptyList())
        assertTrue(empty.isEmpty())

        val leadingModel = NextraAiEngine.sanitizeChatHistory(
            listOf(
                "AI" to "Welcome!",
                "USER" to "Hi",
                "USER" to "Let's begin",
                "AI" to "Sure!",
                "USER" to "Trailing user turn"
            )
        )
        assertEquals(4, leadingModel.size)
        assertEquals("user", leadingModel[0].role)
        assertEquals("model", leadingModel[1].role)
        assertEquals("user", leadingModel[2].role)
        assertEquals("model", leadingModel[3].role)
    }

    @Test
    fun voiceCatalog_resolvesMaleAndFemaleFallbacks() {
        val male = VoiceCatalog.resolveProfile("unknown_id", emptyList(), VoiceGender.MALE)
        val female = VoiceCatalog.resolveProfile("unknown_id", emptyList(), VoiceGender.FEMALE)
        assertNotNull(male)
        assertNotNull(female)
        assertEquals(VoiceGender.MALE, male.gender)
        assertEquals(VoiceGender.FEMALE, female.gender)
    }

    @Test
    fun sentenceStreamBuffer_cleanForSpeechStripsMarkdown() {
        val raw = "# Heading\n- **Bold** text with `code` and [link](https://example.com) ~~old~~ > quote | col"
        val cleaned = SentenceStreamBuffer.cleanForSpeech(raw)
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("#"))
        assertFalse(cleaned.contains("`"))
        assertFalse(cleaned.contains("https://example.com"))
        assertFalse(cleaned.contains("~~"))
        assertTrue(cleaned.contains("Bold"))
        assertTrue(cleaned.contains("link"))
    }

    @Test
    fun nextraCatalog_includesLiveCallModesAndUniversalSubjects() {
        assertTrue(NextraCatalog.universalSubjects.size >= 12)
        assertTrue(NextraCatalog.universalSubjects.contains("Any Problem (Solution)"))
        assertTrue(NextraCatalog.universalSubjects.contains("Spoken English"))
        assertTrue(NextraCatalog.universalSubjects.contains("Anything I Ask"))
        assertTrue(NextraCatalog.liveCallModes.size >= 5)
        assertTrue(NextraCatalog.liveCallModes.any { it.first == "All-Problem Solver" })
        assertTrue(NextraCatalog.liveCallModes.any { it.first == "Learn Anything" })
        assertTrue(NextraCatalog.defaultCharacters.all { it.systemPrompt.contains("NEXTRA SKILL") })
    }

    @Test
    fun nextraCatalog_supports30IndianLanguagesCodingCareerAndExams() {
        assertTrue(NextraCatalog.supportedLanguages.size >= 40)
        assertTrue(NextraCatalog.supportedLanguages.all { it.capabilityNote.isNotBlank() })
        val santali = NextraCatalog.supportedLanguages.firstOrNull { it.name == "Santali" }
        assertNotNull(santali)
        assertFalse(santali!!.supportsTts)
        assertTrue(NextraCatalog.codingLanguages.size >= 13)
        assertTrue(NextraCatalog.careerFields.size >= 20)
        assertTrue(NextraCatalog.examCategories.size >= 8)
    }

    @Test
    fun voiceSpeedHelper_defaultsToNatural100AndSupportsAllSixPresets() {
        val settings = VoiceSettings()
        assertEquals(1.00f, VoiceSpeedHelper.DEFAULT_SPEED, 0.001f)
        assertEquals(0.95f, VoiceSpeedHelper.DEFAULT_TEACHING_SPEED, 0.001f)
        assertEquals(1.00f, settings.speed, 0.001f)
        assertEquals(0.95f, settings.teachingSpeed, 0.001f)
        assertEquals(listOf(0.50f, 0.75f, 0.85f, 1.00f, 1.25f, 1.50f), VoiceSpeedHelper.presets)
        assertEquals(0.50f, VoiceSpeedHelper.clamp(0.10f), 0.001f)
        assertEquals(1.50f, VoiceSpeedHelper.clamp(2.50f), 0.001f)

        val custom = settings.copy(speed = 1.00f, teachingSpeed = 0.75f)
        assertEquals(0.75f, custom.effectiveSpeedFor(SpeakingStyle.TEACHER), 0.001f)
        assertEquals(1.00f, custom.effectiveSpeedFor(SpeakingStyle.NATURAL), 0.001f)

        val slowTeach = VoiceSpeedHelper.geminiPaceInstruction(0.75f, isTeaching = true)
        val fastChat = VoiceSpeedHelper.geminiPaceInstruction(1.50f, isTeaching = false)
        assertTrue(slowTeach.contains("SLOWLY", ignoreCase = true))
        assertTrue(slowTeach.contains("student", ignoreCase = true))
        assertTrue(fastChat.contains("fast", ignoreCase = true))

        assertTrue(VoiceSpeedHelper.interSentencePauseMs(0.95f, isTeaching = true) > VoiceSpeedHelper.interSentencePauseMs(1.00f, isTeaching = false))
        assertTrue(VoiceSpeedHelper.interSentencePauseMs(0.50f, isTeaching = true) > VoiceSpeedHelper.interSentencePauseMs(1.25f, isTeaching = false))
        assertTrue(VoiceSpeedHelper.geminiPlaybackRateAdjustment(0.50f) in 0.80f..0.95f)
        assertEquals(1.00f, VoiceSpeedHelper.geminiPlaybackRateAdjustment(0.85f), 0.001f)
        assertEquals(1.00f, VoiceSpeedHelper.geminiPlaybackRateAdjustment(1.00f), 0.001f)
    }

    @Test
    fun studyCatalog_coversSchoolCollegeAndCompetitiveExams() {
        assertEquals(12, StudyCatalog.schoolClasses.size)
        assertTrue(StudyCatalog.schoolBoards.size >= 15)
        assertTrue(StudyCatalog.schoolSubjects.size >= 21)
        assertTrue(StudyCatalog.collegeDegrees.size >= 17)
        assertEquals(8, StudyCatalog.semesters.size)
        assertTrue(StudyCatalog.competitiveExams.size >= 14)
        assertTrue(StudyCatalog.teachingModes.size >= 10)
    }

    @Test
    fun studyAnalyticsHelper_capsOrphanedTimersAndComputesRealStreak() {
        val dayMs = 86_400_000L
        val now = 1_767_091_200_000L // fixed mid-day anchor
        val start = now - 60 * 60_000L
        assertEquals(45, StudyAnalyticsHelper.computeDurationMinutes(start, now, pausedMs = 15 * 60_000L))
        // Orphaned 20-hour timer is safely capped to 12 hours (720 mins)
        assertEquals(720, StudyAnalyticsHelper.computeDurationMinutes(now - 20 * 3_600_000L, now))
        assertEquals(0, StudyAnalyticsHelper.computeDurationMinutes(now, now - 1000L))

        val sessions = listOf(
            StudySessionRecord("s1", "Physics", "Optics", now - 30 * 60_000L, now, 0, 30),
            StudySessionRecord("s2", "Mathematics", "Algebra", now - dayMs - 30 * 60_000L, now - dayMs, 0, 45),
            StudySessionRecord("s3", "Chemistry", "Acids", now - 2 * dayMs - 30 * 60_000L, now - 2 * dayMs, 0, 20),
            StudySessionRecord("s4", "History", "Ancient", now - 10 * dayMs - 30 * 60_000L, now - 10 * dayMs, 0, 60)
        )
        val notes = listOf(StudyNoteRecord("n1", "Physics", "Optics", "Short Notes", "Lenses", "1/f = 1/v - 1/u"))
        val tests = listOf(
            StudyTestResultRecord("t1", "Physics", "Optics", "MCQ Test", score = 2, total = 5, weakTopics = listOf("Lens Formula")),
            StudyTestResultRecord("t2", "Mathematics", "Algebra", "MCQ Test", score = 5, total = 5)
        )

        val stats = StudyAnalyticsHelper.computeStats(sessions, notes, tests, dailyTargetMinutes = 60, nowEpochMs = now)
        assertEquals(30, stats.todayMinutes)
        assertEquals(95, stats.weekMinutes)
        assertEquals(155, stats.monthMinutes)
        assertEquals(155, stats.yearMinutes)
        assertEquals(3, stats.streakDays)
        assertEquals(50, stats.dailyGoalPercent)
        assertEquals(70, stats.avgTestPercent)
        assertEquals(listOf("Lens Formula"), stats.weakSubjects)
        assertEquals(4, stats.completedSessions)
        assertEquals(1, stats.savedNotesCount)
    }

    @Test
    fun voiceFallbackAndExpandedStyles_preserveBackwardCompatAndCodingSlot() {
        val settings = com.example.core.voice.VoiceSettings()
        assertEquals(com.example.core.voice.VoiceFallbackMode.AUTO_BACKUP, settings.fallbackMode)
        assertEquals(settings.codingVoiceId, settings.voiceIdFor(com.example.core.voice.VoiceModuleSlot.CODING))
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.EMOTIONAL })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.EMPATHETIC })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.ENTHUSIASTIC })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.EDUCATIONAL })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.INTERVIEW_PROFESSIONAL })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.FRIENDLY })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.PROFESSIONAL })
        assertTrue(SpeakingStyle.entries.any { it == SpeakingStyle.CALM })
        assertEquals(settings.teachingSpeed, settings.effectiveSpeedFor(SpeakingStyle.EDUCATIONAL), 0.001f)
    }

    @Test
    fun codingCatalog_honestlyMarksOnlyWebLanguagesLiveRun() {
        assertEquals(24, com.example.data.CodingCatalog.languages.size)
        val liveRunIds = com.example.data.CodingCatalog.languages
            .filter { it.capability == com.example.data.CodingCapability.LIVE_RUN }
            .map { it.id }
            .toSet()
        assertEquals(setOf("html", "css", "javascript"), liveRunIds)
        val py = com.example.data.CodingCatalog.specFor("python")
        assertEquals(com.example.data.CodingCapability.SANDBOX_REQUIRED, py.capability)
        assertTrue(com.example.data.CodingCatalog.starterTemplates.size >= 6)
    }

    @Test
    fun codingSyntaxHelper_detectsUnclosedBracesQuotesAndTags() {
        val badKotlin = "fun main() {\n  println(\"oops)\n"
        val issues = com.example.data.CodingSyntaxHelper.analyze("Main.kt", "kotlin", badKotlin)
        assertTrue(issues.any { it.severity == "ERROR" && it.message.contains("quote", true) })
        assertTrue(issues.any { it.severity == "ERROR" && it.message.contains("'{'", true) })

        val badHtml = "<div><span>hello</div>"
        val htmlIssues = com.example.data.CodingSyntaxHelper.analyze("index.html", "html", badHtml)
        assertTrue(htmlIssues.any { it.severity == "WARNING" })

        val proposed = com.example.data.CodingSyntaxHelper.extractProposedCodeBlock(
            "Here is the fix:\n```js\nconsole.log('ok');\n```\nDone."
        )
        assertEquals("console.log('ok');", proposed)
    }

    @Test
    fun codingPreviewBundler_inlinesLocalAssetsAndBlocksTraversal() {
        val files = listOf(
            com.example.data.CodingFile("index.html", "<link rel=\"stylesheet\" href=\"styles.css\"><script src=\"../evil.js\"></script><script src=\"app.js\"></script>"),
            com.example.data.CodingFile("styles.css", "body { color: red; }"),
            com.example.data.CodingFile("app.js", "console.log('hi');")
        )
        val bundled = com.example.data.CodingPreviewBundler.bundleHtml(files)
        assertNotNull(bundled)
        assertTrue(bundled!!.contains("<style>\nbody { color: red; }\n</style>"))
        assertTrue(bundled.contains("<script>\nconsole.log('hi');\n</script>"))
        assertFalse(bundled.contains("evil.js"))
    }

    @Test
    fun codeUndoStack_undoRedoRoundTrip() {
        val stack = com.example.data.CodeUndoStack()
        stack.record("a.js", "v1")
        stack.record("a.js", "v2")
        assertTrue(stack.canUndo("a.js"))
        assertEquals("v2", stack.undo("a.js", "v3"))
        assertEquals("v1", stack.undo("a.js", "v2"))
        assertTrue(stack.canRedo("a.js"))
        assertEquals("v2", stack.redo("a.js", "v1"))
    }

    @Test
    fun firebaseConnectionManager_classifiesAppCheckErrorsCleanly() {
        val invalid = RuntimeException("HTTP 403: Firebase App Check token is invalid.")
        assertTrue(com.example.core.FirebaseConnectionManager.isAppCheckError(invalid))
        assertEquals(
            com.example.core.ConnectionStatus.INVALID_TOKEN,
            com.example.core.FirebaseConnectionManager.classifyError(invalid)
        )
        val msg = com.example.core.FirebaseConnectionManager.formatUserFriendlyError("Gemini AI Voice", invalid)
        assertTrue(msg.contains("App Check", ignoreCase = true))
        assertTrue(msg.contains("Refresh Token", ignoreCase = true))

        val quota = RuntimeException("429 Resource exhausted quota limit")
        assertFalse(com.example.core.FirebaseConnectionManager.isAppCheckError(quota))
        assertEquals(
            com.example.core.ConnectionStatus.QUOTA_EXCEEDED,
            com.example.core.FirebaseConnectionManager.classifyError(quota)
        )
    }

    @Test
    fun codingEditorUtils_diffConflictIndentFormatAndEnglishDefaults() {
        assertEquals("  ", com.example.data.CodingEditorUtils.autoIndentAfterNewline("function f() {"))
        assertEquals("    ", com.example.data.CodingEditorUtils.autoIndentAfterNewline("  if x:"))
        val formatted = com.example.data.CodingEditorUtils.autoFormatBasic("function a() {\nreturn 1;\n}", "javascript")
        assertEquals("function a() {\n  return 1;\n}", formatted)

        val diff = com.example.data.CodingEditorUtils.computeSimpleDiff("a\nb", "a\nc")
        assertTrue(diff.any { it.type == com.example.data.DiffLineType.REMOVED && it.text == "b" })
        assertTrue(diff.any { it.type == com.example.data.DiffLineType.ADDED && it.text == "c" })

        assertTrue(com.example.data.CodingEditorUtils.hasSyncConflict(200L, 100L, 150L))
        assertFalse(com.example.data.CodingEditorUtils.hasSyncConflict(200L, 100L, 90L))

        val detected = com.example.data.CodingEditorUtils.detectExerciseFromText(
            "Practice question:\n```python\ndef add(a, b):\n    return a + b\n```",
            "Python"
        )
        assertNotNull(detected)
        assertEquals("python", detected!!.languageId)

        assertEquals("English", com.example.data.StudyPreferences().explanationLanguage)
        assertEquals("English", com.example.data.UserProfile().explanationLanguage)
        assertEquals("gem_f_indian_aria", VoiceSettings().chatVoiceId)
    }

    @Test
    fun adminSecurityManager_enforcesEmailGateAndSaltedHashVerification() {
        assertTrue(com.example.core.AdminSecurityManager.isAuthorizedAdminEmail("codewrites.kpdev@gmail.com"))
        assertTrue(com.example.core.AdminSecurityManager.isAuthorizedAdminEmail("  CODEWRITES.KPDEV@GMAIL.COM "))
        assertFalse(com.example.core.AdminSecurityManager.isAuthorizedAdminEmail("other@gmail.com"))
        assertFalse(com.example.core.AdminSecurityManager.isAuthorizedAdminEmail(""))
        assertFalse(com.example.core.AdminSecurityManager.isAuthorizedAdminEmail(null))

        assertTrue(com.example.core.AdminSecurityManager.isValidPinFormat("4321-00-99"))
        assertFalse(com.example.core.AdminSecurityManager.isValidPinFormat("12"))
        assertFalse(com.example.core.AdminSecurityManager.isValidPinFormat("12 34"))

        val salt1 = com.example.core.AdminSecurityManager.generateSaltBytes()
        val salt2 = com.example.core.AdminSecurityManager.generateSaltBytes()
        val hash1 = com.example.core.AdminSecurityManager.hashPinBytes("4321-00-99", salt1)
        val hash2 = com.example.core.AdminSecurityManager.hashPinBytes("4321-00-99", salt2)
        assertFalse(hash1.contentEquals(hash2)) // per-salt uniqueness
        assertTrue(com.example.core.AdminSecurityManager.verifyPinBytes("4321-00-99", salt1, hash1))
        assertFalse(com.example.core.AdminSecurityManager.verifyPinBytes("0000-00-00", salt1, hash1))
    }

    @Test
    fun guidedCodingLessons_includeCoreLanguages() {
        val ids = com.example.data.CodingPracticeCatalog.guidedLessons.map { it.languageId }.toSet()
        assertTrue(ids.containsAll(setOf("javascript", "python", "html", "java", "kotlin", "sql")))
    }

    @Test
    fun sentenceStreamBuffer_earlyFirstClauseEmitsBeforeFirstPeriod() {
        val buf = SentenceStreamBuffer(earlyFirstClauseEmit = true)
        val firstChunk = buf.pushCumulative("Welcome back to your coding lesson, and today we will ")
        assertEquals(listOf("Welcome back to your coding lesson,"), firstChunk)

        val secondChunk = buf.pushCumulative("Welcome back to your coding lesson, and today we will build a clean loop. Next step ")
        assertEquals(listOf("and today we will build a clean loop."), secondChunk)
        assertEquals("Next step", buf.flush())
    }

    @Test
    fun sentenceStreamBuffer_cleanForSpeechReplacesFencedCodeBlocks() {
        val raw = "Here is a loop:\n```python\nfor i in range(5):\n    print(i)\n```\nNow run it."
        val cleaned = SentenceStreamBuffer.cleanForSpeech(raw)
        assertFalse(cleaned.contains("range(5)"))
        assertFalse(cleaned.contains("```"))
        assertTrue(cleaned.contains("Code example shown on screen."))
        assertTrue(cleaned.contains("Now run it."))

        val buf = SentenceStreamBuffer(earlyFirstClauseEmit = true)
        // Incomplete code fence should wait instead of speaking raw partial syntax
        assertTrue(buf.pushCumulative("Example:\n```kotlin\nval x = 10. Next line ").isEmpty())
    }
}




