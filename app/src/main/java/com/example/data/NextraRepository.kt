package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class NextraRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to access your workspace.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSubcollectionFlow(
        pathLabel: String,
        queryProvider: (String) -> Query,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            queryProvider(uid)
                .snapshots()
                .map { snap -> mapper(snap.documents) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "users/$uid/$pathLabel")
                    }
                    throw error
                }
        )
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, "users/$uid")
                    }
                    throw error
                }
        )
    }

    suspend fun ensureBootstrapProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val ref = userDoc(uid)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                val user = auth.currentUser
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user?.displayName?.take(100)?.ifBlank { "NEXTRA Learner" } ?: "NEXTRA Learner"),
                    "email" to user?.email?.take(160),
                    "photoUrl" to user?.photoUrl?.toString()?.take(1000),
                    "headline" to "Aspiring Professional",
                    "bio" to "",
                    "explanationLanguage" to "Hindi",
                    "targetLanguage" to "English",
                    "cefrLevel" to "A1",
                    "dailyGoalMinutes" to 20L,
                    "streakDays" to 1L,
                    "totalMinutes" to 0L,
                    "lessonsCompleted" to 0L,
                    "interviewsCompleted" to 0L,
                    "portfolioPublic" to false,
                    "themeMode" to "DARK",
                    "reducedMotion" to false,
                    "activeLanguageCharId" to "char_aria",
                    "activeInterviewCharId" to "char_kai",
                    "activeChatCharId" to "char_nova",
                    "planTier" to "FREE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            // Seed starter AI characters if collection is empty
            val charsRef = ref.collection("characters")
            val existingChars = charsRef.limit(1).get().await()
            if (existingChars.isEmpty) {
                NextraCatalog.defaultCharacters.forEach { character ->
                    val charPayload = mapOf(
                        "userId" to uid,
                        "name" to character.name,
                        "avatarKey" to character.avatarKey,
                        "genderLabel" to character.genderLabel,
                        "roleType" to character.roleType,
                        "personality" to character.personality,
                        "accent" to character.accent,
                        "voicePitch" to character.voicePitch,
                        "voiceSpeed" to character.voiceSpeed,
                        "systemPrompt" to character.systemPrompt,
                        "tagline" to character.tagline,
                        "favorite" to character.favorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    charsRef.document(character.id).set(charPayload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(updates: Map<String, Any?>): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val allowed = setOf(
                "displayName", "email", "photoUrl", "headline", "bio",
                "explanationLanguage", "targetLanguage", "cefrLevel", "dailyGoalMinutes",
                "streakDays", "totalMinutes", "lessonsCompleted", "interviewsCompleted",
                "portfolioPublic", "themeMode", "reducedMotion",
                "activeLanguageCharId", "activeInterviewCharId", "activeChatCharId"
            )
            val safeMap = updates.filterKeys { it in allowed }
                .filterValues { it != null }
                .toMutableMap()
            safeMap["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).update(safeMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCharacters(): Flow<List<AiCharacter>> = safeSubcollectionFlow(
        pathLabel = "characters",
        queryProvider = { uid -> userDoc(uid).collection("characters").orderBy("createdAt", Query.Direction.ASCENDING) },
        mapper = { docs -> docs.mapNotNull { it.toObject(AiCharacter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun saveCharacter(character: AiCharacter): Result<String> {
        var path = "users/unauthenticated/characters"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("characters")
            val isNew = character.id.isBlank()
            val docRef = if (isNew) col.document() else col.document(character.id)
            path = docRef.path
            val safeAvatar = if (character.avatarKey in listOf("aria", "kai", "nova")) character.avatarKey else "nova"
            val safeRole = if (character.roleType in listOf("LANGUAGE", "INTERVIEW", "CONVERSATION", "CAREER")) character.roleType else "CONVERSATION"
            val payload = mutableMapOf<String, Any?>(
                "name" to character.name.trim().take(60).ifBlank { "Custom AI" },
                "avatarKey" to safeAvatar,
                "genderLabel" to character.genderLabel.trim().take(40).ifBlank { "Custom AI" },
                "roleType" to safeRole,
                "personality" to character.personality.trim().take(60).ifBlank { "Friendly Teacher" },
                "accent" to character.accent.trim().take(60).ifBlank { "Neutral Global" },
                "voicePitch" to character.voicePitch.coerceIn(0.5, 2.0),
                "voiceSpeed" to character.voiceSpeed.coerceIn(0.5, 2.0),
                "systemPrompt" to character.systemPrompt.trim().take(1500).ifBlank { "Be helpful, concise, and encouraging." },
                "tagline" to character.tagline.trim().take(160),
                "favorite" to character.favorite,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload.filterValues { it != null }).await()
            } else {
                docRef.update(payload.filterValues { it != null }).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCharacterFavorite(characterId: String, favorite: Boolean): Result<Unit> {
        var path = "users/unauthenticated/characters/$characterId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("characters").document(characterId)
            path = ref.path
            ref.update(mapOf("favorite" to favorite, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCharacter(characterId: String): Result<Unit> {
        var path = "users/unauthenticated/characters/$characterId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("characters").document(characterId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeLessons(): Flow<List<LanguageLesson>> = safeSubcollectionFlow(
        pathLabel = "lessons",
        queryProvider = { uid -> userDoc(uid).collection("lessons").orderBy("createdAt", Query.Direction.DESCENDING).limit(40) },
        mapper = { docs -> docs.mapNotNull { it.toObject(LanguageLesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun saveLesson(lesson: LanguageLesson): Result<String> {
        var path = "users/unauthenticated/lessons"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("lessons").document()
            path = docRef.path
            val safeOptions = lesson.quizOptions.take(6).ifEmpty { listOf("Option A", "Option B") }
            val safeIdx = lesson.quizAnswerIndex.coerceIn(0L, (safeOptions.size - 1).toLong())
            val payload = mapOf(
                "userId" to uid,
                "language" to lesson.language.take(60).ifBlank { "English" },
                "explanationLanguage" to lesson.explanationLanguage.take(60).ifBlank { "Hindi" },
                "cefrLevel" to lesson.cefrLevel.take(30).ifBlank { "A1" },
                "topic" to lesson.topic.take(120).ifBlank { "Daily Lesson" },
                "word" to lesson.word.take(120).ifBlank { "Word" },
                "meaning" to lesson.meaning.take(300).ifBlank { "Meaning" },
                "pronunciation" to lesson.pronunciation.take(160).ifBlank { "-" },
                "exampleSentence" to lesson.exampleSentence.take(400).ifBlank { "-" },
                "exampleMeaning" to lesson.exampleMeaning.take(400).ifBlank { "-" },
                "explanation" to lesson.explanation.take(2000).ifBlank { "-" },
                "gentleTip" to lesson.gentleTip.take(600),
                "quizQuestion" to lesson.quizQuestion.take(400).ifBlank { "Select the right meaning:" },
                "quizOptions" to safeOptions,
                "quizAnswerIndex" to safeIdx,
                "completed" to lesson.completed,
                "score" to lesson.score.coerceIn(0L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeLesson(lessonId: String, score: Long): Result<Unit> {
        var path = "users/unauthenticated/lessons/$lessonId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("lessons").document(lessonId)
            path = ref.path
            ref.update(
                mapOf(
                    "completed" to true,
                    "score" to score.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            userDoc(uid).update(
                mapOf(
                    "lessonsCompleted" to FieldValue.increment(1),
                    "totalMinutes" to FieldValue.increment(5),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(): Flow<List<ConversationThread>> = safeSubcollectionFlow(
        pathLabel = "conversations",
        queryProvider = { uid -> userDoc(uid).collection("conversations").orderBy("updatedAt", Query.Direction.DESCENDING).limit(30) },
        mapper = { docs -> docs.mapNotNull { it.toObject(ConversationThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    fun observeMessages(conversationId: String): Flow<List<ChatMessageDoc>> = safeSubcollectionFlow(
        pathLabel = "conversations/$conversationId/messages",
        queryProvider = { uid ->
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages").orderBy("createdAt", Query.Direction.ASCENDING).limit(100)
        },
        mapper = { docs -> docs.mapNotNull { it.toObject(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun createConversation(
        title: String,
        characterId: String,
        characterName: String,
        scenario: String,
        language: String
    ): Result<String> {
        var path = "users/unauthenticated/conversations"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("conversations").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.take(120).ifBlank { scenario },
                "characterId" to characterId.take(128).ifBlank { "char_nova" },
                "characterName" to characterName.take(60).ifBlank { "Nova" },
                "scenario" to scenario.take(120).ifBlank { "Free Conversation" },
                "language" to language.take(60).ifBlank { "English" },
                "messageCount" to 0L,
                "summary" to "",
                "lastMessagePreview" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        sender: String,
        text: String,
        correctionNote: String = ""
    ): Result<Unit> {
        var path = "users/unauthenticated/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path
            val safeSender = if (sender == "AI") "AI" else "USER"
            val msgPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "sender" to safeSender,
                "text" to text.take(12000).ifBlank { "..." },
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (correctionNote.isNotBlank()) msgPayload["correctionNote"] = correctionNote.take(2000)
            msgRef.set(msgPayload.filterValues { it != null }).await()
            convRef.update(
                mapOf(
                    "messageCount" to FieldValue.increment(1),
                    "lastMessagePreview" to text.take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("conversations").document(conversationId)
            path = ref.path
            val msgs = ref.collection("messages").get().await()
            msgs.documents.forEach { it.reference.delete().await() }
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeInterviews(): Flow<List<InterviewSessionDoc>> = safeSubcollectionFlow(
        pathLabel = "interviews",
        queryProvider = { uid -> userDoc(uid).collection("interviews").orderBy("createdAt", Query.Direction.DESCENDING).limit(30) },
        mapper = { docs -> docs.mapNotNull { it.toObject(InterviewSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun createInterview(session: InterviewSessionDoc): Result<String> {
        var path = "users/unauthenticated/interviews"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("interviews").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "roleTitle" to session.roleTitle.take(120).ifBlank { "General Role" },
                "category" to session.category.take(80).ifBlank { "IT and Software" },
                "interviewType" to session.interviewType.take(80).ifBlank { "HR Interview" },
                "difficulty" to session.difficulty.take(40).ifBlank { "Intermediate" },
                "durationMinutes" to session.durationMinutes.coerceIn(5L, 120L),
                "status" to "ACTIVE",
                "recordingConsent" to session.recordingConsent,
                "characterName" to session.characterName.take(60).ifBlank { "Kai" },
                "transcript" to session.transcript.take(50000),
                "jobDescription" to session.jobDescription.take(10000),
                "estimatedScore" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInterviewTranscript(interviewId: String, transcript: String): Result<Unit> {
        var path = "users/unauthenticated/interviews/$interviewId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("interviews").document(interviewId)
            path = ref.path
            ref.update(
                mapOf(
                    "transcript" to transcript.take(50000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeInterview(
        interviewId: String,
        transcript: String,
        score: Long,
        strengths: List<String>,
        weaknesses: List<String>,
        missingPoints: List<String>,
        improvedAnswers: String,
        roadmap: String,
        questionFeedback: String
    ): Result<Unit> {
        var path = "users/unauthenticated/interviews/$interviewId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("interviews").document(interviewId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to "COMPLETED",
                    "transcript" to transcript.take(50000),
                    "estimatedScore" to score.coerceIn(0L, 100L),
                    "strengths" to strengths.take(15),
                    "weaknesses" to weaknesses.take(15),
                    "missingPoints" to missingPoints.take(15),
                    "improvedAnswers" to improvedAnswers.take(12000),
                    "roadmap" to roadmap.take(6000),
                    "questionFeedback" to questionFeedback.take(12000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            userDoc(uid).update(
                mapOf(
                    "interviewsCompleted" to FieldValue.increment(1),
                    "totalMinutes" to FieldValue.increment(15),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeResumes(): Flow<List<ResumeDoc>> = safeSubcollectionFlow(
        pathLabel = "resumes",
        queryProvider = { uid -> userDoc(uid).collection("resumes").orderBy("updatedAt", Query.Direction.DESCENDING).limit(20) },
        mapper = { docs -> docs.mapNotNull { it.toObject(ResumeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun saveResume(resume: ResumeDoc): Result<String> {
        var path = "users/unauthenticated/resumes"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("resumes")
            val isNew = resume.id.isBlank()
            val ref = if (isNew) col.document() else col.document(resume.id)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "title" to resume.title.take(120).ifBlank { "My Resume" },
                "templateId" to resume.templateId.take(60).ifBlank { "modern" },
                "fullName" to resume.fullName.take(120),
                "headline" to resume.headline.take(160),
                "email" to resume.email.take(160),
                "phone" to resume.phone.take(60),
                "location" to resume.location.take(120),
                "website" to resume.website.take(240),
                "summary" to resume.summary.take(3000),
                "education" to resume.education.take(5000),
                "experience" to resume.experience.take(12000),
                "skills" to resume.skills.take(3000),
                "projects" to resume.projects.take(6000),
                "certifications" to resume.certifications.take(3000),
                "languages" to resume.languages.take(1000),
                "atsScore" to resume.atsScore.coerceIn(0L, 100L),
                "atsSummary" to resume.atsSummary.take(4000),
                "atsMatchedKeywords" to resume.atsMatchedKeywords.take(40),
                "atsMissingKeywords" to resume.atsMissingKeywords.take(40),
                "lastJobDescription" to resume.lastJobDescription.take(10000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload.filterValues { it != null }).await()
            } else {
                ref.update(payload.filterValues { it != null }).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteResume(resumeId: String): Result<Unit> {
        var path = "users/unauthenticated/resumes/$resumeId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("resumes").document(resumeId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDocuments(): Flow<List<StudioDocument>> = safeSubcollectionFlow(
        pathLabel = "documents",
        queryProvider = { uid -> userDoc(uid).collection("documents").orderBy("updatedAt", Query.Direction.DESCENDING).limit(150) },
        mapper = { docs -> docs.mapNotNull { it.toObject(StudioDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun saveDocument(doc: StudioDocument): Result<String> {
        var path = "users/unauthenticated/documents"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("documents")
            val isNew = doc.id.isBlank()
            val ref = if (isNew) col.document() else col.document(doc.id)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "docType" to doc.docType.take(80).ifBlank { "Cover Letter" },
                "title" to doc.title.take(160).ifBlank { doc.docType },
                "content" to doc.content.take(25000),
                "factsInput" to doc.factsInput.take(8000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload.filterValues { it != null }).await()
            } else {
                // Upsert safely when a deterministic ID (e.g. study_prefs_singleton) is saved for the first time
                val snap = ref.get().await()
                if (!snap.exists()) {
                    payload["userId"] = uid
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    ref.set(payload.filterValues { it != null }).await()
                } else {
                    ref.update(payload.filterValues { it != null }).await()
                }
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(documentId: String): Result<Unit> {
        var path = "users/unauthenticated/documents/$documentId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(documentId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeGoals(): Flow<List<CareerGoal>> = safeSubcollectionFlow(
        pathLabel = "goals",
        queryProvider = { uid -> userDoc(uid).collection("goals").orderBy("createdAt", Query.Direction.DESCENDING).limit(40) },
        mapper = { docs -> docs.mapNotNull { it.toObject(CareerGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun saveGoal(goal: CareerGoal): Result<String> {
        var path = "users/unauthenticated/goals"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("goals")
            val isNew = goal.id.isBlank()
            val ref = if (isNew) col.document() else col.document(goal.id)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "title" to goal.title.take(140).ifBlank { "Career Milestone" },
                "category" to goal.category.take(60).ifBlank { "Skill Growth" },
                "targetTimeline" to goal.targetTimeline.take(60).ifBlank { "30 Days" },
                "progressPercent" to goal.progressPercent.coerceIn(0L, 100L),
                "completed" to goal.completed,
                "notes" to goal.notes.take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload.filterValues { it != null }).await()
            } else {
                ref.update(payload.filterValues { it != null }).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(goalId: String): Result<Unit> {
        var path = "users/unauthenticated/goals/$goalId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("goals").document(goalId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeUsageLogs(): Flow<List<UsageLog>> = safeSubcollectionFlow(
        pathLabel = "usage",
        queryProvider = { uid -> userDoc(uid).collection("usage").orderBy("createdAt", Query.Direction.DESCENDING).limit(100) },
        mapper = { docs -> docs.mapNotNull { it.toObject(UsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) } }
    )

    suspend fun logAiUsage(feature: String, modelName: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val ref = userDoc(uid).collection("usage").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "feature" to feature.take(80),
                    "modelName" to modelName.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/usage")
            Result.failure(e)
        }
    }

    suspend fun exportUserDataJson(): Result<String> {
        return try {
            val uid = requireUserId()
            val root = JSONObject()
            root.put("platform", "NEXTRA SKILL by NEXTRA AI")
            root.put("exportedAt", System.currentTimeMillis())
            val profileSnap = userDoc(uid).get().await()
            root.put("profile", JSONObject(profileSnap.data ?: emptyMap<String, Any>()))
            val collections = listOf("characters", "lessons", "conversations", "interviews", "resumes", "documents", "goals", "usage")
            collections.forEach { name ->
                val arr = JSONArray()
                val snap = userDoc(uid).collection(name).get().await()
                snap.documents.forEach { d -> arr.put(JSONObject(d.data ?: emptyMap<String, Any>()).put("id", d.id)) }
                root.put(name, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/export")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            val convs = ref.collection("conversations").get().await()
            convs.documents.forEach { conv ->
                val msgs = conv.reference.collection("messages").get().await()
                msgs.documents.forEach { it.reference.delete().await() }
                conv.reference.delete().await()
            }
            listOf("characters", "lessons", "interviews", "resumes", "documents", "goals", "usage").forEach { name ->
                val snap = ref.collection(name).get().await()
                snap.documents.forEach { it.reference.delete().await() }
            }
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/deleteAll")
            Result.failure(e)
        }
    }
}
