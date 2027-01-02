// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.di.AppScope
import app.campfire.diagnostics.api.DiagnosticSource
import app.campfire.diagnostics.api.ReportBuilder
import app.campfire.logging.FileLogging
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding

/** The collected log files, under `logs/`, with everything logged so far written out first. */
@ContributesIntoSet(AppScope::class, binding = binding<DiagnosticSource>())
@Inject
class LogFilesSource(
  private val fileLogging: FileLogging,
) : DiagnosticSource {

  override suspend fun contribute(report: ReportBuilder) {
    fileLogging.flush()
    fileLogging.files().forEach { report.file("logs/${it.name}", it) }
  }
}
