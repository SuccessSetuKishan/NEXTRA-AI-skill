# NEXTRA SKILL — Architecture Audit & Feature Status Matrix

**Product:** NEXTRA SKILL by NEXTRA AI  
**Android Package:** `com.aistudio.nextraskill.vxkrmq`  
**Runtime Scope:** Android APK (Kotlin + Jetpack Compose + Material 3)  
**Audit Date:** 2026-12-30

---

## 1. Existing Module Inventory

| Layer | File(s) | Purpose |
| :--- | :--- | :--- |
| Entry & Shell | `MainActivity.kt` | Edge-to-edge M3 scaffold, adaptive `NavigationBar`/`NavigationRail`, App Check init, Google Sign-In gate, BackHandler routing. |
| Core / Config | `AppCheckInit.kt`, `PreferencesStore.kt`, `VoiceAndExportHelpers.kt`, `PerformanceMonitor.kt` | App Check initialization, DataStore local prefs (theme, speed, voice settings, ratings), PDF/DOCX/ZIP exporters via `FileProvider`. |
| Voice Engine | `core/voice/VoiceModels.kt`, `NextraVoiceEngine.kt`, `GeminiAiTtsProvider.kt`, `AndroidDeviceTtsProvider.kt`, `NextraSttProvider.kt`, `SentenceStreamBuffer.kt` | Dual-provider TTS (`gemini-3.1-flash-tts-preview` + Android on-device TTS), streaming sentence queue, explicit `VoiceFallbackMode`, 12 speaking styles, STT input. |
| Study Core | `core/study/StudyAlarmScheduler.kt`, `StudyAlarmReceiver.kt` | Idle-safe Android `AlarmManager.setAndAllowWhileIdle` reminders with snooze and `POST_NOTIFICATIONS` permission check. |
| Data & AI | `data/Models.kt`, `StudyAcademyModels.kt`, `CodingStudioModels.kt`, `NextraRepository.kt`, `NextraAiEngine.kt` | Firestore models & owner-only queries, Study Academy records, Coding Studio 24-language matrix/templates/bundler/syntax checker, Firebase AI Logic streaming engine. |
| State | `viewmodel/NextraViewModel.kt` | Lifecycle-aware `StateFlow` state management across Chat, Interview, Resume, Academy, Study Academy, Coding Studio, Career, and Usage. |
| UI Screens | `DashboardScreen.kt`, `AuthScreen.kt`, `StudyAcademyScreen.kt`, `StudyToolsTabs.kt`, `CodingStudioScreen.kt`, `CodingEditorComponents.kt`, `VoiceStudioView.kt`, `LiveVoiceCallScreen.kt`, `ChatStudioView.kt`, `InterviewStudioView.kt`, `ResumeStudioScreen.kt`, `AcademyScreen.kt`, `SmartHubScreen.kt`, `CareerAndProfileScreen.kt` | Full Material 3 dark/light UI with `48.dp` touch targets and IME-safe layouts. |

---

## 2. Security & Policy Audit

- **Firestore Isolation (`firestore.rules`):** Strict owner-only rules under `users/{userId}` for `characters`, `lessons`, `conversations/messages`, `interviews`, `resumes`, `documents`, `goals`, and `usage`.
  - `documents` enforces `docType <= 80`, `title <= 160`, `content <= 25,000` chars, `factsInput <= 8,000` chars.
  - Coding Studio projects reuse `docType = "CODING_PROJECT"` and enforce a client-side `24,500`-char ceiling so **zero Firestore rule changes** are required.
- **Hardcoded Credentials Check:** Clean — zero hardcoded passwords (`30.kp.2026` removed), zero `GEMINI_API_KEY` REST calls, zero `signInAnonymously()`, zero `signInWithEmailAndPassword()`.
- **Sandboxed WebView (`CodingEditorComponents.kt`):**
  - `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`.
  - `domStorageEnabled = false`, `setSupportMultipleWindows(false)`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`.
  - **Zero** `@JavascriptInterface` bridges exposed.
  - `shouldOverrideUrlLoading` blocks `file://`, `content://`, and external redirects.
  - Loaded originlessly via `loadDataWithBaseURL(null, bundledHtml, "text/html", "UTF-8", null)`.
- **Zip Slip Prevention (`NextraExporter.sanitizeZipEntryPath`):** Rejects `..`, leading `/`, backslashes, and null bytes before creating ZIP entries.
- **Untrusted Code Execution:** Zero `Runtime.exec` or `ProcessBuilder`. Non-web languages are never executed inside the Android process.
- **Admin Login Discretion:** Discreet logo tap on `AuthScreen.kt` opens a separate Admin Login dialog. No Admin Panel entry points exist in the standard user dashboard or profile. Client-side credential bypass is intentionally omitted — real backend authentication is required (see `BACKEND_AND_SANDBOX_SPEC.md`).
- **Play Policy Compliance:** Uses Android Photo Picker (`PickVisualMedia`) with zero broad storage permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`).

---

## 3. Voice System Diagnosis

1. **Robotic Fallback Root Cause:** Previously, when cloud neural TTS (`gemini-3.1-flash-tts-preview`) failed (e.g., invalid App Check token or network error), `NextraVoiceEngine` silently fell back to Android on-device TTS.
2. **Fix Applied:** Introduced user-selectable `VoiceFallbackMode`:
   - `ASK_FIRST` (default) — surfaces exact error message and asks user to **Use On-Device Backup**, **Retry Neural**, or **Dismiss**.
   - `AUTO_BACKUP` — switches to on-device TTS with a visible notice banner.
   - `NEURAL_ONLY` — disables robotic backup entirely and surfaces exact error.
3. **Pacing & Voice Quality:** Default conversation speed `1.00x`, Study Academy teaching speed `0.95x`, pure `1.00f` `PlaybackParams` near normal speeds (`0.80x..1.08x`), 12 speaking styles including `Emotional`, `Empathetic`, `Enthusiastic`, `Educational`, and `Interview Pro`, `Coding` module slot, and persisted 1–5 star ratings in the Voice Quality Test Lab.
4. **Active Blocker:** User **declined** Firebase re-provisioning in the previous turn. Until Firebase App Check / AI Logic is approved and active, cloud Gemini chat and neural TTS will report `"Firebase App Check token is invalid"` and trigger the explicit `ASK_FIRST` prompt.

---

## 4. Feature Status Matrix

| Feature | Status | Notes |
| :--- | :--- | :--- |
| Advanced Coding Studio IDE (Files, Templates, Editor, Highlighting, Undo/Redo, Search/Replace, Symbol Bar) | **Complete** | Persists via owner-only `documents` (`CODING_PROJECT`). |
| Coding Studio Live HTML/CSS/JS Preview + JS Console Capture + Viewport Switcher | **Complete** | Originless sandboxed `WebView` with local CSS/JS bundling. |
| Coding Studio Syntax Checks (JSON, brackets, quotes, HTML/XML tags) | **Complete** | Real on-device checks with line numbers. |
| Coding Studio ZIP Export | **Complete** | Real `ZipOutputStream` + `FileProvider` + Zip Slip guard. |
| Coding Studio AI Tutor / Debugger w/ Explicit Diff Apply | **Complete (Code)** / *Blocked by App Check* | Requires active Firebase AI Logic token to return live AI replies. |
| Non-web Language Execution (Python, Java, Kotlin, C/C++, Rust, Go, SQL, etc.) | **Backend Required** | Honestly flagged `SANDBOX REQUIRED` in 24-language matrix. |
| Voice Styles (12), Fallback Modes, Coding Slot, 1–5 Quality Lab Ratings | **Complete** | Persisted via DataStore; never silently masks neural TTS errors. |
| Study Academy + Pomodoro 25/5 Focus Mode + PDF / DOCX / TXT Export | **Complete** | Real OOXML `.docx` export and real countdown timer. |
| Cloud Gemini AI Chat / Study Teacher / Live Voice Call | **Blocked by App Check** | User declined Firebase setup; re-enable when ready. |
| Super Admin RBAC Panel (Server-side Auth + Forced Password Rotation) | **Backend Required** | UI dialog exists on logo tap; backend API not deployed here. |
| Web App & Windows Desktop App (`.exe`/`.msix`) | **Not Supported in Runtime** | AI Studio Android environment builds Android APK only. |
