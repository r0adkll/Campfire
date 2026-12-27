// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl.logging

import androidx.annotation.OptIn
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark

/**
 * Sends Media3's log output through Heartwood instead of straight to logcat, so its warnings
 * (e.g. `AudioTrackPositionTracker`'s "Spurious audio timestamp") reach every bark, the log file
 * included. Lines keep Media3's own tag, and Media3's log level still filters before this runs.
 *
 * Only install it where a logcat bark is registered, or Media3 goes quiet in logcat.
 */
@OptIn(UnstableApi::class)
internal object HeartwoodMedia3Logger : Log.Logger {

  override fun d(tag: String, message: String, throwable: Throwable?) = forward(
    LogPriority.DEBUG,
    tag,
    message,
    throwable,
  )

  override fun i(tag: String, message: String, throwable: Throwable?) = forward(
    LogPriority.INFO,
    tag,
    message,
    throwable,
  )

  override fun w(tag: String, message: String, throwable: Throwable?) = forward(
    LogPriority.WARN,
    tag,
    message,
    throwable,
  )

  override fun e(tag: String, message: String, throwable: Throwable?) = forward(
    LogPriority.ERROR,
    tag,
    message,
    throwable,
  )

  private fun forward(priority: LogPriority, tag: String, message: String, throwable: Throwable?) {
    // Media3 formats the throwable the way its default logger does: it honors
    // setLogStackTraces and shortens UnknownHostException to a single line.
    bark(tag, priority) {
      if (throwable == null) message else Log.appendThrowableString(message, throwable)
    }
  }
}
