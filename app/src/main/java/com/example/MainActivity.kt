package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.PreferencesStore
import com.example.core.configureAppCheck
import com.example.core.voice.NextraVoiceEngine
import com.example.core.voice.SpeakingStyle
import com.example.core.voice.VoiceGender
import com.example.core.voice.VoiceModuleSlot
import com.example.core.voice.VoiceSettings
import com.example.data.NextraCatalog
import com.example.data.NextraRepository
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.components.NextraAmbientBackground
import com.example.ui.components.NextraBrandSplash
import com.example.ui.components.NextraLogoMark
import com.example.ui.screens.AcademyScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CareerAndProfileScreen
import com.example.ui.screens.CharacterStudioView
import com.example.ui.screens.ChatStudioView
import com.example.ui.screens.CodingStudioScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InterviewStudioView
import com.example.ui.screens.LiveVoiceCallScreen
import com.example.ui.screens.ResumeStudioScreen
import com.example.ui.screens.SmartHubScreen
import com.example.ui.screens.StudyAcademyScreen
import com.example.ui.screens.VoiceStudioView
import com.example.ui.theme.LocalNextraExtras
import com.example.ui.theme.NextraSkillTheme
import com.example.viewmodel.NextraViewModel
import com.example.viewmodel.VoicePhase
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    ACADEMY("Academy", Icons.Rounded.Translate, Icons.Outlined.Translate),
    PRACTICE("Practice", Icons.Rounded.Forum, Icons.Outlined.Forum),
    RESUME("Resume", Icons.Rounded.Description, Icons.Outlined.Description),
    CAREER("Career", Icons.Rounded.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Mandatory App Check init with launch intent before UI/ViewModels/Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val prefsStore = remember(context) { PreferencesStore(context) }
            val localPrefs by prefsStore.preferences.collectAsStateWithLifecycle(
                initialValue = com.example.core.LocalAppPreferences()
            )
            val scope = rememberCoroutineScope()

            NextraSkillTheme(
                themeMode = localPrefs.themeMode,
                reducedMotion = localPrefs.reducedMotion
            ) {
                NextraAppRoot(
                    themeMode = localPrefs.themeMode,
                    uiLanguage = localPrefs.uiLanguage,
                    reducedMotion = localPrefs.reducedMotion,
                    graphicsQuality = localPrefs.graphicsQuality,
                    aiSpeedMode = localPrefs.aiSpeedMode,
                    voiceSettings = localPrefs.voiceSettings,
                    voiceRatings = localPrefs.voiceRatings,
                    memoryEnabled = localPrefs.memoryEnabled,
                    savedMemories = localPrefs.savedMemories,
                    onVoiceSettingsChange = { updated -> scope.launch { prefsStore.updateVoiceSettings(updated) } },
                    onRateVoiceTest = { key, stars -> scope.launch { prefsStore.setVoiceRating(key, stars) } },
                    onThemeChange = { mode -> scope.launch { prefsStore.setThemeMode(mode) } },
                    onUiLanguageChange = { lang -> scope.launch { prefsStore.setUiLanguage(lang) } },
                    onReducedMotionChange = { enabled -> scope.launch { prefsStore.setReducedMotion(enabled) } },
                    onGraphicsQualityChange = { q -> scope.launch { prefsStore.setGraphicsQuality(q) } },
                    onAiSpeedModeChange = { m -> scope.launch { prefsStore.setAiSpeedMode(m) } },
                    onSetMemoryEnabled = { enabled -> scope.launch { prefsStore.setMemoryEnabled(enabled) } },
                    onUpdateMemories = { items -> scope.launch { prefsStore.setSavedMemories(items) } }
                )
            }
        }
    }
}

@Composable
private fun NextraAppRoot(
    themeMode: String,
    uiLanguage: String,
    reducedMotion: Boolean,
    graphicsQuality: String,
    aiSpeedMode: String,
    voiceSettings: VoiceSettings,
    voiceRatings: Map<String, Int>,
    memoryEnabled: Boolean,
    savedMemories: List<String>,
    onVoiceSettingsChange: (VoiceSettings) -> Unit,
    onRateVoiceTest: (String, Int) -> Unit,
    onThemeChange: (String) -> Unit,
    onUiLanguageChange: (String) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onGraphicsQualityChange: (String) -> Unit,
    onAiSpeedModeChange: (String) -> Unit,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onUpdateMemories: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(!reducedMotion) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
        if (!reducedMotion) {
            delay(1100)
        }
        showSplash = false
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    AnimatedContent(
        targetState = Triple(showSplash, currentUser?.uid, currentUser != null),
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "root_state"
    ) { (splashing, uid, isSignedIn) ->
        when {
            splashing -> NextraBrandSplash()
            !isSignedIn || uid.isNullOrBlank() -> AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
            else -> key(uid) {
                NextraWorkspace(
                    currentUserId = uid,
                    themeMode = themeMode,
                    reducedMotion = reducedMotion,
                    graphicsQuality = graphicsQuality,
                    aiSpeedMode = aiSpeedMode,
                    voiceSettings = voiceSettings,
                    voiceRatings = voiceRatings,
                    memoryEnabled = memoryEnabled,
                    savedMemories = savedMemories,
                    onVoiceSettingsChange = onVoiceSettingsChange,
                    onRateVoiceTest = onRateVoiceTest,
                    onThemeChange = onThemeChange,
                    onUiLanguageChange = onUiLanguageChange,
                    uiLanguage = uiLanguage,
                    onReducedMotionChange = onReducedMotionChange,
                    onGraphicsQualityChange = onGraphicsQualityChange,
                    onAiSpeedModeChange = onAiSpeedModeChange,
                    onSetMemoryEnabled = onSetMemoryEnabled,
                    onUpdateMemories = onUpdateMemories,
                    onSignOut = {
                        signOutUser(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun NextraWorkspace(
    currentUserId: String,
    themeMode: String,
    reducedMotion: Boolean,
    graphicsQuality: String,
    aiSpeedMode: String,
    voiceSettings: VoiceSettings,
    voiceRatings: Map<String, Int>,
    memoryEnabled: Boolean,
    savedMemories: List<String>,
    onVoiceSettingsChange: (VoiceSettings) -> Unit,
    onRateVoiceTest: (String, Int) -> Unit,
    onThemeChange: (String) -> Unit,
    uiLanguage: String,
    onUiLanguageChange: (String) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onGraphicsQualityChange: (String) -> Unit,
    onAiSpeedModeChange: (String) -> Unit,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onUpdateMemories: (List<String>) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNextraExtras.current
    val db = remember(context) {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }
    val vm: NextraViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer { NextraViewModel(NextraRepository(db)) }
        }
    )

    val voiceEngine = remember(context) { NextraVoiceEngine(context) }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.shutdown() }
    }

    val playbackState by voiceEngine.playbackState.collectAsStateWithLifecycle()
    val engineVoicePhase by voiceEngine.voicePhase.collectAsStateWithLifecycle()
    val deviceVoices by voiceEngine.deviceVoices.collectAsStateWithLifecycle()
    val activeVoiceName by voiceEngine.activeVoiceName.collectAsStateWithLifecycle()
    val canResume by voiceEngine.canResume.collectAsStateWithLifecycle()
    val activeSentence by voiceEngine.activeSentence.collectAsStateWithLifecycle()
    val activeSentenceIndex by voiceEngine.activeSentenceIndex.collectAsStateWithLifecycle()
    val voiceTelemetry by voiceEngine.telemetry.collectAsStateWithLifecycle()
    val pendingVoiceFallback by voiceEngine.pendingFallbackPrompt.collectAsStateWithLifecycle()

    val profile by vm.profile.collectAsStateWithLifecycle()
    val characters by vm.characters.collectAsStateWithLifecycle()
    val lessons by vm.lessons.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val activeConvId by vm.activeConversationId.collectAsStateWithLifecycle()
    val activeMessages by vm.activeMessages.collectAsStateWithLifecycle()
    val interviews by vm.interviews.collectAsStateWithLifecycle()
    val activeInterview by vm.activeInterview.collectAsStateWithLifecycle()
    val activeInterviewMessages by vm.activeInterviewMessages.collectAsStateWithLifecycle()
    val resumes by vm.resumes.collectAsStateWithLifecycle()
    val documents by vm.documents.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val usageLogs by vm.usageLogs.collectAsStateWithLifecycle()
    val vmVoicePhase by vm.voicePhase.collectAsStateWithLifecycle()
    val effectiveVoicePhase = when {
        engineVoicePhase != VoicePhase.IDLE -> engineVoicePhase
        else -> vmVoicePhase
    }

    val lessonAiState by vm.lessonAiState.collectAsStateWithLifecycle()
    val chatAiState by vm.chatAiState.collectAsStateWithLifecycle()
    val interviewAiState by vm.interviewAiState.collectAsStateWithLifecycle()
    val resumeAiState by vm.resumeAiState.collectAsStateWithLifecycle()
    val atsResult by vm.atsResult.collectAsStateWithLifecycle()
    val careerAiState by vm.careerAiState.collectAsStateWithLifecycle()
    val documentAiState by vm.documentAiState.collectAsStateWithLifecycle()
    val studyPlanAiState by vm.studyPlanAiState.collectAsStateWithLifecycle()
    val doubtAiState by vm.doubtAiState.collectAsStateWithLifecycle()
    val liveCallMessages by vm.liveCallMessages.collectAsStateWithLifecycle()
    val liveCallAiState by vm.liveCallAiState.collectAsStateWithLifecycle()
    val problemAiState by vm.problemAiState.collectAsStateWithLifecycle()
    val codingAiState by vm.codingAiState.collectAsStateWithLifecycle()
    val examAiState by vm.examAiState.collectAsStateWithLifecycle()
    val examQuestions by vm.examQuestions.collectAsStateWithLifecycle()
    val researchAiState by vm.researchAiState.collectAsStateWithLifecycle()
    val studyPrefs by vm.studyPrefs.collectAsStateWithLifecycle()
    val studySessions by vm.studySessions.collectAsStateWithLifecycle()
    val studyAlarms by vm.studyAlarms.collectAsStateWithLifecycle()
    val studyNotes by vm.studyNotes.collectAsStateWithLifecycle()
    val studyTestResults by vm.studyTestResults.collectAsStateWithLifecycle()
    val studyTeacherMessages by vm.studyTeacherMessages.collectAsStateWithLifecycle()
    val studyTeacherAiState by vm.studyTeacherAiState.collectAsStateWithLifecycle()
    val codingProjects by vm.codingProjects.collectAsStateWithLifecycle()
    val codingStudioAiState by vm.codingStudioAiState.collectAsStateWithLifecycle()
    val codingStudioAiOutput by vm.codingStudioAiOutput.collectAsStateWithLifecycle()
    val savedCodes by vm.savedCodes.collectAsStateWithLifecycle()
    val codeVersions by vm.codeVersions.collectAsStateWithLifecycle()
    val codingProgress by vm.codingProgress.collectAsStateWithLifecycle()
    val codeFeedbackText by vm.codeFeedbackText.collectAsStateWithLifecycle()
    val codeFeedbackLoading by vm.codeFeedbackLoading.collectAsStateWithLifecycle()
    val connectionDiagnostics by vm.connectionDiagnostics.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        vm.attachCodeStore(context.filesDir)
    }
    val diagnosticsState by vm.diagnosticsState.collectAsStateWithLifecycle()
    val resumeMissingChecklist by vm.resumeMissingChecklist.collectAsStateWithLifecycle()
    val toast by vm.toastMessage.collectAsStateWithLifecycle()
    val syncError by vm.syncError.collectAsStateWithLifecycle()

    LaunchedEffect(aiSpeedMode) {
        vm.setPreferFastAi(aiSpeedMode == "FAST")
    }
    LaunchedEffect(memoryEnabled, savedMemories) {
        vm.setMemoryContext(memoryEnabled, savedMemories)
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var practiceSubTab by remember { mutableIntStateOf(0) } // 0=Talk, 1=Interview, 2=Voices, 3=Characters
    var careerSubTab by remember { mutableIntStateOf(0) } // 0=Coach, 1=Docs, 2=Account
    var showLiveCall by remember { mutableStateOf(false) }
    var showSmartHub by remember { mutableStateOf(false) }
    var smartHubInitialTab by remember { mutableIntStateOf(0) }
    var showStudyAcademy by remember { mutableStateOf(false) }
    var studyAcademyInitialTab by remember { mutableIntStateOf(0) }
    var showCodingStudio by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var liveAiSpeechDoneTick by remember { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }
    LaunchedEffect(syncError) {
        syncError?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearSyncError()
        }
    }

    // Back navigation across Admin Panel, Coding Studio, Study Academy, Live Call, Smart Hub, and secondary tabs back to Home
    BackHandler(enabled = showAdminPanel || showCodingStudio || showStudyAcademy || showLiveCall || showSmartHub || currentTab != MainTab.HOME || activeConvId != null || activeInterview != null) {
        when {
            showAdminPanel -> showAdminPanel = false
            showCodingStudio -> {
                vm.cancelCodingStudioAssistant()
                showCodingStudio = false
            }
            showStudyAcademy -> {
                vm.cancelStudyTeacher()
                voiceEngine.stop()
                showStudyAcademy = false
            }
            showLiveCall -> {
                vm.clearLiveCallSession()
                voiceEngine.stop()
                showLiveCall = false
            }
            showSmartHub -> {
                voiceEngine.stop()
                showSmartHub = false
            }
            currentTab == MainTab.PRACTICE && activeConvId != null -> vm.closeConversation()
            currentTab == MainTab.PRACTICE && activeInterview != null -> vm.exitActiveInterview()
            currentTab != MainTab.HOME -> currentTab = MainTab.HOME
        }
    }

    val activeTeacher = characters.firstOrNull { it.id == profile?.activeLanguageCharId }
        ?: characters.firstOrNull { it.id == "char_aria" }
        ?: NextraCatalog.defaultCharacters.first()
    val activeInterviewer = characters.firstOrNull { it.id == profile?.activeInterviewCharId }
        ?: characters.firstOrNull { it.id == "char_kai" }
        ?: NextraCatalog.defaultCharacters[1]
    val activePartner = characters.firstOrNull { it.id == profile?.activeChatCharId }
        ?: characters.firstOrNull { it.id == "char_nova" }
        ?: NextraCatalog.defaultCharacters[2]

    val teacherVoice = remember(voiceSettings.teacherVoiceId, deviceVoices) {
        voiceEngine.resolveProfile(voiceSettings.voiceIdFor(VoiceModuleSlot.TEACHER), VoiceGender.FEMALE)
    }
    val interviewerVoice = remember(voiceSettings.interviewerVoiceId, deviceVoices) {
        voiceEngine.resolveProfile(voiceSettings.voiceIdFor(VoiceModuleSlot.INTERVIEWER), VoiceGender.MALE)
    }
    val chatVoice = remember(voiceSettings.chatVoiceId, deviceVoices) {
        voiceEngine.resolveProfile(voiceSettings.voiceIdFor(VoiceModuleSlot.CHAT), VoiceGender.FEMALE)
    }

    fun speakTeacher(text: String, localeTag: String, pitch: Float, speed: Float) {
        voiceEngine.speak(
            text = text,
            profile = teacherVoice,
            settings = voiceSettings,
            localeOverride = localeTag,
            styleOverride = SpeakingStyle.TEACHER,
            pitchOverride = pitch,
            speedOverride = speed
        )
    }

    fun speakChat(text: String, localeTag: String, pitch: Float, speed: Float) {
        voiceEngine.speak(
            text = text,
            profile = chatVoice,
            settings = voiceSettings,
            localeOverride = localeTag,
            pitchOverride = pitch,
            speedOverride = speed
        )
    }

    fun speakInterview(text: String, localeTag: String, pitch: Float, speed: Float) {
        voiceEngine.speak(
            text = text,
            profile = interviewerVoice,
            settings = voiceSettings,
            localeOverride = localeTag,
            styleOverride = SpeakingStyle.INTERVIEWER,
            pitchOverride = pitch,
            speedOverride = speed
        )
    }

    val density = LocalDensity.current
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    val inActiveComposer = currentTab == MainTab.PRACTICE && (
        (practiceSubTab == 0 && activeConvId != null) ||
            (practiceSubTab == 1 && activeInterview != null && activeInterview?.status == "ACTIVE")
        )

    NextraAmbientBackground(graphicsQuality = graphicsQuality) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !showAdminPanel && !showCodingStudio && !showLiveCall && !showSmartHub && !showStudyAcademy && !imeOpen && !inActiveComposer) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && !showAdminPanel && !showCodingStudio && !showLiveCall && !showSmartHub && !showStudyAcademy) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        header = {
                            Box(modifier = Modifier.padding(vertical = 12.dp)) {
                                NextraLogoMark(size = 40.dp)
                            }
                        }
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (showLiveCall) {
                        LiveVoiceCallScreen(
                            messages = liveCallMessages,
                            aiState = liveCallAiState,
                            activeVoice = chatVoice,
                            voiceSettings = voiceSettings,
                            playbackState = playbackState,
                            voicePhase = effectiveVoicePhase,
                            telemetry = voiceTelemetry,
                            aiSpeechDoneTick = liveAiSpeechDoneTick,
                            onUpdateVoiceSettings = onVoiceSettingsChange,
                            onStartGreeting = { speaker, mode, langLabel, localeTag, style ->
                                vm.sendLiveVoiceGreeting(
                                    speakerName = speaker.displayName,
                                    speakerGender = speaker.gender.label,
                                    mode = mode,
                                    languageLabel = langLabel,
                                    onStreamVoiceStart = {
                                        voiceEngine.startStreamingSession(
                                            profile = speaker,
                                            settings = voiceSettings,
                                            localeOverride = localeTag,
                                            styleOverride = style,
                                            onQueueCompleted = { liveAiSpeechDoneTick++ }
                                        )
                                    },
                                    onStreamSentence = { s -> voiceEngine.enqueueSentence(s) },
                                    onStreamVoiceFinish = { voiceEngine.finishStreamingSession() }
                                )
                            },
                            onSendLiveTurn = { userText, speaker, mode, langLabel, localeTag, style ->
                                vm.sendLiveVoiceTurn(
                                    userText = userText,
                                    speakerName = speaker.displayName,
                                    speakerGender = speaker.gender.label,
                                    mode = mode,
                                    languageLabel = langLabel,
                                    onStreamVoiceStart = {
                                        voiceEngine.startStreamingSession(
                                            profile = speaker,
                                            settings = voiceSettings,
                                            localeOverride = localeTag,
                                            styleOverride = style,
                                            onQueueCompleted = { liveAiSpeechDoneTick++ }
                                        )
                                    },
                                    onStreamSentence = { s -> voiceEngine.enqueueSentence(s) },
                                    onStreamVoiceFinish = { voiceEngine.finishStreamingSession() }
                                )
                            },
                            onInterruptAndStop = {
                                vm.cancelActiveLiveCall()
                                voiceEngine.stop()
                            },
                            onEndCallClear = {
                                vm.clearLiveCallSession()
                                voiceEngine.stop()
                            },
                            onVoicePhaseChange = { vm.setVoicePhase(it) },
                            onOpenVoiceStudio = {
                                vm.clearLiveCallSession()
                                voiceEngine.stop()
                                showLiveCall = false
                                practiceSubTab = 2
                                currentTab = MainTab.PRACTICE
                            },
                            onBack = {
                                vm.clearLiveCallSession()
                                voiceEngine.stop()
                                showLiveCall = false
                            },
                            onReplayText = { text, speaker, localeTag, style ->
                                voiceEngine.speak(
                                    text = text,
                                    profile = speaker,
                                    settings = voiceSettings,
                                    localeOverride = localeTag,
                                    styleOverride = style
                                )
                            },
                            pendingVoiceFallback = pendingVoiceFallback,
                            onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                            onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                            onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() }
                        )
                    } else if (showAdminPanel) {
                        com.example.ui.screens.AdminPanelScreen(
                            signedInEmail = profile?.email ?: FirebaseAuth.getInstance().currentUser?.email,
                            connectionDiagnostics = connectionDiagnostics,
                            savedCodesCount = savedCodes.size,
                            lessonsCount = lessons.size,
                            interviewsCount = interviews.size,
                            studySessionsCount = studySessions.size,
                            deviceVoiceCount = deviceVoices.size,
                            onRefreshConnectionHealth = { vm.refreshConnectionHealth() },
                            onBack = { showAdminPanel = false }
                        )
                    } else if (showSmartHub) {
                        val hubSpeaking = playbackState == com.example.core.voice.VoicePlaybackState.SPEAKING || playbackState == com.example.core.voice.VoicePlaybackState.SYNTHESIZING
                        val hubStreamVoice = voiceSettings.autoSpeakReplies
                        SmartHubScreen(
                            initialTab = smartHubInitialTab,
                            explanationLanguage = profile?.explanationLanguage?.takeIf { it.isNotBlank() } ?: "English",
                            problemState = problemAiState,
                            codingState = codingAiState,
                            examState = examAiState,
                            examQuestions = examQuestions,
                            researchState = researchAiState,
                            onSolveText = { subj, q, lang ->
                                val loc = NextraCatalog.supportedLanguages.firstOrNull { it.name.equals(lang, true) }?.localeTag ?: voiceSettings.languageTag
                                vm.solveProblemText(
                                    subject = subj,
                                    question = q,
                                    explanationLanguage = lang,
                                    onStreamVoiceStart = if (hubStreamVoice) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = loc, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (hubStreamVoice) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (hubStreamVoice) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            onSolveImage = { bmp, q, lang ->
                                val loc = NextraCatalog.supportedLanguages.firstOrNull { it.name.equals(lang, true) }?.localeTag ?: voiceSettings.languageTag
                                vm.solveProblemImage(
                                    bitmap = bmp,
                                    question = q,
                                    explanationLanguage = lang,
                                    onStreamVoiceStart = if (hubStreamVoice) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = loc, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (hubStreamVoice) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (hubStreamVoice) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            onRunCoding = { lang, mode, input, explain ->
                                val loc = NextraCatalog.supportedLanguages.firstOrNull { it.name.equals(explain, true) }?.localeTag ?: voiceSettings.languageTag
                                vm.runCodingTask(
                                    language = lang,
                                    taskMode = mode,
                                    input = input,
                                    explanationLanguage = explain,
                                    onStreamVoiceStart = if (hubStreamVoice) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = loc, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (hubStreamVoice) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (hubStreamVoice) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            onGenerateExam = { cat, diff, explain, count -> vm.generateMockExam(cat, diff, explain, count) },
                            onRunResearch = { mode, input, explain ->
                                val loc = NextraCatalog.supportedLanguages.firstOrNull { it.name.equals(explain, true) }?.localeTag ?: voiceSettings.languageTag
                                vm.runResearchTask(
                                    mode = mode,
                                    input = input,
                                    explanationLanguage = explain,
                                    onStreamVoiceStart = if (hubStreamVoice) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = loc, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (hubStreamVoice) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (hubStreamVoice) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            onSaveToDocs = { docType, title, content -> vm.saveCloudDocument(docType, title, content) },
                            onSpeak = { text -> speakTeacher(text, voiceSettings.languageTag, voiceSettings.pitch, voiceSettings.teachingSpeed) },
                            onBack = {
                                voiceEngine.stop()
                                showSmartHub = false
                            },
                            voiceTelemetry = voiceTelemetry,
                            pendingVoiceFallback = pendingVoiceFallback,
                            onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                            onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                            onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() },
                            savedCodes = savedCodes,
                            codeFeedbackText = codeFeedbackText,
                            codeFeedbackLoading = codeFeedbackLoading,
                            onSavePracticeCode = { title, folder, langId, code, out, err, passed, total, status, qId, lessonTitle, asNew, note ->
                                vm.savePracticeCode(title, folder, langId, code, out, err, passed, total, status, qId, lessonTitle, asNew, note)
                            },
                            onRenameSavedCode = { id, name -> vm.renameSavedCode(id, name) },
                            onDeleteSavedCode = { id -> vm.deleteSavedCode(id) },
                            onRequestCodeFeedback = { ex, code, out, err -> vm.requestCodingFeedback(ex, code, out, err) },
                            onRecordCodingAttempt = { ex, passed, testsPassed -> vm.recordCodingAttempt(ex, passed, testsPassed) },
                            activeSentence = activeSentence,
                            isSpeaking = hubSpeaking,
                            autoSpeakLive = voiceSettings.autoSpeakReplies,
                            onToggleAutoSpeakLive = { onVoiceSettingsChange(voiceSettings.copy(autoSpeakReplies = !voiceSettings.autoSpeakReplies)) },
                            onStopSpeak = { voiceEngine.stop() }
                        )
                    } else if (showStudyAcademy) {
                        val studyLocale = NextraCatalog.supportedLanguages
                            .firstOrNull { it.name.equals(studyPrefs.explanationLanguage, ignoreCase = true) }
                            ?.localeTag ?: voiceSettings.languageTag
                        StudyAcademyScreen(
                            initialTab = studyAcademyInitialTab,
                            prefs = studyPrefs,
                            sessions = studySessions,
                            alarms = studyAlarms,
                            notes = studyNotes,
                            testResults = studyTestResults,
                            teacherMessages = studyTeacherMessages,
                            teacherAiState = studyTeacherAiState,
                            examState = examAiState,
                            examQuestions = examQuestions,
                            teacherVoice = teacherVoice,
                            voiceSettings = voiceSettings,
                            playbackState = playbackState,
                            voicePhase = effectiveVoicePhase,
                            activeSentence = activeSentence,
                            activeSentenceIndex = activeSentenceIndex,
                            canResume = canResume,
                            onUpdateVoiceSettings = onVoiceSettingsChange,
                            onSavePrefs = { vm.saveStudyPrefs(it) },
                            onAskTeacher = { subj, chapter, topic, mode, bmp ->
                                val streamAudio = voiceSettings.autoSpeakReplies
                                vm.askStudyTeacher(
                                    prefs = studyPrefs,
                                    teacherName = teacherVoice.displayName,
                                    teacherGender = teacherVoice.gender.label,
                                    subject = subj,
                                    chapter = chapter,
                                    topic = topic,
                                    mode = mode,
                                    attachedBitmap = bmp,
                                    onStreamVoiceStart = if (streamAudio) {
                                        {
                                            voiceEngine.startStreamingSession(
                                                profile = teacherVoice,
                                                settings = voiceSettings,
                                                localeOverride = studyLocale,
                                                styleOverride = SpeakingStyle.TEACHER,
                                                speedOverride = voiceSettings.teachingSpeed
                                            )
                                        }
                                    } else null,
                                    onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            onCancelTeacher = {
                                vm.cancelStudyTeacher()
                                voiceEngine.stop()
                            },
                            onClearTeacherChat = { vm.clearStudyTeacherChat() },
                            onSpeakSentences = { sentences, startIdx, speedOverride ->
                                voiceEngine.speakSentences(
                                    sentences = sentences,
                                    profile = teacherVoice,
                                    settings = voiceSettings,
                                    localeOverride = studyLocale,
                                    styleOverride = SpeakingStyle.TEACHER,
                                    speedOverride = speedOverride ?: voiceSettings.teachingSpeed,
                                    startIndex = startIdx
                                )
                            },
                            onPauseVoice = { voiceEngine.pauseOrInterrupt() },
                            onResumeVoice = { voiceEngine.resumeSpeaking() },
                            onStopVoice = { voiceEngine.stop() },
                            onRecordSession = { vm.recordStudySession(it) },
                            onDeleteSession = { vm.deleteStudyDocument(it, "Session deleted") },
                            onSaveAlarm = { alarm, onSaved -> vm.saveStudyAlarm(alarm, onSaved) },
                            onDeleteAlarm = { vm.deleteStudyAlarm(it.docId) },
                            onSaveNote = { vm.saveStudyNote(it) },
                            onDeleteNote = { vm.deleteStudyDocument(it, "Note deleted") },
                            onGenerateTest = { cat, diff, lang -> vm.generateMockExam(cat, diff, lang, count = 5) },
                            onRecordTestResult = { vm.recordStudyTestResult(it) },
                            onSpeakText = { text, speedOverride ->
                                voiceEngine.speak(
                                    text = text,
                                    profile = teacherVoice,
                                    settings = voiceSettings,
                                    localeOverride = studyLocale,
                                    styleOverride = SpeakingStyle.TEACHER,
                                    speedOverride = speedOverride ?: voiceSettings.teachingSpeed
                                )
                            },
                            onBack = {
                                vm.cancelStudyTeacher()
                                voiceEngine.stop()
                                showStudyAcademy = false
                            },
                            savedCodes = savedCodes,
                            codeFeedbackText = codeFeedbackText,
                            codeFeedbackLoading = codeFeedbackLoading,
                            onSavePracticeCode = { title, folder, langId, code, out, err, passed, total, status, qId, lessonTitle, asNew, note ->
                                vm.savePracticeCode(title, folder, langId, code, out, err, passed, total, status, qId, lessonTitle, asNew, note)
                            },
                            onRenameSavedCode = { id, name -> vm.renameSavedCode(id, name) },
                            onDeleteSavedCode = { id -> vm.deleteSavedCode(id) },
                            onRequestCodeFeedback = { ex, code, out, err -> vm.requestCodingFeedback(ex, code, out, err) },
                            onRecordCodingAttempt = { ex, passed, testsPassed -> vm.recordCodingAttempt(ex, passed, testsPassed) },
                            voiceTelemetry = voiceTelemetry,
                            pendingVoiceFallback = pendingVoiceFallback,
                            onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                            onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                            onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() }
                        )
                    } else if (showCodingStudio) {
                        CodingStudioScreen(
                            projects = codingProjects,
                            aiState = codingStudioAiState,
                            aiOutput = codingStudioAiOutput,
                            onSaveProject = { vm.saveCodingProject(it) },
                            onDeleteProject = { vm.deleteCodingProject(it) },
                            onAskAi = { mode, proj, file, err, instr ->
                                vm.askCodingStudioAssistant(mode, proj, file, err, instr)
                            },
                            onCancelAi = { vm.cancelCodingStudioAssistant() },
                            onBack = {
                                vm.cancelCodingStudioAssistant()
                                showCodingStudio = false
                            },
                            onShowMessage = { vm.showInfoToast(it) },
                            savedCodes = savedCodes,
                            codeVersions = codeVersions,
                            codingProgress = codingProgress,
                            codeFeedbackText = codeFeedbackText,
                            codeFeedbackLoading = codeFeedbackLoading,
                            onSavePracticeCode = { title, folder, langId, code, out, err, passed, total, status, qId, lessonTitle, asNew, note ->
                                vm.savePracticeCode(title, folder, langId, code, out, err, passed, total, status, qId, lessonTitle, asNew, note)
                            },
                            onRenameSavedCode = { id, name -> vm.renameSavedCode(id, name) },
                            onDeleteSavedCode = { id -> vm.deleteSavedCode(id) },
                            onRestoreVersion = { item, ver -> vm.restoreCodeVersion(item, ver) },
                            onResolveConflict = { item, choice -> vm.resolveCodeSyncConflict(item, choice) },
                            onRequestCodeFeedback = { ex, code, out, err -> vm.requestCodingFeedback(ex, code, out, err) },
                            onRecordCodingAttempt = { ex, passed, testsPassed -> vm.recordCodingAttempt(ex, passed, testsPassed) },
                            onExportCodesBackup = { vm.exportSavedCodesBackupJson() }
                        )
                    } else when (currentTab) {
                        MainTab.HOME -> DashboardScreen(
                            profile = profile,
                            lessons = lessons,
                            interviews = interviews,
                            resumes = resumes,
                            usageCount = usageLogs.size,
                            onOpenAcademy = { currentTab = MainTab.ACADEMY },
                            onOpenChat = { practiceSubTab = 0; currentTab = MainTab.PRACTICE },
                            onOpenInterview = { practiceSubTab = 1; currentTab = MainTab.PRACTICE },
                            onOpenVoiceStudio = { practiceSubTab = 2; currentTab = MainTab.PRACTICE },
                            onOpenCharacters = { practiceSubTab = 3; currentTab = MainTab.PRACTICE },
                            onOpenResume = { currentTab = MainTab.RESUME },
                            onOpenCareer = { careerSubTab = 0; currentTab = MainTab.CAREER },
                            onOpenDocs = { careerSubTab = 1; currentTab = MainTab.CAREER },
                            onOpenLiveCall = { showLiveCall = true },
                            onOpenSmartHub = { tabIdx ->
                                smartHubInitialTab = tabIdx
                                showSmartHub = true
                            },
                            onOpenStudyAcademy = { tabIdx ->
                                studyAcademyInitialTab = tabIdx
                                showStudyAcademy = true
                            },
                            onOpenCodingStudio = { showCodingStudio = true }
                        )

                        MainTab.ACADEMY -> AcademyScreen(
                            profile = profile,
                            lessons = lessons,
                            activeTeacher = activeTeacher,
                            aiState = lessonAiState,
                            teacherVoice = teacherVoice,
                            voiceSettings = voiceSettings,
                            deviceVoices = deviceVoices,
                            playbackState = playbackState,
                            voicePhase = effectiveVoicePhase,
                            canResume = canResume,
                            telemetry = voiceTelemetry,
                            onUpdateVoiceSettings = onVoiceSettingsChange,
                            onPreviewVoice = { vp -> voiceEngine.previewVoice(vp, voiceSettings) },
                            onInterruptVoice = { voiceEngine.pauseOrInterrupt() },
                            onResumeVoice = { voiceEngine.resumeSpeaking() },
                            onStopVoice = { voiceEngine.stop() },
                            onGenerateLesson = { tLang, eLang, cefr, topic, onCreated ->
                                vm.generateLanguageLesson(tLang, eLang, cefr, topic, onCreated)
                            },
                            onCompleteLesson = { id, right -> vm.markLessonCompleted(id, right) },
                            onExplainSimpler = { vm.explainWordEvenSimpler(it) },
                            onSpeak = ::speakTeacher,
                            onSavePreferences = { tLang, eLang, cefr ->
                                vm.updateProfile(
                                    mapOf(
                                        "targetLanguage" to tLang,
                                        "explanationLanguage" to eLang,
                                        "cefrLevel" to cefr
                                    )
                                )
                            },
                            doubtAiState = doubtAiState,
                            onAskDoubt = { subj, q, expLang ->
                                val loc = NextraCatalog.supportedLanguages.firstOrNull { it.name.equals(expLang, true) }?.localeTag ?: voiceSettings.languageTag
                                val streamAudio = voiceSettings.autoSpeakReplies
                                vm.askTeacherDoubt(
                                    subject = subj,
                                    question = q,
                                    explanationLanguage = expLang,
                                    onStreamVoiceStart = if (streamAudio) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = loc, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            activeSentence = activeSentence,
                            pendingVoiceFallback = pendingVoiceFallback,
                            onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                            onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                            onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() }
                        )

                        MainTab.PRACTICE -> Column(modifier = Modifier.fillMaxSize()) {
                            PrimaryTabRow(
                                selectedTabIndex = practiceSubTab,
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Tab(selected = practiceSubTab == 0, onClick = { practiceSubTab = 0 }, text = { Text("Talk") })
                                Tab(selected = practiceSubTab == 1, onClick = { practiceSubTab = 1 }, text = { Text("Interview") })
                                Tab(selected = practiceSubTab == 2, onClick = { practiceSubTab = 2 }, text = { Text("Voices") })
                                Tab(selected = practiceSubTab == 3, onClick = { practiceSubTab = 3 }, text = { Text("Characters") })
                            }
                            when (practiceSubTab) {
                                0 -> ChatStudioView(
                                    conversations = conversations,
                                    activeConversationId = activeConvId,
                                    messages = activeMessages,
                                    characters = characters,
                                    defaultCharacter = activePartner,
                                    aiState = chatAiState,
                                    voicePhase = effectiveVoicePhase,
                                    chatVoice = chatVoice,
                                    voiceSettings = voiceSettings,
                                    deviceVoices = deviceVoices,
                                    playbackState = playbackState,
                                    canResume = canResume,
                                    telemetry = voiceTelemetry,
                                    onUpdateVoiceSettings = onVoiceSettingsChange,
                                    onPreviewVoice = { vp -> voiceEngine.previewVoice(vp, voiceSettings) },
                                    onVoicePhaseChange = { vm.setVoicePhase(it) },
                                    onStartConversation = { ch, sc, lang -> vm.startNewConversation(ch, sc, lang) },
                                    onOpenConversation = { vm.openConversation(it) },
                                    onCloseConversation = { vm.closeConversation() },
                                    onSendMessage = { cid, ch, lang, sc, txt, tips ->
                                        val langLocale = NextraCatalog.supportedLanguages.firstOrNull { it.name == lang }?.localeTag ?: voiceSettings.languageTag
                                        val streamAudio = voiceSettings.autoSpeakReplies
                                        vm.sendChatMessage(
                                            conversationId = cid,
                                            character = ch,
                                            language = lang,
                                            scenario = sc,
                                            userText = txt,
                                            includeGrammarTips = tips,
                                            onStreamVoiceStart = if (streamAudio) {
                                                { voiceEngine.startStreamingSession(chatVoice, voiceSettings, localeOverride = langLocale) }
                                            } else null,
                                            onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                            onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                        )
                                    },
                                    onCancelAi = {
                                        vm.cancelActiveChat()
                                        voiceEngine.stop()
                                    },
                                    onRegenerateLast = { cid, ch, lang, sc, tips ->
                                        val langLocale = NextraCatalog.supportedLanguages.firstOrNull { it.name == lang }?.localeTag ?: voiceSettings.languageTag
                                        val streamAudio = voiceSettings.autoSpeakReplies
                                        vm.regenerateLastChatReply(
                                            conversationId = cid,
                                            character = ch,
                                            language = lang,
                                            scenario = sc,
                                            includeGrammarTips = tips,
                                            onStreamVoiceStart = if (streamAudio) {
                                                { voiceEngine.startStreamingSession(chatVoice, voiceSettings, localeOverride = langLocale) }
                                            } else null,
                                            onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                            onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                        )
                                    },
                                    onDeleteConversation = { vm.deleteConversation(it) },
                                    onSpeak = ::speakChat,
                                    onInterruptSpeak = { voiceEngine.pauseOrInterrupt() },
                                    onResumeSpeak = { voiceEngine.resumeSpeaking() },
                                    onStopSpeak = { voiceEngine.stop() },
                                    activeSentence = activeSentence,
                                    pendingVoiceFallback = pendingVoiceFallback,
                                    onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                                    onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                                    onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() }
                                )

                                1 -> InterviewStudioView(
                                    interviews = interviews,
                                    activeInterview = activeInterview,
                                    liveMessages = activeInterviewMessages,
                                    interviewer = activeInterviewer,
                                    aiState = interviewAiState,
                                    voicePhase = effectiveVoicePhase,
                                    interviewerVoice = interviewerVoice,
                                    voiceSettings = voiceSettings,
                                    deviceVoices = deviceVoices,
                                    playbackState = playbackState,
                                    canResume = canResume,
                                    telemetry = voiceTelemetry,
                                    onUpdateVoiceSettings = onVoiceSettingsChange,
                                    onPreviewVoice = { vp -> voiceEngine.previewVoice(vp, voiceSettings) },
                                    onVoicePhaseChange = { vm.setVoicePhase(it) },
                                    onInterruptSpeak = { voiceEngine.pauseOrInterrupt() },
                                    onResumeSpeak = { voiceEngine.resumeSpeaking() },
                                    onStopSpeak = { voiceEngine.stop() },
                                    onStartInterview = { role, cat, type, diff, dur, consent, jd ->
                                        val streamAudio = voiceSettings.autoSpeakReplies
                                        vm.startInterviewSession(
                                            roleTitle = role,
                                            category = cat,
                                            interviewType = type,
                                            difficulty = diff,
                                            durationMinutes = dur,
                                            recordingConsent = consent,
                                            jobDescription = jd,
                                            interviewer = activeInterviewer,
                                            onStreamVoiceStart = if (streamAudio) {
                                                { voiceEngine.startStreamingSession(interviewerVoice, voiceSettings, localeOverride = voiceSettings.languageTag, styleOverride = SpeakingStyle.INTERVIEWER) }
                                            } else null,
                                            onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                            onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                        )
                                    },
                                    onSendAnswer = { ans ->
                                        val streamAudio = voiceSettings.autoSpeakReplies
                                        vm.sendInterviewAnswer(
                                            answerText = ans,
                                            interviewer = activeInterviewer,
                                            onStreamVoiceStart = if (streamAudio) {
                                                { voiceEngine.startStreamingSession(interviewerVoice, voiceSettings, localeOverride = voiceSettings.languageTag, styleOverride = SpeakingStyle.INTERVIEWER) }
                                            } else null,
                                            onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                            onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                        )
                                    },
                                    onCancelAi = {
                                        vm.cancelActiveInterview()
                                        voiceEngine.stop()
                                    },
                                    onRegenerateLast = {
                                        val streamAudio = voiceSettings.autoSpeakReplies
                                        vm.regenerateLastInterviewQuestion(
                                            interviewer = activeInterviewer,
                                            onStreamVoiceStart = if (streamAudio) {
                                                { voiceEngine.startStreamingSession(interviewerVoice, voiceSettings, localeOverride = voiceSettings.languageTag, styleOverride = SpeakingStyle.INTERVIEWER) }
                                            } else null,
                                            onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                            onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                        )
                                    },
                                    onFinishEvaluate = { vm.finishAndEvaluateInterview() },
                                    onExitInterview = { vm.exitActiveInterview() },
                                    onSpeak = ::speakInterview,
                                    onBuildStudyPlan = { role ->
                                        val streamAudio = voiceSettings.autoSpeakReplies
                                        vm.generateStudyPlan(
                                            focusArea = role,
                                            onStreamVoiceStart = if (streamAudio) {
                                                { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = voiceSettings.languageTag, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                            } else null,
                                            onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                            onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                        )
                                        careerSubTab = 0
                                        currentTab = MainTab.CAREER
                                    },
                                    activeSentence = activeSentence,
                                    pendingVoiceFallback = pendingVoiceFallback,
                                    onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                                    onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                                    onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() }
                                )

                                2 -> VoiceStudioView(
                                    voiceSettings = voiceSettings,
                                    deviceVoices = deviceVoices,
                                    playbackState = playbackState,
                                    voicePhase = effectiveVoicePhase,
                                    activeVoiceName = activeVoiceName,
                                    canResume = canResume,
                                    telemetry = voiceTelemetry,
                                    voiceRatings = voiceRatings,
                                    pendingFallback = pendingVoiceFallback,
                                    onUpdateSettings = onVoiceSettingsChange,
                                    onPreviewVoice = { vp -> voiceEngine.previewVoice(vp, voiceSettings) },
                                    onRunQualityTest = { tc, vp ->
                                        voiceEngine.speak(
                                            text = tc.sampleText,
                                            profile = vp,
                                            settings = voiceSettings,
                                            localeOverride = tc.localeTag,
                                            testCaseId = tc.id
                                        )
                                    },
                                    onRateQualityTest = onRateVoiceTest,
                                    onConfirmFallback = { voiceEngine.confirmFallbackToDevice() },
                                    onRetryFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                                    onDismissFallback = { voiceEngine.dismissPendingFallback() },
                                    onInterrupt = { voiceEngine.pauseOrInterrupt() },
                                    onResume = { voiceEngine.resumeSpeaking() },
                                    onStop = { voiceEngine.stop() },
                                    onRefreshDeviceVoices = { voiceEngine.refreshDeviceVoices() },
                                    onLiveVolumeChange = { vol -> voiceEngine.updateVolume(vol) }
                                )

                                else -> CharacterStudioView(
                                    profile = profile,
                                    characters = characters,
                                    onSaveCharacter = { vm.saveCharacter(it) },
                                    onToggleFavorite = { vm.toggleFavorite(it) },
                                    onDeleteCharacter = { vm.deleteCharacter(it) },
                                    onAssignRole = { key, id -> vm.updateProfile(mapOf(key to id)) },
                                    onPreviewVoice = { name, pitch, speed ->
                                        val isMale = name.contains("kai", true) || name.contains("arjun", true) || name.contains("vikram", true)
                                        val sampleProfile = voiceEngine.resolveProfile(
                                            if (isMale) voiceSettings.interviewerVoiceId else voiceSettings.teacherVoiceId,
                                            if (isMale) VoiceGender.MALE else VoiceGender.FEMALE
                                        )
                                        voiceEngine.speak(
                                            text = "Hello, I am $name from NEXTRA SKILL. Let's practice naturally together!",
                                            profile = sampleProfile,
                                            settings = voiceSettings,
                                            pitchOverride = pitch,
                                            speedOverride = speed
                                        )
                                    }
                                )
                            }
                        }

                        MainTab.RESUME -> ResumeStudioScreen(
                            profile = profile,
                            resumes = resumes,
                            aiState = resumeAiState,
                            atsResult = atsResult,
                            onSaveResume = { vm.saveResume(it) },
                            onDeleteResume = { vm.deleteResume(it) },
                            onImproveSummary = { r, cb -> vm.aiImproveResumeSummary(r, cb) },
                            onAnalyzeAts = { r, jd, cb -> vm.analyzeResumeAts(r, jd, cb) },
                            onImproveExperience = { r, cb -> vm.aiImproveResumeExperience(r, cb) },
                            onBuildCompleteResume = { role, lvl, facts, tpl, cb ->
                                vm.aiBuildCompleteResume(role, lvl, facts, tpl, cb)
                            },
                            missingChecklist = resumeMissingChecklist
                        )

                        MainTab.CAREER -> CareerAndProfileScreen(
                            initialTab = careerSubTab,
                            profile = profile,
                            goals = goals,
                            documents = documents,
                            usageLogs = usageLogs,
                            careerAiState = careerAiState,
                            documentAiState = documentAiState,
                            themeMode = themeMode,
                            reducedMotion = reducedMotion,
                            onThemeChange = onThemeChange,
                            onReducedMotionChange = onReducedMotionChange,
                            onUpdateProfile = { vm.updateProfile(it) },
                            onGenerateCareerPlan = { bg, role ->
                                val streamAudio = voiceSettings.autoSpeakReplies
                                vm.generateCareerPlan(
                                    currentBackground = bg,
                                    targetRole = role,
                                    onStreamVoiceStart = if (streamAudio) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = voiceSettings.languageTag, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            onSaveGoal = { vm.saveGoal(it) },
                            onDeleteGoal = { vm.deleteGoal(it) },
                            onGenerateDocument = { type, title, facts, cb -> vm.generateStudioDocument(type, title, facts, cb) },
                            onExportAllData = { cb -> vm.exportAllData(cb) },
                            onDeleteAccountData = { vm.deleteAllData(onDone = onSignOut) },
                            onSignOut = onSignOut,
                            interviews = interviews,
                            lessons = lessons,
                            studyPlanAiState = studyPlanAiState,
                            onGenerateStudyPlan = { focus ->
                                val streamAudio = voiceSettings.autoSpeakReplies
                                vm.generateStudyPlan(
                                    focusArea = focus,
                                    onStreamVoiceStart = if (streamAudio) {
                                        { voiceEngine.startStreamingSession(teacherVoice, voiceSettings, localeOverride = voiceSettings.languageTag, styleOverride = SpeakingStyle.TEACHER, speedOverride = voiceSettings.teachingSpeed) }
                                    } else null,
                                    onStreamSentence = if (streamAudio) { s -> voiceEngine.enqueueSentence(s) } else null,
                                    onStreamVoiceFinish = if (streamAudio) { { voiceEngine.finishStreamingSession() } } else null
                                )
                            },
                            graphicsQuality = graphicsQuality,
                            onGraphicsQualityChange = onGraphicsQualityChange,
                            diagnosticsState = diagnosticsState,
                            onRunAiDiagnostics = { vm.runAiDiagnostics() },
                            onRetrySync = { vm.retrySyncProfile() },
                            deviceVoiceCount = deviceVoices.size,
                            ttsReady = voiceEngine.isDeviceTtsReady(),
                            memoryEnabled = memoryEnabled,
                            savedMemories = savedMemories,
                            onSetMemoryEnabled = onSetMemoryEnabled,
                            onUpdateMemories = onUpdateMemories,
                            onSaveRoadmapToDocs = { title, content ->
                                vm.saveCloudDocument("Career Roadmap", title, content)
                            },
                            uiLanguage = uiLanguage,
                            onUiLanguageChange = onUiLanguageChange,
                            connectionDiagnostics = connectionDiagnostics,
                            onRefreshConnectionHealth = { vm.refreshConnectionHealth() },
                            onOpenAdminPanel = { showAdminPanel = true },
                            onSpeakRoadmap = { text -> speakTeacher(text, voiceSettings.languageTag, voiceSettings.pitch, voiceSettings.teachingSpeed) },
                            activeSentence = activeSentence,
                            isSpeaking = playbackState == com.example.core.voice.VoicePlaybackState.SPEAKING || playbackState == com.example.core.voice.VoicePlaybackState.SYNTHESIZING,
                            autoSpeakLive = voiceSettings.autoSpeakReplies,
                            onToggleAutoSpeakLive = { onVoiceSettingsChange(voiceSettings.copy(autoSpeakReplies = !voiceSettings.autoSpeakReplies)) },
                            onStopSpeak = { voiceEngine.stop() },
                            voiceTelemetry = voiceTelemetry,
                            pendingVoiceFallback = pendingVoiceFallback,
                            onRetryVoiceFallback = { voiceEngine.retryPendingFallback(voiceSettings) },
                            onConfirmDeviceFallback = { voiceEngine.confirmFallbackToDevice() },
                            onDismissVoiceFallback = { voiceEngine.dismissPendingFallback() }
                        )
                    }
                }
            }
        }
        }
    }
}
