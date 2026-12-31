package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.voice.SentenceStreamBuffer
import com.example.ui.theme.NextraCyan

/**
 * Renders streaming or completed AI text with live active-sentence highlighting
 * synchronized with [NextraVoiceEngine.activeSentence]. Users can immediately see
 * the exact phrase being spoken aloud as text streams in.
 */
@Composable
fun SynchronizedSpokenText(
    text: String,
    activeSentence: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    highlightColor: Color = NextraCyan,
    onTapToSpeak: (() -> Unit)? = null
) {
    val annotated = remember(text, activeSentence, highlightColor) {
        val needleRaw = activeSentence.trim()
        if (needleRaw.length < 4 || text.isBlank()) {
            null
        } else {
            val idx = findSpokenSpanStart(text, needleRaw)
            if (idx < 0) {
                null
            } else {
                val end = findSpokenSpanEnd(text, idx, needleRaw)
                buildAnnotatedString {
                    if (idx > 0) append(text.substring(0, idx))
                    withStyle(
                        SpanStyle(
                            background = highlightColor.copy(alpha = 0.24f),
                            color = color,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(text.substring(idx, end))
                    }
                    if (end < text.length) append(text.substring(end))
                }
            }
        }
    }

    val clickMod = if (onTapToSpeak != null) {
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onTapToSpeak)
            .padding(vertical = 1.dp)
    } else {
        modifier
    }

    if (annotated != null) {
        Text(
            text = annotated,
            style = style,
            color = color,
            modifier = clickMod
        )
    } else {
        Text(
            text = text,
            style = style,
            color = color,
            modifier = clickMod
        )
    }
}

private fun findSpokenSpanStart(text: String, activeSentence: String): Int {
    // 1. Direct case-insensitive substring match (fastest path)
    val direct = text.indexOf(activeSentence, ignoreCase = true)
    if (direct >= 0) return direct

    // 2. Match using the first 28 chars after stripping markdown symbols
    val probe = SentenceStreamBuffer.cleanForSpeech(activeSentence).take(28).trim()
    if (probe.length < 5) return -1

    val directProbe = text.indexOf(probe, ignoreCase = true)
    if (directProbe >= 0) return directProbe

    // 3. Fallback: anchor on first 3 significant words
    val words = probe.split(Regex("\\s+")).filter { it.length >= 2 }.take(3)
    if (words.isEmpty()) return -1
    val pattern = words.joinToString("[\\s*_`~>\\-•]+") { Regex.escape(it) }
    val match = runCatching { Regex(pattern, RegexOption.IGNORE_CASE).find(text) }.getOrNull()
    return match?.range?.first ?: -1
}

private fun findSpokenSpanEnd(text: String, start: Int, activeSentence: String): Int {
    val approxLen = activeSentence.length
    val idealEnd = (start + approxLen).coerceAtMost(text.length)
    // Snap cleanly to the end of the word if markdown formatting slightly shifted length
    var end = idealEnd
    while (end < text.length && end < idealEnd + 18 && !text[end].isWhitespace()) {
        end++
    }
    return end.coerceIn(start, text.length)
}
