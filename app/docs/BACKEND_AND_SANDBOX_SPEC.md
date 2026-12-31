# NEXTRA SKILL — Backend, Code Sandbox & Multi-Platform Specification

**Company:** NEXTRA AI  
**Product:** NEXTRA SKILL

This document honestly specifies the server-side services and multi-platform targets that **cannot** run inside an Android-only APK or inside this AI Studio Android build runtime.

---

## 1. Isolated Multi-Language Code Execution Sandbox API

Never compile or execute untrusted user code (Python, Java, Kotlin, C/C++, Rust, Go, PHP, Ruby, C#, Node.js, SQL, Bash, PowerShell, Dart) inside the Android app process.

### Required Architecture
- **Orchestrator:** Dedicated stateless API gateway (e.g., Cloud Run / Kubernetes) authenticating requests with verified **Firebase Auth ID tokens** (short-lived, per-user rate-limited).
- **Worker Isolation:** Rootless **Docker / gVisor / Firecracker microVMs** per execution job:
  - `--network=none` (zero outbound internet or internal VPC access)
  - `--read-only` root filesystem + tiny ephemeral `tmpfs` `/workspace`
  - Strict cgroups limits: `0.5 vCPU`, `256 MB RAM`, `100 PIDs`, `5s–10s wall timeout`, `64 KB stdout/stderr cap`
  - Drop all Linux capabilities (`--cap-drop=ALL`, `no-new-privileges`)
  - Auto-destroy container immediately after returning exit code and logs

### Suggested Contract (`POST /v1/sandbox/run`)
```json
// Request
{
  "languageId": "python",
  "entryFile": "main.py",
  "files": [{ "path": "main.py", "content": "print('hello')" }],
  "stdin": ""
}
```
```json
// Response
{
  "status": "OK | TIMEOUT | COMPILE_ERROR | RUNTIME_ERROR | RATE_LIMITED",
  "exitCode": 0,
  "stdout": "hello\n",
  "stderr": "",
  "durationMs": 142
}
```

---

## 2. Backend-Secured Super Admin RBAC & Forced Password Rotation

Client-side admin passwords inside APK bytecode are trivially reverse-engineered and are **strictly prohibited**.

### Email Spelling Discrepancy Flag
- Session account email observed in workspace metadata: **`codewrites.kpdev@gmail.com`**
- Master prompt text cited: **`codewrotes.kpdev@gmail.com`**
- **Action Required:** Confirm the exact authoritative Super Admin email before provisioning backend allowlists or custom claims.

### Required Backend Design
1. **Identity & Verification:** Verify Google ID token server-side (`firebase-admin` / `google-auth-library`) AND require a second backend-verified admin credential hashed with **Argon2id** (or bcrypt cost >= 12) stored exclusively in a server database / Secret Manager.
2. **Role Claim:** Issue a Firebase Custom Claim `{ "role": "super_admin" }` exclusively from the backend admin service.
3. **Forced First-Login Rotation:** Set `mustRotatePassword = true` in the server `admin_accounts` table; reject all admin API endpoints with `403 PASSWORD_ROTATION_REQUIRED` until rotated.
4. **Audit Logging:** Immutable append-only audit log capturing `actorUid`, `action`, `target`, `timestamp`, `ipHash`, and `result`.

---

## 3. Shared Multi-Platform Architecture (Android / Web / Windows)

This environment compiles **Android APK** artifacts only. To ship matching **Web** and **Windows Desktop (`.exe` / `.msix`)** apps later:

| Layer | Android (Implemented) | Web App (Planned) | Windows Desktop (Planned) |
| :--- | :--- | :--- | :--- |
| UI Shell | Kotlin + Jetpack Compose | Next.js / React + TypeScript | Tauri or Electron wrapping the Web IDE |
| Code Editor | Compose `LineNumberedCodeEditor` | Monaco Editor (VS Code core) | Monaco Editor |
| Live Web Preview | Hardened sandboxed `WebView` | Sandboxed `iframe` (`sandbox="allow-scripts"`) | Sandboxed `iframe` / WebView2 |
| Data Sync | Firebase Auth + Firestore (`users/{uid}`) | Same Firebase project & owner-only rules | Same Firebase project & owner-only rules |
| Non-Web Execution | Calls `/v1/sandbox/run` | Calls `/v1/sandbox/run` | Calls `/v1/sandbox/run` (or opt-in local toolchain) |

---

## 4. Database Migration Plan (Zero-Breakage)

- Current Coding Studio projects store safely inside `users/{uid}/documents` with `docType = "CODING_PROJECT"` (`content <= 24,500 chars`).
- When moving to larger multi-file projects (with binary assets or >25 KB codebases), migrate to a dedicated subcollection `users/{uid}/projects/{projectId}/files/{fileId}` or Cloud Storage ZIP bundles, preserving backward read compatibility for existing `CODING_PROJECT` documents.
- Saved practice snippets and version snapshots use `docType = "SAVED_CODE"` and `docType = "CODING_PROGRESS"` inside `users/{uid}/documents`, backed by offline-first atomic JSON storage in `filesDir` with explicit conflict resolution (`Keep Local`, `Use Cloud`, `Save as New Version`).

---

## 5. Firebase App Check Configuration & Audit Matrix

### Root Cause Resolved (2026-12-30)
1. **Unprovisioned Backend Debug Token:** `ProvisionFirebase` (`requested_products: ["firestore", "ai_logic"]`) had previously been declined in the setup UI, leaving backend App Check debug tokens unregistered for `com.aistudio.nextraskill.vxkrmq` in project `gen-lang-client-0158591326`. Every Firebase AI Logic and Gemini TTS request failed with HTTP 403 `"Firebase App Check token is invalid."`.
2. **False Retry Bug in `GeminiAiTtsProvider.kt`:** The string check `msg.contains("invalid")` mistakenly matched `"Firebase App Check token is invalid."` and retried without `languageCode` instead of performing a single controlled App Check token refresh.
3. **Provisioning Verified:** `ProvisionFirebase` now succeeded on `gen-lang-client-0158591326` with live `debug.keystore` SHA-1 `58:81:7F:BD:20:75:76:2A:FC:03:AA:80:49:45:1F:5F:2F:F1:CF:D1` (`58817fbd2075762afc03aa8049451f5f2ff1cfd1` confirmed in `app/google-services.json`).

### Platform-Specific App Check Setup

| Platform | Provider | Setup Steps |
| :--- | :--- | :--- |
| **Android (Debug)** | `DebugAppCheckProviderFactory` | Handled automatically in `AppCheckInit.kt` via `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra with synchronous `.commit()`. If testing outside AI Studio on a local device, copy the debug secret printed in Logcat (`AppCheckInit` / `DebugAppCheckProvider`) and register it in **Firebase Console → App Check → Apps → Manage debug tokens**. |
| **Android (Release)** | `RecaptchaAppCheckProviderFactory` (already configured) or Play Integrity | Ensure `recaptcha_site_key` in `res/values/firebase_applet_config.xml` matches your active **Google Cloud Security → reCAPTCHA Enterprise** Android key for `com.aistudio.nextraskill.vxkrmq`. To switch to Play Integrity for Play Store release builds, register the Play App Signing SHA-256 fingerprint in Firebase Console → Project Settings and add `firebase-appcheck-playintegrity`. |
| **Web (Planned)** | reCAPTCHA v3 or reCAPTCHA Enterprise | Register Web app in Firebase Console, enable App Check with reCAPTCHA Enterprise site key, and initialize `initializeAppCheck(app, { provider: new ReCaptchaEnterpriseProvider(SITE_KEY), isTokenAutoRefreshEnabled: true })`. |
| **Windows Desktop (Planned)** | Backend Proxy / Custom Attestation | Firebase App Check does **not** ship a native Windows desktop attestation SDK. Route AI/database calls from the desktop client through your authenticated backend API (Cloud Run / Functions) using Firebase Auth ID tokens + server-side rate limiting. |

### Firebase Console Checklist
- [ ] Confirm **App Check** shows `com.aistudio.nextraskill.vxkrmq` registered under project `gen-lang-client-0158591326`.
- [ ] If running a local release APK, add your release keystore **SHA-1** and **SHA-256** fingerprints in **Project Settings → Your apps**.
- [ ] If testing debug builds outside AI Studio, add the device debug token under **App Check → Manage debug tokens**.
- [ ] Confirm **Vertex AI / Firebase AI Logic API** is enabled and billing/quota is active for `gen-lang-client-0158591326`.
- [ ] In **Account → Connection Health & Diagnostics** inside the app, tap **Refresh Token & Retest** to confirm App Check, Cloud Database, and Gemini AI Logic show `Healthy`.

