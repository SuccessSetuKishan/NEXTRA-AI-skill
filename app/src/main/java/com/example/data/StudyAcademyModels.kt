package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/**
 * Discriminator docType constants stored in the owner-only Firestore `documents` collection.
 * Reuses the already-deployed zero-trust owner-isolated security rules with zero schema regressions.
 */
object StudyDocTypes {
    const val PREFS = "STUDY_PREFS"
    const val SESSION = "STUDY_SESSION"
    const val ALARM = "STUDY_ALARM"
    const val NOTE = "STUDY_NOTE"
    const val TEST_RESULT = "STUDY_TEST_RESULT"
    const val SAVED_LESSON = "STUDY_SAVED_LESSON"
    const val FORMULA_SHEET = "Formula Sheet"
    const val MIND_MAP = "Mind Map"
}

object StudyCatalog {
    val educationTracks = listOf("School (Class 1–12)", "College / University", "Competitive Exams")

    val schoolClasses = (1..12).map { "Class $it" }

    val schoolBoards = listOf(
        "CBSE",
        "ICSE / ISC",
        "UP Board",
        "Maharashtra Board",
        "Bihar Board",
        "MP Board",
        "Rajasthan Board",
        "Tamil Nadu Board",
        "Karnataka Board",
        "Kerala Board",
        "West Bengal Board",
        "Gujarat Board",
        "Punjab Board",
        "Haryana Board",
        "Other State Board"
    )

    val schoolStreams = listOf("General", "Science (PCM)", "Science (PCB)", "Commerce", "Humanities / Arts")

    val schoolSubjects = listOf(
        "Mathematics",
        "Science",
        "Physics",
        "Chemistry",
        "Biology",
        "English",
        "Hindi",
        "Sanskrit",
        "Social Science",
        "History",
        "Geography",
        "Civics",
        "Economics",
        "Political Science",
        "Computer Science",
        "Information Technology",
        "Environmental Studies",
        "General Knowledge",
        "Physical Education",
        "Art & Drawing",
        "Moral Education"
    )

    val collegeDegrees = listOf(
        "B.Tech / BE (Engineering)",
        "MBBS / Medical",
        "LLB / Law",
        "BBA / MBA (Management)",
        "B.Sc Nursing",
        "B.Pharm (Pharmacy)",
        "B.Sc Agriculture",
        "B.Arch (Architecture)",
        "BCA / MCA (Computer Applications)",
        "B.Com / M.Com (Commerce)",
        "BA / MA (Arts)",
        "B.Sc / M.Sc (Science)",
        "Humanities",
        "Finance & Accounting",
        "Statistics",
        "Diploma Course",
        "Other Degree"
    )

    val semesters = (1..8).map { "Semester $it" }

    val competitiveExams = listOf(
        "UPSC",
        "SSC",
        "Banking (IBPS / SBI)",
        "Railway (RRB)",
        "NDA",
        "CDS",
        "JEE",
        "NEET",
        "CUET",
        "CTET",
        "State PSC",
        "Defence Exams",
        "Police Exams",
        "Teaching Exams"
    )

    val teachingModes = listOf(
        "Teach Step by Step" to "Start from basics with simple language, examples & check-in question",
        "Homework Guide" to "Guides how to solve step by step instead of only giving the final answer",
        "Explain Simpler" to "Re-explains slowly with everyday real-life analogies",
        "Short Notes" to "Creates crisp exam-ready revision notes with key definitions",
        "Detailed Notes" to "Full chapter/topic structured notes for notebook download",
        "Formula Sheet" to "Organized formulas, units, laws & quick memory tips",
        "Mind Map" to "Clean branching concept map connecting ideas visually",
        "Diagram Explanation" to "Structured ASCII/text visual diagram with labelled parts",
        "Practice Questions" to "Graduated easy-to-hard practice questions with hints",
        "Written / Oral Test" to "Interactive test questions to check mastery aloud or in writing"
    )

    val noteTypes = listOf(
        "Short Notes",
        "Detailed Notes",
        "Revision Notes",
        "Formula Sheet",
        "Mind Map",
        "Homework Help",
        "Important Questions",
        "Saved Lesson"
    )

    val studyLanguageNames = listOf(
        "Hindi", "English", "Hinglish", "Sanskrit", "Punjabi", "Bengali",
        "Gujarati", "Marathi", "Tamil", "Telugu", "Kannada", "Malayalam",
        "Odia", "Assamese", "Urdu", "Nepali", "Maithili", "Bhojpuri"
    )

    fun subjectsFor(prefs: StudyPreferences): List<String> = when (prefs.track) {
        "College / University" -> listOf(
            "Core Major Subject", "Mathematics / Statistics", "Programming / CS",
            "Management / Business", "Law & Polity", "Anatomy / Medicine",
            "Economics / Finance", "Accounting", "Engineering Mechanics",
            "Communication Skills", "Research Methodology", "Elective Subject"
        )
        "Competitive Exams" -> listOf(
            "General Studies / GK", "Quantitative Aptitude", "Logical Reasoning",
            "English Comprehension", "Current Affairs Guide", "Indian Polity",
            "History & Culture", "Geography & Environment", "Physics",
            "Chemistry", "Biology", "Mathematics", "Computer Awareness", "Essay & Writing"
        )
        else -> schoolSubjects
    }
}

data class StudyPreferences(
    val track: String = "School (Class 1–12)",
    val classLevel: String = "Class 10",
    val board: String = "CBSE",
    val stream: String = "General",
    val degree: String = "B.Tech / BE (Engineering)",
    val university: String = "",
    val semester: String = "Semester 1",
    val examName: String = "JEE",
    val activeSubject: String = "Science",
    val activeChapter: String = "",
    val explanationLanguage: String = "English",
    val keepTermsInEnglish: Boolean = true,
    val dailyTargetMinutes: Int = 60
) {
    fun contextSummary(): String = when (track) {
        "College / University" -> "$degree • $semester${if (university.isNotBlank()) " • $university" else ""}"
        "Competitive Exams" -> "$examName Preparation"
        else -> "$classLevel • $board${if (stream != "General") " • $stream" else ""}"
    }

    fun toJsonString(): String = JSONObject().apply {
        put("track", track)
        put("classLevel", classLevel)
        put("board", board)
        put("stream", stream)
        put("degree", degree)
        put("university", university)
        put("semester", semester)
        put("examName", examName)
        put("activeSubject", activeSubject)
        put("activeChapter", activeChapter)
        put("explanationLanguage", explanationLanguage)
        put("keepTermsInEnglish", keepTermsInEnglish)
        put("dailyTargetMinutes", dailyTargetMinutes.coerceIn(10, 600))
    }.toString()

    companion object {
        fun fromJsonString(raw: String): StudyPreferences? = runCatching {
            val o = JSONObject(raw)
            StudyPreferences(
                track = o.optString("track", "School (Class 1–12)"),
                classLevel = o.optString("classLevel", "Class 10"),
                board = o.optString("board", "CBSE"),
                stream = o.optString("stream", "General"),
                degree = o.optString("degree", "B.Tech / BE (Engineering)"),
                university = o.optString("university", ""),
                semester = o.optString("semester", "Semester 1"),
                examName = o.optString("examName", "JEE"),
                activeSubject = o.optString("activeSubject", "Science"),
                activeChapter = o.optString("activeChapter", ""),
                explanationLanguage = o.optString("explanationLanguage", "English"),
                keepTermsInEnglish = o.optBoolean("keepTermsInEnglish", true),
                dailyTargetMinutes = o.optInt("dailyTargetMinutes", 60).coerceIn(10, 600)
            )
        }.getOrNull()
    }
}

data class StudySessionRecord(
    val docId: String = "",
    val subject: String,
    val chapter: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val breakMinutes: Int = 0,
    val durationMinutes: Int,
    val mode: String = "Self Study"
) {
    fun toJsonString(): String = JSONObject().apply {
        put("subject", subject)
        put("chapter", chapter)
        put("startEpochMs", startEpochMs)
        put("endEpochMs", endEpochMs)
        put("breakMinutes", breakMinutes.coerceAtLeast(0))
        put("durationMinutes", durationMinutes.coerceAtLeast(1))
        put("mode", mode)
    }.toString()

    companion object {
        fun fromDoc(doc: StudioDocument): StudySessionRecord? = runCatching {
            val o = JSONObject(doc.content)
            val start = o.optLong("startEpochMs", 0L)
            val end = o.optLong("endEpochMs", start)
            val dur = o.optInt("durationMinutes", ((end - start) / 60_000L).toInt().coerceAtLeast(1))
            StudySessionRecord(
                docId = doc.id,
                subject = o.optString("subject", doc.title.ifBlank { "General" }),
                chapter = o.optString("chapter", ""),
                startEpochMs = start,
                endEpochMs = end,
                breakMinutes = o.optInt("breakMinutes", 0).coerceAtLeast(0),
                durationMinutes = dur.coerceIn(1, 720),
                mode = o.optString("mode", "Self Study")
            )
        }.getOrNull()
    }
}

data class StudyAlarmRecord(
    val docId: String = "",
    val alarmCode: Int = kotlin.math.abs(UUID.randomUUID().hashCode() % 100_000),
    val subject: String,
    val chapter: String = "",
    val hour: Int,
    val minute: Int,
    val durationMinutes: Int = 45,
    val repeatDays: List<String> = listOf("Daily"),
    val snoozeMinutes: Int = 10,
    val enabled: Boolean = true
) {
    fun formattedTime(): String {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return "%d:%02d %s".format(h12, minute, amPm)
    }

    fun toJsonString(): String = JSONObject().apply {
        put("alarmCode", alarmCode)
        put("subject", subject)
        put("chapter", chapter)
        put("hour", hour.coerceIn(0, 23))
        put("minute", minute.coerceIn(0, 59))
        put("durationMinutes", durationMinutes.coerceIn(5, 360))
        put("repeatDays", JSONArray(repeatDays))
        put("snoozeMinutes", snoozeMinutes.coerceIn(5, 60))
        put("enabled", enabled)
    }.toString()

    companion object {
        fun fromDoc(doc: StudioDocument): StudyAlarmRecord? = runCatching {
            val o = JSONObject(doc.content)
            val daysArr = o.optJSONArray("repeatDays")
            val days = if (daysArr != null) {
                (0 until daysArr.length()).map { daysArr.optString(it) }.filter { it.isNotBlank() }
            } else listOf("Daily")
            StudyAlarmRecord(
                docId = doc.id,
                alarmCode = o.optInt("alarmCode", kotlin.math.abs(doc.id.hashCode() % 100_000)),
                subject = o.optString("subject", doc.title.ifBlank { "Study Reminder" }),
                chapter = o.optString("chapter", ""),
                hour = o.optInt("hour", 6).coerceIn(0, 23),
                minute = o.optInt("minute", 0).coerceIn(0, 59),
                durationMinutes = o.optInt("durationMinutes", 45).coerceIn(5, 360),
                repeatDays = days.ifEmpty { listOf("Daily") },
                snoozeMinutes = o.optInt("snoozeMinutes", 10).coerceIn(5, 60),
                enabled = o.optBoolean("enabled", true)
            )
        }.getOrNull()
    }
}

data class StudyNoteRecord(
    val docId: String = "",
    val subject: String,
    val chapter: String = "",
    val noteType: String = "Short Notes",
    val title: String,
    val content: String,
    val favorite: Boolean = false,
    val updatedEpochMs: Long = System.currentTimeMillis()
) {
    fun toMetadataJson(): String = JSONObject().apply {
        put("subject", subject)
        put("chapter", chapter)
        put("noteType", noteType)
        put("favorite", favorite)
        put("updatedEpochMs", updatedEpochMs)
    }.toString()

    companion object {
        fun fromDoc(doc: StudioDocument): StudyNoteRecord {
            val meta = runCatching { JSONObject(doc.factsInput) }.getOrNull()
            return StudyNoteRecord(
                docId = doc.id,
                subject = meta?.optString("subject", "General")?.ifBlank { "General" } ?: "General",
                chapter = meta?.optString("chapter", "") ?: "",
                noteType = meta?.optString("noteType", "Short Notes")?.ifBlank { "Short Notes" } ?: "Short Notes",
                title = doc.title.ifBlank { "Study Note" },
                content = doc.content,
                favorite = meta?.optBoolean("favorite", false) ?: false,
                updatedEpochMs = meta?.optLong("updatedEpochMs", doc.updatedAt?.toDate()?.time ?: 0L) ?: 0L
            )
        }
    }
}

data class StudyTestResultRecord(
    val docId: String = "",
    val subject: String,
    val chapter: String = "",
    val testType: String = "MCQ Test",
    val score: Int,
    val total: Int,
    val weakTopics: List<String> = emptyList(),
    val timestampEpochMs: Long = System.currentTimeMillis()
) {
    val percent: Int get() = if (total > 0) ((score * 100f) / total).toInt().coerceIn(0, 100) else 0

    fun toJsonString(): String = JSONObject().apply {
        put("subject", subject)
        put("chapter", chapter)
        put("testType", testType)
        put("score", score.coerceAtLeast(0))
        put("total", total.coerceAtLeast(1))
        put("weakTopics", JSONArray(weakTopics))
        put("timestampEpochMs", timestampEpochMs)
    }.toString()

    companion object {
        fun fromDoc(doc: StudioDocument): StudyTestResultRecord? = runCatching {
            val o = JSONObject(doc.content)
            val weakArr = o.optJSONArray("weakTopics")
            val weak = if (weakArr != null) {
                (0 until weakArr.length()).map { weakArr.optString(it) }.filter { it.isNotBlank() }
            } else emptyList()
            StudyTestResultRecord(
                docId = doc.id,
                subject = o.optString("subject", doc.title.ifBlank { "General" }),
                chapter = o.optString("chapter", ""),
                testType = o.optString("testType", "MCQ Test"),
                score = o.optInt("score", 0),
                total = o.optInt("total", 1).coerceAtLeast(1),
                weakTopics = weak,
                timestampEpochMs = o.optLong("timestampEpochMs", 0L)
            )
        }.getOrNull()
    }
}

data class StudyDashboardStats(
    val todayMinutes: Int,
    val weekMinutes: Int,
    val monthMinutes: Int,
    val yearMinutes: Int,
    val streakDays: Int,
    val dailyGoalPercent: Int,
    val subjectMinutes: List<Pair<String, Int>>,
    val weakSubjects: List<String>,
    val avgTestPercent: Int?,
    val completedSessions: Int,
    val savedNotesCount: Int
)

object StudyAnalyticsHelper {
    private const val DAY_MS = 86_400_000L

    fun computeDurationMinutes(startEpochMs: Long, endEpochMs: Long, pausedMs: Long = 0L): Int {
        if (startEpochMs <= 0L || endEpochMs <= startEpochMs) return 0
        val activeMs = (endEpochMs - startEpochMs - pausedMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        // Guard against impossible orphaned timers (> 12 hours continuous)
        val cappedMs = activeMs.coerceAtMost(12 * 3_600_000L)
        return (cappedMs / 60_000L).toInt()
    }

    fun computeStats(
        sessions: List<StudySessionRecord>,
        notes: List<StudyNoteRecord>,
        testResults: List<StudyTestResultRecord>,
        dailyTargetMinutes: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): StudyDashboardStats {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = cal.timeInMillis
        val startOfWeek = startOfToday - 6 * DAY_MS
        val startOfMonth = startOfToday - 29 * DAY_MS
        val startOfYear = startOfToday - 364 * DAY_MS

        var todayMin = 0
        var weekMin = 0
        var monthMin = 0
        var yearMin = 0
        val bySubject = mutableMapOf<String, Int>()
        val activeDays = mutableSetOf<Long>()

        for (s in sessions) {
            val t = if (s.endEpochMs > 0L) s.endEpochMs else s.startEpochMs
            val mins = s.durationMinutes.coerceIn(0, 720)
            if (t >= startOfToday) todayMin += mins
            if (t >= startOfWeek) weekMin += mins
            if (t >= startOfMonth) monthMin += mins
            if (t >= startOfYear) yearMin += mins
            bySubject[s.subject] = (bySubject[s.subject] ?: 0) + mins
            if (t > 0L) {
                val dayKey = Calendar.getInstance().apply {
                    timeInMillis = t
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis / DAY_MS
                activeDays.add(dayKey)
            }
        }

        // Compute true consecutive study streak ending today (or yesterday if today hasn't started yet)
        val todayDayKey = startOfToday / DAY_MS
        var streak = 0
        var cursor = if (activeDays.contains(todayDayKey)) todayDayKey else todayDayKey - 1
        while (activeDays.contains(cursor)) {
            streak += 1
            cursor -= 1
        }

        val target = dailyTargetMinutes.coerceAtLeast(1)
        val goalPct = ((todayMin * 100f) / target).toInt().coerceIn(0, 100)

        val avgTest = if (testResults.isEmpty()) null else testResults.map { it.percent }.average().toInt()
        val weakFromTests = testResults
            .filter { it.percent < 65 }
            .flatMap { it.weakTopics.ifEmpty { listOf(it.subject) } }
            .distinct()
            .take(5)

        return StudyDashboardStats(
            todayMinutes = todayMin,
            weekMinutes = weekMin,
            monthMinutes = monthMin,
            yearMinutes = yearMin,
            streakDays = streak,
            dailyGoalPercent = goalPct,
            subjectMinutes = bySubject.entries.sortedByDescending { it.value }.map { it.key to it.value },
            weakSubjects = weakFromTests,
            avgTestPercent = avgTest,
            completedSessions = sessions.size,
            savedNotesCount = notes.size
        )
    }
}
