// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import kotlin.time.Instant

/** One ended process, as the report prints it. */
internal data class ProcessExit(
  val time: Instant,
  val process: String,
  val pid: Int,
  val reason: String,
  val status: Int,
  val importance: String,
  val description: String?,
  val pssKb: Long,
  val rssKb: Long,
)

/** One line per exit: when, what ended, why, and how important and how large the process was. */
internal fun formatProcessExits(exits: List<ProcessExit>): String = exits.joinToString("\n", postfix = "\n") { exit ->
  buildString {
    append(exit.time).append("  ").append(exit.reason)
    if (exit.status != 0) append(" (status ").append(exit.status).append(')')
    append("  ").append(exit.process).append(" pid ").append(exit.pid)
    append("  importance ").append(exit.importance)
    append("  pss ").append(exit.pssKb).append(" kB rss ").append(exit.rssKb).append(" kB")
    exit.description?.takeIf { it.isNotBlank() }?.let { append("  \"").append(it).append('"') }
  }
}
