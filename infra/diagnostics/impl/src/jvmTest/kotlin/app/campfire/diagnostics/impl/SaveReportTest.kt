// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.diagnostics.api.DiagnosticReport
import assertk.assertThat
import assertk.assertions.isEqualTo
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.io.files.Path

class SaveReportTest {

  private val root: File = createTempDirectory("save-report").toFile()
  private val home = File(root, "home").apply { mkdirs() }
  private val archive = File(root, "campfire-report-20261228-143210.zip").apply { writeText("zip bytes") }
  private val report = DiagnosticReport(
    archive = Path(archive.path),
    fileName = archive.name,
    sizeBytes = archive.length(),
    entries = listOf("about.txt"),
  )

  @AfterTest
  fun cleanUp() {
    root.deleteRecursively()
  }

  @Test
  fun `saves into the Downloads folder`() {
    val downloads = File(home, "Downloads").apply { mkdirs() }

    val saved = saveReport(report, home)

    assertThat(saved).isEqualTo(File(downloads, "campfire-report-20261228-143210.zip"))
    assertThat(saved.readText()).isEqualTo("zip bytes")
  }

  @Test
  fun `saves into the home folder where there is no Downloads`() {
    assertThat(saveReport(report, home)).isEqualTo(File(home, "campfire-report-20261228-143210.zip"))
  }

  @Test
  fun `never overwrites a report already saved`() {
    val downloads = File(home, "Downloads").apply { mkdirs() }
    File(downloads, report.fileName).writeText("an earlier export")

    val second = saveReport(report, home)
    val third = saveReport(report, home)

    assertThat(second.name).isEqualTo("campfire-report-20261228-143210-2.zip")
    assertThat(third.name).isEqualTo("campfire-report-20261228-143210-3.zip")
    assertThat(File(downloads, report.fileName).readText()).isEqualTo("an earlier export")
  }
}
