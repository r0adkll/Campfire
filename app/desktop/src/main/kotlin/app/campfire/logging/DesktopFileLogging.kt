// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.BuildConfig
import java.io.File
import kotlinx.io.files.Path

/**
 * The desktop app's log file, beside its downloads and covers. Off until the user turns it on in
 * settings, in debug builds too: a developer already has stdout.
 *
 * The first call creates it and picks up the user's choice from the last run, so `main` calls
 * this before building the graph, and the graph provides the same instance.
 */
fun desktopFileLogging(): FileLogging = fileLogging

private val fileLogging: FileLogging by lazy {
  val userRoot = System.getProperty("java.util.prefs.userRoot", System.getProperty("user.home"))
  FileLogging(
    directory = Path(File(userRoot, ".config/Campfire/logs").absolutePath),
    header = {
      buildString {
        append("Campfire ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}")
        BuildConfig.COMMIT_SHA.takeIf { it.isNotEmpty() }?.let { append(", ").append(it.take(10)) }
        append(") · ${System.getProperty("os.name")} ${System.getProperty("os.version")}")
        append(" (${System.getProperty("os.arch")})")
        append(" · Java ${System.getProperty("java.version")}")
        append(" · pid ${ProcessHandle.current().pid()}")
      }
    },
    // Straight to stderr, not Heartwood: the file is the thing that's failing.
    onWriteError = { System.err.println("Writing the log file failed; retrying on the next line: $it") },
  ).also {
    it.restore()
    it.installCrashDrain()
  }
}
