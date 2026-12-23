// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark

/**
 * Chains a default uncaught-exception handler that logs the crash and writes the queued lines
 * to the file before handing off to the previous handler, which usually kills the process.
 */
fun FileBark.installCrashDrain() {
  val previous = Thread.getDefaultUncaughtExceptionHandler()
  Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
    try {
      bark("Crash", LogPriority.ERROR, throwable) { "Uncaught exception on thread ${thread.name}" }
      drainBlocking()
    } catch (_: Throwable) {
      // Never stand between the crash and the previous handler.
    }
    previous?.uncaughtException(thread, throwable)
  }
}
