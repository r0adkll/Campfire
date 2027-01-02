// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.app.ApplicationUrls
import app.campfire.diagnostics.api.ReportExport
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class GitHubIssueReporterTest {

  private val logs = FakeDiagnosticLogs()
  private var reports = FakeDiagnosticReports()
  private var exporter = FakeReportExporter()

  private fun reporter() = GitHubIssueReporter(
    applicationInfo = applicationInfo(),
    applicationUrls = ApplicationUrls(),
    logs = logs,
    reports = reports,
    exporter = exporter,
  )

  private val base = "https://github.com/r0adkll/Campfire/issues/new?template=bug_report.yml"
  private val appVersion = "&app-version=1.4.0%20%281040099%29%20Alpha%20%5B220c0be%5D"
  private val device = "&device=Google%20Pixel%209%20%28Android%2016%2C%20SDK%2036%29"

  @Test
  fun `fills in the app version and device, and collects nothing without logs`() = runTest {
    val draft = reporter().draft()

    assertThat(draft.url).isEqualTo(base + appVersion + device)
    assertThat(draft.attachment).isNull()
    assertThat(exporter.exported).isEmpty()
  }

  @Test
  fun `fills in the server version when there is one`() = runTest {
    val draft = reporter().draft(serverVersion = "2.17.5")

    assertThat(draft.url).isEqualTo("$base$appVersion&server-version=2.17.5$device")
  }

  @Test
  fun `a blank server version is left for the user to fill in`() = runTest {
    assertThat(reporter().draft(serverVersion = " ").url).isEqualTo(base + appVersion + device)
  }

  @Test
  fun `with logs, exports a report and names the file to attach`() = runTest {
    logs.size = 1024L

    val draft = reporter().draft()

    assertThat(draft.attachment).isEqualTo(ReportExport.Saved("campfire-report-20261228-143210.zip"))
    assertThat(exporter.exported.single().fileName).isEqualTo("campfire-report-20261228-143210.zip")
    assertThat(draft.url).isEqualTo(
      base + appVersion + device +
        "&logs=Attach%20the%20diagnostic%20report%20Campfire%20saved%20to%20your%20Downloads%20folder" +
        "%3A%20campfire-report-20261228-143210.zip",
    )
  }

  @Test
  fun `names the folder when the report is not in Downloads`() = runTest {
    logs.size = 1024L
    exporter = FakeReportExporter { ReportExport.Saved(it.fileName, directory = "/home/listener") }

    val draft = reporter().draft()

    assertThat(draft.url).isEqualTo(
      base + appVersion + device +
        "&logs=Attach%20the%20diagnostic%20report%20Campfire%20saved%20to%20%2Fhome%2Flistener" +
        "%3A%20campfire-report-20261228-143210.zip",
    )
  }

  @Test
  fun `a report that could not be saved still leaves an issue to file`() = runTest {
    logs.size = 1024L
    val failure = ReportExport.Failed(IOException("no space left"))
    exporter = FakeReportExporter { failure }

    val draft = reporter().draft()

    assertThat(draft.url).isEqualTo(base + appVersion + device)
    assertThat(draft.attachment).isEqualTo(failure)
  }

  @Test
  fun `a report that could not be collected still leaves an issue to file`() = runTest {
    logs.size = 1024L
    reports = FakeDiagnosticReports(failure = IOException("disk went away"))

    val draft = reporter().draft()

    assertThat(draft.url).isEqualTo(base + appVersion + device)
    assertThat(draft.attachment).isNotNull().isInstanceOf<ReportExport.Failed>()
    assertThat(exporter.exported).isEmpty()
  }

  @Test
  fun `where reports are not supported, only the issue is drafted`() = runTest {
    logs.size = 1024L
    reports = FakeDiagnosticReports(isSupported = false)

    val draft = reporter().draft()

    assertThat(draft.url).isEqualTo(base + appVersion + device)
    assertThat(draft.attachment).isNull()
    assertThat(reports.collected).isEqualTo(0)
  }

  @Test
  fun `query values keep only unreserved characters`() {
    assertThat("AZaz09-._~".encodeQueryValue()).isEqualTo("AZaz09-._~")
    assertThat("a b&c=d/e?f#g+h".encodeQueryValue()).isEqualTo("a%20b%26c%3Dd%2Fe%3Ff%23g%2Bh")
    assertThat("Fold · é".encodeQueryValue()).isEqualTo("Fold%20%C2%B7%20%C3%A9")
  }
}
