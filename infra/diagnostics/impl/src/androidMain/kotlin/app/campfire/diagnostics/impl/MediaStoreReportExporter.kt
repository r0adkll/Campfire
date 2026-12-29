// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import android.app.Application
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.diagnostics.api.DiagnosticReport
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportExporter
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.io.File
import java.io.IOException
import kotlinx.coroutines.withContext

/**
 * Saves the report to the device's Downloads folder through MediaStore, which needs no
 * permission and no file picker. Downloads is where a browser's "attach a file" looks first,
 * and attaching the report to a GitHub issue is what it is for.
 */
@ContributesBinding(AppScope::class)
@Inject
class MediaStoreReportExporter(
  private val application: Application,
  private val dispatchers: DispatcherProvider,
) : ReportExporter {

  override suspend fun export(report: DiagnosticReport): ReportExport = withContext(dispatchers.io) {
    val resolver = application.contentResolver
    val pending = ContentValues().apply {
      put(MediaStore.Downloads.DISPLAY_NAME, report.fileName)
      put(MediaStore.Downloads.MIME_TYPE, REPORT_MIME_TYPE)
      put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
      // Hidden from other apps until it is whole.
      put(MediaStore.Downloads.IS_PENDING, 1)
    }

    val uri = try {
      resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, pending)
    } catch (e: Exception) {
      return@withContext failed(e)
    } ?: return@withContext failed(IOException("MediaStore returned no row for the report"))

    try {
      val output = resolver.openOutputStream(uri) ?: throw IOException("MediaStore opened no stream for $uri")
      output.use { out -> File(report.archive.toString()).inputStream().use { it.copyTo(out) } }
      resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
      ReportExport.Saved(report.fileName, uri = uri.toString())
    } catch (e: Exception) {
      // Don't leave a half-written report behind in the user's files.
      runCatching { resolver.delete(uri, null, null) }
      failed(e)
    }
  }

  private fun failed(cause: Exception): ReportExport.Failed {
    bark(LogPriority.WARN, throwable = cause) { "Saving the diagnostic report to Downloads failed" }
    return ReportExport.Failed(cause)
  }
}
