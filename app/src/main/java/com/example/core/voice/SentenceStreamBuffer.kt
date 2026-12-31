package com.example.core.voice

/**
 * Incrementally buffers cumulative text emitted by a streaming LLM and yields complete
 * speakable sentences as soon as sentence boundaries arrive. Enables parallel text + speech
 * playback without waiting for the full AI reply to finish generating.
 */
class SentenceStreamBuffer(
    private val minClauseCharsForEarlyEmit: Int = 18,
    private val earlyFirstClauseEmit: Boolean = false
) {
    private var emittedLength = 0
    private var emittedCount = 0
    private var lastFullText = ""

    private val commonAbbreviations = setOf(
        "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "vs", "etc", "e.g", "i.e", "st", "no"
    )

    /**
     * Feed the latest cumulative text from the AI stream.
     * Returns newly completed sentences ready for immediate TTS enqueueing.
     */
    fun pushCumulative(fullText: String): List<String> {
        val prefixMismatch = emittedLength > 0 &&
            (fullText.length < emittedLength || !fullText.startsWith(lastFullText.substring(0, emittedLength)))
        if (prefixMismatch) {
            // Stream reset (e.g., fallback retry model started over with different text)
            emittedLength = 0
            emittedCount = 0
        }
        lastFullText = fullText
        val out = mutableListOf<String>()

        while (emittedLength < fullText.length) {
            val splitEnd = findNextSentenceEnd(fullText, emittedLength) ?: break
            val sentence = fullText.substring(emittedLength, splitEnd).trim()
            emittedLength = splitEnd
            if (sentence.isNotEmpty()) {
                out.add(sentence)
                emittedCount += 1
            }
        }
        return out
    }

    /**
     * Flush any trailing text once the AI stream completes.
     */
    fun flush(): String? {
        if (emittedLength >= lastFullText.length) return null
        val remainder = lastFullText.substring(emittedLength).trim()
        emittedLength = lastFullText.length
        if (remainder.isNotEmpty()) {
            emittedCount += 1
            return remainder
        }
        return null
    }

    fun reset() {
        emittedLength = 0
        emittedCount = 0
        lastFullText = ""
    }

    private fun findNextSentenceEnd(text: String, startIndex: Int): Int? {
        var i = startIndex
        while (i < text.length) {
            val ch = text[i]
            val elapsed = i - startIndex
            val isHardTerminator = ch == '.' || ch == '!' || ch == '?' || ch == '।' || ch == '۔'
            val isNewlineBreak = ch == '\n' && elapsed >= minClauseCharsForEarlyEmit

            if (isNewlineBreak) {
                return i + 1
            }

            // Skip inside fenced code blocks so we don't chop code lines into robotic micro-utterances
            if (ch == '`' && text.startsWith("```", i)) {
                val closeFence = text.indexOf("```", i + 3)
                if (closeFence == -1) return null // Wait until code fence closes or flush()
                i = closeFence + 3
                continue
            }

            if (isHardTerminator) {
                // Consume consecutive terminators like "?!" or "..."
                var end = i + 1
                while (end < text.length && (text[end] == '.' || text[end] == '!' || text[end] == '?' || text[end] == '।' || text[end] == '۔')) {
                    end++
                }
                // Wait for following whitespace so decimals (3.5) and streaming words don't split prematurely
                if (end < text.length && text[end].isWhitespace()) {
                    if (ch == '.' && isDecimalOrAbbreviation(text, startIndex, i)) {
                        i = end
                        continue
                    }
                    // Also allow closing quotes/brackets before whitespace
                    val candidate = text.substring(startIndex, end).trim()
                    if (candidate.length >= 2) {
                        return end + 1
                    }
                } else if (end < text.length && (text[end] == '"' || text[end] == '\'' || text[end] == ')' || text[end] == '”')) {
                    val afterQuote = end + 1
                    if (afterQuote < text.length && text[afterQuote].isWhitespace()) {
                        return afterQuote + 1
                    }
                }
            }

            // Early natural clause emission so speech begins almost instantly alongside streaming text
            if (earlyFirstClauseEmit) {
                val isClausePause = ch == ',' || ch == ';' || ch == ':' || ch == '—'
                val nextIsSpace = i + 1 < text.length && text[i + 1].isWhitespace()
                val threshold = if (emittedCount == 0) 28 else 90
                if (isClausePause && nextIsSpace && elapsed >= threshold) {
                    return i + 2
                }
                if (emittedCount == 0 && ch.isWhitespace() && elapsed >= 75) {
                    return i + 1
                }
            }
            i++
        }
        return null
    }

    private fun isDecimalOrAbbreviation(text: String, startIndex: Int, dotIndex: Int): Boolean {
        val prevChar = text.getOrNull(dotIndex - 1)
        val nextChar = text.getOrNull(dotIndex + 1)
        if (prevChar?.isDigit() == true && nextChar?.isDigit() == true) return true

        // Check word immediately before dot
        var wordStart = dotIndex - 1
        while (wordStart >= startIndex && (text[wordStart].isLetter() || text[wordStart] == '.')) {
            wordStart--
        }
        val token = text.substring(wordStart + 1, dotIndex).lowercase()
        return token in commonAbbreviations || (token.length == 1 && token[0].isLetter())
    }

    companion object {
        private val FENCED_CODE_BLOCK_REGEX = Regex("```[\\s\\S]*?```")
        private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        private val MARKDOWN_SYMBOL_REGEX = Regex("[*#_`~>|]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val LEADING_BULLET_REGEX = Regex("(?m)^\\s*[-•+]\\s+")

        /**
         * Strips markdown syntax, raw fenced code blocks, and extra whitespace so neural and
         * on-device TTS never read aloud characters like "asterisk", "hash", or raw code braces.
         */
        fun cleanForSpeech(raw: String): String {
            return raw
                .replace(FENCED_CODE_BLOCK_REGEX, " Code example shown on screen. ")
                .replace(MARKDOWN_LINK_REGEX, "$1")
                .replace(LEADING_BULLET_REGEX, "")
                .replace(MARKDOWN_SYMBOL_REGEX, "")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }
    }
}
