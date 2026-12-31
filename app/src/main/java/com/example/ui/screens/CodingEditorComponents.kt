package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CodeSyntaxHighlighter
import com.example.data.ConsoleLogEntry
import com.example.ui.components.GlassCard
import com.example.ui.theme.NextraAmber
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose

private val quickSymbols = listOf(
    "  " to "Tab",
    "{" to "{",
    "}" to "}",
    "(" to "(",
    ")" to ")",
    "[" to "[",
    "]" to "]",
    ";" to ";",
    "=" to "=",
    "<" to "<",
    ">" to ">",
    "\"" to "\"",
    "'" to "'",
    "/" to "/",
    "->" to "->"
)

@Composable
internal fun CodingQuickSymbolBar(
    onInsert: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0B1224))
            .padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(quickSymbols) { (insertText, label) ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                onClick = { onInsert(insertText) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = NextraCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun CodingSearchReplaceBar(
    findQuery: String,
    replaceQuery: String,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, NextraCyan.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = onFindChange,
                    label = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("coding_find_input")
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close find bar", tint = Color.White)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceChange,
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("coding_replace_input")
                )
                OutlinedButton(
                    onClick = onReplaceAll,
                    enabled = findQuery.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("coding_replace_all_btn")
                ) {
                    Icon(Icons.Rounded.FindReplace, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("All")
                }
            }
        }
    }
}

@Composable
internal fun LineNumberedCodeEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    val highlighter = remember { CodeSyntaxHighlighter() }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val lineCount = remember(value.text) { (value.text.count { it == '\n' } + 1).coerceAtLeast(1) }
    val gutterText = remember(lineCount) { (1..lineCount).joinToString("\n") }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0A0F1E),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(vScroll)
                .padding(vertical = 10.dp)
        ) {
            Text(
                text = gutterText,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = Color(0xFF64748B)
                ),
                modifier = Modifier
                    .widthIn(min = 38.dp)
                    .padding(start = 8.dp, end = 8.dp)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .heightIn(min = 240.dp)
                    .background(Color(0xFF1E293B))
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
                    .padding(horizontal = 10.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFFF8FAFC)
                    ),
                    cursorBrush = SolidColor(NextraCyan),
                    visualTransformation = highlighter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 280.dp)
                        .widthIn(min = 420.dp)
                        .testTag("coding_editor_input")
                )
            }
        }
    }
}

/**
 * Hardened, originless sandboxed WebView preview for HTML/CSS/JS projects only.
 * Security guarantees:
 * - No @JavascriptInterface bridge
 * - allowFileAccess = false, allowContentAccess = false
 * - Blocks file://, content://, and external navigation
 * - Uses loadDataWithBaseURL(null, html, ...) so there is no local origin access
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SandboxedWebPreview(
    bundledHtml: String,
    refreshToken: Int,
    viewportWidthDp: Int?,
    onConsoleLog: (ConsoleLogEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val boxModifier = if (viewportWidthDp != null) {
        modifier.widthIn(max = viewportWidthDp.dp).fillMaxWidth()
    } else {
        modifier.fillMaxWidth()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF020617)),
        contentAlignment = Alignment.TopCenter
    ) {
        AndroidView(
            modifier = boxModifier
                .heightIn(min = 320.dp)
                .background(Color.White),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        @Suppress("DEPRECATION")
                        allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        allowUniversalAccessFromFileURLs = false
                        setSupportMultipleWindows(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            // Block local file/content and external redirects inside the preview sandbox.
                            return scheme != "about" && scheme != "data"
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (consoleMessage != null) {
                                val level = when (consoleMessage.messageLevel()) {
                                    ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                                    ConsoleMessage.MessageLevel.WARNING -> "WARN"
                                    else -> "LOG"
                                }
                                onConsoleLog(
                                    ConsoleLogEntry(
                                        level = level,
                                        message = consoleMessage.message().orEmpty(),
                                        lineNumber = consoleMessage.lineNumber()
                                    )
                                )
                            }
                            return true
                        }
                    }
                    tag = refreshToken
                    loadDataWithBaseURL(null, bundledHtml, "text/html", "UTF-8", null)
                }
            },
            update = { webView ->
                val lastKey = webView.tag as? Int
                if (lastKey != refreshToken) {
                    webView.tag = refreshToken
                    webView.loadDataWithBaseURL(null, bundledHtml, "text/html", "UTF-8", null)
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.destroy()
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { }
    }
}

@Composable
internal fun AiDiffReviewCard(
    targetFilePath: String,
    proposedCode: String,
    onApplyFix: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = NextraEmerald.copy(alpha = 0.65f)
    ) {
        Text(
            "Proposed Fix for $targetFilePath",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = NextraEmerald
        )
        Text(
            "Review carefully before applying. Your current file will be saved to Undo history.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFF0A0F1E),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Text(
                text = proposedCode,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFFF8FAFC),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onApplyFix,
                colors = ButtonDefaults.buttonColors(containerColor = NextraEmerald, contentColor = Color(0xFF022C22)),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("coding_apply_ai_fix")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Accept & Apply Fix", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("coding_dismiss_ai_fix")
            ) {
                Text("Dismiss")
            }
        }
    }
}

internal fun consoleColorFor(level: String): Color = when (level) {
    "ERROR" -> NextraRose
    "WARN" -> NextraAmber
    else -> NextraCyan
}
