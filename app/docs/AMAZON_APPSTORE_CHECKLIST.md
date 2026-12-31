# NEXTRA SKILL — Amazon Appstore Release & Safety Checklist

This guide summarizes what has been hardened in the Android app and what must be completed in your release consoles before publishing **NEXTRA SKILL** by **NEXTRA AI** on the Amazon Appstore.

## 1. Completed In-App Hardening
- **No hardcoded credentials or admin PINs:** Admin Console is restricted to the authorized Google account (`codewrites.kpdev@gmail.com`) plus a runtime-configured salted **PBKDF2WithHmacSHA256** Security PIN (`120,000` iterations, constant-time compare, 5-attempt lockout cooldown).
- **Backup & transport security:** `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` are enabled in `AndroidManifest.xml`.
- **Minimal permissions:** Only `INTERNET`, `RECORD_AUDIO` (runtime-requested only when voice input starts), and `POST_NOTIFICATIONS` (study reminders) are declared. Zero broad storage permissions (`READ_MEDIA_*` / `READ_EXTERNAL_STORAGE`) — Android Photo Picker is used.
- **In-App Safety & Privacy Center:** Added under **Career → Account → Privacy, Safety & Data Control**, disclosing data storage, permissions, AI disclaimers, export/delete controls, and an issue reporting option.
- **Always-audible voice with transparent fallback:** `NextraVoiceEngine` acquires `AudioFocus`, sets `USAGE_MEDIA`/`CONTENT_TYPE_SPEECH`, supports Amazon IVONA / Google / Samsung male & female voice detection, and displays a visible `VoiceStatusBanner` with **Retry Neural** whenever fallback occurs.
- **Honest code learning:** Live execution is strictly sandboxed to HTML/CSS/JavaScript; non-web languages (Python, Java, C/C++, Kotlin, SQL, etc.) clearly state they provide educational mentoring & syntax checks rather than un-sandboxed server execution.

## 2. Important Amazon Fire OS Compatibility Notes
- **Google Sign-In & Play Services:** Standard Android phones with Google Play Services support Jetpack `CredentialManager` Google Sign-In directly. **Amazon Fire tablets without Google Play Services** cannot complete Play-Services-backed Google Sign-In.
  - Before submitting for Fire OS tablets, either target standard Android devices supported by Amazon Appstore **or** add a Fire-OS-compatible OAuth web sign-in / Amazon Login backend flow via Cloud Functions.
- **App Check in Release Builds:** Replace the debug provider with a production attestation provider (e.g. reCAPTCHA Enterprise site key configured in `res/values/strings.xml`) before distributing release APKs.

## 3. Required Pre-Launch Console Steps
1. **Release signing:** Sign your AAB/APK with your private release upload keystore (never commit keystore passwords or `.jks` files).
2. **ProGuard / R8:** Test a minified release build on real devices (including low-RAM phones and Fire OS if targeted) to verify Compose, Firebase AI Logic, and Firestore serialization rules.
3. **Production Admin RBAC:** Multi-user remote admin actions (user suspension, moderation queues, billing overrides) must be implemented via server-side Cloud Functions checking Firebase Auth **Custom Claims**. Client-side PIN checks only guard the local owner console view.
4. **Public Privacy Policy URL:** Host a matching public HTTPS Privacy Policy webpage linked in the Amazon Developer Console listing.
5. **Appstore Content Rating & Data Safety Form:** Declare internet access, optional microphone input (for voice practice), cloud AI processing, account deletion, and educational content rating.
