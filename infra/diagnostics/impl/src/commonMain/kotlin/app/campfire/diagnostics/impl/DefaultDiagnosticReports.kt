// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.core.time.FatherTime
import app.campfire.diagnostics.api.DiagnosticReport
import app.campfire.diagnostics.api.DiagnosticReports
import app.campfire.diagnostics.api.DiagnosticSource
import app.campfire.diagnostics.api.ReportBuilder
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class DefaultDiagnosticReports(
  private val sources: Set<DiagnosticSource>,
  private val archiver: ReportArchiver,
  private val storage: ReportStorage,
  private val fatherTime: FatherTime,
  private val dispatchers: DispatcherProvider,
) : DiagnosticReports {

  override val isSupported: Boolean = true

  override suspend fun collect(): DiagnosticReport = withContext(dispatchers.io) {
    val collector = EntryCollector()
    val failures = mutableListOf<String>()
    sources.forEach { source ->
      try {
        source.contribute(collector)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        // One source failing must not cost the user the rest of the report.
        bark(LogPriority.WARN, throwable = e) { "A diagnostic source failed; leaving it out of the report" }
        failures += "${source::class.simpleName}: $e"
      }
    }
    if (failures.isNotEmpty()) {
      collector.text(FAILURES_NAME, failures.joinToString("\n", postfix = "\n"))
    }
    val entries = collector.entries.sortedBy { it.name }

    val directory = Path(storage.directory())
    SystemFileSystem.createDirectories(directory)
    // Only the newest report is kept: each holds a copy of every log.
    SystemFileSystem.list(directory).forEach { SystemFileSystem.delete(it, mustExist = false) }

    val fileName = "campfire-report-${fatherTime.now().fileStamp()}.zip"
    val archive = Path(directory, fileName)
    archiver.archive(entries, archive)

    DiagnosticReport(
      archive = archive,
      fileName = fileName,
      sizeBytes = SystemFileSystem.metadataOrNull(archive)?.size ?: 0L,
      entries = entries.map { it.name },
    )
  }

  private class EntryCollector : ReportBuilder {
    val entries = mutableListOf<ReportEntry>()

    override fun text(name: String, content: String) {
      entries += ReportEntry.Text(unique(name), content)
    }

    override fun file(name: String, source: Path) {
      entries += ReportEntry.File(unique(name), source)
    }

    /** Two sources picking the same name both keep their file: the later one is numbered. */
    private fun unique(name: String): String {
      if (entries.none { it.name == name }) return name
      val extension = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() && '/' !in it }
      val stem = if (extension != null) name.removeSuffix(".$extension") else name
      var index = 2
      while (true) {
        val candidate = if (extension != null) "$stem-$index.$extension" else "$stem-$index"
        if (entries.none { it.name == candidate }) return candidate
        index++
      }
    }
  }

  companion object {
    const val FAILURES_NAME = "collection-errors.txt"
  }
}

/** `20261228-143210`: sorts by time, and is safe in a file name everywhere. */
internal fun LocalDateTime.fileStamp(): String {
  fun Int.pad(length: Int = 2) = toString().padStart(length, '0')
  return "${year.pad(4)}${(month.ordinal + 1).pad()}${day.pad()}-${hour.pad()}${minute.pad()}${second.pad()}"
}
