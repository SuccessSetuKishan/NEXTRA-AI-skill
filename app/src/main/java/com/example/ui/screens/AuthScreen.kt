package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.NextraDrawableImage
import com.example.ui.components.NextraLogoMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalNextraExtras
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraNavyDeep

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val extras = LocalNextraExtras.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showAdminLoginDialog by remember { mutableStateOf(false) }
    var adminEmail by remember { mutableStateOf("") }
    var adminPassword by remember { mutableStateOf("") }
    var showAdminPassword by remember { mutableStateOf(false) }
    var adminStatusMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.backgroundGradient)
    ) {
        // Subtle top aurora banner
        NextraDrawableImage(
            resId = R.drawable.img_nextra_hero,
            contentDescription = "NEXTRA SKILL futuristic hero background",
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) {
                        adminStatusMsg = null
                        adminPassword = ""
                        showAdminLoginDialog = true
                    }
                    .semantics { contentDescription = "NEXTRA SKILL logo" }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .testTag("auth_logo_admin_trigger")
            ) {
                NextraLogoMark(size = 54.dp, pulse = true)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = "NEXTRA SKILL",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "by NEXTRA AI",
                        style = MaterialTheme.typography.labelMedium,
                        color = NextraCyan
                    )
                }
            }

            Spacer(Modifier.height(42.dp))
            StatusPill(label = "POWERED BY NEXTRA AI • CLOUD SYNCED", color = NextraCyan)
            Spacer(Modifier.height(14.dp))

            Text(
                text = "Learn. Practice.\nPerform. Succeed.",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Your all-in-one AI Language Academy, Mock Interview Engine, Natural Voice Partner, Resume Builder, and Career Coach.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeatureBadge(Icons.Rounded.Translate, "Languages A1–C2")
                FeatureBadge(Icons.Rounded.GraphicEq, "Voice AI Chat")
                FeatureBadge(Icons.Rounded.RecordVoiceOver, "Mock Interviews")
                FeatureBadge(Icons.Rounded.Description, "ATS Resume PDF")
                FeatureBadge(Icons.Rounded.School, "Career Coach")
            }

            Spacer(Modifier.height(26.dp))
            // Preview AI mentors strip
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Meet your AI Studio Mentors", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MentorPreviewItem(R.drawable.img_avatar_aria, "Aria", "Language")
                    MentorPreviewItem(R.drawable.img_avatar_kai, "Kai", "Interviews")
                    MentorPreviewItem(R.drawable.img_avatar_nova, "Nova", "Coach")
                }
            }

            Spacer(Modifier.height(28.dp))

            if (errorMsg != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            GradientButton(
                text = if (isLoading) "Signing in..." else "Sign in with Google",
                onClick = {
                    errorMsg = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMsg = msg
                        },
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                testTag = "google_sign_in_button",
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Private user-isolated workspace. Export or delete your data anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        if (showAdminLoginDialog) {
            AlertDialog(
                onDismissRequest = {
                    showAdminLoginDialog = false
                    adminPassword = ""
                    adminStatusMsg = null
                },
                modifier = Modifier.testTag("admin_login_dialog"),
                containerColor = NextraNavyDeep,
                titleContentColor = Color.White,
                textContentColor = Color.White,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = NextraCyan
                    )
                },
                title = { Text("Owner Admin Access") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "For security, the Admin Console cannot open from this screen or for regular users. Sign in with Google using the authorized owner account, then unlock Account → Admin Console with your private Security PIN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NextraCyan.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NextraCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Authorized email required: ${com.example.core.AdminSecurityManager.AUTHORIZED_ADMIN_EMAIL}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NextraCyan,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showAdminLoginDialog = false
                            errorMsg = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMsg = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        modifier = Modifier.testTag("admin_login_submit_button")
                    ) {
                        Text("Sign in with Google")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showAdminLoginDialog = false
                            adminPassword = ""
                            adminStatusMsg = null
                        },
                        modifier = Modifier.testTag("admin_login_cancel_button")
                    ) {
                        Text("Close", color = NextraCyan)
                    }
                }
            )
        }
    }
}

@Composable
private fun FeatureBadge(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = NextraCyan, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun MentorPreviewItem(resId: Int, name: String, role: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NextraDrawableImage(
            resId = resId,
            contentDescription = "$name mentor preview",
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(NextraNavyDeep)
        )
        Spacer(Modifier.height(6.dp))
        Text(name, style = MaterialTheme.typography.titleSmall)
        Text(role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
