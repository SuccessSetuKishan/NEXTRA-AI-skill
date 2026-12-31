package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.voice.PendingVoiceFallback
import com.example.core.voice.VoiceTelemetry
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraRose

/**
 * Shared transparent voice status banner rendered on Study Academy, Live Voice Call,
 * and Smart Hub screens so users never experience silent TTS failures.
 */
@Composable
fun VoiceStatusBanner(
    telemetry: VoiceTelemetry,
    pendingFallback: PendingVoiceFallback?,
    onConfirmDeviceFallback: (() -> Unit)? = null,
    onRetryNeural: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val hasError = !telemetry.lastError.isNullOrBlank()
    val hasNotice = !telemetry.fallbackNotice.isNullOrBlank()
    if (pendingFallback == null && !hasError && !hasNotice) return

    val accent = when {
        pendingFallback != null || hasError -> NextraRose
        else -> NextraAmber
    }
    val headline = when {
        pendingFallback != null -> "Neural Voice Unavailable"
        hasError -> "Voice Playback Alert"
        else -> "Using On-Device Backup Voice"
    }
    val detail = pendingFallback?.reason
        ?: telemetry.lastError
        ?: telemetry.fallbackNotice.orEmpty()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_status_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (pendingFallback != null || hasError) Icons.Rounded.WarningAmber else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                if (onDismiss != null && pendingFallback != null) {
                    TextButton(onClick = onDismiss) {
                        Text("Dismiss", color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
            if (pendingFallback != null || (hasError && onRetryNeural != null)) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onRetryNeural != null) {
                        OutlinedButton(
                            onClick = onRetryNeural,
                            modifier = Modifier.testTag("voice_banner_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = NextraCyan)
                            Spacer(Modifier.width(4.dp))
                            Text("Retry Neural", color = NextraCyan)
                        }
                    }
                    if (pendingFallback != null && onConfirmDeviceFallback != null) {
                        OutlinedButton(
                            onClick = onConfirmDeviceFallback,
                            modifier = Modifier.testTag("voice_banner_device_fallback_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = NextraAmber)
                            Spacer(Modifier.width(4.dp))
                            Text("Use Device Voice", color = NextraAmber)
                        }
                    }
                }
            }
        }
    }
}
