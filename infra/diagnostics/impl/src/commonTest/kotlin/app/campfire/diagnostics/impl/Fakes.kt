// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.app.ApplicationInfo
import app.campfire.core.app.BuildCommit
import app.campfire.core.app.Flavor
import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.time.FatherTime
import app.campfire.diagnostics.api.DiagnosticLogs
import app.campfire.diagnostics.api.DiagnosticReport
import app.campfire.diagnostics.api.DiagnosticReports
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportExporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.io.files.Path

internal fun testDispatchers(dispatcher: CoroutineDispatcher) = DispatcherProvider(
  io = dispatcher,
  databaseWrite = dispatcher,
  databaseRead = dispatcher,
  computation = dispatcher,
  main = dispatcher,
)

internal class FixedTime(private val now: LocalDateTime = LocalDateTime(2026, 12, 28, 14, 32, 10)) : FatherTime {
  override fun now(): LocalDateTime = now
  override fun today(): LocalDate = now.date
  override fun nowInEpochMillis(): Long = now.toInstant(TimeZone.UTC).toEpochMilliseconds()
}

internal fun applicationInfo(
  manufacturer: String? = "Google",
  model: String? = "Pixel 9",
  commit: BuildCommit? = BuildCommit(time = null, sha = "220c0be"),
) = ApplicationInfo(
  packageName = "app.campfire.android",
  debugBuild = false,
  flavor = Flavor.Alpha,
  versionName = "1.4.0",
  versionCode = 1040099,
  osName = "Android",
  osVersion = "36",
  buildCommit = commit,
  manufacturer = manufacturer,
  model = model,
  sdkVersion = 36,
  osRelease = "16",
)

internal class FakeDiagnosticLogs(
  override val isSupported: Boolean = true,
  override val alwaysOn: Boolean = false,
  enabled: Boolean = false,
  var size: Long = 0L,
) : DiagnosticLogs {
  override val redacted: Boolean = true
  override val maxSizeBytes: Long = 15L * 1024 * 1024
  override val enabled = MutableStateFlow(enabled)

  override suspend fun setEnabled(enabled: Boolean) {
    this.enabled.value = enabled
  }

  override suspend fun sizeBytes(): Long = size

  override suspend fun delete() {
    size = 0L
  }
}

internal class FakeDiagnosticReports(
  override val isSupported: Boolean = true,
  private val failure: Exception? = null,
) : DiagnosticReports {
  var collected = 0

  override suspend fun collect(): DiagnosticReport {
    failure?.let { throw it }
    collected++
    return DiagnosticReport(
      archive = Path("/tmp/campfire-report-20261228-143210.zip"),
      fileName = "campfire-report-20261228-143210.zip",
      sizeBytes = 42L,
      entries = listOf("about.txt"),
    )
  }
}

internal class FakeReportExporter(
  private val result: (DiagnosticReport) -> ReportExport = { ReportExport.Saved(it.fileName) },
) : ReportExporter {
  val exported = mutableListOf<DiagnosticReport>()

  override suspend fun export(report: DiagnosticReport): ReportExport {
    exported += report
    return result(report)
  }
}
