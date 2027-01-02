// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.api

/**
 * Gets a [DiagnosticReport] out of the app's private storage to where the user can reach it, so
 * they can attach it to a bug report themselves.
 */
interface ReportExporter {
  suspend fun export(report: DiagnosticReport): ReportExport
}

sealed interface ReportExport {

  /**
   * The report is in the user's files as [fileName]: in the device's Downloads folder, or in
   * [directory] where there is no such folder.
   *
   * @param uri where other apps can open the saved file, on a platform that hands files to them
   * by address; what a [ReportSharer] shares
   */
  data class Saved(
    val fileName: String,
    val directory: String? = null,
    val uri: String? = null,
  ) : ReportExport

  data class Failed(val cause: Throwable) : ReportExport
}
