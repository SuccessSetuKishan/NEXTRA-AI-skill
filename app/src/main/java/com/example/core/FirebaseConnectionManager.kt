package com.example.core

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseConnMgr"
private const val TOKEN_REFRESH_TIMEOUT_MS = 10_000L

enum class ConnectionStatus(val label: String) {
    UNKNOWN("Not Checked"),
    VALID("Healthy"),
    INVALID_TOKEN("Token Invalid"),
    EXPIRED("Token Expired"),
    NETWORK_ERROR("Network Issue"),
    QUOTA_EXCEEDED("Quota Limit"),
    CONFIG_ERROR("Config Error"),
    PERMISSION_DENIED("Access Denied")
}

data class ConnectionDiagnosticsState(
    val initialized: Boolean = false,
    val buildMode: String = "DEBUG",
    val providerName: String = "DebugAppCheckProvider",
    val appCheckStatus: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val firestoreStatus: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val aiLogicStatus: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val lastMessage: String = "Connection diagnostics have not been run yet.",
    val firestoreMessage: String = "Not checked yet.",
    val aiLogicMessage: String = "Not checked yet.",
    val lastRefreshEpochMs: Long = 0L,
    val tokenExpiryEpochMs: Long = 0L,
    val retryCount: Int = 0,
    val isRefreshing: Boolean = false
)

/**
 * Centralized Firebase App Check, Firestore, and AI Logic connection health manager.
 * Performs safe token refreshes, single controlled retries on App Check failures,
 * and maps technical errors into clear, actionable English messages.
 * Never bypasses App Check or exposes secret tokens in UI/logs.
 */
object FirebaseConnectionManager {

    private val _state = MutableStateFlow(ConnectionDiagnosticsState())
    val state: StateFlow<ConnectionDiagnosticsState> = _state.asStateFlow()

    fun recordInitialization(
        ok: Boolean,
        buildMode: String,
        providerName: String,
        summary: String
    ) {
        _state.update {
            it.copy(
                initialized = ok,
                buildMode = buildMode,
                providerName = providerName,
                appCheckStatus = if (ok) it.appCheckStatus else ConnectionStatus.CONFIG_ERROR,
                lastMessage = summary
            )
        }
    }

    fun isAppCheckError(throwable: Throwable?): Boolean {
        val status = classifyError(throwable)
        return status == ConnectionStatus.INVALID_TOKEN || status == ConnectionStatus.EXPIRED
    }

    fun classifyError(throwable: Throwable?): ConnectionStatus {
        if (throwable == null) return ConnectionStatus.UNKNOWN
        val combined = buildString {
            var cur: Throwable? = throwable
            var depth = 0
            while (cur != null && depth < 4) {
                append(' ')
                append(cur::class.simpleName.orEmpty())
                append(' ')
                append(cur.message.orEmpty())
                cur = cur.cause
                depth++
            }
        }.lowercase()

        return when {
            "app check token is invalid" in combined ||
                "appcheck" in combined && ("invalid" in combined || "403" in combined || "unregistered" in combined) ||
                "app check" in combined && ("invalid" in combined || "403" in combined || "401" in combined || "attestation" in combined) ||
                "too many attempts" in combined && "app check" in combined ->
                ConnectionStatus.INVALID_TOKEN

            "app check" in combined && "expired" in combined ->
                ConnectionStatus.EXPIRED

            "permission_denied" in combined || "missing or insufficient permissions" in combined ->
                ConnectionStatus.PERMISSION_DENIED

            "quota" in combined || "429" in combined || "resource exhausted" in combined || "resource_exhausted" in combined ->
                ConnectionStatus.QUOTA_EXCEEDED

            "unable to resolve host" in combined ||
                "failed to connect" in combined ||
                "network" in combined ||
                "sockettimeout" in combined ||
                "timeout" in combined ||
                "unavailable" in combined ||
                "offline" in combined ->
                ConnectionStatus.NETWORK_ERROR

            "recaptcha" in combined || "api key" in combined || "not configured" in combined || "google-services" in combined ->
                ConnectionStatus.CONFIG_ERROR

            else -> ConnectionStatus.UNKNOWN
        }
    }

    fun formatUserFriendlyError(featureName: String, throwable: Throwable?): String {
        val status = classifyError(throwable)
        val raw = throwable?.message?.trim().orEmpty()
        return when (status) {
            ConnectionStatus.INVALID_TOKEN ->
                "$featureName is blocked because the Firebase App Check token is invalid or unregistered. " +
                    "Tap 'Refresh Token & Retest' in Account > Connection Health, or verify the App Check debug token in Firebase Console."

            ConnectionStatus.EXPIRED ->
                "$featureName paused because the Firebase App Check token expired. Tap 'Refresh Token & Retest' and try again."

            ConnectionStatus.PERMISSION_DENIED ->
                "$featureName could not access cloud data due to account permissions. Please sign in again with Google."

            ConnectionStatus.QUOTA_EXCEEDED ->
                "$featureName reached a temporary usage quota limit (429). Please wait a moment and retry."

            ConnectionStatus.NETWORK_ERROR ->
                "$featureName could not reach Firebase services. Check your internet connection and retry."

            ConnectionStatus.CONFIG_ERROR ->
                "$featureName has a Firebase configuration issue. Please verify google-services.json and reCAPTCHA/App Check settings."

            ConnectionStatus.UNKNOWN, ConnectionStatus.VALID ->
                if (raw.isNotBlank()) "$featureName failed: ${raw.take(220)}"
                else "$featureName encountered an unexpected error. Please retry."
        }
    }

    fun recordAiOutcome(ok: Boolean, message: String, error: Throwable? = null) {
        val status = if (ok) ConnectionStatus.VALID else {
            classifyError(error).takeIf { it != ConnectionStatus.UNKNOWN } ?: ConnectionStatus.CONFIG_ERROR
        }
        _state.update {
            it.copy(
                aiLogicStatus = status,
                aiLogicMessage = message,
                appCheckStatus = if (status == ConnectionStatus.INVALID_TOKEN || status == ConnectionStatus.EXPIRED) {
                    status
                } else if (ok && it.appCheckStatus == ConnectionStatus.UNKNOWN) {
                    ConnectionStatus.VALID
                } else {
                    it.appCheckStatus
                }
            )
        }
    }

    fun recordFirestoreOutcome(ok: Boolean, message: String, error: Throwable? = null) {
        val status = if (ok) ConnectionStatus.VALID else {
            classifyError(error).takeIf { it != ConnectionStatus.UNKNOWN } ?: ConnectionStatus.NETWORK_ERROR
        }
        _state.update {
            it.copy(
                firestoreStatus = status,
                firestoreMessage = message
            )
        }
    }

    /**
     * Safely refreshes the Firebase App Check token without exposing token contents.
     */
    suspend fun refreshAppCheckTokenSafely(forceRefresh: Boolean = true): Result<Long> {
        _state.update { it.copy(isRefreshing = true) }
        return try {
            val tokenResult = withTimeout(TOKEN_REFRESH_TIMEOUT_MS) {
                FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await()
            }
            val now = System.currentTimeMillis()
            val expiry = tokenResult.expireTimeMillis
            _state.update {
                it.copy(
                    isRefreshing = false,
                    appCheckStatus = ConnectionStatus.VALID,
                    lastRefreshEpochMs = now,
                    tokenExpiryEpochMs = expiry,
                    lastMessage = "App Check token refreshed successfully."
                )
            }
            Log.d(TAG, "App Check token refreshed (expiry=$expiry).")
            Result.success(expiry)
        } catch (e: CancellationException) {
            _state.update { it.copy(isRefreshing = false) }
            throw e
        } catch (e: TimeoutCancellationException) {
            val msg = "App Check token refresh timed out. Check your network connection."
            _state.update {
                it.copy(
                    isRefreshing = false,
                    appCheckStatus = ConnectionStatus.NETWORK_ERROR,
                    lastMessage = msg
                )
            }
            Log.w(TAG, msg, e)
            Result.failure(e)
        } catch (e: Exception) {
            val status = classifyError(e).let {
                if (it == ConnectionStatus.UNKNOWN) ConnectionStatus.INVALID_TOKEN else it
            }
            val msg = formatUserFriendlyError("App Check", e)
            _state.update {
                it.copy(
                    isRefreshing = false,
                    appCheckStatus = status,
                    lastMessage = msg
                )
            }
            Log.e(TAG, "App Check token refresh failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Executes a Firebase-dependent operation with at most ONE controlled App Check token refresh + retry.
     * Never silently falls back to fake responses or bypasses security checks.
     */
    suspend fun <T> executeWithAppCheckRetry(
        featureName: String,
        block: suspend () -> T
    ): T {
        return try {
            val result = block()
            recordAiOutcome(true, "$featureName connected cleanly.")
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheckError(e)) {
                recordAiOutcome(false, formatUserFriendlyError(featureName, e), e)
                throw e
            }
            Log.w(TAG, "$featureName hit App Check error; refreshing token and retrying once.", e)
            _state.update {
                it.copy(
                    retryCount = it.retryCount + 1,
                    appCheckStatus = classifyError(e),
                    lastMessage = "Refreshing App Check token for $featureName..."
                )
            }
            val refreshResult = refreshAppCheckTokenSafely(forceRefresh = true)
            if (refreshResult.isFailure) {
                val friendly = formatUserFriendlyError(featureName, refreshResult.exceptionOrNull() ?: e)
                recordAiOutcome(false, friendly, refreshResult.exceptionOrNull() ?: e)
                throw IllegalStateException(friendly, e)
            }
            try {
                val retryResult = block()
                recordAiOutcome(true, "$featureName recovered after App Check token refresh.")
                retryResult
            } catch (retryErr: CancellationException) {
                throw retryErr
            } catch (retryErr: Exception) {
                val friendly = formatUserFriendlyError(featureName, retryErr)
                recordAiOutcome(false, friendly, retryErr)
                throw IllegalStateException(friendly, retryErr)
            }
        }
    }

    suspend fun runFullHealthCheck(
        aiPing: suspend () -> Result<String>,
        firestorePing: suspend () -> Result<String>
    ) {
        _state.update { it.copy(isRefreshing = true, lastMessage = "Running Firebase health checks...") }
        val tokenRes = refreshAppCheckTokenSafely(forceRefresh = true)
        val fsRes = firestorePing()
        fsRes.onSuccess { msg ->
            recordFirestoreOutcome(true, msg)
        }.onFailure { err ->
            recordFirestoreOutcome(false, formatUserFriendlyError("Cloud Database", err), err)
        }

        val aiRes = aiPing()
        aiRes.onSuccess { msg ->
            recordAiOutcome(true, msg)
        }.onFailure { err ->
            recordAiOutcome(false, formatUserFriendlyError("Gemini AI Logic", err), err)
        }

        val summary = buildString {
            append(if (tokenRes.isSuccess) "App Check OK" else "App Check Needs Attention")
            append(" • ")
            append(if (fsRes.isSuccess) "Database OK" else "Database Error")
            append(" • ")
            append(if (aiRes.isSuccess) "Gemini AI OK" else "Gemini AI Error")
        }
        _state.update { it.copy(isRefreshing = false, lastMessage = summary) }
    }
}
