// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.io.File
import java.io.FileNotFoundException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.io.files.Path

/** Archives with `java.util.zip`, for Android and desktop. Logs are text, so they deflate to a fraction. */
@ContributesBinding(AppScope::class)
@Inject
class ZipReportArchiver : ReportArchiver {

  override fun archive(entries: List<ReportEntry>, destination: Path) {
    ZipOutputStream(File(destination.toString()).outputStream().buffered()).use { zip ->
      entries.forEach { entry ->
        when (entry) {
          is ReportEntry.Text -> {
            zip.putNextEntry(ZipEntry(entry.name))
            zip.write(entry.content.encodeToByteArray())
            zip.closeEntry()
          }

          is ReportEntry.File -> {
            // Opened before the entry is started: a log that rolled away since it was listed is
            // left out rather than archived as an empty file.
            val input = try {
              File(entry.source.toString()).inputStream()
            } catch (_: FileNotFoundException) {
              return@forEach
            }
            input.use {
              zip.putNextEntry(ZipEntry(entry.name))
              it.copyTo(zip)
              zip.closeEntry()
            }
          }
        }
      }
    }
  }
}
