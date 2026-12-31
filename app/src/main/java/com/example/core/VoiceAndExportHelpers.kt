package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.InterviewSessionDoc
import com.example.data.ResumeDoc
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

class NextraTtsController(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged?.invoke(true)
                    }
                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                })
            }
        }
    }

    fun speak(text: String, pitch: Float = 1.0f, speed: Float = 1.0f, locale: Locale = Locale.US) {
        val engine = tts ?: return
        if (!ready) return
        engine.language = locale
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
        engine.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() {
        tts?.stop()
        onSpeakingChanged?.invoke(false)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

class NextraSpeechInput(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        localeTag: String = "en-US",
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListeningChanged: (Boolean) -> Unit
    ) {
        if (!isAvailable()) {
            onError("Speech recognition is not available on this device. Please type your message.")
            return
        }
        stop()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = onListeningChanged(true)
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() = onListeningChanged(false)
                override fun onError(error: Int) {
                    onListeningChanged(false)
                    onError("Could not capture audio. Tap mic to retry or type instead.")
                }
                override fun onResults(results: Bundle?) {
                    onListeningChanged(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) onResult(text)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer?.startListening(intent)
    }

    fun stop() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
    }
}

object NextraExporter {
    private const val PAGE_WIDTH = 595 // A4 points at 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 44

    fun exportResumePdf(context: Context, resume: ResumeDoc): Result<File> = runCatching {
        val doc = PdfDocument()
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val accentColor = when (resume.templateId) {
            "corporate" -> Color.rgb(30, 58, 138)
            "minimal" -> Color.rgb(17, 24, 39)
            "creative" -> Color.rgb(109, 40, 217)
            "executive" -> Color.rgb(15, 23, 42)
            "government" -> Color.rgb(20, 83, 45)
            "international" -> Color.rgb(3, 105, 161)
            else -> Color.rgb(37, 99, 235)
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 8f
        }
        val headerPaint = Paint().apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        if (resume.templateId != "minimal") {
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 108f, headerPaint)
        }

        var y = 38f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (resume.templateId == "minimal") Color.BLACK else Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(resume.fullName.ifBlank { resume.title }.take(44), MARGIN.toFloat(), y, namePaint)
        y += 22f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (resume.templateId == "minimal") Color.DKGRAY else Color.rgb(226, 232, 240)
            textSize = 11.5f
        }
        canvas.drawText(resume.headline.ifBlank { "Professional Profile" }.take(68), MARGIN.toFloat(), y, subPaint)
        y += 18f

        val contact = listOf(resume.email, resume.phone, resume.location, resume.website)
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        canvas.drawText(contact.take(96), MARGIN.toFloat(), y, subPaint.apply { textSize = 9f })

        y = if (resume.templateId == "minimal") y + 28f else 130f

        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = accentColor
            strokeWidth = 1f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.8f
        }
        val maxContentBottom = PAGE_HEIGHT - 42f

        fun startNextPage() {
            canvas.drawText(
                "Created with NEXTRA SKILL by NEXTRA AI • Page $pageNumber",
                MARGIN.toFloat(),
                (PAGE_HEIGHT - 18).toFloat(),
                footerPaint
            )
            doc.finishPage(page)
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN.toFloat() + 6f
        }

        fun drawSection(heading: String, rawContent: String) {
            val content = rawContent.trim()
            if (content.isBlank()) return
            if (y + 38f > maxContentBottom) startNextPage()
            canvas.drawText(heading.uppercase(), MARGIN.toFloat(), y, sectionTitlePaint)
            y += 4f
            canvas.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, linePaint)
            y += 10f

            val availableWidth = PAGE_WIDTH - MARGIN * 2
            val layout = StaticLayout.Builder
                .obtain(content, 0, content.length, bodyPaint, availableWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.12f)
                .build()

            var lineIndex = 0
            while (lineIndex < layout.lineCount) {
                val firstLineTop = layout.getLineTop(lineIndex)
                var endLine = lineIndex
                while (endLine < layout.lineCount) {
                    val sliceHeight = layout.getLineBottom(endLine) - firstLineTop
                    if (y + sliceHeight > maxContentBottom && endLine > lineIndex) break
                    if (y + sliceHeight > maxContentBottom && endLine == lineIndex) {
                        startNextPage()
                        break
                    }
                    endLine++
                }
                if (endLine > lineIndex) {
                    val sliceStartOffset = layout.getLineStart(lineIndex)
                    val sliceEndOffset = layout.getLineEnd(endLine - 1)
                    val sliceText = content.substring(sliceStartOffset, sliceEndOffset).trimEnd('\n')
                    val sliceLayout = StaticLayout.Builder
                        .obtain(sliceText, 0, sliceText.length, bodyPaint, availableWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(2f, 1.12f)
                        .build()
                    canvas.save()
                    canvas.translate(MARGIN.toFloat(), y)
                    sliceLayout.draw(canvas)
                    canvas.restore()
                    y += sliceLayout.height + 2f
                    lineIndex = endLine
                    if (lineIndex < layout.lineCount) startNextPage()
                }
            }
            y += 14f
        }

        drawSection("Professional Summary", resume.summary)
        drawSection("Experience", resume.experience)
        drawSection("Education", resume.education)
        drawSection("Skills", resume.skills)
        drawSection("Projects", resume.projects)
        drawSection("Certifications", resume.certifications)
        drawSection("Languages", resume.languages)

        canvas.drawText(
            "Created with NEXTRA SKILL by NEXTRA AI • Page $pageNumber",
            MARGIN.toFloat(),
            (PAGE_HEIGHT - 18).toFloat(),
            footerPaint
        )
        doc.finishPage(page)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = resume.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "resume" }
        val outFile = File(outDir, "${safeName}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    /**
     * Generates a genuine OpenXML `.docx` file containing all resume sections,
     * properly XML-escaped so Microsoft Word, Google Docs, and LibreOffice open it cleanly.
     */
    fun exportResumeDocx(context: Context, resume: ResumeDoc): Result<File> = runCatching {
        fun esc(input: String): String = input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun paragraphXml(text: String, bold: Boolean = false, sizeHalfPts: Int = 21, colorHex: String = "1E293B"): String {
            val bTag = if (bold) "<w:b/>" else ""
            return """<w:p><w:r><w:rPr>$bTag<w:color w:val="$colorHex"/><w:sz w:val="$sizeHalfPts"/></w:rPr><w:t xml:space="preserve">${esc(text)}</w:t></w:r></w:p>"""
        }

        val body = StringBuilder()
        body.append(paragraphXml(resume.fullName.ifBlank { resume.title }, bold = true, sizeHalfPts = 40, colorHex = "0F172A"))
        if (resume.headline.isNotBlank()) {
            body.append(paragraphXml(resume.headline, bold = false, sizeHalfPts = 24, colorHex = "2563EB"))
        }
        val contact = listOf(resume.email, resume.phone, resume.location, resume.website)
            .filter { it.isNotBlank() }.joinToString("  •  ")
        if (contact.isNotBlank()) {
            body.append(paragraphXml(contact, bold = false, sizeHalfPts = 19, colorHex = "475569"))
        }
        fun appendSection(title: String, value: String) {
            val trimmed = value.trim()
            if (trimmed.isBlank()) return
            body.append(paragraphXml("", sizeHalfPts = 10))
            body.append(paragraphXml(title.uppercase(), bold = true, sizeHalfPts = 22, colorHex = "1D4ED8"))
            trimmed.split("\n").forEach { line ->
                body.append(paragraphXml(line, bold = false, sizeHalfPts = 20, colorHex = "1E293B"))
            }
        }
        appendSection("Professional Summary", resume.summary)
        appendSection("Experience", resume.experience)
        appendSection("Education", resume.education)
        appendSection("Skills", resume.skills)
        appendSection("Projects", resume.projects)
        appendSection("Certifications", resume.certifications)
        appendSection("Languages", resume.languages)
        body.append(paragraphXml("", sizeHalfPts = 12))
        body.append(paragraphXml("Created with NEXTRA SKILL by NEXTRA AI", bold = false, sizeHalfPts = 16, colorHex = "64748B"))

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $body
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="850" w:right="850" w:bottom="850" w:left="850"/></w:sectPr>
  </w:body>
</w:document>"""

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = resume.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "resume" }
        val outFile = File(outDir, "${safeName}.docx")
        java.util.zip.ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(name: String, xml: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rels)
            addEntry("word/document.xml", documentXml)
        }
        outFile
    }

    fun exportInterviewReportPdf(context: Context, session: InterviewSessionDoc): Result<File> = runCatching {
        val doc = PdfDocument()
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val bgPaint = Paint().apply { color = Color.rgb(10, 18, 42) }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 110f, bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Interview Practice Evaluation", MARGIN.toFloat(), 44f, titlePaint)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            textSize = 11f
        }
        canvas.drawText("${session.roleTitle} • ${session.interviewType} • ${session.difficulty}", MARGIN.toFloat(), 66f, subPaint)
        canvas.drawText(
            "Estimated Practice Score: ${session.estimatedScore}/100 (AI Estimate — not a hiring guarantee)",
            MARGIN.toFloat(),
            88f,
            subPaint.apply { color = Color.rgb(34, 211, 238) }
        )

        var y = 134f
        val maxContentBottom = PAGE_HEIGHT - 42f
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(47, 125, 255)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 8f
        }

        fun startNextPage() {
            canvas.drawText("NEXTRA SKILL Interview Report • Page $pageNumber", MARGIN.toFloat(), (PAGE_HEIGHT - 18).toFloat(), footerPaint)
            doc.finishPage(page)
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN.toFloat() + 8f
        }

        fun block(heading: String, rawText: String) {
            val text = rawText.trim()
            if (text.isBlank()) return
            if (y + 34f > maxContentBottom) startNextPage()
            canvas.drawText(heading, MARGIN.toFloat(), y, headPaint)
            y += 10f
            val availableWidth = PAGE_WIDTH - MARGIN * 2
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, bodyPaint, availableWidth)
                .setLineSpacing(2f, 1.15f)
                .build()
            var lineIndex = 0
            while (lineIndex < layout.lineCount) {
                val firstLineTop = layout.getLineTop(lineIndex)
                var endLine = lineIndex
                while (endLine < layout.lineCount) {
                    val sliceHeight = layout.getLineBottom(endLine) - firstLineTop
                    if (y + sliceHeight > maxContentBottom && endLine > lineIndex) break
                    if (y + sliceHeight > maxContentBottom && endLine == lineIndex) {
                        startNextPage()
                        break
                    }
                    endLine++
                }
                if (endLine > lineIndex) {
                    val startOffset = layout.getLineStart(lineIndex)
                    val endOffset = layout.getLineEnd(endLine - 1)
                    val sliceText = text.substring(startOffset, endOffset).trimEnd('\n')
                    val sliceLayout = StaticLayout.Builder
                        .obtain(sliceText, 0, sliceText.length, bodyPaint, availableWidth)
                        .setLineSpacing(2f, 1.15f)
                        .build()
                    canvas.save()
                    canvas.translate(MARGIN.toFloat(), y)
                    sliceLayout.draw(canvas)
                    canvas.restore()
                    y += sliceLayout.height + 2f
                    lineIndex = endLine
                    if (lineIndex < layout.lineCount) startNextPage()
                }
            }
            y += 14f
        }

        block("STRENGTHS", session.strengths.joinToString("\n• ", prefix = if (session.strengths.isNotEmpty()) "• " else ""))
        block("AREAS TO IMPROVE", session.weaknesses.joinToString("\n• ", prefix = if (session.weaknesses.isNotEmpty()) "• " else ""))
        block("MISSING POINTS", session.missingPoints.joinToString("\n• ", prefix = if (session.missingPoints.isNotEmpty()) "• " else ""))
        block("QUESTION-WISE FEEDBACK", session.questionFeedback)
        block("SUGGESTED IMPROVED ANSWERS", session.improvedAnswers)
        block("PREPARATION ROADMAP", session.roadmap)
        block("TRANSCRIPT", session.transcript)

        canvas.drawText("NEXTRA SKILL Interview Report • Page $pageNumber", MARGIN.toFloat(), (PAGE_HEIGHT - 18).toFloat(), footerPaint)
        doc.finishPage(page)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "nextra_interview_report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    fun exportStudyNotePdf(
        context: Context,
        title: String,
        subject: String,
        chapter: String,
        noteType: String,
        content: String
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val headerPaint = Paint().apply { color = Color.rgb(15, 23, 42); style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, headerPaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(125, 211, 252)
            textSize = 10f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 8f
        }

        canvas.drawText(title.take(46), MARGIN.toFloat(), 38f, titlePaint)
        val subtitle = listOf(subject, chapter, noteType).filter { it.isNotBlank() }.joinToString(" • ")
        canvas.drawText(subtitle.take(86), MARGIN.toFloat(), 60f, subPaint)
        canvas.drawText("NEXTRA SKILL Study Academy", MARGIN.toFloat(), 76f, subPaint.apply { color = Color.rgb(203, 213, 225); textSize = 8.5f })

        var y = 114f
        val maxContentBottom = PAGE_HEIGHT - 40f
        val availableWidth = PAGE_WIDTH - MARGIN * 2

        fun startNextPage() {
            canvas.drawText("NEXTRA SKILL Study Notes • Page $pageNumber", MARGIN.toFloat(), (PAGE_HEIGHT - 18).toFloat(), footerPaint)
            doc.finishPage(page)
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN.toFloat() + 6f
        }

        val cleanText = content.trim().ifBlank { "No content" }
        val layout = StaticLayout.Builder
            .obtain(cleanText, 0, cleanText.length, bodyPaint, availableWidth)
            .setLineSpacing(2.5f, 1.18f)
            .build()

        var lineIndex = 0
        while (lineIndex < layout.lineCount) {
            val firstLineTop = layout.getLineTop(lineIndex)
            var endLine = lineIndex
            while (endLine < layout.lineCount) {
                val sliceHeight = layout.getLineBottom(endLine) - firstLineTop
                if (y + sliceHeight > maxContentBottom && endLine > lineIndex) break
                if (y + sliceHeight > maxContentBottom && endLine == lineIndex) {
                    startNextPage()
                    break
                }
                endLine++
            }
            if (endLine > lineIndex) {
                val sliceStart = layout.getLineStart(lineIndex)
                val sliceEnd = layout.getLineEnd(endLine - 1)
                val sliceText = cleanText.substring(sliceStart, sliceEnd).trimEnd('\n')
                val sliceLayout = StaticLayout.Builder
                    .obtain(sliceText, 0, sliceText.length, bodyPaint, availableWidth)
                    .setLineSpacing(2.5f, 1.18f)
                    .build()
                canvas.save()
                canvas.translate(MARGIN.toFloat(), y)
                sliceLayout.draw(canvas)
                canvas.restore()
                y += sliceLayout.height + 2f
                lineIndex = endLine
                if (lineIndex < layout.lineCount) startNextPage()
            }
        }

        canvas.drawText("NEXTRA SKILL Study Notes • Page $pageNumber", MARGIN.toFloat(), (PAGE_HEIGHT - 18).toFloat(), footerPaint)
        doc.finishPage(page)

        val safeFile = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(36).ifBlank { "study_note" }
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "nextra_${safeFile}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    /**
     * Generates a genuine OpenXML `.docx` study note file properly XML-escaped.
     */
    fun exportStudyNoteDocx(
        context: Context,
        title: String,
        subject: String,
        chapter: String,
        noteType: String,
        content: String
    ): Result<File> = runCatching {
        fun esc(input: String): String = input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun paragraphXml(text: String, bold: Boolean = false, sizeHalfPts: Int = 21, colorHex: String = "1E293B"): String {
            val bTag = if (bold) "<w:b/>" else ""
            return """<w:p><w:r><w:rPr>$bTag<w:color w:val="$colorHex"/><w:sz w:val="$sizeHalfPts"/></w:rPr><w:t xml:space="preserve">${esc(text)}</w:t></w:r></w:p>"""
        }

        val body = StringBuilder()
        body.append(paragraphXml(title.ifBlank { "Study Note" }, bold = true, sizeHalfPts = 36, colorHex = "0F172A"))
        val subtitle = listOf(subject, chapter, noteType).filter { it.isNotBlank() }.joinToString("  •  ")
        if (subtitle.isNotBlank()) {
            body.append(paragraphXml(subtitle, bold = false, sizeHalfPts = 20, colorHex = "2563EB"))
        }
        body.append(paragraphXml("", sizeHalfPts = 10))
        content.trim().ifBlank { "No content" }.split("\n").forEach { line ->
            body.append(paragraphXml(line, bold = false, sizeHalfPts = 21, colorHex = "1E293B"))
        }
        body.append(paragraphXml("", sizeHalfPts = 12))
        body.append(paragraphXml("Created with NEXTRA SKILL Study Academy", bold = false, sizeHalfPts = 16, colorHex = "64748B"))

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $body
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="850" w:right="850" w:bottom="850" w:left="850"/></w:sectPr>
  </w:body>
</w:document>"""

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(36).ifBlank { "study_note" }
        val outFile = File(outDir, "nextra_${safeName}_${System.currentTimeMillis()}.docx")
        java.util.zip.ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(name: String, xml: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rels)
            addEntry("word/document.xml", documentXml)
        }
        outFile
    }

    /**
     * Validates a relative zip entry path and rejects Zip Slip traversal sequences (`..`, absolute paths, backslashes).
     */
    fun sanitizeZipEntryPath(rawPath: String): String {
        val normalized = rawPath.replace('\\', '/').trim()
        require(normalized.isNotBlank()) { "File path cannot be empty." }
        require(!normalized.startsWith("/")) { "Absolute file paths are not allowed: $rawPath" }
        val segments = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        require(segments.isNotEmpty()) { "Invalid file path: $rawPath" }
        require(segments.none { it == ".." || it.contains('\u0000') }) { "Path traversal is not allowed: $rawPath" }
        return segments.joinToString("/")
    }

    /**
     * Exports a multi-file Coding Studio project into a real `.zip` archive with strict entry path sanitization.
     */
    fun exportProjectZip(
        context: Context,
        projectName: String,
        files: List<Pair<String, String>>
    ): Result<File> = runCatching {
        require(files.isNotEmpty()) { "Project has no files to export." }
        val sanitizedEntries = files.map { (path, content) -> sanitizeZipEntryPath(path) to content }
        val rootFolder = projectName.lowercase().replace(Regex("[^a-z0-9_\\-]+"), "_").trim('_').take(36).ifBlank { "nextra_project" }
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "${rootFolder}_${System.currentTimeMillis()}.zip")
        val seen = mutableSetOf<String>()
        java.util.zip.ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            sanitizedEntries.forEach { (relPath, content) ->
                val fullEntry = "$rootFolder/$relPath"
                if (seen.add(fullEntry)) {
                    zos.putNextEntry(java.util.zip.ZipEntry(fullEntry))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
        }
        outFile
    }

    fun exportTextOrJson(context: Context, fileName: String, content: String): Result<File> = runCatching {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, fileName)
        outFile.writeText(content)
        outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun sharePlainText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }
}
