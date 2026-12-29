// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark

/**
 * Chains a default uncaught-exception handler that logs the crash and writes the queued lines
 * to the file before handing off to the previous handler, which usually kills the process.
 */
fun FileBark.installCrashDrain() = installCrashDrain(::drainBlocking) { hasPendingLines }

/**
 * The same for a log file that is switched on and off: installed once, it writes out whichever
 * file is collecting when the crash happens, and does nothing while logging is off.
 */
fun FileLogging.installCrashDrain() = installCrashDrain(::drainBlocking) { hasPendingLines }

private fun installCrashDrain(drain: () -> Unit, hasPendingLines: () -> Boolean) {
  val previous = Thread.getDefaultUncaughtExceptionHandler()
  Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
    try {
      bark("Crash", LogPriority.ERROR, throwable) { "Uncaught exception on thread ${thread.name}" }
      drain()
      // The writer may have taken a line off the queue just before the drain, the crash line
      // included. Give it a moment to write that, then drain again: that waits out its flush.
      var waitedMs = 0
      while (hasPendingLines() && waitedMs < MAX_WRITER_WAIT_MS) {
        Thread.sleep(WRITER_POLL_MS)
        waitedMs += WRITER_POLL_MS.toInt()
      }
      drain()
    } catch (_: Throwable) {
      // Never stand between the crash and the previous handler.
    }
    previous?.uncaughtException(thread, throwable)
  }
}

private const val MAX_WRITER_WAIT_MS = 250
private const val WRITER_POLL_MS = 5L
