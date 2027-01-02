// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.Extras
import app.campfire.core.logging.LogPriority
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/**
 * `2026-12-23T03:14:15.926-08:00 D [main] Tag: message {key=value}`, newline-terminated.
 * Continuation lines of a multi-line message (stack traces) are indented two spaces so every
 * entry starts at column 0 with its timestamp.
 */
internal fun formatLine(
  instant: Instant,
  timeZone: TimeZone,
  priority: LogPriority,
  thread: String,
  tag: String?,
  extras: Extras?,
  message: String,
): String = buildString {
  append(formatTimestamp(instant, timeZone))
  append(' ').append(priority.short)
  append(" [").append(thread).append("] ")
  append(tag ?: "-").append(": ")

  val lines = message.lines()
  append(lines.first())
  if (!extras.isNullOrEmpty()) {
    append(" {")
    extras.entries.joinTo(this) { "${it.key}=${it.value}" }
    append('}')
  }
  append('\n')
  for (index in 1 until lines.size) {
    if (index == lines.lastIndex && lines[index].isEmpty()) break
    append("  ").append(lines[index]).append('\n')
  }
}

internal fun formatTimestamp(instant: Instant, timeZone: TimeZone): String {
  val local = instant.toLocalDateTime(timeZone)
  return buildString {
    append(local.date)
    append('T')
    append(local.hour.pad(2)).append(':')
    append(local.minute.pad(2)).append(':')
    append(local.second.pad(2)).append('.')
    append((local.nanosecond / 1_000_000).pad(3))
    append(timeZone.offsetAt(instant))
  }
}

private fun Int.pad(width: Int) = toString().padStart(width, '0')
