// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.api

import kotlinx.io.files.Path

/**
 * Collects everything worth attaching to a bug report into one archive. This is the single place
 * a report comes from: saving it to the device, filing an issue, or any later way of sending one
 * all start with [collect] and differ only in what they do with the [DiagnosticReport].
 */
interface DiagnosticReports {

  /** False where this platform can't build a report yet; [collect] then throws. */
  val isSupported: Boolean

  /** Runs every [DiagnosticSource] and archives what they add, in the app's private storage. */
  suspend fun collect(): DiagnosticReport
}

/** A collected report: one zip in the app's private storage, replaced by the next one collected. */
data class DiagnosticReport(
  val archive: Path,
  /** The name to give the file wherever it goes, e.g. `campfire-report-20261228-143210.zip`. */
  val fileName: String,
  val sizeBytes: Long,
  /** The files inside, by their path in the archive. */
  val entries: List<String>,
)
