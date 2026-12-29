// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import kotlinx.io.files.Path

/** Writes a report's entries into one zip. Each platform brings its own. */
interface ReportArchiver {
  fun archive(entries: List<ReportEntry>, destination: Path)
}

/** A file in a report, by its path inside the archive. */
sealed interface ReportEntry {
  val name: String

  data class Text(override val name: String, val content: String) : ReportEntry

  /** A copy of [source], read while archiving. A source that has gone by then is left out. */
  data class File(override val name: String, val source: Path) : ReportEntry
}

/** Where a collected report is built, in the app's private storage: a directory this module owns. */
fun interface ReportStorage {
  fun directory(): String
}
