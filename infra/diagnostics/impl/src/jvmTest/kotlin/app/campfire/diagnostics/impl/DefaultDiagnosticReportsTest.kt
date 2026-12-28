// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.diagnostics.api.DiagnosticSource
import app.campfire.logging.FileBark
import app.campfire.logging.FileLogging
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import java.io.File
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.io.files.Path

class DefaultDiagnosticReportsTest {

  private val root: File = createTempDirectory("reports").toFile()
  private val reportDir = File(root, "out")
  private val started = mutableListOf<FileLogging>()

  @AfterTest
  fun cleanUp() {
    runBlocking { started.forEach { it.setEnabled(false) } }
    root.deleteRecursively()
  }

  private fun reports(vararg sources: DiagnosticSource) = DefaultDiagnosticReports(
    sources = sources.toSet(),
    archiver = ZipReportArchiver(),
    storage = { reportDir.path },
    fatherTime = FixedTime(),
    dispatchers = testDispatchers(Dispatchers.Unconfined),
  )

  /** Every entry of the archive, by name, in the order it was written. */
  private fun File.unzip(): Map<String, String> = ZipFile(this).use { zip ->
    zip.entries().asSequence().associate { it.name to zip.getInputStream(it).readBytes().decodeToString() }
  }

  @Test
  fun `archives what every source adds, sorted by name`() = runTest {
    val notes = File(root, "notes.txt").apply { writeText("from a file") }

    val report = reports(
      DiagnosticSource { it.text("zebra.txt", "last") },
      DiagnosticSource {
        it.file("files/notes.txt", Path(notes.path))
        it.text("about.txt", "first")
      },
    ).collect()

    assertThat(report.fileName).isEqualTo("campfire-report-20261228-143210.zip")
    assertThat(report.entries).containsExactly("about.txt", "files/notes.txt", "zebra.txt")
    val archive = File(report.archive.toString())
    assertThat(archive.parentFile).isEqualTo(reportDir)
    assertThat(report.sizeBytes).isEqualTo(archive.length())
    assertThat(archive.unzip().toList()).containsExactly(
      "about.txt" to "first",
      "files/notes.txt" to "from a file",
      "zebra.txt" to "last",
    )
  }

  @Test
  fun `a failing source is noted and the rest is still collected`() = runTest {
    class BrokenSource : DiagnosticSource {
      override suspend fun contribute(report: app.campfire.diagnostics.api.ReportBuilder) =
        throw IOException("trace buffer unavailable")
    }

    val report = reports(BrokenSource(), DiagnosticSource { it.text("about.txt", "still here") }).collect()

    assertThat(File(report.archive.toString()).unzip()).isEqualTo(
      mapOf(
        "about.txt" to "still here",
        "collection-errors.txt" to "BrokenSource: java.io.IOException: trace buffer unavailable\n",
      ),
    )
  }

  @Test
  fun `two sources using one name both keep their file`() = runTest {
    val report = reports(
      DiagnosticSource {
        it.text("notes.txt", "one")
        it.text("notes.txt", "two")
        it.text("notes.txt", "three")
        it.text("logs/raw", "a")
        it.text("logs/raw", "b")
      },
    ).collect()

    assertThat(report.entries).containsExactly("logs/raw", "logs/raw-2", "notes-2.txt", "notes-3.txt", "notes.txt")
  }

  @Test
  fun `a file that is gone by the time it is archived is left out`() = runTest {
    val report = reports(
      DiagnosticSource {
        it.file("logs/campfire.log.2", Path(File(root, "rolled-away").path))
        it.text("about.txt", "kept")
      },
    ).collect()

    assertThat(File(report.archive.toString()).unzip().keys.toList()).containsExactly("about.txt")
  }

  @Test
  fun `only the newest report is kept`() = runTest {
    reportDir.mkdirs()
    val stale = File(reportDir, "campfire-report-20261201-090000.zip").apply { writeText("old") }

    val report = reports(DiagnosticSource { it.text("about.txt", "new") }).collect()

    assertThat(stale.exists()).isEqualTo(false)
    assertThat(reportDir.list()!!.toList()).containsExactly(report.fileName)
  }

  @Test
  fun `the log files go in with everything logged so far`() = runBlocking {
    val logDir = File(root, "logs")
    val logging = FileLogging(Path(logDir.path), header = { "Campfire test" }).also { started += it }
    logging.setEnabled(true)
    File(logDir, "${FileBark.FILE_NAME}.1").writeText("an older file\n")
    app.campfire.core.logging.bark("ReportTest") { "the line right before export" }

    val report = reports(LogFilesSource(logging)).collect()

    assertThat(report.entries).containsExactly("logs/campfire.log", "logs/campfire.log.1")
    val contents = File(report.archive.toString()).unzip()
    assertThat(contents.getValue("logs/campfire.log.1")).isEqualTo("an older file\n")
    val current = contents.getValue("logs/campfire.log")
    assertThat(current.startsWith("=== Campfire test ===\n")).isTrue()
    assertThat(current.trimEnd().endsWith("ReportTest: the line right before export")).isTrue()
  }

  @Test
  fun `the file stamp sorts by time`() {
    assertThat(kotlinx.datetime.LocalDateTime(2027, 1, 5, 9, 3, 7).fileStamp()).isEqualTo("20270105-090307")
  }
}
