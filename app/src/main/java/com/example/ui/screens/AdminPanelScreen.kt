package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.AdminSecurityManager
import com.example.core.ConnectionDiagnosticsState
import com.example.core.ConnectionStatus
import com.example.core.voice.VoiceCatalog
import com.example.data.CodingCatalog
import com.example.data.CodingPracticeCatalog
import com.example.data.NextraCatalog
import com.example.data.StudyCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraNavyDeep
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet
import kotlinx.coroutines.delay

/**
 * Owner-only Admin Console strictly gated to the authorized Google account email
 * plus a runtime-configured salted PBKDF2 Security PIN. No credentials are hardcoded.
 */
@Composable
fun AdminPanelScreen(
    signedInEmail: String?,
    connectionDiagnostics: ConnectionDiagnosticsState,
    savedCodesCount: Int,
    lessonsCount: Int,
    interviewsCount: Int,
    studySessionsCount: Int,
    deviceVoiceCount: Int,
    onRefreshConnectionHealth: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isAuthorizedEmail = remember(signedInEmail) {
        AdminSecurityManager.isAuthorizedAdminEmail(signedInEmail)
    }

    var pinConfigured by remember { mutableStateOf(AdminSecurityManager.isPinConfigured(context)) }
    var isUnlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var statusSuccess by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableStateOf((AdminSecurityManager.remainingLockoutMs(context) / 1000L)) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var newPinConfirm by remember { mutableStateOf("") }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000L)
            lockoutSeconds = (AdminSecurityManager.remainingLockoutMs(context) + 999L) / 1000L
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_panel_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Admin Console", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Owner Security Gate • NEXTRA AI", style = MaterialTheme.typography.labelSmall, color = NextraCyan)
                }
                StatusPill(
                    label = when {
                        !isAuthorizedEmail -> "DENIED"
                        isUnlocked -> "UNLOCKED"
                        else -> "LOCKED"
                    },
                    color = when {
                        !isAuthorizedEmail -> NextraRose
                        isUnlocked -> NextraEmerald
                        else -> NextraAmber
                    }
                )
            }

            if (!isAuthorizedEmail) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraRose.copy(alpha = 0.6f)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = NextraRose, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Access Restricted", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = NextraRose)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "The Admin Console is strictly restricted to the authorized owner Google account (${AdminSecurityManager.AUTHORIZED_ADMIN_EMAIL}).",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Current signed-in account: ${signedInEmail?.ifBlank { "None" } ?: "None"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                            Text("Return to App")
                        }
                    }
                }
            } else if (!isUnlocked) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.55f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (pinConfigured) "Enter Admin Security PIN" else "Set Up Private Admin PIN",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (pinConfigured) {
                                    "Owner email verified ($signedInEmail). Enter your private Security PIN to unlock the console."
                                } else {
                                    "Owner email verified ($signedInEmail). For Amazon Appstore security, your PIN is never hardcoded inside the APK. Set your private Security PIN now — only a salted PBKDF2 hash is saved on this device."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it; statusError = null },
                                label = { Text(if (pinConfigured) "Security PIN" else "Create Security PIN (e.g. ####-##-##)") },
                                singleLine = true,
                                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showPin = !showPin }) {
                                        Icon(
                                            if (showPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showPin) "Hide PIN" else "Show PIN"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("admin_pin_input")
                            )
                            if (!pinConfigured) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = confirmPinInput,
                                    onValueChange = { confirmPinInput = it; statusError = null },
                                    label = { Text("Confirm Security PIN") },
                                    singleLine = true,
                                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth().testTag("admin_pin_confirm_input")
                                )
                            }
                            statusError?.let { err ->
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NextraRose.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, NextraRose.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(err, color = NextraRose, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                                }
                            }
                            if (lockoutSeconds > 0L) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Too many failed attempts. Try again in ${lockoutSeconds}s.",
                                    color = NextraAmber,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            GradientButton(
                                text = if (pinConfigured) "Unlock Admin Console" else "Save PIN & Unlock",
                                enabled = lockoutSeconds <= 0L,
                                testTag = "admin_pin_submit_button",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (!pinConfigured) {
                                        if (!AdminSecurityManager.isValidPinFormat(pinInput)) {
                                            statusError = "PIN must be 4–24 characters without spaces."
                                        } else if (pinInput.trim() != confirmPinInput.trim()) {
                                            statusError = "Security PINs do not match."
                                        } else {
                                            AdminSecurityManager.saveNewPin(context, pinInput)
                                                .onSuccess {
                                                    pinConfigured = true
                                                    isUnlocked = true
                                                    pinInput = ""
                                                    confirmPinInput = ""
                                                    statusSuccess = "Private Admin PIN saved securely (salted PBKDF2 hash)."
                                                }
                                                .onFailure { statusError = it.message ?: "Could not save PIN." }
                                        }
                                    } else {
                                        when (val result = AdminSecurityManager.verifyAndTrackPin(context, pinInput)) {
                                            AdminSecurityManager.VerifyOutcome.Success -> {
                                                isUnlocked = true
                                                pinInput = ""
                                                statusError = null
                                            }
                                            is AdminSecurityManager.VerifyOutcome.WrongPin -> {
                                                pinInput = ""
                                                statusError = "Incorrect Security PIN. ${result.remainingAttempts} attempt(s) remaining before cooldown."
                                            }
                                            is AdminSecurityManager.VerifyOutcome.LockedOut -> {
                                                pinInput = ""
                                                lockoutSeconds = result.remainingSeconds
                                                statusError = "Console locked for ${result.remainingSeconds}s due to repeated invalid PIN attempts."
                                            }
                                            AdminSecurityManager.VerifyOutcome.NotConfigured -> {
                                                pinConfigured = false
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    statusSuccess?.let { msg ->
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NextraEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, NextraEmerald.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(msg, color = NextraEmerald, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraCyan.copy(alpha = 0.5f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Live System & App Check Health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Verified Owner: $signedInEmail", style = MaterialTheme.typography.bodySmall, color = NextraEmerald)
                            Text(
                                "App Check: ${connectionDiagnostics.appCheckStatus.label} (${connectionDiagnostics.buildMode} • ${connectionDiagnostics.providerName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (connectionDiagnostics.appCheckStatus == ConnectionStatus.VALID) NextraEmerald else NextraAmber
                            )
                            Text("Firestore: ${connectionDiagnostics.firestoreStatus.label}", style = MaterialTheme.typography.bodySmall)
                            Text("Gemini AI Logic: ${connectionDiagnostics.aiLogicStatus.label}", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onRefreshConnectionHealth,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh Token & Re-Check Health")
                            }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraViolet.copy(alpha = 0.45f)) {
                            Text("Catalog & Owner Workspace Metrics (Real Data)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            AdminMetricRow("Neural Voices Available", "${VoiceCatalog.geminiVoices.size} cloud + $deviceVoiceCount on-device")
                            AdminMetricRow("Programming Tracks", "${CodingCatalog.languages.size} languages • ${CodingPracticeCatalog.guidedLessons.size} guided lessons")
                            AdminMetricRow("Career Fields & Exams", "${NextraCatalog.careerFields.size} careers • ${NextraCatalog.examCategories.size} exam tracks")
                            AdminMetricRow("Study Academy Tracks", "${StudyCatalog.schoolClasses.size} classes • ${StudyCatalog.competitiveExams.size} competitive exams")
                            AdminMetricRow("Owner Saved Items", "$savedCodesCount codes • $lessonsCount lessons • $interviewsCount interviews • $studySessionsCount study sessions")
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NextraEmerald.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = NextraEmerald, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Amazon Appstore Security Checklist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            ChecklistItem("Zero hardcoded admin PINs or API keys in APK")
                            ChecklistItem("PBKDF2WithHmacSHA256 salted PIN hash + 5-attempt lockout")
                            ChecklistItem("android:allowBackup=false & cleartext traffic disabled")
                            ChecklistItem("Zero broad storage permissions (Photo Picker only)")
                            ChecklistItem("Firestore owner-only security rules active")
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Production note: Multi-user moderation, billing controls, and remote admin actions require server-side Cloud Functions with Firebase Auth Custom Claims. Never expose service-account keys in client builds.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    newPin = ""
                                    newPinConfirm = ""
                                    statusError = null
                                    showChangePinDialog = true
                                },
                                modifier = Modifier.weight(1f).testTag("admin_change_pin_button")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Change PIN")
                            }
                            OutlinedButton(
                                onClick = { isUnlocked = false; pinInput = "" },
                                border = BorderStroke(1.dp, NextraAmber.copy(alpha = 0.6f)),
                                modifier = Modifier.weight(1f).testTag("admin_lock_button")
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = NextraAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Lock Console", color = NextraAmber)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = NextraNavyDeep,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Change Admin Security PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it; statusError = null },
                        label = { Text("New Security PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPinConfirm,
                        onValueChange = { newPinConfirm = it; statusError = null },
                        label = { Text("Confirm New PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    statusError?.let {
                        Text(it, color = NextraRose, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!AdminSecurityManager.isValidPinFormat(newPin)) {
                        statusError = "PIN must be 4–24 characters without spaces."
                    } else if (newPin.trim() != newPinConfirm.trim()) {
                        statusError = "PINs do not match."
                    } else {
                        AdminSecurityManager.saveNewPin(context, newPin)
                            .onSuccess {
                                showChangePinDialog = false
                                statusSuccess = "Admin Security PIN updated successfully."
                                statusError = null
                            }
                            .onFailure { statusError = it.message ?: "Failed to update PIN." }
                    }
                }) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("Cancel", color = NextraCyan) }
            }
        )
    }
}

@Composable
private fun AdminMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun ChecklistItem(text: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NextraEmerald, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
