package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckInstalled = false

/**
 * Configures Firebase App Check before any Firebase operation or ViewModel creation.
 * Must be called from MainActivity.onCreate() with the launch Intent so debug tokens
 * are written synchronously before DebugAppCheckProviderFactory initializes.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val mode = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE"
        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val hasInjectedToken = !debugToken.isNullOrEmpty()
            if (hasInjectedToken) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required to avoid a race with DebugAppCheckProviderFactory.
                val committed = prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                if (committed) {
                    Log.d(TAG, "App Check debug secret persisted synchronously.")
                } else {
                    Log.e(TAG, "App Check debug secret failed to persist to SharedPreferences.")
                }
            } else {
                Log.w(
                    TAG,
                    "No FIREBASE_APPCHECK_DEBUG_TOKEN Intent extra found. " +
                        "DebugAppCheckProviderFactory will reuse or generate a local debug secret; " +
                        "register the token printed by Firebase in Console > App Check if testing outside AI Studio."
                )
            }

            if (!appCheckInstalled) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }

            val summary = if (hasInjectedToken) {
                "Debug App Check initialized with runtime debug token."
            } else {
                "Debug App Check active (no launch token extra detected; local debug secret used)."
            }
            FirebaseConnectionManager.recordInitialization(
                ok = true,
                buildMode = mode,
                providerName = "DebugAppCheckProviderFactory",
                summary = summary
            )
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank() && siteKey != "recaptcha-site-key-pending-publish") {
                    if (!appCheckInstalled) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        appCheckInstalled = true
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    }
                    FirebaseConnectionManager.recordInitialization(
                        ok = true,
                        buildMode = mode,
                        providerName = "RecaptchaAppCheckProviderFactory",
                        summary = "Release App Check initialized with reCAPTCHA Enterprise."
                    )
                } else {
                    val msg = "Release recaptcha_site_key is blank or pending publish."
                    Log.e(TAG, msg)
                    FirebaseConnectionManager.recordInitialization(
                        ok = false,
                        buildMode = mode,
                        providerName = "RecaptchaAppCheckProviderFactory",
                        summary = msg
                    )
                }
            } else {
                val msg = "recaptcha_site_key string resource not found in package."
                Log.e(TAG, msg)
                FirebaseConnectionManager.recordInitialization(
                    ok = false,
                    buildMode = mode,
                    providerName = "RecaptchaAppCheckProviderFactory",
                    summary = msg
                )
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        FirebaseConnectionManager.recordInitialization(
            ok = false,
            buildMode = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE",
            providerName = "Uninitialized",
            summary = "Failed to initialize Firebase App Check: ${e.message ?: "unknown error"}"
        )
    }
}
