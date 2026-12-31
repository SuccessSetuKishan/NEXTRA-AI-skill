package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.StudyAlarmRecord
import com.example.data.StudyNoteRecord
import com.example.data.StudyPreferences
import com.example.data.StudioDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun studyModels_jsonRoundTripPreservesFields() {
    val prefs = StudyPreferences(
      track = "College / University",
      degree = "B.Tech / BE (Engineering)",
      university = "AKTU",
      semester = "Semester 4",
      activeSubject = "Programming / CS",
      explanationLanguage = "Hinglish",
      keepTermsInEnglish = true,
      dailyTargetMinutes = 90
    )
    assertEquals(prefs, StudyPreferences.fromJsonString(prefs.toJsonString()))

    val alarm = StudyAlarmRecord(
      docId = "a1",
      alarmCode = 421,
      subject = "Mathematics",
      chapter = "Calculus",
      hour = 6,
      minute = 30,
      durationMinutes = 60,
      repeatDays = listOf("Mon", "Wed", "Fri"),
      snoozeMinutes = 10,
      enabled = true
    )
    assertEquals("6:30 AM", alarm.formattedTime())
    val decodedAlarm = StudyAlarmRecord.fromDoc(
      StudioDocument(id = "a1", title = "Mathematics", content = alarm.toJsonString())
    )
    assertEquals(alarm, decodedAlarm)

    val note = StudyNoteRecord(
      docId = "n1",
      subject = "Biology",
      chapter = "Cell",
      noteType = "Formula Sheet",
      title = "Cell Notes",
      content = "Mitochondria is the powerhouse.",
      favorite = true,
      updatedEpochMs = 123456L
    )
    val decodedNote = StudyNoteRecord.fromDoc(
      StudioDocument(id = "n1", title = note.title, content = note.content, factsInput = note.toMetadataJson())
    )
    assertEquals(note, decodedNote)
  }

  @Test
  fun codingProject_jsonRoundTripAndJsonSyntaxCheck() {
    val tpl = com.example.data.CodingCatalog.starterTemplates.first()
    val project = com.example.data.CodingCatalog.createProjectFromTemplate(tpl).copy(docId = "proj_1")
    val doc = StudioDocument(
      id = project.docId,
      docType = com.example.data.CODING_PROJECT_DOC_TYPE,
      title = project.name,
      content = project.toJsonString()
    )
    val decoded = com.example.data.CodingProject.fromDocument(doc)
    assertEquals(project.docId, decoded?.docId)
    assertEquals(project.name, decoded?.name)
    assertEquals(project.files.size, decoded?.files?.size)
    assertEquals(project.files.first().path, decoded?.files?.first()?.path)

    val badJson = "{\n  \"name\": \"broken\",\n}"
    val jsonIssues = com.example.data.CodingSyntaxHelper.analyze("data.json", "json", badJson)
    assertTrue(jsonIssues.any { it.severity == "ERROR" && it.message.contains("JSON", true) })
  }

  @Test
  fun exporter_createsValidProjectZipAndBlocksZipSlipAndCreatesDocx() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val zipResult = com.example.core.NextraExporter.exportProjectZip(
      context = context,
      projectName = "Demo Web",
      files = listOf(
        "index.html" to "<h1>Hello</h1>",
        "css/style.css" to "body { margin: 0; }"
      )
    )
    assertTrue(zipResult.isSuccess)
    val zipFile = zipResult.getOrThrow()
    java.util.zip.ZipFile(zipFile).use { zf ->
      val names = zf.entries().toList().map { it.name }.toSet()
      assertTrue(names.contains("demo_web/index.html"))
      assertTrue(names.contains("demo_web/css/style.css"))
    }

    val traversalResult = com.example.core.NextraExporter.exportProjectZip(
      context = context,
      projectName = "Evil",
      files = listOf("../escape.txt" to "nope")
    )
    assertTrue("Expected Zip Slip path to be rejected", traversalResult.isFailure)

    val docxResult = com.example.core.NextraExporter.exportStudyNoteDocx(
      context = context,
      title = "Newton Laws",
      subject = "Physics",
      chapter = "Force",
      noteType = "Revision Sheet",
      content = "F = m * a\nEvery action has an equal and opposite reaction."
    )
    assertTrue(docxResult.isSuccess)
    val docxFile = docxResult.getOrThrow()
    java.util.zip.ZipFile(docxFile).use { zf ->
      val names = zf.entries().toList().map { it.name }.toSet()
      assertTrue(names.contains("[Content_Types].xml"))
      assertTrue(names.contains("_rels/.rels"))
      assertTrue(names.contains("word/document.xml"))
    }
  }

  @Test
  fun localCodeStore_persistsSavedCodesVersionsProgressAndExportsBackup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val tempDir = java.io.File(context.cacheDir, "code_store_test_${System.nanoTime()}")
    val store = com.example.core.LocalCodeStore(tempDir)
    val item = com.example.data.SavedCodeItem(
      id = "s1",
      title = "Sum Function",
      folderName = "My Web Projects",
      languageId = "javascript",
      code = "function add(a,b){return a+b;}",
      linkedQuestionId = "js_sum_function",
      status = "Solved",
      testPassedCount = 4,
      testTotalCount = 4,
      currentVersionNumber = 2
    )
    val ver = com.example.data.CodeVersionEntry(
      versionId = "v1",
      savedCodeId = "s1",
      versionNumber = 1,
      code = "function add(a,b){return 0;}",
      note = "Initial draft"
    )
    val progress = com.example.data.CodingProgressSummary(
      solvedCount = 1,
      attemptedCount = 2,
      passedCount = 1,
      failedCount = 1,
      testsPassedTotal = 4,
      languagesUsed = listOf("javascript"),
      completedTopics = listOf("Functions")
    )
    store.saveAllCodes(listOf(item))
    store.saveAllVersions(listOf(ver))
    store.saveProgress(progress)

    val loadedCodes = store.loadSavedCodes()
    assertEquals(1, loadedCodes.size)
    assertEquals("Sum Function", loadedCodes.first().title)
    assertEquals(1, store.loadVersions().size)
    assertEquals(4, store.loadProgress().testsPassedTotal)
    val backup = store.exportFullBackupJson()
    assertTrue(backup.contains("Sum Function"))
    assertTrue(backup.contains("Initial draft"))
    tempDir.deleteRecursively()
  }
}


