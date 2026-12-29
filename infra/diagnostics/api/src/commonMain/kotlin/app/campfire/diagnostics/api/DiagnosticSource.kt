// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.api

import kotlinx.io.files.Path

/**
 * One contributor to a diagnostic report: the log files, the app and device details, a platform's
 * record of why the app last died, a captured trace. Each adds the files it has to a
 * [ReportBuilder], and [DiagnosticReports] gathers them all into one archive.
 *
 * To add something to every report, on every way of sending one, contribute a source:
 *
 * ```
 * @ContributesIntoSet(AppScope::class, binding = binding<DiagnosticSource>())
 * @Inject
 * class TraceSource(...) : DiagnosticSource {
 *   override suspend fun contribute(report: ReportBuilder) {
 *     traces.forEach { report.file("traces/${it.name}", it) }
 *   }
 * }
 * ```
 *
 * A source runs on an IO dispatcher. One that throws is noted in the report and skipped; the rest
 * of the report is still collected.
 */
fun interface DiagnosticSource {
  suspend fun contribute(report: ReportBuilder)
}

/** What a [DiagnosticSource] adds its files to. Names are paths inside the report, e.g. `logs/campfire.log`. */
interface ReportBuilder {

  /** Adds a text file with [content]. */
  fun text(name: String, content: String)

  /** Adds a copy of [source], read when the report is archived. */
  fun file(name: String, source: Path)
}
