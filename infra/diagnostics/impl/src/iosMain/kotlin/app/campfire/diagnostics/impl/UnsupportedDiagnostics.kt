// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.di.AppScope
import app.campfire.diagnostics.api.DiagnosticLogs
import app.campfire.diagnostics.api.DiagnosticReport
import app.campfire.diagnostics.api.DiagnosticReports
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportExporter
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// iOS keeps no log file and builds no report yet. Bringing it over takes a FileLogging started
// in the app's entry point, a ReportArchiver, a ReportExporter, and a ReportSharer that presents
// the share sheet; with those bound, these three go away and the common implementations take over.

@ContributesBinding(AppScope::class, replaces = [DefaultDiagnosticLogs::class])
@Inject
class UnsupportedDiagnosticLogs : DiagnosticLogs {
  override val isSupported: Boolean = false
  override val alwaysOn: Boolean = false
  override val redacted: Boolean = true
  override val maxSizeBytes: Long = 0L
  override val enabled: StateFlow<Boolean> = MutableStateFlow(false)
  override suspend fun setEnabled(enabled: Boolean) = Unit
  override suspend fun sizeBytes(): Long = 0L
  override suspend fun delete() = Unit
}

@ContributesBinding(AppScope::class, replaces = [DefaultDiagnosticReports::class])
@Inject
class UnsupportedDiagnosticReports : DiagnosticReports {
  override val isSupported: Boolean = false
  override suspend fun collect(): DiagnosticReport =
    throw UnsupportedOperationException("Diagnostic reports are not collected on iOS yet")
}

@ContributesBinding(AppScope::class)
@Inject
class UnsupportedReportExporter : ReportExporter {
  override suspend fun export(report: DiagnosticReport): ReportExport =
    ReportExport.Failed(UnsupportedOperationException("Diagnostic reports cannot be exported on iOS yet"))
}
