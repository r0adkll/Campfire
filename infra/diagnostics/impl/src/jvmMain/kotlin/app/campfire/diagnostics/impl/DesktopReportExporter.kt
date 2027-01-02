// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.diagnostics.api.DiagnosticReport
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportExporter
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.withContext

/** Saves the report to the user's Downloads folder and shows it in the file manager. */
@ContributesBinding(AppScope::class)
@Inject
class DesktopReportExporter(
  private val dispatchers: DispatcherProvider,
) : ReportExporter {

  override suspend fun export(report: DiagnosticReport): ReportExport = withContext(dispatchers.io) {
    try {
      val home = File(System.getProperty("user.home"))
      val saved = saveReport(report, home)
      reveal(saved)
      // Named only when it isn't the Downloads folder the user would expect.
      ReportExport.Saved(saved.name, directory = saved.parentFile.path.takeIf { saved.parentFile.name != DOWNLOADS })
    } catch (e: Exception) {
      bark(LogPriority.WARN, throwable = e) { "Saving the diagnostic report failed" }
      ReportExport.Failed(e)
    }
  }

  private fun reveal(file: File) {
    try {
      val desktop = Desktop.getDesktop()
      when {
        desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR) -> desktop.browseFileDirectory(file)
        desktop.isSupported(Desktop.Action.OPEN) -> desktop.open(file.parentFile)
      }
    } catch (_: Exception) {
      // The report is saved either way; the confirmation says where.
    }
  }
}

/**
 * Copies the report into [home]'s Downloads folder, or [home] itself where there is none (some
 * Linux desktops), without overwriting a file already there.
 */
internal fun saveReport(report: DiagnosticReport, home: File): File {
  val directory = File(home, DOWNLOADS).takeIf { it.isDirectory } ?: home
  var destination = File(directory, report.fileName)
  var copy = 2
  while (destination.exists()) {
    destination = File(directory, "${report.fileName.removeSuffix(".zip")}-$copy.zip")
    copy++
  }
  File(report.archive.toString()).copyTo(destination)
  return destination
}

private const val DOWNLOADS = "Downloads"
